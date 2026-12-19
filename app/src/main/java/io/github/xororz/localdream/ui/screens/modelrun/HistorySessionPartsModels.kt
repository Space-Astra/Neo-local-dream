package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.HistoryItem

/**
 * Immutable snapshot of the run screen's history-detail and batch-selection
 * session: the previewed item, detail dialogs, multi-select mode and batch save
 * progress. Owned by [HistorySessionStateHolder].
 */
@Immutable
data class HistorySessionState(
    val detailItem: HistoryItem? = null,
    val isDetailVisible: Boolean = false,
    val isDetailParametersVisible: Boolean = false,
    val isDetailDeleteConfirmVisible: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val isBatchSaveConfirmVisible: Boolean = false,
    val isBatchDeleteConfirmVisible: Boolean = false,
    val isBatchSaving: Boolean = false,
    val batchSaveTotal: Int = 0,
    val batchSaveCurrent: Int = 0,
    val batchSaveFailed: Int = 0,
) {
    /** Non-null only while the detail overlay is actually shown. */
    val visibleDetailItem: HistoryItem?
        get() = detailItem?.takeIf { isDetailVisible }

    val selectedCount: Int
        get() = selectedIds.size

    val batchSavedCount: Int
        get() = batchSaveTotal - batchSaveFailed

    fun isAllSelected(totalCount: Int): Boolean = historySelectionCoversAll(selectedCount, totalCount)
}

/** Select-all flips to deselect only when there is at least one match and all are selected. */
fun historySelectionCoversAll(selectedCount: Int, totalCount: Int): Boolean = totalCount > 0 && selectedCount >= totalCount

/** Result payload for the batch-save summary toast. */
@Immutable
data class HistoryBatchSaveOutcome(
    val total: Int,
    val failed: Int,
) {
    val saved: Int
        get() = total - failed
}

/** Result payload for the batch-delete summary toast. */
@Immutable
data class HistoryBatchDeleteOutcome(
    val successCount: Int,
    val failedCount: Int,
)

/** Pure state transitions for the history session; side effects live in the holder. */
sealed interface HistorySessionEvent {
    data class HistoryItemClicked(val item: HistoryItem) : HistorySessionEvent
    data class HistoryItemLongClicked(val itemId: Long) : HistorySessionEvent
    data object ExitSelection : HistorySessionEvent
    data class ReplaceSelection(val ids: Set<Long>) : HistorySessionEvent
    data class OpenDetail(val item: HistoryItem) : HistorySessionEvent
    data object DismissDetail : HistorySessionEvent
    data object ShowDetailParameters : HistorySessionEvent
    data object DismissDetailParameters : HistorySessionEvent
    data object ToggleDetailFavorite : HistorySessionEvent
    data object RequestDeleteDetail : HistorySessionEvent
    data object DismissDeleteDetailConfirm : HistorySessionEvent
    data class FinishDetailDelete(val success: Boolean) : HistorySessionEvent
    data object RequestBatchSave : HistorySessionEvent
    data object DismissBatchSaveConfirm : HistorySessionEvent
    data class StartBatchSave(val ids: List<Long>) : HistorySessionEvent
    data class AddBatchSaveProgress(val completed: Int, val failed: Int) : HistorySessionEvent
    data object FinishBatchSave : HistorySessionEvent
    data object RequestBatchDelete : HistorySessionEvent
    data object DismissBatchDeleteConfirm : HistorySessionEvent
    data object FinishBatchDelete : HistorySessionEvent
}
