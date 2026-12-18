package io.github.xororz.localdream.ui.screens.crop

import org.junit.Assert.assertEquals
import org.junit.Test

class CropGeometryTest {
    @Test
    fun computeCropFrame_centersLargestRectangleWithTargetAspectInsidePadding() {
        val square = computeCropFrame(600f, 600f, 1f, 0f)
        assertEquals(0f, square.left, 0.01f)
        assertEquals(0f, square.top, 0.01f)
        assertEquals(600f, square.right, 0.01f)
        assertEquals(600f, square.bottom, 0.01f)

        // Wide viewport with a 4:3 frame: height-limited, horizontally centered.
        val wide = computeCropFrame(1000f, 500f, 4f / 3f, 0f)
        assertEquals(500f * 4f / 3f, wide.width, 0.01f)
        assertEquals(500f, wide.height, 0.01f)
        assertEquals(500f, wide.centerX, 0.01f)
        assertEquals(250f, wide.centerY, 0.01f)

        // Padding shrinks the available box on every side.
        val padded = computeCropFrame(600f, 600f, 1f, 50f)
        assertEquals(500f, padded.width, 0.01f)
        assertEquals(50f, padded.left, 0.01f)
        assertEquals(550f, padded.right, 0.01f)
    }

    @Test
    fun computeCropFrame_fallsBackToSquareForInvalidAspect() {
        val zero = computeCropFrame(400f, 600f, 0f, 0f)
        assertEquals(zero.width, zero.height, 0.01f)
        val nan = computeCropFrame(400f, 600f, Float.NaN, 0f)
        assertEquals(400f, nan.width, 0.01f)
        assertEquals(400f, nan.height, 0.01f)
    }

    @Test
    fun coverScale_fillsFrameOnBothAxes() {
        val scale = coverScale(1000, 800, 600f, 600f)
        assertEquals(0.75f, scale, 0.0001f)
        // 1000*0.75=750 >= 600 and 800*0.75=600 >= 600
        assertEquals(600f, 800 * scale, 0.01f)
        assertEquals(750f, 1000 * scale, 0.01f)
    }

    @Test
    fun clampCropPan_keepsImageCoveringFrame() {
        assertEquals(30f, clampCropPan(30f, 1200f, 600f), 0.001f)
        assertEquals(-300f, clampCropPan(-900f, 1200f, 600f), 0.001f)
        assertEquals(300f, clampCropPan(900f, 1200f, 600f), 0.001f)
        // Only just covering -> pan forced to zero.
        assertEquals(0f, clampCropPan(30f, 600f, 600f), 0.001f)
        assertEquals(0f, clampCropPan(-30f, 500f, 600f), 0.001f)
    }

    @Test
    fun computeCropRectPx_atBaseScaleIsCenteredMaximalAspectCrop() {
        val frame = computeCropFrame(600f, 600f, 1f, 0f)
        val base = coverScale(1000, 800, frame.width, frame.height) // 0.75
        val rect = computeCropRectPx(1000, 800, frame, base, zoom = 1f, panX = 0f, panY = 0f)
        assertEquals(CropRectPx(left = 100, top = 0, width = 800, height = 800), rect)
    }

    @Test
    fun computeCropRectPx_zoomShrinksCropAroundCenter() {
        val frame = computeCropFrame(600f, 600f, 1f, 0f)
        val base = coverScale(1000, 800, frame.width, frame.height)
        val rect = computeCropRectPx(1000, 800, frame, base, zoom = 2f, panX = 0f, panY = 0f)
        assertEquals(CropRectPx(left = 300, top = 200, width = 400, height = 400), rect)
    }

    @Test
    fun computeCropRectPx_panShiftsVisibleWindowOppositeToImageMovement() {
        val frame = computeCropFrame(600f, 600f, 1f, 0f)
        val base = coverScale(1000, 800, frame.width, frame.height)
        // Zoomed 2x, pan image right -> crop window sees the left part.
        val movedRight = computeCropRectPx(1000, 800, frame, base, zoom = 2f, panX = 75f, panY = 0f)
        assertEquals(250, movedRight.left)
        assertEquals(200, movedRight.top)
        assertEquals(400, movedRight.width)
        assertEquals(400, movedRight.height)

        // Pan image down -> crop window sees the upper part.
        val movedDown = computeCropRectPx(1000, 800, frame, base, zoom = 2f, panX = 0f, panY = 60f)
        assertEquals(300, movedDown.left)
        assertEquals(160, movedDown.top)
    }

    @Test
    fun computeCropRectPx_handlesExtremePanAndTinyImagesWithinBounds() {
        val frame = computeCropFrame(600f, 600f, 1f, 0f)
        val base = coverScale(10, 10, frame.width, frame.height)
        val extreme = computeCropRectPx(10, 10, frame, base, zoom = 4f, panX = 99999f, panY = -99999f)
        assert(extreme.left >= 0 && extreme.top >= 0)
        assert(extreme.left + extreme.width <= 10)
        assert(extreme.top + extreme.height <= 10)
        assert(extreme.width >= 1 && extreme.height >= 1)

        // Small non-square image.
        val smallBase = coverScale(50, 30, frame.width, frame.height)
        val small = computeCropRectPx(50, 30, frame, smallBase, zoom = 1f, panX = 0f, panY = 0f)
        assert(small.left >= 0 && small.top >= 0)
        assert(small.left + small.width <= 50)
        assert(small.top + small.height <= 30)
        assert(small.width >= 1 && small.height >= 1)
    }
}
