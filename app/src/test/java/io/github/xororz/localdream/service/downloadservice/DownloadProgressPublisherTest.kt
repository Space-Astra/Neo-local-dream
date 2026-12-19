package io.github.xororz.localdream.service.downloadservice

import io.github.xororz.localdream.service.DownloadTaskSpec
import io.github.xororz.localdream.service.DownloadTaskStatus
import io.github.xororz.localdream.service.ModelDownloadService
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadProgressPublisherTest {
    private data class NotificationCall(
        val modelName: String,
        val progress: Float,
        val isExtracting: Boolean,
        val subText: String?,
    )

    private class RecordingNotifier : DownloadProgressNotifier {
        val calls = mutableListOf<NotificationCall>()

        override fun notifyProgress(modelName: String, progress: Float, isExtracting: Boolean, subText: String?) {
            calls += NotificationCall(modelName, progress, isExtracting, subText)
        }
    }

    private fun activeState(modelId: String = "m1"): DownloadServiceState {
        val state = DownloadServiceState()
        state.enqueue(
            DownloadTaskSpec(
                modelId = modelId,
                modelName = "Model $modelId",
                fileUrl = "https://example.test/$modelId",
                isZip = false,
                modelType = ModelDownloadService.TYPE_SD,
            ),
        )
        state.promoteNextIfIdle()
        return state
    }

    @Test
    fun onProgressUpdatesQueueAndDownloadStateThenNotifies() {
        val state = activeState()
        val notifier = RecordingNotifier()
        val publisher = DownloadProgressPublisher(state, notifier)

        publisher.onProgress(
            modelId = "m1",
            modelName = "Model One",
            downloadedBytes = 500L,
            totalBytes = 1000L,
            speedBytesPerSec = 1024L * 1024L,
            etaSeconds = 3L,
            reusedComponents = 2,
        )

        val active = state.queueState.value.activeItem!!
        assertEquals(DownloadTaskStatus.DOWNLOADING, active.status)
        assertEquals(0.5f, active.progress, 0f)
        assertEquals(500L, active.downloadedBytes)
        assertEquals(1000L, active.totalBytes)
        assertEquals(1024L * 1024L, active.speedBytesPerSec)
        assertEquals(3L, active.etaSeconds)
        assertEquals(2, active.reusedComponents)
        assertEquals(
            ModelDownloadService.DownloadState.Downloading(
                modelId = "m1",
                progress = 0.5f,
                downloadedBytes = 500L,
                totalBytes = 1000L,
                speedBytesPerSec = 1024L * 1024L,
                etaSeconds = 3L,
            ),
            state.downloadState.value,
        )
        assertEquals(
            listOf(NotificationCall("Model One", 0.5f, false, "1.0 MB/s · ETA 00:03")),
            notifier.calls,
        )
    }

    @Test
    fun onProgressWithUnknownTotalReportsZeroProgressAndBlankSubText() {
        val state = activeState()
        val notifier = RecordingNotifier()
        val publisher = DownloadProgressPublisher(state, notifier)

        publisher.onProgress(
            modelId = "m1",
            modelName = "Model One",
            downloadedBytes = 0L,
            totalBytes = 0L,
            speedBytesPerSec = 0L,
            etaSeconds = -1L,
            reusedComponents = 0,
        )

        val active = state.queueState.value.activeItem!!
        assertEquals(0f, active.progress, 0f)
        assertEquals(
            ModelDownloadService.DownloadState.Downloading(
                modelId = "m1",
                progress = 0f,
                downloadedBytes = 0L,
                totalBytes = 0L,
                speedBytesPerSec = 0L,
                etaSeconds = -1L,
            ),
            state.downloadState.value,
        )
        assertEquals(listOf(NotificationCall("Model One", 0f, false, null)), notifier.calls)
    }

    @Test
    fun onProgressClampsDownloadedBeyondTotalToOne() {
        val state = activeState()
        val notifier = RecordingNotifier()
        val publisher = DownloadProgressPublisher(state, notifier)

        publisher.onProgress(
            modelId = "m1",
            modelName = "Model One",
            downloadedBytes = 1200L,
            totalBytes = 1000L,
            speedBytesPerSec = -1L,
            etaSeconds = -2L,
            reusedComponents = 0,
        )

        assertEquals(1f, state.queueState.value.activeItem!!.progress, 0f)
        val download = state.downloadState.value as ModelDownloadService.DownloadState.Downloading
        assertEquals(1f, download.progress, 0f)
        assertEquals(1200L, download.downloadedBytes)
        assertEquals(1000L, download.totalBytes)
        assertEquals(listOf(NotificationCall("Model One", 1f, false, null)), notifier.calls)
    }

    @Test
    fun onVerifyingMarksQueueVerifyingAndNotifiesProgressAtFull() {
        val state = activeState()
        val notifier = RecordingNotifier()
        val publisher = DownloadProgressPublisher(state, notifier)
        publisher.onProgress("m1", "Model One", 500L, 1000L, 2048L, 2L, 1)

        publisher.onVerifying("Model One")

        val active = state.queueState.value.activeItem!!
        assertEquals(DownloadTaskStatus.VERIFYING, active.status)
        assertEquals(0L, active.speedBytesPerSec)
        assertEquals(-1L, active.etaSeconds)
        assertEquals(0.5f, active.progress, 0f)
        assertEquals(500L, active.downloadedBytes)
        assertEquals(1, active.reusedComponents)
        val download = state.downloadState.value as ModelDownloadService.DownloadState.Downloading
        assertEquals("m1", download.modelId)
        assertEquals(0.5f, download.progress, 0f)
        assertEquals(2, notifier.calls.size)
        assertEquals(NotificationCall("Model One", 1f, true, null), notifier.calls.last())
    }

    @Test
    fun onExtractingMarksQueueExtractingAndPublishesExtractingState() {
        val state = activeState()
        val notifier = RecordingNotifier()
        val publisher = DownloadProgressPublisher(state, notifier)

        publisher.onExtracting("m1", "Model One")

        val active = state.queueState.value.activeItem!!
        assertEquals(DownloadTaskStatus.EXTRACTING, active.status)
        assertEquals(0L, active.speedBytesPerSec)
        assertEquals(-1L, active.etaSeconds)
        assertEquals(ModelDownloadService.DownloadState.Extracting("m1"), state.downloadState.value)
        assertEquals(listOf(NotificationCall("Model One", 0f, true, null)), notifier.calls)
    }

    @Test
    fun stateIsAlreadyPublishedWhenNotifierRuns() {
        val state = activeState()
        var queueStatusAtNotify: DownloadTaskStatus? = null
        var publishedStateAtNotify: ModelDownloadService.DownloadState? = null
        val publisher = DownloadProgressPublisher(state) { _, _, _, _ ->
            queueStatusAtNotify = state.queueState.value.activeItem?.status
            publishedStateAtNotify = state.downloadState.value
        }

        publisher.onProgress("m1", "Model One", 100L, 200L, 0L, -1L, 0)

        assertEquals(DownloadTaskStatus.DOWNLOADING, queueStatusAtNotify)
        assertEquals(
            ModelDownloadService.DownloadState.Downloading("m1", 0.5f, 100L, 200L),
            publishedStateAtNotify,
        )

        publisher.onExtracting("m1", "Model One")

        assertEquals(DownloadTaskStatus.EXTRACTING, queueStatusAtNotify)
        assertEquals(ModelDownloadService.DownloadState.Extracting("m1"), publishedStateAtNotify)
    }
}
