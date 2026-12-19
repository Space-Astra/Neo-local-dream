package io.github.xororz.localdream.ui.screens.draw

const val MIN_ZOOM_SCALE = 1f
const val MAX_ZOOM_SCALE = 8f
const val MIN_CLONE_RADIUS = 8

data class ImageFit(
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
)

data class PixelPoint(
    val x: Int,
    val y: Int,
)

data class CloneCrop(
    val startX: Int,
    val startY: Int,
    val width: Int,
    val height: Int,
    val scale: Float,
    val offsetX: Float,
    val offsetY: Float,
)

data class ZoomTransform(
    val scale: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
)

/** ContentScale.Fit geometry shared by touch mapping, clone selection and export. */
fun fitImageToViewport(
    viewportWidth: Int,
    viewportHeight: Int,
    bitmapWidth: Int,
    bitmapHeight: Int,
): ImageFit {
    val scale = minOf(viewportWidth.toFloat() / bitmapWidth, viewportHeight.toFloat() / bitmapHeight)
    val offsetX = (viewportWidth - bitmapWidth * scale) / 2f
    val offsetY = (viewportHeight - bitmapHeight * scale) / 2f
    return ImageFit(scale = scale, offsetX = offsetX, offsetY = offsetY)
}

fun mapViewportPointToBitmap(
    pointX: Float,
    pointY: Float,
    viewportWidth: Int,
    viewportHeight: Int,
    bitmapWidth: Int,
    bitmapHeight: Int,
): PixelPoint {
    val fit = fitImageToViewport(viewportWidth, viewportHeight, bitmapWidth, bitmapHeight)
    val x = ((pointX - fit.offsetX) / fit.scale).toInt().coerceIn(0, bitmapWidth - 1)
    val y = ((pointY - fit.offsetY) / fit.scale).toInt().coerceIn(0, bitmapHeight - 1)
    return PixelPoint(x = x, y = y)
}

fun cloneSelectionCrop(
    pointX: Float,
    pointY: Float,
    viewportWidth: Int,
    viewportHeight: Int,
    bitmapWidth: Int,
    bitmapHeight: Int,
    brushSize: Float,
): CloneCrop? {
    val fit = fitImageToViewport(viewportWidth, viewportHeight, bitmapWidth, bitmapHeight)
    val center = mapViewportPointToBitmap(
        pointX = pointX,
        pointY = pointY,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        bitmapWidth = bitmapWidth,
        bitmapHeight = bitmapHeight,
    )
    val radius = (brushSize / fit.scale / 2f).toInt().coerceIn(MIN_CLONE_RADIUS, bitmapWidth)
    val startX = (center.x - radius).coerceIn(0, bitmapWidth - 1)
    val startY = (center.y - radius).coerceIn(0, bitmapHeight - 1)
    val endX = (center.x + radius).coerceIn(0, bitmapWidth)
    val endY = (center.y + radius).coerceIn(0, bitmapHeight)
    val width = endX - startX
    val height = endY - startY
    if (width <= 0 || height <= 0) return null
    return CloneCrop(
        startX = startX,
        startY = startY,
        width = width,
        height = height,
        scale = fit.scale,
        offsetX = fit.offsetX,
        offsetY = fit.offsetY,
    )
}

fun computeZoomTransform(
    current: ZoomTransform,
    panX: Float,
    panY: Float,
    zoom: Float,
): ZoomTransform {
    // Pan distance is measured in screen pixels, so convert it with the
    // pre-gesture scale; drop the offset once fully zoomed back out.
    val panInViewportX = panX * current.scale
    val panInViewportY = panY * current.scale
    val newScale = (current.scale * zoom).coerceIn(MIN_ZOOM_SCALE, MAX_ZOOM_SCALE)
    return if (newScale > 1f) {
        ZoomTransform(
            scale = newScale,
            offsetX = current.offsetX + panInViewportX,
            offsetY = current.offsetY + panInViewportY,
        )
    } else {
        ZoomTransform(scale = newScale, offsetX = 0f, offsetY = 0f)
    }
}
