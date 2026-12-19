package io.github.xororz.localdream.ui.screens.modelrun

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Debounces one persistence channel: each [schedule] cancels the previous
 * pending run, waits [delayMillis] on [ioDispatcher], then samples the latest
 * value and persists it. [cancel] drops any pending run.
 */
internal class ParamStateDebouncedPersister<T>(
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val delayMillis: Long,
    private val sample: () -> T,
    private val persist: suspend (T) -> Unit,
) {
    private var job: Job? = null

    fun schedule() {
        job?.cancel()
        job = scope.launch(ioDispatcher) {
            delay(delayMillis)
            persist(sample())
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
    }
}
