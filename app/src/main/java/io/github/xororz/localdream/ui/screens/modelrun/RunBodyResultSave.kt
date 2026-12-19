package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.widget.Toast
import androidx.core.graphics.scale
import io.github.xororz.localdream.ui.screens.checkStoragePermission
import io.github.xororz.localdream.ui.screens.drawImageOverlay
import io.github.xororz.localdream.ui.screens.drawInpaintPatch
import io.github.xororz.localdream.utils.saveImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Result-page save coordinator. When the displayed image is a stitchable
 * inpaint result, the feathered patch is composited back into the original
 * image (with its drawing overlay) before saving; otherwise the bitmap is saved
 * as-is. Permission checks and toasts keep the original screen behaviour.
 */
class RunBodyResultSaveCoordinator(
    private val context: Context,
    private val scope: CoroutineScope,
    private val resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
) {
    fun save(
        bitmap: Bitmap,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!checkStoragePermission(context)) {
            onError("need storage permission to save image")
            return
        }

        val snapshot = resultFlow.state.sourceSnapshot
        val shouldStitch = resultFlow.state.shouldStitchOnSave

        scope.launch {
            if (shouldStitch) {
                withContext(Dispatchers.IO) {
                    try {
                        val originalBitmap =
                            context.contentResolver.openInputStream(snapshot.selectedImageUri!!)!!
                                .use { BitmapFactory.decodeStream(it) }

                        val mutableOriginal =
                            originalBitmap.copy(Bitmap.Config.ARGB_8888, true)

                        snapshot.drawingOverlayBitmap?.let { drawing ->
                            drawImageOverlay(mutableOriginal, drawing, snapshot.cropRect!!)
                        }

                        val rectW = snapshot.cropRect!!.width()
                        val rectH = snapshot.cropRect!!.height()
                        val resizedPatch = bitmap.scale(rectW, rectH)

                        // Feather-blend along the mask instead of pasting the
                        // whole rectangle: the patch's unmasked pixels went
                        // through a resample round trip and differ subtly from
                        // the original, which shows up as a square seam.
                        drawInpaintPatch(
                            target = mutableOriginal,
                            patch = resizedPatch,
                            mask = snapshot.maskBitmap,
                            left = snapshot.cropRect!!.left,
                            top = snapshot.cropRect!!.top,
                        )

                        saveImage(
                            context = context,
                            bitmap = mutableOriginal,
                            onSuccess = onSuccess,
                            onError = onError,
                        )
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            onError("Failed to create composite image: ${e.localizedMessage}")
                        }
                    }
                }
            } else {
                saveImage(
                    context = context,
                    bitmap = bitmap,
                    onSuccess = onSuccess,
                    onError = onError,
                )
            }
        }
    }

    /** Saves with the result page's standard success/error toasts. */
    fun saveWithToasts(bitmap: Bitmap, successMessage: String) {
        save(
            bitmap = bitmap,
            onSuccess = {
                Toast.makeText(
                    context,
                    successMessage,
                    Toast.LENGTH_SHORT,
                ).show()
            },
            onError = { error ->
                Toast.makeText(
                    context,
                    error,
                    Toast.LENGTH_SHORT,
                ).show()
            },
        )
    }
}
