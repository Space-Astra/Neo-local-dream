package io.github.xororz.localdream.service

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadTransferPartsSpeedFormatTest {
    @Test
    fun speedFormattingUsesBinaryUnits() {
        assertEquals("", DownloadTransferHelpers.formatSpeed(0L))
        assertEquals("", DownloadTransferHelpers.formatSpeed(-1L))
        assertEquals("1 B/s", DownloadTransferHelpers.formatSpeed(1L))
        assertEquals("1023 B/s", DownloadTransferHelpers.formatSpeed(1023L))
        assertEquals("1 KB/s", DownloadTransferHelpers.formatSpeed(1024L))
        assertEquals("500 KB/s", DownloadTransferHelpers.formatSpeed(500L * 1024L))
        assertEquals("1024 KB/s", DownloadTransferHelpers.formatSpeed(1024L * 1024L - 1L))
        assertEquals("1.0 MB/s", DownloadTransferHelpers.formatSpeed(1024L * 1024L))
        assertEquals("1.5 MB/s", DownloadTransferHelpers.formatSpeed(1536L * 1024L))
    }

    @Test
    fun etaFormattingBoundaries() {
        assertEquals("", DownloadTransferHelpers.formatEta(-1L))
        assertEquals("", DownloadTransferHelpers.formatEta(Long.MIN_VALUE))
        assertEquals("00:00", DownloadTransferHelpers.formatEta(0L))
        assertEquals("00:09", DownloadTransferHelpers.formatEta(9L))
        assertEquals("00:59", DownloadTransferHelpers.formatEta(59L))
        assertEquals("01:00", DownloadTransferHelpers.formatEta(60L))
        assertEquals("59:59", DownloadTransferHelpers.formatEta(3599L))
        assertEquals("1:00:00", DownloadTransferHelpers.formatEta(3600L))
        assertEquals("1:01:05", DownloadTransferHelpers.formatEta(3665L))
        assertEquals("25:01:01", DownloadTransferHelpers.formatEta(90061L))
    }

    @Test
    fun emaEstimatorUsesFirstSampleAsBaselineAndHonorsMinSampleWindow() {
        val estimator = EmaSpeedEstimator(alpha = 0.5, minSampleMs = 250L)
        assertEquals(0L, estimator.currentSpeedBytesPerSec())
        assertEquals(0L, estimator.sample(currentBytes = 500L, nowMs = 1_000L))
        assertEquals(0L, estimator.sample(currentBytes = 2_000L, nowMs = 1_249L))
        assertEquals(0L, estimator.currentSpeedBytesPerSec())
        assertEquals(4_000L, estimator.sample(currentBytes = 1_500L, nowMs = 1_250L))
        assertEquals(4_000L, estimator.currentSpeedBytesPerSec())
        assertEquals(3_000L, estimator.sample(currentBytes = 2_000L, nowMs = 1_500L))
        assertEquals(1L, estimator.estimateEtaSeconds(downloadedBytes = 2_000L, totalBytes = 5_000L))

        estimator.reset(initialBytes = 10_000L, nowMs = 5_000L)
        assertEquals(0L, estimator.currentSpeedBytesPerSec())
        assertEquals(-1L, estimator.estimateEtaSeconds(downloadedBytes = 0L, totalBytes = 1_000L))
        assertEquals(500L, estimator.sample(currentBytes = 10_500L, nowMs = 6_000L))
    }

    @Test
    fun emaEstimatorClampsNegativeDeltaAndBlendsSamples() {
        val estimator = EmaSpeedEstimator(alpha = 0.5, minSampleMs = 250L)
        assertEquals(0L, estimator.sample(currentBytes = 1_000L, nowMs = 0L))
        assertEquals(0L, estimator.sample(currentBytes = 500L, nowMs = 1_000L))
        assertEquals(500L, estimator.sample(currentBytes = 1_500L, nowMs = 2_000L))
        assertEquals(1_250L, estimator.sample(currentBytes = 3_500L, nowMs = 3_000L))
    }

    @Test
    fun emaEstimatorEtaEdgeCases() {
        val estimator = EmaSpeedEstimator(alpha = 0.5, minSampleMs = 250L)
        estimator.reset(initialBytes = 0L, nowMs = 0L)
        assertEquals(-1L, estimator.estimateEtaSeconds(downloadedBytes = 0L, totalBytes = 0L))
        assertEquals(-1L, estimator.estimateEtaSeconds(downloadedBytes = 0L, totalBytes = -100L))
        assertEquals(0L, estimator.estimateEtaSeconds(downloadedBytes = 100L, totalBytes = 100L))
        assertEquals(0L, estimator.estimateEtaSeconds(downloadedBytes = 150L, totalBytes = 100L))
        assertEquals(-1L, estimator.estimateEtaSeconds(downloadedBytes = 0L, totalBytes = 100L))
        assertEquals(1L, estimator.sample(currentBytes = 1L, nowMs = 1_000L))
        assertEquals(-1L, estimator.estimateEtaSeconds(downloadedBytes = 0L, totalBytes = 1_000L))

        val rounded = EmaSpeedEstimator(alpha = 0.5, minSampleMs = 250L)
        rounded.reset(initialBytes = 0L, nowMs = 0L)
        assertEquals(700L, rounded.sample(currentBytes = 700L, nowMs = 1_000L))
        assertEquals(2L, rounded.estimateEtaSeconds(downloadedBytes = 0L, totalBytes = 1_000L))
    }
}
