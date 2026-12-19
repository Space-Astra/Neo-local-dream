package io.github.xororz.localdream.utils.image

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportPayloadRulesTest {
    @Test
    fun buildImageReportPayload_serializesModelParamsAndImageData() {
        val payload = buildImageReportPayload(
            modelName = "qwen",
            prompt = "a cat",
            negativePrompt = "blurry",
            steps = 28,
            cfg = 7.5f,
            seed = 123456789L,
            width = 1024,
            height = 768,
            runOnCpu = true,
            generationTime = "4200ms",
            imageData = "QUJD",
        )

        val json = JSONObject(payload)
        assertEquals("qwen", json.getString("model_name"))
        assertEquals("QUJD", json.getString("image_data"))
        val params = json.getJSONObject("generation_params")
        assertEquals("a cat", params.getString("prompt"))
        assertEquals("blurry", params.getString("negative_prompt"))
        assertEquals(28, params.getInt("steps"))
        assertEquals(7.5, params.getDouble("cfg"), 0.0001)
        assertEquals(123456789L, params.getLong("seed"))
        assertEquals("1024x768", params.getString("size"))
        assertTrue(params.getBoolean("run_on_cpu"))
        assertEquals("4200ms", params.getString("generation_time"))
    }

    @Test
    fun buildImageReportPayload_encodesAbsentOptionalFieldsAsJsonNull() {
        val payload = buildImageReportPayload(
            modelName = "model",
            prompt = "prompt",
            negativePrompt = "",
            steps = 1,
            cfg = 1.0f,
            seed = null,
            width = 64,
            height = 32,
            runOnCpu = false,
            generationTime = null,
            imageData = "",
        )

        val params = JSONObject(payload).getJSONObject("generation_params")
        assertTrue(params.has("seed"))
        assertTrue(params.isNull("seed"))
        assertTrue(params.has("generation_time"))
        assertTrue(params.isNull("generation_time"))
        assertFalse(params.getBoolean("run_on_cpu"))
        assertEquals("64x32", params.getString("size"))
    }

    @Test
    fun buildImageReportPayload_escapesPromptAndKeepsZeroSeed() {
        val prompt = "line1\n\"quoted\" \\ path"
        val negativePrompt = "bad\twords"
        val payload = buildImageReportPayload(
            modelName = "m",
            prompt = prompt,
            negativePrompt = negativePrompt,
            steps = 4,
            cfg = 3.0f,
            seed = 0L,
            width = 1,
            height = 1,
            runOnCpu = false,
            generationTime = "0",
            imageData = "AA==",
        )

        val params = JSONObject(payload).getJSONObject("generation_params")
        assertEquals(prompt, params.getString("prompt"))
        assertEquals(negativePrompt, params.getString("negative_prompt"))
        assertEquals(0L, params.getLong("seed"))
    }
}
