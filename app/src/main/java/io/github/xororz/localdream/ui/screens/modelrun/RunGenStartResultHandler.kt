package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.pager.PagerState
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Injectable result/finish handler for one service state emission: progress
 * updates the holder and preview; completion records params, snapshots edit
 * state, saves history off the main thread and advances to the result page;
 * errors reset the result and surface the message.
 */
internal class RunGenStartResultHandler(
    private val scope: CoroutineScope,
    private val modelId: String,
    private val generation: RunGenerationStateHolder,
    private val resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    private val editFlow: RunCleanupAndroidEditFlow,
    private val historyManager: HistoryManager,
    private val pagerState: PagerState,
) {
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
                    val snapshot = editState.toResultSourceSnapshot()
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

                    if (shouldAdvanceToResultPage(pagerState.currentPage, showAdvancedSettings)) {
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
}
