package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import io.github.xororz.localdream.ui.screens.bitmapToBase64Png
import io.github.xororz.localdream.ui.screens.mergeDrawingLayers
import io.github.xororz.localdream.ui.screens.padBitmapToCanvas
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Writes mask.txt for the inpaint upload. The mask comes back at target size
 * (matching the cropped image fed into InpaintScreen); for SDXL aspect-pad mode
 * it is re-encoded after padding to currentWidth x currentHeight so it lines up
 * with the padded image upload. Otherwise the original base64 payload is kept.
 */
internal fun writeRunCleanupMaskPayload(
    context: Context,
    maskBase64: String,
    maskBmp: Bitmap,
    currentWidth: Int,
    currentHeight: Int,
) {
    val payload = if (
        runCleanupNeedsCanvasPad(maskBmp.width, maskBmp.height, currentWidth, currentHeight)
    ) {
        bitmapToBase64Png(padBitmapToCanvas(maskBmp, currentWidth, currentHeight))
    } else {
        maskBase64
    }
    File(context.filesDir, "mask.txt").writeText(payload)
}

/**
 * Writes the inpaint mask payload, then marks the base image encoded on the
 * main thread. A write failure shows the toast and rolls the mask state back.
 */
internal suspend fun completeRunCleanupInpaintPayload(
    context: Context,
    editFlow: RunCleanupAndroidEditFlow,
    maskBase64: String,
    maskBmp: Bitmap,
    currentWidth: Int,
    currentHeight: Int,
    saveFailedMessage: String,
    unknownErrorMessage: String,
) {
    try {
        writeRunCleanupMaskPayload(
            context = context,
            maskBase64 = maskBase64,
            maskBmp = maskBmp,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
        )
        withContext(Dispatchers.Main) {
            editFlow.markBaseImageEncoded()
        }
    } catch (e: Exception) {
        withContext(Dispatchers.Main) {
            showRunCleanupActionErrorToast(
                context = context,
                template = saveFailedMessage,
                causeMessage = e.message,
                unknownErrorMessage = unknownErrorMessage,
            )
            editFlow.onInpaintFailed()
        }
    }
}

/**
 * Merges the new stroke layer over the previous drawing overlay and persists
 * the sketched base as the padded upload payload in tmp.txt. Returns the merged
 * drawing layer to publish to state.
 */
internal suspend fun persistRunCleanupDrawing(
    context: Context,
    previousDrawing: Bitmap?,
    sketchedBitmap: Bitmap,
    drawing: Bitmap,
    currentWidth: Int,
    currentHeight: Int,
): Bitmap {
    val combinedDrawing = withContext(Dispatchers.Default) {
        mergeDrawingLayers(previousDrawing, drawing)
    }
    withContext(Dispatchers.IO) {
        // Match the upload canvas used by cropping and by the inpaint mask.
        val upload = padBitmapToCanvas(sketchedBitmap, currentWidth, currentHeight)
        val payload = bitmapToBase64Png(upload)
        File(context.filesDir, "tmp.txt").writeText(payload)
        if (upload !== sketchedBitmap) upload.recycle()
    }
    return combinedDrawing
}
