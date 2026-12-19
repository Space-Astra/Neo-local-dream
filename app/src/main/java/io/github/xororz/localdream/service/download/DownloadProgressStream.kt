package io.github.xororz.localdream.service.download

import io.github.xororz.localdream.service.DownloadProgressSink
import io.github.xororz.localdream.service.EmaSpeedEstimator
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream

internal fun streamDownloadBody(
    input: InputStream,
    partFile: File,
    append: Boolean,
    startOffset: Long,
    finalFileBytes: Long,
    packageOffset: Long,
    packageTotal: Long,
    modelId: String,
    modelName: String,
    reusedComponents: Int,
    estimator: EmaSpeedEstimator,
    sink: DownloadProgressSink,
    nowMs: () -> Long = { System.currentTimeMillis() },
    mismatchMessage: (downloadedBytes: Long, finalFileBytes: Long) -> String,
) {
    var downloadedFileBytes = startOffset
    var lastUiUpdateMs = 0L
    estimator.reset(initialBytes = packageOffset + startOffset, nowMs = nowMs())

    BufferedOutputStream(FileOutputStream(partFile, append), DOWNLOAD_BUFFER_BYTES).use { output ->
        input.buffered(DOWNLOAD_BUFFER_BYTES).use { bufferedInput ->
            val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
            while (true) {
                val n = bufferedInput.read(buffer)
                if (n < 0) break
                output.write(buffer, 0, n)
                downloadedFileBytes += n

                val now = nowMs()
                val reportedDone = packageOffset + downloadedFileBytes
                val reportedTotal = resolveReportedTotalBytes(packageTotal, finalFileBytes)
                if (shouldReportDownloadProgress(now, lastUiUpdateMs, downloadedFileBytes, finalFileBytes)) {
                    lastUiUpdateMs = now
                    val speed = estimator.sample(reportedDone, now)
                    val eta = estimator.estimateEtaSeconds(reportedDone, reportedTotal)
                    sink.onProgress(
                        modelId = modelId,
                        modelName = modelName,
                        downloadedBytes = reportedDone,
                        totalBytes = reportedTotal,
                        speedBytesPerSec = speed,
                        etaSeconds = eta,
                        reusedComponents = reusedComponents,
                    )
                }
            }
        }
    }

    if (!isPartialDownloadComplete(finalFileBytes, downloadedFileBytes)) {
        throw IOException(mismatchMessage(downloadedFileBytes, finalFileBytes))
    }
}
