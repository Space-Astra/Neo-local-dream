package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.utils.saveImageFromFile

/**
 * Remembers the history-detail session holder for the run screen. The media
 * store save is injected through [HistoryManagerSessionStore] so the holder
 * stays JVM-testable; keys match the original inline creation.
 */
@Composable
internal fun rememberRunRootHistorySession(env: RunRootEnvironment): HistorySessionStateHolder {
    val context = env.context
    val scope = env.scope
    val historyManager = env.historyManager
    return remember(historyManager, context, scope) {
        HistorySessionStateHolder(
            scope = scope,
            store = HistoryManagerSessionStore(historyManager) { item ->
                var success = false
                saveImageFromFile(
                    context = context,
                    sourceFile = item.imageFile,
                    onSuccess = { success = true },
                    onError = { },
                )
                success
            },
        )
    }
}

private class HistoryManagerSessionStore(
    private val historyManager: HistoryManager,
    private val saveImage: suspend (HistoryItem) -> Boolean,
) : HistorySessionStore {
    override suspend fun queryIds(filter: HistoryFilter): List<Long> = historyManager.queryIds(filter)

    override suspend fun getItems(ids: Collection<Long>): List<HistoryItem> = historyManager.getItems(ids)

    override suspend fun deleteItem(item: HistoryItem): Boolean = historyManager.deleteHistoryItem(item)

    override suspend fun deleteItems(items: List<HistoryItem>): Int = historyManager.deleteHistoryItems(items)

    override suspend fun setFavorite(id: Long, favorite: Boolean): Boolean = historyManager.setFavorite(id, favorite)

    override suspend fun saveImageToGallery(item: HistoryItem): Boolean = saveImage(item)
}
