package io.github.xororz.localdream.ui.screens.draw

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Runs drawing export on [renderDispatcher] and delivers completion back on
 * the scope's dispatcher. Cancellation is rethrown, while other failures are
 * reported through [onFailure]; [onFinished] always restores screen state.
 */
internal class DrawRemainingExportExecutor(
    private val scope: CoroutineScope,
    private val renderDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    fun <T> launch(
        render: () -> T,
        onSuccess: suspend (T) -> Unit,
        onFailure: (Exception) -> Unit,
        onFinished: () -> Unit,
    ): Job = scope.launch {
        try {
            val rendered = withContext(renderDispatcher) { render() }
            onSuccess(rendered)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onFailure(error)
        } finally {
            onFinished()
        }
    }
}
