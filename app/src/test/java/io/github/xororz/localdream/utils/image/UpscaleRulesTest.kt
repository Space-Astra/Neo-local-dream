package io.github.xororz.localdream.utils.image

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpscaleRulesTest {
    @Test
    fun convertPixelsForUpscale_writesRgbChannelsAndTransparentAlpha() {
        val buffers = convertPixelsForUpscale(
            intArrayOf(
                0x80FF0000.toInt(),
                0xFF00FF80.toInt(),
                0x00010203,
            ),
            includeAlpha = true,
        )

        assertArrayEquals(
            byteArrayOf(
                0xFF.toByte(),
                0x00,
                0x00,
                0x00,
                0xFF.toByte(),
                0x80.toByte(),
                0x01,
                0x02,
                0x03,
            ),
            buffers.rgbBytes,
        )
        assertArrayEquals(
            byteArrayOf(0x80.toByte(), 0xFF.toByte(), 0x00),
            buffers.alphaBytes,
        )
        assertTrue(buffers.hasTransparency)
    }

    @Test
    fun convertPixelsForUpscale_keepsOpaqueAlphaBufferWithoutFlaggingTransparency() {
        val buffers = convertPixelsForUpscale(
            intArrayOf(0xFFFFFFFF.toInt(), 0xFF123456.toInt()),
            includeAlpha = true,
        )

        assertArrayEquals(
            byteArrayOf(
                0xFF.toByte(),
                0xFF.toByte(),
                0xFF.toByte(),
                0x12,
                0x34,
                0x56,
            ),
            buffers.rgbBytes,
        )
        assertArrayEquals(byteArrayOf(0xFF.toByte(), 0xFF.toByte()), buffers.alphaBytes)
        assertFalse(buffers.hasTransparency)
    }

    @Test
    fun convertPixelsForUpscale_ignoresAlphaBitsWhenAlphaIsNotIncluded() {
        val buffers = convertPixelsForUpscale(
            intArrayOf(0x00ABCDEF.toInt()),
            includeAlpha = false,
        )

        assertArrayEquals(
            byteArrayOf(0xAB.toByte(), 0xCD.toByte(), 0xEF.toByte()),
            buffers.rgbBytes,
        )
        assertNull(buffers.alphaBytes)
        assertFalse(buffers.hasTransparency)
    }

    @Test
    fun convertPixelsForUpscale_handlesEmptyPixels() {
        val buffers = convertPixelsForUpscale(IntArray(0), includeAlpha = true)

        assertArrayEquals(ByteArray(0), buffers.rgbBytes)
        assertNotNull(buffers.alphaBytes)
        assertEquals(0, buffers.alphaBytes!!.size)
        assertFalse(buffers.hasTransparency)
    }

    @Test
    fun resolveUpscaleTargetSize_skipsResizeAtOrAboveNativeScale() {
        assertNull(resolveUpscaleTargetSize(320, 240, targetScale = 4, nativeScale = 4))
        assertNull(resolveUpscaleTargetSize(320, 240, targetScale = 10, nativeScale = 4))
    }

    @Test
    fun resolveUpscaleTargetSize_clampsScaleAndMultipliesSourceDimensions() {
        assertEquals(
            UpscaleTargetSize(scale = 2, width = 200, height = 100),
            resolveUpscaleTargetSize(100, 50, targetScale = 2, nativeScale = 4),
        )
        assertEquals(
            UpscaleTargetSize(scale = 3, width = 300, height = 150),
            resolveUpscaleTargetSize(100, 50, targetScale = 3, nativeScale = 4),
        )
        assertEquals(
            UpscaleTargetSize(scale = 1, width = 100, height = 50),
            resolveUpscaleTargetSize(100, 50, targetScale = 0, nativeScale = 4),
        )
        assertEquals(
            UpscaleTargetSize(scale = 1, width = 100, height = 50),
            resolveUpscaleTargetSize(100, 50, targetScale = -7, nativeScale = 4),
        )
    }

    @Test
    fun parseUpscaleResponseMetadata_prefersValidHeaders() {
        val metadata = parseUpscaleResponseMetadata(
            outputWidthHeader = "1536",
            outputHeightHeader = "1024",
            durationMsHeader = "4200",
            fallbackWidth = 10,
            fallbackHeight = 20,
        )

        assertEquals(UpscaleResponseMetadata(1536, 1024, 4200), metadata)
    }

    @Test
    fun parseUpscaleResponseMetadata_fallsBackForMissingOrInvalidHeaders() {
        assertEquals(
            UpscaleResponseMetadata(640, 480, 0),
            parseUpscaleResponseMetadata(null, null, null, 640, 480),
        )
        assertEquals(
            UpscaleResponseMetadata(640, 480, 0),
            parseUpscaleResponseMetadata("wide", "high", "slow", 640, 480),
        )
    }

    @Test
    fun parseUpscaleResponseMetadata_keepsExplicitZeroAndNegativeValues() {
        assertEquals(
            UpscaleResponseMetadata(0, -1, 0),
            parseUpscaleResponseMetadata("0", "-1", "not-a-number", 640, 480),
        )
    }
}
