package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.service.DownloadQueueItem
import io.github.xororz.localdream.service.DownloadQueueSnapshot
import io.github.xororz.localdream.service.DownloadTaskStatus
import io.github.xororz.localdream.service.DownloadTransferHelpers
import io.github.xororz.localdream.service.ModelDownloadService

/** Downloads-tab list sections derived from the queue snapshot and service state. */
@Immutable
data class AssetDownloadsUiState(
    val activeItem: DownloadQueueItem? = null,
    val queuedItems: List<DownloadQueueItem> = emptyList(),
    val pausedItems: List<DownloadQueueItem> = emptyList(),
    val failedItems: List<DownloadQueueItem> = emptyList(),
    val serviceInProgress: Boolean = false,
) {
    val hasAnyItem: Boolean
        get() = activeItem != null ||
            queuedItems.isNotEmpty() ||
            pausedItems.isNotEmpty() ||
            failedItems.isNotEmpty() ||
            serviceInProgress
}

fun buildAssetDownloadsUiState(
    queue: DownloadQueueSnapshot,
    downloadState: ModelDownloadService.DownloadState,
): AssetDownloadsUiState = AssetDownloadsUiState(
    activeItem = queue.activeItem,
    queuedItems = queue.queuedItems,
    pausedItems = queue.pausedItems,
    failedItems = queue.failedItems,
    serviceInProgress = downloadState is ModelDownloadService.DownloadState.Downloading ||
        downloadState is ModelDownloadService.DownloadState.Extracting,
)

/** Which title and indicator branch an active download card takes. */
enum class ActiveDownloadPhase { EXTRACTING, VERIFYING, TRANSFERRING }

fun activeDownloadPhase(status: DownloadTaskStatus): ActiveDownloadPhase = when (status) {
    DownloadTaskStatus.EXTRACTING -> ActiveDownloadPhase.EXTRACTING
    DownloadTaskStatus.VERIFYING -> ActiveDownloadPhase.VERIFYING
    else -> ActiveDownloadPhase.TRANSFERRING
}

/** Progress-bar fraction clamped into 0..1. */
fun clampedDownloadProgress(progress: Float): Float = progress.coerceIn(0f, 1f)

fun downloadProgressPercent(progress: Float): Int = (progress * 100).toInt()

/** "50% · 512.0 KB / 1.0 MB" line shared by active and queued/paused cards. */
fun downloadProgressSummary(
    progress: Float,
    downloadedBytes: Long,
    totalBytes: Long,
): String = "${downloadProgressPercent(progress)}% · " +
    "${AssetInventoryRepository.formatBytes(downloadedBytes)} / " +
    AssetInventoryRepository.formatBytes(totalBytes)

/** Active-card byte line: falls back to downloaded bytes alone when total is unknown. */
fun activeDownloadBytesSummary(item: DownloadQueueItem): String = if (item.totalBytes > 0L) {
    downloadProgressSummary(item.progress, item.downloadedBytes, item.totalBytes)
} else {
    AssetInventoryRepository.formatBytes(item.downloadedBytes)
}

/** Active-card metadata line: bytes/progress, optional speed, optional ETA. */
fun activeDownloadMetaLine(item: DownloadQueueItem): String {
    val speedText = DownloadTransferHelpers.formatSpeed(item.speedBytesPerSec)
    val etaText = DownloadTransferHelpers.formatEta(item.etaSeconds)
    return buildList {
        add(activeDownloadBytesSummary(item))
        if (speedText.isNotEmpty()) add(speedText)
        if (etaText.isNotEmpty()) add("ETA $etaText")
    }.joinToString(" · ")
}
