package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Stable
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.remote.RemoteApiClient
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState
import io.github.xororz.localdream.ui.screens.PromptFieldController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Coordinates Android-side generation execution for the run screen. Public
 * entry points, their call order and state transitions stay here, while the
 * backend orchestration, UltraFix launch, batch launch and result/finish
 * handling live in injectable RunGen* helpers. State transitions stay in
 * [RunGenerationStateHolder]; ModelRunScreen only wires the user-facing
 * callbacks.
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

    private val backendLauncher = RunGenStartBackendLauncher(
        context = context,
        scope = scope,
        isRemote = isRemote,
        modelId = modelId,
        parameters = parameters,
        generation = generation,
        remoteRepository = remoteRepository,
    )

    private val ultrafixLauncher = RunGenStartUltrafixLauncher(
        context = context,
        scope = scope,
        generation = generation,
        resultFlow = resultFlow,
        parameters = parameters,
        promptField = promptField,
        negativePromptField = negativePromptField,
        pagerState = pagerState,
    )

    private val batchLauncher = RunGenStartBatchLauncher(
        context = context,
        scope = scope,
        generation = generation,
        editFlow = editFlow,
        parameters = parameters,
        resultFlow = resultFlow,
    )

    private val resultHandler = RunGenStartResultHandler(
        scope = scope,
        modelId = modelId,
        generation = generation,
        resultFlow = resultFlow,
        editFlow = editFlow,
        historyManager = historyManager,
        pagerState = pagerState,
    )

    val isRemoteMode: Boolean get() = isRemote

    /** Re-fetches the host catalog after process recreation before the model can resolve. */
    suspend fun restoreRemoteCatalogIfNeeded() = backendLauncher.restoreRemoteCatalogIfNeeded()

    /**
     * Declares the selected model to the backend once initial parameters are
     * loaded: remote mode selects the host backend and triggers health polling;
     * local mode starts BackendService with the resolved dimensions.
     */
    suspend fun startBackendForInitializedModel(
        remoteClient: RemoteApiClient?,
        model: Model?,
        remoteSelectFailedMessage: String,
    ) = backendLauncher.startBackendForInitializedModel(remoteClient, model, remoteSelectFailedMessage)

    /**
     * Polls /health and backend readiness for the current model/resolution:
     * remote uses the host's /status plus generation port; local reads the
     * shared BackendService state.
     */
    suspend fun awaitBackendReady(remoteClient: RemoteApiClient?, backendFailedMessage: String) = backendLauncher.awaitBackendReady(remoteClient, backendFailedMessage)

    /** Delayed health poll after a resolution switch to let the backend restart begin. */
    suspend fun awaitBackendReadyAfterRestart(remoteClient: RemoteApiClient?, backendFailedMessage: String) = backendLauncher.awaitBackendReadyAfterRestart(remoteClient, backendFailedMessage)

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
    ) = backendLauncher.restartBackendForResolution(resolution, model, remoteClient, remoteSelectFailedMessage)

    /**
     * Runs tiled img2img ("ultrafix") over the currently displayed bitmap at
     * its full resolution, using the live prompt-page parameters. The base
     * image goes through its own file so a pending img2img selection in
     * tmp.txt is left untouched.
     */
    fun startUltrafix(backendHost: String, failureMessage: String) {
        val job = ultrafixLauncher.start(backendHost, failureMessage)
        if (job != null) batchJob = job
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
        batchJob = batchLauncher.start(backendHost, supportsReferenceEditing, usesFixedCanvas, runOnCpu)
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
    ) = resultHandler.handleServiceState(serviceState, supportsReferenceEditing, runOnCpu, showAdvancedSettings)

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
                val backendServiceIntent = buildBackendStopIntent(context)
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
