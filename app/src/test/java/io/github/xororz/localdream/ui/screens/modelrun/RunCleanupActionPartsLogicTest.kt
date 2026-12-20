package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunCleanupActionPartsLogicTest {
    @Test
    fun runCleanupCropSnapTolerance_roundsTwiceDensityAndClampsToOne() {
        assertEquals(1, runCleanupCropSnapTolerance(density = 0f))
        assertEquals(1, runCleanupCropSnapTolerance(density = 0.1f))
        assertEquals(1, runCleanupCropSnapTolerance(density = 0.5f))
        assertEquals(2, runCleanupCropSnapTolerance(density = 1f))
        assertEquals(3, runCleanupCropSnapTolerance(density = 1.5f))
        assertEquals(6, runCleanupCropSnapTolerance(density = 2.75f))
    }

    @Test
    fun clampRunCleanupCropRect_keepsInteriorRectUnchanged() {
        val clamped = clampRunCleanupCropRect(
            rect = RunCleanupPixelRect(left = 10, top = 20, right = 110, bottom = 220),
            imageWidth = 512,
            imageHeight = 512,
        )

        assertEquals(RunCleanupPixelRect(10, 20, 110, 220), clamped)
        assertEquals(100, clamped?.width)
        assertEquals(200, clamped?.height)
    }

    @Test
    fun clampRunCleanupCropRect_clampsEdgesIntoImageBounds() {
        assertEquals(
            RunCleanupPixelRect(0, 0, 50, 60),
            clampRunCleanupCropRect(
                rect = RunCleanupPixelRect(-10, -10, 50, 60),
                imageWidth = 100,
                imageHeight = 80,
            ),
        )
        assertEquals(
            RunCleanupPixelRect(90, 70, 100, 80),
            clampRunCleanupCropRect(
                rect = RunCleanupPixelRect(90, 70, 200, 200),
                imageWidth = 100,
                imageHeight = 80,
            ),
        )
        assertEquals(
            RunCleanupPixelRect(0, 10, 100, 80),
            clampRunCleanupCropRect(
                rect = RunCleanupPixelRect(-20, 10, 240, 150),
                imageWidth = 100,
                imageHeight = 80,
            ),
        )
    }

    @Test
    fun clampRunCleanupCropRect_returnsNullWhenNoVisibleAreaRemains() {
        assertNull(
            clampRunCleanupCropRect(
                rect = RunCleanupPixelRect(-20, 10, -5, 40),
                imageWidth = 100,
                imageHeight = 80,
            ),
        )
        assertNull(
            clampRunCleanupCropRect(
                rect = RunCleanupPixelRect(100, 0, 120, 50),
                imageWidth = 100,
                imageHeight = 80,
            ),
        )
        assertNull(
            clampRunCleanupCropRect(
                rect = RunCleanupPixelRect(10, 80, 50, 100),
                imageWidth = 100,
                imageHeight = 80,
            ),
        )
        assertNull(
            clampRunCleanupCropRect(
                rect = RunCleanupPixelRect(10, 10, 10, 20),
                imageWidth = 100,
                imageHeight = 80,
            ),
        )
        assertNull(
            clampRunCleanupCropRect(
                rect = RunCleanupPixelRect(10, 10, 40, 10),
                imageWidth = 100,
                imageHeight = 80,
            ),
        )
    }

    @Test
    fun runCleanupNeedsScale_detectsEitherDimensionMismatch() {
        assertFalse(runCleanupNeedsScale(1024, 1024, 1024, 1024))
        assertTrue(runCleanupNeedsScale(1024, 768, 1024, 1024))
        assertTrue(runCleanupNeedsScale(1024, 1024, 1024, 576))
        assertTrue(runCleanupNeedsScale(800, 600, 1024, 1024))
    }

    @Test
    fun runCleanupNeedsCanvasPad_detectsEitherDimensionMismatch() {
        assertFalse(runCleanupNeedsCanvasPad(1024, 1024, 1024, 1024))
        assertTrue(runCleanupNeedsCanvasPad(1024, 576, 1024, 1024))
        assertTrue(runCleanupNeedsCanvasPad(1024, 1024, 512, 1024))
        assertTrue(runCleanupNeedsCanvasPad(512, 512, 1024, 1024))
    }

    @Test
    fun planRunCleanupCenterCrop_returnsNullWhenAspectMatchesWithinTolerance() {
        assertNull(planRunCleanupCenterCrop(1024, 1024, 1024, 1024))
        assertNull(planRunCleanupCenterCrop(1000, 500, 512, 256))
        assertNull(planRunCleanupCenterCrop(1000, 1000, 1024, 1023))
    }

    @Test
    fun planRunCleanupCenterCrop_trimsLongestSideAroundCenter() {
        assertEquals(
            RunCleanupPixelRect(350, 0, 1250, 900),
            planRunCleanupCenterCrop(1600, 900, 1024, 1024),
        )
        assertEquals(
            RunCleanupPixelRect(0, 350, 900, 1250),
            planRunCleanupCenterCrop(900, 1600, 1024, 1024),
        )
        assertEquals(
            RunCleanupPixelRect(0, 200, 1600, 1000),
            planRunCleanupCenterCrop(1600, 1200, 1024, 512),
        )
        assertEquals(
            RunCleanupPixelRect(400, 0, 800, 800),
            planRunCleanupCenterCrop(1200, 800, 512, 1024),
        )
    }

    @Test
    fun planRunCleanupReferenceDownscale_returnsNullAtOrBelowPixelBudget() {
        assertNull(planRunCleanupReferenceDownscale(1024, 1024))
        assertNull(planRunCleanupReferenceDownscale(800, 600))
        assertNull(planRunCleanupReferenceDownscale(1, 100))
        assertNull(planRunCleanupReferenceDownscale(100, 100, maxPixels = 10_000))
    }

    @Test
    fun planRunCleanupReferenceDownscale_scalesToPixelBudgetAndKeepsAtLeastOnePixel() {
        assertEquals(
            RunCleanupReferenceTargetSize(1448, 724),
            planRunCleanupReferenceDownscale(4096, 2048),
        )
        assertEquals(
            RunCleanupReferenceTargetSize(724, 1448),
            planRunCleanupReferenceDownscale(2048, 4096),
        )
        assertEquals(
            RunCleanupReferenceTargetSize(50, 50),
            planRunCleanupReferenceDownscale(100, 100, maxPixels = 2500),
        )
        assertEquals(
            RunCleanupReferenceTargetSize(1, 32),
            planRunCleanupReferenceDownscale(1, 100, maxPixels = 10),
        )
    }

    @Test
    fun formatRunCleanupActionError_prefersCauseMessageAndFallsBackToUnknown() {
        assertEquals(
            "保存失败：boom",
            formatRunCleanupActionError("保存失败：%s", "boom", "未知错误"),
        )
        assertEquals(
            "保存失败：未知错误",
            formatRunCleanupActionError("保存失败：%s", null, "未知错误"),
        )
        assertEquals(
            "保存失败：50%",
            formatRunCleanupActionError("保存失败：%s", "50%", "未知错误"),
        )
        assertEquals(
            "保存失败：",
            formatRunCleanupActionError("保存失败：%s", "", "未知错误"),
        )
    }
}
