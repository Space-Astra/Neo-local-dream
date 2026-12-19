package io.github.xororz.localdream.ui.screens.modelrun

/** Pure state transitions for the history session; side effects live in the holder. */
fun reduceHistorySession(
    state: HistorySessionState,
    event: HistorySessionEvent,
): HistorySessionState = when (event) {
    is HistorySessionEvent.HistoryItemClicked -> if (!state.isSelectionMode) {
        reduceHistorySession(state, HistorySessionEvent.OpenDetail(event.item))
    } else {
        val selectedIds = if (event.item.id in state.selectedIds) {
            state.selectedIds - event.item.id
        } else {
            state.selectedIds + event.item.id
        }
        state.copy(
            selectedIds = selectedIds,
            isSelectionMode = selectedIds.isNotEmpty(),
        )
    }

    is HistorySessionEvent.HistoryItemLongClicked -> if (state.isSelectionMode) {
        state
    } else {
        state.copy(isSelectionMode = true, selectedIds = setOf(event.itemId))
    }

    HistorySessionEvent.ExitSelection -> state.copy(isSelectionMode = false, selectedIds = emptySet())

    is HistorySessionEvent.ReplaceSelection -> state.copy(selectedIds = event.ids)

    is HistorySessionEvent.OpenDetail -> state.copy(
        detailItem = event.item,
        isDetailVisible = true,
        isDetailParametersVisible = false,
        isDetailDeleteConfirmVisible = false,
    )

    HistorySessionEvent.DismissDetail -> state.copy(
        detailItem = null,
        isDetailVisible = false,
        isDetailParametersVisible = false,
        isDetailDeleteConfirmVisible = false,
    )

    HistorySessionEvent.ShowDetailParameters -> if (state.visibleDetailItem != null) {
        state.copy(isDetailParametersVisible = true)
    } else {
        state
    }

    HistorySessionEvent.DismissDetailParameters -> state.copy(isDetailParametersVisible = false)

    HistorySessionEvent.ToggleDetailFavorite -> {
        val item = state.visibleDetailItem
        if (item == null) {
            state
        } else {
            state.copy(detailItem = item.copy(favorite = !item.favorite))
        }
    }

    HistorySessionEvent.RequestDeleteDetail -> if (state.visibleDetailItem != null) {
        state.copy(isDetailDeleteConfirmVisible = true)
    } else {
        state
    }

    HistorySessionEvent.DismissDeleteDetailConfirm -> state.copy(isDetailDeleteConfirmVisible = false)

    is HistorySessionEvent.FinishDetailDelete -> if (event.success) {
        state.copy(
            detailItem = null,
            isDetailVisible = false,
            isDetailParametersVisible = false,
            isDetailDeleteConfirmVisible = false,
        )
    } else {
        state
    }

    HistorySessionEvent.RequestBatchSave -> if (state.selectedIds.isNotEmpty() && !state.isBatchSaving) {
        state.copy(isBatchSaveConfirmVisible = true)
    } else {
        state
    }

    HistorySessionEvent.DismissBatchSaveConfirm -> state.copy(isBatchSaveConfirmVisible = false)

    is HistorySessionEvent.StartBatchSave -> if (event.ids.isEmpty()) {
        state.copy(isBatchSaveConfirmVisible = false)
    } else {
        state.copy(
            isBatchSaveConfirmVisible = false,
            isBatchSaving = true,
            batchSaveTotal = event.ids.size,
            batchSaveCurrent = 0,
            batchSaveFailed = 0,
        )
    }

    is HistorySessionEvent.AddBatchSaveProgress -> state.copy(
        batchSaveCurrent = state.batchSaveCurrent + event.completed,
        batchSaveFailed = state.batchSaveFailed + event.failed,
    )

    HistorySessionEvent.FinishBatchSave -> state.copy(
        isBatchSaving = false,
        isBatchSaveConfirmVisible = false,
        isSelectionMode = false,
        selectedIds = emptySet(),
    )

    HistorySessionEvent.RequestBatchDelete -> if (state.selectedIds.isNotEmpty() && !state.isBatchSaving) {
        state.copy(isBatchDeleteConfirmVisible = true)
    } else {
        state
    }

    HistorySessionEvent.DismissBatchDeleteConfirm -> state.copy(isBatchDeleteConfirmVisible = false)

    HistorySessionEvent.FinishBatchDelete -> state.copy(
        isBatchDeleteConfirmVisible = false,
        isSelectionMode = false,
        selectedIds = emptySet(),
    )
}
