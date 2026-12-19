package io.github.xororz.localdream.ui.screens.modelrun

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
 * through [HistorySessionStore]; pure state rules live in
 * [HistorySessionState] / [reduceHistorySession], and I/O orchestration lives
 * in [HistorySessionPartsOperations].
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

    private val operations = HistorySessionPartsOperations(
        scope = scope,
        store = store,
        ioDispatcher = ioDispatcher,
        mainDispatcher = mainDispatcher,
        readState = { state },
        applyEvent = ::dispatch,
    )

    private fun dispatch(event: HistorySessionEvent) {
        state = reduceHistorySession(state, event)
    }

    fun onHistoryItemClick(item: HistoryItem) {
        dispatch(HistorySessionEvent.HistoryItemClicked(item))
    }

    fun onHistoryItemLongClick(item: HistoryItem) {
        dispatch(HistorySessionEvent.HistoryItemLongClicked(item.id))
    }

    fun exitSelection() {
        dispatch(HistorySessionEvent.ExitSelection)
    }

    /** Clears the selection if every match is already selected, otherwise loads all matching ids. */
    fun toggleSelectAll(filter: HistoryFilter, totalCount: Int): Job? = operations.toggleSelectAll(filter, totalCount)

    /** Optimistically flips the previewed item's favorite flag, then persists it. */
    fun toggleDetailFavorite(): Job? = operations.toggleDetailFavorite()

    fun showDetailParameters() {
        dispatch(HistorySessionEvent.ShowDetailParameters)
    }

    fun dismissDetailParameters() {
        dispatch(HistorySessionEvent.DismissDetailParameters)
    }

    fun dismissDetail() {
        dispatch(HistorySessionEvent.DismissDetail)
    }

    fun requestDeleteDetail() {
        dispatch(HistorySessionEvent.RequestDeleteDetail)
    }

    fun dismissDeleteDetailConfirm() {
        dispatch(HistorySessionEvent.DismissDeleteDetailConfirm)
    }

    /**
     * Deletes the previewed item. Success closes the confirmation and detail
     * overlay; failure keeps them open so the user can retry or dismiss.
     */
    fun confirmDetailDelete(onComplete: (Boolean) -> Unit = {}): Job? = operations.confirmDetailDelete(onComplete)

    fun requestBatchSave() {
        dispatch(HistorySessionEvent.RequestBatchSave)
    }

    fun dismissBatchSaveConfirm() {
        dispatch(HistorySessionEvent.DismissBatchSaveConfirm)
    }

    /**
     * Saves every selected id to the gallery. Ids that no longer resolve, whose
     * file is gone, or whose media-store copy fails all count as failed; the
     * summary callback runs once on the main dispatcher after the selection is
     * cleared and selection mode exits.
     */
    fun confirmBatchSave(onComplete: (HistoryBatchSaveOutcome) -> Unit = {}): Job? = operations.confirmBatchSave(onComplete)

    fun requestBatchDelete() {
        dispatch(HistorySessionEvent.RequestBatchDelete)
    }

    fun dismissBatchDeleteConfirm() {
        dispatch(HistorySessionEvent.DismissBatchDeleteConfirm)
    }

    /**
     * Loads the selected items and deletes them as one repository batch. The
     * selection clears and selection mode exits regardless of partial failures.
     */
    fun confirmBatchDelete(onComplete: (HistoryBatchDeleteOutcome) -> Unit = {}): Job? = operations.confirmBatchDelete(onComplete)
}
