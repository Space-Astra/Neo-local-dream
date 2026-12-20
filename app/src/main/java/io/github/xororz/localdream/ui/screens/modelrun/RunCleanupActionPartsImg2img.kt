package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.core.graphics.scale
import io.github.xororz.localdream.ui.screens.bitmapToBase64Png
import io.github.xororz.localdream.ui.screens.padBitmapToCanvas
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Result of turning a bitmap into an img2img upload: display pixels and scratch URI. */
internal data class RunCleanupImg2imgReplacement(
    val displayBitmap: Bitmap,
    val scratchUri: Uri,
)

/**
 * Runs the whole "replace upload source with img2img" transition: begins the
 * replacement, builds the converted bitmap and scratch URI, then publishes it
 * with a full-bitmap crop rect. On failure it shows the toast and rolls the
 * holder back, returning false; cancellation is rethrown untouched.
 */
internal suspend fun completeRunCleanupImg2imgReplacement(
    context: Context,
    editFlow: RunCleanupAndroidEditFlow,
    bitmap: Bitmap,
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    currentWidth: Int,
    currentHeight: Int,
    img2imgFailedMessage: String,
    unknownErrorMessage: String,
): Boolean = try {
    editFlow.beginReplacingWithImg2img()
    val replacement = buildRunCleanupImg2imgReplacement(
        context = context,
        bitmap = bitmap,
        usesFixedCanvas = usesFixedCanvas,
        aspectRatio = aspectRatio,
        currentWidth = currentWidth,
        currentHeight = currentHeight,
    )
    editFlow.onImg2imgImageReady(
        uri = replacement.scratchUri,
        bitmap = replacement.displayBitmap,
        rect = AndroidRect(
            0,
            0,
            replacement.displayBitmap.width,
            replacement.displayBitmap.height,
        ),
    )
    true
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    showRunCleanupActionErrorToast(
        context = context,
        template = img2imgFailedMessage,
        causeMessage = e.message,
        unknownErrorMessage = unknownErrorMessage,
    )
    editFlow.onImg2imgFailed()
    false
}

/**
 * Converts a result/history bitmap into the img2img source: center-crops and
 * scales it to the aspect target, pads it to the upload canvas, then writes the
 * encoded payload to tmp.txt and returns its synthetic scratch URI.
 */
internal suspend fun buildRunCleanupImg2imgReplacement(
    context: Context,
    bitmap: Bitmap,
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    currentWidth: Int,
    currentHeight: Int,
): RunCleanupImg2imgReplacement {
    val aspectTarget = resolveRunPromptHostCropSize(
        usesFixedCanvas = usesFixedCanvas,
        aspectRatio = aspectRatio,
        currentWidth = currentWidth,
        currentHeight = currentHeight,
    )
    val fitted = fitRunCleanupImg2imgBitmaps(
        bitmap = bitmap,
        targetWidth = aspectTarget.first,
        targetHeight = aspectTarget.second,
        currentWidth = currentWidth,
        currentHeight = currentHeight,
    )
    val base64String = withContext(Dispatchers.IO) {
        bitmapToBase64Png(fitted.uploadBitmap)
    }
    val tmpFile = File(context.filesDir, "tmp.txt")
    withContext(Dispatchers.IO) {
        tmpFile.writeText(base64String)
    }
    return RunCleanupImg2imgReplacement(
        displayBitmap = fitted.displayBitmap,
        scratchUri = Uri.fromFile(tmpFile),
    )
}

private data class RunCleanupImg2imgBitmaps(
    val displayBitmap: Bitmap,
    val uploadBitmap: Bitmap,
)

private suspend fun fitRunCleanupImg2imgBitmaps(
    bitmap: Bitmap,
    targetWidth: Int,
    targetHeight: Int,
    currentWidth: Int,
    currentHeight: Int,
): RunCleanupImg2imgBitmaps {
    // 1) Center-crop+scale the source to (targetWidth, targetHeight).
    // 2) If aspect padding is in effect, pad up to (currentWidth, currentHeight).
    val resized = withContext(Dispatchers.Default) {
        val cropBounds = planRunCleanupCenterCrop(
            sourceWidth = bitmap.width,
            sourceHeight = bitmap.height,
            targetWidth = targetWidth,
            targetHeight = targetHeight,
        )
        val centerCropped = if (cropBounds == null) {
            bitmap
        } else {
            Bitmap.createBitmap(
                bitmap,
                cropBounds.left,
                cropBounds.top,
                cropBounds.width,
                cropBounds.height,
            )
        }
        if (
            runCleanupNeedsScale(
                centerCropped.width,
                centerCropped.height,
                targetWidth,
                targetHeight,
            )
        ) {
            centerCropped.scale(targetWidth, targetHeight)
        } else {
            centerCropped.copy(Bitmap.Config.ARGB_8888, false)
        }
    }
    val uploadBitmap = if (
        runCleanupNeedsCanvasPad(resized.width, resized.height, currentWidth, currentHeight)
    ) {
        padBitmapToCanvas(resized, currentWidth, currentHeight)
    } else {
        resized
    }
    return RunCleanupImg2imgBitmaps(
        displayBitmap = resized,
        uploadBitmap = uploadBitmap,
    )
}
