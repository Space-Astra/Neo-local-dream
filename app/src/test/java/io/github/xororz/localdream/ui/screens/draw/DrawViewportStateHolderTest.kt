package io.github.xororz.localdream.ui.screens.draw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawViewportStateHolderTest {
    @Test
    fun defaults_haveNoViewportAndIdentityZoom() {
        val holder = DrawViewportStateHolder()
        assertEquals(0, holder.width)
        assertEquals(0, holder.height)
        assertFalse(holder.hasViewport)
        assertEquals(1f, holder.zoomScale, 0.0001f)
        assertEquals(0f, holder.zoomOffsetX, 0.0001f)
        assertEquals(0f, holder.zoomOffsetY, 0.0001f)
        assertEquals(0f, holder.previewOffsetX, 0.0001f)
        assertEquals(0f, holder.previewOffsetY, 0.0001f)
        assertFalse(holder.isOffsetInitialized)
    }

    @Test
    fun onViewportMeasured_centersPreviewOnlyOnFirstNonZeroWidth() {
        val holder = DrawViewportStateHolder()
        holder.onViewportMeasured(400, 800)
        assertTrue(holder.hasViewport)
        assertEquals(400, holder.width)
        assertEquals(800, holder.height)
        assertTrue(holder.isOffsetInitialized)
        assertEquals(200f, holder.previewOffsetX, 0.0001f)
        assertEquals(400f, holder.previewOffsetY, 0.0001f)

        holder.movePreviewBy(50f, -20f)
        assertEquals(250f, holder.previewOffsetX, 0.0001f)
        assertEquals(380f, holder.previewOffsetY, 0.0001f)

        // Later layouts update the viewport size but keep the user's preview position.
        holder.onViewportMeasured(600, 900)
        assertEquals(600, holder.width)
        assertEquals(900, holder.height)
        assertEquals(250f, holder.previewOffsetX, 0.0001f)
        assertEquals(380f, holder.previewOffsetY, 0.0001f)
    }

    @Test
    fun onViewportMeasured_ignoresZeroWidthUntilFirstRealLayout() {
        val holder = DrawViewportStateHolder()
        holder.onViewportMeasured(0, 800)
        assertTrue(holder.hasViewport)
        assertEquals(0, holder.width)
        assertEquals(800, holder.height)
        assertFalse(holder.isOffsetInitialized)
        assertEquals(0f, holder.previewOffsetX, 0.0001f)
        assertEquals(0f, holder.previewOffsetY, 0.0001f)

        holder.onViewportMeasured(300, 500)
        assertTrue(holder.isOffsetInitialized)
        assertEquals(150f, holder.previewOffsetX, 0.0001f)
        assertEquals(250f, holder.previewOffsetY, 0.0001f)
    }

    @Test
    fun onZoomGesture_appliesViewportMathAndAccumulatesState() {
        val holder = DrawViewportStateHolder()
        holder.onViewportMeasured(400, 800)

        holder.onZoomGesture(panX = 10f, panY = -5f, zoom = 2f)
        assertEquals(2f, holder.zoomScale, 0.0001f)
        assertEquals(10f, holder.zoomOffsetX, 0.0001f)
        assertEquals(-5f, holder.zoomOffsetY, 0.0001f)

        holder.onZoomGesture(panX = 5f, panY = 5f, zoom = 1.5f)
        assertEquals(3f, holder.zoomScale, 0.0001f)
        assertEquals(20f, holder.zoomOffsetX, 0.0001f)
        assertEquals(5f, holder.zoomOffsetY, 0.0001f)

        // Zooming past the upper bound clamps to 8, zooming out past 1 clamps to 1.
        holder.onZoomGesture(panX = 0f, panY = 0f, zoom = 10f)
        assertEquals(MAX_ZOOM_SCALE, holder.zoomScale, 0.0001f)
        holder.onZoomGesture(panX = 3f, panY = 4f, zoom = 0.01f)
        assertEquals(MIN_ZOOM_SCALE, holder.zoomScale, 0.0001f)
        assertEquals(0f, holder.zoomOffsetX, 0.0001f)
        assertEquals(0f, holder.zoomOffsetY, 0.0001f)
    }

    @Test
    fun setPreviewAndResetForClear_recenterAndRestoreZoom() {
        val holder = DrawViewportStateHolder()
        holder.onViewportMeasured(400, 800)
        holder.onZoomGesture(panX = 10f, panY = 20f, zoom = 2f)
        holder.setPreview(30f, 40f)
        assertEquals(30f, holder.previewOffsetX, 0.0001f)
        assertEquals(40f, holder.previewOffsetY, 0.0001f)

        holder.resetForClear()
        assertEquals(1f, holder.zoomScale, 0.0001f)
        assertEquals(0f, holder.zoomOffsetX, 0.0001f)
        assertEquals(0f, holder.zoomOffsetY, 0.0001f)
        assertEquals(200f, holder.previewOffsetX, 0.0001f)
        assertEquals(400f, holder.previewOffsetY, 0.0001f)
    }
}
