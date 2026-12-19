package io.github.xororz.localdream.service.downloadservice

import io.github.xororz.localdream.service.DownloadQueueItem
import io.github.xororz.localdream.service.DownloadQueueReducer
import io.github.xororz.localdream.service.DownloadQueueSnapshot
import io.github.xororz.localdream.service.DownloadTaskSpec
import io.github.xororz.localdream.service.DownloadTaskStatus
import io.github.xororz.localdream.service.ModelDownloadService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Thread-safe holder for the download queue reducer and the published
 * [ModelDownloadService.DownloadState] / [DownloadQueueSnapshot] flows.
 */
internal class DownloadServiceState {
    private val lock = Any()
    private val reducer = DownloadQueueReducer()

    private val mutableDownloadState = MutableStateFlow<ModelDownloadService.DownloadState>(
        ModelDownloadService.DownloadState.Idle,
    )
    val downloadState: StateFlow<ModelDownloadService.DownloadState> = mutableDownloadState.asStateFlow()

    private val mutableQueueState = MutableStateFlow(DownloadQueueSnapshot())
    val queueState: StateFlow<DownloadQueueSnapshot> = mutableQueueState.asStateFlow()

    fun enqueue(spec: DownloadTaskSpec) {
        synchronized(lock) {
            mutableQueueState.value = reducer.enqueue(spec)
        }
    }

    fun pause(modelId: String?): Boolean = synchronized(lock) {
        val wasActive = reducer.pause(modelId)
        mutableQueueState.value = reducer.snapshot()
        wasActive
    }

    fun resume(modelId: String): Boolean = synchronized(lock) {
        val resumed = reducer.resume(modelId)
        mutableQueueState.value = reducer.snapshot()
        resumed
    }

    fun cancel(modelId: String?): Pair<DownloadTaskSpec?, Boolean> = synchronized(lock) {
        val result = reducer.cancel(modelId)
        mutableQueueState.value = reducer.snapshot()
        result
    }

    fun dismissFailed(modelId: String) {
        synchronized(lock) {
            mutableQueueState.value = reducer.dismissFailed(modelId)
        }
    }

    fun promoteNextIfIdle(): DownloadQueueItem? = synchronized(lock) {
        val item = reducer.promoteNextIfIdle()
        mutableQueueState.value = reducer.snapshot()
        item
    }

    fun markCompleted(modelId: String) {
        synchronized(lock) {
            mutableQueueState.value = reducer.markCompleted(modelId)
        }
    }

    fun markFailed(modelId: String, message: String) {
        synchronized(lock) {
            mutableQueueState.value = reducer.markFailed(modelId, message)
        }
    }

    fun updateActive(
        status: DownloadTaskStatus = DownloadTaskStatus.DOWNLOADING,
        progress: Float? = null,
        downloadedBytes: Long? = null,
        totalBytes: Long? = null,
        speedBytesPerSec: Long? = null,
        etaSeconds: Long? = null,
        reusedComponents: Int? = null,
    ) {
        synchronized(lock) {
            mutableQueueState.value = reducer.updateActive(
                status = status,
                progress = progress,
                downloadedBytes = downloadedBytes,
                totalBytes = totalBytes,
                speedBytesPerSec = speedBytesPerSec,
                etaSeconds = etaSeconds,
                reusedComponents = reusedComponents,
            )
        }
    }

    fun hasQueuedWork(): Boolean = synchronized(lock) {
        mutableQueueState.value.queuedItems.isNotEmpty()
    }

    fun hasPendingWork(): Boolean = synchronized(lock) {
        mutableQueueState.value.hasPendingWork
    }

    fun setDownloadState(state: ModelDownloadService.DownloadState) {
        mutableDownloadState.value = state
    }

    fun currentDownloadState(): ModelDownloadService.DownloadState = mutableDownloadState.value
}
