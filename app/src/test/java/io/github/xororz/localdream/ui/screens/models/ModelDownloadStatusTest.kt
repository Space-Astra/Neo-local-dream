package io.github.xororz.localdream.ui.screens.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ModelDownloadStatusTest {
    @Test
    fun percent_isNullDuringExtractionAndClampedOtherwise() {
        val extracting = ModelDownloadBannerState(modelId = "m", modelName = "M", progress = null)
        assertNull(extracting.percent)

        assertEquals(0, extracting.copy(progress = -0.2f).percent)
        assertEquals(42, extracting.copy(progress = 0.42f).percent)
        assertEquals(100, extracting.copy(progress = 1.5f).percent)
    }

    @Test
    fun formatText_includesPercentAndHumanReadableBytes() {
        val state = ModelDownloadBannerState(
            modelId = "m",
            modelName = "M",
            progress = 0.5f,
            downloadedBytes = 512L * 1024 * 1024,
            totalBytes = 1024L * 1024 * 1024,
        )
        assertEquals("50% · 512 MB / 1.00 GB", formatDownloadProgressText(state))
    }

    @Test
    fun formatText_omitsPercentWhenUnknown() {
        val state = ModelDownloadBannerState(
            modelId = "m",
            modelName = "M",
            progress = null,
            downloadedBytes = 0L,
            totalBytes = 0L,
        )
        assertEquals("0 B / 0 B", formatDownloadProgressText(state))
    }
}
