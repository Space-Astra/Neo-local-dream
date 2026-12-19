package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParamStateControlsTest {
    private class PromptSink {
        val prompts = mutableListOf<String>()
        val negatives = mutableListOf<String>()
    }

    private fun controls(
        initial: GenerationParameterState = GenerationParameterState(),
        initialUltrafix: UltrafixParameterState = UltrafixParameterState(),
        sink: PromptSink = PromptSink(),
    ): ParamStateControls = ParamStateControls(
        initial = initial,
        initialUltrafix = initialUltrafix,
        replacePrompt = { sink.prompts += it },
        replaceNegativePrompt = { sink.negatives += it },
    )

    @Test
    fun snapshot_readsLiveComposeStatesAndSuppliedPrompts() {
        val controls = controls(
            initial = GenerationParameterState(
                steps = 20f,
                cfg = 7f,
                seed = "1",
                denoiseStrength = 0.6f,
                useOpenCl = false,
                batchCounts = 1,
                scheduler = "dpm",
                aspectRatio = "1:1",
                width = 512,
                height = 512,
            ),
            initialUltrafix = UltrafixParameterState(steps = 12f, denoiseSteps = 3, qualityDenoise = false),
        )
        controls.stepsState.floatValue = 15f
        controls.cfgState.floatValue = 5.5f
        controls.seedState.value = "42"
        controls.denoiseStrengthState.floatValue = 0.4f
        controls.useOpenClState.value = true
        controls.batchCountsState.intValue = 3
        controls.schedulerState.value = "euler_a"
        controls.aspectRatioState.value = "4:3"
        controls.widthState.intValue = 768
        controls.heightState.intValue = 576

        assertEquals(
            GenerationParameterState(
                prompt = "live prompt",
                negativePrompt = "live negative",
                steps = 15f,
                cfg = 5.5f,
                seed = "42",
                denoiseStrength = 0.4f,
                useOpenCl = true,
                batchCounts = 3,
                scheduler = "euler_a",
                aspectRatio = "4:3",
                width = 768,
                height = 576,
            ),
            controls.snapshot("live prompt", "live negative"),
        )
        assertEquals(
            UltrafixParameterState(steps = 12f, denoiseSteps = 3, qualityDenoise = false),
            controls.ultrafixSnapshot,
        )
    }

    @Test
    fun applyPreset_writesOnlyPresentFieldsAndPrompts() {
        val sink = PromptSink()
        val controls = controls(
            initial = GenerationParameterState(
                steps = 20f,
                cfg = 7f,
                seed = "1",
                scheduler = "dpm",
                denoiseStrength = 0.6f,
            ),
            sink = sink,
        )

        controls.applyPreset(
            PresetApplication(
                prompt = "preset prompt",
                negativePrompt = null,
                steps = 30f,
                cfg = null,
                seed = "42",
                scheduler = null,
                denoiseStrength = 0.25f,
            ),
        )

        assertEquals(listOf("preset prompt"), sink.prompts)
        assertTrue(sink.negatives.isEmpty())
        assertEquals(30f, controls.stepsState.floatValue)
        assertEquals(7f, controls.cfgState.floatValue)
        assertEquals("42", controls.seedState.value)
        assertEquals("dpm", controls.schedulerState.value)
        assertEquals(0.25f, controls.denoiseStrengthState.floatValue)
    }

    @Test
    fun applyReproduceUpdate_writesMainPromptsUltrafixAndAspectFields() {
        val sink = PromptSink()
        val controls = controls(
            initial = GenerationParameterState(
                steps = 20f,
                cfg = 7f,
                seed = "",
                scheduler = "dpm",
                aspectRatio = "1:1",
                denoiseStrength = 0.6f,
            ),
            initialUltrafix = UltrafixParameterState(steps = 10f, denoiseSteps = 4, qualityDenoise = true),
            sink = sink,
        )

        controls.applyReproduceUpdate(
            ReproduceParameterUpdate(
                prompt = "reproduced",
                negativePrompt = "reproduced negative",
                steps = 28f,
                cfg = 5.5f,
                seed = "123",
                scheduler = "euler_a_karras",
                denoiseStrength = 0.4f,
                ultrafixSteps = 10f,
                ultrafixDenoiseSteps = 4,
                aspectRatio = "4:3",
            ),
        )

        assertEquals(listOf("reproduced"), sink.prompts)
        assertEquals(listOf("reproduced negative"), sink.negatives)
        assertEquals(28f, controls.stepsState.floatValue)
        assertEquals(5.5f, controls.cfgState.floatValue)
        assertEquals("123", controls.seedState.value)
        assertEquals("euler_a_karras", controls.schedulerState.value)
        assertEquals(0.4f, controls.denoiseStrengthState.floatValue)
        assertEquals(10f, controls.ultrafixStepsState.floatValue)
        assertEquals(4, controls.ultrafixDenoiseStepsState.intValue)
        assertEquals("4:3", controls.aspectRatioState.value)
    }

    @Test
    fun applyImportedUpdate_writesOnlyProvidedFields() {
        val sink = PromptSink()
        val controls = controls(
            initial = GenerationParameterState(
                negativePrompt = "keep negative",
                steps = 20f,
                cfg = 7f,
                seed = "1",
                scheduler = "dpm",
                denoiseStrength = 0.6f,
            ),
            sink = sink,
        )

        controls.applyImportedUpdate(
            ImportedParamsUpdate(
                prompt = "imported prompt",
                seed = "",
                denoiseStrength = 0.3f,
            ),
        )

        assertEquals(listOf("imported prompt"), sink.prompts)
        assertTrue(sink.negatives.isEmpty())
        assertEquals(20f, controls.stepsState.floatValue)
        assertEquals(7f, controls.cfgState.floatValue)
        assertEquals("", controls.seedState.value)
        assertEquals("dpm", controls.schedulerState.value)
        assertEquals(0.3f, controls.denoiseStrengthState.floatValue)
    }

    @Test
    fun applyInitialState_writesEveryControlAndPrompt() {
        val sink = PromptSink()
        val controls = controls(sink = sink)
        val state = GenerationParameterState(
            prompt = "saved prompt",
            negativePrompt = "saved negative",
            steps = 14f,
            cfg = 5.5f,
            seed = "99",
            denoiseStrength = 0.45f,
            useOpenCl = true,
            batchCounts = 2,
            scheduler = "euler_a_karras",
            aspectRatio = "3:4",
            width = 512,
            height = 640,
        )

        controls.applyInitialState(state)

        assertEquals(listOf("saved prompt"), sink.prompts)
        assertEquals(listOf("saved negative"), sink.negatives)
        assertEquals(state, controls.snapshot("saved prompt", "saved negative"))
    }

    @Test
    fun applyResetDefaults_restoresFieldsButKeepsLiveSizeAndOpenCl() {
        val sink = PromptSink()
        val controls = controls(
            initial = GenerationParameterState(
                width = 768,
                height = 768,
                steps = 30f,
                cfg = 9f,
                seed = "55",
                batchCounts = 4,
                scheduler = "euler",
                aspectRatio = "4:3",
                denoiseStrength = 0.9f,
                useOpenCl = true,
            ),
            sink = sink,
        )
        val defaults = GenerationDefaults(
            prompt = "reset prompt",
            negativePrompt = "reset negative",
            steps = 20f,
            cfg = 7f,
            seed = "",
            scheduler = "dpm",
            denoiseStrength = 0.6f,
            batchCounts = 1,
            aspectRatio = "1:1",
        )

        controls.applyResetDefaults(defaults)

        assertEquals(listOf("reset prompt"), sink.prompts)
        assertEquals(listOf("reset negative"), sink.negatives)
        assertEquals(20f, controls.stepsState.floatValue)
        assertEquals(7f, controls.cfgState.floatValue)
        assertEquals("", controls.seedState.value)
        assertEquals(1, controls.batchCountsState.intValue)
        assertEquals("dpm", controls.schedulerState.value)
        assertEquals("1:1", controls.aspectRatioState.value)
        assertEquals(0.6f, controls.denoiseStrengthState.floatValue)
        assertEquals(768, controls.widthState.intValue)
        assertEquals(768, controls.heightState.intValue)
        assertTrue(controls.useOpenClState.value)
    }

    @Test
    fun sizeUpdates_snapAndInferAspectRatio() {
        val controls = controls(
            initial = GenerationParameterState(
                width = 1024,
                height = 1024,
                aspectRatio = "1:1",
            ),
        )

        controls.applyDitWidth(770f)
        assertEquals(768, controls.widthState.intValue)
        assertEquals(1024, controls.heightState.intValue)
        assertEquals("3:4", controls.aspectRatioState.value)

        controls.applyDitHeight(700f)
        assertEquals(768, controls.widthState.intValue)
        assertEquals(704, controls.heightState.intValue)
        assertEquals("12:11", controls.aspectRatioState.value)

        controls.applySquareSize(300f)
        assertEquals(320, controls.widthState.intValue)
        assertEquals(320, controls.heightState.intValue)
        assertEquals("12:11", controls.aspectRatioState.value)

        controls.applySquareSize(1000f)
        assertEquals(512, controls.widthState.intValue)
        assertEquals(512, controls.heightState.intValue)
    }

    @Test
    fun ultrafixUpdates_clampLoadedAndShrunkStepsAndRestoreDefaults() {
        val controls = controls(
            initialUltrafix = UltrafixParameterState(
                steps = 10f,
                denoiseSteps = 7,
                qualityDenoise = true,
            ),
        )

        controls.applyLoadedUltrafix(steps = 4f, denoiseSteps = 7, qualityDenoise = false)
        assertEquals(4f, controls.ultrafixStepsState.floatValue)
        assertEquals(4, controls.ultrafixDenoiseStepsState.intValue)
        assertFalse(controls.ultrafixQualityDenoiseState.value)

        // Raising steps never bumps the existing denoise-step count.
        controls.updateUltrafixSteps(18f)
        assertEquals(18f, controls.ultrafixStepsState.floatValue)
        assertEquals(4, controls.ultrafixDenoiseStepsState.intValue)

        // Lowering steps clamps the denoise-step count down to the new cap.
        controls.updateUltrafixSteps(2f)
        assertEquals(2, controls.ultrafixDenoiseStepsState.intValue)

        controls.updateUltrafixDenoiseSteps(1)
        controls.updateUltrafixQualityDenoise(true)
        assertEquals(UltrafixParameterState(2f, 1, true), controls.ultrafixSnapshot)

        controls.restoreUltrafixDefaults()
        assertEquals(UltrafixParameterState(), controls.ultrafixSnapshot)
    }
}
