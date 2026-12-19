package io.github.xororz.localdream.utils.image

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertSame
import org.junit.Test

class AlphaRulesTest {
    @Test
    fun alignAlphaRows_reusesInputWhenSourceWidthMatchesRowBytes() {
        val alphaBytes = byteArrayOf(1, 2, 3, 4, 5, 6)

        val aligned = alignAlphaRows(
            alphaBytes = alphaBytes,
            sourceWidth = 3,
            sourceHeight = 2,
            targetRowBytes = 3,
        )

        assertSame(alphaBytes, aligned)
    }

    @Test
    fun alignAlphaRows_packsEachRowIntoPaddedStride() {
        val alphaBytes = byteArrayOf(1, 2, 3, 4, 5, 6)

        assertArrayEquals(
            byteArrayOf(1, 2, 3, 0, 4, 5, 6, 0),
            alignAlphaRows(alphaBytes, sourceWidth = 3, sourceHeight = 2, targetRowBytes = 4),
        )
        assertArrayEquals(
            byteArrayOf(1, 2, 3, 0, 0, 0, 0, 0, 4, 5, 6, 0, 0, 0, 0, 0),
            alignAlphaRows(alphaBytes, sourceWidth = 3, sourceHeight = 2, targetRowBytes = 8),
        )
    }

    @Test
    fun alignAlphaRows_handlesZeroHeight() {
        assertArrayEquals(
            ByteArray(0),
            alignAlphaRows(ByteArray(0), sourceWidth = 3, sourceHeight = 0, targetRowBytes = 4),
        )
    }
}
