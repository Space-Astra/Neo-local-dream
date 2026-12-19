package io.github.xororz.localdream.ui.screens.inpaint

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.max
import kotlin.math.sqrt

/** Touch slack (dp) around the displayed image that still counts as painting. */
const val INPAINT_TOUCH_TOLERANCE_DP = 5f

const val INPAINT_MIN_SCALE = 1f
const val INPAINT_MAX_SCALE = 5f

private const val MIN_ZOOM_SPREAD = 10f

/** Transform applied to the image/mask layer by pinch-zoom and two-finger pan. */
data class InpaintViewTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
) {
    val isIdentity: Boolean
        get() = scale == 1f && offsetX == 0f && offsetY == 0f
}

/** Largest centered rect with the bitmap's aspect ratio that fits in the viewport. */
fun computeFittedImageRect(
    containerWidth: Float,
    containerHeight: Float,
    imageWidth: Int,
    imageHeight: Int,
): Rect {
    val originalAspect = imageWidth.toFloat() / imageHeight.toFloat()
    val boxAspect = containerWidth / containerHeight
    val scaledWidth: Float
    val scaledHeight: Float
    if (originalAspect > boxAspect) {
        scaledWidth = containerWidth
        scaledHeight = containerWidth / originalAspect
    } else {
        scaledHeight = containerHeight
        scaledWidth = containerHeight * originalAspect
    }
    val left = (containerWidth - scaledWidth) / 2f
    val top = (containerHeight - scaledHeight) / 2f
    return Rect(left, top, left + scaledWidth, top + scaledHeight)
}

/**
 * Maps a canvas-space point to source-bitmap pixels. Points outside [imageRect] but within
 * [touchTolerancePx] are clamped to the nearest edge; anything further away returns null.
 */
fun mapCanvasToImagePoint(
    canvasPoint: Offset,
    imageRect: Rect?,
    touchTolerancePx: Float,
    imageWidth: Int,
    imageHeight: Int,
): Offset? {
    val rect = imageRect ?: return null
    if (!rect.contains(canvasPoint)) {
        if (canvasPoint.x < rect.left - touchTolerancePx ||
            canvasPoint.x > rect.right + touchTolerancePx ||
            canvasPoint.y < rect.top - touchTolerancePx ||
            canvasPoint.y > rect.bottom + touchTolerancePx
        ) {
            return null
        }
    }
    val clampedX = canvasPoint.x.coerceIn(rect.left, rect.right)
    val clampedY = canvasPoint.y.coerceIn(rect.top, rect.bottom)
    val relativeX = (clampedX - rect.left) / rect.width
    val relativeY = (clampedY - rect.top) / rect.height
    return Offset(
        relativeX * imageWidth,
        relativeY * imageHeight,
    )
}

/**
 * Converts a brush size in dp to source-image pixels for the currently displayed rect.
 * Falls back to the raw dp value before the image rect has been measured.
 */
fun brushSizeToImagePixels(
    brushSizeDp: Float,
    screenDensity: Float,
    imageRect: Rect?,
    originalWidth: Int,
): Float {
    val rect = imageRect ?: return brushSizeDp
    val brushSizeInScreenPx = brushSizeDp * screenDensity
    val scale = if (rect.width > 0f) originalWidth.toFloat() / rect.width else 1f
    return max(1f, brushSizeInScreenPx * scale)
}

/** Undoes the graphicsLayer transform for a touch given in container coordinates. */
fun canvasToContentPoint(
    canvasPoint: Offset,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    pivotX: Float,
    pivotY: Float,
): Offset = Offset(
    (canvasPoint.x - offsetX - pivotX) / scale + pivotX,
    (canvasPoint.y - offsetY - pivotY) / scale + pivotY,
)

/**
 * Computes the clamped zoom and pan for a two-pointer move. The focal point is the current
 * centroid; pointer positions are in container pixels.
 */
fun computeZoomPanUpdate(
    prevPointers: List<Offset>,
    currentPointers: List<Offset>,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    containerWidth: Float,
    containerHeight: Float,
): InpaintViewTransform {
    val prevCentroid = centroid(prevPointers)
    val currCentroid = centroid(currentPointers)
    val prevSpread = pointerSpread(prevPointers)
    val currSpread = pointerSpread(currentPointers)

    val zoomFactor = if (prevSpread > MIN_ZOOM_SPREAD) currSpread / prevSpread else 1f
    val panDelta = currCentroid - prevCentroid

    val newScale = (scale * zoomFactor).coerceIn(INPAINT_MIN_SCALE, INPAINT_MAX_SCALE)
    val effectiveZoom = newScale / scale

    val pivotX = containerWidth / 2f
    val pivotY = containerHeight / 2f
    val newOffsetX =
        (currCentroid.x - pivotX) * (1f - effectiveZoom) + offsetX * effectiveZoom + panDelta.x
    val newOffsetY =
        (currCentroid.y - pivotY) * (1f - effectiveZoom) + offsetY * effectiveZoom + panDelta.y

    return InpaintViewTransform(newScale, newOffsetX, newOffsetY)
}

private fun centroid(points: List<Offset>): Offset = Offset(
    points.map { it.x }.average().toFloat(),
    points.map { it.y }.average().toFloat(),
)

private fun pointerSpread(points: List<Offset>): Float {
    if (points.size < 2) return 0f
    val dx = points[0].x - points[1].x
    val dy = points[0].y - points[1].y
    return sqrt(dx * dx + dy * dy)
}
