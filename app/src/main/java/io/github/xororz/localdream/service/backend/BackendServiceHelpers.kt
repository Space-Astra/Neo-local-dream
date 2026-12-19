package io.github.xororz.localdream.service.backend

import java.io.File
import java.util.concurrent.TimeUnit

internal data class BackendStartPrefs(
    val useImg2img: Boolean,
    val sdxlLowRam: Boolean,
    val animaLowRam: Boolean,
    val animaSeqDit: Boolean,
)

internal sealed class BackendProcessStopOutcome {
    data object NoProcess : BackendProcessStopOutcome()
    data class Stopped(val exitCode: Int) : BackendProcessStopOutcome()
    data class Failed(val error: Exception) : BackendProcessStopOutcome()
}

internal object BackendServiceHelpers {
    private const val PREF_USE_IMG2IMG = "use_img2img"
    private const val PREF_SDXL_LOW_RAM = "sdxl_lowram"
    private const val PREF_ANIMA_LOW_RAM = "anima_lowram"
    private const val PREF_ANIMA_SEQ_DIT = "anima_seq_dit"
    private const val STOP_WAIT_SECONDS = 5L

    fun readStartPrefs(getBoolean: (key: String, defaultValue: Boolean) -> Boolean): BackendStartPrefs = BackendStartPrefs(
        useImg2img = getBoolean(PREF_USE_IMG2IMG, true),
        sdxlLowRam = getBoolean(PREF_SDXL_LOW_RAM, true),
        animaLowRam = getBoolean(PREF_ANIMA_LOW_RAM, true),
        animaSeqDit = getBoolean(PREF_ANIMA_SEQ_DIT, false),
    )

    fun buildStartRequest(
        config: BackendConfig,
        executablePath: String,
        runtimeDir: File,
        modelsDir: File,
        filesDir: File,
        filterFlavor: Boolean,
        ditEngineDir: File?,
        ditEngineInstalled: Boolean,
        prefs: BackendStartPrefs,
        useConvRotWeights: () -> Boolean,
        mali: () -> MaliPathResult,
    ): BackendStartRequest = BackendStartRequest(
        executablePath = executablePath,
        runtimeDir = runtimeDir,
        modelsDir = modelsDir,
        filesDir = filesDir,
        backendType = config.backendType,
        width = config.width,
        height = config.height,
        // Part of the config (captured at command time in parseConfig) so
        // reconcile() restarts the process when the bind address
        // requirement changes instead of reusing a mismatched one.
        listenOnAll = config.listenOnAll,
        useImg2img = prefs.useImg2img,
        filterFlavor = filterFlavor,
        ditEngineDir = ditEngineDir,
        ditEngineInstalled = ditEngineInstalled,
        // SDXL and Anima keep separate UI toggles so each can opt in independently.
        useConvRotWeights = ditEngineDir != null &&
            ditEngineInstalled &&
            useConvRotWeights(),
        sdxlLowRam = prefs.sdxlLowRam,
        animaLowRam = prefs.animaLowRam,
        animaSeqDit = prefs.animaSeqDit,
        mali = mali(),
    )

    fun logLaunchPlan(
        plan: BackendStartPlan.Launch,
        runtimeDir: File,
        serviceTag: String,
        log: (level: BackendPlanLogLevel, tag: String, message: String) -> Unit,
    ) {
        plan.logs.forEach { entry ->
            log(entry.level, entry.tag, entry.message)
        }
        log(BackendPlanLogLevel.DEBUG, serviceTag, "COMMAND: ${plan.command.joinToString(" ")}")
        log(BackendPlanLogLevel.DEBUG, serviceTag, "DIR: $runtimeDir")
        log(BackendPlanLogLevel.DEBUG, serviceTag, "LD_LIBRARY_PATH=${plan.environment["LD_LIBRARY_PATH"]}")
        log(BackendPlanLogLevel.DEBUG, serviceTag, "DSP_LIBRARY_PATH=${plan.environment["DSP_LIBRARY_PATH"]}")
    }

    fun stopProcess(process: Process?): BackendProcessStopOutcome {
        val proc = process ?: return BackendProcessStopOutcome.NoProcess
        return try {
            proc.destroy()
            if (!proc.waitFor(STOP_WAIT_SECONDS, TimeUnit.SECONDS)) {
                proc.destroyForcibly()
            }
            BackendProcessStopOutcome.Stopped(proc.exitValue())
        } catch (e: Exception) {
            BackendProcessStopOutcome.Failed(e)
        }
    }
}
