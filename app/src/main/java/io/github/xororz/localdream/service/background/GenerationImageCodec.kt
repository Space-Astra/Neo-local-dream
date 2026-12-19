package io.github.xororz.localdream.service.background

import java.io.IOException

internal object GenerationImageCodec {
    // Expands packed RGB bytes into ARGB ints; stops at whichever buffer ends
    // first so a short payload can never index out of bounds.
    fun rgbBytesToPixels(rgb: ByteArray, pixels: IntArray) {
        val count = minOf(pixels.size, rgb.size / 3)
        for (i in 0 until count) {
            val index = i * 3
            val r = rgb[index].toInt() and 0xFF
            val g = rgb[index + 1].toInt() and 0xFF
            val b = rgb[index + 2].toInt() and 0xFF
            pixels[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    fun rgbaBytesToPixels(rgba: ByteArray, pixels: IntArray) {
        val count = minOf(pixels.size, rgba.size / 4)
        for (i in 0 until count) {
            val index = i * 4
            val r = rgba[index].toInt() and 0xFF
            val g = rgba[index + 1].toInt() and 0xFF
            val b = rgba[index + 2].toInt() and 0xFF
            val a = rgba[index + 3].toInt() and 0xFF
            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    fun validateRawResult(channels: Int, width: Int, height: Int, decodedSize: Int) {
        if (channels != 3 && channels != 4) {
            throw IOException("Unsupported result channel count: $channels")
        }
        val expectedBytes = width.toLong() * height * channels
        if (expectedBytes > Int.MAX_VALUE || decodedSize != expectedBytes.toInt()) {
            throw IOException("Invalid raw image size: expected $expectedBytes bytes, got $decodedSize")
        }
    }
}

internal class PreviewPixelBuffer {
    private var pixels: IntArray? = null

    fun pixelsFor(width: Int, height: Int): IntArray {
        val size = width * height
        val cached = pixels
        if (cached != null && cached.size == size) return cached
        return IntArray(size).also { pixels = it }
    }
}
