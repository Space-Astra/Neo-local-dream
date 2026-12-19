package io.github.xororz.localdream.service.backend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendReconcileRulesTest {
    private val config = BackendConfig(
        modelId = "model-a",
        backendType = "sd15npu",
        width = 512,
        height = 512,
        listenOnAll = false,
    )

    @Test
    fun noDesiredLeavesRuntimeUntouched() {
        assertEquals(
            BackendReconcilePlan.NoDesired,
            BackendReconcileRules.plan(
                desired = null,
                runtimeDirReady = true,
                processAlive = true,
                serving = config,
                forceRestart = true,
            ),
        )
    }

    @Test
    fun missingRuntimeWaitsBeforeReusingOrStarting() {
        assertEquals(
            BackendReconcilePlan.WaitForRuntime,
            BackendReconcileRules.plan(
                desired = config,
                runtimeDirReady = false,
                processAlive = true,
                serving = config,
                forceRestart = false,
            ),
        )
        assertEquals(
            BackendReconcilePlan.WaitForRuntime,
            BackendReconcileRules.plan(
                desired = config,
                runtimeDirReady = false,
                processAlive = false,
                serving = null,
                forceRestart = true,
            ),
        )
    }

    @Test
    fun liveProcessServingExactConfigIsReusedUnlessForced() {
        assertEquals(
            BackendReconcilePlan.AlreadyServing(config),
            BackendReconcileRules.plan(
                desired = config,
                runtimeDirReady = true,
                processAlive = true,
                serving = config,
                forceRestart = false,
            ),
        )
        assertEquals(
            BackendReconcilePlan.Start(config),
            BackendReconcileRules.plan(
                desired = config,
                runtimeDirReady = true,
                processAlive = true,
                serving = config,
                forceRestart = true,
            ),
        )
    }

    @Test
    fun deadProcessOrDifferentServingConfigStartsDesired() {
        assertEquals(
            BackendReconcilePlan.Start(config),
            BackendReconcileRules.plan(
                desired = config,
                runtimeDirReady = true,
                processAlive = false,
                serving = config,
                forceRestart = false,
            ),
        )
        val otherModel = config.copy(modelId = "model-b")
        assertEquals(
            BackendReconcilePlan.Start(config),
            BackendReconcileRules.plan(
                desired = config,
                runtimeDirReady = true,
                processAlive = true,
                serving = otherModel,
                forceRestart = false,
            ),
        )
        val hostMode = config.copy(listenOnAll = true)
        assertEquals(
            BackendReconcilePlan.Start(hostMode),
            BackendReconcileRules.plan(
                desired = hostMode,
                runtimeDirReady = true,
                processAlive = true,
                serving = config,
                forceRestart = false,
            ),
        )
    }

    @Test
    fun graceStopTearsDownOnlyWhenNothingIsDesired() {
        assertTrue(BackendReconcileRules.shouldStopBackendAfterGrace(null))
        assertFalse(BackendReconcileRules.shouldStopBackendAfterGrace(config))
    }

    @Test
    fun graceFinishShortCircuitsStopSelfWhileHostModeRuns() {
        var stopSelfCalls = 0
        val whileHost = BackendReconcileRules.shouldFinishServiceAfterGrace(hostModeRunning = true) {
            stopSelfCalls += 1
            true
        }
        assertFalse(whileHost)
        assertEquals(0, stopSelfCalls)

        val refused = BackendReconcileRules.shouldFinishServiceAfterGrace(hostModeRunning = false) { false }
        assertFalse(refused)
        val accepted = BackendReconcileRules.shouldFinishServiceAfterGrace(hostModeRunning = false) { true }
        assertTrue(accepted)
    }
}
