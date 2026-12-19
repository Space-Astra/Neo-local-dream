package io.github.xororz.localdream.ui.screens.draw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class DrawViewportMathTest {
    @Test
    fun fitImageToViewport_matchesContentScaleFitGeometry() {
        val exact = fitImageToViewport(1000, 500, 400, 200)
        assertEquals(2.5f, exact.scale, 0.0001f)
        assertEquals(0f, exact.offsetX, 0.0001f)
        assertEquals(0f, exact.offsetY, 0.0001f)

        // Square bitmap in a wide viewport: height-limited, pillarboxed left/right.
        val pillarboxed = fitImageToViewport(1000, 500, 200, 200)
        assertEquals(2.5f, pillarboxed.scale, 0.0001f)
        assertEquals(250f, pillarboxed.offsetX, 0.0001f)
        assertEquals(0f, pillarboxed.offsetY, 0.0001f)

        // Landscape bitmap in a tall viewport: width-limited, letterboxed top/bottom.
        val letterboxed = fitImageToViewport(500, 1000, 400, 200)
        assertEquals(1.25f, letterboxed.scale, 0.0001f)
        assertEquals(0f, letterboxed.offsetX, 0.0001f)
        assertEquals(375f, letterboxed.offsetY, 0.0001f)
    }

    @Test
    fun mapViewportPointToBitmap_mapsLetterboxedPointsAndClampsToEdges() {
        assertEquals(
            PixelPoint(200, 100),
            mapViewportPointToBitmap(
                pointX = 500f,
                pointY = 250f,
                viewportWidth = 1000,
                viewportHeight = 500,
                bitmapWidth = 400,
                bitmapHeight = 200,
            ),
        )

        // Pillarboxed square image: top-left and bottom-right image edges.
        assertEquals(
            PixelPoint(0, 0),
            mapViewportPointToBitmap(250f, 0f, 1000, 500, 200, 200),
        )
        assertEquals(
            PixelPoint(199, 199),
            mapViewportPointToBitmap(750f, 500f, 1000, 500, 200, 200),
        )

        // Points in the bars or outside the viewport clamp to the nearest pixel.
        assertEquals(
            PixelPoint(0, 0),
            mapViewportPointToBitmap(-50f, -50f, 1000, 500, 200, 200),
        )
        assertEquals(
            PixelPoint(0, 100),
            mapViewportPointToBitmap(100f, 250f, 1000, 500, 200, 200),
        )
        assertEquals(
            PixelPoint(199, 199),
            mapViewportPointToBitmap(2000f, 900f, 1000, 500, 200, 200),
        )
    }

    @Test
    fun cloneSelectionCrop_centersScaledSquareAndClampsToBitmapBounds() {
        val center = cloneSelectionCrop(
            pointX = 500f,
            pointY = 250f,
            viewportWidth = 1000,
            viewportHeight = 500,
            bitmapWidth = 400,
            bitmapHeight = 200,
            brushSize = 60f,
        )
        assertNotNull(center)
        // scale 2.5, radius = (60 / 2.5 / 2) = 12 bitmap pixels around (200, 100).
        assertEquals(CloneCrop(188, 88, 24, 24, 2.5f, 0f, 0f), center)

        // Corner: the crop is clipped at the bitmap's top-left, not the far edge.
        val corner = cloneSelectionCrop(0f, 0f, 1000, 500, 400, 200, 60f)
        assertEquals(CloneCrop(0, 0, 12, 12, 2.5f, 0f, 0f), corner)

        // Far edge: touch coordinates clamp to the last pixel before cropping.
        val farEdge = cloneSelectionCrop(1000f, 500f, 1000, 500, 400, 200, 60f)
        assertEquals(CloneCrop(387, 187, 13, 13, 2.5f, 0f, 0f), farEdge)

        // Very small brushes still use the minimum 8px bitmap radius.
        val tiny = cloneSelectionCrop(500f, 250f, 1000, 500, 400, 200, 1f)
        assertEquals(CloneCrop(192, 92, 16, 16, 2.5f, 0f, 0f), tiny)
    }

    @Test
    fun cloneSelectionCrop_carriesLetterboxOffsetForShaderPlacement() {
        val crop = cloneSelectionCrop(
            pointX = 500f,
            pointY = 250f,
            viewportWidth = 1000,
            viewportHeight = 500,
            bitmapWidth = 200,
            bitmapHeight = 200,
            brushSize = 60f,
        )
        // scale 2.5 with 250px pillarbox bars; center maps to pixel (100, 100).
        assertEquals(CloneCrop(88, 88, 24, 24, 2.5f, 250f, 0f), crop)
    }

    @Test
    fun cloneSelectionCrop_hugeBrushClampsToWholeBitmap() {
        val full = cloneSelectionCrop(500f, 250f, 1000, 500, 400, 200, 10_000f)
        assertEquals(CloneCrop(0, 0, 400, 200, 2.5f, 0f, 0f), full)
    }

    @Test
    fun computeZoomTransform_convertsPanByPreGestureScaleAndAccumulatesOffset() {
        val zoomedIn = computeZoomTransform(
            current = ZoomTransform(scale = 1f, offsetX = 0f, offsetY = 0f),
            panX = 5f,
            panY = -7f,
            zoom = 2f,
        )
        assertEquals(2f, zoomedIn.scale, 0.0001f)
        assertEquals(5f, zoomedIn.offsetX, 0.0001f)
        assertEquals(-7f, zoomedIn.offsetY, 0.0001f)

        val panned = computeZoomTransform(
            current = zoomedIn,
            panX = 10f,
            panY = 4f,
            zoom = 1f,
        )
        assertEquals(2f, panned.scale, 0.0001f)
        assertEquals(25f, panned.offsetX, 0.0001f)
        assertEquals(1f, panned.offsetY, 0.0001f)
    }

    @Test
    fun computeZoomTransform_clampsScaleBetweenOneAndEight() {
        val maxed = computeZoomTransform(
            current = ZoomTransform(scale = 5f, offsetX = 1f, offsetY = 2f),
            panX = 2f,
            panY = -3f,
            zoom = 3f,
        )
        assertEquals(MAX_ZOOM_SCALE, maxed.scale, 0.0001f)
        assertEquals(8f, maxed.scale, 0.0001f)
        // Pan uses the pre-gesture scale (5), even though the new scale clamps to 8.
        assertEquals(11f, maxed.offsetX, 0.0001f)
        assertEquals(-13f, maxed.offsetY, 0.0001f)

        val minZoom = computeZoomTransform(
            current = ZoomTransform(scale = 1f, offsetX = 0f, offsetY = 0f),
            panX = 0f,
            panY = 0f,
            zoom = 0.25f,
        )
        assertEquals(MIN_ZOOM_SCALE, minZoom.scale, 0.0001f)
        assertEquals(1f, minZoom.scale, 0.0001f)
    }

    @Test
    fun computeZoomTransform_dropsOffsetOnceFullyZoomedOut() {
        val zoomedOut = computeZoomTransform(
            current = ZoomTransform(scale = 3f, offsetX = 20f, offsetY = -10f),
            panX = 15f,
            panY = 8f,
            zoom = 0.1f,
        )
        assertEquals(1f, zoomedOut.scale, 0.0001f)
        assertEquals(0f, zoomedOut.offsetX, 0.0001f)
        assertEquals(0f, zoomedOut.offsetY, 0.0001f)

        val stillAtMin = computeZoomTransform(
            current = ZoomTransform(scale = 1f, offsetX = 0f, offsetY = 0f),
            panX = 30f,
            panY = -20f,
            zoom = 0.5f,
        )
        assertEquals(1f, stillAtMin.scale, 0.0001f)
        assertEquals(0f, stillAtMin.offsetX, 0.0001f)
        assertEquals(0f, stillAtMin.offsetY, 0.0001f)
    }
}
