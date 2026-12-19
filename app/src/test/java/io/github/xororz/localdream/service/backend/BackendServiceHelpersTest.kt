package io.github.xororz.localdream.service.backend

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendServiceHelpersTest {
    private class FakeProcess(
        private val exitCode: Int = 0,
        private val waitResult: Boolean = true,
        private val waitFailure: Exception? = null,
        private val destroyFailure: Exception? = null,
    ) : Process() {
        var destroyCalls = 0
        var forceCalls = 0
        var waitTimeout: Pair<Long, TimeUnit>? = null

        override fun getOutputStream(): OutputStream = ByteArrayOutputStream()

        override fun getInputStream(): InputStream = ByteArrayInputStream(ByteArray(0))

        override fun getErrorStream(): InputStream = ByteArrayInputStream(ByteArray(0))

        override fun waitFor(): Int = exitCode

        override fun waitFor(timeout: Long, unit: TimeUnit): Boolean {
            waitTimeout = timeout to unit
            waitFailure?.let { throw it }
            return waitResult
        }

        override fun exitValue(): Int = exitCode

        override fun destroy() {
            destroyCalls += 1
            destroyFailure?.let { throw it }
        }

        override fun destroyForcibly(): Process {
            forceCalls += 1
            return this
        }
    }

    @Test
    fun readStartPrefsUsesExpectedKeysAndDefaults() {
        val requested = mutableListOf<Pair<String, Boolean>>()
        val values = mapOf(
            "use_img2img" to false,
            "sdxl_lowram" to false,
            "anima_lowram" to false,
            "anima_seq_dit" to true,
        )
        val prefs = BackendServiceHelpers.readStartPrefs { key, default ->
            requested += key to default
            values[key] ?: default
        }
        assertEquals(
            listOf(
                "use_img2img" to true,
                "sdxl_lowram" to true,
                "anima_lowram" to true,
                "anima_seq_dit" to false,
            ),
            requested,
        )
        assertEquals(
            BackendStartPrefs(
                useImg2img = false,
                sdxlLowRam = false,
                animaLowRam = false,
                animaSeqDit = true,
            ),
            prefs,
        )

        val defaultReads = mutableListOf<Pair<String, Boolean>>()
        val defaults = BackendServiceHelpers.readStartPrefs { key, default ->
            defaultReads += key to default
            default
        }
        assertEquals(requested, defaultReads)
        assertEquals(
            BackendStartPrefs(
                useImg2img = true,
                sdxlLowRam = true,
                animaLowRam = true,
                animaSeqDit = false,
            ),
            defaults,
        )
    }

    @Test
    fun buildStartRequestMapsConfigPrefsAndOptionalCallbacks() {
        val runtimeDir = File("runtime")
        val modelsDir = File("models")
        val filesDir = File("files")
        val engineDir = File("engine")
        var convRotCalls = 0
        var maliCalls = 0
        val config = BackendConfig(
            modelId = "zimage",
            backendType = "zimage",
            width = 1024,
            height = 1472,
            listenOnAll = true,
        )
        val prefs = BackendStartPrefs(
            useImg2img = false,
            sdxlLowRam = false,
            animaLowRam = true,
            animaSeqDit = true,
        )
        val request = BackendServiceHelpers.buildStartRequest(
            config = config,
            executablePath = "bin/libstable_diffusion_core.so",
            runtimeDir = runtimeDir,
            modelsDir = modelsDir,
            filesDir = filesDir,
            filterFlavor = true,
            ditEngineDir = engineDir,
            ditEngineInstalled = true,
            prefs = prefs,
            useConvRotWeights = {
                convRotCalls += 1
                true
            },
            mali = {
                maliCalls += 1
                MaliPathResult.Resolved("soc")
            },
        )
        assertEquals("bin/libstable_diffusion_core.so", request.executablePath)
        assertEquals(runtimeDir, request.runtimeDir)
        assertEquals(modelsDir, request.modelsDir)
        assertEquals(filesDir, request.filesDir)
        assertEquals("zimage", request.backendType)
        assertEquals(1024, request.width)
        assertEquals(1472, request.height)
        assertTrue(request.listenOnAll)
        assertFalse(request.useImg2img)
        assertTrue(request.filterFlavor)
        assertEquals(engineDir, request.ditEngineDir)
        assertTrue(request.ditEngineInstalled)
        assertTrue(request.useConvRotWeights)
        assertFalse(request.sdxlLowRam)
        assertTrue(request.animaLowRam)
        assertTrue(request.animaSeqDit)
        assertEquals(MaliPathResult.Resolved("soc"), request.mali)
        assertEquals(1, convRotCalls)
        assertEquals(1, maliCalls)
    }

    @Test
    fun convRotWeightsOnlyResolvedWhenDitEngineIsPresentAndInstalled() {
        val prefs = BackendStartPrefs(
            useImg2img = true,
            sdxlLowRam = true,
            animaLowRam = true,
            animaSeqDit = false,
        )
        fun build(ditEngineDir: File?, installed: Boolean, calls: IntArray): BackendStartRequest = BackendServiceHelpers.buildStartRequest(
            config = BackendConfig("m", "sd15npu", 512, 512, false),
            executablePath = "bin",
            runtimeDir = File("runtime"),
            modelsDir = File("models"),
            filesDir = File("files"),
            filterFlavor = false,
            ditEngineDir = ditEngineDir,
            ditEngineInstalled = installed,
            prefs = prefs,
            useConvRotWeights = {
                calls[0] += 1
                true
            },
            mali = { MaliPathResult.Absent },
        )

        val calls = intArrayOf(0)
        assertFalse(build(null, true, calls).useConvRotWeights)
        assertEquals(0, calls[0])
        assertFalse(build(File("engine"), false, calls).useConvRotWeights)
        assertEquals(0, calls[0])
        assertTrue(build(File("engine"), true, calls).useConvRotWeights)
        assertEquals(1, calls[0])
    }

    @Test
    fun logLaunchPlanForwardsPlannerLogsAndEnvironmentDetails() {
        val runtimeDir = File("runtime")
        val plan = BackendStartPlan.Launch(
            command = listOf("exe", "--port", "8081"),
            environment = mapOf(
                "LD_LIBRARY_PATH" to "/lib/a:/lib/b",
                "DSP_LIBRARY_PATH" to "/dsp/a;/dsp/b",
            ),
            logs = listOf(
                BackendPlanLog(BackendPlanLogLevel.DEBUG, "LibPath", "debug detail"),
                BackendPlanLog(BackendPlanLogLevel.INFO, "BackendService", "info detail"),
                BackendPlanLog(BackendPlanLogLevel.WARN, "BackendService", "warn detail"),
            ),
        )
        val recorded = mutableListOf<Triple<BackendPlanLogLevel, String, String>>()
        BackendServiceHelpers.logLaunchPlan(plan, runtimeDir, "BackendService") { level, tag, message ->
            recorded += Triple(level, tag, message)
        }
        assertEquals(
            listOf(
                Triple(BackendPlanLogLevel.DEBUG, "LibPath", "debug detail"),
                Triple(BackendPlanLogLevel.INFO, "BackendService", "info detail"),
                Triple(BackendPlanLogLevel.WARN, "BackendService", "warn detail"),
                Triple(BackendPlanLogLevel.DEBUG, "BackendService", "COMMAND: exe --port 8081"),
                Triple(BackendPlanLogLevel.DEBUG, "BackendService", "DIR: $runtimeDir"),
                Triple(BackendPlanLogLevel.DEBUG, "BackendService", "LD_LIBRARY_PATH=/lib/a:/lib/b"),
                Triple(BackendPlanLogLevel.DEBUG, "BackendService", "DSP_LIBRARY_PATH=/dsp/a;/dsp/b"),
            ),
            recorded,
        )
    }

    @Test
    fun stopProcessHandlesMissingNormalForcedAndFailedStops() {
        assertEquals(BackendProcessStopOutcome.NoProcess, BackendServiceHelpers.stopProcess(null))

        val normal = FakeProcess(exitCode = 17, waitResult = true)
        assertEquals(BackendProcessStopOutcome.Stopped(17), BackendServiceHelpers.stopProcess(normal))
        assertEquals(1, normal.destroyCalls)
        assertEquals(0, normal.forceCalls)
        assertEquals(5L to TimeUnit.SECONDS, normal.waitTimeout)

        val forced = FakeProcess(exitCode = 23, waitResult = false)
        assertEquals(BackendProcessStopOutcome.Stopped(23), BackendServiceHelpers.stopProcess(forced))
        assertEquals(1, forced.destroyCalls)
        assertEquals(1, forced.forceCalls)
        assertEquals(5L to TimeUnit.SECONDS, forced.waitTimeout)

        val destroyFailed = FakeProcess(destroyFailure = IllegalStateException("destroy failed"))
        val failed = BackendServiceHelpers.stopProcess(destroyFailed)
        assertTrue(failed is BackendProcessStopOutcome.Failed)
        assertTrue((failed as BackendProcessStopOutcome.Failed).error is IllegalStateException)
        assertEquals("destroy failed", failed.error.message)
        assertNull(destroyFailed.waitTimeout)
        assertEquals(0, destroyFailed.forceCalls)

        val waitFailed = FakeProcess(waitFailure = InterruptedException("interrupted"))
        val interrupted = BackendServiceHelpers.stopProcess(waitFailed)
        assertTrue(interrupted is BackendProcessStopOutcome.Failed)
        assertTrue((interrupted as BackendProcessStopOutcome.Failed).error is InterruptedException)
        assertEquals(0, waitFailed.forceCalls)
    }
}
