package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.screens.GenerationParameters
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistorySessionStateHolderTest {
    private class FakeHistoryStore : HistorySessionStore {
        var queryResult: List<Long> = emptyList()
        var storedItems: List<HistoryItem> = emptyList()
        var deleteItemResult: Boolean = true
        var deleteItemsResult: ((List<HistoryItem>) -> Int)? = null
        var saveResult: (HistoryItem) -> Boolean = { true }

        val queriedFilters = mutableListOf<HistoryFilter>()
        val loadedIdBatches = mutableListOf<List<Long>>()
        val deletedSingleItems = mutableListOf<HistoryItem>()
        val deletedBatches = mutableListOf<List<HistoryItem>>()
        val favoriteChanges = mutableListOf<Pair<Long, Boolean>>()
        val saveAttempts = mutableListOf<HistoryItem>()

        override suspend fun queryIds(filter: HistoryFilter): List<Long> {
            queriedFilters += filter
            return queryResult
        }

        override suspend fun getItems(ids: Collection<Long>): List<HistoryItem> {
            loadedIdBatches += ids.toList()
            return ids.mapNotNull { id -> storedItems.firstOrNull { it.id == id } }
        }

        override suspend fun deleteItem(item: HistoryItem): Boolean {
            deletedSingleItems += item
            return deleteItemResult
        }

        override suspend fun deleteItems(items: List<HistoryItem>): Int {
            deletedBatches += items
            return deleteItemsResult?.invoke(items) ?: items.size
        }

        override suspend fun setFavorite(id: Long, favorite: Boolean): Boolean {
            favoriteChanges += id to favorite
            return true
        }

        override suspend fun saveImageToGallery(item: HistoryItem): Boolean {
            saveAttempts += item
            return saveResult(item)
        }
    }

    private class Harness(
        val holder: HistorySessionStateHolder,
        val store: FakeHistoryStore,
    ) {
        val state: HistorySessionState
            get() = holder.state
    }

    private fun CoroutineScope.harness(store: FakeHistoryStore = FakeHistoryStore()): Harness {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        val holder = HistorySessionStateHolder(
            scope = this,
            store = store,
            ioDispatcher = dispatcher,
            mainDispatcher = dispatcher,
        )
        return Harness(holder = holder, store = store)
    }

    private fun generationParams(
        width: Int = 512,
        height: Int = 512,
    ) = GenerationParameters(
        steps = 20,
        cfg = 7f,
        seed = 123L,
        prompt = "test prompt",
        negativePrompt = "test negative",
        generationTime = "1.0s",
        width = width,
        height = height,
        runOnCpu = false,
        mode = GenerationMode.TXT2IMG,
    )

    private fun existingFile(id: Long): File = File.createTempFile("history-item-$id-", ".png").also { it.deleteOnExit() }

    private fun nonexistentFile(id: Long): File {
        val file = File.createTempFile("history-missing-$id-", ".png")
        file.delete()
        return file
    }

    private fun historyItem(
        id: Long,
        file: File = nonexistentFile(id),
        favorite: Boolean = false,
        width: Int = 512,
        height: Int = 512,
    ) = HistoryItem(
        id = id,
        modelId = "model-a",
        imageFile = file,
        params = generationParams(width = width, height = height),
        timestamp = id,
        mode = GenerationMode.TXT2IMG,
        upscalerId = null,
        favorite = favorite,
    )

    @Test
    fun itemClick_opensDetailOrTogglesSelectionAndExitsWhenLastDeselected() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        val first = historyItem(1)
        val second = historyItem(2)
        val third = historyItem(3)

        holder.onHistoryItemClick(first)
        assertEquals(first, harness.state.detailItem)
        assertTrue(harness.state.isDetailVisible)
        assertEquals(first, harness.state.visibleDetailItem)
        assertFalse(harness.state.isSelectionMode)

        holder.dismissDetail()
        assertNull(harness.state.detailItem)
        assertNull(harness.state.visibleDetailItem)
        assertFalse(harness.state.isDetailVisible)

        holder.onHistoryItemLongClick(first)
        assertTrue(harness.state.isSelectionMode)
        assertEquals(setOf(1L), harness.state.selectedIds)
        assertEquals(1, harness.state.selectedCount)

        // Long press while already selecting is a no-op.
        holder.onHistoryItemLongClick(second)
        assertEquals(setOf(1L), harness.state.selectedIds)

        holder.onHistoryItemClick(second)
        assertEquals(setOf(1L, 2L), harness.state.selectedIds)
        assertNull(harness.state.detailItem)

        holder.onHistoryItemClick(first)
        assertEquals(setOf(2L), harness.state.selectedIds)
        assertTrue(harness.state.isSelectionMode)

        holder.onHistoryItemClick(second)
        assertTrue(harness.state.selectedIds.isEmpty())
        assertFalse(harness.state.isSelectionMode)

        holder.onHistoryItemClick(third)
        assertEquals(third, harness.state.detailItem)
        assertTrue(harness.state.isDetailVisible)
        assertFalse(harness.state.isSelectionMode)
    }

    @Test
    fun exitSelection_clearsSelectionWithoutMutatingPriorStateSnapshot() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        holder.onHistoryItemLongClick(historyItem(7))
        holder.onHistoryItemClick(historyItem(8))
        val selectedBeforeExit = harness.state.selectedIds

        holder.exitSelection()

        assertEquals(setOf(7L, 8L), selectedBeforeExit)
        assertFalse(harness.state.isSelectionMode)
        assertTrue(harness.state.selectedIds.isEmpty())
        assertEquals(0, harness.state.selectedCount)
    }

    @Test
    fun toggleSelectAll_deselectsWhenAllMatchAndOtherwiseReplacesWithEveryMatchingId() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        val filter = HistoryFilter(modelIds = setOf("model-a"))
        holder.onHistoryItemLongClick(historyItem(1))
        harness.store.queryResult = listOf(10L, 20L, 30L)

        val loadJob = checkNotNull(holder.toggleSelectAll(filter, totalCount = 5))
        loadJob.join()

        assertEquals(setOf(10L, 20L, 30L), harness.state.selectedIds)
        assertTrue(harness.state.isSelectionMode)
        assertEquals(listOf(filter), harness.store.queriedFilters)

        val deselectJob = holder.toggleSelectAll(filter, totalCount = 3)
        assertNull(deselectJob)
        assertTrue(harness.state.selectedIds.isEmpty())
        assertFalse(harness.state.isSelectionMode)
        assertEquals(1, harness.store.queriedFilters.size)

        holder.onHistoryItemLongClick(historyItem(10))
        harness.store.queryResult = listOf(10L, 20L, 30L, 40L)
        checkNotNull(holder.toggleSelectAll(filter, totalCount = 4)).join()

        assertEquals(setOf(10L, 20L, 30L, 40L), harness.state.selectedIds)
        assertTrue(harness.state.isSelectionMode)
        assertEquals(2, harness.store.queriedFilters.size)
    }

    @Test
    fun toggleDetailFavorite_updatesPreviewOptimisticallyAndPersistsEachFlip() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        val item = historyItem(5, favorite = false)

        assertNull(holder.toggleDetailFavorite())
        assertTrue(harness.store.favoriteChanges.isEmpty())

        holder.onHistoryItemClick(item)
        checkNotNull(holder.toggleDetailFavorite()).join()
        assertEquals(item.copy(favorite = true), harness.state.detailItem)
        assertEquals(listOf(5L to true), harness.store.favoriteChanges)

        checkNotNull(holder.toggleDetailFavorite()).join()
        assertEquals(item.copy(favorite = false), harness.state.detailItem)
        assertEquals(listOf(5L to true, 5L to false), harness.store.favoriteChanges)
    }

    @Test
    fun detailParameters_toggleIndependentlyAndResetWhenDetailDismisses() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        val item = historyItem(6)

        holder.showDetailParameters()
        assertFalse(harness.state.isDetailParametersVisible)

        holder.onHistoryItemClick(item)
        holder.showDetailParameters()
        assertTrue(harness.state.isDetailParametersVisible)

        holder.dismissDetailParameters()
        assertFalse(harness.state.isDetailParametersVisible)
        assertTrue(harness.state.isDetailVisible)
        assertEquals(item, harness.state.detailItem)

        holder.showDetailParameters()
        holder.dismissDetail()
        assertFalse(harness.state.isDetailParametersVisible)
        assertFalse(harness.state.isDetailVisible)
        assertNull(harness.state.detailItem)
    }

    @Test
    fun confirmDetailDelete_keepsDialogOpenOnFailureAndClosesDetailOnSuccess() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        val item = historyItem(11)

        holder.requestDeleteDetail()
        assertFalse(harness.state.isDetailDeleteConfirmVisible)

        holder.onHistoryItemClick(item)
        holder.requestDeleteDetail()
        assertTrue(harness.state.isDetailDeleteConfirmVisible)
        holder.dismissDeleteDetailConfirm()
        assertFalse(harness.state.isDetailDeleteConfirmVisible)
        assertTrue(harness.state.isDetailVisible)

        harness.store.deleteItemResult = false
        val results = mutableListOf<Boolean>()
        holder.requestDeleteDetail()
        checkNotNull(holder.confirmDetailDelete { results += it }).join()

        assertEquals(listOf(false), results)
        assertTrue(harness.state.isDetailDeleteConfirmVisible)
        assertTrue(harness.state.isDetailVisible)
        assertEquals(item, harness.state.detailItem)
        assertEquals(listOf(item), harness.store.deletedSingleItems)

        harness.store.deleteItemResult = true
        checkNotNull(holder.confirmDetailDelete { results += it }).join()

        assertEquals(listOf(false, true), results)
        assertFalse(harness.state.isDetailDeleteConfirmVisible)
        assertFalse(harness.state.isDetailVisible)
        assertNull(harness.state.detailItem)
        assertEquals(listOf(item, item), harness.store.deletedSingleItems)

        assertNull(harness.holder.confirmDetailDelete())
        assertFalse(harness.state.isDetailDeleteConfirmVisible)
    }

    @Test
    fun reduceHistorySession_guardsBatchRequestsAndTracksSaveProgress() {
        val selected = HistorySessionState(
            isSelectionMode = true,
            selectedIds = linkedSetOf(1L, 2L),
            isBatchSaveConfirmVisible = true,
        )

        val started = reduceHistorySession(
            selected,
            HistorySessionEvent.StartBatchSave(listOf(1L, 2L)),
        )
        assertFalse(started.isBatchSaveConfirmVisible)
        assertTrue(started.isBatchSaving)
        assertEquals(2, started.batchSaveTotal)
        assertEquals(0, started.batchSaveCurrent)
        assertEquals(0, started.batchSaveFailed)
        assertEquals(setOf(1L, 2L), started.selectedIds)
        assertTrue(started.isSelectionMode)

        assertEquals(
            started,
            reduceHistorySession(started, HistorySessionEvent.RequestBatchSave),
        )
        assertEquals(
            started,
            reduceHistorySession(started, HistorySessionEvent.RequestBatchDelete),
        )

        val half = reduceHistorySession(
            started,
            HistorySessionEvent.AddBatchSaveProgress(completed = 2, failed = 1),
        )
        assertEquals(2, half.batchSaveCurrent)
        assertEquals(1, half.batchSaveFailed)
        assertEquals(1, half.batchSavedCount)

        val finished = reduceHistorySession(half, HistorySessionEvent.FinishBatchSave)
        assertFalse(finished.isBatchSaving)
        assertFalse(finished.isSelectionMode)
        assertTrue(finished.selectedIds.isEmpty())
        assertEquals(2, finished.batchSaveTotal)
        assertEquals(2, finished.batchSaveCurrent)
        assertEquals(1, finished.batchSaveFailed)

        val emptyStart = reduceHistorySession(
            HistorySessionState(isBatchSaveConfirmVisible = true),
            HistorySessionEvent.StartBatchSave(emptyList()),
        )
        assertFalse(emptyStart.isBatchSaveConfirmVisible)
        assertFalse(emptyStart.isBatchSaving)
        assertEquals(0, emptyStart.batchSaveTotal)
    }

    @Test
    fun historySelectionCoversAll_requiresMatchesAndFullCoverage() {
        assertFalse(historySelectionCoversAll(selectedCount = 0, totalCount = 0))
        assertFalse(historySelectionCoversAll(selectedCount = 2, totalCount = 3))
        assertTrue(historySelectionCoversAll(selectedCount = 3, totalCount = 3))
        assertTrue(historySelectionCoversAll(selectedCount = 4, totalCount = 3))
    }

    @Test
    fun batchSaveRequestAndDismiss_guardEmptySelectionAndKeepSelectionOnDismiss() = runBlocking {
        val harness = harness()
        val holder = harness.holder

        holder.requestBatchSave()
        assertFalse(harness.state.isBatchSaveConfirmVisible)
        assertNull(holder.confirmBatchSave())
        assertFalse(harness.state.isBatchSaving)
        assertEquals(0, harness.store.loadedIdBatches.size)

        holder.onHistoryItemLongClick(historyItem(1))
        holder.requestBatchSave()
        assertTrue(harness.state.isBatchSaveConfirmVisible)
        holder.dismissBatchSaveConfirm()
        assertFalse(harness.state.isBatchSaveConfirmVisible)
        assertTrue(harness.state.isSelectionMode)
        assertEquals(setOf(1L), harness.state.selectedIds)
    }

    @Test
    fun confirmBatchSave_countsMissingIdsMissingFilesAndFailedSaves() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        val existingOne = historyItem(1, existingFile(1))
        val missingFile = historyItem(2, nonexistentFile(2))
        val existingThree = historyItem(3, existingFile(3))

        holder.onHistoryItemLongClick(existingOne)
        holder.onHistoryItemClick(missingFile)
        holder.onHistoryItemClick(existingThree)
        holder.onHistoryItemClick(historyItem(4))
        assertEquals(setOf(1L, 2L, 3L, 4L), harness.state.selectedIds)

        holder.requestBatchSave()
        assertTrue(harness.state.isBatchSaveConfirmVisible)
        harness.store.storedItems = listOf(existingOne, missingFile, existingThree)
        harness.store.saveResult = { it.id == 1L }
        val outcomes = mutableListOf<HistoryBatchSaveOutcome>()

        checkNotNull(holder.confirmBatchSave { outcomes += it }).join()

        assertEquals(listOf(HistoryBatchSaveOutcome(total = 4, failed = 3)), outcomes)
        assertEquals(1, outcomes.single().saved)
        assertEquals(listOf(listOf(1L, 2L, 3L, 4L)), harness.store.loadedIdBatches)
        assertEquals(listOf(existingOne, existingThree), harness.store.saveAttempts)
        assertFalse(harness.state.isBatchSaving)
        assertFalse(harness.state.isBatchSaveConfirmVisible)
        assertFalse(harness.state.isSelectionMode)
        assertTrue(harness.state.selectedIds.isEmpty())
        assertEquals(4, harness.state.batchSaveTotal)
        assertEquals(4, harness.state.batchSaveCurrent)
        assertEquals(3, harness.state.batchSaveFailed)
        assertEquals(1, harness.state.batchSavedCount)
    }

    @Test
    fun confirmBatchSave_allSucceededReportsZeroFailures() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        val item = historyItem(20, existingFile(20))
        holder.onHistoryItemLongClick(item)
        holder.requestBatchSave()
        harness.store.storedItems = listOf(item)
        val outcomes = mutableListOf<HistoryBatchSaveOutcome>()

        checkNotNull(holder.confirmBatchSave { outcomes += it }).join()

        assertEquals(listOf(HistoryBatchSaveOutcome(total = 1, failed = 0)), outcomes)
        assertEquals(1, outcomes.single().saved)
        assertEquals(listOf(item), harness.store.saveAttempts)
        assertTrue(harness.state.selectedIds.isEmpty())
        assertFalse(harness.state.isSelectionMode)
    }

    @Test
    fun confirmBatchDelete_partialFailureStillClearsSelectionAndReportsCounts() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        val first = historyItem(1)
        val second = historyItem(2)
        val vanished = historyItem(3)
        holder.onHistoryItemLongClick(first)
        holder.onHistoryItemClick(second)
        holder.onHistoryItemClick(vanished)

        holder.requestBatchDelete()
        assertTrue(harness.state.isBatchDeleteConfirmVisible)
        holder.dismissBatchDeleteConfirm()
        assertFalse(harness.state.isBatchDeleteConfirmVisible)
        assertEquals(setOf(1L, 2L, 3L), harness.state.selectedIds)

        holder.requestBatchDelete()
        harness.store.storedItems = listOf(first, second)
        harness.store.deleteItemsResult = { 1 }
        val outcomes = mutableListOf<HistoryBatchDeleteOutcome>()

        checkNotNull(holder.confirmBatchDelete { outcomes += it }).join()

        assertEquals(
            listOf(HistoryBatchDeleteOutcome(successCount = 1, failedCount = 2)),
            outcomes,
        )
        assertEquals(listOf(listOf(1L, 2L, 3L)), harness.store.loadedIdBatches)
        assertEquals(listOf(listOf(first, second)), harness.store.deletedBatches)
        assertFalse(harness.state.isBatchDeleteConfirmVisible)
        assertFalse(harness.state.isSelectionMode)
        assertTrue(harness.state.selectedIds.isEmpty())
    }

    @Test
    fun confirmBatchDelete_allSucceededReportsZeroFailures() = runBlocking {
        val emptyHarness = harness()
        emptyHarness.holder.requestBatchDelete()
        assertFalse(emptyHarness.state.isBatchDeleteConfirmVisible)
        assertNull(emptyHarness.holder.confirmBatchDelete())

        val harness = harness()
        val holder = harness.holder
        val first = historyItem(31)
        val second = historyItem(32)
        holder.onHistoryItemLongClick(first)
        holder.onHistoryItemClick(second)
        holder.requestBatchDelete()
        harness.store.storedItems = listOf(first, second)
        val outcomes = mutableListOf<HistoryBatchDeleteOutcome>()

        checkNotNull(holder.confirmBatchDelete { outcomes += it }).join()

        assertEquals(
            listOf(HistoryBatchDeleteOutcome(successCount = 2, failedCount = 0)),
            outcomes,
        )
        assertEquals(listOf(listOf(first, second)), harness.store.deletedBatches)
        assertTrue(harness.state.selectedIds.isEmpty())
        assertFalse(harness.state.isSelectionMode)
    }

    @Test
    fun historyDetailCapabilities_upscaleGatesOnBitmapIdleNpuRemoteAndSize() {
        fun capabilities(
            bitmapReady: Boolean = true,
            detailIdle: Boolean = true,
            runOnCpu: Boolean? = false,
            isRemote: Boolean = false,
            remoteHasUpscalers: Boolean = false,
            width: Int = 1024,
            height: Int = 1024,
        ) = historyDetailCapabilities(
            bitmapReady = bitmapReady,
            detailIdle = detailIdle,
            modelRunOnCpu = runOnCpu,
            isRemote = isRemote,
            remoteHasUpscalers = remoteHasUpscalers,
            useImg2img = true,
            modelIsSdxl = true,
            cfg = 7f,
            imageWidth = width,
            imageHeight = height,
            canvasWidth = 1024,
            canvasHeight = 1024,
        )

        assertTrue(capabilities().canUpscale)
        assertFalse(capabilities().canUltrafix)
        assertFalse(capabilities(bitmapReady = false).canUpscale)
        assertFalse(capabilities(detailIdle = false).canUpscale)
        assertFalse(capabilities(runOnCpu = true).canUpscale)
        assertFalse(capabilities(runOnCpu = null).canUpscale)
        assertFalse(capabilities(isRemote = true).canUpscale)
        assertTrue(capabilities(isRemote = true, remoteHasUpscalers = true).canUpscale)
        assertTrue(capabilities(width = 1024, height = 768).canUpscale)
        assertFalse(capabilities(width = 1025, height = 768).canUpscale)
    }

    @Test
    fun historyDetailCapabilities_ultrafixGatesOnImg2imgSdxlCfgIdleAndTile() {
        fun capabilities(
            bitmapReady: Boolean = true,
            detailIdle: Boolean = true,
            useImg2img: Boolean = true,
            isSdxl: Boolean = true,
            cfg: Float = 1f,
            width: Int = 1536,
            height: Int = 1024,
            canvasWidth: Int = 1024,
            canvasHeight: Int = 1024,
        ) = historyDetailCapabilities(
            bitmapReady = bitmapReady,
            detailIdle = detailIdle,
            modelRunOnCpu = false,
            isRemote = false,
            remoteHasUpscalers = false,
            useImg2img = useImg2img,
            modelIsSdxl = isSdxl,
            cfg = cfg,
            imageWidth = width,
            imageHeight = height,
            canvasWidth = canvasWidth,
            canvasHeight = canvasHeight,
        )

        assertTrue(capabilities().canUltrafix)
        assertFalse(capabilities().canUpscale)
        assertFalse(capabilities(bitmapReady = false).canUltrafix)
        assertFalse(capabilities(detailIdle = false).canUltrafix)
        assertFalse(capabilities(useImg2img = false).canUltrafix)
        assertFalse(capabilities(isSdxl = false).canUltrafix)
        assertFalse(capabilities(cfg = 1.01f).canUltrafix)
        assertFalse(capabilities(width = 1536, height = 1023).canUltrafix)
        assertTrue(capabilities(width = 2048, height = 2048).canUltrafix)
        assertFalse(
            capabilities(
                width = 2048,
                height = 1024,
                canvasWidth = 2048,
                canvasHeight = 1024,
            ).canUltrafix,
        )
    }
}
