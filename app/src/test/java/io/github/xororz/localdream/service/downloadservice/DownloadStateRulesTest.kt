package io.github.xororz.localdream.service.downloadservice

import io.github.xororz.localdream.service.DownloadQueueItem
import io.github.xororz.localdream.service.DownloadTaskSpec
import io.github.xororz.localdream.service.DownloadTaskStatus
import io.github.xororz.localdream.service.ModelDownloadService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadStateRulesTest {
    private val idle = ModelDownloadService.DownloadState.Idle

    @Test
    fun computeDownloadProgressClampsAndHandlesUnknownTotal() {
        assertEquals(0.5f, computeDownloadProgress(50L, 100L), 0f)
        assertEquals(0f, computeDownloadProgress(0L, 100L), 0f)
        assertEquals(1f, computeDownloadProgress(100L, 100L), 0f)
        assertEquals(1f, computeDownloadProgress(150L, 100L), 0f)
        assertEquals(0f, computeDownloadProgress(-10L, 100L), 0f)
        assertEquals(0f, computeDownloadProgress(10L, 0L), 0f)
        assertEquals(0f, computeDownloadProgress(0L, 0L), 0f)
        assertEquals(0f, computeDownloadProgress(10L, -5L), 0f)
    }

    @Test
    fun buildProgressDetailCombinesSpeedAndEtaLikeLegacyNotification() {
        assertNull(buildProgressDetail(speedBytesPerSec = 0L, etaSeconds = -1L))
        assertNull(buildProgressDetail(speedBytesPerSec = -5L, etaSeconds = -2L))
        assertEquals("ETA 00:00", buildProgressDetail(speedBytesPerSec = 0L, etaSeconds = 0L))
        assertEquals("1.0 MB/s", buildProgressDetail(speedBytesPerSec = 1024L * 1024L, etaSeconds = -1L))
        assertEquals("ETA 01:05", buildProgressDetail(speedBytesPerSec = 0L, etaSeconds = 65L))
        assertEquals("512 B/s · ETA 00:05", buildProgressDetail(speedBytesPerSec = 512L, etaSeconds = 5L))
        assertEquals("2 KB/s · ETA 1:01:01", buildProgressDetail(speedBytesPerSec = 2048L, etaSeconds = 3661L))
    }

    @Test
    fun shouldClearTerminalStateOnlyForMatchingSuccessOrError() {
        assertTrue(shouldClearTerminalState(ModelDownloadService.DownloadState.Success("m1"), "m1"))
        assertFalse(shouldClearTerminalState(ModelDownloadService.DownloadState.Success("m1"), "m2"))
        assertTrue(shouldClearTerminalState(ModelDownloadService.DownloadState.Error("m1", "boom"), "m1"))
        assertFalse(shouldClearTerminalState(ModelDownloadService.DownloadState.Error("m1", "boom"), "m2"))
        assertFalse(
            shouldClearTerminalState(
                ModelDownloadService.DownloadState.Downloading("m1", 0.5f, 50L, 100L),
                "m1",
            ),
        )
        assertFalse(shouldClearTerminalState(ModelDownloadService.DownloadState.Extracting("m1"), "m1"))
        assertFalse(shouldClearTerminalState(idle, "m1"))
    }

    @Test
    fun shouldResetActiveStateToIdleOnlyForInFlightStates() {
        assertTrue(
            shouldResetActiveStateToIdle(
                ModelDownloadService.DownloadState.Downloading("m1", 0.5f, 50L, 100L),
            ),
        )
        assertTrue(shouldResetActiveStateToIdle(ModelDownloadService.DownloadState.Extracting("m1")))
        assertFalse(shouldResetActiveStateToIdle(idle))
        assertFalse(shouldResetActiveStateToIdle(ModelDownloadService.DownloadState.Success("m1")))
        assertFalse(shouldResetActiveStateToIdle(ModelDownloadService.DownloadState.Error("m1", "boom")))
    }

    @Test
    fun toInitialDownloadingStateCarriesBytesButResetsSpeedAndEtaDefaults() {
        val item = DownloadQueueItem(
            spec = DownloadTaskSpec(
                modelId = "m1",
                modelName = "Model 1",
                fileUrl = "https://example.test/m1",
                isZip = false,
                modelType = ModelDownloadService.TYPE_SD,
            ),
            status = DownloadTaskStatus.DOWNLOADING,
            progress = 0.25f,
            downloadedBytes = 250L,
            totalBytes = 1000L,
            speedBytesPerSec = 99L,
            etaSeconds = 7L,
            reusedComponents = 3,
        )

        assertEquals(
            ModelDownloadService.DownloadState.Downloading(
                modelId = "m1",
                progress = 0.25f,
                downloadedBytes = 250L,
                totalBytes = 1000L,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
            ),
            item.toInitialDownloadingState(),
        )
    }
}
