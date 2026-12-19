package io.github.xororz.localdream.ui.screens.inpaint

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InpaintGeometryTest {
    @Test
    fun computeFittedImageRect_fitsAndCentersByAspectRatio() {
        val exact = computeFittedImageRect(1000f, 500f, 400, 200)
        assertEquals(0f, exact.left, 0.001f)
        assertEquals(0f, exact.top, 0.001f)
        assertEquals(1000f, exact.right, 0.001f)
        assertEquals(500f, exact.bottom, 0.001f)

        // Square image in a wide box: height-limited, pillarboxed left/right.
        val wideBox = computeFittedImageRect(1000f, 500f, 200, 200)
        assertEquals(250f, wideBox.left, 0.001f)
        assertEquals(0f, wideBox.top, 0.001f)
        assertEquals(750f, wideBox.right, 0.001f)
        assertEquals(500f, wideBox.bottom, 0.001f)

        // Landscape image in a tall box: width-limited, letterboxed top/bottom.
        val tallBox = computeFittedImageRect(500f, 1000f, 400, 200)
        assertEquals(0f, tallBox.left, 0.001f)
        assertEquals(375f, tallBox.top, 0.001f)
        assertEquals(500f, tallBox.right, 0.001f)
        assertEquals(625f, tallBox.bottom, 0.001f)
    }

    @Test
    fun mapCanvasToImagePoint_mapsAndClampsWithinTolerance() {
        val rect = Rect(100f, 50f, 300f, 250f)
        assertNull(mapCanvasToImagePoint(Offset(200f, 150f), null, 12f, 400, 400))

        val center = mapCanvasToImagePoint(Offset(200f, 150f), rect, 12f, 400, 400)
        assertEquals(200f, center!!.x, 0.001f)
        assertEquals(200f, center.y, 0.001f)

        val topLeft = mapCanvasToImagePoint(Offset(100f, 50f), rect, 12f, 400, 400)
        assertEquals(0f, topLeft!!.x, 0.001f)
        assertEquals(0f, topLeft.y, 0.001f)

        // Inside the tolerance band outside the right/bottom edges -> clamped to 1.0.
        val clamped = mapCanvasToImagePoint(Offset(305f, 260f), rect, 12f, 400, 400)
        assertEquals(400f, clamped!!.x, 0.001f)
        assertEquals(400f, clamped.y, 0.001f)

        // Beyond the tolerance band -> ignored.
        assertNull(mapCanvasToImagePoint(Offset(313f, 150f), rect, 12f, 400, 400))
        assertNull(mapCanvasToImagePoint(Offset(200f, 37f), rect, 12f, 400, 400))
    }

    @Test
    fun brushSizeToImagePixels_scalesByDisplayedRectAndClampsToMinimum() {
        val rect = Rect(0f, 0f, 200f, 200f)
        assertEquals(40f, brushSizeToImagePixels(10f, 2f, rect, 400), 0.001f)
        assertEquals(30f, brushSizeToImagePixels(30f, 2f, null, 400), 0.001f)

        // Displayed much larger than the source -> clamped to at least one pixel.
        val zoomedIn = Rect(0f, 0f, 4000f, 4000f)
        assertEquals(1f, brushSizeToImagePixels(5f, 1f, zoomedIn, 100), 0.001f)

        // Zero-width rect falls back to density scale.
        val degenerate = Rect(10f, 10f, 10f, 100f)
        assertEquals(20f, brushSizeToImagePixels(10f, 2f, degenerate, 400), 0.001f)
    }

    @Test
    fun canvasToContentPoint_invertsGraphicsLayerTransform() {
        val point = canvasToContentPoint(
            canvasPoint = Offset(220f, 390f),
            scale = 2f,
            offsetX = 20f,
            offsetY = -10f,
            pivotX = 100f,
            pivotY = 200f,
        )
        assertEquals(150f, point.x, 0.001f)
        assertEquals(300f, point.y, 0.001f)

        val identity = canvasToContentPoint(Offset(42f, 77f), 1f, 0f, 0f, 100f, 200f)
        assertEquals(42f, identity.x, 0.001f)
        assertEquals(77f, identity.y, 0.001f)
    }

    @Test
    fun computeZoomPanUpdate_pinchesAroundCentroid() {
        val update = computeZoomPanUpdate(
            prevPointers = listOf(Offset(150f, 400f), Offset(250f, 400f)),
            currentPointers = listOf(Offset(100f, 400f), Offset(300f, 400f)),
            scale = 1f,
            offsetX = 0f,
            offsetY = 0f,
            containerWidth = 400f,
            containerHeight = 800f,
        )
        assertEquals(2f, update.scale, 0.001f)
        assertEquals(0f, update.offsetX, 0.001f)
        assertEquals(0f, update.offsetY, 0.001f)
    }

    @Test
    fun computeZoomPanUpdate_clampsScaleToFive() {
        val update = computeZoomPanUpdate(
            prevPointers = listOf(Offset(100f, 400f), Offset(200f, 400f)),
            currentPointers = listOf(Offset(0f, 400f), Offset(600f, 400f)),
            scale = 2f,
            offsetX = 0f,
            offsetY = 0f,
            containerWidth = 400f,
            containerHeight = 800f,
        )
        assertEquals(5f, update.scale, 0.001f)
        assertEquals(0f, update.offsetX, 0.001f)
        assertEquals(0f, update.offsetY, 0.001f)
    }

    @Test
    fun computeZoomPanUpdate_purePanKeepsScaleAndAddsCentroidDelta() {
        val update = computeZoomPanUpdate(
            prevPointers = listOf(Offset(100f, 100f), Offset(200f, 100f)),
            currentPointers = listOf(Offset(130f, 140f), Offset(230f, 140f)),
            scale = 2f,
            offsetX = 5f,
            offsetY = -7f,
            containerWidth = 400f,
            containerHeight = 800f,
        )
        assertEquals(2f, update.scale, 0.001f)
        assertEquals(35f, update.offsetX, 0.001f)
        assertEquals(33f, update.offsetY, 0.001f)
    }

    @Test
    fun computeZoomPanUpdate_smallPreviousSpreadDoesNotZoom() {
        val update = computeZoomPanUpdate(
            prevPointers = listOf(Offset(100f, 100f), Offset(104f, 103f)),
            currentPointers = listOf(Offset(70f, 101.5f), Offset(134f, 101.5f)),
            scale = 1.5f,
            offsetX = 10f,
            offsetY = 20f,
            containerWidth = 400f,
            containerHeight = 800f,
        )
        assertEquals(1.5f, update.scale, 0.001f)
        assertEquals(10f, update.offsetX, 0.001f)
        assertEquals(20f, update.offsetY, 0.001f)
    }

    @Test
    fun inpaintViewTransform_isIdentityOnlyAtDefaultValues() {
        assertTrue(InpaintViewTransform().isIdentity)
        assertFalse(InpaintViewTransform(scale = 1.5f).isIdentity)
        assertFalse(InpaintViewTransform(offsetX = 0.5f).isIdentity)
        assertFalse(InpaintViewTransform(offsetY = -0.5f).isIdentity)
    }
}
