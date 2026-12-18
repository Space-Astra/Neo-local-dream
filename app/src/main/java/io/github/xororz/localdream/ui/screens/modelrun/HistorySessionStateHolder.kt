package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

/** Whether the history detail preview can offer upscale / UltraFix actions. */
@Immutable
data class HistoryDetailCapabilities(
    val canUpscale: Boolean,
    val canUltrafix: Boolean,
)

/**
 * Pure gating rules for the history-detail overlay. Mirrors the result-page
 * limits, applied to the previewed item's recorded dimensions.
 */
fun historyDetailCapabilities(
    bitmapReady: Boolean,
    detailIdle: Boolean,
    modelRunOnCpu: Boolean?,
    isRemote: Boolean,
    remoteHasUpscalers: Boolean,
    useImg2img: Boolean,
    modelIsSdxl: Boolean,
    cfg: Float,
    imageWidth: Int,
    imageHeight: Int,
    canvasWidth: Int,
    canvasHeight: Int,
): HistoryDetailCapabilities {
    val ready = bitmapReady && detailIdle
    val canUpscale = ready &&
        modelRunOnCpu == false &&
        (!isRemote || remoteHasUpscalers) &&
        maxOf(imageWidth, imageHeight) <= 1024
    val canUltrafix = ready &&
        useImg2img &&
        modelIsSdxl &&
        cfg == 1f &&
        fitsUltrafixWindow(
            imageWidth,
            imageHeight,
            ultrafixTileSize(canvasWidth, canvasHeight),
        )
    return HistoryDetailCapabilities(canUpscale = canUpscale, canUltrafix = canUltrafix)
}

/**
 * Persistence seam for [HistorySessionStateHolder]. The screen adapts
 * [HistoryManager] and media-store saving onto this interface so the holder can
 * be exercised on the JVM without Android dependencies.
 */
interface HistorySessionStore {
    suspend fun queryIds(filter: HistoryFilter): List<Long>
    suspend fun getItems(ids: Collection<Long>): List<HistoryItem>
    suspend fun deleteItem(item: HistoryItem): Boolean
    suspend fun deleteItems(items: List<HistoryItem>): Int
    suspend fun setFavorite(id: Long, favorite: Boolean): Boolean
    suspend fun saveImageToGallery(item: HistoryItem): Boolean
}

/**
 * Owns the run screen's history-detail target, detail dialogs and parameters
 * toggle, multi-select state (an immutable id set), batch save/delete
 * confirmations and modal batch-save progress. Selection covers all matching
 * ids, missing items are counted as failures, and batch completion clears the
 * selection in one place. Media-store saving and repository I/O are injected
 * through [HistorySessionStore].
 */
