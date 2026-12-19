package io.github.xororz.localdream.service.downloadservice

import io.github.xororz.localdream.service.DownloadQueueSnapshot
import io.github.xororz.localdream.service.DownloadTaskSpec
import io.github.xororz.localdream.service.DownloadTaskStatus
import io.github.xororz.localdream.service.ModelDownloadService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadServiceStateTest {
    private fun spec(id: String, type: String = ModelDownloadService.TYPE_SD): DownloadTaskSpec = DownloadTaskSpec(
        modelId = id,
        modelName = "Model $id",
        fileUrl = "https://example.test/$id",
        isZip = false,
        modelType = type,
    )

    @Test
    fun initialStateIsIdleAndEmpty() {
        val state = DownloadServiceState()

        assertEquals(ModelDownloadService.DownloadState.Idle, state.downloadState.value)
        assertEquals(DownloadQueueSnapshot(), state.queueState.value)
        assertFalse(state.hasPendingWork())
        assertFalse(state.hasQueuedWork())
    }

    @Test
    fun enqueueAndPromotePublishOrderedQueueWithoutChangingDownloadState() {
        val state = DownloadServiceState()
        state.enqueue(spec("a"))
        state.enqueue(spec("b"))
        state.enqueue(spec("a"))

        assertEquals(listOf("a", "b"), state.queueState.value.queuedItems.map { it.spec.modelId })
        assertNull(state.queueState.value.activeItem)
        assertTrue(state.hasPendingWork())
        assertTrue(state.hasQueuedWork())
        assertEquals(ModelDownloadService.DownloadState.Idle, state.downloadState.value)

        val promoted = state.promoteNextIfIdle()
        assertEquals("a", promoted?.spec?.modelId)
        assertEquals(DownloadTaskStatus.DOWNLOADING, promoted?.status)
        assertEquals("a", state.queueState.value.activeItem?.spec?.modelId)
        assertEquals(listOf("b"), state.queueState.value.queuedItems.map { it.spec.modelId })
        assertNull(state.promoteNextIfIdle())
        assertEquals(DownloadTaskStatus.DOWNLOADING, state.queueState.value.activeItem?.status)
        assertTrue(state.hasPendingWork())
        assertTrue(state.hasQueuedWork())
        assertEquals(ModelDownloadService.DownloadState.Idle, state.downloadState.value)
    }

    @Test
    fun pauseMovesActiveOrQueuedItemToPausedAndReportsWhetherActive() {
        val state = DownloadServiceState()
        state.enqueue(spec("a"))
        state.enqueue(spec("b"))
        state.promoteNextIfIdle()

        assertFalse(state.pause("b"))
        assertEquals("a", state.queueState.value.activeItem?.spec?.modelId)
        assertTrue(state.queueState.value.queuedItems.isEmpty())
        assertEquals(listOf("b"), state.queueState.value.pausedItems.map { it.spec.modelId })
        assertEquals(DownloadTaskStatus.PAUSED, state.queueState.value.pausedItems.single().status)
        assertFalse(state.hasQueuedWork())
        assertTrue(state.hasPendingWork())

        assertTrue(state.pause(null))
        assertNull(state.queueState.value.activeItem)
        assertEquals(listOf("b", "a"), state.queueState.value.pausedItems.map { it.spec.modelId })
        assertFalse(state.hasPendingWork())
        assertFalse(state.hasQueuedWork())

        assertFalse(state.pause(null))
        assertFalse(state.pause("missing"))
        assertEquals(ModelDownloadService.DownloadState.Idle, state.downloadState.value)
    }

    @Test
    fun resumeRequeuesPausedAndFailedItemsOnlyOnce() {
        val state = DownloadServiceState()
        state.enqueue(spec("a"))
        state.promoteNextIfIdle()
        assertTrue(state.pause("a"))

        assertTrue(state.resume("a"))
        assertEquals(listOf("a"), state.queueState.value.queuedItems.map { it.spec.modelId })
        assertEquals(DownloadTaskStatus.QUEUED, state.queueState.value.queuedItems.single().status)
        assertTrue(state.queueState.value.pausedItems.isEmpty())
        assertFalse(state.resume("a"))
        assertFalse(state.resume("missing"))

        state.promoteNextIfIdle()
        state.markFailed("a", "boom")
        assertEquals(listOf("a"), state.queueState.value.failedItems.map { it.spec.modelId })

        assertTrue(state.resume("a"))
        assertEquals(listOf("a"), state.queueState.value.queuedItems.map { it.spec.modelId })
        assertTrue(state.queueState.value.failedItems.isEmpty())
        assertNull(state.queueState.value.activeItem)
    }

    @Test
    fun cancelReturnsRemovedSpecAndWhetherItWasActive() {
        val state = DownloadServiceState()
        state.enqueue(spec("a"))
        state.enqueue(spec("b"))
        state.promoteNextIfIdle()

        val queuedCancel = state.cancel("b")
        assertEquals("b", queuedCancel.first?.modelId)
        assertFalse(queuedCancel.second)
        assertEquals("a", state.queueState.value.activeItem?.spec?.modelId)
        assertTrue(state.queueState.value.queuedItems.isEmpty())

        val activeCancel = state.cancel(null)
        assertEquals("a", activeCancel.first?.modelId)
        assertTrue(activeCancel.second)
        assertNull(state.queueState.value.activeItem)
        assertFalse(state.hasPendingWork())

        val missingCancel = state.cancel("missing")
        assertNull(missingCancel.first)
        assertFalse(missingCancel.second)

        state.enqueue(spec("c"))
        state.promoteNextIfIdle()
        state.updateActive(progress = 0.4f, downloadedBytes = 40L, totalBytes = 100L)
        assertTrue(state.pause("c"))
        val pausedCancel = state.cancel("c")
        assertEquals("c", pausedCancel.first?.modelId)
        assertFalse(pausedCancel.second)
        assertTrue(state.queueState.value.pausedItems.isEmpty())

        state.enqueue(spec("d"))
        state.promoteNextIfIdle()
        state.markFailed("d", "offline")
        val failedCancel = state.cancel("d")
        assertEquals("d", failedCancel.first?.modelId)
        assertFalse(failedCancel.second)
        assertTrue(state.queueState.value.failedItems.isEmpty())

        state.enqueue(spec("e"))
        state.promoteNextIfIdle()
        state.updateActive(progress = 0.25f)
        state.markCompleted("e")
        val completedCancel = state.cancel("e")
        assertNull(completedCancel.first)
        assertFalse(completedCancel.second)
    }

    @Test
    fun markFailedStoresFailureDetailsAndDismissFailedClearsIt() {
        val state = DownloadServiceState()
        state.enqueue(spec("a"))
        state.promoteNextIfIdle()
        state.updateActive(
            progress = 0.75f,
            downloadedBytes = 75L,
            totalBytes = 100L,
            speedBytesPerSec = 12L,
            etaSeconds = 3L,
        )

        state.markFailed("other", "ignored")
        assertEquals("a", state.queueState.value.activeItem?.spec?.modelId)
        assertTrue(state.queueState.value.failedItems.isEmpty())

        state.markFailed("a", "Network lost")
        assertNull(state.queueState.value.activeItem)
        val failed = state.queueState.value.failedItems.single()
        assertEquals("a", failed.spec.modelId)
        assertEquals(DownloadTaskStatus.FAILED, failed.status)
        assertEquals("Network lost", failed.errorMessage)
        assertEquals(0.75f, failed.progress, 0f)
        assertEquals(75L, failed.downloadedBytes)
        assertEquals(0L, failed.speedBytesPerSec)
        assertEquals(-1L, failed.etaSeconds)
        assertFalse(state.hasPendingWork())

        state.dismissFailed("missing")
        assertEquals(1, state.queueState.value.failedItems.size)
        state.dismissFailed("a")
        assertTrue(state.queueState.value.failedItems.isEmpty())
    }

    @Test
    fun updateActiveMutatesOnlyActiveItemAndPreservesUnspecifiedFields() {
        val state = DownloadServiceState()
        state.enqueue(spec("a"))
        state.promoteNextIfIdle()

        state.updateActive(
            status = DownloadTaskStatus.DOWNLOADING,
            progress = 0.5f,
            downloadedBytes = 500L,
            totalBytes = 1000L,
            speedBytesPerSec = 2048L,
            etaSeconds = 4L,
            reusedComponents = 3,
        )
        val downloading = state.queueState.value.activeItem!!
        assertEquals(DownloadTaskStatus.DOWNLOADING, downloading.status)
        assertEquals(0.5f, downloading.progress, 0f)
        assertEquals(500L, downloading.downloadedBytes)
        assertEquals(1000L, downloading.totalBytes)
        assertEquals(2048L, downloading.speedBytesPerSec)
        assertEquals(4L, downloading.etaSeconds)
        assertEquals(3, downloading.reusedComponents)

        state.updateActive(status = DownloadTaskStatus.VERIFYING, speedBytesPerSec = 0L, etaSeconds = -1L)
        val verifying = state.queueState.value.activeItem!!
        assertEquals(DownloadTaskStatus.VERIFYING, verifying.status)
        assertEquals(0.5f, verifying.progress, 0f)
        assertEquals(500L, verifying.downloadedBytes)
        assertEquals(1000L, verifying.totalBytes)
        assertEquals(0L, verifying.speedBytesPerSec)
        assertEquals(-1L, verifying.etaSeconds)
        assertEquals(3, verifying.reusedComponents)

        state.updateActive(status = DownloadTaskStatus.EXTRACTING, speedBytesPerSec = 0L, etaSeconds = -1L)
        val extracting = state.queueState.value.activeItem!!
        assertEquals(DownloadTaskStatus.EXTRACTING, extracting.status)
        assertEquals(0.5f, extracting.progress, 0f)
        assertEquals(3, extracting.reusedComponents)
        assertEquals(ModelDownloadService.DownloadState.Idle, state.downloadState.value)
    }

    @Test
    fun updateActiveWithoutActiveItemKeepsSnapshotUnchanged() {
        val state = DownloadServiceState()
        state.enqueue(spec("a"))
        val before = state.queueState.value

        state.updateActive(progress = 0.9f, downloadedBytes = 90L, totalBytes = 100L)

        assertEquals(before, state.queueState.value)
    }

    @Test
    fun markCompletedClearsActiveAndKeepsTenRecentIdsNewestFirst() {
        val state = DownloadServiceState()
        state.enqueue(spec("active"))
        state.enqueue(spec("waiting"))
        state.promoteNextIfIdle()

        state.markCompleted("active")
        assertNull(state.queueState.value.activeItem)
        assertEquals(listOf("waiting"), state.queueState.value.queuedItems.map { it.spec.modelId })
        assertEquals(listOf("active"), state.queueState.value.recentCompletedIds)
        assertEquals(ModelDownloadService.DownloadState.Idle, state.downloadState.value)

        val fresh = DownloadServiceState()
        for (i in 1..11) {
            val id = "m$i"
            fresh.enqueue(spec(id))
            fresh.promoteNextIfIdle()
            fresh.markCompleted(id)
        }
        val recent = fresh.queueState.value.recentCompletedIds
        assertEquals(10, recent.size)
        assertEquals("m11", recent.first())
        assertEquals("m2", recent.last())
        assertNull(fresh.queueState.value.activeItem)
    }
}
