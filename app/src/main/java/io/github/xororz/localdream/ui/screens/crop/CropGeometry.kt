package io.github.xororz.localdream.ui.screens.crop

import kotlin.math.max
import kotlin.math.roundToInt

/** Crop frame in viewport pixels (centered, fixed aspect ratio). */
data class CropFrame(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

/** Integer crop rectangle in source-bitmap pixels. */
data class CropRectPx(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int,
)

/**
 * Largest centered rectangle with aspect [targetAspect] (width / height) that
 * fits inside the viewport minus [padding] on every side.
 */
fun computeCropFrame(
    viewportWidth: Float,
    viewportHeight: Float,
    targetAspect: Float,
    padding: Float,
): CropFrame {
    val safeW = (viewportWidth - 2f * padding).coerceAtLeast(1f)
    val safeH = (viewportHeight - 2f * padding).coerceAtLeast(1f)
    val aspect = if (targetAspect > 0f && targetAspect.isFinite()) targetAspect else 1f
    val frameW: Float
    val frameH: Float
    if (safeW / safeH > aspect) {
        frameH = safeH
        frameW = safeH * aspect
    } else {
        frameW = safeW
        frameH = safeW / aspect
    }
    val cx = viewportWidth / 2f
    val cy = viewportHeight / 2f
    return CropFrame(cx - frameW / 2f, cy - frameH / 2f, cx + frameW / 2f, cy + frameH / 2f)
}

/** Scale at which the image exactly covers the frame (before user zoom). */
fun coverScale(imageWidth: Int, imageHeight: Int, frameWidth: Float, frameHeight: Float): Float {
    require(imageWidth > 0 && imageHeight > 0)
    return max(frameWidth / imageWidth, frameHeight / imageHeight)
}

/**
 * Clamps pan (viewport pixels) so the scaled image side keeps covering the
 * frame side. When the side only just covers the frame, pan is forced to 0.
 */
fun clampCropPan(pan: Float, scaledImageSide: Float, frameSide: Float): Float {
    val limit = ((scaledImageSide - frameSide) / 2f).coerceAtLeast(0f)
    return pan.coerceIn(-limit, limit)
}

/**
 * Maps the on-screen frame back to source pixels.
 *
 * [baseScale] comes from [coverScale]; [zoom] >= 1 multiplies it; [panX]/[panY]
 * shift the scaled image in viewport pixels. The result is clamped to the
 * bitmap bounds and is always at least 1x1 pixel.
 */
fun computeCropRectPx(
    imageWidth: Int,
    imageHeight: Int,
    frame: CropFrame,
    baseScale: Float,
    zoom: Float,
    panX: Float,
    panY: Float,
): CropRectPx {
    val effective = baseScale * zoom
    val scaledW = imageWidth * effective
    val scaledH = imageHeight * effective
    val originX = frame.centerX - scaledW / 2f + panX
    val originY = frame.centerY - scaledH / 2f + panY
    val left = ((frame.left - originX) / effective).roundToInt().coerceIn(0, imageWidth - 1)
    val top = ((frame.top - originY) / effective).roundToInt().coerceIn(0, imageHeight - 1)
    val right = ((frame.right - originX) / effective).roundToInt()
        .coerceIn(left + 1, imageWidth)
    val bottom = ((frame.bottom - originY) / effective).roundToInt()
        .coerceIn(top + 1, imageHeight)
    return CropRectPx(left = left, top = top, width = right - left, height = bottom - top)
}
