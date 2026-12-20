package io.github.xororz.localdream.ui.screens.modelrun

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Integer pixel rectangle used by the pure image-edit planning helpers. */
internal data class RunCleanupPixelRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
) {
    val width: Int get() = right - left
    val height: Int get() = bottom - top
}

/**
 * Snap tolerance for a confirmed crop rect: roughly two density-independent
 * pixels, never below one pixel.
 */
internal fun runCleanupCropSnapTolerance(density: Float): Int = (2f * density).roundToInt().coerceAtLeast(1)

/**
 * Clamps a requested crop rectangle into the decoded image bounds. Returns null
 * when no positive-area region remains, so callers fall back to the preview
 * bitmap instead of asking the decoder for an empty region.
 */
internal fun clampRunCleanupCropRect(
    rect: RunCleanupPixelRect,
    imageWidth: Int,
    imageHeight: Int,
): RunCleanupPixelRect? {
    val safeLeft = rect.left.coerceAtLeast(0)
    val safeTop = rect.top.coerceAtLeast(0)
    val safeRight = rect.right.coerceAtMost(imageWidth)
    val safeBottom = rect.bottom.coerceAtMost(imageHeight)
    if (safeRight <= safeLeft || safeBottom <= safeTop) return null
    return RunCleanupPixelRect(
        left = safeLeft,
        top = safeTop,
        right = safeRight,
        bottom = safeBottom,
    )
}

/** True when either side differs from the target size. */
internal fun runCleanupNeedsScale(
    width: Int,
    height: Int,
    targetWidth: Int,
    targetHeight: Int,
): Boolean = width != targetWidth || height != targetHeight

/** True when the bitmap must be padded onto the upload canvas. */
internal fun runCleanupNeedsCanvasPad(
    width: Int,
    height: Int,
    canvasWidth: Int,
    canvasHeight: Int,
): Boolean = width != canvasWidth || height != canvasHeight

/**
 * Plans the centered crop that brings a source image to the target aspect.
 * Returns null when the source already matches the aspect within 1e-3, meaning
 * the caller should use the source bitmap as-is without copying it.
 */
internal fun planRunCleanupCenterCrop(
    sourceWidth: Int,
    sourceHeight: Int,
    targetWidth: Int,
    targetHeight: Int,
): RunCleanupPixelRect? {
    val srcRatio = sourceWidth.toFloat() / sourceHeight.toFloat()
    val dstRatio = targetWidth.toFloat() / targetHeight.toFloat()
    if (abs(srcRatio - dstRatio) < 1e-3f) return null
    val (cropW, cropH) = if (srcRatio > dstRatio) {
        Pair((sourceHeight * dstRatio).toInt(), sourceHeight)
    } else {
        Pair(sourceWidth, (sourceWidth / dstRatio).toInt())
    }
    val cx = (sourceWidth - cropW) / 2
    val cy = (sourceHeight - cropH) / 2
    return RunCleanupPixelRect(cx, cy, cx + cropW, cy + cropH)
}

/** Downscaled dimensions for a picked native-edit reference. */
internal data class RunCleanupReferenceTargetSize(
    val width: Int,
    val height: Int,
)

/**
 * Plans the reference downscale to about one megapixel. Returns null when the
 * source already fits within [maxPixels], meaning no target size override is
 * needed. Both sides stay at least one pixel after rounding.
 */
internal fun planRunCleanupReferenceDownscale(
    width: Int,
    height: Int,
    maxPixels: Long = 1024L * 1024L,
): RunCleanupReferenceTargetSize? {
    val pixels = width.toLong() * height.toLong()
    if (pixels <= maxPixels) return null
    val scale = sqrt(maxPixels.toDouble() / pixels.toDouble())
    return RunCleanupReferenceTargetSize(
        width = (width * scale).roundToInt().coerceAtLeast(1),
        height = (height * scale).roundToInt().coerceAtLeast(1),
    )
}

/**
 * Formats an action failure toast from its template, preferring the cause's
 * message and falling back to the localized unknown-error text.
 */
internal fun formatRunCleanupActionError(
    template: String,
    causeMessage: String?,
    unknownErrorMessage: String,
): String = template.format(causeMessage ?: unknownErrorMessage)
