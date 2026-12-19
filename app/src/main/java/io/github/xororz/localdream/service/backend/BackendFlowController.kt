package io.github.xororz.localdream.service.backend

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal fun interface BackendFlowTask {
    fun cancel()
}

internal fun interface BackendFlowScheduler {
    fun schedule(delayMs: Long, task: () -> Unit): BackendFlowTask
}

internal class ScopedBackendFlowScheduler(
    private val scope: CoroutineScope,
) : BackendFlowScheduler {
    override fun schedule(delayMs: Long, task: () -> Unit): BackendFlowTask {
        val job = scope.launch {
            delay(delayMs)
            task()
        }
        return BackendFlowTask { job.cancel() }
    }
}

internal class BackendFlowController(
    private val idleGraceMs: Long,
    private val scheduler: BackendFlowScheduler,
    private val runtimeReady: () -> Boolean,
    private val processAlive: () -> Boolean,
    private val hostModeRunning: () -> Boolean,
    private val startBackend: (BackendConfig) -> Boolean,
    private val stopBackend: () -> Unit,
    private val tryMarkStarting: () -> Boolean,
    private val stopSelfResult: (Int) -> Boolean,
    private val stopForeground: () -> Unit,
    private val onServingChanged: (BackendConfig?) -> Unit,
    private val onStateRunning: () -> Unit,
    private val onStateError: (String, String?) -> Unit,
    private val modelStorageMovingMessage: () -> String,
    private val logInfo: (String) -> Unit,
    private val logError: (String, Throwable) -> Unit,
) {
    private var desired: BackendConfig? = null
    private var serving: BackendConfig? = null
    private var idleStopJob: BackendFlowTask? = null

    // Declares the desired backend and converges to it. Cancels any pending
    // idle teardown first so a quick re-entry keeps the live process.
    fun requestStart(config: BackendConfig?, forceRestart: Boolean) {
        if (config == null) {
            onStateError("Model not found", null)
            return
        }
        idleStopJob?.cancel()
        idleStopJob = null
        desired = config
        reconcile(forceRestart)
    }

    // Declares that nothing should run, but only tears down after a grace
    // window. A re-entry within the window cancels this job and reconciles in
    // place; otherwise the process is stopped and the Service stops itself.
    fun requestStop(startId: Int) {
        desired = null
        idleStopJob?.cancel()
        idleStopJob = scheduler.schedule(idleGraceMs) {
            // A re-entry during the delay normally cancels us. The startId guard
            // closes the remaining edge where a new command's onStartCommand
            // raced in just as the grace fired: stopSelfResult() refuses to stop
            // when a newer start exists, leaving the (re)started service alive
            // with its foreground notification intact.
            if (BackendReconcileRules.shouldStopBackendAfterGrace(desired)) {
                stopServingProcess()
                // While host mode is active the service must survive with its
                // foreground status: remote /select commands arrive over the
                // network with no visible activity, and Android 12+ blocks
                // promoting a freshly started service to the foreground from
                // that state. Keeping this one alive makes those commands
                // plain startService() deliveries to a live FGS.
                val shouldStopService = BackendReconcileRules.shouldFinishServiceAfterGrace(
                    hostModeRunning = hostModeRunning(),
                    stopSelf = { stopSelfResult(startId) },
                )
                if (shouldStopService) {
                    stopForeground()
                }
            }
        }
    }

    fun teardownAfterTimeout() {
        desired = null
        idleStopJob?.cancel()
        try {
            stopServingProcess()
        } catch (e: Exception) {
            logError("stopBackend on timeout failed", e)
        }
    }

    fun shutdown() {
        idleStopJob?.cancel()
        stopServingProcess()
    }

    // Converges the actual process to `desired`. Runs only on the single
    // backend thread, so reading current state and any start/stop are atomic
    // with respect to other commands.
    private fun reconcile(forceRestart: Boolean) {
        val plan = BackendReconcileRules.plan(
            desired = desired,
            runtimeDirReady = runtimeReady(),
            processAlive = processAlive(),
            serving = serving,
            forceRestart = forceRestart,
        )
        when (plan) {
            BackendReconcilePlan.NoDesired, BackendReconcilePlan.WaitForRuntime -> return

            is BackendReconcilePlan.AlreadyServing -> {
                val config = plan.config
                logInfo("backend already serving ${config.modelId} ${config.width}x${config.height}")
                onServingChanged(config)
                onStateRunning()
            }

            is BackendReconcilePlan.Start -> {
                val config = plan.config
                stopServingProcess()
                // Published under the move lock: a move either sees this backend as
                // busy and stays put, or is already running and turns the start away.
                if (!tryMarkStarting()) {
                    onStateError(modelStorageMovingMessage(), config.modelId)
                    return
                }
                if (startBackend(config)) {
                    serving = config
                    onServingChanged(config)
                    onStateRunning()
                } else {
                    serving = null
                    onServingChanged(null)
                    onStateError("Backend start failed", config.modelId)
                }
            }
        }
    }

    private fun stopServingProcess() {
        stopBackend()
        serving = null
        onServingChanged(null)
    }
}
