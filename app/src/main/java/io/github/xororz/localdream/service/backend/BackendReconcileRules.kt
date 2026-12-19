package io.github.xororz.localdream.service.backend

internal sealed class BackendReconcilePlan {
    data object NoDesired : BackendReconcilePlan()
    data object WaitForRuntime : BackendReconcilePlan()
    data class AlreadyServing(val config: BackendConfig) : BackendReconcilePlan()
    data class Start(val config: BackendConfig) : BackendReconcilePlan()
}

internal object BackendReconcileRules {
    fun plan(
        desired: BackendConfig?,
        runtimeDirReady: Boolean,
        processAlive: Boolean,
        serving: BackendConfig?,
        forceRestart: Boolean,
    ): BackendReconcilePlan {
        if (desired == null) return BackendReconcilePlan.NoDesired
        if (!runtimeDirReady) return BackendReconcilePlan.WaitForRuntime
        val alreadyServing = processAlive && serving == desired
        return if (alreadyServing && !forceRestart) {
            BackendReconcilePlan.AlreadyServing(desired)
        } else {
            BackendReconcilePlan.Start(desired)
        }
    }

    fun shouldStopBackendAfterGrace(desired: BackendConfig?): Boolean = desired == null

    fun shouldFinishServiceAfterGrace(
        hostModeRunning: Boolean,
        stopSelf: () -> Boolean,
    ): Boolean = !hostModeRunning && stopSelf()
}
