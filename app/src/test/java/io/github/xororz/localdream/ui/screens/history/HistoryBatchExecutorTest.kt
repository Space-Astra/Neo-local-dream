package io.github.xororz.localdream.ui.screens.history

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.screens.GenerationParameters
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryBatchExecutorTest {
    private fun CoroutineScope.executor(): HistoryBatchExecutor {
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        return HistoryBatchExecutor(
            scope = this,
            ioDispatcher = dispatcher,
            mainDispatcher = dispatcher,
        )
    }

    private fun existingFile(id: Long): File = File.createTempFile("history-executor-$id-", ".png").also { it.deleteOnExit() }

    private fun nonexistentFile(id: Long): File {
        val file = File.createTempFile("history-executor-missing-$id-", ".png")
        file.delete()
        return file
    }

    private fun historyItem(id: Long, file: File = nonexistentFile(id)) = HistoryItem(
        id = id,
        modelId = "model-a",
        imageFile = file,
        params = GenerationParameters(
            steps = 20,
            cfg = 7f,
            seed = id,
            prompt = "test prompt",
            negativePrompt = "test negative",
            generationTime = "1.0s",
            width = 512,
            height = 512,
            runOnCpu = false,
            mode = GenerationMode.TXT2IMG,
        ),
        timestamp = id,
        mode = GenerationMode.TXT2IMG,
        upscalerId = null,
        favorite = false,
    )

    @Test
    fun saveToGallery_emptyIdsDoesNotLaunchOrInvokeCallbacks() = runBlocking {
        val progress = mutableListOf<Pair<Int, Int>>()
        val outcomes = mutableListOf<HistoryBatchSaveOutcome>()

        val job = executor().saveToGallery(
            ids = emptyList(),
            loadItems = { error("must not load items") },
            saveImage = { error("must not save images") },
            onProgress = { completed, failed -> progress += completed to failed },
            onFinished = { outcomes += it },
        )

        assertNull(job)
        assertTrue(progress.isEmpty())
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun saveToGallery_countsMissingIdsFilelessAndFailedSaves() = runBlocking {
        val existingOne = historyItem(1, existingFile(1))
        val existingTwo = historyItem(2, existingFile(2))
        val fileless = historyItem(3, nonexistentFile(3))
        val storedItems = listOf(existingOne, existingTwo, fileless)
        val loadedBatches = mutableListOf<List<Long>>()
        val saveAttempts = mutableListOf<Long>()
        val progress = mutableListOf<Pair<Int, Int>>()
        val outcomes = mutableListOf<HistoryBatchSaveOutcome>()

        val job = executor().saveToGallery(
            ids = listOf(1L, 2L, 3L, 4L),
            loadItems = { requested ->
                loadedBatches += requested
                storedItems.filter { it.id in requested }
            },
            saveImage = { item ->
                saveAttempts += item.id
                item.id == 1L
            },
            onProgress = { completed, failed -> progress += completed to failed },
            onFinished = { outcomes += it },
        )
        checkNotNull(job).join()

        assertEquals(listOf(listOf(1L, 2L, 3L, 4L)), loadedBatches)
        assertEquals(listOf(1L, 2L), saveAttempts)
        assertEquals(listOf(1 to 1, 1 to 0, 1 to 1, 1 to 1), progress)
        assertEquals(listOf(HistoryBatchSaveOutcome(total = 4, failed = 3)), outcomes)
        assertEquals(1, outcomes.single().saved)
    }

    @Test
    fun saveToGallery_allSucceededReportsZeroFailures() = runBlocking {
        val first = historyItem(10, existingFile(10))
        val second = historyItem(11, existingFile(11))
        val progress = mutableListOf<Pair<Int, Int>>()
        val outcomes = mutableListOf<HistoryBatchSaveOutcome>()

        val job = executor().saveToGallery(
            ids = listOf(10L, 11L),
            loadItems = { requested -> listOf(first, second).filter { it.id in requested } },
            saveImage = { true },
            onProgress = { completed, failed -> progress += completed to failed },
            onFinished = { outcomes += it },
        )
        checkNotNull(job).join()

        assertEquals(listOf(1 to 0, 1 to 0), progress)
        assertEquals(listOf(HistoryBatchSaveOutcome(total = 2, failed = 0)), outcomes)
        assertEquals(2, outcomes.single().saved)
    }

    @Test
    fun deleteItems_emptyIdsDoesNotLaunchOrInvokeCallbacks() = runBlocking {
        val outcomes = mutableListOf<HistoryBatchDeleteOutcome>()

        val job = executor().deleteItems(
            ids = emptyList(),
            loadItems = { error("must not load items") },
            deleteItems = { error("must not delete items") },
            onFinished = { outcomes += it },
        )

        assertNull(job)
        assertTrue(outcomes.isEmpty())
    }

    @Test
    fun deleteItems_countsMissingIdsAsFailuresAndForwardsResolvedItems() = runBlocking {
        val first = historyItem(1, existingFile(1))
        val second = historyItem(2, existingFile(2))
        val storedItems = listOf(first, second)
        val loadedBatches = mutableListOf<List<Long>>()
        val deleteBatches = mutableListOf<List<HistoryItem>>()
        val outcomes = mutableListOf<HistoryBatchDeleteOutcome>()

        val job = executor().deleteItems(
            ids = listOf(first.id, second.id, 3L),
            loadItems = { requested ->
                loadedBatches += requested
                storedItems.filter { it.id in requested }
            },
            deleteItems = { items ->
                deleteBatches += items
                1
            },
            onFinished = { outcomes += it },
        )
        checkNotNull(job).join()

        assertEquals(listOf(listOf(1L, 2L, 3L)), loadedBatches)
        assertEquals(listOf(listOf(first, second)), deleteBatches)
        assertEquals(listOf(HistoryBatchDeleteOutcome(successCount = 1, failedCount = 2)), outcomes)
    }

    @Test
    fun deleteItems_allSucceededReportsZeroFailures() = runBlocking {
        val first = historyItem(31, existingFile(31))
        val second = historyItem(32, existingFile(32))
        val outcomes = mutableListOf<HistoryBatchDeleteOutcome>()

        val job = executor().deleteItems(
            ids = listOf(first.id, second.id),
            loadItems = { requested -> listOf(first, second).filter { it.id in requested } },
            deleteItems = { items -> items.size },
            onFinished = { outcomes += it },
        )
        checkNotNull(job).join()

        assertEquals(listOf(HistoryBatchDeleteOutcome(successCount = 2, failedCount = 0)), outcomes)
    }
}
