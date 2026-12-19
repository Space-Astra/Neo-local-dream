package io.github.xororz.localdream.ui.components.paramshare

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShare
import io.github.xororz.localdream.utils.ParamShareField.CFG
import io.github.xororz.localdream.utils.ParamShareField.DENOISE_STRENGTH
import io.github.xororz.localdream.utils.ParamShareField.MODE
import io.github.xororz.localdream.utils.ParamShareField.NEGATIVE_PROMPT
import io.github.xororz.localdream.utils.ParamShareField.PROMPT
import io.github.xororz.localdream.utils.ParamShareField.SCHEDULER
import io.github.xororz.localdream.utils.ParamShareField.SEED
import io.github.xororz.localdream.utils.ParamShareField.STEPS
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ParamShareLogicTest {
    private lateinit var originalLocale: Locale

    @Before
    fun setUp() {
        originalLocale = Locale.getDefault()
        Locale.setDefault(Locale.US)
    }

    @After
    fun tearDown() {
        Locale.setDefault(originalLocale)
    }

    private fun params(
        prompt: String = "a portrait",
        negativePrompt: String = "blurry",
        steps: Int = 20,
        cfg: Float = 7.5f,
        seed: Long? = 123456L,
        scheduler: String = "euler_a_karras",
        denoiseStrength: Float = 0.6f,
        mode: GenerationMode = GenerationMode.TXT2IMG,
    ) = GenerationParameters(
        steps = steps,
        cfg = cfg,
        seed = seed,
        prompt = prompt,
        negativePrompt = negativePrompt,
        generationTime = null,
        width = 1024,
        height = 768,
        runOnCpu = false,
        denoiseStrength = denoiseStrength,
        scheduler = scheduler,
        mode = mode,
    )

    @Test
    fun isDenoiseShareableMode_onlyTrueForImg2imgInpaintAndUltrafix() {
        val expected = mapOf(
            GenerationMode.TXT2IMG to false,
            GenerationMode.IMG2IMG to true,
            GenerationMode.INPAINT to true,
            GenerationMode.EDIT to false,
            GenerationMode.ULTRAFIX to true,
            GenerationMode.UNKNOWN to false,
        )
        assertEquals(expected, GenerationMode.entries.associateWith(::isDenoiseShareableMode))
    }

    @Test
    fun shareableFields_ordersFieldsAndGatesSeedAndDenoiseByMode() {
        val denoiseModes = listOf(
            GenerationMode.IMG2IMG,
            GenerationMode.INPAINT,
            GenerationMode.ULTRAFIX,
        )
        for (mode in denoiseModes) {
            assertEquals(
                listOf(PROMPT, NEGATIVE_PROMPT, STEPS, CFG, SEED, SCHEDULER, DENOISE_STRENGTH),
                shareableFields(params(mode = mode, seed = 7L)),
            )
        }
        for (mode in listOf(GenerationMode.TXT2IMG, GenerationMode.EDIT, GenerationMode.UNKNOWN)) {
            assertEquals(
                listOf(PROMPT, NEGATIVE_PROMPT, STEPS, CFG, SEED, SCHEDULER),
                shareableFields(params(mode = mode, seed = 7L)),
            )
        }
        assertEquals(
            listOf(PROMPT, NEGATIVE_PROMPT, STEPS, CFG, SCHEDULER, DENOISE_STRENGTH),
            shareableFields(params(mode = GenerationMode.INPAINT, seed = null)),
        )
        assertEquals(
            listOf(PROMPT, NEGATIVE_PROMPT, STEPS, CFG, SCHEDULER),
            shareableFields(params(mode = GenerationMode.TXT2IMG, seed = null)),
        )
    }

    @Test
    fun formatShareFieldPreview_matchesEachField() {
        val value = params(
            prompt = "sunset over hills",
            negativePrompt = "blurry",
            steps = 28,
            cfg = 6.5f,
            seed = 9876543210123L,
            scheduler = "euler_a_karras",
            denoiseStrength = 0.35f,
            mode = GenerationMode.IMG2IMG,
        )
        assertEquals("sunset over hills", formatShareFieldPreview(PROMPT, value))
        assertEquals("blurry", formatShareFieldPreview(NEGATIVE_PROMPT, value))
        assertEquals("28", formatShareFieldPreview(STEPS, value))
        assertEquals("6.5", formatShareFieldPreview(CFG, value))
        assertEquals("9876543210123", formatShareFieldPreview(SEED, value))
        assertEquals("Euler A Karras", formatShareFieldPreview(SCHEDULER, value))
        assertEquals("0.35", formatShareFieldPreview(DENOISE_STRENGTH, value))
        assertEquals("img2img", formatShareFieldPreview(MODE, value))
        assertNull(formatShareFieldPreview(SEED, value.copy(seed = null)))
    }

    @Test
    fun formatReproduceFieldPreview_matchesEachFieldAndHidesMode() {
        val value = params(
            prompt = "reproduce prompt",
            negativePrompt = "reproduce negative",
            steps = 16,
            cfg = 7.5f,
            seed = 42L,
            scheduler = "dpm",
            denoiseStrength = 0.6f,
            mode = GenerationMode.ULTRAFIX,
        )
        assertEquals("reproduce prompt", formatReproduceFieldPreview(PROMPT, value))
        assertEquals("reproduce negative", formatReproduceFieldPreview(NEGATIVE_PROMPT, value))
        assertEquals("16", formatReproduceFieldPreview(STEPS, value))
        assertEquals("7.5", formatReproduceFieldPreview(CFG, value))
        assertEquals("42", formatReproduceFieldPreview(SEED, value))
        assertEquals("DPM++ 2M", formatReproduceFieldPreview(SCHEDULER, value))
        assertEquals("0.60", formatReproduceFieldPreview(DENOISE_STRENGTH, value))
        assertNull(formatReproduceFieldPreview(MODE, value))
        assertNull(formatReproduceFieldPreview(SEED, value.copy(seed = null)))
        assertEquals(
            "custom_scheduler",
            formatReproduceFieldPreview(SCHEDULER, value.copy(scheduler = "custom_scheduler")),
        )
    }

    @Test
    fun formatImportedFieldPreview_matchesEachField() {
        val imported = ImportedParams(
            prompt = "imported prompt",
            negativePrompt = "imported negative",
            steps = 12,
            cfg = 7f,
            seed = 42L,
            scheduler = "euler_a_karras",
            denoiseStrength = 0.45f,
            mode = GenerationMode.EDIT,
        )
        assertEquals("imported prompt", formatImportedFieldPreview(PROMPT, imported))
        assertEquals("imported negative", formatImportedFieldPreview(NEGATIVE_PROMPT, imported))
        assertEquals("12", formatImportedFieldPreview(STEPS, imported))
        assertEquals("7.0", formatImportedFieldPreview(CFG, imported))
        assertEquals("42", formatImportedFieldPreview(SEED, imported))
        assertEquals("Euler A Karras", formatImportedFieldPreview(SCHEDULER, imported))
        assertEquals("0.45", formatImportedFieldPreview(DENOISE_STRENGTH, imported))
        assertEquals("edit", formatImportedFieldPreview(MODE, imported))
    }

    @Test
    fun formatImportedFieldPreview_emptyPayloadYieldsNullPreviews() {
        val empty = ImportedParams()
        assertNull(formatImportedFieldPreview(PROMPT, empty))
        assertNull(formatImportedFieldPreview(NEGATIVE_PROMPT, empty))
        assertNull(formatImportedFieldPreview(STEPS, empty))
        assertNull(formatImportedFieldPreview(CFG, empty))
        assertNull(formatImportedFieldPreview(SEED, empty))
        assertEquals("", formatImportedFieldPreview(SCHEDULER, empty))
        assertNull(formatImportedFieldPreview(DENOISE_STRENGTH, empty))
        assertNull(formatImportedFieldPreview(MODE, empty))
    }

    @Test
    fun buildShareClipboardPayload_plainAndBase64MatchParamShare() {
        val source = params(
            prompt = "payload prompt",
            negativePrompt = "payload negative",
            steps = 24,
            cfg = 6.5f,
            seed = 77L,
            scheduler = "euler_a_karras",
            denoiseStrength = 0.4f,
            mode = GenerationMode.IMG2IMG,
        )
        val fields = setOf(PROMPT, STEPS, CFG, SEED, SCHEDULER, DENOISE_STRENGTH)
        val expectedJson = ParamShare.buildJson(source, "sdxl-base", fields)

        val plain = buildShareClipboardPayload(source, "sdxl-base", fields, useBase64 = false)
        assertEquals(expectedJson, plain)
        assertTrue(plain.startsWith("{"))

        val encoded = buildShareClipboardPayload(source, "sdxl-base", fields, useBase64 = true)
        assertEquals(ParamShare.encodeForClipboard(expectedJson, true), encoded)
        assertTrue(encoded.startsWith("LDPARAMS:"))

        val decoded = checkNotNull(ParamShare.tryDecode(encoded))
        assertEquals("payload prompt", decoded.prompt)
        assertNull(decoded.negativePrompt)
        assertEquals(24, decoded.steps)
        assertEquals(6.5f, decoded.cfg)
        assertEquals(77L, decoded.seed)
        assertEquals("euler_a_karras", decoded.scheduler)
        assertEquals(0.4f, decoded.denoiseStrength)
        assertEquals(GenerationMode.IMG2IMG, decoded.mode)
        assertEquals("Local Dream params", SHARE_CLIPBOARD_LABEL)
    }
}
