package io.github.xororz.localdream.utils.image

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageDecodeRulesTest {
    @Test
    fun resolveInSampleSize_keepsImagesWithinBoundOrInvalidAtOne() {
        assertEquals(1, resolveInSampleSize(512, 512, 2048))
        assertEquals(1, resolveInSampleSize(2048, 1024, 2048))
        assertEquals(1, resolveInSampleSize(1024, 2048, 2048))
        assertEquals(1, resolveInSampleSize(0, 1024, 2048))
        assertEquals(1, resolveInSampleSize(1024, -1, 2048))
        assertEquals(1, resolveInSampleSize(1024, 1024, 0))
        assertEquals(1, resolveInSampleSize(1024, 1024, -1))
    }

    @Test
    fun resolveInSampleSize_doublesUntilBothAxesFit() {
        assertEquals(2, resolveInSampleSize(4096, 4096, 2048))
        assertEquals(4, resolveInSampleSize(5760, 5760, 2048))
        assertEquals(4, resolveInSampleSize(8192, 4096, 2048))
        assertEquals(2, resolveInSampleSize(3072, 2048, 2048))
        assertEquals(2, resolveInSampleSize(4097, 1025, 2048))
        assertEquals(8, resolveInSampleSize(1024, 8193, 1024))
    }
}
