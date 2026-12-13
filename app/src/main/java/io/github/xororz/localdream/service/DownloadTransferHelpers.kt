package io.github.xororz.localdream.service

import androidx.compose.runtime.Immutable
import java.io.File
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToLong

enum class DownloadTaskStatus {
    QUEUED,
    DOWNLOADING,
    VERIFYING,
    EXTRACTING,
    PAUSED,
    COMPLETED,
    FAILED,
}

@Immutable
data class DownloadFileEntry(
    val remote: String,
    val local: String,
    val sharedKey: String? = null,
    val sha256: String? = null,
)

@Immutable
data class DownloadTaskSpec(
    val modelId: String,
    val modelName: String,
    val fileUrl: String,
    val isZip: Boolean,
    val modelType: String,
    val fileEntries: List<DownloadFileEntry> = emptyList(),
    val markerFile: String? = null,
    val targetFileName: String? = null,
    val expectedSha256: String? = null,
)

@Immutable
data class DownloadQueueItem(
    val spec: DownloadTaskSpec,
    val status: DownloadTaskStatus,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long = -1L,
    val reusedComponents: Int = 0,
    val errorMessage: String? = null,
)

@Immutable
data class DownloadQueueSnapshot(
    val activeItem: DownloadQueueItem? = null,
    val queuedItems: List<DownloadQueueItem> = emptyList(),
    val pausedItems: List<DownloadQueueItem> = emptyList(),
    val failedItems: List<DownloadQueueItem> = emptyList(),
    val recentCompletedIds: List<String> = emptyList(),
) {
    val hasPendingWork: Boolean
        get() = activeItem != null || queuedItems.isNotEmpty()

    val hasPreservedPartials: Boolean
        get() = activeItem != null || queuedItems.isNotEmpty() || pausedItems.isNotEmpty()
}

sealed class RangeDecision {
    data class AppendFrom(val offset: Long, val expectedFinalBytes: Long) : RangeDecision()
    data class OverwriteFromZero(val expectedFinalBytes: Long) : RangeDecision()
    data class AlreadyComplete(val totalBytes: Long) : RangeDecision()
    data object ResetAndRetry : RangeDecision()
    data class HttpError(val code: Int) : RangeDecision()
}

object DownloadTransferHelpers {
    private val CONTENT_RANGE_PARTIAL = Regex("""^bytes\s+(\d+)-(\d+)/(\d+|\*)$""", RegexOption.IGNORE_CASE)
    private val CONTENT_RANGE_UNSATISFIABLE = Regex("""^bytes\s+\*/(\d+)$""", RegexOption.IGNORE_CASE)

    private val ALLOWED_HF_HOSTS = setOf(
        "huggingface.co",
        "hf.co",
        "hf-mirror.com",
    )

    fun buildRangeHeader(existingBytes: Long): String? = if (existingBytes > 0L) "bytes=$existingBytes-" else null

