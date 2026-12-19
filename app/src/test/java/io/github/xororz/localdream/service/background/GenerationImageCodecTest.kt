package io.github.xororz.localdream.service.background

import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Test

class GenerationImageCodecTest {
    @Test
    fun rgbBytesToPixelsExpandsOpaqueArgb() {
        val pixels = IntArray(2) { -1 }
        GenerationImageCodec.rgbBytesToPixels(
            byteArrayOf(0x01, 0x02, 0x03, 0xFF.toByte(), 0x80.toByte(), 0x7F),
            pixels,
        )
        assertEquals(0xFF010203.toInt(), pixels[0])
        assertEquals(0xFFFF807F.toInt(), pixels[1])
    }

    @Test
    fun rgbaBytesToPixelsPreservesAlphaChannel() {
        val pixels = IntArray(2) { -1 }
        GenerationImageCodec.rgbaBytesToPixels(
            byteArrayOf(0x01, 0x02, 0x03, 0x04, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0x80.toByte()),
            pixels,
        )
        assertEquals(0x04010203, pixels[0])
        assertEquals(0x80FFFFFF.toInt(), pixels[1])
    }

    @Test
    fun pixelConversionStopsAtShorterBufferWithoutOutOfBounds() {
        val rgbPixels = intArrayOf(7, 8, 9)
        GenerationImageCodec.rgbBytesToPixels(byteArrayOf(1, 2, 3), rgbPixels)
        assertEquals(0xFF010203.toInt(), rgbPixels[0])
        assertEquals(8, rgbPixels[1])
        assertEquals(9, rgbPixels[2])

        GenerationImageCodec.rgbBytesToPixels(byteArrayOf(1, 2), rgbPixels)
        assertEquals(0xFF010203.toInt(), rgbPixels[0])

        val rgbaPixels = intArrayOf(4, 5)
        GenerationImageCodec.rgbaBytesToPixels(
            byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12),
            rgbaPixels,
        )
        assertEquals(0x04010203, rgbaPixels[0])
        assertEquals(0x08050607, rgbaPixels[1])
    }

    @Test
    fun validateRawResultAcceptsMatchingRgbAndRgbaSizes() {
        GenerationImageCodec.validateRawResult(channels = 3, width = 2, height = 1, decodedSize = 6)
        GenerationImageCodec.validateRawResult(channels = 4, width = 2, height = 1, decodedSize = 8)
        GenerationImageCodec.validateRawResult(channels = 3, width = 0, height = 10, decodedSize = 0)
    }

    @Test
    fun validateRawResultRejectsUnsupportedChannelsAndMismatchedSize() {
        val badChannels = assertThrows(IOException::class.java) {
            GenerationImageCodec.validateRawResult(channels = 2, width = 2, height = 2, decodedSize = 8)
        }
        assertEquals("Unsupported result channel count: 2", badChannels.message)

        val shortPayload = assertThrows(IOException::class.java) {
            GenerationImageCodec.validateRawResult(channels = 3, width = 2, height = 2, decodedSize = 11)
        }
        assertEquals("Invalid raw image size: expected 12 bytes, got 11", shortPayload.message)
    }

    @Test
    fun validateRawResultRejectsOverflowBeforeIntSizeComparison() {
        val overflow = assertThrows(IOException::class.java) {
            GenerationImageCodec.validateRawResult(
                channels = 4,
                width = 1_000_000,
                height = 1_000_000,
                decodedSize = 8,
            )
        }
        assertEquals("Invalid raw image size: expected 4000000000000 bytes, got 8", overflow.message)
    }

    @Test
    fun previewPixelBufferReusesSameSizedArrayAndRealLocatesOnSizeChange() {
        val buffer = PreviewPixelBuffer()
        val first = buffer.pixelsFor(3, 4)
        assertEquals(12, first.size)
        assertSame(first, buffer.pixelsFor(3, 4))
        assertSame(first, buffer.pixelsFor(2, 6))

        val larger = buffer.pixelsFor(4, 4)
        assertEquals(16, larger.size)
        assertNotSame(first, larger)
        assertSame(larger, buffer.pixelsFor(4, 4))
    }
}
