package io.github.xororz.localdream.utils

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetAndParamShareTest {
    private val sampleParams = GenerationParameters(
        steps = 12,
        cfg = 5.5f,
        seed = 424242L,
        prompt = "cyberpunk neon alley, rain reflections, ultra detailed",
        negativePrompt = "blurry, lowres, watermark",
        generationTime = null,
        width = 1024,
        height = 1024,
        runOnCpu = false,
        scheduler = "euler_karras",
        denoiseStrength = 0.75f,
        mode = GenerationMode.TXT2IMG,
    )

    @Test
    fun base64RoundTripPreservesAllPresetFields() {
        val allFields = setOf(
            ParamShareField.PROMPT,
            ParamShareField.NEGATIVE_PROMPT,
            ParamShareField.STEPS,
            ParamShareField.CFG,
            ParamShareField.SEED,
            ParamShareField.SCHEDULER,
            ParamShareField.DENOISE_STRENGTH,
        )
        val json = ParamShare.buildJson(sampleParams, modelId = "z_image_turbo", fields = allFields)
        val encoded = ParamShare.encodeForClipboard(json, useBase64 = true)
        assertTrue(encoded.startsWith("LDPARAMS:"))

        val decoded = ParamShare.tryDecode(encoded)
        assertNotNull(decoded)
        decoded!!
        assertEquals(sampleParams.prompt, decoded.prompt)
        assertEquals(sampleParams.negativePrompt, decoded.negativePrompt)
        assertEquals(12, decoded.steps)
        assertEquals(5.5f, decoded.cfg ?: 0f, 0.001f)
        assertEquals(424242L, decoded.seed)
        assertEquals("euler_karras", decoded.scheduler)
        assertEquals(0.75f, decoded.denoiseStrength ?: 0f, 0.001f)
        assertEquals(GenerationMode.TXT2IMG, decoded.mode)
        assertEquals(allFields, decoded.availableFields())
    }

    @Test
    fun rawJsonRoundTripAndPartialFieldSelection() {
        val subset = setOf(ParamShareField.PROMPT, ParamShareField.STEPS)
        val json = ParamShare.buildJson(sampleParams, modelId = null, fields = subset)
        val encoded = ParamShare.encodeForClipboard(json, useBase64 = false)

        val decoded = ParamShare.tryDecode(encoded)
        assertNotNull(decoded)
        decoded!!
        assertEquals(sampleParams.prompt, decoded.prompt)
        assertEquals(12, decoded.steps)
        assertNull(decoded.negativePrompt)
        assertNull(decoded.cfg)
        assertNull(decoded.seed)
        assertEquals(subset, decoded.availableFields())
    }

    @Test
    fun rejectsNonLocalDreamAndCorruptedPayloads() {
        assertNull(ParamShare.tryDecode(null))
        assertNull(ParamShare.tryDecode(""))
        assertNull(ParamShare.tryDecode("plain clipboard text"))
        assertNull(ParamShare.tryDecode("""{"prompt": "missing identity flag"}"""))
        assertNull(ParamShare.tryDecode("LDPARAMS:not_valid_base64!!!"))
    }
}