    fun evaluateRangeResponse(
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

    fun shouldAttachHfToken(url: String, token: String?): Boolean {
        if (token.isNullOrBlank()) return false
        return runCatching {
            val uri = URI(url)
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            val host = uri.host?.lowercase(Locale.ROOT) ?: return false
            ALLOWED_HF_HOSTS.any { allowed -> host == allowed || host.endsWith(".$allowed") }
        }.getOrDefault(false)
    }

    fun verifyFileSha256(file: File, expectedSha256: String?): Boolean {
        if (expectedSha256.isNullOrBlank()) return true
        if (!file.isFile) return false
        val actual = computeFileSha256(file)
        return actual.equals(expectedSha256.trim(), ignoreCase = true)
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(64 * 1024).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun formatSpeed(bytesPerSec: Long): String {
        if (bytesPerSec <= 0L) return ""
        val mb = 1024.0 * 1024.0
        val kb = 1024.0
        return when {
            bytesPerSec >= mb -> String.format(Locale.US, "%.1f MB/s", bytesPerSec / mb)
            bytesPerSec >= kb -> String.format(Locale.US, "%.0f KB/s", bytesPerSec / kb)
            else -> "$bytesPerSec B/s"
        }
    }

    fun formatEta(etaSeconds: Long): String {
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

/**
 * Pure ordered single-active-task download queue state machine.
 */
class DownloadQueueReducer {
    private var active: DownloadQueueItem? = null
    private val queued = ArrayDeque<DownloadQueueItem>()
    private val paused = linkedMapOf<String, DownloadQueueItem>()
    private val failed = linkedMapOf<String, DownloadQueueItem>()
    private val recentCompleted = ArrayDeque<String>()

    fun snapshot(): DownloadQueueSnapshot = DownloadQueueSnapshot(
        activeItem = active,
        queuedItems = queued.toList(),
        pausedItems = paused.values.toList(),
        failedItems = failed.values.toList(),
        recentCompletedIds = recentCompleted.toList(),
    )

    fun enqueue(spec: DownloadTaskSpec): DownloadQueueSnapshot {
        val id = spec.modelId
        if (active?.spec?.modelId == id) return snapshot()
        if (queued.any { it.spec.modelId == id }) return snapshot()
        val preserved = paused.remove(id) ?: failed.remove(id)
        val item = DownloadQueueItem(
            spec = spec,
            status = DownloadTaskStatus.QUEUED,
            progress = preserved?.progress ?: 0f,
            downloadedBytes = preserved?.downloadedBytes ?: 0L,
            totalBytes = preserved?.totalBytes ?: 0L,
            reusedComponents = preserved?.reusedComponents ?: 0,
        )
        queued.addLast(item)
        return snapshot()
    }

    fun promoteNextIfIdle(): DownloadQueueItem? {
        if (active != null) return null
        val next = queued.removeFirstOrNull() ?: return null
        active = next.copy(
            status = DownloadTaskStatus.DOWNLOADING,
            errorMessage = null,
        )
        return active
    }

    fun updateActive(
        status: DownloadTaskStatus = DownloadTaskStatus.DOWNLOADING,
        progress: Float? = null,
        downloadedBytes: Long? = null,
        totalBytes: Long? = null,
        speedBytesPerSec: Long? = null,
        etaSeconds: Long? = null,
        reusedComponents: Int? = null,
    ): DownloadQueueSnapshot {
        val cur = active ?: return snapshot()
        active = cur.copy(
            status = status,
            progress = progress ?: cur.progress,
            downloadedBytes = downloadedBytes ?: cur.downloadedBytes,
            totalBytes = totalBytes ?: cur.totalBytes,
            speedBytesPerSec = speedBytesPerSec ?: cur.speedBytesPerSec,
            etaSeconds = etaSeconds ?: cur.etaSeconds,
            reusedComponents = reusedComponents ?: cur.reusedComponents,
        )
        return snapshot()
    }

    /** Returns true if the paused item was the currently active task. */
    fun pause(modelId: String?): Boolean {
        val targetId = modelId ?: active?.spec?.modelId ?: return false
        val cur = active
        if (cur != null && cur.spec.modelId == targetId) {
            paused[targetId] = cur.copy(
                status = DownloadTaskStatus.PAUSED,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
            )
            active = null
            return true
        }
        val queuedIdx = queued.indexOfFirst { it.spec.modelId == targetId }
        if (queuedIdx >= 0) {
            val item = queued.removeAt(queuedIdx)
            paused[targetId] = item.copy(
                status = DownloadTaskStatus.PAUSED,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
            )
        }
        return false
    }

    fun resume(modelId: String): Boolean {
        val item = paused.remove(modelId) ?: failed.remove(modelId) ?: return false
        if (active?.spec?.modelId == modelId || queued.any { it.spec.modelId == modelId }) return false
        queued.addLast(
            item.copy(
                status = DownloadTaskStatus.QUEUED,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
                errorMessage = null,
            ),
        )
        return true
    }

    /**
     * Removes [modelId] (or active task if null) from active/queued/paused/failed.
     * Returns the removed [DownloadTaskSpec] paired with whether it was active.
     */
    fun cancel(modelId: String?): Pair<DownloadTaskSpec?, Boolean> {
        val targetId = modelId ?: active?.spec?.modelId ?: return null to false
        val cur = active
        if (cur != null && cur.spec.modelId == targetId) {
            active = null
            return cur.spec to true
        }
        val queuedIdx = queued.indexOfFirst { it.spec.modelId == targetId }
        if (queuedIdx >= 0) {
            return queued.removeAt(queuedIdx).spec to false
        }
        paused.remove(targetId)?.let { return it.spec to false }
        failed.remove(targetId)?.let { return it.spec to false }
        return null to false
    }

    fun markCompleted(modelId: String): DownloadQueueSnapshot {
        if (active?.spec?.modelId == modelId) {
            active = null
        }
        paused.remove(modelId)
        failed.remove(modelId)
        recentCompleted.remove(modelId)
        recentCompleted.addFirst(modelId)
        while (recentCompleted.size > 10) {
            recentCompleted.removeLast()
        }
        return snapshot()
    }

    fun markFailed(modelId: String, message: String): DownloadQueueSnapshot {
        val cur = active
        if (cur != null && cur.spec.modelId == modelId) {
            failed[modelId] = cur.copy(
                status = DownloadTaskStatus.FAILED,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
                errorMessage = message,
            )
            active = null
        }
        return snapshot()
    }

    fun dismissFailed(modelId: String): DownloadQueueSnapshot {
        failed.remove(modelId)
        return snapshot()
    }
}
