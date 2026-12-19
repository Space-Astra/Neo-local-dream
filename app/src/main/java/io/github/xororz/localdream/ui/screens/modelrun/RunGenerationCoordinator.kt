package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Stable
import io.github.xororz.localdream.data.GenerationDefaults
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.remote.RemoteApiClient
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.ui.screens.PromptFieldController
import io.github.xororz.localdream.ui.screens.bitmapToBase64Jpeg
import io.github.xororz.localdream.ui.screens.checkBackendHealth
import io.github.xororz.localdream.ui.screens.checkRemoteBackendHealth
import io.github.xororz.localdream.ui.screens.ultrafixDenoiseStrength
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray

/**
 * Coordinates Android-side generation execution for the run screen: backend
 * selection and health polling, service intents, batch and UltraFix launches,
 * stop/interrupt/cleanup and terminal service-state handling. State transitions
 * stay in [RunGenerationStateHolder]; all Android and coroutine plumbing is
 * concentrated here so ModelRunScreen only wires the user-facing callbacks.
 */
@Stable
internal class RunGenerationCoordinator(
    private val context: Context,
    private val scope: CoroutineScope,
    private val isRemote: Boolean,
    private val modelId: String,
    private val generation: RunGenerationStateHolder,
    private val resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    private val editFlow: RunCleanupAndroidEditFlow,
    private val parameters: GenerationParameterStateHolder,
    private val promptField: PromptFieldController,
    private val negativePromptField: PromptFieldController,
    private val historyManager: HistoryManager,
    private val pagerState: PagerState,
    private val remoteRepository: RemoteRepository,
) {
    private var batchJob: Job? = null

    val isRemoteMode: Boolean get() = isRemote

    /** Re-fetches the host catalog after process recreation before the model can resolve. */
    suspend fun restoreRemoteCatalogIfNeeded() {
        if (!isRemote) return
        // After process recreation the remote catalog is empty; re-fetch it
        // from the saved host so the model resolves again.
        remoteRepository.restore()
        if (remoteRepository.models.isEmpty()) {
            remoteRepository.refresh()
        }
        if (remoteRepository.models.none { it.id == modelId }) {
            // Host unreachable or the model is gone from it: drop the
            // loading overlay so the offline body below is visible.
            generation.onBackendCheckingChanged(false)
        }
    }

    /**
     * Declares the selected model to the backend once initial parameters are
     * loaded: remote mode selects the host backend and triggers health polling;
     * local mode starts BackendService with the resolved dimensions.
     */
    suspend fun startBackendForInitializedModel(
        remoteClient: RemoteApiClient?,
        model: Model?,
        remoteSelectFailedMessage: String,
    ) {
        val current = parameters.state
        if (isRemote) {
            // Ask the host to start (or keep serving) this model, and only
            // then kick off the health check (via the restart trigger):
            // polling in parallel could see the host still Ready on a
            // previous selection.
            val ok = remoteClient?.selectModel(modelId, current.width, current.height) ?: false
            if (ok) {
                generation.triggerBackendCheck()
            } else {
                generation.onRemoteSelectFailed(remoteSelectFailedMessage)
            }
        } else {
            // Always declare the target; BackendService reconciles idempotently
            // (reuses a live process for the same model, restarts otherwise).
            // Reading the shared backendState here to decide would race with the
            // previous screen's still-pending stop and could skip the start.
            val intent = Intent(context, BackendService::class.java).apply {
                putExtra("modelId", model?.id)
                putExtra("backendType", model?.backendType)
                putExtra("width", current.width)
                putExtra("height", current.height)
                putExtra("use_opencl", current.useOpenCl)
            }
            context.startForegroundService(intent)
        }
    }

    /**
     * Polls /health and backend readiness for the current model/resolution:
     * remote uses the host's /status plus generation port; local reads the
     * shared BackendService state.
     */
    suspend fun awaitBackendReady(remoteClient: RemoteApiClient?, backendFailedMessage: String) {
        if (isRemote) {
            val client = remoteClient
            if (client == null) {
                generation.onBackendUnhealthy(backendFailedMessage)
                return
            }
            val current = parameters.state
            checkRemoteBackendHealth(
                client = client,
                expectedModelId = modelId,
                expectedWidth = current.width,
                expectedHeight = current.height,
                onHealthy = { generation.onBackendHealthy() },
                onUnhealthy = { generation.onBackendUnhealthy(backendFailedMessage) },
            )
        } else {
            checkBackendHealth(
                backendState = BackendService.backendState,
                servingModelId = BackendService.servingModelId,
                expectedModelId = modelId,
                onHealthy = { generation.onBackendHealthy() },
                onUnhealthy = { generation.onBackendUnhealthy(backendFailedMessage) },
            )
        }
    }

    /** Delayed health poll after a resolution switch to let the backend restart begin. */
    suspend fun awaitBackendReadyAfterRestart(remoteClient: RemoteApiClient?, backendFailedMessage: String) {
        delay(500)
        awaitBackendReady(remoteClient, backendFailedMessage)
    }

    /** Samples the wall clock every 500 ms while a generation is running (for ETA extrapolation). */
    suspend fun runProgressClock() {
        while (true) {
            generation.sampleProgressClock()
            delay(500)
        }
    }

    /**
     * Restarts (or re-selects on the host) the backend after a resolution
     * change, clearing readiness so generation is gated until the new shape is
     * serving. Remote select failures surface the same error message as before.
     */
    fun restartBackendForResolution(
        resolution: Resolution,
        model: Model?,
        remoteClient: RemoteApiClient?,
        remoteSelectFailedMessage: String,
    ) {
        if (isRemote) {
            // The host's BackendService reconciles the new resolution into a
            // restart on its own. The health check only passes once the host
            // reports the new resolution, so triggering it alongside the
            // in-flight select is safe.
            generation.requestBackendRestart()
            scope.launch {
                val ok = remoteClient?.selectModel(modelId, resolution.width, resolution.height) ?: false
                if (!ok) {
                    generation.onRemoteSelectFailed(remoteSelectFailedMessage)
                }
            }
        } else {
            model?.let { m ->
                val serviceIntent = Intent(context, BackendService::class.java).apply {
                    action = BackendService.ACTION_RESTART
                    putExtra("modelId", modelId)
                    putExtra("backendType", m.backendType)
                    putExtra("width", resolution.width)
                    putExtra("height", resolution.height)
                }
                context.startForegroundService(serviceIntent)
                generation.requestBackendRestart()
            }
        }
    }

    /**
     * Runs tiled img2img ("ultrafix") over the currently displayed bitmap at
     * its full resolution, using the live prompt-page parameters. The base
     * image goes through its own file so a pending img2img selection in
     * tmp.txt is left untouched.
     */
    fun startUltrafix(backendHost: String, failureMessage: String) {
        val baseBitmap = resultFlow.state.currentImage ?: return
        val current = parameters.state
        val ultrafix = parameters.ultrafixState
        val tileSize = maxOf(current.width, current.height)
        val totalSteps = ultrafix.steps.roundToInt()
        // Derive the strength that makes the backend run exactly the chosen
        // number of denoise steps (clamped to the total).
        val denoiseStrength = ultrafixDenoiseStrength(ultrafix.denoiseSteps, totalSteps)
        // When quality-denoise is on (default), UltraFix runs on neutral quality
        // tags instead of the prompt-page prompt; off uses the box prompt.
        val ultrafixPrompt = if (ultrafix.qualityDenoise) {
            GenerationDefaults.ULTRAFIX_QUALITY_PROMPT
        } else {
            promptField.text
        }
        resultFlow.beginUltrafixPreparation()
        generation.updateTemplate(
            buildUltrafixGenerationTemplate(
                steps = totalSteps,
                cfg = current.cfg,
                prompt = ultrafixPrompt,
                negativePrompt = negativePromptField.text,
                width = baseBitmap.width,
                height = baseBitmap.height,
                denoiseStrength = denoiseStrength,
                scheduler = current.scheduler,
            ),
        )
        batchJob = scope.launch {
            // The progress card lives on the prompt page; bring it into view.
            try {
                pagerState.animateScrollToPage(0)
            } catch (_: CancellationException) {
                // Scroll interrupted by another gesture; the run still starts.
            }
            val started = try {
                withContext(Dispatchers.IO) {
                    File(context.filesDir, "ultrafix.txt").writeText(bitmapToBase64Jpeg(baseBitmap))
                }
                resultFlow.markUltrafixPending()
                val extras = buildUltrafixServiceExtras(
                    prompt = ultrafixPrompt,
                    negativePrompt = negativePromptField.text,
                    steps = totalSteps,
                    cfg = current.cfg,
                    seedText = current.seed,
                    width = baseBitmap.width,
                    height = baseBitmap.height,
                    denoiseStrength = denoiseStrength,
                    scheduler = current.scheduler,
                    tileSize = tileSize,
                    backendHost = backendHost,
                )
                val intent = Intent(context, BackgroundGenerationService::class.java).apply {
                    extras.forEach { (key, value) ->
                        when (value) {
                            is Int -> putExtra(key, value)
                            is Long -> putExtra(key, value)
                            is Float -> putExtra(key, value)
                            is Boolean -> putExtra(key, value)
                            is String -> putExtra(key, value)
                            else -> Unit
                        }
                    }
                }
                context.startForegroundService(intent)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                resultFlow.clearPendingUltrafix()
                Toast.makeText(
                    context,
                    failureMessage.format(e.message ?: "Unknown error"),
                    Toast.LENGTH_SHORT,
                ).show()
                false
            } finally {
                resultFlow.finishUltrafixPreparation()
            }
            if (!started) return@launch

            // Same teardown as the batch loop: wait for the terminal state and
            // the service stop, then clear the running flag so the prompt-page
            // progress card doesn't linger at 0%.
            BackgroundGenerationService.generationState.first { state ->
                state is GenerationState.Complete || state is GenerationState.Error
            }
            withTimeoutOrNull(5000L) {
                BackgroundGenerationService.isServiceRunning.first { !it }
            }
            BackgroundGenerationService.resetState()
            generation.onGenerationStopped()
        }
    }

    /**
     * Starts a sequential prompt-page batch. References are frozen and written
     * to dit_references.json before the first request; request parameters are
     * re-read from live controls before each image so edits during a batch
     * apply to the next one, matching the previous inline implementation.
     */
    fun startBatchGeneration(
        backendHost: String,
        supportsReferenceEditing: Boolean,
        usesFixedCanvas: Boolean,
        runOnCpu: Boolean,
    ) {
        resultFlow.clearPendingUltrafix()
        Log.d("ModelRunScreen", "start generation")
        generation.updateTemplate(currentPromptTemplate(runOnCpu))
        Log.d("ModelRunScreen", "start generation batch: ${parameters.state.batchCounts} times")

        // If seed is set, only generate once regardless of batch count.
        val initial = parameters.state
        val actualBatchCount = effectiveBatchCount(initial.seed, initial.batchCounts)
        val effectiveSize = effectiveGenerationSize(
            usesFixedCanvas = usesFixedCanvas,
            aspectRatio = initial.aspectRatio,
            width = initial.width,
            height = initial.height,
        )
        val editSnapshot = editFlow.state
        batchJob = scope.launch {
            // Freeze the selected reference set for the whole batch and persist
            // it immediately before the first service request. This also closes
            // races with rapid thumbnail removals rewriting the scratch file.
            val editReferencePayloads = if (supportsReferenceEditing) {
                editSnapshot.references.map { it.base64 }
            } else {
                emptyList()
            }
            val hasReferenceImages = editReferencePayloads.isNotEmpty()
            if (hasReferenceImages) {
                withContext(Dispatchers.IO) {
                    val json = JSONArray()
                    editReferencePayloads.forEach { json.put(it) }
                    File(context.filesDir, "dit_references.json").writeText(json.toString())
                }
            }
            val runner = GenerationBatchRunner(
                startBatch = { request, index ->
                    val batchIntent = Intent(
                        context,
                        BackgroundGenerationService::class.java,
                    ).apply {
                        request.toServiceExtras(index, backendHost).forEach { (key, value) ->
                            when (value) {
                                is Int -> putExtra(key, value)
                                is Long -> putExtra(key, value)
                                is Float -> putExtra(key, value)
                                is Boolean -> putExtra(key, value)
                                is String -> putExtra(key, value)
                                else -> Unit
                            }
                        }
                    }
                    context.startForegroundService(batchIntent)
                },
                awaitTerminal = {
                    BackgroundGenerationService.generationState
                        .first { state ->
                            state is GenerationState.Complete ||
                                state is GenerationState.Error
                        }
                },
                awaitServiceStopped = {
                    withTimeoutOrNull(5000L) {
                        BackgroundGenerationService.isServiceRunning
                            .first { !it }
                    }
                },
                resetServiceState = {
                    BackgroundGenerationService.resetState()
                },
            )
            runner.run(
                count = actualBatchCount,
                requestProvider = {
                    buildBatchGenerationRequest(
                        parameters = parameters.state,
                        hasReferenceImages = hasReferenceImages,
                        hasImage = editSnapshot.canUploadBaseImage,
                        hasMask = editSnapshot.hasActiveMask,
                        effectiveWidth = effectiveSize.first,
                        effectiveHeight = effectiveSize.second,
                    )
                },
                onBatchStart = { batchNumber ->
                    generation.onBatchStarted(batchNumber)
                    // Refresh the recorded params every iteration so edits
                    // made during the batch apply to the next image.
                    generation.updateTemplate(currentPromptTemplate(runOnCpu))
                },
                onFinished = {
                    generation.onBatchFinished()
                    Log.d(
                        "ModelRunScreen",
                        "batch finished or interrupted, isRunning reset",
                    )
                },
            )
        }
    }

    private fun currentPromptTemplate(runOnCpu: Boolean): GenerationParameters {
        val current = parameters.state
        return buildPromptGenerationTemplate(
            steps = current.steps.roundToInt(),
            cfg = current.cfg,
            prompt = current.prompt,
            negativePrompt = current.negativePrompt,
            width = current.width,
            height = current.height,
            runOnCpu = runOnCpu,
            denoiseStrength = current.denoiseStrength,
            useOpenCL = current.useOpenCl,
            scheduler = current.scheduler,
        )
    }

    /**
     * Consumes one service state emission: progress updates the holder and
     * intermediate preview; completion records params, saves history and moves
     * to the result page; errors reset the result and surface the message.
     */
    suspend fun handleServiceState(
        serviceState: GenerationState,
        supportsReferenceEditing: Boolean,
        runOnCpu: Boolean,
        showAdvancedSettings: Boolean,
    ) {
        when (serviceState) {
            is GenerationState.Progress -> {
                generation.onServiceProgress(serviceState.progress)
                resultFlow.onProgressIntermediate(serviceState.intermediateImage)
            }

            is GenerationState.Complete -> {
                resultFlow.clearIntermediateImage()
                withContext(Dispatchers.Main) {
                    Log.d("ModelRunScreen", "update bitmap")

                    val generationTime = generation.onServiceCompleted(serviceState.seed)
                    val returnedSeed = generation.state.returnedSeed
                    val editState = editFlow.state
                    val snapshot = ResultSourceSnapshot<Bitmap, Uri, AndroidRect>(
                        isInpaintMode = editState.isInpaintMode,
                        selectedImageUri = editState.selectedImageUri,
                        cropRect = editState.cropRect,
                        maskBitmap = if (editState.isInpaintMode) editState.maskBitmap else null,
                        drawingOverlayBitmap = editState.drawingOverlayBitmap,
                        hasOriginalImage = editState.hasOriginalImageForStitch,
                    )
                    val newParams = resultFlow.onGenerationCompleted(
                        bitmap = serviceState.bitmap,
                        bitmapWidth = serviceState.bitmap.width,
                        bitmapHeight = serviceState.bitmap.height,
                        template = generation.state.template,
                        seed = returnedSeed,
                        generationTime = generationTime,
                        runOnCpu = runOnCpu,
                        modelId = modelId,
                        supportsReferenceEditing = supportsReferenceEditing,
                        hasEditReferences = editState.hasEditReferences,
                        snapshot = snapshot,
                    )
                    val wasUltrafix = newParams.mode == GenerationMode.ULTRAFIX

                    // Save to disk and update history list. The saved item's id
                    // is forwarded to the holder so handleSaveImage can later
                    // confirm the user is still looking at this generation
                    // rather than a different history thumbnail.
                    scope.launch(Dispatchers.IO) {
                        val savedItem = historyManager.saveGeneratedImage(
                            modelId = modelId,
                            bitmap = serviceState.bitmap,
                            params = newParams,
                            mode = newParams.mode,
                        )
                        if (savedItem != null) {
                            withContext(Dispatchers.Main) {
                                // An ultrafix result is a standalone image, not
                                // a stitchable inpaint patch.
                                resultFlow.onGeneratedImagePersisted(
                                    savedId = savedItem.id,
                                    wasUltrafix = wasUltrafix,
                                )
                            }
                        }
                    }

                    Log.d(
                        "ModelRunScreen",
                        "params update: ${newParams.steps}, ${newParams.cfg}",
                    )

                    if (pagerState.currentPage == 0 && !showAdvancedSettings) {
                        try {
                            pagerState.animateScrollToPage(1)
                        } finally {
                            BackgroundGenerationService.markBitmapConsumed()
                        }
                    } else {
                        BackgroundGenerationService.markBitmapConsumed()
                    }
                }
            }

            is GenerationState.Error -> {
                resultFlow.onGenerationError()
                generation.onServiceError(serviceState.message)
            }

            else -> {
                generation.onServiceIdle()
            }
        }
    }

    /** Stops the in-flight generation (single or batch) but keeps the backend and screen alive. */
    fun interruptGeneration(interruptedMessage: String) {
        batchJob?.cancel()
        batchJob = null
        BackgroundGenerationService.stop(context)
        BackgroundGenerationService.resetState()
        resultFlow.onGenerationInterrupted()
        generation.onInterrupted()
        Toast.makeText(
            context,
            interruptedMessage,
            Toast.LENGTH_SHORT,
        ).show()
    }

    /** Tears down result/service state and the backend when leaving the screen. */
    fun cleanup() {
        try {
            resultFlow.clearResultForCleanup()
            BackgroundGenerationService.stop(context)
            if (isRemote) {
                // Ask the host to unload its backend, mirroring the local
                // teardown semantics (leaving the screen releases the model).
                // Scoped to this model id: the host ignores the stop if a
                // newer selection (e.g. the next screen's model) has landed
                // first, so a delayed stop can never kill it.
                remoteRepository.stopHostBackendAsync(modelId)
            } else {
                // Use an explicit STOP command instead of stopService(): when
                // the backend was just started, its Service may not have
                // reached onCreate yet, and stopService() on a not-yet-running
                // Service is a no-op that would leak the native process.
                val backendServiceIntent = Intent(context, BackendService::class.java)
                    .setAction(BackendService.ACTION_STOP)
                context.startForegroundService(backendServiceIntent)
            }
            generation.onCleanup()
            BackgroundGenerationService.resetState()
            scope.launch {
                pagerState.scrollToPage(0)
            }
            parameters.cancelPendingSaveAll()
            batchJob?.cancel()
        } catch (e: Exception) {
            Log.e("ModelRunScreen", "error", e)
        }
    }
}
