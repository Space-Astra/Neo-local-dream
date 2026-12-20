package io.github.xororz.localdream.service

sealed class RangeDecision {
    data class AppendFrom(val offset: Long, val expectedFinalBytes: Long) : RangeDecision()
    data class OverwriteFromZero(val expectedFinalBytes: Long) : RangeDecision()
    data class AlreadyComplete(val totalBytes: Long) : RangeDecision()
    data object ResetAndRetry : RangeDecision()
    data class HttpError(val code: Int) : RangeDecision()
}

private val CONTENT_RANGE_PARTIAL = Regex("""^bytes\s+(\d+)-(\d+)/(\d+|\*)$""", RegexOption.IGNORE_CASE)
private val CONTENT_RANGE_UNSATISFIABLE = Regex("""^bytes\s+\*/(\d+)$""", RegexOption.IGNORE_CASE)

internal fun buildTransferRangeHeader(existingBytes: Long): String? = if (existingBytes > 0L) "bytes=$existingBytes-" else null

internal fun evaluateTransferRangeResponse(
    httpCode: Int,
    existingBytes: Long,
    contentLength: Long,
    contentRangeHeader: String?,
    expectedTotalBytes: Long = -1L,
): RangeDecision = when (httpCode) {
    206 -> {
        val match = contentRangeHeader?.trim()?.let { CONTENT_RANGE_PARTIAL.matchEntire(it) }
        if (match != null) {
            val start = match.groupValues[1].toLongOrNull() ?: -1L
            val totalGroup = match.groupValues[3]
            val totalFromRange = if (totalGroup == "*") -1L else (totalGroup.toLongOrNull() ?: -1L)
            if (start != existingBytes) {
                RangeDecision.ResetAndRetry
            } else {
                val resolvedTotal = when {
                    totalFromRange > 0L -> totalFromRange
                    contentLength > 0L -> existingBytes + contentLength
                    else -> expectedTotalBytes
                }
                RangeDecision.AppendFrom(offset = existingBytes, expectedFinalBytes = resolvedTotal)
            }
        } else if (existingBytes > 0L) {
            val resolvedTotal = if (contentLength > 0L) existingBytes + contentLength else expectedTotalBytes
            RangeDecision.AppendFrom(offset = existingBytes, expectedFinalBytes = resolvedTotal)
        } else {
            RangeDecision.OverwriteFromZero(expectedFinalBytes = contentLength)
        }
    }

    200 -> RangeDecision.OverwriteFromZero(expectedFinalBytes = contentLength)

    416 -> {
        val totalFromRange = contentRangeHeader?.trim()
            ?.let { CONTENT_RANGE_UNSATISFIABLE.matchEntire(it) }
            ?.groupValues?.get(1)?.toLongOrNull() ?: -1L
        val knownTotal = if (totalFromRange > 0L) totalFromRange else expectedTotalBytes
        if (knownTotal > 0L && existingBytes == knownTotal) {
            RangeDecision.AlreadyComplete(totalBytes = knownTotal)
        } else {
            RangeDecision.ResetAndRetry
        }
    }

    else -> RangeDecision.HttpError(httpCode)
}
