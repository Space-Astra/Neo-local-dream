package io.github.xororz.localdream.service.download

import io.github.xororz.localdream.service.RangeDecision

internal const val DOWNLOAD_PROGRESS_INTERVAL_MS = 400L
internal const val DOWNLOAD_BUFFER_BYTES = 64 * 1024

internal sealed class DownloadResponsePlan {
    data class AlreadyComplete(val totalBytes: Long) : DownloadResponsePlan()
    data object RetryFromZero : DownloadResponsePlan()
    data class RejectReset(val httpCode: Int) : DownloadResponsePlan()
    data class HttpError(val code: Int) : DownloadResponsePlan()
    data class Stream(
        val append: Boolean,
        val startOffset: Long,
        val expectedFinalBytes: Long,
    ) : DownloadResponsePlan()
}

internal fun planDownloadResponse(
    decision: RangeDecision,
    allowResetRetry: Boolean,
    httpCode: Int,
): DownloadResponsePlan = when (decision) {
    is RangeDecision.AlreadyComplete -> DownloadResponsePlan.AlreadyComplete(decision.totalBytes)

    is RangeDecision.ResetAndRetry -> {
        if (allowResetRetry) {
            DownloadResponsePlan.RetryFromZero
        } else {
            DownloadResponsePlan.RejectReset(httpCode)
        }
    }

    is RangeDecision.HttpError -> DownloadResponsePlan.HttpError(decision.code)

    is RangeDecision.AppendFrom -> DownloadResponsePlan.Stream(
        append = true,
        startOffset = decision.offset,
        expectedFinalBytes = decision.expectedFinalBytes,
    )

    is RangeDecision.OverwriteFromZero -> DownloadResponsePlan.Stream(
        append = false,
        startOffset = 0L,
        expectedFinalBytes = decision.expectedFinalBytes,
    )
}

internal fun resolveReportedTotalBytes(packageTotal: Long, finalFileBytes: Long): Long = if (packageTotal > 0L) packageTotal else finalFileBytes

internal fun shouldReportDownloadProgress(
    nowMs: Long,
    lastUiUpdateMs: Long,
    downloadedFileBytes: Long,
    finalFileBytes: Long,
): Boolean = nowMs - lastUiUpdateMs >= DOWNLOAD_PROGRESS_INTERVAL_MS ||
    (finalFileBytes > 0L && downloadedFileBytes == finalFileBytes)

internal fun isPartialDownloadComplete(finalFileBytes: Long, downloadedFileBytes: Long): Boolean = finalFileBytes <= 0L || downloadedFileBytes == finalFileBytes

internal fun resolveCompletedBytes(expectedBytes: Long, actualBytes: Long): Long = if (expectedBytes > 0L) expectedBytes else actualBytes

internal fun isPackageFileAlreadyComplete(
    isFile: Boolean,
    actualBytes: Long,
    expectedBytes: Long,
): Boolean = isFile && expectedBytes > 0L && actualBytes == expectedBytes

internal fun resolvePackageTotalBytes(remoteSizes: Collection<Long>): Long = remoteSizes.sumOf { it.coerceAtLeast(0L) }

internal fun resolveSinglePartFileName(modelId: String): String = "$modelId.part"

internal fun resolveExtractTempDirName(modelId: String): String = "${modelId}_extract"

internal fun resolvePackagePartFileName(localName: String): String = "$localName.part"

internal fun resolveUpscalerStorageFileName(
    targetFileName: String?,
    mnnFileName: String,
    defaultFileName: String,
): String = if (targetFileName == mnnFileName) mnnFileName else defaultFileName

internal fun resolveZipEntryFileName(entryName: String): String? {
    val fileName = entryName.substringAfterLast('/')
    return fileName.takeIf { it.isNotEmpty() && !it.startsWith(".") && !it.startsWith("__MACOSX") }
}

internal fun isAdoptableSiblingCandidate(
    directoryName: String,
    targetModelId: String,
    isDirectory: Boolean,
    fileIsFile: Boolean,
    fileSize: Long,
    expectedSize: Long,
): Boolean = isDirectory &&
    directoryName != targetModelId &&
    fileIsFile &&
    fileSize == expectedSize
