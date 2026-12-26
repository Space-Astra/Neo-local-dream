package io.github.xororz.localdream.service.backend

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BackendStartPlannerTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun baseRequest(
        runtimeDir: File = tempFolder.newFolder(),
        modelsDir: File = tempFolder.newFolder(),
        filesDir: File = tempFolder.newFolder(),
        backendType: String = "sd15npu",
        width: Int = 512,
        height: Int = 512,
        listenOnAll: Boolean = false,
        useImg2img: Boolean = true,
        filterFlavor: Boolean = false,
        ditEngineDir: File? = null,
        ditEngineInstalled: Boolean = true,
        useConvRotWeights: Boolean = false,
        sdxlLowRam: Boolean = true,
        animaLowRam: Boolean = true,
        animaSeqDit: Boolean = false,
        mali: MaliPathResult = MaliPathResult.Absent,
    ): BackendStartRequest = BackendStartRequest(
        executablePath = File(tempFolder.root, "libstable_diffusion_core.so").absolutePath,
        runtimeDir = runtimeDir,
        modelsDir = modelsDir,
        filesDir = filesDir,
        backendType = backendType,
        width = width,
        height = height,
        listenOnAll = listenOnAll,
        useImg2img = useImg2img,
        filterFlavor = filterFlavor,
        ditEngineDir = ditEngineDir,
        ditEngineInstalled = ditEngineInstalled,
        useConvRotWeights = useConvRotWeights,
        sdxlLowRam = sdxlLowRam,
        animaLowRam = animaLowRam,
        animaSeqDit = animaSeqDit,
        mali = mali,
    )

    private fun launch(request: BackendStartRequest): BackendStartPlan.Launch = BackendStartPlanner.plan(request) as BackendStartPlan.Launch

    @Test
    fun upscalerCommandUsesUpscalerModeAndSkipsModelFlags() {
        val request = baseRequest(
            backendType = "upscaler",
            useImg2img = false,
            filterFlavor = true,
            listenOnAll = true,
        )
        val plan = launch(request)
        assertEquals(
            listOf(
                request.executablePath,
                "--upscaler_mode",
                "--lib_dir",
                request.runtimeDir.absolutePath,
                "--port",
                "8081",
                "--listen_all",
            ),
            plan.command,
        )
        assertEquals(
            listOf(
                request.runtimeDir.absolutePath,
                "/system/lib64",
                "/vendor/lib64",
                "/vendor/lib64/egl",
            ).joinToString(":"),
            plan.environment["LD_LIBRARY_PATH"],
        )
        assertEquals(request.runtimeDir.absolutePath, plan.environment["DSP_LIBRARY_PATH"])
        assertNull(plan.environment["ADSP_LIBRARY_PATH"])
    }

    @Test
    fun standardCommandAppendsRuntimeFlagsImg2ImgAndSafetyChecker() {
        val request = baseRequest(
            backendType = "sd15npu",
            useImg2img = false,
            filterFlavor = true,
            listenOnAll = true,
        )
        val plan = launch(request)
        assertEquals(
            listOf(
                request.executablePath,
                "--type",
                "sd15npu",
                "--model_dir",
                request.modelsDir.absolutePath,
                "--port",
                "8081",
                "--lib_dir",
                request.runtimeDir.absolutePath,
                "--no_img2img",
                "--safety_checker",
                File(request.filesDir, "safety_checker.mnn").absolutePath,
                "--listen_all",
            ),
            plan.command,
        )
    }

    @Test
    fun cpuAndMnnBackendsSkipQnnLibDirWhileSdxlStillGetsIt() {
        listOf("sd15cpu", "sdxlmnn").forEach { backendType ->
            val plan = launch(baseRequest(backendType = backendType))
            assertFalse(backendType, plan.command.contains("--lib_dir"))
        }
        val sdxl = launch(baseRequest(backendType = "sdxl"))
        assertTrue(sdxl.command.containsAll(listOf("--lib_dir", "--lowram")))
    }

    @Test
    fun lowRamFlagsRespectPerModelPreferences() {
        val sdxlOff = launch(baseRequest(backendType = "sdxl", sdxlLowRam = false))
        assertFalse(sdxlOff.command.contains("--lowram"))

        val sdxlmnn = launch(baseRequest(backendType = "sdxlmnn", sdxlLowRam = true))
        assertTrue(sdxlmnn.command.contains("--lowram"))

        val animaSeq = launch(
            baseRequest(
                backendType = "anima",
                animaLowRam = true,
                animaSeqDit = true,
            ),
        )
        assertTrue(animaSeq.command.contains("--lowram"))
        assertTrue(animaSeq.command.contains("--anima_seq_dit"))

        val animaPlain = launch(
            baseRequest(
                backendType = "anima",
                animaLowRam = false,
                animaSeqDit = true,
            ),
        )
        assertFalse(animaPlain.command.contains("--lowram"))
        assertFalse(animaPlain.command.contains("--anima_seq_dit"))
    }

    @Test
    fun sd15PatchPrefersSquarePatchThenFallsBackToRectangularVariant() {
        val modelsDir = tempFolder.newFolder()
        File(modelsDir, "768.patch").writeText("square")
        File(modelsDir, "768x768.patch").writeText("generic")
        val plan = launch(baseRequest(modelsDir = modelsDir, width = 768, height = 768))
        val idx = plan.command.indexOf("--patch")
        assertTrue(idx >= 0)
        assertEquals(File(modelsDir, "768.patch").absolutePath, plan.command[idx + 1])
        assertTrue(
            plan.logs.any {
                it.level == BackendPlanLogLevel.INFO && it.message == "Using patch file: 768.patch"
            },
        )

        val fallbackModels = tempFolder.newFolder()
        File(fallbackModels, "768x768.patch").writeText("generic")
        val fallbackPlan = launch(
            baseRequest(modelsDir = fallbackModels, width = 768, height = 768),
        )
        val fallbackIdx = fallbackPlan.command.indexOf("--patch")
        assertTrue(fallbackIdx >= 0)
        assertEquals(File(fallbackModels, "768x768.patch").absolutePath, fallbackPlan.command[fallbackIdx + 1])

        val rectModels = tempFolder.newFolder()
        File(rectModels, "768x1024.patch").writeText("rect")
        val rectPlan = launch(baseRequest(modelsDir = rectModels, width = 768, height = 1024))
        val rectIdx = rectPlan.command.indexOf("--patch")
        assertEquals(File(rectModels, "768x1024.patch").absolutePath, rectPlan.command[rectIdx + 1])
    }

    @Test
    fun missingSd15PatchLogsWarningAndOmitsFlag() {
        val modelsDir = tempFolder.newFolder()
        val plan = launch(baseRequest(modelsDir = modelsDir, width = 768, height = 1024))
        assertFalse(plan.command.contains("--patch"))
        val warning = plan.logs.single { it.level == BackendPlanLogLevel.WARN && it.tag == "BackendService" }
        assertTrue(warning.message.contains("falling back to 512×512"))
        assertTrue(warning.message.contains(File(modelsDir, "768x1024.patch").absolutePath))
    }

    @Test
    fun defaultSd15ResolutionSkipsPatchLookup() {
        val plan = launch(baseRequest(width = 512, height = 512))
        assertFalse(plan.command.contains("--patch"))
        assertTrue(plan.logs.isEmpty())
    }

    @Test
    fun vPredMarkerAddsFlagOnlyWhenPresent() {
        val modelsDir = tempFolder.newFolder()
        assertFalse(launch(baseRequest(modelsDir = modelsDir)).command.contains("--use_v_pred"))
        File(modelsDir, "V_PRED").writeText("")
        assertTrue(launch(baseRequest(modelsDir = modelsDir)).command.contains("--use_v_pred"))
    }

    @Test
    fun ditBackendUsesEngineDirConvRotAndAdspPaths() {
        val modelsDir = tempFolder.newFolder()
        File(modelsDir, "dit-convrot.safetensors").writeText("weights")
        val ditDir = tempFolder.newFolder("dit-engine")
        val request = baseRequest(
            backendType = "zimage",
            modelsDir = modelsDir,
            ditEngineDir = ditDir,
            ditEngineInstalled = true,
            useConvRotWeights = true,
            mali = MaliPathResult.Resolved("sm8750"),
        )
        val plan = launch(request)
        assertEquals(request.executablePath, plan.command.first())
        assertEquals("--type", plan.command[1])
        assertEquals("zimage", plan.command[2])
        assertEquals(1, plan.command.count { it == "--lib_dir" })
        val libDirIdx = plan.command.indexOf("--lib_dir")
        assertEquals(ditDir.absolutePath, plan.command[libDirIdx + 1])
        assertTrue(plan.command.contains("--dit_convrot"))
        val qnnIdx = plan.command.indexOf("--qnn_lib_dir")
        assertEquals(request.runtimeDir.absolutePath, plan.command[qnnIdx + 1])
        val expectedDsp = listOf(
            request.runtimeDir.absolutePath,
            "/vendor/lib/rfsa/adsp",
            "/vendor/dsp/cdsp",
            "/dsp",
        ).joinToString(";")
        assertEquals(expectedDsp, plan.environment["ADSP_LIBRARY_PATH"])
        assertEquals(expectedDsp, plan.environment["DSP_LIBRARY_PATH"])
        assertEquals("1", plan.environment["LOCALDREAM_FAST_KERNELS"])
        val ldLibraryPath = plan.environment.getValue("LD_LIBRARY_PATH")
        assertTrue(ldLibraryPath.contains("/vendor/lib64/sm8750"))
        assertTrue(ldLibraryPath.contains("/vendor/lib64/egl/sm8750"))
        assertTrue(
            plan.logs.any {
                it.level == BackendPlanLogLevel.DEBUG &&
                    it.tag == "LibPath" &&
                    it.message == "Added SoC path: /vendor/lib64/sm8750"
            },
        )
        assertTrue(plan.logs.any { it.message == "DiT engine: ADSP_LIBRARY_PATH=$expectedDsp" })
        assertFalse(plan.command.contains("--no_img2img"))
        assertFalse(plan.command.contains("--safety_checker"))
    }

    @Test
    fun ditConvRotFlagRequiresBothDeviceCapabilityAndWeightsFile() {
        val modelsDir = tempFolder.newFolder()
        val ditDir = tempFolder.newFolder("dit-engine")
        val missingWeights = launch(
            baseRequest(
                backendType = "klein",
                modelsDir = modelsDir,
                ditEngineDir = ditDir,
                useConvRotWeights = true,
            ),
        )
        assertFalse(missingWeights.command.contains("--dit_convrot"))

        File(modelsDir, "dit-convrot.safetensors").writeText("weights")
        val unsupportedDevice = launch(
            baseRequest(
                backendType = "klein",
                modelsDir = modelsDir,
                ditEngineDir = ditDir,
                useConvRotWeights = false,
            ),
        )
        assertFalse(unsupportedDevice.command.contains("--dit_convrot"))
    }

    @Test
    fun missingDitEngineReturnsFailureBeforeLaunchPlan() {
        val ditDir = tempFolder.newFolder("dit-engine")
        val request = baseRequest(
            backendType = "qwen21",
            ditEngineDir = ditDir,
            ditEngineInstalled = false,
        )
        val plan = BackendStartPlanner.plan(request)
        assertTrue(plan is BackendStartPlan.DitEngineMissing)
        assertEquals(ditDir, (plan as BackendStartPlan.DitEngineMissing).ditEngineDir)
    }

    @Test
    fun maliFailureOnlyLogsWarningAndKeepsDefaultLibraryPaths() {
        val request = baseRequest(mali = MaliPathResult.Failed("boom"))
        val plan = launch(request)
        assertEquals(
            listOf(
                request.runtimeDir.absolutePath,
                "/system/lib64",
                "/vendor/lib64",
                "/vendor/lib64/egl",
            ).joinToString(":"),
            plan.environment["LD_LIBRARY_PATH"],
        )
        val warning = plan.logs.single { it.tag == "LibPath" }
        assertEquals(BackendPlanLogLevel.WARN, warning.level)
        assertEquals("Failed to resolve Mali paths: boom", warning.message)
    }

    @Test
    fun maliPathResolverReportsAbsentForMissingSymlink() {
        val missing = File(tempFolder.root, "no-such-mali-symlink")
        assertEquals(MaliPathResult.Absent, MaliPathResolver.resolve(missing))
    }
}
