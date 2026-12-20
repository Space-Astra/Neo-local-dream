package io.github.xororz.localdream.service

import androidx.compose.runtime.Immutable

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
