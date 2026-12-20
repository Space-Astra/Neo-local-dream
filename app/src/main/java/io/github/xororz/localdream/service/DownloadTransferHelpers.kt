package io.github.xororz.localdream.service

import java.io.File

/**
 * Compatibility facade for download transfer rules. The models, state machines
 * and pure rule implementations live in the same-package DownloadTransferParts
 * files; every entry point here keeps its original signature and behavior.
 */
object DownloadTransferHelpers {
    fun buildRangeHeader(existingBytes: Long): String? = buildTransferRangeHeader(existingBytes)

    fun evaluateRangeResponse(
        httpCode: Int,
        existingBytes: Long,
        contentLength: Long,
        contentRangeHeader: String?,
        expectedTotalBytes: Long = -1L,
    ): RangeDecision = evaluateTransferRangeResponse(
        httpCode = httpCode,
        existingBytes = existingBytes,
        contentLength = contentLength,
        contentRangeHeader = contentRangeHeader,
        expectedTotalBytes = expectedTotalBytes,
    )

    fun shouldAttachHfToken(url: String, token: String?): Boolean = shouldAttachHfAuthToken(url, token)

    fun verifyFileSha256(file: File, expectedSha256: String?): Boolean = verifyExpectedFileSha256(file, expectedSha256)

    fun computeFileSha256(file: File): String = computeFileContentSha256(file)

    fun formatSpeed(bytesPerSec: Long): String = formatTransferSpeed(bytesPerSec)

    fun formatEta(etaSeconds: Long): String = formatTransferEta(etaSeconds)
}