@Stable
class HistorySessionStateHolder(
    private val scope: CoroutineScope,
    private val store: HistorySessionStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
) {
    var state by mutableStateOf(HistorySessionState())
        private set

    fun onHistoryItemClick(item: HistoryItem) {
        state = reduceHistorySession(state, HistorySessionEvent.HistoryItemClicked(item))
    }

    fun onHistoryItemLongClick(item: HistoryItem) {
        state = reduceHistorySession(state, HistorySessionEvent.HistoryItemLongClicked(item.id))
    }

    fun exitSelection() {
        state = reduceHistorySession(state, HistorySessionEvent.ExitSelection)
    }

    /** Clears the selection if every match is already selected, otherwise loads all matching ids. */
    fun toggleSelectAll(filter: HistoryFilter, totalCount: Int): Job? {
        if (state.isAllSelected(totalCount)) {
            state = reduceHistorySession(state, HistorySessionEvent.ExitSelection)
            return null
        }
        return scope.launch {
            val allIds = withContext(ioDispatcher) { store.queryIds(filter) }
            withContext(mainDispatcher) {
                state = reduceHistorySession(
                    state,
                    HistorySessionEvent.ReplaceSelection(allIds.toSet()),
                )
            }
        }
    }

    /** Optimistically flips the previewed item's favorite flag, then persists it. */
    fun toggleDetailFavorite(): Job? {
        val item = state.visibleDetailItem ?: return null
        val newFavorite = !item.favorite
        state = reduceHistorySession(state, HistorySessionEvent.ToggleDetailFavorite)
        return scope.launch {
            withContext(ioDispatcher) { store.setFavorite(item.id, newFavorite) }
        }
    }

    fun showDetailParameters() {
        state = reduceHistorySession(state, HistorySessionEvent.ShowDetailParameters)
    }

    fun dismissDetailParameters() {
        state = reduceHistorySession(state, HistorySessionEvent.DismissDetailParameters)
    }

    fun dismissDetail() {
        state = reduceHistorySession(state, HistorySessionEvent.DismissDetail)
    }

    fun requestDeleteDetail() {
        state = reduceHistorySession(state, HistorySessionEvent.RequestDeleteDetail)
    }

    fun dismissDeleteDetailConfirm() {
        state = reduceHistorySession(state, HistorySessionEvent.DismissDeleteDetailConfirm)
    }

    /**
     * Deletes the previewed item. Success closes the confirmation and detail
     * overlay; failure keeps them open so the user can retry or dismiss.
     */
    fun confirmDetailDelete(onComplete: (Boolean) -> Unit = {}): Job? {
        val item = state.detailItem
        if (item == null) {
            state = reduceHistorySession(state, HistorySessionEvent.DismissDeleteDetailConfirm)
            return null
        }
        return scope.launch(ioDispatcher) {
            val success = store.deleteItem(item)
            withContext(mainDispatcher) {
                state = reduceHistorySession(state, HistorySessionEvent.FinishDetailDelete(success))
                onComplete(success)
            }
        }
    }

    fun requestBatchSave() {
        state = reduceHistorySession(state, HistorySessionEvent.RequestBatchSave)
    }

    fun dismissBatchSaveConfirm() {
        state = reduceHistorySession(state, HistorySessionEvent.DismissBatchSaveConfirm)
    }

    /**
     * Saves every selected id to the gallery. Ids that no longer resolve, whose
     * file is gone, or whose media-store copy fails all count as failed; the
     * summary callback runs once on the main dispatcher after the selection is
     * cleared and selection mode exits.
     */
    fun confirmBatchSave(onComplete: (HistoryBatchSaveOutcome) -> Unit = {}): Job? {
        val ids = state.selectedIds.toList()
        state = reduceHistorySession(state, HistorySessionEvent.StartBatchSave(ids))
        if (ids.isEmpty()) return null
        return scope.launch(ioDispatcher) {
            val items = store.getItems(ids)
            val missing = ids.size - items.size
            if (missing > 0) {
                withContext(mainDispatcher) {
                    state = reduceHistorySession(
                        state,
                        HistorySessionEvent.AddBatchSaveProgress(
                            completed = missing,
                            failed = missing,
                        ),
                    )
                }
            }
            items.forEach { item ->
                val success = item.imageFile.exists() && store.saveImageToGallery(item)
                withContext(mainDispatcher) {
                    state = reduceHistorySession(
                        state,
                        HistorySessionEvent.AddBatchSaveProgress(
                            completed = 1,
                            failed = if (success) 0 else 1,
                        ),
                    )
                }
            }
            withContext(mainDispatcher) {
                val total = state.batchSaveTotal
                val failed = state.batchSaveFailed
                state = reduceHistorySession(state, HistorySessionEvent.FinishBatchSave)
                onComplete(HistoryBatchSaveOutcome(total = total, failed = failed))
            }
        }
    }

    fun requestBatchDelete() {
        state = reduceHistorySession(state, HistorySessionEvent.RequestBatchDelete)
    }

    fun dismissBatchDeleteConfirm() {
        state = reduceHistorySession(state, HistorySessionEvent.DismissBatchDeleteConfirm)
    }

    /**
     * Loads the selected items and deletes them as one repository batch. The
     * selection clears and selection mode exits regardless of partial failures.
     */
    fun confirmBatchDelete(onComplete: (HistoryBatchDeleteOutcome) -> Unit = {}): Job? {
        val ids = state.selectedIds.toList()
        state = reduceHistorySession(state, HistorySessionEvent.DismissBatchDeleteConfirm)
        if (ids.isEmpty()) return null
        return scope.launch(ioDispatcher) {
            val itemsToDelete = store.getItems(ids)
            val successCount = store.deleteItems(itemsToDelete)
            val failCount = ids.size - successCount
            withContext(mainDispatcher) {
                state = reduceHistorySession(state, HistorySessionEvent.FinishBatchDelete)
                onComplete(
                    HistoryBatchDeleteOutcome(
                        successCount = successCount,
                        failedCount = failCount,
                    ),
                )
            }
        }
    }
}
