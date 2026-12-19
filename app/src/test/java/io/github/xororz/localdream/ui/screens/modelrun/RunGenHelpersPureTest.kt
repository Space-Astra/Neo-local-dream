package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationDefaults
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunGenHelpersPureTest {
    private fun sampleParameters(
        prompt: String = "page prompt",
        negativePrompt: String = "page negative",
        steps: Float = 20.4f,
        cfg: Float = 7.5f,
        seed: String = "42",
        denoiseStrength: Float = 0.55f,
        useOpenCl: Boolean = true,
        batchCounts: Int = 3,
        scheduler: String = "euler",
        aspectRatio: String = "3:2",
        width: Int = 1024,
        height: Int = 768,
    ) = GenerationParameterState(
        prompt = prompt,
        negativePrompt = negativePrompt,
        steps = steps,
        cfg = cfg,
        seed = seed,
        denoiseStrength = denoiseStrength,
        useOpenCl = useOpenCl,
        batchCounts = batchCounts,
        scheduler = scheduler,
        aspectRatio = aspectRatio,
        width = width,
        height = height,
    )

    // --- UltraFix launch plan ----------------------------------------------

    @Test
    fun planUltrafixLaunch_qualityDenoiseOnUsesNeutralPromptAndBitmapDimensions() {
        val plan = planUltrafixLaunch(
            parameters = sampleParameters(width = 1024, height = 768),
            ultrafix = UltrafixParameterState(steps = 11.2f, denoiseSteps = 4, qualityDenoise = true),
            promptText = "box prompt",
            negativePromptText = "blurry",
            baseWidth = 1536,
            baseHeight = 1024,
            backendHost = "192.168.1.5:8081",
        )

        assertEquals(GenerationDefaults.ULTRAFIX_QUALITY_PROMPT, plan.prompt)
        assertEquals("blurry", plan.negativePrompt)
        assertEquals(11, plan.totalSteps)
        assertEquals(7.5f, plan.cfg, 0f)
        assertEquals("42", plan.seedText)
        assertEquals(1536, plan.width)
        assertEquals(1024, plan.height)
        assertEquals(1024, plan.tileSize)
        assertEquals((4 - 0.5f) / 11f, plan.denoiseStrength, 0.0001f)
        assertEquals(plan.denoiseStrength, plan.template.denoiseStrength, 0f)
        assertEquals(plan.denoiseStrength, plan.extras["denoise_strength"])
        assertEquals("euler", plan.scheduler)

        val expectedTemplate = buildUltrafixGenerationTemplate(
            steps = 11,
            cfg = 7.5f,
            prompt = GenerationDefaults.ULTRAFIX_QUALITY_PROMPT,
            negativePrompt = "blurry",
            width = 1536,
            height = 1024,
            denoiseStrength = plan.denoiseStrength,
            scheduler = "euler",
        )
        assertEquals(expectedTemplate, plan.template)
        assertFalse(plan.template.runOnCpu)
        assertFalse(plan.template.useOpenCL)

        val expectedExtras = buildUltrafixServiceExtras(
            prompt = GenerationDefaults.ULTRAFIX_QUALITY_PROMPT,
            negativePrompt = "blurry",
            steps = 11,
            cfg = 7.5f,
            seedText = "42",
            width = 1536,
            height = 1024,
            denoiseStrength = plan.denoiseStrength,
            scheduler = "euler",
            tileSize = 1024,
            backendHost = "192.168.1.5:8081",
        )
        assertEquals(expectedExtras, plan.extras)
        assertEquals(42L, plan.extras["seed"])
        assertEquals(1024, plan.extras["ultrafix_tile_size"])
        assertEquals(true, plan.extras["ultrafix"])
        assertEquals("192.168.1.5:8081", plan.extras["backend_host"])
    }

    @Test
    fun planUltrafixLaunch_qualityDenoiseOffUsesPromptFieldText() {
        val plan = planUltrafixLaunch(
            parameters = sampleParameters(prompt = "page prompt", width = 768, height = 1536),
            ultrafix = UltrafixParameterState(steps = 10f, denoiseSteps = 4, qualityDenoise = false),
            promptText = "custom box prompt",
            negativePromptText = "bad hands",
            baseWidth = 1024,
            baseHeight = 2048,
            backendHost = "localhost:8081",
        )

        assertEquals("custom box prompt", plan.prompt)
        assertEquals("custom box prompt", plan.template.prompt)
        assertEquals("custom box prompt", plan.extras["prompt"])
        assertEquals("bad hands", plan.negativePrompt)
        assertEquals("bad hands", plan.template.negativePrompt)
        assertEquals("bad hands", plan.extras["negative_prompt"])
        assertEquals(1536, plan.tileSize)
        assertEquals(1024, plan.width)
        assertEquals(2048, plan.height)
        assertEquals(1024, plan.extras["effective_width"])
        assertEquals(2048, plan.extras["effective_height"])
    }

    @Test
    fun planUltrafixLaunch_roundsStepsAndClampsDenoiseToTotalSteps() {
        val rounded = planUltrafixLaunch(
            parameters = sampleParameters(),
            ultrafix = UltrafixParameterState(steps = 10.6f, denoiseSteps = 99, qualityDenoise = true),
            promptText = "",
            negativePromptText = "",
            baseWidth = 512,
            baseHeight = 512,
            backendHost = "localhost:8081",
        )
        assertEquals(11, rounded.totalSteps)
        assertEquals((11 - 0.5f) / 11f, rounded.denoiseStrength, 0.0001f)
        assertEquals(11, rounded.template.steps)

        val zeroSteps = planUltrafixLaunch(
            parameters = sampleParameters(),
            ultrafix = UltrafixParameterState(steps = 0.4f, denoiseSteps = 4, qualityDenoise = true),
            promptText = "",
            negativePromptText = "",
            baseWidth = 512,
            baseHeight = 512,
            backendHost = "localhost:8081",
        )
        assertEquals(0, zeroSteps.totalSteps)
        assertEquals(0f, zeroSteps.denoiseStrength, 0.0001f)
        assertEquals(0, zeroSteps.template.steps)
        assertEquals(0, zeroSteps.extras["steps"])
    }

    @Test
    fun planUltrafixLaunch_parsesNumericSeedAndOmitsInvalidSeed() {
        val numeric = planUltrafixLaunch(
            parameters = sampleParameters(seed = "123"),
            ultrafix = UltrafixParameterState(qualityDenoise = true),
            promptText = "",
            negativePromptText = "",
            baseWidth = 512,
            baseHeight = 512,
            backendHost = "host:8081",
        )
        assertEquals(123L, numeric.extras["seed"])
        assertTrue(numeric.extras.containsKey("seed"))

        val invalid = planUltrafixLaunch(
            parameters = sampleParameters(seed = "not-a-seed"),
            ultrafix = UltrafixParameterState(qualityDenoise = true),
            promptText = "",
            negativePromptText = "",
            baseWidth = 512,
            baseHeight = 512,
            backendHost = "host:8081",
        )
        assertFalse(invalid.extras.containsKey("seed"))

        val blank = planUltrafixLaunch(
            parameters = sampleParameters(seed = ""),
            ultrafix = UltrafixParameterState(qualityDenoise = true),
            promptText = "",
            negativePromptText = "",
            baseWidth = 512,
            baseHeight = 512,
            backendHost = "host:8081",
        )
        assertFalse(blank.extras.containsKey("seed"))
    }

    // --- Prompt template and batch references ------------------------------

    @Test
    fun buildLivePromptGenerationTemplate_mapsLiveControlsAndRoundsSteps() {
        val parameters = sampleParameters(
            prompt = "a cat",
            negativePrompt = "blurry",
            steps = 12.6f,
            cfg = 6.5f,
            denoiseStrength = 0.55f,
            useOpenCl = true,
            scheduler = "dpmpp",
            width = 1024,
            height = 576,
        )

        val template = buildLivePromptGenerationTemplate(parameters, runOnCpu = true)
        val expected = buildPromptGenerationTemplate(
            steps = 13,
            cfg = 6.5f,
            prompt = "a cat",
            negativePrompt = "blurry",
            width = 1024,
            height = 576,
            runOnCpu = true,
            denoiseStrength = 0.55f,
            useOpenCL = true,
            scheduler = "dpmpp",
        )
        assertEquals(expected, template)
        assertEquals(13, template.steps)
        assertEquals(0L, template.seed)
        assertTrue(template.runOnCpu)
        assertTrue(template.useOpenCL)

        val cpuOff = buildLivePromptGenerationTemplate(parameters.copy(useOpenCl = false), runOnCpu = false)
        assertFalse(cpuOff.runOnCpu)
        assertFalse(cpuOff.useOpenCL)
    }

    @Test
    fun freezeBatchReferencePayloads_mapsPayloadsWhenEditingSupported() {
        val payloads = freezeBatchReferencePayloads(
            supportsReferenceEditing = true,
            references = listOf("ref-a", "ref-b"),
            payload = { "b64:$it" },
        )
        assertEquals(listOf("b64:ref-a", "b64:ref-b"), payloads)
    }

    @Test
    fun freezeBatchReferencePayloads_skipsReferencesWhenEditingUnsupported() {
        var mapperCalls = 0
        val payloads = freezeBatchReferencePayloads(
            supportsReferenceEditing = false,
            references = listOf("ref-a", "ref-b"),
            payload = {
                mapperCalls++
                "b64:$it"
            },
        )
        assertTrue(payloads.isEmpty())
        assertEquals(0, mapperCalls)

        val empty = freezeBatchReferencePayloads(
            supportsReferenceEditing = true,
            references = emptyList<String>(),
            payload = { "unused" },
        )
        assertTrue(empty.isEmpty())
    }

    @Test
    fun encodeDitReferencesJson_preservesOrderAndRoundTripsStrings() {
        val payloads = listOf("aGVsbG8=", "quote\"slash\\", "中文载荷")
        val parsed = JSONArray(encodeDitReferencesJson(payloads))
        assertEquals(payloads.size, parsed.length())
        payloads.forEachIndexed { index, expected ->
            assertEquals(expected, parsed.getString(index))
        }
    }

    @Test
    fun encodeDitReferencesJson_emptyListEncodesEmptyArray() {
        assertEquals("[]", encodeDitReferencesJson(emptyList()))
    }

    // --- Result source snapshot and page rule ------------------------------

    @Test
    fun toResultSourceSnapshot_copiesInpaintFieldsAndStitchFlag() {
        val editState = RunCleanupImageEditState<String, String, String, String, String>(
            selectedImageUri = "content://source",
            hasOriginalImageForStitch = true,
            drawingOverlayBitmap = "overlay",
            maskBitmap = "mask",
            isInpaintMode = true,
            cropRect = "rect",
            references = listOf("ref"),
        )

        val snapshot = editState.toResultSourceSnapshot()
        val expected = ResultSourceSnapshot<String, String, String>(
            isInpaintMode = true,
            selectedImageUri = "content://source",
            cropRect = "rect",
            maskBitmap = "mask",
            drawingOverlayBitmap = "overlay",
            hasOriginalImage = true,
        )
        assertEquals(expected, snapshot)
        assertEquals("mask", snapshot.maskBitmap)
        assertEquals("overlay", snapshot.drawingOverlayBitmap)
        assertTrue(snapshot.hasOriginalImage)
    }

    @Test
    fun toResultSourceSnapshot_dropsMaskOutsideInpaintMode() {
        val editState = RunCleanupImageEditState<String, String, String, String, String>(
            selectedImageUri = null,
            hasOriginalImageForStitch = false,
            drawingOverlayBitmap = "overlay",
            maskBitmap = "mask",
            isInpaintMode = false,
        )

        val snapshot = editState.toResultSourceSnapshot()
        assertFalse(snapshot.isInpaintMode)
        assertNull(snapshot.maskBitmap)
        assertNull(snapshot.selectedImageUri)
        assertNull(snapshot.cropRect)
        assertEquals("overlay", snapshot.drawingOverlayBitmap)
        assertFalse(snapshot.hasOriginalImage)
    }

    @Test
    fun shouldAdvanceToResultPage_trueOnlyOnPromptPageWithAdvancedSettingsHidden() {
        assertTrue(shouldAdvanceToResultPage(currentPage = 0, showAdvancedSettings = false))
        assertFalse(shouldAdvanceToResultPage(currentPage = 0, showAdvancedSettings = true))
        assertFalse(shouldAdvanceToResultPage(currentPage = 1, showAdvancedSettings = false))
        assertFalse(shouldAdvanceToResultPage(currentPage = 1, showAdvancedSettings = true))
        assertFalse(shouldAdvanceToResultPage(currentPage = -1, showAdvancedSettings = false))
    }
}
