package io.github.xororz.localdream.service.downloadservice

import io.github.xororz.localdream.service.DownloadProgressSink
import io.github.xororz.localdream.service.DownloadTaskStatus
import io.github.xororz.localdream.service.ModelDownloadService

internal fun interface DownloadProgressNotifier {
    fun notifyProgress(modelName: String, progress: Float, isExtracting: Boolean, subText: String?)
}

/**
 * Translates engine progress callbacks into queue/download state updates and
 * notification calls, preserving the service's original publication order.
 */
internal class DownloadProgressPublisher(
    private val state: DownloadServiceState,
    private val notifier: DownloadProgressNotifier,
) : DownloadProgressSink {
    override fun onProgress(
        modelId: String,
        modelName: String,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        etaSeconds: Long,
        reusedComponents: Int,
    ) {
        val progress = computeDownloadProgress(downloadedBytes, totalBytes)
        state.updateActive(
            status = DownloadTaskStatus.DOWNLOADING,
            progress = progress,
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
            speedBytesPerSec = speedBytesPerSec,
            etaSeconds = etaSeconds,
            reusedComponents = reusedComponents,
        )
        state.setDownloadState(
            ModelDownloadService.DownloadState.Downloading(
                modelId = modelId,
                progress = progress,
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
                speedBytesPerSec = speedBytesPerSec,
                etaSeconds = etaSeconds,
            ),
        )
        val subText = buildProgressDetail(speedBytesPerSec, etaSeconds)
        notifier.notifyProgress(modelName, progress, false, subText)
    }

    override fun onVerifying(modelName: String) {
        state.updateActive(
            status = DownloadTaskStatus.VERIFYING,
            speedBytesPerSec = 0L,
            etaSeconds = -1L,
        )
        notifier.notifyProgress(modelName, 1f, true, null)
    }

    override fun onExtracting(modelId: String, modelName: String) {
        state.updateActive(
            status = DownloadTaskStatus.EXTRACTING,
            speedBytesPerSec = 0L,
            etaSeconds = -1L,
        )
        state.setDownloadState(ModelDownloadService.DownloadState.Extracting(modelId))
        notifier.notifyProgress(modelName, 0f, true, null)
    }
}
