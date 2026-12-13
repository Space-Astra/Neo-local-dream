package io.github.xororz.localdream.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageUtilsSampleSizeTest {
    @Test
    fun returnsOneWhenWithinMaxDimensionOrInvalid() {
        assertEquals(1, calculateInSampleSize(512, 512, 2048))
        assertEquals(1, calculateInSampleSize(2048, 1024, 2048))
        assertEquals(1, calculateInSampleSize(0, 1024, 2048))
        assertEquals(1, calculateInSampleSize(1024, -1, 2048))
        assertEquals(1, calculateInSampleSize(1024, 1024, 0))
    }

    @Test
    fun computesPowerOfTwoDownsamplingForUpscaledBitmaps() {
        assertEquals(2, calculateInSampleSize(4096, 4096, 2048))
        assertEquals(4, calculateInSampleSize(5760, 5760, 2048))
        assertEquals(4, calculateInSampleSize(8192, 4096, 2048))
        assertEquals(2, calculateInSampleSize(3072, 2048, 2048))
    }
}
