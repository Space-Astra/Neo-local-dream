package io.github.xororz.localdream.ui.screens.assets

import io.github.xororz.localdream.service.DownloadQueueItem
import io.github.xororz.localdream.service.DownloadQueueSnapshot
import io.github.xororz.localdream.service.DownloadTaskSpec
import io.github.xororz.localdream.service.DownloadTaskStatus
import io.github.xororz.localdream.service.ModelDownloadService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AssetDownloadsRulesTest {
    private fun spec(id: String) = DownloadTaskSpec(
        modelId = id,
        modelName = "Model $id",
        fileUrl = "https://example.test/$id",
        isZip = false,
        modelType = ModelDownloadService.TYPE_SD,
    )

    private fun item(
        id: String,
        status: DownloadTaskStatus = DownloadTaskStatus.DOWNLOADING,
        progress: Float = 0f,
        downloadedBytes: Long = 0L,
        totalBytes: Long = 0L,
        speedBytesPerSec: Long = 0L,
        etaSeconds: Long = -1L,
    ) = DownloadQueueItem(
        spec = spec(id),
        status = status,
        progress = progress,
        downloadedBytes = downloadedBytes,
        totalBytes = totalBytes,
        speedBytesPerSec = speedBytesPerSec,
        etaSeconds = etaSeconds,
    )

    @Test
    fun buildUiState_emptyQueueAndIdle_hasNoItems() {
        val state = buildAssetDownloadsUiState(
            queue = DownloadQueueSnapshot(),
            downloadState = ModelDownloadService.DownloadState.Idle,
        )

        assertFalse(state.hasAnyItem)
        assertNull(state.activeItem)
        assertTrue(state.queuedItems.isEmpty())
        assertTrue(state.pausedItems.isEmpty())
        assertTrue(state.failedItems.isEmpty())
        assertFalse(state.serviceInProgress)
    }

    @Test
    fun buildUiState_copiesAllQueueSections() {
        val active = item("active", status = DownloadTaskStatus.DOWNLOADING, progress = 0.4f)
        val queued = item("queued", status = DownloadTaskStatus.QUEUED)
        val paused = item("paused", status = DownloadTaskStatus.PAUSED)
        val failed = item("failed", status = DownloadTaskStatus.FAILED)
        val snapshot = DownloadQueueSnapshot(
            activeItem = active,
            queuedItems = listOf(queued),
            pausedItems = listOf(paused),
            failedItems = listOf(failed),
        )

        val state = buildAssetDownloadsUiState(
            queue = snapshot,
            downloadState = ModelDownloadService.DownloadState.Idle,
        )

        assertSame(active, state.activeItem)
        assertEquals(listOf(queued), state.queuedItems)
        assertEquals(listOf(paused), state.pausedItems)
        assertEquals(listOf(failed), state.failedItems)
        assertTrue(state.hasAnyItem)
        assertFalse(state.serviceInProgress)
    }

    @Test
    fun buildUiState_eachQueueSectionAloneMakesTabNonEmpty() {
        val active = item("active")
        val queued = item("queued", status = DownloadTaskStatus.QUEUED)
        val paused = item("paused", status = DownloadTaskStatus.PAUSED)
        val failed = item("failed", status = DownloadTaskStatus.FAILED)

        val snapshots = listOf(
            DownloadQueueSnapshot(activeItem = active),
            DownloadQueueSnapshot(queuedItems = listOf(queued)),
            DownloadQueueSnapshot(pausedItems = listOf(paused)),
            DownloadQueueSnapshot(failedItems = listOf(failed)),
        )

        snapshots.forEach { snapshot ->
            val state = buildAssetDownloadsUiState(snapshot, ModelDownloadService.DownloadState.Idle)
            assertTrue(state.hasAnyItem)
        }
    }

    @Test
    fun buildUiState_onlyDownloadingAndExtractingServiceStatesCountAsInProgress() {
        val downloading = ModelDownloadService.DownloadState.Downloading(
            modelId = "m1",
            progress = 0.25f,
            downloadedBytes = 25L,
            totalBytes = 100L,
        )
        val extracting = ModelDownloadService.DownloadState.Extracting("m1")
        val inactiveStates = listOf(
            ModelDownloadService.DownloadState.Idle,
            ModelDownloadService.DownloadState.Success("m1"),
            ModelDownloadService.DownloadState.Error("m1", "boom"),
        )

        val downloadingState = buildAssetDownloadsUiState(DownloadQueueSnapshot(), downloading)
        assertTrue(downloadingState.serviceInProgress)
        assertTrue(downloadingState.hasAnyItem)

        val extractingState = buildAssetDownloadsUiState(DownloadQueueSnapshot(), extracting)
        assertTrue(extractingState.serviceInProgress)
        assertTrue(extractingState.hasAnyItem)

        inactiveStates.forEach { serviceState ->
            val state = buildAssetDownloadsUiState(DownloadQueueSnapshot(), serviceState)
            assertFalse(state.serviceInProgress)
            assertFalse(state.hasAnyItem)
        }
    }

    @Test
    fun activeDownloadPhase_mapsExtractingAndVerifyingAndFallsBackToTransferring() {
        assertEquals(ActiveDownloadPhase.EXTRACTING, activeDownloadPhase(DownloadTaskStatus.EXTRACTING))
        assertEquals(ActiveDownloadPhase.VERIFYING, activeDownloadPhase(DownloadTaskStatus.VERIFYING))
        assertEquals(ActiveDownloadPhase.TRANSFERRING, activeDownloadPhase(DownloadTaskStatus.DOWNLOADING))
        assertEquals(ActiveDownloadPhase.TRANSFERRING, activeDownloadPhase(DownloadTaskStatus.QUEUED))
        assertEquals(ActiveDownloadPhase.TRANSFERRING, activeDownloadPhase(DownloadTaskStatus.PAUSED))
        assertEquals(ActiveDownloadPhase.TRANSFERRING, activeDownloadPhase(DownloadTaskStatus.COMPLETED))
        assertEquals(ActiveDownloadPhase.TRANSFERRING, activeDownloadPhase(DownloadTaskStatus.FAILED))
    }

    @Test
    fun clampedDownloadProgress_clampsIntoZeroToOne() {
        assertEquals(0f, clampedDownloadProgress(-0.2f), 0f)
        assertEquals(0f, clampedDownloadProgress(0f), 0f)
        assertEquals(0.42f, clampedDownloadProgress(0.42f), 0f)
        assertEquals(1f, clampedDownloadProgress(1f), 0f)
        assertEquals(1f, clampedDownloadProgress(1.8f), 0f)
    }

    @Test
    fun downloadProgressPercent_truncatesLikeTheOriginalUi() {
        assertEquals(0, downloadProgressPercent(0f))
        assertEquals(50, downloadProgressPercent(0.5f))
        assertEquals(99, downloadProgressPercent(0.999f))
        assertEquals(100, downloadProgressPercent(1f))
    }

    @Test
    fun downloadProgressSummary_formatsPercentDownloadedAndTotal() {
        assertEquals(
            "50% · 512.0 KB / 1.0 MB",
            downloadProgressSummary(progress = 0.5f, downloadedBytes = 524_288L, totalBytes = 1_048_576L),
        )
        assertEquals(
            "12% · 0 B / 1.0 KB",
            downloadProgressSummary(progress = 0.123f, downloadedBytes = 0L, totalBytes = 1024L),
        )
    }

    @Test
    fun activeDownloadBytesSummary_fallsBackWhenTotalIsUnknown() {
        assertEquals(
            "1.5 KB",
            activeDownloadBytesSummary(
                item("m1", progress = 0.5f, downloadedBytes = 1536L, totalBytes = 0L),
            ),
        )
        assertEquals(
            "50% · 1.0 KB / 2.0 KB",
            activeDownloadBytesSummary(
                item("m1", progress = 0.5f, downloadedBytes = 1024L, totalBytes = 2048L),
            ),
        )
    }

    @Test
    fun activeDownloadMetaLine_appendsSpeedAndEtaWhenAvailable() {
        val line = activeDownloadMetaLine(
            item(
                id = "m1",
                progress = 0.5f,
                downloadedBytes = 524_288L,
                totalBytes = 1_048_576L,
                speedBytesPerSec = 1_048_576L,
                etaSeconds = 90L,
            ),
        )

        assertEquals("50% · 512.0 KB / 1.0 MB · 1.0 MB/s · ETA 01:30", line)
    }

    @Test
    fun activeDownloadMetaLine_omitsEmptySpeedAndEta() {
        val bare = activeDownloadMetaLine(
            item(
                id = "m1",
                progress = 0.5f,
                downloadedBytes = 512L,
                totalBytes = 0L,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
            ),
        )
        assertEquals("512 B", bare)

        val withZeroEtaAndKbSpeed = activeDownloadMetaLine(
            item(
                id = "m2",
                progress = 1f,
                downloadedBytes = 1024L,
                totalBytes = 1024L,
                speedBytesPerSec = 2048L,
                etaSeconds = 0L,
            ),
        )
        assertEquals("100% · 1.0 KB / 1.0 KB · 2 KB/s · ETA 00:00", withZeroEtaAndKbSpeed)
    }
}
