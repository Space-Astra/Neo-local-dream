package io.github.xororz.localdream.ui.screens.draw

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DrawColorMathTest {
    @Test
    fun averageSampledColor_uniformBitmapReturnsSameArgb() {
        val color = 0xFF336699.toInt()
        val result = averageSampledColor(
            centerX = 2,
            centerY = 2,
            bitmapWidth = 5,
            bitmapHeight = 5,
            pixelAt = { _, _ -> color },
        )
        assertEquals(color, result)
    }

    @Test
    fun averageSampledColor_clampsSamplesToBitmapEdgesAndMakesNineSamples() {
        val pixels = intArrayOf(0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt())
        var samples = 0
        val seen = mutableListOf<Int>()
        val result = averageSampledColor(
            centerX = 1,
            centerY = 0,
            bitmapWidth = 3,
            bitmapHeight = 1,
            sampleRadius = 1,
            pixelAt = { x, y ->
                samples++
                assertEquals(0, y)
                seen += x
                pixels[x]
            },
        )
        assertEquals(9, samples)
        // The 3x1 bitmap has only one row, so each column is sampled three times.
        assertEquals(listOf(0, 0, 0, 1, 1, 1, 2, 2, 2), seen)
        // Red, green and blue each average to 255 * 3 / 9 = 85 with full alpha.
        assertEquals(0xFF555555.toInt(), result)
    }

    @Test
    fun averageSampledColor_averagesAlphaAndTruncatesFractionalChannels() {
        val pixels = intArrayOf(0x40000000, 0xC0000000.toInt())
        val result = averageSampledColor(
            centerX = 0,
            centerY = 0,
            bitmapWidth = 2,
            bitmapHeight = 1,
            sampleRadius = 1,
            pixelAt = { x, _ -> pixels[x] },
        )
        // Pixel 0 is sampled 6 times, pixel 1 three times: (6*64 + 3*192) / 9 = 106.67.
        assertEquals(0x6A000000, result)
        assertEquals(106, (result ushr 24) and 0xFF)
    }

    @Test
    fun averageSampledColor_zeroRadiusReadsOnlyTheCenterPixel() {
        val pixels = intArrayOf(0x80FF0000.toInt(), 0x4000FF00, 0xFF0000FF.toInt())
        val result = averageSampledColor(
            centerX = 2,
            centerY = 0,
            bitmapWidth = 3,
            bitmapHeight = 1,
            sampleRadius = 0,
            pixelAt = { x, _ ->
                assertTrue(x == 2)
                pixels[x]
            },
        )
        assertEquals(0xFF0000FF.toInt(), result)
    }

    @Test
    fun colorSampleRadius_matchesEyedropperWindow() {
        assertEquals(5, COLOR_SAMPLE_RADIUS)
    }
}
