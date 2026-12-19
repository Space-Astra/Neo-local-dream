package io.github.xororz.localdream.service.downloadservice

import io.github.xororz.localdream.service.DownloadQueueItem
import io.github.xororz.localdream.service.DownloadTransferHelpers
import io.github.xororz.localdream.service.ModelDownloadService

internal fun computeDownloadProgress(downloadedBytes: Long, totalBytes: Long): Float = if (totalBytes > 0L) {
    (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
} else {
    0f
}

internal fun buildProgressDetail(speedBytesPerSec: Long, etaSeconds: Long): String? {
    val speed = DownloadTransferHelpers.formatSpeed(speedBytesPerSec)
    val eta = DownloadTransferHelpers.formatEta(etaSeconds)
    return buildString {
        if (speed.isNotEmpty()) append(speed)
        if (eta.isNotEmpty()) {
            if (isNotEmpty()) append(" · ")
            append("ETA $eta")
        }
    }.ifEmpty { null }
}

internal fun shouldClearTerminalState(state: ModelDownloadService.DownloadState, finishedId: String): Boolean = (state is ModelDownloadService.DownloadState.Success && state.modelId == finishedId) ||
    (state is ModelDownloadService.DownloadState.Error && state.modelId == finishedId)

internal fun shouldResetActiveStateToIdle(state: ModelDownloadService.DownloadState): Boolean = state is ModelDownloadService.DownloadState.Downloading || state is ModelDownloadService.DownloadState.Extracting

internal fun DownloadQueueItem.toInitialDownloadingState(): ModelDownloadService.DownloadState.Downloading = ModelDownloadService.DownloadState.Downloading(
    modelId = spec.modelId,
    progress = progress,
    downloadedBytes = downloadedBytes,
    totalBytes = totalBytes,
)
