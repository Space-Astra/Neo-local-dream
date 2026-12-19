package io.github.xororz.localdream.ui.screens.history

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.HistoryItem

/** Select-all flips to clear only when there is at least one match and every match is selected. */
internal fun historySelectionCoversAll(selectedCount: Int, totalCount: Int): Boolean = totalCount > 0 && selectedCount >= totalCount

/** Counts used by the batch-save summary toast. */
@Immutable
internal data class HistoryBatchSaveOutcome(
    val total: Int,
    val failed: Int,
) {
    val saved: Int
        get() = total - failed
}

/** Counts used by the batch-delete summary toast. */
@Immutable
internal data class HistoryBatchDeleteOutcome(
    val successCount: Int,
    val failedCount: Int,
)

/**
 * Immutable snapshot of the global history screen's preview, selection and
 * batch dialogs. List/filter paging stays in the screen, while this state
 * captures the transient UI that the overlays and action bars drive.
 */
@Immutable
internal data class HistoryScreenState(
    val isSelectionMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val previewItem: HistoryItem? = null,
    val showParamsDialog: Boolean = false,
    val showShareDialog: Boolean = false,
    val showDeleteDialog: Boolean = false,
    val showBatchSaveDialog: Boolean = false,
    val showBatchDeleteDialog: Boolean = false,
    val isBatchSaving: Boolean = false,
    val batchSaveCurrent: Int = 0,
    val batchSaveTotal: Int = 0,
    val batchSaveFailed: Int = 0,
) {
    val selectedCount: Int
        get() = selectedIds.size

    val batchSavedCount: Int
        get() = batchSaveTotal - batchSaveFailed

    val isBatchSaveConfirmVisible: Boolean
        get() = showBatchSaveDialog && selectedIds.isNotEmpty()

    val isBatchDeleteConfirmVisible: Boolean
        get() = showBatchDeleteDialog && selectedIds.isNotEmpty()

    fun isAllSelected(totalCount: Int): Boolean = historySelectionCoversAll(selectedCount, totalCount)
}

/** Inputs accepted by the pure history-screen reducer. */
internal sealed interface HistoryScreenEvent {
    data class ItemClicked(val item: HistoryItem) : HistoryScreenEvent
    data class ItemLongClicked(val itemId: Long) : HistoryScreenEvent
    data object ExitSelection : HistoryScreenEvent
    data class ReplaceSelection(val ids: Set<Long>) : HistoryScreenEvent
    data object DismissPreview : HistoryScreenEvent
    data object ShowParams : HistoryScreenEvent
    data object DismissParams : HistoryScreenEvent
    data object ShowShare : HistoryScreenEvent
    data object DismissShare : HistoryScreenEvent
    data object ShowDelete : HistoryScreenEvent
    data object DismissDelete : HistoryScreenEvent
    data object TogglePreviewFavorite : HistoryScreenEvent
    data object RequestBatchSave : HistoryScreenEvent
    data object DismissBatchSave : HistoryScreenEvent
    data class StartBatchSave(val ids: List<Long>) : HistoryScreenEvent
    data class AddBatchSaveProgress(val completed: Int, val failed: Int) : HistoryScreenEvent
    data object FinishBatchSave : HistoryScreenEvent
    data object RequestBatchDelete : HistoryScreenEvent
    data object DismissBatchDelete : HistoryScreenEvent
    data object FinishBatchDelete : HistoryScreenEvent
}

