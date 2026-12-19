package io.github.xororz.localdream.service.background

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationPayloadTest {
    private fun request(
        ultrafix: Boolean = false,
        seed: Long? = null,
    ): GenerationRequest = GenerationRequest(
        prompt = "a cat",
        negativePrompt = "blurry",
        steps = 20,
        cfg = 6.5f,
        seed = seed,
        width = 1024,
        height = 768,
        effectiveWidth = 960,
        effectiveHeight = 704,
        denoiseStrength = 0.35f,
        useOpenCl = true,
        scheduler = "dpm++",
        aspectRatio = "4:3",
        ultrafix = ultrafix,
        ultrafixTileSize = 384,
        backendHost = "localhost:8081",
        hasImage = true,
        hasMask = true,
        hasReferenceImages = true,
    )

    @Test
    fun buildWritesCorePayloadAndOmitsAbsentOptionals() {
        val payload = GenerationPayload.build(
            request = request(),
            showDiffusionProcess = false,
            showDiffusionStride = 2,
            attachments = GenerationAttachments(image = null, mask = null, referenceImages = null),
        )

        assertEquals("a cat", payload["prompt"])
        assertEquals("blurry", payload["negative_prompt"])
        assertEquals(20, payload["steps"])
        assertEquals(6.5f, payload["cfg"])
        assertEquals("jpeg", payload["preview_format"])
        assertEquals(1024, payload["width"])
        assertEquals(768, payload["height"])
        assertEquals(0.35f, payload["denoise_strength"])
        assertEquals(true, payload["use_opencl"])
        assertEquals("dpm++", payload["scheduler"])
        assertEquals(false, payload["show_diffusion_process"])
        assertEquals(2, payload["show_diffusion_stride"])
        assertEquals("4:3", payload["aspect_ratio"])
        assertFalse(payload.containsKey("seed"))
        assertFalse(payload.containsKey("image"))
        assertFalse(payload.containsKey("mask"))
        assertFalse(payload.containsKey("reference_images"))
        assertFalse(payload.containsKey("ultrafix"))
        assertFalse(payload.containsKey("tile_size"))
        assertFalse(payload.containsKey("output_format"))
    }

    @Test
    fun buildIncludesZeroSeedAndAllAttachments() {
        val references = JSONArray().put("ref-a.png").put("ref-b.png")
        val payload = GenerationPayload.build(
            request = request(seed = 0L),
            showDiffusionProcess = true,
            showDiffusionStride = 1,
            attachments = GenerationAttachments(
                image = "base64-image",
                mask = "base64-mask",
                referenceImages = references,
            ),
        )

        assertEquals(0L, payload["seed"])
        assertEquals("base64-image", payload["image"])
        assertEquals("base64-mask", payload["mask"])
        assertSame(references, payload["reference_images"])
        assertEquals(true, payload["show_diffusion_process"])
        assertEquals(1, payload["show_diffusion_stride"])
    }

    @Test
    fun buildUltrafixDisablesPreviewAndUsesTiledJpegPayload() {
        val payload = GenerationPayload.build(
            request = request(ultrafix = true),
            showDiffusionProcess = true,
            showDiffusionStride = 4,
            attachments = GenerationAttachments(image = "upstream", mask = null, referenceImages = null),
        )

        assertEquals(false, payload["show_diffusion_process"])
        assertEquals(4, payload["show_diffusion_stride"])
        assertEquals(true, payload["ultrafix"])
        assertEquals(384, payload["tile_size"])
        assertEquals("jpeg", payload["output_format"])
        assertEquals("jpeg", payload["preview_format"])
        assertEquals("upstream", payload["image"])
        assertFalse(payload.containsKey("aspect_ratio"))
    }

    @Test
    fun buildNonUltrafixHonorsDiffusionPreference() {
        val shown = GenerationPayload.build(
            request = request(),
            showDiffusionProcess = true,
            showDiffusionStride = 3,
            attachments = GenerationAttachments(image = null, mask = null, referenceImages = null),
        )
        assertEquals(true, shown["show_diffusion_process"])
        assertEquals(3, shown["show_diffusion_stride"])
        assertEquals("4:3", shown["aspect_ratio"])
        assertFalse(shown.containsKey("ultrafix"))

        val hidden = GenerationPayload.build(
            request = request(),
            showDiffusionProcess = false,
            showDiffusionStride = 3,
            attachments = GenerationAttachments(image = null, mask = null, referenceImages = null),
        )
        assertEquals(false, hidden["show_diffusion_process"])
        assertTrue(hidden.containsKey("aspect_ratio"))
    }
}
