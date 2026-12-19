package io.github.xororz.localdream.ui.screens.history

import io.github.xororz.localdream.data.HistoryItem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Runs batch save/delete work against injected suspend operations. Progress and
 * completion callbacks always execute on [mainDispatcher], so the screen can
 * drive [HistoryScreenStateHolder] without touching background-thread state.
 */
internal class HistoryBatchExecutor(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val mainDispatcher: CoroutineDispatcher = Dispatchers.Main,
) {
    /**
     * Saves every resolvable id to the gallery. Missing ids, missing files and
     * failed saves each count as a failure; the returned job completes after
     * [onFinished] delivers the final counts.
     */
    fun saveToGallery(
        ids: List<Long>,
        loadItems: suspend (List<Long>) -> List<HistoryItem>,
        saveImage: suspend (HistoryItem) -> Boolean,
        onProgress: (completed: Int, failed: Int) -> Unit,
        onFinished: (HistoryBatchSaveOutcome) -> Unit,
    ): Job? {
        if (ids.isEmpty()) return null
        return scope.launch(ioDispatcher) {
            val items = loadItems(ids)
            var failed = ids.size - items.size
            if (failed > 0) {
                val missing = failed
                withContext(mainDispatcher) { onProgress(missing, missing) }
            }
            items.forEach { item ->
                val success = item.imageFile.exists() && saveImage(item)
                if (!success) failed += 1
                withContext(mainDispatcher) {
                    onProgress(1, if (success) 0 else 1)
                }
            }
            withContext(mainDispatcher) {
                onFinished(HistoryBatchSaveOutcome(total = ids.size, failed = failed))
            }
        }
    }

    /**
     * Deletes the resolved items as one batch and reports successful and failed
     * id counts. An empty selection does not launch work.
     */
    fun deleteItems(
        ids: List<Long>,
        loadItems: suspend (List<Long>) -> List<HistoryItem>,
        deleteItems: suspend (List<HistoryItem>) -> Int,
        onFinished: (HistoryBatchDeleteOutcome) -> Unit,
    ): Job? {
        if (ids.isEmpty()) return null
        return scope.launch(ioDispatcher) {
            val itemsToDelete = loadItems(ids)
            val successCount = deleteItems(itemsToDelete)
            withContext(mainDispatcher) {
                onFinished(
                    HistoryBatchDeleteOutcome(
                        successCount = successCount,
                        failedCount = ids.size - successCount,
                    ),
                )
            }
        }
    }
}
