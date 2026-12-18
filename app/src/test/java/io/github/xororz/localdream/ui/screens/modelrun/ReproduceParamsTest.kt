package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ParamShareField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReproduceParamsTest {
    private fun params(
        mode: GenerationMode = GenerationMode.TXT2IMG,
        width: Int = 1024,
        height: Int = 768,
        steps: Int = 20,
    ) = GenerationParameters(
        steps = steps,
        cfg = 7.5f,
        seed = 123456L,
        prompt = "a portrait",
        negativePrompt = "blurry",
        generationTime = null,
        width = width,
        height = height,
        runOnCpu = false,
        denoiseStrength = 0.6f,
        scheduler = "euler_a_karras",
        mode = mode,
    )

    @Test
    fun text2img_selectedFieldsMapToLiveControls() {
        val update = buildReproduceParameterUpdate(
            params = params(),
            selectedFields = ParamShareField.entries.toSet(),
            isFixedCanvas = true,
            useImg2img = true,
            currentAspectRatio = "1:1",
            currentUltrafixDenoiseSteps = 4,
        )
        assertEquals("a portrait", update.prompt)
        assertEquals("blurry", update.negativePrompt)
        assertEquals(20f, update.steps)
        assertEquals(7.5f, update.cfg)
        assertEquals("123456", update.seed)
        assertEquals("euler_a_karras", update.scheduler)
        assertEquals(0.6f, update.denoiseStrength)
        assertEquals("4:3", update.aspectRatio)
        assertNull(update.ultrafixSteps)
        assertNull(update.ultrafixDenoiseSteps)
        assertFalse(update.needSaveUltrafixParams)
    }

    @Test
    fun emptySelectionLeavesEverythingUntouched() {
        val update = buildReproduceParameterUpdate(
            params = params(width = 1024, height = 1024),
            selectedFields = emptySet(),
            isFixedCanvas = true,
            useImg2img = true,
            currentAspectRatio = "1:1",
            currentUltrafixDenoiseSteps = 4,
        )
        assertEquals(ReproduceParameterUpdate(), update)
    }

    @Test
    fun nullSeedBecomesBlankRandomSeed() {
        val update = buildReproduceParameterUpdate(
            params = params().copy(seed = null),
            selectedFields = setOf(ParamShareField.SEED),
            isFixedCanvas = false,
            useImg2img = false,
            currentAspectRatio = "16:9",
            currentUltrafixDenoiseSteps = 4,
        )
        assertEquals("", update.seed)
    }

    @Test
    fun aspectRatioOnlyChangesForFixedCanvasWithImg2img() {
        val dynamic = buildReproduceParameterUpdate(
            params = params(),
            selectedFields = ParamShareField.entries.toSet(),
            isFixedCanvas = false,
            useImg2img = true,
            currentAspectRatio = "1:1",
            currentUltrafixDenoiseSteps = 4,
        )
        assertNull(dynamic.aspectRatio)

        val same = buildReproduceParameterUpdate(
            params = params(),
            selectedFields = ParamShareField.entries.toSet(),
            isFixedCanvas = true,
            useImg2img = true,
            currentAspectRatio = "4:3",
            currentUltrafixDenoiseSteps = 4,
        )
        assertNull(same.aspectRatio)

        val noEncoder = buildReproduceParameterUpdate(
            params = params(),
            selectedFields = ParamShareField.entries.toSet(),
            isFixedCanvas = true,
            useImg2img = false,
            currentAspectRatio = "1:1",
            currentUltrafixDenoiseSteps = 4,
        )
        assertNull(noEncoder.aspectRatio)
    }

    @Test
    fun ultrafixRoutesStepsAndDenoiseIntoDedicatedFields() {
        // 4 of 10 steps -> strength 0.35 (as stored by the dialog); inverse -> 4.
        val recorded = params(mode = GenerationMode.ULTRAFIX, steps = 10)
            .copy(denoiseStrength = 0.35f)
        val update = buildReproduceParameterUpdate(
            params = recorded,
            selectedFields = setOf(ParamShareField.STEPS, ParamShareField.DENOISE_STRENGTH),
            isFixedCanvas = false,
            useImg2img = false,
            currentAspectRatio = "1:1",
            currentUltrafixDenoiseSteps = 9,
        )
        assertEquals(10f, update.ultrafixSteps)
        assertEquals(4, update.ultrafixDenoiseSteps)
        assertNull(update.steps)
        assertNull(update.denoiseStrength)
        assertTrue(update.needSaveUltrafixParams)
    }

    @Test
    fun ultrafixStepsOnlyClampsExistingDenoiseStepsToTotalAndCap() {
        val recorded = params(mode = GenerationMode.ULTRAFIX, steps = 6)
        val clamped = buildReproduceParameterUpdate(
            params = recorded,
            selectedFields = setOf(ParamShareField.STEPS),
            isFixedCanvas = false,
            useImg2img = false,
            currentAspectRatio = "1:1",
            currentUltrafixDenoiseSteps = 9,
        )
        assertEquals(6f, clamped.ultrafixSteps)
        assertEquals(6, clamped.ultrafixDenoiseSteps)

        // Steps above the 10-step denoise cap clamp to 10.
        val high = buildReproduceParameterUpdate(
            params = recorded.copy(steps = 20),
            selectedFields = setOf(ParamShareField.STEPS),
            isFixedCanvas = false,
            useImg2img = false,
            currentAspectRatio = "1:1",
            currentUltrafixDenoiseSteps = 10,
        )
        assertEquals(20f, high.ultrafixSteps)
        assertEquals(10, high.ultrafixDenoiseSteps)
    }

    @Test
    fun ultrafixDenoiseOnlyComputesStepsWithinCap() {
        val recorded = params(mode = GenerationMode.ULTRAFIX, steps = 20)
            .copy(denoiseStrength = 0.75f) // 15 steps asked, capped at 10
        val update = buildReproduceParameterUpdate(
            params = recorded,
            selectedFields = setOf(ParamShareField.DENOISE_STRENGTH),
            isFixedCanvas = false,
            useImg2img = false,
            currentAspectRatio = "1:1",
            currentUltrafixDenoiseSteps = 4,
        )
        assertEquals(10, update.ultrafixDenoiseSteps)
        assertNull(update.ultrafixSteps)
        assertTrue(update.needSaveUltrafixParams)
    }
}
