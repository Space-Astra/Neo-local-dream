package io.github.xororz.localdream.ui.screens.crop

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CropSessionRulesTest {
    private val squareFrame = CropFrame(0f, 0f, 600f, 600f)

    @Test
    fun resolveCropTargetAspect_usesPositiveDimensionsAndFallsBackToSquare() {
        assertEquals(2f, resolveCropTargetAspect(400, 200), 0.0001f)
        assertEquals(0.5f, resolveCropTargetAspect(300, 600), 0.0001f)
        assertEquals(1f, resolveCropTargetAspect(0, 600), 0.0001f)
        assertEquals(1f, resolveCropTargetAspect(600, 0), 0.0001f)
        assertEquals(1f, resolveCropTargetAspect(-10, -20), 0.0001f)
    }

    @Test
    fun computeCropViewportFrame_waitsForNonEmptyViewportAndCentersFrame() {
        assertNull(computeCropViewportFrame(0, 600, 1f, 16f))
        assertNull(computeCropViewportFrame(600, 0, 1f, 16f))

        val square = computeCropViewportFrame(600, 600, 1f, 16f)
        assertEquals(16f, square!!.left, 0.001f)
        assertEquals(16f, square.top, 0.001f)
        assertEquals(584f, square.right, 0.001f)
        assertEquals(584f, square.bottom, 0.001f)

        val wide = computeCropViewportFrame(
            viewportWidth = 1000,
            viewportHeight = 500,
            targetAspect = 2f,
            padding = 10f,
        )
        assertEquals(20f, wide!!.left, 0.001f)
        assertEquals(10f, wide.top, 0.001f)
        assertEquals(980f, wide.right, 0.001f)
        assertEquals(490f, wide.bottom, 0.001f)
    }

    @Test
    fun computeCropDecodeTarget_keepsSourcesAtOrBelowLimitUntouched() {
        val landscape = computeCropDecodeTarget(4096, 2731)
        assertEquals(4096, landscape.width)
        assertEquals(2731, landscape.height)
        assertFalse(landscape.shouldResize)

        val exactSquare = computeCropDecodeTarget(4096, 4096)
        assertEquals(4096, exactSquare.width)
        assertEquals(4096, exactSquare.height)
        assertFalse(exactSquare.shouldResize)

        val tiny = computeCropDecodeTarget(64, 32)
        assertEquals(64, tiny.width)
        assertEquals(32, tiny.height)
        assertFalse(tiny.shouldResize)
    }

    @Test
    fun computeCropDecodeTarget_scalesLongSideDownAndPreservesAspect() {
        val landscape = computeCropDecodeTarget(8192, 4096)
        assertTrue(landscape.shouldResize)
        assertEquals(4096, landscape.width)
        assertEquals(2048, landscape.height)

        val rounded = computeCropDecodeTarget(10000, 3333)
        assertTrue(rounded.shouldResize)
        assertEquals(4096, rounded.width)
        assertEquals(1365, rounded.height)

        val portrait = computeCropDecodeTarget(3000, 9000)
        assertTrue(portrait.shouldResize)
        assertEquals(1365, portrait.width)
        assertEquals(4096, portrait.height)
    }

    @Test
    fun computeCropDecodeTarget_clampsTinyScaledSideToOnePixel() {
        val extremePanorama = computeCropDecodeTarget(100_000, 1)
        assertTrue(extremePanorama.shouldResize)
        assertEquals(4096, extremePanorama.width)
        assertEquals(1, extremePanorama.height)

        val customLimit = computeCropDecodeTarget(1000, 1, maxSide = 100)
        assertTrue(customLimit.shouldResize)
        assertEquals(100, customLimit.width)
        assertEquals(1, customLimit.height)
    }

    @Test
    fun computeCropTransformGesture_appliesFocalZoomAndPanInViewportPixels() {
        val zoomed = computeCropTransformGesture(
            currentZoom = 1f,
            currentPanX = 0f,
            currentPanY = 0f,
            centroidX = 350f,
            centroidY = 310f,
            panChangeX = 12f,
            panChangeY = -8f,
            gestureZoom = 2f,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            frame = squareFrame,
        )
        assertEquals(2f, zoomed.zoom, 0.0001f)
        assertEquals(-38f, zoomed.panX, 0.001f)
        assertEquals(-18f, zoomed.panY, 0.001f)

        val panned = computeCropTransformGesture(
            currentZoom = 2f,
            currentPanX = -38f,
            currentPanY = -18f,
            centroidX = 300f,
            centroidY = 300f,
            panChangeX = 100f,
            panChangeY = 20f,
            gestureZoom = 1f,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            frame = squareFrame,
        )
        assertEquals(2f, panned.zoom, 0.0001f)
        assertEquals(62f, panned.panX, 0.001f)
        assertEquals(2f, panned.panY, 0.001f)
    }

    @Test
    fun computeCropTransformGesture_clampsZoomAndClearsPanAtMinimum() {
        val maxed = computeCropTransformGesture(
            currentZoom = 3f,
            currentPanX = 100f,
            currentPanY = -80f,
            centroidX = 300f,
            centroidY = 300f,
            panChangeX = 0f,
            panChangeY = 0f,
            gestureZoom = 10f,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            frame = squareFrame,
        )
        assertEquals(MAX_CROP_ZOOM, maxed.zoom, 0.0001f)
        assertEquals(4f, maxed.zoom, 0.0001f)
        assertEquals(133.3333f, maxed.panX, 0.001f)
        assertEquals(-106.6667f, maxed.panY, 0.001f)

        val zoomedOut = computeCropTransformGesture(
            currentZoom = 3f,
            currentPanX = 100f,
            currentPanY = -80f,
            centroidX = 300f,
            centroidY = 300f,
            panChangeX = 25f,
            panChangeY = -15f,
            gestureZoom = 0.1f,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            frame = squareFrame,
        )
        assertEquals(MIN_CROP_ZOOM, zoomedOut.zoom, 0.0001f)
        assertEquals(0f, zoomedOut.panX, 0.0001f)
        assertEquals(0f, zoomedOut.panY, 0.0001f)

        val atBaseScalePanAttempt = computeCropTransformGesture(
            currentZoom = 1f,
            currentPanX = 0f,
            currentPanY = 0f,
            centroidX = 300f,
            centroidY = 300f,
            panChangeX = 30f,
            panChangeY = 20f,
            gestureZoom = 1f,
            imageWidth = 1000,
            imageHeight = 800,
            baseScale = 0.75f,
            frame = squareFrame,
        )
        assertEquals(1f, atBaseScalePanAttempt.zoom, 0.0001f)
        assertEquals(0f, atBaseScalePanAttempt.panX, 0.0001f)
        assertEquals(0f, atBaseScalePanAttempt.panY, 0.0001f)
    }

    @Test
    fun computeCropDrawMetrics_centersScaledBitmapAndClampsDestinationSize() {
        val centered = computeCropDrawMetrics(
            imageWidth = 1000,
            imageHeight = 800,
            frame = squareFrame,
            baseScale = 0.75f,
            zoom = 1f,
            panX = 0f,
            panY = 0f,
        )
        assertEquals(
            CropDrawMetrics(dstX = -75, dstY = 0, dstWidth = 750, dstHeight = 600),
            centered,
        )

        val moved = computeCropDrawMetrics(
            imageWidth = 1000,
            imageHeight = 800,
            frame = squareFrame,
            baseScale = 0.75f,
            zoom = 2f,
            panX = -38f,
            panY = -18f,
        )
        assertEquals(
            CropDrawMetrics(dstX = -488, dstY = -318, dstWidth = 1500, dstHeight = 1200),
            moved,
        )

        val tiny = computeCropDrawMetrics(
            imageWidth = 1,
            imageHeight = 1,
            frame = squareFrame,
            baseScale = 0.01f,
            zoom = 1f,
            panX = 0f,
            panY = 0f,
        )
        assertEquals(1, tiny.dstWidth)
        assertEquals(1, tiny.dstHeight)
    }

    @Test
    fun cropZoomPercent_roundsToWholePercent() {
        assertEquals(100, cropZoomPercent(1f))
        assertEquals(123, cropZoomPercent(1.234f))
        assertEquals(124, cropZoomPercent(1.239f))
        assertEquals(400, cropZoomPercent(4f))
    }
}
