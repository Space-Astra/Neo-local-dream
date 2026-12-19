package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.HistoryFilter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * I/O orchestration for [HistorySessionStateHolder]: select-all loading,
 * favorite persistence, detail deletion and batch save/delete. State is read
 * through [readState] and mutated only through [applyEvent] on the holder's
 * main dispatcher, so the holder keeps owning the Compose state while this
 * helper stays free of snapshot plumbing.
 */
internal class HistorySessionPartsOperations(
    private val scope: CoroutineScope,
    private val store: HistorySessionStore,
    private val ioDispatcher: CoroutineDispatcher,
    private val mainDispatcher: CoroutineDispatcher,
    private val readState: () -> HistorySessionState,
    private val applyEvent: (HistorySessionEvent) -> Unit,
) {
    /** Clears all matches when fully selected, otherwise loads and replaces the selection. */
    fun toggleSelectAll(filter: HistoryFilter, totalCount: Int): Job? {
        if (readState().isAllSelected(totalCount)) {
            applyEvent(HistorySessionEvent.ExitSelection)
            return null
        }
        return scope.launch {
            val allIds = withContext(ioDispatcher) { store.queryIds(filter) }
            withContext(mainDispatcher) {
                applyEvent(HistorySessionEvent.ReplaceSelection(allIds.toSet()))
            }
        }
    }

    /** Optimistically flips the previewed favorite flag, then persists the new value. */
    fun toggleDetailFavorite(): Job? {
        val item = readState().visibleDetailItem ?: return null
        val newFavorite = !item.favorite
        applyEvent(HistorySessionEvent.ToggleDetailFavorite)
        return scope.launch {
            withContext(ioDispatcher) { store.setFavorite(item.id, newFavorite) }
        }
    }

    /** Deletes the previewed item; failure keeps the confirm dialog and detail open. */
    fun confirmDetailDelete(onComplete: (Boolean) -> Unit = {}): Job? {
        val item = readState().detailItem
        if (item == null) {
            applyEvent(HistorySessionEvent.DismissDeleteDetailConfirm)
            return null
        }
        return scope.launch(ioDispatcher) {
            val success = store.deleteItem(item)
            withContext(mainDispatcher) {
                applyEvent(HistorySessionEvent.FinishDetailDelete(success))
                onComplete(success)
            }
        }
    }

    /**
     * Saves every selected id to the gallery. Unresolved ids, missing files and
     * failed media-store copies count as failures; the summary callback runs on
     * the main dispatcher after the selection is cleared.
     */
    fun confirmBatchSave(onComplete: (HistoryBatchSaveOutcome) -> Unit = {}): Job? {
        val ids = readState().selectedIds.toList()
        applyEvent(HistorySessionEvent.StartBatchSave(ids))
        if (ids.isEmpty()) return null
        return scope.launch(ioDispatcher) {
            val items = store.getItems(ids)
            val missing = ids.size - items.size
            if (missing > 0) {
                withContext(mainDispatcher) {
                    applyEvent(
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
                    applyEvent(
                        HistorySessionEvent.AddBatchSaveProgress(
                            completed = 1,
                            failed = if (success) 0 else 1,
                        ),
                    )
                }
            }
            withContext(mainDispatcher) {
                val state = readState()
                val total = state.batchSaveTotal
                val failed = state.batchSaveFailed
                applyEvent(HistorySessionEvent.FinishBatchSave)
                onComplete(HistoryBatchSaveOutcome(total = total, failed = failed))
            }
        }
    }

    /**
     * Loads and deletes the selected items as one repository batch, then clears
     * the selection regardless of partial failures.
     */
    fun confirmBatchDelete(onComplete: (HistoryBatchDeleteOutcome) -> Unit = {}): Job? {
        val ids = readState().selectedIds.toList()
        applyEvent(HistorySessionEvent.DismissBatchDeleteConfirm)
        if (ids.isEmpty()) return null
        return scope.launch(ioDispatcher) {
            val itemsToDelete = store.getItems(ids)
            val successCount = store.deleteItems(itemsToDelete)
            val failCount = ids.size - successCount
            withContext(mainDispatcher) {
                applyEvent(HistorySessionEvent.FinishBatchDelete)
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
