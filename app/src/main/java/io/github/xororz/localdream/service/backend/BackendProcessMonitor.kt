package io.github.xororz.localdream.service.backend

internal object BackendProcessRules {
    // True when proc is still the tracked process and no intentional stop is in
    // progress, i.e. its exit really is an unexpected crash worth reporting.
    fun isLiveCrash(stopping: Boolean, isCurrentProcess: Boolean): Boolean = !stopping && isCurrentProcess

    fun exitMessage(exitCode: Int): String = "Backend process exited with code: $exitCode"

    fun monitorErrorMessage(error: Throwable): String = "monitor error: ${error.message}"
}

internal class BackendProcessMonitor(
    private val proc: Process,
    private val isStopping: () -> Boolean,
    private val isCurrentProcess: () -> Boolean,
    private val servingModelId: () -> String?,
    private val onStateError: (message: String, modelId: String?) -> Unit,
    private val logInfo: (String) -> Unit,
    private val logError: (String, Throwable) -> Unit,
) {
    fun start(): Thread = Thread {
        val exitCode = try {
            proc.inputStream.bufferedReader().use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    logInfo("Backend: $line")
                }
            }
            proc.waitFor()
        } catch (e: Exception) {
            logError("monitor error", e)
            if (isLiveCrash()) {
                onStateError(BackendProcessRules.monitorErrorMessage(e), servingModelId())
            }
            return@Thread
        }
        logInfo(BackendProcessRules.exitMessage(exitCode))
        // Only surface as an error when this is still the active process and
        // we didn't intentionally stop it; a torn-down or superseded process
        // exiting is expected and must not poison the shared backendState.
        if (isLiveCrash()) {
            onStateError(BackendProcessRules.exitMessage(exitCode), servingModelId())
        } else {
            logInfo("backend exit ($exitCode) was intentional/stale, not reporting")
        }
    }.apply {
        isDaemon = true
        start()
    }

    private fun isLiveCrash(): Boolean = BackendProcessRules.isLiveCrash(isStopping(), isCurrentProcess())
}
