package io.github.xororz.localdream.service

import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToLong

internal fun formatTransferSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return ""
    val mb = 1024.0 * 1024.0
    val kb = 1024.0
    return when {
        bytesPerSec >= mb -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / mb)
        bytesPerSec >= kb -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / kb)
        else -> "$bytesPerSec B/s"
    }
}

internal fun formatTransferEta(etaSeconds: Long): String {
    if (etaSeconds < 0L) return ""
    val hours = etaSeconds / 3600
    val minutes = (etaSeconds % 3600) / 60
    val seconds = etaSeconds % 60
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

/**
 * Exponential moving average (EMA) transfer speed & ETA tracker.
 */
class EmaSpeedEstimator(
    private val alpha: Double = 0.25,
    private val minSampleMs: Long = 250L,
) {
    private var lastSampleTimeMs: Long = -1L
    private var lastSampleBytes: Long = 0L
    private var emaBytesPerSec: Double = 0.0
    private var hasSample: Boolean = false

    fun reset(initialBytes: Long = 0L, nowMs: Long = 0L) {
        lastSampleBytes = initialBytes
        lastSampleTimeMs = nowMs
        emaBytesPerSec = 0.0
        hasSample = false
    }

    fun sample(currentBytes: Long, nowMs: Long): Long {
        if (lastSampleTimeMs < 0L) {
            lastSampleTimeMs = nowMs
            lastSampleBytes = currentBytes
            return 0L
        }
        val elapsedMs = nowMs - lastSampleTimeMs
        if (elapsedMs < minSampleMs) {
            return emaBytesPerSec.roundToLong()
        }
        val deltaBytes = (currentBytes - lastSampleBytes).coerceAtLeast(0L)
        val instant = (deltaBytes.toDouble() * 1000.0) / elapsedMs.toDouble()
        emaBytesPerSec = if (!hasSample) {
            hasSample = true
            instant
        } else {
            alpha * instant + (1.0 - alpha) * emaBytesPerSec
        }
        lastSampleTimeMs = nowMs
        lastSampleBytes = currentBytes
        return emaBytesPerSec.roundToLong()
    }

    fun currentSpeedBytesPerSec(): Long = emaBytesPerSec.roundToLong()

    fun estimateEtaSeconds(downloadedBytes: Long, totalBytes: Long): Long {
        if (totalBytes <= 0L) return -1L
        val remaining = totalBytes - downloadedBytes
        if (remaining <= 0L) return 0L
        if (emaBytesPerSec <= 1.0) return -1L
        return ceil(remaining.toDouble() / emaBytesPerSec).toLong()
    }
}
