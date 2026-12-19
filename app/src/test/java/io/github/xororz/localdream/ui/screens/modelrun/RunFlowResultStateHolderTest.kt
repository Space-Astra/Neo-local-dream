package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RunFlowResultStateHolderTest {
    private fun template(
        prompt: String = "template prompt",
        negativePrompt: String = "template negative",
        steps: Int = 20,
        cfg: Float = 7f,
    ) = GenerationParameters(
        steps = steps,
        cfg = cfg,
        seed = 0L,
        prompt = prompt,
        negativePrompt = negativePrompt,
        generationTime = "",
        width = 512,
        height = 512,
        runOnCpu = false,
        denoiseStrength = 0.55f,
        useOpenCL = true,
        scheduler = "euler_a",
        mode = GenerationMode.UNKNOWN,
    )

    private fun historyParams(
        prompt: String = "history prompt",
        width: Int = 768,
        height: Int = 768,
    ) = GenerationParameters(
        steps = 12,
        cfg = 5.5f,
        seed = 99L,
        prompt = prompt,
        negativePrompt = "history negative",
        generationTime = "2.3s",
        width = width,
        height = height,
        runOnCpu = true,
        denoiseStrength = 0.4f,
        useOpenCL = false,
        scheduler = "dpm",
        mode = GenerationMode.IMG2IMG,
    )

    private fun snapshot(
        isInpaintMode: Boolean = false,
        selectedImageUri: String? = null,
        cropRect: String? = null,
        maskBitmap: String? = null,
        drawingOverlayBitmap: String? = null,
        hasOriginalImage: Boolean = false,
    ): ResultSourceSnapshot<String, String, String> = ResultSourceSnapshot(
        isInpaintMode = isInpaintMode,
        selectedImageUri = selectedImageUri,
        cropRect = cropRect,
        maskBitmap = maskBitmap,
        drawingOverlayBitmap = drawingOverlayBitmap,
        hasOriginalImage = hasOriginalImage,
    )

    private fun holder() = RunFlowResultStateHolder<String, String, String>("model-a")

    @Test
    fun formatGenerationDuration_formatsMillisecondsSecondsAndMinutes() {
        assertEquals("0ms", formatGenerationDuration(0L))
        assertEquals("999ms", formatGenerationDuration(999L))
        assertEquals("1.0s", formatGenerationDuration(1000L))
        assertEquals("15.4s", formatGenerationDuration(15400L))
        assertEquals("60.0s", formatGenerationDuration(59999L))
        assertEquals("1m0s", formatGenerationDuration(60000L))
        assertEquals("1m30s", formatGenerationDuration(90001L))
    }

    @Test
    fun resolveGeneratedMode_ultrafixOverridesEverything() {
        assertEquals(
            GenerationMode.ULTRAFIX,
            resolveGeneratedMode(
                wasUltrafix = true,
                supportsReferenceEditing = true,
                hasBaseImage = true,
                hasEditReferences = true,
                isInpaintMode = true,
            ),
        )
    }

    @Test
    fun resolveGeneratedMode_referenceEditingWinsOverInpaintAndImg2img() {
        assertEquals(
            GenerationMode.EDIT,
            resolveGeneratedMode(
                wasUltrafix = false,
                supportsReferenceEditing = true,
                hasBaseImage = true,
                hasEditReferences = false,
                isInpaintMode = true,
            ),
        )
        assertEquals(
            GenerationMode.EDIT,
            resolveGeneratedMode(
                wasUltrafix = false,
                supportsReferenceEditing = true,
                hasBaseImage = false,
                hasEditReferences = true,
                isInpaintMode = false,
            ),
        )
        assertEquals(
            GenerationMode.INPAINT,
            resolveGeneratedMode(
                wasUltrafix = false,
                supportsReferenceEditing = true,
                hasBaseImage = false,
                hasEditReferences = false,
                isInpaintMode = true,
            ),
        )
    }

    @Test
    fun resolveGeneratedMode_inpaintBeatsImg2imgAndFallsBackToTxt2img() {
        assertEquals(
            GenerationMode.INPAINT,
            resolveGeneratedMode(
                wasUltrafix = false,
                supportsReferenceEditing = false,
                hasBaseImage = true,
                hasEditReferences = false,
                isInpaintMode = true,
            ),
        )
        assertEquals(
            GenerationMode.IMG2IMG,
            resolveGeneratedMode(
                wasUltrafix = false,
                supportsReferenceEditing = false,
                hasBaseImage = true,
                hasEditReferences = false,
                isInpaintMode = false,
            ),
        )
        assertEquals(
            GenerationMode.TXT2IMG,
            resolveGeneratedMode(
                wasUltrafix = false,
                supportsReferenceEditing = false,
                hasBaseImage = false,
                hasEditReferences = true,
                isInpaintMode = false,
            ),
        )
    }

    @Test
    fun buildGeneratedParameters_overridesMetadataAndKeepsTemplateFields() {
        val built = buildGeneratedParameters(
            template = template(),
            seed = 1234L,
            generationTime = "3.2s",
            bitmapWidth = 1024,
            bitmapHeight = 768,
            runOnCpu = true,
            mode = GenerationMode.IMG2IMG,
        )
        assertEquals(20, built.steps)
        assertEquals(7f, built.cfg)
        assertEquals("template prompt", built.prompt)
        assertEquals("template negative", built.negativePrompt)
        assertEquals(0.55f, built.denoiseStrength)
        assertEquals("euler_a", built.scheduler)
        assertTrue(built.useOpenCL)
        assertEquals(1234L, built.seed)
        assertEquals("3.2s", built.generationTime)
        assertEquals(1024, built.width)
        assertEquals(768, built.height)
        assertTrue(built.runOnCpu)
        assertEquals(GenerationMode.IMG2IMG, built.mode)
    }

    @Test
    fun buildUltrafixImportParameters_usesSyntheticFields() {
        val params = buildUltrafixImportParameters(cfg = 1f, width = 1536, height = 1024)
        assertEquals(0, params.steps)
        assertEquals(1f, params.cfg)
        assertNull(params.seed)
        assertEquals("", params.prompt)
        assertEquals("", params.negativePrompt)
        assertNull(params.generationTime)
        assertEquals(1536, params.width)
        assertEquals(1024, params.height)
        assertFalse(params.runOnCpu)
        assertEquals(GenerationMode.UNKNOWN, params.mode)
    }

    @Test
    fun canOfferUpscaleAction_matchesRuntimeRemoteAndSizeGates() {
        val params = template().copy(width = 1024, height = 768)
        assertTrue(
            canOfferUpscaleAction(
                runOnCpu = false,
                isRemote = false,
                remoteHasUpscalers = false,
                params = params,
            ),
        )
        assertTrue(
            canOfferUpscaleAction(
                runOnCpu = false,
                isRemote = true,
                remoteHasUpscalers = true,
                params = params,
            ),
        )
        assertFalse(
            canOfferUpscaleAction(
                runOnCpu = true,
                isRemote = false,
                remoteHasUpscalers = false,
                params = params,
            ),
        )
        assertFalse(
            canOfferUpscaleAction(
                runOnCpu = false,
                isRemote = true,
                remoteHasUpscalers = false,
                params = params,
            ),
        )
        assertFalse(
            canOfferUpscaleAction(
                runOnCpu = false,
                isRemote = false,
                remoteHasUpscalers = false,
                params = params.copy(width = 1025, height = 512),
            ),
        )
        assertFalse(
            canOfferUpscaleAction(
                runOnCpu = false,
                isRemote = false,
                remoteHasUpscalers = false,
                params = null,
            ),
        )
    }

    @Test
    fun canOfferUltrafixAction_requiresSdxlFewStepImg2imgAndFittingWindow() {
        val fitting = template(cfg = 1f).copy(width = 2048, height = 2048)
        assertTrue(
            canOfferUltrafixAction(
                useImg2img = true,
                isSdxl = true,
                cfg = 1f,
                params = fitting,
                canvasWidth = 1024,
                canvasHeight = 1024,
            ),
        )
        assertFalse(
            canOfferUltrafixAction(
                useImg2img = false,
                isSdxl = true,
                cfg = 1f,
                params = fitting,
                canvasWidth = 1024,
                canvasHeight = 1024,
            ),
        )
        assertFalse(
            canOfferUltrafixAction(
                useImg2img = true,
                isSdxl = false,
                cfg = 1f,
                params = fitting,
                canvasWidth = 1024,
                canvasHeight = 1024,
            ),
        )
        assertFalse(
            canOfferUltrafixAction(
                useImg2img = true,
                isSdxl = true,
                cfg = 0.9f,
                params = fitting.copy(cfg = 0.9f),
                canvasWidth = 1024,
                canvasHeight = 1024,
            ),
        )
        assertFalse(
            canOfferUltrafixAction(
                useImg2img = true,
                isSdxl = true,
                cfg = 1f,
                params = null,
                canvasWidth = 1024,
                canvasHeight = 1024,
            ),
        )
        // Long side must exceed 1024; the short side must cover the tile size.
        assertFalse(
            canOfferUltrafixAction(
                useImg2img = true,
                isSdxl = true,
                cfg = 1f,
                params = fitting.copy(width = 1024, height = 1024),
                canvasWidth = 1024,
                canvasHeight = 1024,
            ),
        )
        assertFalse(
            canOfferUltrafixAction(
                useImg2img = true,
                isSdxl = true,
                cfg = 1f,
                params = fitting.copy(width = 2048, height = 512),
                canvasWidth = 1024,
                canvasHeight = 1024,
            ),
        )
        // A 512 canvas minimizes the tile size to 512, so 2048x512 fits.
        assertTrue(
            canOfferUltrafixAction(
                useImg2img = true,
                isSdxl = true,
                cfg = 1f,
                params = fitting.copy(width = 2048, height = 512),
                canvasWidth = 512,
                canvasHeight = 512,
            ),
        )
    }

    @Test
    fun initialState_hasNoResultAndIsIdle() {
        val state = holder().state
        assertEquals("model-a", state.generationParamsModelId)
        assertNull(state.currentImage)
        assertNull(state.intermediateImage)
        assertNull(state.generationParams)
        assertNull(state.currentDisplayedHistoryId)
        assertEquals(0, state.imageVersion)
        assertTrue(state.stitchableHistoryIds.isEmpty())
        assertTrue(state.resultActionsIdle)
        assertFalse(state.shouldStitchOnSave)
        assertFalse(state.isDisplayedHistoryStitchable)
        assertFalse(state.showReportDialog)
        assertFalse(state.showParametersDialog)
        assertFalse(state.isPreviewMode)
        assertFalse(state.showUpscalerDialog)
        assertFalse(state.showUltrafixConfirmDialog)
        assertFalse(state.showUltrafixImportDialog)
        assertFalse(state.showUltrafixGuidanceDialog)
        assertFalse(state.pendingUltrafix)
        assertFalse(state.isUltrafixPreparing)
    }

    @Test
    fun progressIntermediate_onlyReplacesOnNonNullAndClears() {
        val holder = holder()
        holder.onProgressIntermediate("frame-1")
        assertEquals("frame-1", holder.state.intermediateImage)
        holder.onProgressIntermediate(null)
        assertEquals("frame-1", holder.state.intermediateImage)
        holder.clearIntermediateImage()
        assertNull(holder.state.intermediateImage)
    }

    @Test
    fun onGenerationCompleted_txt2imgPublishesResultAndReturnsRecordedParams() {
        val holder = holder()
        holder.onProgressIntermediate("frame")
        val passedSnapshot = snapshot()
        val params = holder.onGenerationCompleted(
            bitmap = "generated",
            bitmapWidth = 640,
            bitmapHeight = 480,
            template = template(prompt = "p", negativePrompt = "n"),
            seed = 42L,
            generationTime = "1.8s",
            runOnCpu = true,
            modelId = "model-b",
            supportsReferenceEditing = false,
            hasEditReferences = false,
            snapshot = passedSnapshot,
        )
        assertEquals(20, params.steps)
        assertEquals(7f, params.cfg)
        assertEquals("p", params.prompt)
        assertEquals("n", params.negativePrompt)
        assertEquals(42L, params.seed)
        assertEquals("1.8s", params.generationTime)
        assertEquals(640, params.width)
        assertEquals(480, params.height)
        assertTrue(params.runOnCpu)
        assertEquals(GenerationMode.TXT2IMG, params.mode)

        val state = holder.state
        assertEquals("generated", state.currentImage)
        assertNull(state.intermediateImage)
        assertEquals(1, state.imageVersion)
        assertEquals(params, state.generationParams)
        assertEquals("model-b", state.generationParamsModelId)
        assertEquals(passedSnapshot, state.sourceSnapshot)
        assertNull(state.currentDisplayedHistoryId)
        assertTrue(state.stitchableHistoryIds.isEmpty())
        assertFalse(state.pendingUltrafix)
    }

    @Test
    fun onGenerationCompleted_recordsInpaintImg2imgAndEditModes() {
        val inpaint = holder()
        val inpaintParams = inpaint.onGenerationCompleted(
            bitmap = "b",
            bitmapWidth = 512,
            bitmapHeight = 512,
            template = template(),
            seed = null,
            generationTime = null,
            runOnCpu = false,
            modelId = "model-a",
            supportsReferenceEditing = false,
            hasEditReferences = false,
            snapshot = snapshot(isInpaintMode = true, selectedImageUri = "uri"),
        )
        assertEquals(GenerationMode.INPAINT, inpaintParams.mode)

        val img2img = holder()
        val img2imgParams = img2img.onGenerationCompleted(
            bitmap = "b",
            bitmapWidth = 512,
            bitmapHeight = 512,
            template = template(),
            seed = null,
            generationTime = null,
            runOnCpu = false,
            modelId = "model-a",
            supportsReferenceEditing = false,
            hasEditReferences = false,
            snapshot = snapshot(selectedImageUri = "uri"),
        )
        assertEquals(GenerationMode.IMG2IMG, img2imgParams.mode)

        val editBase = holder()
        val editBaseParams = editBase.onGenerationCompleted(
            bitmap = "b",
            bitmapWidth = 512,
            bitmapHeight = 512,
            template = template(),
            seed = null,
            generationTime = null,
            runOnCpu = false,
            modelId = "model-a",
            supportsReferenceEditing = true,
            hasEditReferences = false,
            snapshot = snapshot(selectedImageUri = "uri"),
        )
        assertEquals(GenerationMode.EDIT, editBaseParams.mode)

        val editRefs = holder()
        val editRefsParams = editRefs.onGenerationCompleted(
            bitmap = "b",
            bitmapWidth = 512,
            bitmapHeight = 512,
            template = template(),
            seed = null,
            generationTime = null,
            runOnCpu = false,
            modelId = "model-a",
            supportsReferenceEditing = true,
            hasEditReferences = true,
            snapshot = snapshot(),
        )
        assertEquals(GenerationMode.EDIT, editRefsParams.mode)

        val ignoredRefs = holder()
        val ignoredRefsParams = ignoredRefs.onGenerationCompleted(
            bitmap = "b",
            bitmapWidth = 512,
            bitmapHeight = 512,
            template = template(),
            seed = null,
            generationTime = null,
            runOnCpu = false,
            modelId = "model-a",
            supportsReferenceEditing = false,
            hasEditReferences = true,
            snapshot = snapshot(),
        )
        assertEquals(GenerationMode.TXT2IMG, ignoredRefsParams.mode)
    }

    @Test
    fun onGenerationCompleted_ultrafixConsumesPendingAndKeepsPreviousSnapshot() {
        val holder = holder()
        val initialSnapshot = snapshot(
            isInpaintMode = true,
            selectedImageUri = "uri",
            cropRect = "rect",
            maskBitmap = "mask",
            hasOriginalImage = true,
        )
        holder.onGenerationCompleted(
            bitmap = "inpaint",
            bitmapWidth = 512,
            bitmapHeight = 512,
            template = template(),
            seed = 1L,
            generationTime = "1s",
            runOnCpu = false,
            modelId = "model-a",
            supportsReferenceEditing = false,
            hasEditReferences = false,
            snapshot = initialSnapshot,
        )
        holder.beginUltrafixPreparation()
        holder.markUltrafixPending()
        val ultrafixParams = holder.onGenerationCompleted(
            bitmap = "ultrafix",
            bitmapWidth = 2048,
            bitmapHeight = 2048,
            template = template(),
            seed = null,
            generationTime = "9s",
            runOnCpu = false,
            modelId = "model-a",
            supportsReferenceEditing = true,
            hasEditReferences = true,
            snapshot = snapshot(),
        )
        assertEquals(GenerationMode.ULTRAFIX, ultrafixParams.mode)
        assertEquals("ultrafix", holder.state.currentImage)
        assertEquals(2, holder.state.imageVersion)
        assertFalse(holder.state.pendingUltrafix)
        assertEquals(initialSnapshot, holder.state.sourceSnapshot)
        assertNull(holder.state.currentDisplayedHistoryId)
        assertTrue(holder.state.stitchableHistoryIds.isEmpty())

        // The pending marker is consumed; a following normal run records its mode again.
        val normalParams = holder.onGenerationCompleted(
            bitmap = "normal",
            bitmapWidth = 512,
            bitmapHeight = 512,
            template = template(),
            seed = null,
            generationTime = null,
            runOnCpu = false,
            modelId = "model-a",
            supportsReferenceEditing = false,
            hasEditReferences = false,
            snapshot = snapshot(),
        )
        assertEquals(GenerationMode.TXT2IMG, normalParams.mode)
        assertEquals(snapshot(), holder.state.sourceSnapshot)
    }

    @Test
    fun onGeneratedImagePersisted_attachesDisplayedIdAndNonUltrafixStitchability() {
        val holder = holder()
        holder.onGeneratedImagePersisted(savedId = 77L, wasUltrafix = false)
        assertEquals(77L, holder.state.currentDisplayedHistoryId)
        assertEquals(setOf(77L), holder.state.stitchableHistoryIds)
        assertTrue(holder.state.isDisplayedHistoryStitchable)

        holder.onGeneratedImagePersisted(savedId = 88L, wasUltrafix = true)
        assertEquals(88L, holder.state.currentDisplayedHistoryId)
        assertEquals(setOf(77L), holder.state.stitchableHistoryIds)

        val ultrafixHolder = holder()
        ultrafixHolder.onGeneratedImagePersisted(savedId = 90L, wasUltrafix = true)
        assertEquals(90L, ultrafixHolder.state.currentDisplayedHistoryId)
        assertTrue(ultrafixHolder.state.stitchableHistoryIds.isEmpty())
        assertFalse(ultrafixHolder.state.isDisplayedHistoryStitchable)
    }

    @Test
    fun onGenerationErrorAndInterrupted_clearTransientFlags() {
        val holder = holder()
        holder.onProgressIntermediate("frame")
        holder.markUltrafixPending()
        holder.beginUltrafixPreparation()
        holder.onGenerationError()
        assertNull(holder.state.intermediateImage)
        assertFalse(holder.state.pendingUltrafix)
        assertTrue(holder.state.isUltrafixPreparing)

        holder.onProgressIntermediate("frame-2")
        holder.markUltrafixPending()
        holder.onGenerationInterrupted()
        assertNull(holder.state.intermediateImage)
        assertFalse(holder.state.pendingUltrafix)
    }

    @Test
    fun onHistoryResultShown_updatesImageAndKeepsStitchSet() {
        val holder = holder()
        holder.onGeneratedImagePersisted(savedId = 10L, wasUltrafix = false)
        val params = historyParams()
        holder.onHistoryResultShown(
            bitmap = "history-image",
            params = params,
            modelId = "model-x",
            historyId = 20L,
        )
        val state = holder.state
        assertEquals("history-image", state.currentImage)
        assertEquals(params, state.generationParams)
        assertEquals("model-x", state.generationParamsModelId)
        assertEquals(20L, state.currentDisplayedHistoryId)
        assertEquals(1, state.imageVersion)
        assertEquals(setOf(10L), state.stitchableHistoryIds)
        assertFalse(state.isDisplayedHistoryStitchable)
    }

    @Test
    fun applyUltrafixImport_usesSyntheticParamsAndClearsHistoryIdentity() {
        val holder = holder()
        holder.onGenerationCompleted(
            bitmap = "old",
            bitmapWidth = 512,
            bitmapHeight = 512,
            template = template(),
            seed = 1L,
            generationTime = null,
            runOnCpu = false,
            modelId = "model-a",
            supportsReferenceEditing = false,
            hasEditReferences = false,
            snapshot = snapshot(isInpaintMode = true, selectedImageUri = "uri", cropRect = "rect"),
        )
        holder.onGeneratedImagePersisted(savedId = 5L, wasUltrafix = false)

        holder.applyUltrafixImport(
            bitmap = "imported",
            bitmapWidth = 1536,
            bitmapHeight = 1024,
            cfg = 1f,
            modelId = "model-a",
        )
        val state = holder.state
        assertEquals("imported", state.currentImage)
        assertEquals(2, state.imageVersion)
        assertEquals(1f, state.generationParams!!.cfg)
        assertEquals(0, state.generationParams!!.steps)
        assertEquals(1536, state.generationParams!!.width)
        assertEquals(1024, state.generationParams!!.height)
        assertEquals(GenerationMode.UNKNOWN, state.generationParams!!.mode)
        assertNull(state.generationParams!!.seed)
        assertNull(state.currentDisplayedHistoryId)
        assertTrue(state.stitchableHistoryIds.isEmpty())
        assertFalse(state.shouldStitchOnSave)
    }

    @Test
    fun confirmUltrafixImport_closesImportAndOpensConfirmOnlyWhenItFits() {
        val fitting = holder()
        fitting.onImportUltrafixClick(UltrafixReadiness())
        assertTrue(fitting.state.showUltrafixImportDialog)
        fitting.confirmUltrafixImport(
            bitmap = "source",
            bitmapWidth = 2048,
            bitmapHeight = 2048,
            cfg = 1f,
            modelId = "model-a",
            fitsWindow = true,
        )
        assertFalse(fitting.state.showUltrafixImportDialog)
        assertTrue(fitting.state.showUltrafixConfirmDialog)
        assertEquals("source", fitting.state.currentImage)

        val small = holder()
        small.onImportUltrafixClick(UltrafixReadiness())
        small.confirmUltrafixImport(
            bitmap = "small",
            bitmapWidth = 768,
            bitmapHeight = 768,
            cfg = 1f,
            modelId = "model-a",
            fitsWindow = false,
        )
        assertFalse(small.state.showUltrafixImportDialog)
        assertFalse(small.state.showUltrafixConfirmDialog)
        assertEquals("small", small.state.currentImage)
    }

    @Test
    fun onUpscaleResultSaved_updatesDisplayAndInheritsStitchability() {
        val holder = holder()
        holder.onGenerationCompleted(
            bitmap = "inpaint",
            bitmapWidth = 512,
            bitmapHeight = 512,
            template = template(),
            seed = 1L,
            generationTime = null,
            runOnCpu = false,
            modelId = "model-a",
            supportsReferenceEditing = false,
            hasEditReferences = false,
            snapshot = snapshot(
                isInpaintMode = true,
                selectedImageUri = "uri",
                cropRect = "rect",
                hasOriginalImage = true,
            ),
        )
        holder.onGeneratedImagePersisted(savedId = 5L, wasUltrafix = false)
        val upscaledParams = template().copy(width = 2048, height = 2048, mode = GenerationMode.INPAINT)

        holder.onUpscaleResultSaved(
            bitmap = "upscaled",
            params = upscaledParams,
            modelId = "model-a",
            savedId = 9L,
            sourceIsStitchable = true,
        )
        var state = holder.state
        assertEquals("upscaled", state.currentImage)
        assertEquals(upscaledParams, state.generationParams)
        assertEquals("model-a", state.generationParamsModelId)
        assertEquals(9L, state.currentDisplayedHistoryId)
        assertEquals(setOf(5L, 9L), state.stitchableHistoryIds)
        assertEquals(2, state.imageVersion)
        assertTrue(state.isDisplayedHistoryStitchable)
        assertTrue(state.shouldStitchOnSave)

        holder.onUpscaleResultSaved(
            bitmap = "upscaled-2",
            params = upscaledParams.copy(width = 4096, height = 4096),
            modelId = "model-a",
            savedId = 10L,
            sourceIsStitchable = false,
        )
        state = holder.state
        assertEquals("upscaled-2", state.currentImage)
        assertEquals(4096, state.generationParams!!.width)
        assertEquals(10L, state.currentDisplayedHistoryId)
        assertEquals(setOf(5L, 9L), state.stitchableHistoryIds)
        assertEquals(3, state.imageVersion)
        assertFalse(state.isDisplayedHistoryStitchable)
        assertFalse(state.shouldStitchOnSave)
    }

    @Test
    fun clearResultForCleanup_clearsDisplayedImageAndParams() {
        val holder = holder()
        holder.onGeneratedImagePersisted(savedId = 3L, wasUltrafix = false)
        holder.onHistoryResultShown(
            bitmap = "image",
            params = historyParams(),
            modelId = "model-a",
            historyId = 3L,
        )
        holder.clearResultForCleanup()
        assertNull(holder.state.currentImage)
        assertNull(holder.state.generationParams)
    }

    @Test
    fun dialogToggles_updateReportParametersPreviewAndUpscalerFlags() {
        val holder = holder()
        holder.onReportClick()
        assertTrue(holder.state.showReportDialog)
        holder.dismissReportDialog()
        assertFalse(holder.state.showReportDialog)

        holder.onShowParametersClick()
        assertTrue(holder.state.showParametersDialog)
        holder.dismissParametersDialog()
        assertFalse(holder.state.showParametersDialog)

        holder.onPreviewClick()
        assertTrue(holder.state.isPreviewMode)
        holder.dismissPreview()
        assertFalse(holder.state.isPreviewMode)

        holder.openUpscalerDialog()
        assertTrue(holder.state.showUpscalerDialog)
        holder.dismissUpscalerDialog()
        assertFalse(holder.state.showUpscalerDialog)

        holder.openUltrafixConfirmDialog()
        assertTrue(holder.state.showUltrafixConfirmDialog)
        holder.dismissUltrafixConfirmDialog()
        assertFalse(holder.state.showUltrafixConfirmDialog)
    }

    @Test
    fun importUltrafixClick_opensImportWhenReadyOtherwiseGuidance() {
        val ready = holder()
        ready.onImportUltrafixClick(UltrafixReadiness())
        assertTrue(ready.state.showUltrafixImportDialog)
        assertFalse(ready.state.showUltrafixGuidanceDialog)

        val blocked = holder()
        blocked.onImportUltrafixClick(UltrafixReadiness(listOf(UltrafixBlocker.NOT_SDXL)))
        assertFalse(blocked.state.showUltrafixImportDialog)
        assertTrue(blocked.state.showUltrafixGuidanceDialog)
        blocked.dismissUltrafixGuidanceDialog()
        assertFalse(blocked.state.showUltrafixGuidanceDialog)

        val handoff = holder()
        handoff.openUltrafixGuidanceDialog()
        assertTrue(handoff.state.showUltrafixGuidanceDialog)
    }

    @Test
    fun applyUltrafixRecommendedCfg_onlyWhenCfgIsSoleBlocker() {
        val cfgOnly = holder()
        cfgOnly.openUltrafixGuidanceDialog()
        assertTrue(cfgOnly.applyUltrafixRecommendedCfg(UltrafixReadiness(listOf(UltrafixBlocker.CFG_NOT_ONE))))
        assertFalse(cfgOnly.state.showUltrafixGuidanceDialog)
        assertTrue(cfgOnly.state.showUltrafixImportDialog)

        val mixed = holder()
        mixed.openUltrafixGuidanceDialog()
        assertFalse(
            mixed.applyUltrafixRecommendedCfg(
                UltrafixReadiness(listOf(UltrafixBlocker.NOT_SDXL, UltrafixBlocker.CFG_NOT_ONE)),
            ),
        )
        assertTrue(mixed.state.showUltrafixGuidanceDialog)
        assertFalse(mixed.state.showUltrafixImportDialog)

        val ready = holder()
        assertFalse(ready.applyUltrafixRecommendedCfg(UltrafixReadiness()))
        assertFalse(ready.state.showUltrafixImportDialog)
    }

    @Test
    fun ultrafixPreparation_tracksPendingAndBusyFlags() {
        val holder = holder()
        assertTrue(holder.state.resultActionsIdle)
        holder.beginUltrafixPreparation()
        assertTrue(holder.state.isUltrafixPreparing)
        assertFalse(holder.state.resultActionsIdle)
        holder.markUltrafixPending()
        assertTrue(holder.state.pendingUltrafix)
        holder.finishUltrafixPreparation()
        assertFalse(holder.state.isUltrafixPreparing)
        assertTrue(holder.state.pendingUltrafix)
        assertTrue(holder.state.resultActionsIdle)
        holder.clearPendingUltrafix()
        assertFalse(holder.state.pendingUltrafix)
        holder.dismissUltrafixImportDialog()
        assertFalse(holder.state.showUltrafixImportDialog)
    }

    @Test
    fun upscaleBusyFlag_tracksIdleState() {
        val holder = holder()
        holder.beginUpscale()
        assertTrue(holder.state.isUpscaling)
        assertFalse(holder.state.resultActionsIdle)
        holder.finishUpscale()
        assertFalse(holder.state.isUpscaling)
        assertTrue(holder.state.resultActionsIdle)
    }

    @Test
    fun shouldStitchOnSave_requiresEverySnapshotAndHistoryCondition() {
        val fullSnapshot = ResultSourceSnapshot<String, String, String>(
            isInpaintMode = true,
            selectedImageUri = "uri",
            cropRect = "rect",
            hasOriginalImage = true,
        )
        val base = RunFlowResultState<String, String, String>(
            sourceSnapshot = fullSnapshot,
            currentDisplayedHistoryId = 7L,
            stitchableHistoryIds = setOf(7L),
        )
        assertTrue(base.shouldStitchOnSave)
        assertTrue(base.isDisplayedHistoryStitchable)

        assertFalse(base.copy(sourceSnapshot = fullSnapshot.copy(isInpaintMode = false)).shouldStitchOnSave)
        assertFalse(base.copy(sourceSnapshot = fullSnapshot.copy(cropRect = null)).shouldStitchOnSave)
        assertFalse(base.copy(sourceSnapshot = fullSnapshot.copy(selectedImageUri = null)).shouldStitchOnSave)
        assertFalse(base.copy(sourceSnapshot = fullSnapshot.copy(hasOriginalImage = false)).shouldStitchOnSave)
        assertFalse(base.copy(currentDisplayedHistoryId = null).shouldStitchOnSave)
        assertFalse(base.copy(currentDisplayedHistoryId = null).isDisplayedHistoryStitchable)
        assertFalse(base.copy(currentDisplayedHistoryId = 8L).shouldStitchOnSave)
        assertFalse(base.copy(currentDisplayedHistoryId = 8L).isDisplayedHistoryStitchable)
        assertFalse(base.copy(stitchableHistoryIds = emptySet()).shouldStitchOnSave)
    }
}
