package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunGenerationStateHolderTest {
    private fun sampleTemplate() = GenerationParameters(
        steps = 0,
        cfg = 0f,
        seed = 0,
        prompt = "",
        negativePrompt = "",
        generationTime = "",
        width = 512,
        height = 512,
        runOnCpu = false,
    )

    private fun sampleParameters(
        prompt: String = "a cat",
        negativePrompt: String = "blurry",
        steps: Float = 12.6f,
        cfg: Float = 7f,
        seed: String = "42",
        denoiseStrength: Float = 0.55f,
        useOpenCl: Boolean = true,
        scheduler: String = "dpm",
        aspectRatio: String = "3:2",
        width: Int = 1024,
        height: Int = 1024,
    ) = GenerationParameterState(
        prompt = prompt,
        negativePrompt = negativePrompt,
        steps = steps,
        cfg = cfg,
        seed = seed,
        denoiseStrength = denoiseStrength,
        useOpenCl = useOpenCl,
        batchCounts = 3,
        scheduler = scheduler,
        aspectRatio = aspectRatio,
        width = width,
        height = height,
    )

    // --- Template and request builders -------------------------------------

    @Test
    fun initialGenerationTemplate_resolvesModelClassDefaults() {
        val standard = initialGenerationTemplate(
            usesFixedCanvas = false,
            runOnCpu = false,
            isDit = false,
        )
        assertEquals(512, standard.width)
        assertEquals(512, standard.height)
        assertEquals(0, standard.steps)
        assertEquals(0f, standard.cfg)
        assertEquals(0L, standard.seed)
        assertEquals("", standard.prompt)
        assertEquals("", standard.negativePrompt)
        assertEquals("", standard.generationTime)
        assertFalse(standard.runOnCpu)

        val fixed = initialGenerationTemplate(
            usesFixedCanvas = true,
            runOnCpu = false,
            isDit = false,
        )
        assertEquals(1024, fixed.width)
        assertEquals(1024, fixed.height)

        val cpu = initialGenerationTemplate(
            usesFixedCanvas = false,
            runOnCpu = true,
            isDit = false,
        )
        assertEquals(256, cpu.width)
        assertEquals(256, cpu.height)
        assertTrue(cpu.runOnCpu)

        val dit = initialGenerationTemplate(
            usesFixedCanvas = false,
            runOnCpu = true,
            isDit = true,
        )
        assertEquals(1024, dit.width)
        assertEquals(1024, dit.height)
    }

    @Test
    fun buildPromptGenerationTemplate_copiesFieldsAndZerosSeed() {
        val template = buildPromptGenerationTemplate(
            steps = 20,
            cfg = 5.5f,
            prompt = "p",
            negativePrompt = "n",
            width = 768,
            height = 512,
            runOnCpu = true,
            denoiseStrength = 0.4f,
            useOpenCL = true,
            scheduler = "euler_a",
        )

        assertEquals(20, template.steps)
        assertEquals(5.5f, template.cfg)
        assertEquals(0L, template.seed)
        assertEquals("p", template.prompt)
        assertEquals("n", template.negativePrompt)
        assertEquals("", template.generationTime)
        assertEquals(768, template.width)
        assertEquals(512, template.height)
        assertTrue(template.runOnCpu)
        assertEquals(0.4f, template.denoiseStrength)
        assertTrue(template.useOpenCL)
        assertEquals("euler_a", template.scheduler)
        assertEquals(GenerationMode.UNKNOWN, template.mode)
    }

    @Test
    fun buildUltrafixGenerationTemplate_forcesCpuAndOpenClOff() {
        val template = buildUltrafixGenerationTemplate(
            steps = 8,
            cfg = 1f,
            prompt = "quality",
            negativePrompt = "neg",
            width = 2048,
            height = 1536,
            denoiseStrength = 0.4375f,
            scheduler = "dpm",
        )

        assertEquals(8, template.steps)
        assertEquals(1f, template.cfg)
        assertEquals(0L, template.seed)
        assertEquals("quality", template.prompt)
        assertEquals("neg", template.negativePrompt)
        assertEquals("", template.generationTime)
        assertEquals(2048, template.width)
        assertEquals(1536, template.height)
        assertFalse(template.runOnCpu)
        assertEquals(0.4375f, template.denoiseStrength)
        assertFalse(template.useOpenCL)
        assertEquals("dpm", template.scheduler)
    }

    @Test
    fun buildUltrafixServiceExtras_includesParsableSeedAndAllUltrafixFields() {
        val extras = buildUltrafixServiceExtras(
            prompt = "quality",
            negativePrompt = "neg",
            steps = 8,
            cfg = 1f,
            seedText = "12345",
            width = 2048,
            height = 1536,
            denoiseStrength = 0.4375f,
            scheduler = "dpm",
            tileSize = 1024,
            backendHost = "localhost:8081",
        )

        assertEquals(
            mapOf(
                "prompt" to "quality",
                "negative_prompt" to "neg",
                "steps" to 8,
                "cfg" to 1f,
                "seed" to 12345L,
                "width" to 2048,
                "height" to 1536,
                "effective_width" to 2048,
                "effective_height" to 1536,
                "denoise_strength" to 0.4375f,
                "scheduler" to "dpm",
                "ultrafix" to true,
                "ultrafix_tile_size" to 1024,
                "backend_host" to "localhost:8081",
            ),
            extras,
        )
        assertFalse(extras.containsKey("use_opencl"))
        assertFalse(extras.containsKey("aspect_ratio"))
        assertFalse(extras.containsKey("batch_index"))
    }

    @Test
    fun buildUltrafixServiceExtras_omitsSeedWhenBlankOrUnparsable() {
        val blank = buildUltrafixServiceExtras(
            prompt = "p",
            negativePrompt = "n",
            steps = 8,
            cfg = 1f,
            seedText = "   ",
            width = 1024,
            height = 1024,
            denoiseStrength = 0.5f,
            scheduler = "dpm",
            tileSize = 512,
            backendHost = "host:8081",
        )
        val invalid = buildUltrafixServiceExtras(
            prompt = "p",
            negativePrompt = "n",
            steps = 8,
            cfg = 1f,
            seedText = "not-a-number",
            width = 1024,
            height = 1024,
            denoiseStrength = 0.5f,
            scheduler = "dpm",
            tileSize = 512,
            backendHost = "host:8081",
        )

        assertFalse(blank.containsKey("seed"))
        assertFalse(invalid.containsKey("seed"))
        assertEquals(true, blank["ultrafix"])
        assertEquals("host:8081", invalid["backend_host"])
    }

    @Test
    fun effectiveGenerationSize_cropsOnlyForFixedCanvasNonSquareRatio() {
        assertEquals(
            Pair(1024, 680),
            effectiveGenerationSize(
                usesFixedCanvas = true,
                aspectRatio = "3:2",
                width = 1024,
                height = 1024,
            ),
        )
        assertEquals(
            Pair(1024, 1024),
            effectiveGenerationSize(
                usesFixedCanvas = true,
                aspectRatio = "1:1",
                width = 1024,
                height = 1024,
            ),
        )
        assertEquals(
            Pair(768, 512),
            effectiveGenerationSize(
                usesFixedCanvas = false,
                aspectRatio = "3:2",
                width = 768,
                height = 512,
            ),
        )
    }

    @Test
    fun buildBatchGenerationRequest_mapsLiveParametersAndFlags() {
        val request = buildBatchGenerationRequest(
            parameters = sampleParameters(),
            hasReferenceImages = true,
            hasImage = true,
            hasMask = true,
            effectiveWidth = 1024,
            effectiveHeight = 680,
        )

        assertEquals("a cat", request.prompt)
        assertEquals("blurry", request.negativePrompt)
        assertEquals(13, request.steps)
        assertEquals(7f, request.cfg)
        assertEquals(42L, request.seed)
        assertEquals(1024, request.width)
        assertEquals(1024, request.height)
        assertEquals(1024, request.effectiveWidth)
        assertEquals(680, request.effectiveHeight)
        assertEquals(0.55f, request.denoiseStrength)
        assertTrue(request.useOpenCl)
        assertEquals("dpm", request.scheduler)
        assertEquals("3:2", request.aspectRatio)
        assertTrue(request.hasReferenceImages)
        assertTrue(request.hasImage)
        assertTrue(request.hasMask)
    }

    @Test
    fun buildBatchGenerationRequest_blankSeedBecomesNullAndFlagsCanBeOff() {
        val request = buildBatchGenerationRequest(
            parameters = sampleParameters(seed = " , "),
            hasReferenceImages = false,
            hasImage = false,
            hasMask = false,
            effectiveWidth = 768,
            effectiveHeight = 512,
        )

        assertNull(request.seed)
        assertFalse(request.hasReferenceImages)
        assertFalse(request.hasImage)
        assertFalse(request.hasMask)
    }

    // --- Pure reducer transitions ------------------------------------------

    @Test
    fun reduceServiceProgress_startsClockOnFirstFrameAndKeepsIt() {
        val started = reduceRunGenerationState(
            RunGenerationState(),
            RunGenerationEvent.ServiceProgress(progress = 0.2f, nowMillis = 1000L),
        )
        assertTrue(started.isRunning)
        assertEquals(0.2f, started.progress)
        assertEquals(1000L, started.generationStartTime)

        val advanced = reduceRunGenerationState(
            started,
            RunGenerationEvent.ServiceProgress(progress = 0.6f, nowMillis = 1600L),
        )
        assertTrue(advanced.isRunning)
        assertEquals(0.6f, advanced.progress)
        assertEquals(1000L, advanced.generationStartTime)
    }

    @Test
    fun reduceServiceCompleted_clearsTimingKeepsRunningAndReplacesSeedConditionally() {
        val running = RunGenerationState(
            isRunning = true,
            progress = 0.7f,
            generationStartTime = 1000L,
            returnedSeed = 7L,
        )

        val noSeed = reduceRunGenerationState(running, RunGenerationEvent.ServiceCompleted(seed = null))
        assertEquals(0f, noSeed.progress)
        assertNull(noSeed.generationStartTime)
        assertTrue(noSeed.isRunning)
        assertEquals(7L, noSeed.returnedSeed)

        val withSeed = reduceRunGenerationState(noSeed, RunGenerationEvent.ServiceCompleted(seed = 99L))
        assertEquals(99L, withSeed.returnedSeed)
    }

    @Test
    fun reduceServiceError_stopsRunClearsProgressAndStartTime() {
        val running = RunGenerationState(
            isRunning = true,
            progress = 0.5f,
            generationStartTime = 1200L,
            currentBatchIndex = 2,
        )

        val failed = reduceRunGenerationState(running, RunGenerationEvent.ServiceError("boom"))

        assertEquals("boom", failed.errorMessage)
        assertFalse(failed.isRunning)
        assertEquals(0f, failed.progress)
        assertNull(failed.generationStartTime)
        assertEquals(2, failed.currentBatchIndex)
    }

    @Test
    fun reduceServiceIdle_matchesLegacyElseBranchOnly() {
        val state = RunGenerationState(
            isRunning = true,
            progress = 0.5f,
            errorMessage = "old",
            generationStartTime = 100L,
            currentBatchIndex = 3,
            returnedSeed = 5L,
        )

        val idle = reduceRunGenerationState(state, RunGenerationEvent.ServiceIdle)

        assertFalse(idle.isRunning)
        assertEquals(0f, idle.progress)
        assertEquals("old", idle.errorMessage)
        assertEquals(100L, idle.generationStartTime)
        assertEquals(3, idle.currentBatchIndex)
        assertEquals(5L, idle.returnedSeed)
    }

    @Test
    fun reduceBackendTransitions_handleCheckingHealthyFailureAndRestart() {
        val initial = RunGenerationState()
        assertTrue(initial.isCheckingBackend)
        assertFalse(initial.backendReady)

        val catalogMissing = reduceRunGenerationState(
            initial,
            RunGenerationEvent.BackendCheckingChanged(checking = false),
        )
        assertFalse(catalogMissing.isCheckingBackend)
        assertEquals(0, catalogMissing.backendRestartTrigger)

        val healthy = reduceRunGenerationState(
            catalogMissing,
            RunGenerationEvent.BackendHealthy,
        )
        assertFalse(healthy.isCheckingBackend)
        assertTrue(healthy.backendReady)

        val failed = reduceRunGenerationState(
            RunGenerationState(backendReady = true, isCheckingBackend = true),
            RunGenerationEvent.BackendFailed("backend failed"),
        )
        assertFalse(failed.isCheckingBackend)
        assertEquals("backend failed", failed.errorMessage)
        assertTrue(failed.backendReady)

        val triggered = reduceRunGenerationState(healthy, RunGenerationEvent.TriggerBackendCheck)
        assertEquals(1, triggered.backendRestartTrigger)
        assertTrue(triggered.backendReady)

        val restart = reduceRunGenerationState(triggered, RunGenerationEvent.RequestBackendRestart)
        assertEquals(2, restart.backendRestartTrigger)
        assertTrue(restart.isCheckingBackend)
        assertFalse(restart.backendReady)
    }

    @Test
    fun reduceBatchLifecycle_tracksIndexAndResetsOnFinish() {
        val started = reduceRunGenerationState(
            RunGenerationState(isRunning = true),
            RunGenerationEvent.BatchStarted(index = 2),
        )
        assertEquals(2, started.currentBatchIndex)

        val finished = reduceRunGenerationState(started, RunGenerationEvent.BatchFinished)
        assertEquals(0, finished.currentBatchIndex)
        assertFalse(finished.isRunning)

        val stopped = reduceRunGenerationState(started, RunGenerationEvent.GenerationStopped)
        assertFalse(stopped.isRunning)
        assertEquals(2, stopped.currentBatchIndex)
    }

    @Test
    fun reduceInterruptDialogAndInterrupted_matchLegacyFlags() {
        val requested = reduceRunGenerationState(
            RunGenerationState(),
            RunGenerationEvent.InterruptDialogRequested,
        )
        assertTrue(requested.isInterruptDialogVisible)

        val dismissed = reduceRunGenerationState(
            requested,
            RunGenerationEvent.InterruptDialogDismissed,
        )
        assertFalse(dismissed.isInterruptDialogVisible)

        val interrupted = reduceRunGenerationState(
            RunGenerationState(
                isRunning = true,
                progress = 0.8f,
                currentBatchIndex = 2,
                generationStartTime = 123L,
                errorMessage = "keep",
                returnedSeed = 9L,
                backendReady = true,
            ),
            RunGenerationEvent.Interrupted,
        )
        assertFalse(interrupted.isRunning)
        assertEquals(0f, interrupted.progress)
        assertEquals(0, interrupted.currentBatchIndex)
        assertNull(interrupted.generationStartTime)
        assertEquals("keep", interrupted.errorMessage)
        assertEquals(9L, interrupted.returnedSeed)
        assertTrue(interrupted.backendReady)
    }

    @Test
    fun reduceCleanup_resetsRunButPreservesBackendAndSeed() {
        val cleaned = reduceRunGenerationState(
            RunGenerationState(
                isRunning = true,
                progress = 0.9f,
                errorMessage = "old error",
                currentBatchIndex = 3,
                generationStartTime = 500L,
                returnedSeed = 11L,
                backendRestartTrigger = 4,
                isCheckingBackend = true,
                backendReady = true,
                hasInitialized = true,
            ),
            RunGenerationEvent.Cleanup,
        )

        assertFalse(cleaned.isRunning)
        assertEquals(0f, cleaned.progress)
        assertNull(cleaned.errorMessage)
        assertEquals(0, cleaned.currentBatchIndex)
        assertNull(cleaned.generationStartTime)
        assertEquals(11L, cleaned.returnedSeed)
        assertEquals(4, cleaned.backendRestartTrigger)
        assertTrue(cleaned.isCheckingBackend)
        assertTrue(cleaned.backendReady)
        assertTrue(cleaned.hasInitialized)
    }

    @Test
    fun reduceMiscEvents_initializedClockTemplateAndErrorDismiss() {
        val template = sampleTemplate().copy(prompt = "updated")
        val state = RunGenerationState()
            .let { reduceRunGenerationState(it, RunGenerationEvent.Initialized) }
            .let { reduceRunGenerationState(it, RunGenerationEvent.ProgressClockSampled(4321L)) }
            .let { reduceRunGenerationState(it, RunGenerationEvent.TemplateUpdated(template)) }
            .let { reduceRunGenerationState(it, RunGenerationEvent.ServiceError("bad")) }
            .let { reduceRunGenerationState(it, RunGenerationEvent.ErrorDismissed) }

        assertTrue(state.hasInitialized)
        assertEquals(4321L, state.progressClockMillis)
        assertEquals(template, state.template)
        assertNull(state.errorMessage)

        val resetClock = reduceRunGenerationState(state, RunGenerationEvent.ProgressClockReset)
        assertEquals(0L, resetClock.progressClockMillis)
    }

    // --- State holder methods ----------------------------------------------

    @Test
    fun holder_initialState_reflectsTemplateAndDefaults() {
        val template = sampleTemplate().copy(width = 768, height = 768)
        val holder = RunGenerationStateHolder(initialTemplate = template)

        val state = holder.state
        assertEquals(template, state.template)
        assertFalse(state.isRunning)
        assertEquals(0f, state.progress)
        assertNull(state.errorMessage)
        assertTrue(state.isCheckingBackend)
        assertFalse(state.backendReady)
        assertFalse(state.hasInitialized)
        assertFalse(state.isInterruptDialogVisible)
        assertNull(state.generationStartTime)
        assertEquals(0, state.currentBatchIndex)
    }

    @Test
    fun holder_onServiceProgressAndCompleted_computesDurationWithInjectedClock() {
        var now = 1000L
        val holder = RunGenerationStateHolder(
            initialTemplate = sampleTemplate(),
            clock = { now },
        )

        holder.onServiceProgress(0.1f)
        assertEquals(1000L, holder.state.generationStartTime)
        assertTrue(holder.state.isRunning)

        now = 3500L
        val duration = holder.onServiceCompleted(seed = 123L)
        assertEquals("2.5s", duration)
        assertEquals(0f, holder.state.progress)
        assertNull(holder.state.generationStartTime)
        assertEquals(123L, holder.state.returnedSeed)
        assertTrue(holder.state.isRunning)

        now = 5000L
        val secondDuration = holder.onServiceCompleted(seed = null)
        assertNull(secondDuration)
        assertEquals(123L, holder.state.returnedSeed)
    }

    @Test
    fun holder_onServiceCompleted_withoutProgressFrameReturnsNullDuration() {
        val holder = RunGenerationStateHolder(initialTemplate = sampleTemplate())

        val duration = holder.onServiceCompleted(seed = 42L)

        assertNull(duration)
        assertEquals(42L, holder.state.returnedSeed)
        assertEquals(0f, holder.state.progress)
    }

    @Test
    fun holder_progressClockSamplesWithClockAndResets() {
        var now = 1500L
        val holder = RunGenerationStateHolder(
            initialTemplate = sampleTemplate(),
            clock = { now },
        )

        holder.sampleProgressClock()
        assertEquals(1500L, holder.state.progressClockMillis)

        now = 2000L
        holder.sampleProgressClock()
        assertEquals(2000L, holder.state.progressClockMillis)

        holder.resetProgressClock()
        assertEquals(0L, holder.state.progressClockMillis)
    }

    @Test
    fun holder_backendMethodsDelegateToReducer() {
        val holder = RunGenerationStateHolder(initialTemplate = sampleTemplate())

        holder.onBackendCheckingChanged(false)
        assertFalse(holder.state.isCheckingBackend)

        holder.onBackendHealthy()
        assertFalse(holder.state.isCheckingBackend)
        assertTrue(holder.state.backendReady)

        holder.triggerBackendCheck()
        assertEquals(1, holder.state.backendRestartTrigger)

        holder.onRemoteSelectFailed("select failed")
        assertFalse(holder.state.isCheckingBackend)
        assertEquals("select failed", holder.state.errorMessage)

        holder.requestBackendRestart()
        assertTrue(holder.state.isCheckingBackend)
        assertFalse(holder.state.backendReady)
        assertEquals(2, holder.state.backendRestartTrigger)

        holder.onBackendUnhealthy("health failed")
        assertFalse(holder.state.isCheckingBackend)
        assertEquals("health failed", holder.state.errorMessage)
    }

    @Test
    fun holder_runLifecycleMethodsDelegateToReducer() {
        val holder = RunGenerationStateHolder(initialTemplate = sampleTemplate())

        holder.onServiceProgress(0.3f)
        holder.onBatchStarted(2)
        assertEquals(2, holder.state.currentBatchIndex)

        holder.onBatchFinished()
        assertFalse(holder.state.isRunning)
        assertEquals(0, holder.state.currentBatchIndex)

        holder.requestInterruptDialog()
        assertTrue(holder.state.isInterruptDialogVisible)
        holder.dismissInterruptDialog()
        assertFalse(holder.state.isInterruptDialogVisible)

        holder.onServiceProgress(0.4f)
        holder.onInterrupted()
        assertFalse(holder.state.isRunning)
        assertEquals(0f, holder.state.progress)

        holder.requestInterruptDialog()
        holder.onServiceError("error")
        assertTrue(holder.state.isInterruptDialogVisible)
        holder.dismissError()
        assertNull(holder.state.errorMessage)
        assertFalse(holder.state.isRunning)

        holder.onServiceError("again")
        holder.onCleanup()
        assertNull(holder.state.errorMessage)
        assertFalse(holder.state.isRunning)

        holder.markInitialized()
        assertTrue(holder.state.hasInitialized)

        holder.onServiceProgress(0.2f)
        holder.onGenerationStopped()
        assertFalse(holder.state.isRunning)
    }

    @Test
    fun holder_updateTemplate_replacesTemplateAndOtherStateSurvives() {
        val holder = RunGenerationStateHolder(initialTemplate = sampleTemplate())
        holder.onServiceProgress(0.25f)
        val template = sampleTemplate().copy(prompt = "next", steps = 12, width = 1024, height = 768)

        holder.updateTemplate(template)
        holder.onServiceIdle()

        assertEquals(template, holder.state.template)
        assertFalse(holder.state.isRunning)
    }

    @Test
    fun toProgressUiState_mapsExecutionSnapshotForProgressCard() {
        val state = RunGenerationState(
            isRunning = true,
            progress = 0.4f,
            currentBatchIndex = 2,
            generationStartTime = 1000L,
            progressClockMillis = 2500L,
        )

        val uiState = state.toProgressUiState(batchCount = 4)

        assertTrue(uiState.visible)
        assertEquals(0.4f, uiState.progress)
        assertEquals(2, uiState.currentBatchIndex)
        assertEquals(4, uiState.batchCount)
        assertEquals(1000L, uiState.startedAtMillis)
        assertEquals(2500L, uiState.clockMillis)
        assertEquals(40, uiState.percent)
        assertNotNull(uiState.remainingMillis())
        assertEquals(2250L, uiState.remainingMillis())

        val idleState = RunGenerationState(isRunning = false, progress = 0.9f)
        val idleUi = idleState.toProgressUiState(batchCount = 1)
        assertFalse(idleUi.visible)
        assertEquals(0, idleUi.currentBatchIndex)
        assertEquals(1, idleUi.batchCount)
        assertNull(idleUi.remainingMillis())
    }
}
