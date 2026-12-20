package io.github.xororz.localdream.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadTransferPartsQueueTransitionsTest {
    private fun spec(id: String, type: String = "sd"): DownloadTaskSpec = DownloadTaskSpec(
        modelId = id,
        modelName = "Model $id",
        fileUrl = "https://example.com/$id",
        isZip = true,
        modelType = type,
    )

    @Test
    fun queueResumeMovesPausedAndFailedItemsToQueueTail() {
        val reducer = DownloadQueueReducer()
        val specA = spec("a")
        val specB = spec("b")
        reducer.enqueue(specA)
        reducer.enqueue(specB)

        assertEquals("a", reducer.promoteNextIfIdle()?.spec?.modelId)
        reducer.updateActive(progress = 0.3f, downloadedBytes = 300L, totalBytes = 1000L, reusedComponents = 1)
        reducer.markFailed("a", "Network timeout")
        val failedSnap = reducer.snapshot()
        assertNull(failedSnap.activeItem)
        assertEquals(listOf("b"), failedSnap.queuedItems.map { it.spec.modelId })
        assertEquals("Network timeout", failedSnap.failedItems.single().errorMessage)

        assertFalse(reducer.resume("missing"))
        assertEquals("b", reducer.promoteNextIfIdle()?.spec?.modelId)
        reducer.updateActive(progress = 0.2f, downloadedBytes = 200L, totalBytes = 1000L)

        assertTrue(reducer.resume("a"))
        val resumedFailed = reducer.snapshot()
        assertTrue(resumedFailed.failedItems.isEmpty())
        assertEquals("b", resumedFailed.activeItem?.spec?.modelId)
        val retriedA = resumedFailed.queuedItems.single()
        assertEquals("a", retriedA.spec.modelId)
        assertEquals(DownloadTaskStatus.QUEUED, retriedA.status)
        assertEquals(0.3f, retriedA.progress, 0f)
        assertEquals(300L, retriedA.downloadedBytes)
        assertEquals(1000L, retriedA.totalBytes)
        assertEquals(0L, retriedA.speedBytesPerSec)
        assertEquals(-1L, retriedA.etaSeconds)
        assertEquals(1, retriedA.reusedComponents)
        assertNull(retriedA.errorMessage)

        assertFalse(reducer.resume("a"))
        assertEquals(listOf("a"), reducer.snapshot().queuedItems.map { it.spec.modelId })

        assertTrue(reducer.pause("b"))
        assertNull(reducer.snapshot().activeItem)
        assertEquals(listOf("b"), reducer.snapshot().pausedItems.map { it.spec.modelId })
        assertTrue(reducer.resume("b"))
        val resumedPaused = reducer.snapshot()
        assertEquals(listOf("a", "b"), resumedPaused.queuedItems.map { it.spec.modelId })
        assertTrue(resumedPaused.pausedItems.isEmpty())
        val retriedB = resumedPaused.queuedItems.last()
        assertEquals(DownloadTaskStatus.QUEUED, retriedB.status)
        assertEquals(0.2f, retriedB.progress, 0f)
        assertEquals(200L, retriedB.downloadedBytes)
        assertEquals(1000L, retriedB.totalBytes)
        assertEquals(0L, retriedB.speedBytesPerSec)
        assertEquals(-1L, retriedB.etaSeconds)
        assertNull(retriedB.errorMessage)

        assertEquals("a", reducer.promoteNextIfIdle()?.spec?.modelId)
        val (canceledActiveSpec, canceledActiveFlag) = reducer.cancel(null)
        assertEquals("a", canceledActiveSpec?.modelId)
        assertTrue(canceledActiveFlag)
        assertNull(reducer.snapshot().activeItem)
        assertEquals(listOf("b"), reducer.snapshot().queuedItems.map { it.spec.modelId })

        val (canceledQueuedSpec, canceledQueuedFlag) = reducer.cancel("b")
        assertEquals("b", canceledQueuedSpec?.modelId)
        assertFalse(canceledQueuedFlag)
        assertTrue(reducer.snapshot().queuedItems.isEmpty())
        val (missingSpec, missingFlag) = reducer.cancel(null)
        assertNull(missingSpec)
        assertFalse(missingFlag)
    }

    @Test
    fun queueCancelRemovesPausedAndFailedItems() {
        val reducer = DownloadQueueReducer()
        reducer.enqueue(spec("p"))
        reducer.promoteNextIfIdle()
        reducer.updateActive(progress = 0.5f)
        assertTrue(reducer.pause("p"))
        val (removedPaused, pausedActiveFlag) = reducer.cancel("p")
        assertEquals("p", removedPaused?.modelId)
        assertFalse(pausedActiveFlag)
        assertTrue(reducer.snapshot().pausedItems.isEmpty())

        reducer.enqueue(spec("f"))
        reducer.promoteNextIfIdle()
        reducer.markFailed("f", "disk full")
        val (removedFailed, failedActiveFlag) = reducer.cancel("f")
        assertEquals("f", removedFailed?.modelId)
        assertFalse(failedActiveFlag)
        assertTrue(reducer.snapshot().failedItems.isEmpty())
    }

    @Test
    fun queueCancelQueuedRemovesOnlyTargetAndKeepsOrder() {
        val reducer = DownloadQueueReducer()
        reducer.enqueue(spec("q1"))
        reducer.enqueue(spec("q2"))
        reducer.enqueue(spec("q3"))
        val (removed, wasActive) = reducer.cancel("q2")
        assertEquals("q2", removed?.modelId)
        assertFalse(wasActive)
        assertEquals(listOf("q1", "q3"), reducer.snapshot().queuedItems.map { it.spec.modelId })
    }

    @Test
    fun queueMarkCompletedKeepsTenMostRecentIds() {
        val reducer = DownloadQueueReducer()
        for (index in 1..11) {
            val id = "m$index"
            reducer.enqueue(spec(id))
            assertEquals(id, reducer.promoteNextIfIdle()?.spec?.modelId)
            reducer.markCompleted(id)
        }
        val completed = reducer.snapshot()
        assertEquals((11 downTo 2).map { "m$it" }, completed.recentCompletedIds)
        assertNull(completed.activeItem)
        assertTrue(completed.queuedItems.isEmpty())
        assertTrue(completed.pausedItems.isEmpty())
        assertTrue(completed.failedItems.isEmpty())
    }

    @Test
    fun queueMarkCompletedClearsOtherBucketsAndKeepsUnrelatedActive() {
        val reducer = DownloadQueueReducer()
        reducer.enqueue(spec("x"))
        reducer.promoteNextIfIdle()
        reducer.markCompleted("x")
        reducer.markCompleted("x")
        assertEquals(listOf("x"), reducer.snapshot().recentCompletedIds)

        reducer.enqueue(spec("p"))
        reducer.promoteNextIfIdle()
        assertTrue(reducer.pause("p"))
        reducer.enqueue(spec("f"))
        reducer.promoteNextIfIdle()
        reducer.markFailed("f", "err")

        reducer.markCompleted("p")
        val afterPausedCompleted = reducer.snapshot()
        assertTrue(afterPausedCompleted.pausedItems.isEmpty())
        assertEquals(listOf("f"), afterPausedCompleted.failedItems.map { it.spec.modelId })
        assertEquals(listOf("p", "x"), afterPausedCompleted.recentCompletedIds)

        reducer.markCompleted("f")
        val afterFailedCompleted = reducer.snapshot()
        assertTrue(afterFailedCompleted.failedItems.isEmpty())
        assertEquals(listOf("f", "p", "x"), afterFailedCompleted.recentCompletedIds)

        reducer.enqueue(spec("g"))
        assertEquals("g", reducer.promoteNextIfIdle()?.spec?.modelId)
        reducer.markCompleted("other")
        assertEquals("g", reducer.snapshot().activeItem?.spec?.modelId)
        assertEquals(listOf("other", "f", "p", "x"), reducer.snapshot().recentCompletedIds)

        reducer.markCompleted("g")
        assertNull(reducer.snapshot().activeItem)
        assertEquals(listOf("g", "other", "f", "p", "x"), reducer.snapshot().recentCompletedIds)
    }

    @Test
    fun queueMarkFailedOnlyAffectsActiveAndDismissRemoves() {
        val reducer = DownloadQueueReducer()
        reducer.enqueue(spec("a"))
        reducer.enqueue(spec("b"))

        reducer.markFailed("a", "not active yet")
        assertTrue(reducer.snapshot().failedItems.isEmpty())
        assertEquals(listOf("a", "b"), reducer.snapshot().queuedItems.map { it.spec.modelId })

        assertEquals("a", reducer.promoteNextIfIdle()?.spec?.modelId)
        reducer.updateActive(
            progress = 0.3f,
            downloadedBytes = 300L,
            totalBytes = 1000L,
            speedBytesPerSec = 99L,
            etaSeconds = 7L,
            reusedComponents = 1,
        )
        reducer.markFailed("b", "queued")
        assertEquals("a", reducer.snapshot().activeItem?.spec?.modelId)
        assertTrue(reducer.snapshot().failedItems.isEmpty())

        reducer.markFailed("a", "Network timeout")
        val snap = reducer.snapshot()
        assertNull(snap.activeItem)
        val failed = snap.failedItems.single()
        assertEquals("a", failed.spec.modelId)
        assertEquals(DownloadTaskStatus.FAILED, failed.status)
        assertEquals(0.3f, failed.progress, 0f)
        assertEquals(300L, failed.downloadedBytes)
        assertEquals(1000L, failed.totalBytes)
        assertEquals(0L, failed.speedBytesPerSec)
        assertEquals(-1L, failed.etaSeconds)
        assertEquals(1, failed.reusedComponents)
        assertEquals("Network timeout", failed.errorMessage)
        assertEquals(listOf("b"), snap.queuedItems.map { it.spec.modelId })

        reducer.dismissFailed("missing")
        assertEquals(1, reducer.snapshot().failedItems.size)
        reducer.dismissFailed("a")
        assertTrue(reducer.snapshot().failedItems.isEmpty())
        assertEquals(listOf("b"), reducer.snapshot().queuedItems.map { it.spec.modelId })
    }
}
