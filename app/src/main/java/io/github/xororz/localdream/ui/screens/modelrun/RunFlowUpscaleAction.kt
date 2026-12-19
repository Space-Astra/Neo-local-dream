package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.util.Log
import android.widget.Toast
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.UpscalerModel
import io.github.xororz.localdream.utils.performUpscale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Runs the confirmed upscale result action: upscales the displayed bitmap,
 * persists the upscaled copy to history and swaps it into the result slot.
 * The flow flags live in [RunFlowResultStateHolder]; this helper only owns the
 * Android/coroutine side effects so the screen callback stays thin.
 */
internal fun launchRunFlowUpscale(
    context: Context,
    scope: CoroutineScope,
    bitmap: Bitmap,
    modelId: String,
    selectedUpscaler: UpscalerModel,
    selectedScale: Int,
    sourceIsStitchable: Boolean,
    backendHost: String,
    remoteUpscalerPath: String?,
    historyManager: HistoryManager,
    resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    upscaleFailedMessage: String,
) {
    resultFlow.beginUpscale()
    scope.launch {
        try {
            val upscaledBitmap = performUpscale(
                context = context,
                bitmap = bitmap,
                upscalerId = selectedUpscaler.id,
                targetScale = selectedScale,
                backendHost = backendHost,
                remoteUpscalerPath = remoteUpscalerPath,
            )

            // Save upscaled image via HistoryManager (DB + JPG file)
            resultFlow.state.generationParams?.let { sourceParams ->
                scope.launch(Dispatchers.IO) {
                    try {
                        val updatedParams = sourceParams.copy(
                            width = upscaledBitmap.width,
                            height = upscaledBitmap.height,
                        )
                        // The displayed image's params carry its generation mode
                        // (set on completion and by every history-load path), so
                        // the upscaled copy inherits the right one.
                        val saved = historyManager.saveGeneratedImage(
                            modelId = modelId,
                            bitmap = upscaledBitmap,
                            params = updatedParams,
                            mode = sourceParams.mode,
                            upscalerId = selectedUpscaler.id,
                        )
                        if (saved != null) {
                            withContext(Dispatchers.Main) {
                                resultFlow.onUpscaleResultSaved(
                                    bitmap = upscaledBitmap,
                                    params = updatedParams,
                                    modelId = modelId,
                                    savedId = saved.id,
                                    sourceIsStitchable = sourceIsStitchable,
                                )
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(
                            "ModelRunScreen",
                            "Failed to save upscaled image",
                            e,
                        )
                    }
                }
            }
        } catch (e: Exception) {
            Toast.makeText(
                context,
                upscaleFailedMessage.format(e.message ?: "Unknown error"),
                Toast.LENGTH_SHORT,
            ).show()
        } finally {
            resultFlow.finishUpscale()
        }
    }
}
