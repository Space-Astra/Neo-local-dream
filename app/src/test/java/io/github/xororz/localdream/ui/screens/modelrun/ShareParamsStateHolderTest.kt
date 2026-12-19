package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShare
import io.github.xororz.localdream.utils.ParamShareField
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareParamsStateHolderTest {
    private class Recorder {
        var clipboardRaw: String? = null
        var clipboardReads = 0
        var clipboardClears = 0
        var clearShouldThrow = false
        val persistedUseBase64 = mutableListOf<Boolean>()
        val persistedClearClipboard = mutableListOf<Boolean>()
        val appliedImports = mutableListOf<Pair<ImportedParams, Set<ParamShareField>>>()
    }

    private class Harness(
        val holder: ShareParamsStateHolder,
        val recorder: Recorder,
    )

    private fun CoroutineScope.harness(
        clipboardRaw: String? = null,
        useBase64Initial: Boolean = true,
        clearClipboardOnImportInitial: Boolean = true,
    ): Harness {
        val recorder = Recorder()
        recorder.clipboardRaw = clipboardRaw
        val holder = ShareParamsStateHolder(
            scope = this,
            persistUseBase64 = { recorder.persistedUseBase64 += it },
            persistClearClipboardOnImport = { recorder.persistedClearClipboard += it },
            readClipboardText = {
                recorder.clipboardReads++
                recorder.clipboardRaw
            },
            clearClipboardAction = {
                recorder.clipboardClears++
                if (recorder.clearShouldThrow) throw IllegalStateException("clipboard busy")
            },
            applyImportedParams = { imported, fields ->
                recorder.appliedImports += imported to fields
            },
            useBase64Initial = useBase64Initial,
            clearClipboardOnImportInitial = clearClipboardOnImportInitial,
        )
        return Harness(holder = holder, recorder = recorder)
    }

    private fun sharedPayload(
        prompt: String = "shared prompt",
        steps: Int = 24,
        cfg: Float = 6.5f,
        base64: Boolean = true,
    ): String {
        val params = GenerationParameters(
            steps = steps,
            cfg = cfg,
            seed = 42L,
            prompt = prompt,
            negativePrompt = "shared negative",
            generationTime = "1.2s",
            width = 768,
            height = 1024,
            runOnCpu = false,
            denoiseStrength = 0.4f,
            useOpenCL = true,
            scheduler = "euler",
            mode = GenerationMode.IMG2IMG,
        )
        val json = ParamShare.buildJson(
            params,
            modelId = "sdxl",
            fields = ParamShareField.entries.toSet(),
        )
        return ParamShare.encodeForClipboard(json, base64)
    }

    private fun recordedParams(
        steps: Int = 20,
        prompt: String = "recorded prompt",
    ) = GenerationParameters(
        steps = steps,
        cfg = 7f,
        seed = 123L,
        prompt = prompt,
        negativePrompt = "recorded negative",
        generationTime = "2.4s",
        width = 1024,
        height = 1024,
        runOnCpu = false,
        denoiseStrength = 0.6f,
        useOpenCL = false,
        scheduler = "dpm",
        mode = GenerationMode.TXT2IMG,
    )

    // ---- pure rules ----

    @Test
    fun resolveLiveShareMode_prefersReferenceEditingThenInpaintThenImg2img() {
        assertEquals(
            GenerationMode.EDIT,
            resolveLiveShareMode(
                supportsReferenceEditing = true,
                hasBaseImage = true,
                hasEditReferences = false,
                isInpaintMode = false,
            ),
        )
        assertEquals(
            GenerationMode.EDIT,
            resolveLiveShareMode(
                supportsReferenceEditing = true,
                hasBaseImage = false,
                hasEditReferences = true,
                isInpaintMode = false,
            ),
        )
        // Native reference editing still wins when inpaint is also flagged.
        assertEquals(
            GenerationMode.EDIT,
            resolveLiveShareMode(
                supportsReferenceEditing = true,
                hasBaseImage = true,
                hasEditReferences = false,
                isInpaintMode = true,
            ),
        )
        assertEquals(
            GenerationMode.INPAINT,
            resolveLiveShareMode(
                supportsReferenceEditing = false,
                hasBaseImage = true,
                hasEditReferences = true,
                isInpaintMode = true,
            ),
        )
        assertEquals(
            GenerationMode.INPAINT,
            resolveLiveShareMode(
                supportsReferenceEditing = true,
                hasBaseImage = false,
                hasEditReferences = false,
                isInpaintMode = true,
            ),
        )
        assertEquals(
            GenerationMode.IMG2IMG,
            resolveLiveShareMode(
                supportsReferenceEditing = false,
                hasBaseImage = true,
                hasEditReferences = true,
                isInpaintMode = false,
            ),
        )
        assertEquals(
            GenerationMode.TXT2IMG,
            resolveLiveShareMode(
                supportsReferenceEditing = true,
                hasBaseImage = false,
                hasEditReferences = false,
                isInpaintMode = false,
            ),
        )
    }

    @Test
    fun buildLiveShareParameters_copiesControlsAndParsesSeedLeniently() {
        val params = buildLiveShareParameters(
            steps = 30,
            cfg = 7.5f,
            seedText = "9876543210123",
            prompt = "sunset over hills",
            negativePrompt = "blurry",
            width = 1024,
            height = 768,
            runOnCpu = true,
            denoiseStrength = 0.55f,
            useOpenCL = true,
            scheduler = "dpmpp_2m",
            mode = GenerationMode.IMG2IMG,
        )
        assertEquals(30, params.steps)
        assertEquals(7.5f, params.cfg)
        assertEquals(9876543210123L, params.seed)
        assertEquals("sunset over hills", params.prompt)
        assertEquals("blurry", params.negativePrompt)
        assertNull(params.generationTime)
        assertEquals(1024, params.width)
        assertEquals(768, params.height)
        assertTrue(params.runOnCpu)
        assertEquals(0.55f, params.denoiseStrength)
        assertTrue(params.useOpenCL)
        assertEquals("dpmpp_2m", params.scheduler)
        assertEquals(GenerationMode.IMG2IMG, params.mode)

        fun seedFor(seedText: String): Long? = buildLiveShareParameters(
            steps = 10,
            cfg = 1f,
            seedText = seedText,
            prompt = "",
            negativePrompt = "",
            width = 512,
            height = 512,
            runOnCpu = false,
            denoiseStrength = 0.6f,
            useOpenCL = false,
            scheduler = "dpm",
            mode = GenerationMode.TXT2IMG,
        ).seed

        assertNull(seedFor(""))
        assertNull(seedFor("random"))
        assertEquals(-7L, seedFor("-7"))
    }

    @Test
    fun shouldProbeClipboardForSharedParams_gatesOnInitializationReadinessAndOneShotFlag() {
        fun probe(
            alreadyChecked: Boolean = false,
            hasInitialized: Boolean = true,
            isRemote: Boolean = false,
            isCheckingBackend: Boolean = false,
            hasError: Boolean = false,
            localBackendRunning: Boolean = true,
        ) = shouldProbeClipboardForSharedParams(
            alreadyChecked = alreadyChecked,
            hasInitialized = hasInitialized,
            isRemote = isRemote,
            isCheckingBackend = isCheckingBackend,
            hasError = hasError,
            localBackendRunning = localBackendRunning,
        )

        assertTrue(probe())
        assertFalse(probe(alreadyChecked = true))
        assertFalse(probe(hasInitialized = false))
        assertFalse(probe(localBackendRunning = false))

        // Remote readiness is the health check finishing without error; the
        // local backend flag is irrelevant there.
        assertTrue(probe(isRemote = true, localBackendRunning = false))
        assertFalse(probe(isRemote = true, isCheckingBackend = true))
        assertFalse(probe(isRemote = true, hasError = true))
        assertFalse(probe(isRemote = true, isCheckingBackend = true, hasError = true))

        // Local readiness only looks at the shared backend state.
        assertTrue(probe(isRemote = false, isCheckingBackend = true, hasError = true))
        assertFalse(probe(isRemote = false, isCheckingBackend = false, localBackendRunning = false))
    }

    // ---- holder: share source ----

    @Test
    fun openShare_andDismissShare_toggleShareSource() = runBlocking {
        val harness = harness()
        val params = recordedParams()
        assertNull(harness.holder.state.shareSourceParams)
        assertNull(harness.holder.state.shareSourceModelId)
        assertFalse(harness.holder.state.clipboardImportChecked)

        harness.holder.openShare(params, "model-history")
        assertEquals(params, harness.holder.state.shareSourceParams)
        assertEquals("model-history", harness.holder.state.shareSourceModelId)

        harness.holder.dismissShare()
        assertNull(harness.holder.state.shareSourceParams)
        assertNull(harness.holder.state.shareSourceModelId)
        assertFalse(harness.holder.state.clipboardImportChecked)
    }

    @Test
    fun openLiveShare_buildsParametersFromLiveControlsAndSetsModelId() = runBlocking {
        val harness = harness()
        harness.holder.openLiveShare(
            modelId = "model-live",
            mode = GenerationMode.INPAINT,
            steps = 28,
            cfg = 7.5f,
            seedText = "12345",
            prompt = "live prompt",
            negativePrompt = "live negative",
            width = 832,
            height = 1216,
            runOnCpu = true,
            denoiseStrength = 0.45f,
            useOpenCL = true,
            scheduler = "euler_a",
        )
        val shared = checkNotNull(harness.holder.state.shareSourceParams)
        assertEquals("model-live", harness.holder.state.shareSourceModelId)
        assertEquals(28, shared.steps)
        assertEquals(7.5f, shared.cfg)
        assertEquals(12345L, shared.seed)
        assertEquals("live prompt", shared.prompt)
        assertEquals("live negative", shared.negativePrompt)
        assertNull(shared.generationTime)
        assertEquals(832, shared.width)
        assertEquals(1216, shared.height)
        assertTrue(shared.runOnCpu)
        assertEquals(0.45f, shared.denoiseStrength)
        assertTrue(shared.useOpenCL)
        assertEquals("euler_a", shared.scheduler)
        assertEquals(GenerationMode.INPAINT, shared.mode)
    }

    @Test
    fun onShareCopied_suppressesStartupClipboardProbe() = runBlocking {
        val harness = harness(clipboardRaw = sharedPayload())
        harness.holder.onShareCopied()
        assertTrue(harness.holder.state.clipboardImportChecked)

        harness.holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = false,
            isCheckingBackend = false,
            hasError = false,
            localBackendRunning = true,
        )
        assertEquals(0, harness.recorder.clipboardReads)
        assertNull(harness.holder.state.pendingImport)
    }

    // ---- holder: manual import and startup probe ----

    @Test
    fun importFromClipboard_validPayloadOpensImportAndMarksChecked() = runBlocking {
        val harness = harness(clipboardRaw = sharedPayload(prompt = "manual prompt", steps = 32))
        assertTrue(harness.holder.importFromClipboard())
        assertEquals(1, harness.recorder.clipboardReads)
        assertTrue(harness.holder.state.clipboardImportChecked)
        val pending = checkNotNull(harness.holder.state.pendingImport)
        assertEquals("manual prompt", pending.prompt)
        assertEquals("shared negative", pending.negativePrompt)
        assertEquals(32, pending.steps)
        assertEquals(6.5f, pending.cfg)
        assertEquals(42L, pending.seed)
        assertEquals("euler", pending.scheduler)
        assertEquals(0.4f, pending.denoiseStrength)
        assertEquals(GenerationMode.IMG2IMG, pending.mode)

        // A later startup probe is already consumed by the manual import.
        harness.holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = false,
            isCheckingBackend = false,
            hasError = false,
            localBackendRunning = true,
        )
        assertEquals(1, harness.recorder.clipboardReads)
    }

    @Test
    fun importFromClipboard_invalidPayloadReturnsFalseWithoutChangingState() = runBlocking {
        val harness = harness(clipboardRaw = "LDPARAMS:not-valid-base64!!")
        assertFalse(harness.holder.importFromClipboard())
        assertEquals(1, harness.recorder.clipboardReads)
        assertFalse(harness.holder.state.clipboardImportChecked)
        assertNull(harness.holder.state.pendingImport)

        harness.recorder.clipboardRaw = null
        assertFalse(harness.holder.importFromClipboard())
        assertNull(harness.holder.state.pendingImport)
    }

    @Test
    fun probeClipboardIfReady_runsOnceAfterReadyAndOpensValidPayload() = runBlocking {
        val harness = harness(clipboardRaw = sharedPayload(prompt = "clipboard prompt", steps = 30))
        val holder = harness.holder

        holder.probeClipboardIfReady(
            hasInitialized = false,
            isRemote = false,
            isCheckingBackend = false,
            hasError = false,
            localBackendRunning = true,
        )
        assertEquals(0, harness.recorder.clipboardReads)
        assertFalse(holder.state.clipboardImportChecked)

        holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = false,
            isCheckingBackend = false,
            hasError = false,
            localBackendRunning = false,
        )
        assertEquals(0, harness.recorder.clipboardReads)
        assertFalse(holder.state.clipboardImportChecked)
        assertNull(holder.state.pendingImport)

        holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = false,
            isCheckingBackend = false,
            hasError = false,
            localBackendRunning = true,
        )
        assertEquals(1, harness.recorder.clipboardReads)
        assertTrue(holder.state.clipboardImportChecked)
        val pending = checkNotNull(holder.state.pendingImport)
        assertEquals("clipboard prompt", pending.prompt)
        assertEquals(30, pending.steps)

        // Re-running the effect (recomposition) never reads the clipboard again.
        holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = false,
            isCheckingBackend = false,
            hasError = false,
            localBackendRunning = true,
        )
        assertEquals(1, harness.recorder.clipboardReads)
    }

    @Test
    fun probeClipboardIfReady_ignoresInvalidPayloadButStillMarksChecked() = runBlocking {
        val harness = harness(clipboardRaw = "plain text, not shared params")
        harness.holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = false,
            isCheckingBackend = false,
            hasError = false,
            localBackendRunning = true,
        )
        assertEquals(1, harness.recorder.clipboardReads)
        assertTrue(harness.holder.state.clipboardImportChecked)
        assertNull(harness.holder.state.pendingImport)

        harness.recorder.clipboardRaw = sharedPayload()
        harness.holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = false,
            isCheckingBackend = false,
            hasError = false,
            localBackendRunning = true,
        )
        assertEquals(1, harness.recorder.clipboardReads)
        assertNull(harness.holder.state.pendingImport)
    }

    @Test
    fun probeClipboardIfReady_remoteWaitsForHealthCheckAndLocalIgnoresIt() = runBlocking {
        val remoteHarness = harness(clipboardRaw = sharedPayload(prompt = "remote prompt"))
        remoteHarness.holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = true,
            isCheckingBackend = true,
            hasError = false,
            localBackendRunning = false,
        )
        assertEquals(0, remoteHarness.recorder.clipboardReads)
        remoteHarness.holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = true,
            isCheckingBackend = false,
            hasError = true,
            localBackendRunning = false,
        )
        assertEquals(0, remoteHarness.recorder.clipboardReads)
        remoteHarness.holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = true,
            isCheckingBackend = false,
            hasError = false,
            localBackendRunning = false,
        )
        assertEquals(1, remoteHarness.recorder.clipboardReads)
        assertEquals("remote prompt", remoteHarness.holder.state.pendingImport?.prompt)

        val localHarness = harness(clipboardRaw = sharedPayload(prompt = "local prompt"))
        localHarness.holder.probeClipboardIfReady(
            hasInitialized = true,
            isRemote = false,
            isCheckingBackend = true,
            hasError = true,
            localBackendRunning = true,
        )
        assertEquals(1, localHarness.recorder.clipboardReads)
        assertEquals("local prompt", localHarness.holder.state.pendingImport?.prompt)
    }

    // ---- holder: apply / dismiss pending import ----

    @Test
    fun applyPendingImport_appliesSelectedFieldsClearsClipboardClosesAndNotifies() = runBlocking {
        val harness = harness(clipboardRaw = sharedPayload())
        assertTrue(harness.holder.importFromClipboard())
        val imported = checkNotNull(harness.holder.state.pendingImport)
        val selected = setOf(ParamShareField.PROMPT, ParamShareField.STEPS)
        var notified = 0

        harness.holder.applyPendingImport(selected, clearClipboard = true) { notified++ }

        assertEquals(1, notified)
        assertEquals(listOf(imported to selected), harness.recorder.appliedImports)
        assertEquals(1, harness.recorder.clipboardClears)
        assertNull(harness.holder.state.pendingImport)
        assertTrue(harness.holder.state.clipboardImportChecked)

        // A repeated apply after the dialog closed is a no-op.
        harness.holder.applyPendingImport(selected, clearClipboard = true) { notified++ }
        assertEquals(1, notified)
        assertEquals(1, harness.recorder.appliedImports.size)
        assertEquals(1, harness.recorder.clipboardClears)
    }

    @Test
    fun applyPendingImport_withoutClearOrPendingIsNoOp() = runBlocking {
        val harness = harness(clipboardRaw = sharedPayload())
        var notified = 0

        harness.holder.applyPendingImport(setOf(ParamShareField.CFG), clearClipboard = true) {
            notified++
        }
        assertEquals(0, notified)
        assertEquals(0, harness.recorder.clipboardClears)
        assertTrue(harness.recorder.appliedImports.isEmpty())

        assertTrue(harness.holder.importFromClipboard())
        harness.holder.applyPendingImport(
            setOf(ParamShareField.CFG, ParamShareField.SEED),
            clearClipboard = false,
        ) { notified++ }

        assertEquals(1, notified)
        assertEquals(0, harness.recorder.clipboardClears)
        assertEquals(1, harness.recorder.appliedImports.size)
        assertEquals(
            setOf(ParamShareField.CFG, ParamShareField.SEED),
            harness.recorder.appliedImports.single().second,
        )
        assertNull(harness.holder.state.pendingImport)
    }

    @Test
    fun dismissPendingImport_honorsToggleAndSkipsWhenNothingPending() = runBlocking {
        val harness = harness(clipboardRaw = sharedPayload())
        harness.holder.dismissPendingImport(clearClipboard = true)
        assertEquals(0, harness.recorder.clipboardClears)

        assertTrue(harness.holder.importFromClipboard())
        harness.holder.dismissPendingImport(clearClipboard = false)
        assertNull(harness.holder.state.pendingImport)
        assertEquals(0, harness.recorder.clipboardClears)
        assertTrue(harness.holder.state.clipboardImportChecked)
        assertTrue(harness.recorder.appliedImports.isEmpty())

        assertTrue(harness.holder.importFromClipboard())
        harness.holder.dismissPendingImport(clearClipboard = true)
        assertNull(harness.holder.state.pendingImport)
        assertEquals(1, harness.recorder.clipboardClears)
        assertTrue(harness.recorder.appliedImports.isEmpty())
    }

    @Test
    fun clipboardClearFailure_isSwallowedForApplyAndDismiss() = runBlocking {
        val harness = harness(clipboardRaw = sharedPayload())
        harness.recorder.clearShouldThrow = true

        assertTrue(harness.holder.importFromClipboard())
        var notified = 0
        harness.holder.applyPendingImport(setOf(ParamShareField.CFG), clearClipboard = true) {
            notified++
        }
        assertEquals(1, notified)
        assertEquals(1, harness.recorder.clipboardClears)
        assertEquals(1, harness.recorder.appliedImports.size)
        assertNull(harness.holder.state.pendingImport)

        assertTrue(harness.holder.importFromClipboard())
        harness.holder.dismissPendingImport(clearClipboard = true)
        assertEquals(2, harness.recorder.clipboardClears)
        assertNull(harness.holder.state.pendingImport)
    }

    // ---- holder: preferences ----

    @Test
    fun preferenceChanges_updateStateImmediatelyAndPersist() = runBlocking {
        val harness = harness(useBase64Initial = true, clearClipboardOnImportInitial = true)
        assertTrue(harness.holder.state.useBase64)
        assertTrue(harness.holder.state.clearClipboardOnImport)

        harness.holder.onUseBase64Changed(false)
        assertFalse(harness.holder.state.useBase64)
        harness.holder.onClearClipboardOnImportChanged(false)
        assertFalse(harness.holder.state.clearClipboardOnImport)
        yield()
        assertEquals(listOf(false), harness.recorder.persistedUseBase64)
        assertEquals(listOf(false), harness.recorder.persistedClearClipboard)

        harness.holder.onUseBase64Changed(true)
        harness.holder.onUseBase64Changed(false)
        harness.holder.onClearClipboardOnImportChanged(true)
        yield()
        assertEquals(listOf(false, true, false), harness.recorder.persistedUseBase64)
        assertEquals(listOf(false, true), harness.recorder.persistedClearClipboard)
        assertFalse(harness.holder.state.useBase64)
        assertTrue(harness.holder.state.clearClipboardOnImport)
    }

    @Test
    fun syncPreferences_reflectsExternalObservationWithoutPersisting() = runBlocking {
        val harness = harness(useBase64Initial = false, clearClipboardOnImportInitial = false)
        assertFalse(harness.holder.state.useBase64)
        assertFalse(harness.holder.state.clearClipboardOnImport)

        harness.holder.syncPreferences(useBase64 = true, clearClipboardOnImport = true)
        assertTrue(harness.holder.state.useBase64)
        assertTrue(harness.holder.state.clearClipboardOnImport)

        // Same values again are a no-op; sync never writes preferences back.
        harness.holder.syncPreferences(useBase64 = true, clearClipboardOnImport = true)
        assertTrue(harness.holder.state.useBase64)
        assertTrue(harness.holder.state.clearClipboardOnImport)
        assertTrue(harness.recorder.persistedUseBase64.isEmpty())
        assertTrue(harness.recorder.persistedClearClipboard.isEmpty())

        harness.holder.syncPreferences(useBase64 = false, clearClipboardOnImport = false)
        assertFalse(harness.holder.state.useBase64)
        assertFalse(harness.holder.state.clearClipboardOnImport)
        assertTrue(harness.recorder.persistedUseBase64.isEmpty())
        assertTrue(harness.recorder.persistedClearClipboard.isEmpty())
    }
}