/** Pure state transitions for the global history screen; persistence stays in the screen. */
internal fun reduceHistoryScreen(
    state: HistoryScreenState,
    event: HistoryScreenEvent,
): HistoryScreenState = when (event) {
    is HistoryScreenEvent.ItemClicked -> if (state.isSelectionMode) {
        val selectedIds = if (event.item.id in state.selectedIds) {
            state.selectedIds - event.item.id
        } else {
            state.selectedIds + event.item.id
        }
        state.copy(
            selectedIds = selectedIds,
            isSelectionMode = selectedIds.isNotEmpty(),
        )
    } else {
        state.copy(
            previewItem = event.item,
            showParamsDialog = false,
            showShareDialog = false,
            showDeleteDialog = false,
        )
    }

    is HistoryScreenEvent.ItemLongClicked -> if (state.isSelectionMode) {
        state
    } else {
        state.copy(isSelectionMode = true, selectedIds = setOf(event.itemId))
    }

    HistoryScreenEvent.ExitSelection -> state.copy(isSelectionMode = false, selectedIds = emptySet())

    is HistoryScreenEvent.ReplaceSelection -> state.copy(selectedIds = event.ids)

    HistoryScreenEvent.DismissPreview -> state.copy(
        previewItem = null,
        showParamsDialog = false,
        showShareDialog = false,
        showDeleteDialog = false,
    )

    HistoryScreenEvent.ShowParams -> if (state.previewItem != null) {
        state.copy(showParamsDialog = true)
    } else {
        state
    }

    HistoryScreenEvent.DismissParams -> state.copy(showParamsDialog = false)

    HistoryScreenEvent.ShowShare -> if (state.previewItem != null) {
        state.copy(showParamsDialog = false, showShareDialog = true)
    } else {
        state
    }

    HistoryScreenEvent.DismissShare -> state.copy(showShareDialog = false)

    HistoryScreenEvent.ShowDelete -> if (state.previewItem != null) {
        state.copy(showDeleteDialog = true)
    } else {
        state
    }

    HistoryScreenEvent.DismissDelete -> state.copy(showDeleteDialog = false)

    HistoryScreenEvent.TogglePreviewFavorite -> {
        val item = state.previewItem
        if (item == null) {
            state
        } else {
            state.copy(previewItem = item.copy(favorite = !item.favorite))
        }
    }

    HistoryScreenEvent.RequestBatchSave -> if (state.selectedIds.isNotEmpty() && !state.isBatchSaving) {
        state.copy(showBatchSaveDialog = true)
    } else {
        state
    }

    HistoryScreenEvent.DismissBatchSave -> state.copy(showBatchSaveDialog = false)

    is HistoryScreenEvent.StartBatchSave -> if (event.ids.isEmpty()) {
        state.copy(showBatchSaveDialog = false)
    } else {
        state.copy(
            showBatchSaveDialog = false,
            isBatchSaving = true,
            batchSaveTotal = event.ids.size,
            batchSaveCurrent = 0,
            batchSaveFailed = 0,
        )
    }

    is HistoryScreenEvent.AddBatchSaveProgress -> state.copy(
        batchSaveCurrent = state.batchSaveCurrent + event.completed,
        batchSaveFailed = state.batchSaveFailed + event.failed,
    )

    HistoryScreenEvent.FinishBatchSave -> state.copy(
        isBatchSaving = false,
        showBatchSaveDialog = false,
        isSelectionMode = false,
        selectedIds = emptySet(),
    )

    HistoryScreenEvent.RequestBatchDelete -> if (state.selectedIds.isNotEmpty() && !state.isBatchSaving) {
        state.copy(showBatchDeleteDialog = true)
    } else {
        state
    }

    HistoryScreenEvent.DismissBatchDelete -> state.copy(showBatchDeleteDialog = false)

    HistoryScreenEvent.FinishBatchDelete -> state.copy(
        showBatchDeleteDialog = false,
        isSelectionMode = false,
        selectedIds = emptySet(),
    )
}

/**
 * Compose state holder for the global history screen. All mutations run
 * through [reduceHistoryScreen], while repository and media-store effects are
 * invoked by the screen with the snapshots returned from the begin methods.
 */
@Stable
internal class HistoryScreenStateHolder(
    initialState: HistoryScreenState = HistoryScreenState(),
) {
    var state by mutableStateOf(initialState)
        private set

    private fun dispatch(event: HistoryScreenEvent) {
        state = reduceHistoryScreen(state, event)
    }

    fun onItemClick(item: HistoryItem) {
        dispatch(HistoryScreenEvent.ItemClicked(item))
    }

    fun onItemLongClick(itemId: Long) {
        dispatch(HistoryScreenEvent.ItemLongClicked(itemId))
    }

    fun exitSelection() {
        dispatch(HistoryScreenEvent.ExitSelection)
    }

    fun replaceSelection(ids: Set<Long>) {
        dispatch(HistoryScreenEvent.ReplaceSelection(ids))
    }

    fun dismissPreview() {
        dispatch(HistoryScreenEvent.DismissPreview)
    }

    fun showParams() {
        dispatch(HistoryScreenEvent.ShowParams)
    }

    fun dismissParams() {
        dispatch(HistoryScreenEvent.DismissParams)
    }

    fun showShare() {
        dispatch(HistoryScreenEvent.ShowShare)
    }

    fun dismissShare() {
        dispatch(HistoryScreenEvent.DismissShare)
    }

    fun requestDelete() {
        dispatch(HistoryScreenEvent.ShowDelete)
    }

    fun dismissDelete() {
        dispatch(HistoryScreenEvent.DismissDelete)
    }

    fun togglePreviewFavorite() {
        dispatch(HistoryScreenEvent.TogglePreviewFavorite)
    }

    fun requestBatchSave() {
        dispatch(HistoryScreenEvent.RequestBatchSave)
    }

    fun dismissBatchSave() {
        dispatch(HistoryScreenEvent.DismissBatchSave)
    }

    /** Snapshots the selected ids, closes the confirmation and opens save progress. */
    fun beginBatchSave(): List<Long> {
        val ids = state.selectedIds.toList()
        dispatch(HistoryScreenEvent.StartBatchSave(ids))
        return ids
    }

    fun addBatchSaveProgress(completed: Int, failed: Int) {
        dispatch(HistoryScreenEvent.AddBatchSaveProgress(completed, failed))
    }

    fun finishBatchSave() {
        dispatch(HistoryScreenEvent.FinishBatchSave)
    }

    fun requestBatchDelete() {
        dispatch(HistoryScreenEvent.RequestBatchDelete)
    }

    fun dismissBatchDelete() {
        dispatch(HistoryScreenEvent.DismissBatchDelete)
    }

    /** Snapshots the selected ids and closes the confirmation before deletion starts. */
    fun beginBatchDelete(): List<Long> {
        val ids = state.selectedIds.toList()
        dispatch(HistoryScreenEvent.DismissBatchDelete)
        return ids
    }

    fun finishBatchDelete() {
        dispatch(HistoryScreenEvent.FinishBatchDelete)
    }
}
