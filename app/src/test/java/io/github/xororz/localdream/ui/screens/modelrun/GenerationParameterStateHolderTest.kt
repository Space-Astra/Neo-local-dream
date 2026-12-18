package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationDefaults
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.GenerationPrefs
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShareField
import kotlin.coroutines.ContinuationInterceptor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenerationParameterStateHolderTest {
    private class Recorder {
        val all = mutableListOf<GenerationParameterState>()
        val ultrafix = mutableListOf<UltrafixParameterState>()
        val resolutions = mutableListOf<Pair<Int, Int>>()
    }

    private class PromptState(
        var prompt: String = "",
        var negativePrompt: String = "",
    )

    private class Harness(
        val recorder: Recorder,
        val prompts: PromptState,
        val holder: GenerationParameterStateHolder,
    )

    private fun CoroutineScope.harness(
        initial: GenerationParameterState = GenerationParameterState(),
        initialUltrafix: UltrafixParameterState = UltrafixParameterState(),
        prompts: PromptState = PromptState(),
        saveAllDelayMillis: Long = 10L,
        saveUltrafixDelayMillis: Long = 10L,
    ): Harness {
        val recorder = Recorder()
        val dispatcher = coroutineContext[ContinuationInterceptor] as CoroutineDispatcher
        val holder = GenerationParameterStateHolder(
            scope = this,
            persistAllFields = { recorder.all += it },
            initial = initial,
            initialUltrafix = initialUltrafix,
            promptText = { prompts.prompt },
            negativePromptText = { prompts.negativePrompt },
            replacePrompt = { prompts.prompt = it },
            replaceNegativePrompt = { prompts.negativePrompt = it },
            persistUltrafix = { recorder.ultrafix += it },
            persistResolution = { width, height -> recorder.resolutions += width to height },
            saveAllDelayMillis = saveAllDelayMillis,
            saveUltrafixDelayMillis = saveUltrafixDelayMillis,
            ioDispatcher = dispatcher,
        )
        return Harness(recorder, prompts, holder)
    }

    // ---- resolveInitialGenerationParameters ----

    @Test
    fun resolveInitial_firstRunUsesModelDefaultsAndPersists() {
        val defaults = GenerationDefaults(
            prompt = "default prompt",
            negativePrompt = "default negative",
            steps = 24f,
            cfg = 6.5f,
            scheduler = "euler_a",
            denoiseStrength = 0.5f,
            batchCounts = 2,
            aspectRatio = "16:9",
        )
        val prefs = GenerationPrefs(
            hasSaved = false,
            prompt = "old",
            negativePrompt = "old negative",
            steps = 30f,
            cfg = 9f,
            seed = "777",
            width = 768,
            height = 768,
            denoiseStrength = 0.8f,
            useOpenCL = true,
            batchCounts = 4,
            scheduler = "dpm",
            aspectRatio = "4:3",
        )
        val resolved = resolveInitialGenerationParameters(
            prefs = prefs,
            defaults = defaults,
            usesFixedCanvas = false,
            runOnCpu = false,
            isDit = false,
            useImg2img = true,
        )
        assertTrue(resolved.shouldPersist)
        assertEquals(
            GenerationParameterState(
                prompt = "default prompt",
                negativePrompt = "default negative",
                steps = 24f,
                cfg = 6.5f,
                seed = "777",
                denoiseStrength = 0.5f,
                useOpenCl = true,
                batchCounts = 4,
                scheduler = "euler_a",
                aspectRatio = "4:3",
                width = 768,
                height = 768,
            ),
            resolved.state,
        )
    }

    @Test
    fun resolveInitial_savedPrefsHonorImg2imgAndFixedCanvas() {
        val defaults = GenerationDefaults(prompt = "default")
        val prefs = GenerationPrefs(
            hasSaved = true,
            prompt = "saved",
            negativePrompt = "saved negative",
            steps = 12f,
            cfg = 5f,
            seed = "42",
            width = 768,
            height = 768,
            denoiseStrength = 0.4f,
            useOpenCL = false,
            batchCounts = 3,
            scheduler = "euler_a",
            aspectRatio = "4:3",
        )
        val withImg2img = resolveInitialGenerationParameters(
            prefs = prefs,
            defaults = defaults,
            usesFixedCanvas = true,
            runOnCpu = false,
            isDit = false,
            useImg2img = true,
        )
        assertFalse(withImg2img.shouldPersist)
        assertEquals("4:3", withImg2img.state.aspectRatio)
        assertEquals(1024, withImg2img.state.width)
        assertEquals(1024, withImg2img.state.height)
        assertEquals("saved", withImg2img.state.prompt)
        assertEquals("saved negative", withImg2img.state.negativePrompt)
        assertEquals(12f, withImg2img.state.steps)
        assertEquals(5f, withImg2img.state.cfg)
        assertEquals("42", withImg2img.state.seed)

        val withoutImg2img = resolveInitialGenerationParameters(
            prefs = prefs,
            defaults = defaults,
            usesFixedCanvas = false,
            runOnCpu = true,
            isDit = false,
            useImg2img = false,
        )
        assertEquals("1:1", withoutImg2img.state.aspectRatio)
    }

    @Test
    fun resolveInitial_unsetDimensionsFallBackToModelClassDefault() {
        val prefs = GenerationPrefs(hasSaved = true, width = -1, height = -1)
        val defaults = GenerationDefaults()

        val cpu = resolveInitialGenerationParameters(
            prefs = prefs,
            defaults = defaults,
            usesFixedCanvas = false,
            runOnCpu = true,
            isDit = false,
            useImg2img = true,
        )
        assertEquals(256, cpu.state.width)
        assertEquals(256, cpu.state.height)
        assertFalse(cpu.shouldPersist)

        val dit = resolveInitialGenerationParameters(
            prefs = prefs,
            defaults = defaults,
            usesFixedCanvas = false,
            runOnCpu = false,
            isDit = true,
            useImg2img = true,
        )
        assertEquals(1024, dit.state.width)
        assertEquals(1024, dit.state.height)
        // prefs.width (-1) differs from the resolved DiT size, so it is saved back.
        assertTrue(dit.shouldPersist)
    }

    @Test
    fun resolveInitial_remoteResolutionFallsBackWhenHostLacksIt() {
        val prefs = GenerationPrefs(hasSaved = true, width = 768, height = 768)
        val defaults = GenerationDefaults()

        val missing = resolveInitialGenerationParameters(
            prefs = prefs,
            defaults = defaults,
            usesFixedCanvas = false,
            runOnCpu = false,
            isDit = false,
            useImg2img = true,
            allowedRemoteSizes = listOf(Resolution(512, 512), Resolution(1024, 1024)),
        )
        assertEquals(512, missing.state.width)
        assertEquals(512, missing.state.height)
        assertFalse(missing.shouldPersist)

        val present = resolveInitialGenerationParameters(
            prefs = prefs,
            defaults = defaults,
            usesFixedCanvas = false,
            runOnCpu = false,
            isDit = false,
            useImg2img = true,
            allowedRemoteSizes = listOf(Resolution(512, 512), Resolution(768, 768)),
        )
        assertEquals(768, present.state.width)
        assertEquals(768, present.state.height)
    }

    @Test
    fun resolveInitial_ditSnapsLoadedSizeAndPersistsWhenItMoved() {
        val prefs = GenerationPrefs(hasSaved = true, width = 770, height = 1000)
        val resolved = resolveInitialGenerationParameters(
            prefs = prefs,
            defaults = GenerationDefaults(),
            usesFixedCanvas = false,
            runOnCpu = false,
            isDit = true,
            useImg2img = true,
        )
        assertEquals(768, resolved.state.width)
        assertEquals(1024, resolved.state.height)
        assertTrue(resolved.shouldPersist)
    }

    // ---- holder: initial load, debounced persistence ----

    @Test
    fun applyInitialParameters_writesControlsPromptsAndPersists() = runBlocking {
        val harness = harness(prompts = PromptState("old", "old negative"))
        val prefs = GenerationPrefs(
            hasSaved = true,
            prompt = "saved prompt",
            negativePrompt = "saved negative",
            steps = 14f,
            cfg = 5.5f,
            seed = "99",
            width = 500,
            height = 640,
            denoiseStrength = 0.45f,
            useOpenCL = true,
            batchCounts = 2,
            scheduler = "euler_a_karras",
            aspectRatio = "3:4",
        )
        val holder = harness.holder
        holder.applyInitialParameters(
            prefs = prefs,
            defaults = GenerationDefaults(),
            usesFixedCanvas = false,
            runOnCpu = false,
            isDit = true,
            useImg2img = true,
        )
        assertEquals("saved prompt", harness.prompts.prompt)
        assertEquals("saved negative", harness.prompts.negativePrompt)
        assertEquals(14f, holder.state.steps)
        assertEquals(5.5f, holder.state.cfg)
        assertEquals("99", holder.state.seed)
        assertEquals(512, holder.state.width)
        assertEquals(640, holder.state.height)
        assertEquals("3:4", holder.state.aspectRatio)
        assertTrue(holder.state.useOpenCl)

        delay(60)
        assertEquals(1, harness.recorder.all.size)
        assertEquals("saved prompt", harness.recorder.all.single().prompt)
        assertEquals("saved negative", harness.recorder.all.single().negativePrompt)
        assertEquals(512, harness.recorder.all.single().width)
        assertEquals(640, harness.recorder.all.single().height)
    }

    @Test
    fun applyInitialParameters_doesNotPersistWhenNothingChanged() = runBlocking {
        val harness = harness()
        harness.holder.applyInitialParameters(
            prefs = GenerationPrefs(hasSaved = true, width = 512, height = 512),
            defaults = GenerationDefaults(),
            usesFixedCanvas = false,
            runOnCpu = false,
            isDit = false,
            useImg2img = true,
        )
        delay(60)
        assertTrue(harness.recorder.all.isEmpty())
    }

    @Test
    fun saveAllFields_debouncesRapidEditsAndSamplesPromptWhenItRuns() = runBlocking {
        val harness = harness(saveAllDelayMillis = 30L)
        val holder = harness.holder
        holder.onStepsChange(12f)
        holder.onCfgChange(5.5f)
        holder.onSeedChange("42")
        // The deferred save reads the prompt provider when the delay fires,
        // matching the old IO coroutine that sampled promptField.text late.
        harness.prompts.prompt = "typed later"
        delay(150)
        assertEquals(1, harness.recorder.all.size)
        val saved = harness.recorder.all.single()
        assertEquals(12f, saved.steps)
        assertEquals(5.5f, saved.cfg)
        assertEquals("42", saved.seed)
        assertEquals("typed later", saved.prompt)
    }

    @Test
    fun cancelPendingSaveAll_dropsTheQueuedSave() = runBlocking {
        val harness = harness(saveAllDelayMillis = 30L)
        val holder = harness.holder
        holder.onStepsChange(30f)
        holder.cancelPendingSaveAll()
        delay(100)
        assertTrue(harness.recorder.all.isEmpty())

        holder.onStepsChange(31f)
        delay(100)
        assertEquals(1, harness.recorder.all.size)
        assertEquals(31f, harness.recorder.all.single().steps)
    }

    // ---- holder: control handlers ----

    @Test
    fun onSizeChange_snapsToMultiplesOf64WithinSliderRange() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        holder.onSizeChange(300f)
        assertEquals(320, holder.state.width)
        assertEquals(320, holder.state.height)

        holder.onSizeChange(1000f)
        assertEquals(512, holder.state.width)
        assertEquals(512, holder.state.height)

        holder.onSizeChange(10f)
        assertEquals(128, holder.state.width)
        assertEquals(128, holder.state.height)

        delay(60)
        assertEquals(1, harness.recorder.all.size)
        assertEquals(128, harness.recorder.all.single().width)
        assertEquals(128, harness.recorder.all.single().height)
    }

    @Test
    fun onDitWidthHeightChange_snapsAndInfersAspectRatio() = runBlocking {
        val harness = harness(
            initial = GenerationParameterState(width = 1024, height = 1024, aspectRatio = "1:1"),
        )
        val holder = harness.holder
        holder.onDitWidthChange(770f)
        assertEquals(768, holder.state.width)
        assertEquals(1024, holder.state.height)
        assertEquals("3:4", holder.state.aspectRatio)

        holder.onDitHeightChange(700f)
        assertEquals(768, holder.state.width)
        assertEquals(704, holder.state.height)
        assertEquals("12:11", holder.state.aspectRatio)

        delay(60)
        val saved = harness.recorder.all.last()
        assertEquals(768, saved.width)
        assertEquals(704, saved.height)
        assertEquals("12:11", saved.aspectRatio)
    }

    @Test
    fun batchCounts_clampsToSupportedRange() = runBlocking {
        val harness = harness()
        harness.holder.onBatchCountsChange(99f)
        assertEquals(10, harness.holder.state.batchCounts)
        harness.holder.onBatchCountsChange(0f)
        assertEquals(1, harness.holder.state.batchCounts)
        delay(60)
        assertEquals(1, harness.recorder.all.single().batchCounts)
    }

    @Test
    fun useLastSeed_andUseOpenClChange_updateStateAndPersist() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        holder.onUseLastSeed(123456789L)
        holder.onUseOpenClChange(true)
        assertEquals("123456789", holder.state.seed)
        assertTrue(holder.state.useOpenCl)
        delay(60)
        val saved = harness.recorder.all.single()
        assertEquals("123456789", saved.seed)
        assertTrue(saved.useOpenCl)
    }

    @Test
    fun applyAspectRatio_onlyMutatesAndSavesWhenChanged() = runBlocking {
        val harness = harness()
        val holder = harness.holder
        assertFalse(holder.applyAspectRatio("1:1"))
        delay(50)
        assertTrue(harness.recorder.all.isEmpty())

        assertTrue(holder.applyAspectRatio("4:3"))
        assertEquals("4:3", holder.state.aspectRatio)
        delay(60)
        assertEquals(1, harness.recorder.all.size)
        assertEquals("4:3", harness.recorder.all.single().aspectRatio)
    }

    // ---- holder: writebacks ----

    @Test
    fun applyPreset_writesValuesPromptsAndPersists() = runBlocking {
        val harness = harness(
            initial = GenerationParameterState(steps = 20f, cfg = 7f, scheduler = "dpm"),
            prompts = PromptState(prompt = "current", negativePrompt = "current negative"),
        )
        val preset = GenerationPresetEntity(
            id = 1,
            name = "Portrait",
            prompt = "a portrait",
            negativePrompt = "",
            steps = 99,
            cfg = 0.2f,
            seed = 42L,
            scheduler = "euler_a_karras",
            denoiseStrength = 1.5f,
        )
        harness.holder.applyPreset(preset)
        assertEquals("a portrait", harness.prompts.prompt)
        // Blank preset fields leave existing text untouched.
        assertEquals("current negative", harness.prompts.negativePrompt)
        assertEquals(50f, harness.holder.state.steps)
        assertEquals(1f, harness.holder.state.cfg)
        assertEquals("42", harness.holder.state.seed)
        assertEquals("euler_a_karras", harness.holder.state.scheduler)
        assertEquals(1f, harness.holder.state.denoiseStrength)

        delay(60)
        val saved = harness.recorder.all.single()
        assertEquals("a portrait", saved.prompt)
        assertEquals("current negative", saved.negativePrompt)
        assertEquals(50f, saved.steps)
        assertEquals(1f, saved.cfg)
        assertEquals("42", saved.seed)
        assertEquals("euler_a_karras", saved.scheduler)
        assertEquals(1f, saved.denoiseStrength)
    }

    @Test
    fun applyReproducedParams_appliesSelectedFieldsAndReportsAspectChange() = runBlocking {
        val harness = harness(
            initial = GenerationParameterState(
                width = 1024,
                height = 1024,
                aspectRatio = "1:1",
                steps = 20f,
                cfg = 7f,
                seed = "",
                scheduler = "dpm",
                denoiseStrength = 0.6f,
            ),
            prompts = PromptState("old prompt", "old negative"),
        )
        val params = GenerationParameters(
            steps = 28,
            cfg = 5.5f,
            seed = 123L,
            prompt = "reproduced",
            negativePrompt = "reproduced negative",
            generationTime = null,
            width = 1024,
            height = 768,
            runOnCpu = false,
            denoiseStrength = 0.4f,
            scheduler = "euler_a_karras",
            mode = GenerationMode.TXT2IMG,
        )
        val changed = harness.holder.applyReproducedParams(
            params = params,
            selectedFields = ParamShareField.entries.toSet(),
            isFixedCanvas = true,
            useImg2img = true,
        )
        assertTrue(changed)
        assertEquals("4:3", harness.holder.state.aspectRatio)
        assertEquals("reproduced", harness.prompts.prompt)
        assertEquals("reproduced negative", harness.prompts.negativePrompt)
        assertEquals(28f, harness.holder.state.steps)
        assertEquals(5.5f, harness.holder.state.cfg)
        assertEquals("123", harness.holder.state.seed)
        assertEquals("euler_a_karras", harness.holder.state.scheduler)
        assertEquals(0.4f, harness.holder.state.denoiseStrength)

        delay(60)
        assertTrue(harness.recorder.ultrafix.isEmpty())
        val saved = harness.recorder.all.single()
        assertEquals("reproduced", saved.prompt)
        assertEquals("4:3", saved.aspectRatio)
        assertEquals(28f, saved.steps)
    }

    @Test
    fun applyReproducedParams_noAspectChangeWhenDynamicOrUnchanged() = runBlocking {
        val harness = harness(
            initial = GenerationParameterState(aspectRatio = "4:3"),
            prompts = PromptState("old", "old negative"),
        )
        val params = GenerationParameters(
            steps = 20,
            cfg = 7f,
            seed = null,
            prompt = "reproduced",
            negativePrompt = "reproduced negative",
            generationTime = null,
            width = 1024,
            height = 768,
            runOnCpu = false,
        )
        // Non fixed-canvas models never derive an aspect ratio update.
        assertFalse(
            harness.holder.applyReproducedParams(
                params = params,
                selectedFields = setOf(ParamShareField.PROMPT),
                isFixedCanvas = false,
                useImg2img = true,
            ),
        )
        assertEquals("4:3", harness.holder.state.aspectRatio)

        // Fixed canvas already at 4:3 also produces no change.
        assertFalse(
            harness.holder.applyReproducedParams(
                params = params,
                selectedFields = setOf(ParamShareField.PROMPT),
                isFixedCanvas = true,
                useImg2img = true,
            ),
        )
        assertEquals("4:3", harness.holder.state.aspectRatio)
    }

    @Test
    fun applyReproducedParams_routesUltrafixFieldsAndSavesBothRecords() = runBlocking {
        val harness = harness(
            initial = GenerationParameterState(steps = 20f, denoiseStrength = 0.6f),
            initialUltrafix = UltrafixParameterState(
                steps = 10f,
                denoiseSteps = 9,
                qualityDenoise = true,
            ),
        )
        val recorded = GenerationParameters(
            steps = 10,
            cfg = 1f,
            seed = 7L,
            prompt = "repair",
            negativePrompt = "",
            generationTime = null,
            width = 2048,
            height = 2048,
            runOnCpu = false,
            denoiseStrength = 0.35f,
            mode = GenerationMode.ULTRAFIX,
        )
        val changed = harness.holder.applyReproducedParams(
            params = recorded,
            selectedFields = setOf(ParamShareField.STEPS, ParamShareField.DENOISE_STRENGTH),
            isFixedCanvas = false,
            useImg2img = false,
        )
        assertFalse(changed)
        // 4 of 10 steps; main controls stay untouched.
        assertEquals(10f, harness.holder.ultrafixState.steps)
        assertEquals(4, harness.holder.ultrafixState.denoiseSteps)
        assertTrue(harness.holder.ultrafixState.qualityDenoise)
        assertEquals(20f, harness.holder.state.steps)
        assertEquals(0.6f, harness.holder.state.denoiseStrength)

        delay(60)
        assertEquals(1, harness.recorder.ultrafix.size)
        assertEquals(10f, harness.recorder.ultrafix.single().steps)
        assertEquals(4, harness.recorder.ultrafix.single().denoiseSteps)
        assertTrue(harness.recorder.ultrafix.single().qualityDenoise)
        assertEquals(1, harness.recorder.all.size)
        // The main generation steps stay untouched by an UltraFix reproduce.
        assertEquals(20f, harness.recorder.all.single().steps)
    }

    @Test
    fun applyImportedParams_onlyWritesSelectedFieldsAndPersists() = runBlocking {
        val harness = harness(
            initial = GenerationParameterState(
                steps = 20f,
                cfg = 7f,
                seed = "1",
                scheduler = "dpm",
                denoiseStrength = 0.6f,
            ),
            prompts = PromptState("old prompt", "old negative"),
        )
        val imported = ImportedParams(
            prompt = "imported prompt",
            negativePrompt = "imported negative",
            steps = 33,
            cfg = 4.2f,
            seed = 987L,
            scheduler = "euler",
            denoiseStrength = 0.25f,
        )
        harness.holder.applyImportedParams(
            imported = imported,
            selectedFields = setOf(ParamShareField.PROMPT, ParamShareField.CFG, ParamShareField.SEED),
        )
        assertEquals("imported prompt", harness.prompts.prompt)
        assertEquals("old negative", harness.prompts.negativePrompt)
        assertEquals(4.2f, harness.holder.state.cfg)
        assertEquals("987", harness.holder.state.seed)
        assertEquals(20f, harness.holder.state.steps)
        assertEquals("dpm", harness.holder.state.scheduler)
        assertEquals(0.6f, harness.holder.state.denoiseStrength)

        delay(60)
        val saved = harness.recorder.all.single()
        assertEquals("imported prompt", saved.prompt)
        assertEquals("old negative", saved.negativePrompt)
        assertEquals(4.2f, saved.cfg)
        assertEquals("987", saved.seed)
        assertEquals(20f, saved.steps)
    }

    @Test
    fun applyResetDefaults_restoresControlsButKeepsLiveSizeAndPersistsDefaultCanvas() = runBlocking {
        val harness = harness(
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
            prompts = PromptState("old prompt", "old negative"),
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
        harness.holder.applyResetDefaults(
            defaults = defaults,
            usesFixedCanvas = false,
            runOnCpu = true,
            isDit = false,
        )
        assertEquals("reset prompt", harness.prompts.prompt)
        assertEquals("reset negative", harness.prompts.negativePrompt)
        assertEquals(20f, harness.holder.state.steps)
        assertEquals(7f, harness.holder.state.cfg)
        assertEquals("", harness.holder.state.seed)
        assertEquals(1, harness.holder.state.batchCounts)
        assertEquals("dpm", harness.holder.state.scheduler)
        assertEquals("1:1", harness.holder.state.aspectRatio)
        assertEquals(0.6f, harness.holder.state.denoiseStrength)
        // Live size is intentionally left untouched by reset (existing behavior).
        assertEquals(768, harness.holder.state.width)
        assertEquals(768, harness.holder.state.height)

        delay(60)
        val saved = harness.recorder.all.single()
        assertEquals("reset prompt", saved.prompt)
        assertEquals("reset negative", saved.negativePrompt)
        assertEquals(256, saved.width)
        assertEquals(256, saved.height)
        assertTrue(saved.useOpenCl)
        assertEquals(1, saved.batchCounts)
        assertEquals("dpm", saved.scheduler)
        assertEquals("1:1", saved.aspectRatio)
    }

    // ---- holder: UltraFix and resolution ----

    @Test
    fun ultrafixSettings_clampDenoiseAndPersistIndependently() = runBlocking {
        val harness = harness(
            initialUltrafix = UltrafixParameterState(
                steps = 10f,
                denoiseSteps = 7,
                qualityDenoise = true,
            ),
        )
        val holder = harness.holder
        holder.applyLoadedUltrafixPreferences(steps = 4f, denoiseSteps = 7, qualityDenoise = false)
        assertEquals(4f, holder.ultrafixState.steps)
        assertEquals(4, holder.ultrafixState.denoiseSteps)
        assertFalse(holder.ultrafixState.qualityDenoise)

        // Raising steps never bumps the existing denoise-step count.
        holder.onUltrafixStepsChange(18f)
        assertEquals(18f, holder.ultrafixState.steps)
        assertEquals(4, holder.ultrafixState.denoiseSteps)

        // Lowering steps clamps the denoise-step count down to the new cap.
        holder.onUltrafixStepsChange(2f)
        assertEquals(2, holder.ultrafixState.denoiseSteps)

        holder.onUltrafixDenoiseStepsChange(1)
        holder.onUltrafixQualityDenoiseChange(true)
        assertEquals(1, holder.ultrafixState.denoiseSteps)
        assertTrue(holder.ultrafixState.qualityDenoise)

        delay(60)
        assertEquals(1, harness.recorder.ultrafix.size)
        assertEquals(UltrafixParameterState(2f, 1, true), harness.recorder.ultrafix.single())
        // UltraFix saves never touch the main parameter record.
        assertTrue(harness.recorder.all.isEmpty())

        holder.restoreUltrafixDefaults()
        assertEquals(UltrafixParameterState(), holder.ultrafixState)
        delay(60)
        assertEquals(UltrafixParameterState(), harness.recorder.ultrafix.last())
    }

    @Test
    fun applyResolution_updatesLiveSizeAndPersistsImmediately() = runBlocking {
        val harness = harness()
        harness.holder.applyResolution(1024, 768)
        // Live Compose state updates synchronously.
        assertEquals(1024, harness.holder.widthState.intValue)
        assertEquals(768, harness.holder.heightState.intValue)
        assertEquals(1024, harness.holder.state.width)
        assertEquals(768, harness.holder.state.height)
        delay(20)
        assertEquals(listOf(1024 to 768), harness.recorder.resolutions)
        assertTrue(harness.recorder.all.isEmpty())
    }
}
