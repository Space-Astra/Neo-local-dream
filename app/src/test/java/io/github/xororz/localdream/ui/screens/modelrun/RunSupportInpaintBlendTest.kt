package io.github.xororz.localdream.ui.screens.modelrun

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunSupportInpaintBlendTest {
    private fun pixelWithAlpha(alpha: Int): Int = (alpha shl 24) or 0xFFFFFF

    private fun alphaOf(pixel: Int): Int = pixel ushr 24

    private val noFade = FadeEdges(left = false, top = false, right = false, bottom = false)

    @Test
    fun smoothstep_hasExpectedShape() {
        assertEquals(0f, smoothstep(0f), 0f)
        assertEquals(0.15625f, smoothstep(0.25f), 0f)
        assertEquals(0.5f, smoothstep(0.5f), 0f)
        assertEquals(1f, smoothstep(1f), 0f)
    }

    @Test
    fun chamferDistanceFromMask_returnsNullWhenNothingIsPainted() {
        assertNull(chamferDistanceFromMask(IntArray(9), w = 3, h = 3))
        assertNull(chamferDistanceFromMask(IntArray(9) { pixelWithAlpha(127) }, w = 3, h = 3))
    }

    @Test
    fun chamferDistanceFromMask_treatsAlphaAtOrAboveThresholdAsPainted() {
        val mask = IntArray(9)
        mask[4] = pixelWithAlpha(128)
        val dist = chamferDistanceFromMask(mask, w = 3, h = 3)!!
        assertEquals(0, dist[4])
        assertEquals(3, dist[1])
        assertEquals(4, dist[0])
    }

    @Test
    fun chamferDistanceFromMask_marksPaintedPixelsZeroAndMeasuresChamferDistances() {
        val mask = IntArray(25)
        mask[2 * 5 + 2] = pixelWithAlpha(255)
        val dist = chamferDistanceFromMask(mask, w = 5, h = 5)!!
        assertEquals(0, dist[2 * 5 + 2])
        assertEquals(3, dist[2 * 5 + 3])
        assertEquals(4, dist[3 * 5 + 3])
        assertEquals(6, dist[2 * 5 + 0])
        assertEquals(8, dist[4 * 5 + 4])
        assertEquals(7, dist[4 * 5 + 3])
    }

    @Test
    fun fillFeatherAlphaPixels_returnsNullWhenMaskHasNoPaintedPixel() {
        val pixels = IntArray(9)
        assertNull(fillFeatherAlphaPixels(pixels, w = 3, h = 3, fade = noFade, featherLow = 1f))
    }

    @Test
    fun fillFeatherAlphaPixels_isOpaqueWhiteOnPaintedPixelAndTransparentBeyondFeatherBand() {
        val mask = IntArray(25)
        mask[2 * 5 + 2] = 0xFF000000.toInt()
        val out = fillFeatherAlphaPixels(mask, w = 5, h = 5, fade = noFade, featherLow = 1f)!!
        assertEquals(pixelWithAlpha(255), out[2 * 5 + 2])
        assertEquals(pixelWithAlpha(0), out[2 * 5 + 3])
        assertEquals(pixelWithAlpha(0), out[3 * 5 + 3])
        assertTrue(out.all { (it and 0xFFFFFF) == 0xFFFFFF })
    }

    @Test
    fun fillFeatherAlphaPixels_blendsMidFeatherWithSmoothstep() {
        val mask = IntArray(25)
        mask[2 * 5 + 2] = 0xFF000000.toInt()
        val out = fillFeatherAlphaPixels(mask, w = 5, h = 5, fade = noFade, featherLow = 2f)!!
        assertEquals(255, alphaOf(out[2 * 5 + 2]))
        assertEquals(128, alphaOf(out[2 * 5 + 3]))
        assertEquals(66, alphaOf(out[3 * 5 + 3]))
        assertEquals(0, alphaOf(out[2 * 5 + 4]))
    }

    @Test
    fun fillFeatherAlphaPixels_fadesOpaqueMaskTowardLeftEdge() {
        val mask = IntArray(11 * 11) { pixelWithAlpha(255) }
        val fade = FadeEdges(left = true, top = false, right = false, bottom = false)
        val out = fillFeatherAlphaPixels(mask, w = 11, h = 11, fade = fade, featherLow = 4f)!!
        val row = 5
        assertEquals(0, alphaOf(out[row * 11 + 0]))
        assertEquals(40, alphaOf(out[row * 11 + 1]))
        assertEquals(128, alphaOf(out[row * 11 + 2]))
        assertEquals(215, alphaOf(out[row * 11 + 3]))
        assertEquals(255, alphaOf(out[row * 11 + 4]))
        assertEquals(255, alphaOf(out[row * 11 + 10]))
        assertEquals(0xFFFFFF, out[row * 11 + 0] and 0xFFFFFF)
    }

    @Test
    fun fillFeatherAlphaPixels_fadesAllMarkedEdgesIndependently() {
        val mask = IntArray(11 * 11) { pixelWithAlpha(255) }
        val fade = FadeEdges(left = false, top = true, right = true, bottom = true)
        val out = fillFeatherAlphaPixels(mask, w = 11, h = 11, fade = fade, featherLow = 4f)!!
        assertEquals(0, alphaOf(out[0 * 11 + 5]))
        assertEquals(0, alphaOf(out[10 * 11 + 5]))
        assertEquals(0, alphaOf(out[5 * 11 + 10]))
        assertEquals(128, alphaOf(out[2 * 11 + 5]))
        assertEquals(255, alphaOf(out[5 * 11 + 5]))
        assertEquals(255, alphaOf(out[5 * 11 + 0]))
    }
}
