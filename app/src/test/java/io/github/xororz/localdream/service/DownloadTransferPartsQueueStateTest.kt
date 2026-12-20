package io.github.xororz.localdream.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadTransferPartsQueueStateTest {
    private fun spec(id: String, type: String = "sd"): DownloadTaskSpec = DownloadTaskSpec(
        modelId = id,
        modelName = "Model $id",
        fileUrl = "https://example.com/$id",
        isZip = true,
        modelType = type,
    )

    @Test
    fun queueSnapshotDerivedFlags() {
        val empty = DownloadQueueSnapshot()
        assertFalse(empty.hasPendingWork)
        assertFalse(empty.hasPreservedPartials)

        val queuedItem = DownloadQueueItem(spec("q"), DownloadTaskStatus.QUEUED)
        val queuedOnly = DownloadQueueSnapshot(queuedItems = listOf(queuedItem))
        assertTrue(queuedOnly.hasPendingWork)
        assertTrue(queuedOnly.hasPreservedPartials)

        val activeItem = DownloadQueueItem(spec("a"), DownloadTaskStatus.DOWNLOADING)
        val activeOnly = DownloadQueueSnapshot(activeItem = activeItem)
        assertTrue(activeOnly.hasPendingWork)
        assertTrue(activeOnly.hasPreservedPartials)

        val pausedOnly = DownloadQueueSnapshot(
            pausedItems = listOf(DownloadQueueItem(spec("p"), DownloadTaskStatus.PAUSED)),
        )
        assertFalse(pausedOnly.hasPendingWork)
        assertTrue(pausedOnly.hasPreservedPartials)

        val failedOnly = DownloadQueueSnapshot(
            failedItems = listOf(DownloadQueueItem(spec("f"), DownloadTaskStatus.FAILED, errorMessage = "x")),
        )
        assertFalse(failedOnly.hasPendingWork)
        assertFalse(failedOnly.hasPreservedPartials)

        val completedOnly = DownloadQueueSnapshot(recentCompletedIds = listOf("done"))
        assertFalse(completedOnly.hasPendingWork)
        assertFalse(completedOnly.hasPreservedPartials)
    }

    @Test
    fun queuePauseAndRetryPreserveProgress() {
        val reducer = DownloadQueueReducer()
        val specA = spec("a")
        reducer.enqueue(specA)

        assertFalse(reducer.pause("a"))
        val pausedWhileQueued = reducer.snapshot()
        assertNull(pausedWhileQueued.activeItem)
        assertTrue(pausedWhileQueued.queuedItems.isEmpty())
        val queuedPausedItem = pausedWhileQueued.pausedItems.single()
        assertEquals(DownloadTaskStatus.PAUSED, queuedPausedItem.status)
        assertEquals(0L, queuedPausedItem.speedBytesPerSec)
        assertEquals(-1L, queuedPausedItem.etaSeconds)

        reducer.enqueue(specA)
        val requeued = reducer.snapshot()
        assertTrue(requeued.pausedItems.isEmpty())
        assertEquals(DownloadTaskStatus.QUEUED, requeued.queuedItems.single().status)
        val promoted = reducer.promoteNextIfIdle()
        assertEquals("a", promoted?.spec?.modelId)
        assertNull(promoted?.errorMessage)

        reducer.updateActive(
            status = DownloadTaskStatus.EXTRACTING,
            progress = 0.4f,
            downloadedBytes = 400L,
            totalBytes = 1000L,
            speedBytesPerSec = 50L,
            etaSeconds = 20L,
            reusedComponents = 2,
        )
        assertTrue(reducer.pause(null))
        val pausedActive = reducer.snapshot().pausedItems.single()
        assertEquals(DownloadTaskStatus.PAUSED, pausedActive.status)
        assertEquals(0.4f, pausedActive.progress, 0f)
        assertEquals(400L, pausedActive.downloadedBytes)
        assertEquals(1000L, pausedActive.totalBytes)
        assertEquals(0L, pausedActive.speedBytesPerSec)
        assertEquals(-1L, pausedActive.etaSeconds)
        assertEquals(2, pausedActive.reusedComponents)

        reducer.enqueue(specA)
        val restoredAfterPause = reducer.snapshot().queuedItems.single()
        assertEquals(DownloadTaskStatus.QUEUED, restoredAfterPause.status)
        assertEquals(0.4f, restoredAfterPause.progress, 0f)
        assertEquals(400L, restoredAfterPause.downloadedBytes)
        assertEquals(1000L, restoredAfterPause.totalBytes)
        assertEquals(0L, restoredAfterPause.speedBytesPerSec)
        assertEquals(-1L, restoredAfterPause.etaSeconds)
        assertEquals(2, restoredAfterPause.reusedComponents)
        assertNull(restoredAfterPause.errorMessage)

        assertEquals("a", reducer.promoteNextIfIdle()?.spec?.modelId)
        reducer.updateActive(
            progress = 0.6f,
            downloadedBytes = 600L,
            totalBytes = 1000L,
            reusedComponents = 2,
        )
        reducer.markFailed("a", "boom")
        val failed = reducer.snapshot().failedItems.single()
        assertEquals(DownloadTaskStatus.FAILED, failed.status)
        assertEquals(0.6f, failed.progress, 0f)
        assertEquals(600L, failed.downloadedBytes)
        assertEquals("boom", failed.errorMessage)

        reducer.enqueue(specA)
        val retried = reducer.snapshot()
        assertTrue(retried.failedItems.isEmpty())
        val restoredAfterFailure = retried.queuedItems.single()
        assertEquals(DownloadTaskStatus.QUEUED, restoredAfterFailure.status)
        assertEquals(0.6f, restoredAfterFailure.progress, 0f)
        assertEquals(600L, restoredAfterFailure.downloadedBytes)
        assertEquals(1000L, restoredAfterFailure.totalBytes)
        assertEquals(2, restoredAfterFailure.reusedComponents)
        assertEquals(0L, restoredAfterFailure.speedBytesPerSec)
        assertEquals(-1L, restoredAfterFailure.etaSeconds)
        assertNull(restoredAfterFailure.errorMessage)
    }

    @Test
    fun queueDuplicateEnqueueAndPauseTargets() {
        val reducer = DownloadQueueReducer()
        val specA = spec("a")
        val specB = spec("b")
        reducer.enqueue(specA)
        reducer.enqueue(specB)
        reducer.enqueue(specA)
        reducer.enqueue(spec("a"))
        assertEquals(listOf("a", "b"), reducer.snapshot().queuedItems.map { it.spec.modelId })
        assertTrue(reducer.snapshot().queuedItems.first().spec === specA)

        val promoted = reducer.promoteNextIfIdle()
        assertEquals("a", promoted?.spec?.modelId)
        assertEquals(DownloadTaskStatus.DOWNLOADING, promoted?.status)
        assertNull(reducer.promoteNextIfIdle())

        reducer.enqueue(specA)
        assertEquals(listOf("b"), reducer.snapshot().queuedItems.map { it.spec.modelId })
        assertEquals("a", reducer.snapshot().activeItem?.spec?.modelId)

        assertFalse(reducer.pause("missing"))
        assertEquals("a", reducer.snapshot().activeItem?.spec?.modelId)
        assertEquals(listOf("b"), reducer.snapshot().queuedItems.map { it.spec.modelId })

        assertFalse(reducer.pause("b"))
        assertEquals("a", reducer.snapshot().activeItem?.spec?.modelId)
        assertTrue(reducer.snapshot().queuedItems.isEmpty())
        assertEquals(listOf("b"), reducer.snapshot().pausedItems.map { it.spec.modelId })
        assertEquals(DownloadTaskStatus.PAUSED, reducer.snapshot().pausedItems.single().status)

        reducer.updateActive(
            status = DownloadTaskStatus.VERIFYING,
            progress = 0.25f,
            downloadedBytes = 250L,
            totalBytes = 1000L,
            speedBytesPerSec = 100L,
            etaSeconds = 10L,
            reusedComponents = 3,
        )
        reducer.updateActive(progress = 0.5f)
        val updated = reducer.snapshot().activeItem!!
        assertEquals(DownloadTaskStatus.DOWNLOADING, updated.status)
        assertEquals(0.5f, updated.progress, 0f)
        assertEquals(250L, updated.downloadedBytes)
        assertEquals(1000L, updated.totalBytes)
        assertEquals(100L, updated.speedBytesPerSec)
        assertEquals(10L, updated.etaSeconds)
        assertEquals(3, updated.reusedComponents)

        reducer.updateActive(speedBytesPerSec = 0L, etaSeconds = -1L, reusedComponents = 0)
        val zeroed = reducer.snapshot().activeItem!!
        assertEquals(0L, zeroed.speedBytesPerSec)
        assertEquals(-1L, zeroed.etaSeconds)
        assertEquals(0, zeroed.reusedComponents)
    }

    @Test
    fun queueUpdateActiveWithoutActiveIsNoOp() {
        val reducer = DownloadQueueReducer()
        val initial = DownloadQueueSnapshot()
        assertEquals(initial, reducer.snapshot())
        assertEquals(initial, reducer.updateActive(progress = 0.3f))
        assertEquals(initial, reducer.snapshot())
    }

    @Test
    fun queueEnqueueAfterCompletionStartsFreshAndPauseNullOnlyPausesActive() {
        val reducer = DownloadQueueReducer()
        val specA = spec("a")
        reducer.enqueue(specA)
        reducer.promoteNextIfIdle()
        reducer.updateActive(progress = 0.8f, downloadedBytes = 800L, totalBytes = 1000L, reusedComponents = 4)
        reducer.markCompleted("a")
        assertEquals(listOf("a"), reducer.snapshot().recentCompletedIds)

        reducer.enqueue(specA)
        val fresh = reducer.snapshot().queuedItems.single()
        assertEquals("a", fresh.spec.modelId)
        assertEquals(DownloadTaskStatus.QUEUED, fresh.status)
        assertEquals(0f, fresh.progress, 0f)
        assertEquals(0L, fresh.downloadedBytes)
        assertEquals(0L, fresh.totalBytes)
        assertEquals(0, fresh.reusedComponents)

        assertFalse(reducer.pause(null))
        assertEquals(listOf("a"), reducer.snapshot().queuedItems.map { it.spec.modelId })
        assertEquals("a", reducer.promoteNextIfIdle()?.spec?.modelId)
        assertTrue(reducer.pause(null))
        assertNull(reducer.snapshot().activeItem)
        assertEquals(listOf("a"), reducer.snapshot().pausedItems.map { it.spec.modelId })
    }
}
