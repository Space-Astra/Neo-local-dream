package io.github.xororz.localdream.service.backend

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendProcessMonitorTest {
    private class FakeProcess(
        private val exitCode: Int,
        private val output: String = "",
        private val readFailure: Exception? = null,
    ) : Process() {
        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()

        override fun getInputStream(): InputStream {
            readFailure?.let { throw it }
            return ByteArrayInputStream(output.toByteArray())
        }

        override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))

        override fun waitFor(): Int = exitCode

        override fun exitValue(): Int = exitCode

        override fun destroy() {}
    }

    @Test
    fun processRulesRequireActiveProcessAndNoIntentionalStop() {
        assertTrue(BackendProcessRules.isLiveCrash(stopping = false, isCurrentProcess = true))
        assertFalse(BackendProcessRules.isLiveCrash(stopping = true, isCurrentProcess = true))
        assertFalse(BackendProcessRules.isLiveCrash(stopping = false, isCurrentProcess = false))
        assertFalse(BackendProcessRules.isLiveCrash(stopping = true, isCurrentProcess = false))
        assertEquals("Backend process exited with code: 7", BackendProcessRules.exitMessage(7))
        assertEquals(
            "monitor error: read failed",
            BackendProcessRules.monitorErrorMessage(IllegalStateException("read failed")),
        )
    }

    @Test
    fun monitorLogsOutputAndReportsUnexpectedExit() {
        val infos = mutableListOf<String>()
        val errors = mutableListOf<Pair<String, Throwable>>()
        val stateErrors = mutableListOf<Pair<String, String?>>()
        val thread = BackendProcessMonitor(
            proc = FakeProcess(exitCode = 3, output = "line one\nline two\n"),
            isStopping = { false },
            isCurrentProcess = { true },
            servingModelId = { "model-a" },
            onStateError = { message, modelId -> stateErrors += message to modelId },
            logInfo = { infos += it },
            logError = { message, error -> errors += message to error },
        ).start()
        thread.join(5000L)
        assertFalse(thread.isAlive)
        assertTrue(thread.isDaemon)
        assertEquals(
            listOf(
                "Backend: line one",
                "Backend: line two",
                "Backend process exited with code: 3",
            ),
            infos,
        )
        assertEquals(listOf("Backend process exited with code: 3" to "model-a"), stateErrors)
        assertTrue(errors.isEmpty())
    }

    @Test
    fun monitorDoesNotReportIntentionalOrStaleExit() {
        val stoppedInfos = mutableListOf<String>()
        val stoppedErrors = mutableListOf<Pair<String, String?>>()
        val stoppedThread = BackendProcessMonitor(
            proc = FakeProcess(exitCode = 0),
            isStopping = { true },
            isCurrentProcess = { true },
            servingModelId = { "model-a" },
            onStateError = { message, modelId -> stoppedErrors += message to modelId },
            logInfo = { stoppedInfos += it },
            logError = { _, _ -> },
        ).start()
        stoppedThread.join(5000L)
        assertFalse(stoppedThread.isAlive)
        assertTrue(stoppedErrors.isEmpty())
        assertTrue(stoppedInfos.last().contains("intentional/stale, not reporting"))

        val staleErrors = mutableListOf<Pair<String, String?>>()
        val staleThread = BackendProcessMonitor(
            proc = FakeProcess(exitCode = 0),
            isStopping = { false },
            isCurrentProcess = { false },
            servingModelId = { "model-b" },
            onStateError = { message, modelId -> staleErrors += message to modelId },
            logInfo = {},
            logError = { _, _ -> },
        ).start()
        staleThread.join(5000L)
        assertFalse(staleThread.isAlive)
        assertTrue(staleErrors.isEmpty())
    }

    @Test
    fun monitorErrorReportsCrashOnlyForLiveProcess() {
        val infos = mutableListOf<String>()
        val errors = mutableListOf<Pair<String, Throwable>>()
        val stateErrors = mutableListOf<Pair<String, String?>>()
        val thread = BackendProcessMonitor(
            proc = FakeProcess(exitCode = 0, readFailure = IllegalStateException("read failed")),
            isStopping = { false },
            isCurrentProcess = { true },
            servingModelId = { "model-x" },
            onStateError = { message, modelId -> stateErrors += message to modelId },
            logInfo = { infos += it },
            logError = { message, error -> errors += message to error },
        ).start()
        thread.join(5000L)
        assertFalse(thread.isAlive)
        assertEquals(listOf("monitor error: read failed" to "model-x"), stateErrors)
        assertEquals(listOf("monitor error"), errors.map { it.first })
        assertTrue(errors.single().second is IllegalStateException)
        assertTrue(infos.isEmpty())

        val stoppedErrors = mutableListOf<Pair<String, String?>>()
        val stoppedThread = BackendProcessMonitor(
            proc = FakeProcess(exitCode = 0, readFailure = IllegalStateException("read failed")),
            isStopping = { true },
            isCurrentProcess = { true },
            servingModelId = { "model-x" },
            onStateError = { message, modelId -> stoppedErrors += message to modelId },
            logInfo = {},
            logError = { _, _ -> },
        ).start()
        stoppedThread.join(5000L)
        assertFalse(stoppedThread.isAlive)
        assertTrue(stoppedErrors.isEmpty())
    }
}
