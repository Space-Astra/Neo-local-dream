package io.github.xororz.localdream.service.backend

import io.github.xororz.localdream.data.DitEngine
import java.io.File

internal enum class BackendPlanLogLevel { DEBUG, INFO, WARN }

internal data class BackendPlanLog(
    val level: BackendPlanLogLevel,
    val tag: String,
    val message: String,
)

internal sealed class MaliPathResult {
    data object Absent : MaliPathResult()
    data class Resolved(val soc: String) : MaliPathResult()
    data class Failed(val message: String?) : MaliPathResult()
}

internal object MaliPathResolver {
    const val DEFAULT_SYMLINK_PATH = "/system/vendor/lib64/egl/libGLES_mali.so"

    fun resolve(linkFile: File = File(DEFAULT_SYMLINK_PATH)): MaliPathResult = try {
        if (!linkFile.exists()) {
            MaliPathResult.Absent
        } else {
            val realPath = linkFile.canonicalPath
            val parts = realPath.split("/")
            val soc = parts.getOrNull(parts.size - 2)
            if (soc != null) MaliPathResult.Resolved(soc) else MaliPathResult.Absent
        }
    } catch (e: Exception) {
        MaliPathResult.Failed(e.message)
    }
}

internal data class BackendStartRequest(
    val executablePath: String,
    val runtimeDir: File,
    val modelsDir: File,
    val filesDir: File,
    val backendType: String,
    val width: Int,
    val height: Int,
    val listenOnAll: Boolean,
    val useImg2img: Boolean,
    val filterFlavor: Boolean,
    val ditEngineDir: File?,
    val ditEngineInstalled: Boolean,
    val useConvRotWeights: Boolean,
    val sdxlLowRam: Boolean,
    val animaLowRam: Boolean,
    val animaSeqDit: Boolean,
    val mali: MaliPathResult,
)

internal sealed class BackendStartPlan {
    data class Launch(
        val command: List<String>,
        val environment: Map<String, String>,
        val logs: List<BackendPlanLog>,
    ) : BackendStartPlan()

    data class DitEngineMissing(val ditEngineDir: File) : BackendStartPlan()
}

internal object BackendStartPlanner {
    private const val TAG = "BackendService"
    private const val MALI_LOG_TAG = "LibPath"
    private const val DEFAULT_PORT = "8081"
    private const val SAFETY_CHECKER_FILE = "safety_checker.mnn"

    fun plan(request: BackendStartRequest): BackendStartPlan {
        if (request.ditEngineDir != null && !request.ditEngineInstalled) {
            return BackendStartPlan.DitEngineMissing(request.ditEngineDir)
        }
        val logs = mutableListOf<BackendPlanLog>()
        val command = buildBaseCommand(request)
        val ditEngineDir = request.ditEngineDir
        if (ditEngineDir != null) {
            command += listOf("--lib_dir", ditEngineDir.absolutePath)
            // DiT types load libdit_engine.so and its FastRPC skel from the
            // native library directory they ship in, not the QNN runtime dir.
            if (request.useConvRotWeights && File(request.modelsDir, DitEngine.CONVROT_DIT).isFile) {
                command += "--dit_convrot"
            }
            // The DiT engine lives in nativeLibraryDir, while the shared
            // /upscale endpoint needs the extracted QNN runtime. Keep the
            // two paths explicit so generation and upscaling can coexist
            // in the same backend process.
            command += listOf("--qnn_lib_dir", request.runtimeDir.absolutePath)
        } else if (request.backendType != "sd15cpu" &&
            request.backendType != "sdxlmnn" &&
            request.backendType != BackendConfigRules.UPSCALER_BACKEND_TYPE
        ) {
            command += listOf("--lib_dir", request.runtimeDir.absolutePath)
        }
        if (!request.useImg2img && request.backendType != BackendConfigRules.UPSCALER_BACKEND_TYPE) {
            command += "--no_img2img"
        }
        appendSd15PatchArgs(request, command, logs)
        if (File(request.modelsDir, "V_PRED").exists()) {
            command += "--use_v_pred"
        }
        // The upscaler-mode process takes no safety-checker flag (same as
        // the standalone upscale screen's own invocation).
        if (request.filterFlavor && request.backendType != BackendConfigRules.UPSCALER_BACKEND_TYPE) {
            command += listOf(
                "--safety_checker",
                File(request.filesDir, SAFETY_CHECKER_FILE).absolutePath,
            )
        }
        appendLowRamArgs(request, command)
        if (request.listenOnAll) {
            command += "--listen_all"
        }
        return BackendStartPlan.Launch(
            command = command,
            environment = buildEnvironment(request, logs),
            logs = logs,
        )
    }

