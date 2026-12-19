package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ParamStateSpecsTest {
    @Test
    fun snapSquareSliderSize_snapsTo64AndClampsToSliderBounds() {
        assertEquals(320, snapSquareSliderSize(300f))
        assertEquals(192, snapSquareSliderSize(200f))
        assertEquals(384, snapSquareSliderSize(400f))
        assertEquals(128, snapSquareSliderSize(10f))
        assertEquals(512, snapSquareSliderSize(1000f))
    }

    @Test
    fun normalizeBatchCounts_roundsAndClampsToSupportedRange() {
        assertEquals(10, normalizeBatchCounts(99f))
        assertEquals(1, normalizeBatchCounts(0f))
        assertEquals(3, normalizeBatchCounts(3.4f))
        assertEquals(4, normalizeBatchCounts(3.6f))
        assertEquals(10, normalizeBatchCounts(10f))
    }

    @Test
    fun clampUltrafixDenoiseSteps_boundsLoadedValueToZeroAndStepCap() {
        assertEquals(4, clampUltrafixDenoiseSteps(steps = 4f, denoiseSteps = 7))
        assertEquals(0, clampUltrafixDenoiseSteps(steps = 4f, denoiseSteps = -1))
        assertEquals(3, clampUltrafixDenoiseSteps(steps = 2.5f, denoiseSteps = 9))
        assertEquals(10, clampUltrafixDenoiseSteps(steps = 20f, denoiseSteps = 12))
        assertEquals(0, clampUltrafixDenoiseSteps(steps = 0.2f, denoiseSteps = 4))
    }

    @Test
    fun clampUltrafixDenoiseStepsDown_onlyLowersWhenStepsShrink() {
        assertEquals(4, clampUltrafixDenoiseStepsDown(currentDenoiseSteps = 7, steps = 4f))
        assertEquals(4, clampUltrafixDenoiseStepsDown(currentDenoiseSteps = 4, steps = 18f))
        assertEquals(2, clampUltrafixDenoiseStepsDown(currentDenoiseSteps = 9, steps = 2f))
        assertEquals(-1, clampUltrafixDenoiseStepsDown(currentDenoiseSteps = -1, steps = 2f))
    }

    @Test
    fun buildResetDefaultsSnapshot_usesModelDefaultCanvasAndProvidedOpenCl() {
        val defaults = GenerationDefaults(
            prompt = "reset prompt",
            negativePrompt = "reset negative",
            steps = 20f,
            cfg = 7f,
            seed = "seed",
            scheduler = "dpm",
            denoiseStrength = 0.6f,
            batchCounts = 1,
            aspectRatio = "1:1",
        )

        val cpuSnapshot = buildResetDefaultsSnapshot(
            defaults = defaults,
            usesFixedCanvas = false,
            runOnCpu = true,
            isDit = false,
            useOpenCl = true,
        )
        assertEquals(
            GenerationParameterState(
                prompt = "reset prompt",
                negativePrompt = "reset negative",
                steps = 20f,
                cfg = 7f,
                seed = "seed",
                denoiseStrength = 0.6f,
                useOpenCl = true,
                batchCounts = 1,
                scheduler = "dpm",
                aspectRatio = "1:1",
                width = 256,
                height = 256,
            ),
            cpuSnapshot,
        )

        val fixedCanvasSnapshot = buildResetDefaultsSnapshot(
            defaults = defaults,
            usesFixedCanvas = true,
            runOnCpu = false,
            isDit = false,
            useOpenCl = false,
        )
        assertEquals(1024, fixedCanvasSnapshot.width)
        assertEquals(1024, fixedCanvasSnapshot.height)
        assertFalse(fixedCanvasSnapshot.useOpenCl)
    }
}
