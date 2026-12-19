package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.util.Log
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Injectable prompt-page batch launch flow. The batch count, effective canvas
 * size and edit snapshot are captured synchronously at launch; references are
 * frozen inside the job and persisted to dit_references.json before the first
 * request. Request parameters and the recorded template are re-read from live
 * controls before each image so edits during a batch apply to the next one.
 */
internal class RunGenStartBatchLauncher(
    private val context: Context,
    private val scope: CoroutineScope,
    private val generation: RunGenerationStateHolder,
    private val editFlow: RunCleanupAndroidEditFlow,
    private val parameters: GenerationParameterStateHolder,
    private val resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
) {
    fun start(
        backendHost: String,
        supportsReferenceEditing: Boolean,
        usesFixedCanvas: Boolean,
        runOnCpu: Boolean,
    ): Job {
        resultFlow.clearPendingUltrafix()
        Log.d("ModelRunScreen", "start generation")
        generation.updateTemplate(buildLivePromptGenerationTemplate(parameters.state, runOnCpu))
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
        return scope.launch {
            // Freeze the selected reference set for the whole batch and persist
            // it immediately before the first service request. This also closes
            // races with rapid thumbnail removals rewriting the scratch file.
            val editReferencePayloads = freezeBatchReferencePayloads(
                supportsReferenceEditing = supportsReferenceEditing,
                references = editSnapshot.references,
                payload = { it.base64 },
            )
            val hasReferenceImages = editReferencePayloads.isNotEmpty()
            if (hasReferenceImages) {
                withContext(Dispatchers.IO) {
                    val referencesJson = encodeDitReferencesJson(editReferencePayloads)
                    File(context.filesDir, "dit_references.json").writeText(referencesJson)
                }
            }
            val runner = GenerationBatchRunner(
                startBatch = { request, index ->
                    val extras = request.toServiceExtras(index, backendHost)
                    val batchIntent = buildBackgroundGenerationIntent(context, extras)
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
                    generation.updateTemplate(buildLivePromptGenerationTemplate(parameters.state, runOnCpu))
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
}
