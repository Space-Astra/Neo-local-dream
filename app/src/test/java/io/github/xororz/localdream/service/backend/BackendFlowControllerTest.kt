package io.github.xororz.localdream.service.backend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendFlowControllerTest {
    private class FakeTask : BackendFlowTask {
        var cancelled = false

        override fun cancel() {
            cancelled = true
        }
    }

    private class FakeScheduler : BackendFlowScheduler {
        val delays = mutableListOf<Long>()
        val handles = mutableListOf<FakeTask>()
        val tasks = mutableListOf<() -> Unit>()

        override fun schedule(delayMs: Long, task: () -> Unit): BackendFlowTask {
            delays += delayMs
            tasks += task
            val handle = FakeTask()
            handles += handle
            return handle
        }

        fun runLast() {
            tasks.last().invoke()
        }
    }

    private class FakeEnv {
        var runtimeReady = true
        var processAlive = false
        var hostModeRunning = false
        var startResult = true
        var markStartingResult = true
        var stopSelfResultAccepted = true
        var stopFailure: Exception? = null
        val events = mutableListOf<String>()
        val servingChanges = mutableListOf<BackendConfig?>()
        val errors = mutableListOf<Pair<String, String?>>()
        val infos = mutableListOf<String>()
        val errorLogs = mutableListOf<Pair<String, Throwable>>()
        val scheduler = FakeScheduler()
        val modelConfig = BackendConfig(
            modelId = "model-a",
            backendType = "sd15npu",
            width = 512,
            height = 512,
            listenOnAll = false,
        )
        val movingMessage = "model storage moving"

        val controller = BackendFlowController(
            idleGraceMs = 1500L,
            scheduler = scheduler,
            runtimeReady = { runtimeReady },
            processAlive = { processAlive },
            hostModeRunning = { hostModeRunning },
            startBackend = { target ->
                events += "start:${target.modelId}"
                if (startResult) {
                    processAlive = true
                }
                startResult
            },
            stopBackend = {
                events += "stop"
                stopFailure?.let { throw it }
                processAlive = false
            },
            tryMarkStarting = {
                events += "markStarting"
                markStartingResult
            },
            stopSelfResult = { startId ->
                events += "stopSelf:$startId"
                stopSelfResultAccepted
            },
            stopForeground = { events += "stopForeground" },
            onServingChanged = { target ->
                events += "serving:${target?.modelId}"
                servingChanges += target
            },
            onStateRunning = { events += "running" },
            onStateError = { message, modelId ->
                events += "error:$message:$modelId"
                errors += message to modelId
            },
            modelStorageMovingMessage = { movingMessage },
            logInfo = { infos += it },
            logError = { message, error -> errorLogs += message to error },
        )
    }

    @Test
    fun startReconcileAlreadyServingAndForceRestart() {
        val env = FakeEnv()
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        assertEquals(
            listOf(
                "stop",
                "serving:null",
                "markStarting",
                "start:model-a",
                "serving:model-a",
                "running",
            ),
            env.events,
        )
        assertEquals(listOf<BackendConfig?>(null, env.modelConfig), env.servingChanges)
        assertTrue(env.errors.isEmpty())
        assertTrue(env.scheduler.delays.isEmpty())

        env.events.clear()
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        assertEquals(listOf("serving:model-a", "running"), env.events)
        assertEquals(listOf("backend already serving model-a 512x512"), env.infos)
        assertEquals(
            listOf<BackendConfig?>(null, env.modelConfig, env.modelConfig),
            env.servingChanges,
        )

        env.events.clear()
        env.controller.requestStart(env.modelConfig, forceRestart = true)
        assertEquals(
            listOf(
                "stop",
                "serving:null",
                "markStarting",
                "start:model-a",
                "serving:model-a",
                "running",
            ),
            env.events,
        )
    }

    @Test
    fun missingConfigReportsModelNotFoundWithoutSideEffects() {
        val env = FakeEnv()
        env.controller.requestStart(null, forceRestart = false)
        assertEquals(listOf("error:Model not found:null"), env.events)
        assertEquals(listOf<Pair<String, String?>>("Model not found" to null), env.errors)
        assertTrue(env.scheduler.delays.isEmpty())
    }

    @Test
    fun startWaitsForRuntimeAndStartsOnceReady() {
        val env = FakeEnv()
        env.runtimeReady = false
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        assertTrue(env.events.isEmpty())

        env.runtimeReady = true
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        assertEquals(
            listOf(
                "stop",
                "serving:null",
                "markStarting",
                "start:model-a",
                "serving:model-a",
                "running",
            ),
            env.events,
        )
    }

    @Test
    fun blockedModelMoveReportsModelScopedErrorAndDoesNotStart() {
        val env = FakeEnv()
        env.markStartingResult = false
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        assertEquals(
            listOf(
                "stop",
                "serving:null",
                "markStarting",
                "error:model storage moving:model-a",
            ),
            env.events,
        )
        assertEquals(
            listOf<Pair<String, String?>>("model storage moving" to "model-a"),
            env.errors,
        )
        assertFalse(env.processAlive)
    }

    @Test
    fun failedStartClearsServingAndReportsModelScopedError() {
        val env = FakeEnv()
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        env.events.clear()
        env.startResult = false

        env.controller.requestStart(env.modelConfig, forceRestart = true)
        assertEquals(
            listOf(
                "stop",
                "serving:null",
                "markStarting",
                "start:model-a",
                "serving:null",
                "error:Backend start failed:model-a",
            ),
            env.events,
        )
        assertEquals(
            listOf<Pair<String, String?>>("Backend start failed" to "model-a"),
            env.errors,
        )
        assertFalse(env.processAlive)
    }

    @Test
    fun graceStopDelaysThenStopsProcessAndFinishesService() {
        val env = FakeEnv()
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        env.events.clear()

        env.controller.requestStop(41)
        assertEquals(listOf(1500L), env.scheduler.delays)
        assertEquals(1, env.scheduler.handles.size)
        assertFalse(env.scheduler.handles.single().cancelled)
        assertTrue(env.events.isEmpty())

        env.scheduler.runLast()
        assertEquals(
            listOf("stop", "serving:null", "stopSelf:41", "stopForeground"),
            env.events,
        )
        assertFalse(env.processAlive)
    }

    @Test
    fun reentryCancelsPendingGraceAndRaceGuardSkipsStop() {
        val env = FakeEnv()
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        env.events.clear()

        env.controller.requestStop(1)
        val firstHandle = env.scheduler.handles.single()
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        assertTrue(firstHandle.cancelled)
        assertEquals(listOf("serving:model-a", "running"), env.events)

        env.events.clear()
        env.controller.requestStop(2)
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        assertEquals(listOf("serving:model-a", "running"), env.events)
        env.scheduler.runLast()
        assertEquals(listOf("serving:model-a", "running"), env.events)
        assertTrue(env.processAlive)
    }

    @Test
    fun graceStopKeepsServiceAliveInHostModeOrWhenStopSelfRefused() {
        val env = FakeEnv()
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        env.events.clear()
        env.hostModeRunning = true

        env.controller.requestStop(7)
        env.scheduler.runLast()
        assertEquals(listOf("stop", "serving:null"), env.events)

        env.hostModeRunning = false
        env.stopSelfResultAccepted = false
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        env.events.clear()
        env.controller.requestStop(8)
        env.scheduler.runLast()
        assertEquals(listOf("stop", "serving:null", "stopSelf:8"), env.events)
    }

    @Test
    fun timeoutClearsDesiredCancelsGraceAndStopsProcess() {
        val env = FakeEnv()
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        env.events.clear()
        env.controller.requestStop(5)
        val handle = env.scheduler.handles.single()

        env.controller.teardownAfterTimeout()
        assertTrue(handle.cancelled)
        assertEquals(listOf("stop", "serving:null"), env.events)
        assertTrue(env.errorLogs.isEmpty())
        assertFalse(env.processAlive)

        val failingEnv = FakeEnv()
        failingEnv.controller.requestStart(failingEnv.modelConfig, forceRestart = false)
        failingEnv.stopFailure = IllegalStateException("boom")
        failingEnv.controller.teardownAfterTimeout()
        assertEquals(1, failingEnv.errorLogs.size)
        assertEquals("stopBackend on timeout failed", failingEnv.errorLogs.single().first)
        assertTrue(failingEnv.errorLogs.single().second is IllegalStateException)
    }

    @Test
    fun shutdownCancelsPendingGraceAndStopsServingProcess() {
        val env = FakeEnv()
        env.controller.requestStart(env.modelConfig, forceRestart = false)
        env.events.clear()
        env.controller.requestStop(9)
        val handle = env.scheduler.handles.single()

        env.controller.shutdown()
        assertTrue(handle.cancelled)
        assertEquals(listOf("stop", "serving:null"), env.events)
        assertEquals(1, env.scheduler.tasks.size)
    }
}
