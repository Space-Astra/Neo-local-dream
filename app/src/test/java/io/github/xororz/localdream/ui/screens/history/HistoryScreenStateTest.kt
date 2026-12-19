package io.github.xororz.localdream.ui.screens.history

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.screens.GenerationParameters
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryScreenStateTest {
    private fun historyItem(id: Long, favorite: Boolean = false) = HistoryItem(
        id = id,
        modelId = "model-a",
        imageFile = File("history-$id.png"),
        params = GenerationParameters(
            steps = 20,
            cfg = 7f,
            seed = id,
            prompt = "test prompt",
            negativePrompt = "test negative",
            generationTime = "1.0s",
            width = 512,
            height = 512,
            runOnCpu = false,
            mode = GenerationMode.TXT2IMG,
        ),
        timestamp = id,
        mode = GenerationMode.TXT2IMG,
        upscalerId = null,
        favorite = favorite,
    )

    @Test
    fun initialState_isIdleAndHidesEveryOverlay() {
        val state = HistoryScreenStateHolder().state

        assertFalse(state.isSelectionMode)
        assertTrue(state.selectedIds.isEmpty())
        assertEquals(0, state.selectedCount)
        assertNull(state.previewItem)
        assertFalse(state.showParamsDialog)
        assertFalse(state.showShareDialog)
        assertFalse(state.showDeleteDialog)
        assertFalse(state.showBatchSaveDialog)
        assertFalse(state.showBatchDeleteDialog)
        assertFalse(state.isBatchSaveConfirmVisible)
        assertFalse(state.isBatchDeleteConfirmVisible)
        assertFalse(state.isBatchSaving)
        assertEquals(0, state.batchSaveCurrent)
        assertEquals(0, state.batchSaveTotal)
        assertEquals(0, state.batchSaveFailed)
        assertEquals(0, state.batchSavedCount)
    }

    @Test
    fun itemClick_outsideSelectionOpensPreviewAndResetsOpenDialogs() {
        val holder = HistoryScreenStateHolder()
        val first = historyItem(1)
        val second = historyItem(2)

        holder.onItemClick(first)
        assertEquals(first, holder.state.previewItem)
        assertFalse(holder.state.isSelectionMode)

        holder.showParams()
        holder.onItemClick(second)
        assertEquals(second, holder.state.previewItem)
        assertFalse(holder.state.showParamsDialog)
    }

    @Test
    fun itemClick_duringSelectionTogglesIdsAndExitsWhenLastDeselected() {
        val holder = HistoryScreenStateHolder()
        holder.onItemLongClick(1)

        holder.onItemClick(historyItem(2))
        assertEquals(setOf(1L, 2L), holder.state.selectedIds)
        assertTrue(holder.state.isSelectionMode)
        assertNull(holder.state.previewItem)

        holder.onItemClick(historyItem(1))
        assertEquals(setOf(2L), holder.state.selectedIds)
        assertTrue(holder.state.isSelectionMode)

        holder.onItemClick(historyItem(2))
        assertTrue(holder.state.selectedIds.isEmpty())
        assertFalse(holder.state.isSelectionMode)

        val third = historyItem(3)
        holder.onItemClick(third)
        assertEquals(third, holder.state.previewItem)
    }

    @Test
    fun itemLongClick_onlyStartsSelectionFromIdleAndExitClearsWithoutMutatingSnapshots() {
        val holder = HistoryScreenStateHolder()
        holder.onItemLongClick(1)
        val initialSelection = holder.state

        holder.onItemLongClick(2)
        assertEquals(setOf(1L), holder.state.selectedIds)

        holder.onItemClick(historyItem(2))
        val bothSelected = holder.state
        holder.exitSelection()

        assertTrue(initialSelection.isSelectionMode)
        assertEquals(setOf(1L), initialSelection.selectedIds)
        assertEquals(setOf(1L, 2L), bothSelected.selectedIds)
        assertFalse(holder.state.isSelectionMode)
        assertTrue(holder.state.selectedIds.isEmpty())
    }

    @Test
    fun replaceSelection_swapsInEveryMatchingIdWithoutLeavingSelectionMode() {
        val holder = HistoryScreenStateHolder()
        holder.onItemLongClick(1)
        holder.onItemClick(historyItem(2))

        holder.replaceSelection(setOf(10L, 20L, 30L))

        assertEquals(setOf(10L, 20L, 30L), holder.state.selectedIds)
        assertTrue(holder.state.isSelectionMode)
        assertEquals(3, holder.state.selectedCount)
    }

    @Test
    fun selectionRules_requirePositiveTotalAndFullCoverage() {
        assertFalse(historySelectionCoversAll(selectedCount = 0, totalCount = 0))
        assertFalse(historySelectionCoversAll(selectedCount = 0, totalCount = 1))
        assertFalse(historySelectionCoversAll(selectedCount = 2, totalCount = 3))
        assertTrue(historySelectionCoversAll(selectedCount = 3, totalCount = 3))
        assertTrue(historySelectionCoversAll(selectedCount = 4, totalCount = 3))

        val holder = HistoryScreenStateHolder()
        assertFalse(holder.state.isAllSelected(totalCount = 0))
        holder.onItemLongClick(1)
        holder.onItemClick(historyItem(2))
        assertFalse(holder.state.isAllSelected(totalCount = 3))
        holder.onItemClick(historyItem(3))
        assertTrue(holder.state.isAllSelected(totalCount = 3))
    }

    @Test
    fun previewDialogs_transitionBetweenParamsShareAndDeleteAndResetOnDismiss() {
        val holder = HistoryScreenStateHolder()
        holder.onItemClick(historyItem(7))

        holder.showParams()
        assertTrue(holder.state.showParamsDialog)
        holder.showShare()
        assertFalse(holder.state.showParamsDialog)
        assertTrue(holder.state.showShareDialog)
        holder.dismissShare()
        assertFalse(holder.state.showShareDialog)

        holder.requestDelete()
        assertTrue(holder.state.showDeleteDialog)
        holder.dismissDelete()
        assertFalse(holder.state.showDeleteDialog)

        holder.showParams()
        holder.dismissPreview()
        assertNull(holder.state.previewItem)
        assertFalse(holder.state.showParamsDialog)
        assertFalse(holder.state.showShareDialog)
        assertFalse(holder.state.showDeleteDialog)

        holder.showParams()
        holder.showShare()
        holder.requestDelete()
        assertFalse(holder.state.showParamsDialog)
        assertFalse(holder.state.showShareDialog)
        assertFalse(holder.state.showDeleteDialog)
    }

    @Test
    fun previewFavorite_flipsOnlyTheOptimisticPreviewCopy() {
        val holder = HistoryScreenStateHolder()
        holder.togglePreviewFavorite()
        assertNull(holder.state.previewItem)

        val item = historyItem(8, favorite = false)
        holder.onItemClick(item)
        holder.togglePreviewFavorite()
        assertEquals(item.copy(favorite = true), holder.state.previewItem)
        assertFalse(item.favorite)

        holder.togglePreviewFavorite()
        assertEquals(item, holder.state.previewItem)

        holder.dismissPreview()
        holder.togglePreviewFavorite()
        assertNull(holder.state.previewItem)
    }

    @Test
    fun batchConfirmations_requireSelectionAndDismissingKeepsSelection() {
        val holder = HistoryScreenStateHolder()

        holder.requestBatchSave()
        holder.requestBatchDelete()
        assertFalse(holder.state.showBatchSaveDialog)
        assertFalse(holder.state.isBatchSaveConfirmVisible)
        assertFalse(holder.state.showBatchDeleteDialog)
        assertFalse(holder.state.isBatchDeleteConfirmVisible)

        holder.onItemLongClick(1)
        holder.requestBatchSave()
        assertTrue(holder.state.showBatchSaveDialog)
        assertTrue(holder.state.isBatchSaveConfirmVisible)
        holder.dismissBatchSave()
        assertFalse(holder.state.showBatchSaveDialog)
        assertFalse(holder.state.isBatchSaveConfirmVisible)
        assertEquals(setOf(1L), holder.state.selectedIds)
        assertTrue(holder.state.isSelectionMode)

        holder.requestBatchDelete()
        assertTrue(holder.state.showBatchDeleteDialog)
        assertTrue(holder.state.isBatchDeleteConfirmVisible)
        holder.dismissBatchDelete()
        assertFalse(holder.state.showBatchDeleteDialog)
        assertFalse(holder.state.isBatchDeleteConfirmVisible)
        assertEquals(setOf(1L), holder.state.selectedIds)
        assertTrue(holder.state.isSelectionMode)
    }

    @Test
    fun beginBatchSave_snapshotsIdsTracksProgressAndFinishClearsSelection() {
        val holder = HistoryScreenStateHolder()
        holder.onItemLongClick(1)
        holder.onItemClick(historyItem(2))
        holder.requestBatchSave()

        val ids = holder.beginBatchSave()
        assertEquals(2, ids.size)
        assertEquals(setOf(1L, 2L), ids.toSet())
        assertFalse(holder.state.showBatchSaveDialog)
        assertFalse(holder.state.isBatchSaveConfirmVisible)
        assertTrue(holder.state.isBatchSaving)
        assertEquals(2, holder.state.batchSaveTotal)
        assertEquals(0, holder.state.batchSaveCurrent)
        assertEquals(0, holder.state.batchSaveFailed)
        assertEquals(setOf(1L, 2L), holder.state.selectedIds)
        assertTrue(holder.state.isSelectionMode)

        holder.requestBatchDelete()
        holder.requestBatchSave()
        assertFalse(holder.state.showBatchDeleteDialog)
        assertFalse(holder.state.showBatchSaveDialog)

        holder.addBatchSaveProgress(completed = 1, failed = 1)
        holder.addBatchSaveProgress(completed = 1, failed = 0)
        assertEquals(2, holder.state.batchSaveCurrent)
        assertEquals(1, holder.state.batchSaveFailed)
        assertEquals(1, holder.state.batchSavedCount)

        holder.finishBatchSave()
        assertFalse(holder.state.isBatchSaving)
        assertFalse(holder.state.isSelectionMode)
        assertTrue(holder.state.selectedIds.isEmpty())
        assertEquals(2, holder.state.batchSaveTotal)
        assertEquals(2, holder.state.batchSaveCurrent)
        assertEquals(1, holder.state.batchSaveFailed)

        assertTrue(holder.beginBatchSave().isEmpty())
        assertFalse(holder.state.isBatchSaving)
    }

    @Test
    fun beginBatchDelete_closesConfirmationKeepsHighlightUntilFinish() {
        val holder = HistoryScreenStateHolder()
        holder.onItemLongClick(1)
        holder.onItemClick(historyItem(2))
        holder.requestBatchDelete()

        val ids = holder.beginBatchDelete()
        assertEquals(2, ids.size)
        assertEquals(setOf(1L, 2L), ids.toSet())
        assertFalse(holder.state.showBatchDeleteDialog)
        assertFalse(holder.state.isBatchDeleteConfirmVisible)
        assertTrue(holder.state.isSelectionMode)
        assertEquals(setOf(1L, 2L), holder.state.selectedIds)

        holder.finishBatchDelete()
        assertFalse(holder.state.showBatchDeleteDialog)
        assertFalse(holder.state.isSelectionMode)
        assertTrue(holder.state.selectedIds.isEmpty())

        assertTrue(holder.beginBatchDelete().isEmpty())
    }

    @Test
    fun reduceHistoryScreen_isPureAndGuardsEmptyBatchStart() {
        val initial = HistoryScreenState()
        val selected = reduceHistoryScreen(initial, HistoryScreenEvent.ItemLongClicked(9))

        assertFalse(initial.isSelectionMode)
        assertTrue(initial.selectedIds.isEmpty())
        assertTrue(selected.isSelectionMode)
        assertEquals(setOf(9L), selected.selectedIds)

        val pending = HistoryScreenState(showBatchSaveDialog = true)
        val startedEmpty = reduceHistoryScreen(pending, HistoryScreenEvent.StartBatchSave(emptyList()))
        assertFalse(startedEmpty.showBatchSaveDialog)
        assertFalse(startedEmpty.isBatchSaving)
        assertEquals(0, startedEmpty.batchSaveTotal)
    }

    @Test
    fun batchOutcomes_computeSavedAndFailedCounts() {
        val allSaved = HistoryBatchSaveOutcome(total = 5, failed = 0)
        val partialSave = HistoryBatchSaveOutcome(total = 5, failed = 2)
        val allFailed = HistoryBatchSaveOutcome(total = 3, failed = 3)
        assertEquals(5, allSaved.saved)
        assertEquals(3, partialSave.saved)
        assertEquals(0, allFailed.saved)

        val partialDelete = HistoryBatchDeleteOutcome(successCount = 4, failedCount = 2)
        assertEquals(4, partialDelete.successCount)
        assertEquals(2, partialDelete.failedCount)
    }
}
