package io.github.xororz.localdream.ui.screens.draw

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Canvas viewport geometry and gesture state: measured size, zoom transform and
 * the brush preview position. The preview starts at the viewport center once
 * the first non-empty layout arrives and is preserved across later layouts.
 */
@Stable
class DrawViewportStateHolder {
    var width by mutableStateOf(0)
        private set
    var height by mutableStateOf(0)
        private set
    var hasViewport by mutableStateOf(false)
        private set
    var zoomScale by mutableStateOf(1f)
        private set
    var zoomOffsetX by mutableStateOf(0f)
        private set
    var zoomOffsetY by mutableStateOf(0f)
        private set
    var previewOffsetX by mutableStateOf(0f)
        private set
    var previewOffsetY by mutableStateOf(0f)
        private set
    var isOffsetInitialized by mutableStateOf(false)
        private set

    fun onViewportMeasured(viewportWidth: Int, viewportHeight: Int) {
        hasViewport = true
        width = viewportWidth
        height = viewportHeight
        if (!isOffsetInitialized && viewportWidth > 0) {
            previewOffsetX = viewportWidth / 2f
            previewOffsetY = viewportHeight / 2f
            isOffsetInitialized = true
        }
    }

    fun onZoomGesture(panX: Float, panY: Float, zoom: Float) {
        val next = computeZoomTransform(
            current = ZoomTransform(scale = zoomScale, offsetX = zoomOffsetX, offsetY = zoomOffsetY),
            panX = panX,
            panY = panY,
            zoom = zoom,
        )
        zoomScale = next.scale
        zoomOffsetX = next.offsetX
        zoomOffsetY = next.offsetY
    }

    fun movePreviewBy(deltaX: Float, deltaY: Float) {
        previewOffsetX += deltaX
        previewOffsetY += deltaY
    }

    fun setPreview(x: Float, y: Float) {
        previewOffsetX = x
        previewOffsetY = y
    }

    fun resetForClear() {
        zoomScale = 1f
        zoomOffsetX = 0f
        zoomOffsetY = 0f
        if (hasViewport) {
            previewOffsetX = width / 2f
            previewOffsetY = height / 2f
        }
    }
}
