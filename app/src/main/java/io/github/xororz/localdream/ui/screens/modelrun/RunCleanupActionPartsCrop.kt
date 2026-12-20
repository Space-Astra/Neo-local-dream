package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.util.Log
import androidx.core.graphics.scale
import io.github.xororz.localdream.ui.screens.bitmapToBase64Png
import io.github.xororz.localdream.ui.screens.padBitmapToCanvas
import io.github.xororz.localdream.ui.screens.snapInpaintCropRect
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Decoded crop pixels plus the rectangle actually used for generation/stitching. */
internal data class RunCleanupCropDecodeResult(
    val bitmap: Bitmap,
    val clampedRect: AndroidRect,
)

/**
 * Tries to re-decode the confirmed crop from the full-resolution original.
 * Falls back to [fallbackBitmap] when there is no source URI, the stream cannot
 * be opened/decoded, or the rect leaves no visible pixels.
 */
internal fun decodeRunCleanupCropBitmap(
    context: Context,
    sourceUri: Uri?,
    fallbackBitmap: Bitmap,
    rect: AndroidRect,
): RunCleanupCropDecodeResult {
    var clampedRect = rect
    val freshCropped: Bitmap? = try {
        sourceUri?.let { uri ->
            context.contentResolver.openInputStream(uri)?.use { input ->
                @Suppress("DEPRECATION")
                val decoder = BitmapRegionDecoder.newInstance(input, false)
                    ?: throw IllegalStateException(
                        "BitmapRegionDecoder.newInstance returned null",
                    )
                try {
                    val safeRect = clampRunCleanupCropRect(
                        rect = RunCleanupPixelRect(rect.left, rect.top, rect.right, rect.bottom),
                        imageWidth = decoder.width,
                        imageHeight = decoder.height,
                    )
                    if (safeRect != null) {
                        val region = snapInpaintCropRect(
                            rect = AndroidRect(
                                safeRect.left,
                                safeRect.top,
                                safeRect.right,
                                safeRect.bottom,
                            ),
                            imageWidth = decoder.width,
                            imageHeight = decoder.height,
                            tolerance = runCleanupCropSnapTolerance(
                                context.resources.displayMetrics.density,
                            ),
                        )
                        clampedRect = region
                        decoder.decodeRegion(region, BitmapFactory.Options())
                    } else {
                        null
                    }
                } finally {
                    decoder.recycle()
                }
            }
        }
    } catch (e: Exception) {
        Log.w(
            "ModelRunScreen",
            "BitmapRegionDecoder failed, falling back to crop bitmap: ${e.message}",
        )
        null
    }
    return RunCleanupCropDecodeResult(
        bitmap = freshCropped ?: fallbackBitmap,
        clampedRect = clampedRect,
    )
}

/**
 * Runs the crop completion transition: marks encoding as in progress, prepares
 * and publishes the scaled bitmap and payload, and rolls the holder back with
 * a failure toast when any step throws.
 */
internal suspend fun completeRunCleanupCropPayload(
    context: Context,
    editFlow: RunCleanupAndroidEditFlow,
    sourceUri: Uri?,
    bitmap: Bitmap,
    rect: AndroidRect,
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    currentWidth: Int,
    currentHeight: Int,
    saveFailedMessage: String,
    unknownErrorMessage: String,
) {
    try {
        editFlow.beginEncodingBaseImage()
        publishRunCleanupCropPayload(
            context = context,
            editFlow = editFlow,
            sourceUri = sourceUri,
            bitmap = bitmap,
            rect = rect,
            usesFixedCanvas = usesFixedCanvas,
            aspectRatio = aspectRatio,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
        )
    } catch (e: Exception) {
        withContext(Dispatchers.Main) {
            showRunCleanupActionErrorToast(
                context = context,
                template = saveFailedMessage,
                causeMessage = e.message,
                unknownErrorMessage = unknownErrorMessage,
            )
            editFlow.onCropFailed()
        }
    }
}

/**
 * Resolves the crop target, re-decodes the region, scales to the aspect target,
 * publishes the display bitmap to state on the main thread, and writes the
 * padded/encoded payload to tmp.txt.
 */
internal suspend fun publishRunCleanupCropPayload(
    context: Context,
    editFlow: RunCleanupAndroidEditFlow,
    sourceUri: Uri?,
    bitmap: Bitmap,
    rect: AndroidRect,
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    currentWidth: Int,
    currentHeight: Int,
) {
    val aspectTarget = resolveRunPromptHostCropSize(
        usesFixedCanvas = usesFixedCanvas,
        aspectRatio = aspectRatio,
        currentWidth = currentWidth,
        currentHeight = currentHeight,
    )
    val targetW = aspectTarget.first
    val targetH = aspectTarget.second

    val decoded = decodeRunCleanupCropBitmap(
        context = context,
        sourceUri = sourceUri,
        fallbackBitmap = bitmap,
        rect = rect,
    )
    val scaled = scaleRunCleanupCropBitmap(decoded.bitmap, targetW, targetH)
    val payload = if (
        runCleanupNeedsCanvasPad(scaled.width, scaled.height, currentWidth, currentHeight)
    ) {
        bitmapToBase64Png(padBitmapToCanvas(scaled, currentWidth, currentHeight))
    } else {
        bitmapToBase64Png(scaled)
    }

    withContext(Dispatchers.Main) {
        editFlow.onCropImageReady(bitmap = scaled, rect = decoded.clampedRect)
    }

    val tmpFile = File(context.filesDir, "tmp.txt")
    tmpFile.writeText(payload)
    editFlow.markBaseImageEncoded()
}

private suspend fun scaleRunCleanupCropBitmap(
    sourceBitmap: Bitmap,
    targetWidth: Int,
    targetHeight: Int,
): Bitmap = withContext(Dispatchers.Default) {
    if (runCleanupNeedsScale(sourceBitmap.width, sourceBitmap.height, targetWidth, targetHeight)) {
        sourceBitmap.scale(targetWidth, targetHeight)
    } else {
        sourceBitmap
    }
}
