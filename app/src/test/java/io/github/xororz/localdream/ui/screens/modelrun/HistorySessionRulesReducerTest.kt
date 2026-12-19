package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.screens.GenerationParameters
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class HistorySessionRulesReducerTest {
    private fun historyItem(id: Long, favorite: Boolean = false) = HistoryItem(
        id = id,
        modelId = "model-a",
        imageFile = File("history-$id.png"),
        params = GenerationParameters(
            steps = 20,
            cfg = 7f,
            seed = 1L,
            prompt = "prompt",
            negativePrompt = "negative",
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
    fun initialState_hasNeutralDefaultsAndDerivedCounts() {
        val state = HistorySessionState()
        assertNull(state.detailItem)
        assertNull(state.visibleDetailItem)
        assertFalse(state.isDetailVisible)
        assertFalse(state.isDetailParametersVisible)
        assertFalse(state.isDetailDeleteConfirmVisible)
        assertFalse(state.isSelectionMode)
        assertTrue(state.selectedIds.isEmpty())
        assertFalse(state.isBatchSaveConfirmVisible)
        assertFalse(state.isBatchDeleteConfirmVisible)
        assertFalse(state.isBatchSaving)
        assertEquals(0, state.batchSaveTotal)
        assertEquals(0, state.batchSaveCurrent)
        assertEquals(0, state.batchSaveFailed)
        assertEquals(0, state.selectedCount)
        assertEquals(0, state.batchSavedCount)

        val progress = HistorySessionState(
            selectedIds = linkedSetOf(4L, 9L, 4L),
            batchSaveTotal = 5,
            batchSaveFailed = 2,
        )
        assertEquals(2, progress.selectedCount)
        assertEquals(3, progress.batchSavedCount)
        assertTrue(progress.isAllSelected(2))
        assertTrue(progress.isAllSelected(1))
        assertFalse(progress.isAllSelected(3))
    }

    @Test
    fun historySelectionCoversAll_requiresPositiveTotalAndFullCoverage() {
        assertFalse(historySelectionCoversAll(selectedCount = 0, totalCount = 0))
        assertFalse(historySelectionCoversAll(selectedCount = 5, totalCount = 0))
        assertFalse(historySelectionCoversAll(selectedCount = 0, totalCount = 1))
        assertFalse(historySelectionCoversAll(selectedCount = 2, totalCount = 3))
        assertTrue(historySelectionCoversAll(selectedCount = 3, totalCount = 3))
        assertTrue(historySelectionCoversAll(selectedCount = 4, totalCount = 3))
    }

    @Test
    fun itemClick_whenNotSelecting_opensDetailAndResetsDetailDialogs() {
        val first = historyItem(1)
        val second = historyItem(2)
        val prior = HistorySessionState(
            detailItem = first,
            isDetailVisible = true,
            isDetailParametersVisible = true,
            isDetailDeleteConfirmVisible = true,
        )

        val next = reduceHistorySession(prior, HistorySessionEvent.HistoryItemClicked(second))

        assertEquals(second, next.detailItem)
        assertTrue(next.isDetailVisible)
        assertFalse(next.isDetailParametersVisible)
        assertFalse(next.isDetailDeleteConfirmVisible)
        assertFalse(next.isSelectionMode)
        assertTrue(next.selectedIds.isEmpty())
    }

    @Test
    fun itemClick_whileSelecting_togglesMembershipAndExitsOnLastDeselect() {
        val first = historyItem(1)
        val second = historyItem(2)
        val selecting = HistorySessionState(isSelectionMode = true, selectedIds = setOf(1L))

        val added = reduceHistorySession(selecting, HistorySessionEvent.HistoryItemClicked(second))
        assertEquals(setOf(1L, 2L), added.selectedIds)
        assertTrue(added.isSelectionMode)
        assertNull(added.detailItem)
        assertFalse(added.isDetailVisible)

        val removed = reduceHistorySession(added, HistorySessionEvent.HistoryItemClicked(first))
        assertEquals(setOf(2L), removed.selectedIds)
        assertTrue(removed.isSelectionMode)

        val lastRemoved = reduceHistorySession(removed, HistorySessionEvent.HistoryItemClicked(second))
        assertTrue(lastRemoved.selectedIds.isEmpty())
        assertFalse(lastRemoved.isSelectionMode)
        assertNull(lastRemoved.detailItem)

        // Earlier immutable snapshots are never mutated in place.
        assertEquals(setOf(1L), selecting.selectedIds)
        assertEquals(setOf(1L, 2L), added.selectedIds)
    }

    @Test
    fun itemLongClick_entersSelectionOnlyFromIdleMode() {
        val idle = HistorySessionState(isDetailVisible = true, isDetailParametersVisible = true)
        val entered = reduceHistorySession(idle, HistorySessionEvent.HistoryItemLongClicked(42L))
        assertTrue(entered.isSelectionMode)
        assertEquals(setOf(42L), entered.selectedIds)
        assertTrue(entered.isDetailVisible)
        assertTrue(entered.isDetailParametersVisible)

        val alreadySelecting = HistorySessionState(isSelectionMode = true, selectedIds = setOf(7L))
        val unchanged = reduceHistorySession(alreadySelecting, HistorySessionEvent.HistoryItemLongClicked(42L))
        assertSame(alreadySelecting, unchanged)
    }

    @Test
    fun exitSelection_andReplaceSelection_updateOnlySelectionFields() {
        val detail = historyItem(5)
        val state = HistorySessionState(
            detailItem = detail,
            isDetailVisible = true,
            isDetailParametersVisible = true,
            isDetailDeleteConfirmVisible = true,
            isSelectionMode = true,
            selectedIds = setOf(1L, 2L),
            isBatchSaveConfirmVisible = true,
            isBatchDeleteConfirmVisible = true,
            isBatchSaving = true,
            batchSaveTotal = 4,
            batchSaveCurrent = 3,
            batchSaveFailed = 1,
        )

        val exited = reduceHistorySession(state, HistorySessionEvent.ExitSelection)
        assertFalse(exited.isSelectionMode)
        assertTrue(exited.selectedIds.isEmpty())
        assertEquals(detail, exited.detailItem)
        assertTrue(exited.isDetailVisible)
        assertTrue(exited.isDetailParametersVisible)
        assertTrue(exited.isDetailDeleteConfirmVisible)
        assertTrue(exited.isBatchSaveConfirmVisible)
        assertTrue(exited.isBatchDeleteConfirmVisible)
        assertTrue(exited.isBatchSaving)
        assertEquals(4, exited.batchSaveTotal)
        assertEquals(3, exited.batchSaveCurrent)
        assertEquals(1, exited.batchSaveFailed)

        val replaced = reduceHistorySession(exited, HistorySessionEvent.ReplaceSelection(setOf(8L, 9L)))
        assertEquals(setOf(8L, 9L), replaced.selectedIds)
        // ReplaceSelection copies ids only; it does not toggle selection mode.
        assertFalse(replaced.isSelectionMode)
        assertEquals(detail, replaced.detailItem)

        val emptied = reduceHistorySession(
            HistorySessionState(isSelectionMode = true, selectedIds = setOf(1L)),
            HistorySessionEvent.ReplaceSelection(emptySet()),
        )
        assertTrue(emptied.selectedIds.isEmpty())
        assertTrue(emptied.isSelectionMode)
    }

    @Test
    fun openDetail_setsTargetAndResetsDetailDialogs() {
        val first = historyItem(1)
        val prior = HistorySessionState(
            detailItem = first,
            isDetailVisible = true,
            isDetailParametersVisible = true,
            isDetailDeleteConfirmVisible = true,
            isSelectionMode = true,
            selectedIds = setOf(3L),
            isBatchSaveConfirmVisible = true,
            isBatchSaving = true,
            batchSaveTotal = 2,
        )
        val next = historyItem(2)

        val opened = reduceHistorySession(prior, HistorySessionEvent.OpenDetail(next))

        assertEquals(next, opened.detailItem)
        assertEquals(next, opened.visibleDetailItem)
        assertTrue(opened.isDetailVisible)
        assertFalse(opened.isDetailParametersVisible)
        assertFalse(opened.isDetailDeleteConfirmVisible)
        assertTrue(opened.isSelectionMode)
        assertEquals(setOf(3L), opened.selectedIds)
        assertTrue(opened.isBatchSaveConfirmVisible)
        assertTrue(opened.isBatchSaving)
        assertEquals(2, opened.batchSaveTotal)
    }

    @Test
    fun dismissDetail_clearsPreviewAndDetailFlagsButKeepsSelectionAndBatchState() {
        val item = historyItem(3)
        val prior = HistorySessionState(
            detailItem = item,
            isDetailVisible = true,
            isDetailParametersVisible = true,
            isDetailDeleteConfirmVisible = true,
            isSelectionMode = true,
            selectedIds = setOf(4L),
            isBatchSaveConfirmVisible = true,
            isBatchDeleteConfirmVisible = true,
            isBatchSaving = true,
            batchSaveTotal = 2,
            batchSaveCurrent = 1,
            batchSaveFailed = 1,
        )

        val dismissed = reduceHistorySession(prior, HistorySessionEvent.DismissDetail)

        assertNull(dismissed.detailItem)
        assertNull(dismissed.visibleDetailItem)
        assertFalse(dismissed.isDetailVisible)
        assertFalse(dismissed.isDetailParametersVisible)
        assertFalse(dismissed.isDetailDeleteConfirmVisible)
        assertTrue(dismissed.isSelectionMode)
        assertEquals(setOf(4L), dismissed.selectedIds)
        assertTrue(dismissed.isBatchSaveConfirmVisible)
        assertTrue(dismissed.isBatchDeleteConfirmVisible)
        assertTrue(dismissed.isBatchSaving)
        assertEquals(2, dismissed.batchSaveTotal)
        assertEquals(1, dismissed.batchSaveCurrent)
        assertEquals(1, dismissed.batchSaveFailed)
    }

    @Test
    fun detailParameters_showOnlyForVisibleDetailAndDismissOnlyHidesParameters() {
        val item = historyItem(4)
        val hidden = HistorySessionState(detailItem = item, isDetailVisible = false)
        assertNull(hidden.visibleDetailItem)
        assertSame(hidden, reduceHistorySession(hidden, HistorySessionEvent.ShowDetailParameters))

        val opened = HistorySessionState(detailItem = item, isDetailVisible = true)
        val shown = reduceHistorySession(opened, HistorySessionEvent.ShowDetailParameters)
        assertTrue(shown.isDetailParametersVisible)
        assertTrue(shown.isDetailVisible)
        assertEquals(item, shown.detailItem)

        val dismissed = reduceHistorySession(shown, HistorySessionEvent.DismissDetailParameters)
        assertFalse(dismissed.isDetailParametersVisible)
        assertTrue(dismissed.isDetailVisible)
        assertEquals(item, dismissed.detailItem)

        val noDetail = HistorySessionState()
        assertSame(noDetail, reduceHistorySession(noDetail, HistorySessionEvent.ShowDetailParameters))
    }

    @Test
    fun toggleDetailFavorite_flipsOnlyVisiblePreview() {
        val item = historyItem(8, favorite = false)
        val opened = HistorySessionState(detailItem = item, isDetailVisible = true)

        val favorited = reduceHistorySession(opened, HistorySessionEvent.ToggleDetailFavorite)
        assertEquals(item.copy(favorite = true), favorited.detailItem)
        assertEquals(item.copy(favorite = true), favorited.visibleDetailItem)
        assertFalse(item.favorite)

        val unfavorited = reduceHistorySession(favorited, HistorySessionEvent.ToggleDetailFavorite)
        assertEquals(item, unfavorited.detailItem)
        assertEquals(item, unfavorited.visibleDetailItem)

        val hidden = HistorySessionState(detailItem = item, isDetailVisible = false)
        assertSame(hidden, reduceHistorySession(hidden, HistorySessionEvent.ToggleDetailFavorite))
        val missing = HistorySessionState(isDetailVisible = true)
        assertSame(missing, reduceHistorySession(missing, HistorySessionEvent.ToggleDetailFavorite))
    }

    @Test
    fun deleteDetailRequests_requireVisiblePreviewAndFinishOnlyClosesOnSuccess() {
        val item = historyItem(11)
        val hidden = HistorySessionState(
            detailItem = item,
            isDetailVisible = false,
            isDetailDeleteConfirmVisible = false,
        )
        assertSame(hidden, reduceHistorySession(hidden, HistorySessionEvent.RequestDeleteDetail))

        val opened = HistorySessionState(
            detailItem = item,
            isDetailVisible = true,
            isDetailParametersVisible = true,
        )
        val requested = reduceHistorySession(opened, HistorySessionEvent.RequestDeleteDetail)
        assertTrue(requested.isDetailDeleteConfirmVisible)
        assertTrue(requested.isDetailParametersVisible)

        val dismissed = reduceHistorySession(requested, HistorySessionEvent.DismissDeleteDetailConfirm)
        assertFalse(dismissed.isDetailDeleteConfirmVisible)
        assertEquals(item, dismissed.detailItem)
        assertTrue(dismissed.isDetailVisible)

        val stillConfirming = reduceHistorySession(
            requested,
            HistorySessionEvent.FinishDetailDelete(success = false),
        )
        assertSame(requested, stillConfirming)
        assertTrue(stillConfirming.isDetailDeleteConfirmVisible)

        val deleted = reduceHistorySession(requested, HistorySessionEvent.FinishDetailDelete(success = true))
        assertNull(deleted.detailItem)
        assertNull(deleted.visibleDetailItem)
        assertFalse(deleted.isDetailVisible)
        assertFalse(deleted.isDetailParametersVisible)
        assertFalse(deleted.isDetailDeleteConfirmVisible)
    }

    @Test
    fun batchSaveRequest_requiresSelectionAndNotAlreadySaving() {
        val empty = HistorySessionState()
        assertSame(empty, reduceHistorySession(empty, HistorySessionEvent.RequestBatchSave))

        val selecting = HistorySessionState(isSelectionMode = true, selectedIds = setOf(1L))
        val requested = reduceHistorySession(selecting, HistorySessionEvent.RequestBatchSave)
        assertTrue(requested.isBatchSaveConfirmVisible)
        assertEquals(setOf(1L), requested.selectedIds)
        assertTrue(requested.isSelectionMode)

        val saving = HistorySessionState(
            isSelectionMode = true,
            selectedIds = setOf(1L),
            isBatchSaving = true,
            isBatchSaveConfirmVisible = false,
        )
        assertSame(saving, reduceHistorySession(saving, HistorySessionEvent.RequestBatchSave))
        assertSame(saving, reduceHistorySession(saving, HistorySessionEvent.RequestBatchDelete))
    }

    @Test
    fun dismissBatchSaveConfirm_keepsSelectionAndMode() {
        val confirming = HistorySessionState(
            isSelectionMode = true,
            selectedIds = setOf(2L, 3L),
            isBatchSaveConfirmVisible = true,
        )

        val dismissed = reduceHistorySession(confirming, HistorySessionEvent.DismissBatchSaveConfirm)

        assertFalse(dismissed.isBatchSaveConfirmVisible)
        assertTrue(dismissed.isSelectionMode)
        assertEquals(setOf(2L, 3L), dismissed.selectedIds)
    }

    @Test
    fun startBatchSave_withIds_resetsCountersAndLocksBatchSaving() {
        val prior = HistorySessionState(
            isSelectionMode = true,
            selectedIds = setOf(1L, 2L),
            isBatchSaveConfirmVisible = true,
            isBatchDeleteConfirmVisible = true,
            isBatchSaving = false,
            batchSaveTotal = 9,
            batchSaveCurrent = 7,
            batchSaveFailed = 4,
        )

        val started = reduceHistorySession(prior, HistorySessionEvent.StartBatchSave(listOf(5L, 6L, 7L)))

        assertFalse(started.isBatchSaveConfirmVisible)
        assertTrue(started.isBatchDeleteConfirmVisible)
        assertTrue(started.isBatchSaving)
        assertEquals(3, started.batchSaveTotal)
        assertEquals(0, started.batchSaveCurrent)
        assertEquals(0, started.batchSaveFailed)
        assertEquals(3, started.batchSavedCount)
        assertEquals(setOf(1L, 2L), started.selectedIds)
        assertTrue(started.isSelectionMode)
    }

    @Test
    fun startBatchSave_withNoIds_onlyDismissesSaveConfirm() {
        val prior = HistorySessionState(
            isSelectionMode = true,
            selectedIds = setOf(1L),
            isBatchSaveConfirmVisible = true,
            isBatchDeleteConfirmVisible = true,
            isBatchSaving = true,
            batchSaveTotal = 4,
            batchSaveCurrent = 2,
            batchSaveFailed = 1,
        )

        val started = reduceHistorySession(prior, HistorySessionEvent.StartBatchSave(emptyList()))

        assertFalse(started.isBatchSaveConfirmVisible)
        assertTrue(started.isBatchDeleteConfirmVisible)
        assertTrue(started.isBatchSaving)
        assertEquals(4, started.batchSaveTotal)
        assertEquals(2, started.batchSaveCurrent)
        assertEquals(1, started.batchSaveFailed)
        assertEquals(setOf(1L), started.selectedIds)
        assertTrue(started.isSelectionMode)
    }

    @Test
    fun addBatchSaveProgress_accumulatesSingleStepsAndMissingFailures() {
        val started = HistorySessionState(
            isSelectionMode = true,
            selectedIds = setOf(1L, 2L, 3L, 4L),
            isBatchSaving = true,
            batchSaveTotal = 4,
        )

        val missing = reduceHistorySession(
            started,
            HistorySessionEvent.AddBatchSaveProgress(completed = 2, failed = 2),
        )
        assertEquals(2, missing.batchSaveCurrent)
        assertEquals(2, missing.batchSaveFailed)
        assertEquals(2, missing.batchSavedCount)

        val saved = reduceHistorySession(
            missing,
            HistorySessionEvent.AddBatchSaveProgress(completed = 1, failed = 0),
        )
        val failed = reduceHistorySession(
            saved,
            HistorySessionEvent.AddBatchSaveProgress(completed = 1, failed = 1),
        )
        assertEquals(4, failed.batchSaveCurrent)
        assertEquals(3, failed.batchSaveFailed)
        assertEquals(1, failed.batchSavedCount)
        assertTrue(failed.isBatchSaving)
        assertEquals(setOf(1L, 2L, 3L, 4L), failed.selectedIds)
        assertTrue(failed.isSelectionMode)
    }

    @Test
    fun finishBatchSave_stopsSavingAndClearsSelectionButRetainsSummaryCounters() {
        val saving = HistorySessionState(
            detailItem = historyItem(1),
            isDetailVisible = true,
            isDetailParametersVisible = true,
            isDetailDeleteConfirmVisible = true,
            isSelectionMode = true,
            selectedIds = setOf(1L, 2L),
            isBatchSaveConfirmVisible = true,
            isBatchDeleteConfirmVisible = true,
            isBatchSaving = true,
            batchSaveTotal = 4,
            batchSaveCurrent = 4,
            batchSaveFailed = 1,
        )

        val finished = reduceHistorySession(saving, HistorySessionEvent.FinishBatchSave)

        assertFalse(finished.isBatchSaving)
        assertFalse(finished.isBatchSaveConfirmVisible)
        assertFalse(finished.isSelectionMode)
        assertTrue(finished.selectedIds.isEmpty())
        assertEquals(4, finished.batchSaveTotal)
        assertEquals(4, finished.batchSaveCurrent)
        assertEquals(1, finished.batchSaveFailed)
        assertEquals(3, finished.batchSavedCount)
        assertEquals(saving.detailItem, finished.detailItem)
        assertTrue(finished.isDetailVisible)
        assertTrue(finished.isDetailParametersVisible)
        assertTrue(finished.isDetailDeleteConfirmVisible)
        assertTrue(finished.isBatchDeleteConfirmVisible)
    }

    @Test
    fun batchDeleteRequestAndDismiss_onlyAffectDeleteConfirmAndGuardSaving() {
        val empty = HistorySessionState(isBatchDeleteConfirmVisible = true, selectedIds = emptySet())
        assertSame(empty, reduceHistorySession(empty, HistorySessionEvent.RequestBatchDelete))

        val selecting = HistorySessionState(
            isSelectionMode = true,
            selectedIds = setOf(5L),
            isBatchSaveConfirmVisible = true,
        )
        val requested = reduceHistorySession(selecting, HistorySessionEvent.RequestBatchDelete)
        assertTrue(requested.isBatchDeleteConfirmVisible)
        assertTrue(requested.isBatchSaveConfirmVisible)
        assertEquals(setOf(5L), requested.selectedIds)

        val dismissed = reduceHistorySession(requested, HistorySessionEvent.DismissBatchDeleteConfirm)
        assertFalse(dismissed.isBatchDeleteConfirmVisible)
        assertTrue(dismissed.isSelectionMode)
        assertEquals(setOf(5L), dismissed.selectedIds)
        assertTrue(dismissed.isBatchSaveConfirmVisible)

        val saving = HistorySessionState(
            isSelectionMode = true,
            selectedIds = setOf(5L),
            isBatchSaving = true,
        )
        assertSame(saving, reduceHistorySession(saving, HistorySessionEvent.RequestBatchDelete))
    }

    @Test
    fun finishBatchDelete_clearsConfirmAndSelectionButLeavesOtherStateAlone() {
        val prior = HistorySessionState(
            detailItem = historyItem(2),
            isDetailVisible = true,
            isSelectionMode = true,
            selectedIds = setOf(1L, 2L, 3L),
            isBatchSaveConfirmVisible = true,
            isBatchDeleteConfirmVisible = true,
            isBatchSaving = true,
            batchSaveTotal = 3,
            batchSaveCurrent = 2,
            batchSaveFailed = 1,
        )

        val finished = reduceHistorySession(prior, HistorySessionEvent.FinishBatchDelete)

        assertFalse(finished.isBatchDeleteConfirmVisible)
        assertFalse(finished.isSelectionMode)
        assertTrue(finished.selectedIds.isEmpty())
        assertTrue(finished.isBatchSaveConfirmVisible)
        assertTrue(finished.isBatchSaving)
        assertEquals(3, finished.batchSaveTotal)
        assertEquals(2, finished.batchSaveCurrent)
        assertEquals(1, finished.batchSaveFailed)
        assertEquals(prior.detailItem, finished.detailItem)
        assertTrue(finished.isDetailVisible)
    }

    @Test
    fun batchOutcomes_deriveSavedCountAndExposeDeleteCounts() {
        assertEquals(3, HistoryBatchSaveOutcome(total = 5, failed = 2).saved)
        assertEquals(0, HistoryBatchSaveOutcome(total = 3, failed = 3).saved)
        assertEquals(4, HistoryBatchSaveOutcome(total = 4, failed = 0).saved)

        val deleteOutcome = HistoryBatchDeleteOutcome(successCount = 2, failedCount = 1)
        assertEquals(2, deleteOutcome.successCount)
        assertEquals(1, deleteOutcome.failedCount)
        assertEquals(HistoryBatchDeleteOutcome(2, 1), deleteOutcome)
    }
}
