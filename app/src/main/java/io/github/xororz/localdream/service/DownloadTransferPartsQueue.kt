package io.github.xororz.localdream.service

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
