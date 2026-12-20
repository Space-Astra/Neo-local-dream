package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.paging.compose.LazyPagingItems
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.screens.ModelRunHistoryPage

/**
 * History tab of the run pager. Reads the selection/batch slice from
 * [historySession] and forwards the run screen's filter and dialog actions to
 * [ModelRunHistoryPage]; select-all keeps covering every match via the id
 * query rather than only the loaded pages.
 */
@Composable
internal fun RunTailSectionsHistoryPage(
    modelId: String,
    historyFilter: HistoryFilter,
    pagedHistory: LazyPagingItems<HistoryItem>,
    historyTotalCount: Int,
    historySession: HistorySessionStateHolder,
    screenDialogs: RunScreenDialogsStateHolder,
) {
    val historyState = historySession.state
    ModelRunHistoryPage(
        historyFilter = historyFilter,
        currentModelId = modelId,
        pagedItems = pagedHistory,
        totalCount = historyTotalCount,
        isSelectionMode = historyState.isSelectionMode,
        selectedIds = historyState.selectedIds,
        isBatchSaving = historyState.isBatchSaving,
        onFilterChange = screenDialogs::updateHistoryFilter,
        onShowFilterSheet = screenDialogs::openHistoryFilter,
        onItemClick = historySession::onHistoryItemClick,
        onItemLongClick = historySession::onHistoryItemLongClick,
        onExitSelection = historySession::exitSelection,
        onToggleSelectAll = {
            // Select-all covers every match via an id query,
            // not only the loaded pages.
            historySession.toggleSelectAll(historyFilter, historyTotalCount)
        },
        onBatchSave = historySession::requestBatchSave,
        onBatchDelete = historySession::requestBatchDelete,
    )
}