    private fun buildBaseCommand(request: BackendStartRequest): MutableList<String> = if (request.backendType == BackendConfigRules.UPSCALER_BACKEND_TYPE) {
        // Same invocation as the standalone upscale screen's private
        // process; run through this service so host mode gets the
        // usual reconcile/stop-grace lifecycle and --listen_all.
        mutableListOf(
            request.executablePath,
            "--upscaler_mode",
            "--lib_dir",
            request.runtimeDir.absolutePath,
            "--port",
            DEFAULT_PORT,
        )
    } else {
        mutableListOf(
            request.executablePath,
            "--type",
            request.backendType,
            "--model_dir",
            request.modelsDir.absolutePath,
            "--port",
            DEFAULT_PORT,
        )
    }

    private fun appendSd15PatchArgs(
        request: BackendStartRequest,
        command: MutableList<String>,
        logs: MutableList<BackendPlanLog>,
    ) {
        if (request.backendType != "sd15npu" || (request.width == 512 && request.height == 512)) {
            return
        }
        val patchFile = resolveSd15PatchFile(request.modelsDir, request.width, request.height)
        if (patchFile.exists()) {
            command += listOf("--patch", patchFile.absolutePath)
            logs += BackendPlanLog(BackendPlanLogLevel.INFO, TAG, "Using patch file: ${patchFile.name}")
        } else {
            logs += BackendPlanLog(
                BackendPlanLogLevel.WARN,
                TAG,
                "Patch file not found: ${patchFile.absolutePath}, falling back to 512×512",
            )
        }
    }

    internal fun resolveSd15PatchFile(modelsDir: File, width: Int, height: Int): File = if (width == height) {
        val squarePatch = File(modelsDir, "$width.patch")
        if (squarePatch.exists()) {
            squarePatch
        } else {
            File(modelsDir, "${width}x$height.patch")
        }
    } else {
        File(modelsDir, "${width}x$height.patch")
    }

    private fun appendLowRamArgs(request: BackendStartRequest, command: MutableList<String>) {
        // SDXL and Anima are the large NPU formats that benefit from
        // per-stage load/release. They share the same backend --lowram flag
        // but keep separate UI toggles so each can opt in independently.
        if ((request.backendType == "sdxl" || request.backendType == "sdxlmnn") && request.sdxlLowRam) {
            command += "--lowram"
        }
        if (request.backendType == "anima" && request.animaLowRam) {
            command += "--lowram"
            // Aggressive variant: never hold both DiT halves resident at
            // once, so 12GB devices can run Anima low-RAM. Slower per step.
            if (request.animaSeqDit) {
                command += "--anima_seq_dit"
            }
        }
    }

    private fun buildEnvironment(
        request: BackendStartRequest,
        logs: MutableList<BackendPlanLog>,
    ): Map<String, String> {
        val systemLibPaths = mutableListOf(
            request.runtimeDir.absolutePath,
            "/system/lib64",
            "/vendor/lib64",
            "/vendor/lib64/egl",
        )
        when (val mali = request.mali) {
            is MaliPathResult.Resolved -> {
                val socPaths = listOf(
                    "/vendor/lib64/${mali.soc}",
                    "/vendor/lib64/egl/${mali.soc}",
                )
                socPaths.forEach { path ->
                    if (!systemLibPaths.contains(path)) {
                        systemLibPaths.add(path)
                        logs += BackendPlanLog(
                            BackendPlanLogLevel.DEBUG,
                            MALI_LOG_TAG,
                            "Added SoC path: $path",
                        )
                    }
                }
            }

            is MaliPathResult.Failed -> {
                logs += BackendPlanLog(
                    BackendPlanLogLevel.WARN,
                    MALI_LOG_TAG,
                    "Failed to resolve Mali paths: ${mali.message}",
                )
            }

            MaliPathResult.Absent -> Unit
        }
        val env = mutableMapOf<String, String>()
        env["LD_LIBRARY_PATH"] = systemLibPaths.joinToString(":")
        env["DSP_LIBRARY_PATH"] = request.runtimeDir.absolutePath
        if (request.ditEngineDir != null) {
            // ggml-hexagon asks FastRPC for its skel by bare name, so both
            // the runtime directory holding the skels and the platform
            // defaults have to be on the DSP search path; dropping the
            // defaults would leave the skel unable to resolve the libraries
            // it links against.
            val dspPath = listOf(
                request.runtimeDir.absolutePath,
                "/vendor/lib/rfsa/adsp",
                "/vendor/dsp/cdsp",
                "/dsp",
            ).joinToString(";")
            env["ADSP_LIBRARY_PATH"] = dspPath
            env["DSP_LIBRARY_PATH"] = dspPath
            // The engine detects the HTP version over FastRPC itself, so
            // GGML_HEXAGON_ARCH stays unset: pinning it here would have to
            // be revisited for every new part, and an override that
            // disagrees with the hardware loads the wrong skel.
            // The DiT-fix engine enables its fused fast kernels by default;
            // keep that explicit so a clean install matches the tested build.
            env["LOCALDREAM_FAST_KERNELS"] = "1"
            logs += BackendPlanLog(BackendPlanLogLevel.INFO, TAG, "DiT engine: ADSP_LIBRARY_PATH=$dspPath")
        }
        return env
    }
}
