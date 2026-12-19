package io.github.xororz.localdream.ui.screens.upscale

import io.github.xororz.localdream.data.DownloadProgress
import io.github.xororz.localdream.service.ModelDownloadService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpscaleUiLogicTest {
    @Test
    fun exceedsUpscaleInputBudget_ignoresLimitWhenNotEnforced() {
        assertFalse(
            exceedsUpscaleInputBudget(width = 8192, height = 8192, enforceMaxPixels = false),
        )
    }

    @Test
    fun exceedsUpscaleInputBudget_allowsExactBudgetAndRejectsOnePixelMore() {
        assertFalse(
            exceedsUpscaleInputBudget(width = 2048, height = 2048, enforceMaxPixels = true),
        )
        assertTrue(
            exceedsUpscaleInputBudget(width = 2048, height = 2049, enforceMaxPixels = true),
        )
    }

    @Test
    fun exceedsUpscaleInputBudget_handlesLargeAndDegenerateDimensions() {
        assertTrue(
            exceedsUpscaleInputBudget(width = 100_000, height = 100_000, enforceMaxPixels = true),
        )
        assertFalse(
            exceedsUpscaleInputBudget(width = 0, height = 4096, enforceMaxPixels = true),
        )
    }

    @Test
    fun applyUpscaleGesture_accumulatesPanAndMultipliesZoom() {
        val next = applyUpscaleGesture(
            current = UpscaleViewTransform(scale = 1.5f, offsetX = 10f, offsetY = -4f),
            panX = 12f,
            panY = 8f,
            zoom = 2f,
        )
        assertEquals(3f, next.scale, 1e-4f)
        assertEquals(22f, next.offsetX, 1e-4f)
        assertEquals(4f, next.offsetY, 1e-4f)
    }

    @Test
    fun applyUpscaleGesture_clampsZoomIntoOneToFiveBandButKeepsPan() {
        val zoomedIn = applyUpscaleGesture(
            current = UpscaleViewTransform(scale = 4f, offsetX = 1f, offsetY = 2f),
            panX = 3f,
            panY = -1f,
            zoom = 3f,
        )
        assertEquals(5f, zoomedIn.scale, 1e-4f)
        assertEquals(4f, zoomedIn.offsetX, 1e-4f)
        assertEquals(1f, zoomedIn.offsetY, 1e-4f)

        val zoomedOut = applyUpscaleGesture(
            current = UpscaleViewTransform(scale = 1.2f, offsetX = 4f, offsetY = 5f),
            panX = -2f,
            panY = 1f,
            zoom = 0.25f,
        )
        assertEquals(1f, zoomedOut.scale, 1e-4f)
        assertEquals(2f, zoomedOut.offsetX, 1e-4f)
        assertEquals(6f, zoomedOut.offsetY, 1e-4f)
    }

    @Test
    fun viewTransform_isDefaultOnlyWhenScaleAndOffsetsAreUntouched() {
        assertTrue(UpscaleViewTransform().isDefault)
        assertFalse(UpscaleViewTransform(scale = 1.01f).isDefault)
        assertFalse(UpscaleViewTransform(offsetX = 0.5f).isDefault)
        assertFalse(UpscaleViewTransform(offsetY = -0.5f).isDefault)
    }

    @Test
    fun upscaledTempFileName_usesPngForAlphaAndJpgOtherwise() {
        assertEquals("upscaled_temp_123456789.png", upscaledTempFileName(123456789L, true))
        assertEquals("upscaled_temp_123456789.jpg", upscaledTempFileName(123456789L, false))
    }

    @Test
    fun isUpscaledTempFileName_matchesOnlyGeneratedPreviewNames() {
        assertTrue(isUpscaledTempFileName(upscaledTempFileName(42L, true)))
        assertTrue(isUpscaledTempFileName(upscaledTempFileName(42L, false)))
        assertFalse(isUpscaledTempFileName("upscaled_temp_42.webp"))
        assertFalse(isUpscaledTempFileName("other_42.png"))
        assertFalse(isUpscaledTempFileName("upscaled_temp_.png.bak"))
    }

    @Test
    fun preferenceKeys_matchLegacyStorageNames() {
        assertEquals(
            "upscaler_standalone_selected_upscaler",
            upscalerSelectedKey("upscaler_standalone"),
        )
        assertEquals(
            "upscaler_standalone_upscale_scale",
            upscaleScaleKey("upscaler_standalone"),
        )
    }

    @Test
    fun upscalerConfirmAction_mapsSelectionAndDownloadState() {
        assertEquals(
            UpscalerConfirmAction.IGNORE,
            upscalerConfirmAction(hasSelection = false, isDownloaded = false),
        )
        assertEquals(
            UpscalerConfirmAction.IGNORE,
            upscalerConfirmAction(hasSelection = false, isDownloaded = true),
        )
        assertEquals(
            UpscalerConfirmAction.PROMPT_DOWNLOAD,
            upscalerConfirmAction(hasSelection = true, isDownloaded = false),
        )
        assertEquals(
            UpscalerConfirmAction.PROCEED,
            upscalerConfirmAction(hasSelection = true, isDownloaded = true),
        )
    }

    @Test
    fun ultrafixHandoffDecision_remoteShortCircuitsWithoutQueryingModels() {
        var queried = false
        val decision = ultrafixHandoffDecision(isRemote = true) {
            queried = true
            true
        }
        assertEquals(UltrafixHandoffDecision.SHOW_LOCAL_ONLY, decision)
        assertFalse(queried)
    }

    @Test
    fun ultrafixHandoffDecision_localWithoutDownloadedSdxlShowsEmpty() {
        assertEquals(
            UltrafixHandoffDecision.SHOW_EMPTY,
            ultrafixHandoffDecision(isRemote = false) { false },
        )
    }

    @Test
    fun ultrafixHandoffDecision_localWithDownloadedSdxlOpensPicker() {
        assertEquals(
            UltrafixHandoffDecision.OPEN_PICKER,
            ultrafixHandoffDecision(isRemote = false) { true },
        )
    }

    @Test
    fun reduceUpscalerDownload_downloadingKnownUpscalerUpdatesProgress() {
        val transition = reduceUpscalerDownload(
            current = UpscalerDownloadUiState(),
            state = ModelDownloadService.DownloadState.Downloading(
                modelId = "upscaler_anime",
                progress = 0.5f,
                downloadedBytes = 50L,
                totalBytes = 100L,
            ),
            knownUpscalerIds = setOf("upscaler_anime"),
        )
        assertEquals("upscaler_anime", transition.state.downloadingUpscalerId)
        assertEquals(
            DownloadProgress(progress = 0.5f, downloadedBytes = 50L, totalBytes = 100L),
            transition.state.downloadProgress,
        )
        assertNull(transition.refreshUpscalerId)
        assertNull(transition.feedback)
    }

    @Test
    fun reduceUpscalerDownload_downloadingUnknownUpscalerIsIgnored() {
        val current = UpscalerDownloadUiState(
            downloadingUpscalerId = "upscaler_anime",
            downloadProgress = DownloadProgress(0.25f, 25L, 100L),
        )
        val transition = reduceUpscalerDownload(
            current = current,
            state = ModelDownloadService.DownloadState.Downloading(
                modelId = "upscaler_other",
                progress = 0.9f,
                downloadedBytes = 90L,
                totalBytes = 100L,
            ),
            knownUpscalerIds = setOf("upscaler_anime"),
        )
        assertEquals(current, transition.state)
        assertNull(transition.refreshUpscalerId)
        assertNull(transition.feedback)
    }

    @Test
    fun reduceUpscalerDownload_extractingKnownUpscalerClearsDeterminateProgress() {
        val transition = reduceUpscalerDownload(
            current = UpscalerDownloadUiState(
                downloadingUpscalerId = "upscaler_anime",
                downloadProgress = DownloadProgress(1f, 100L, 100L),
            ),
            state = ModelDownloadService.DownloadState.Extracting("upscaler_anime"),
            knownUpscalerIds = setOf("upscaler_anime"),
        )
        assertEquals("upscaler_anime", transition.state.downloadingUpscalerId)
        assertNull(transition.state.downloadProgress)
        assertNull(transition.refreshUpscalerId)
        assertNull(transition.feedback)
    }

    @Test
    fun reduceUpscalerDownload_extractingUnknownUpscalerIsIgnored() {
        val current = UpscalerDownloadUiState(
            downloadingUpscalerId = "upscaler_anime",
            downloadProgress = DownloadProgress(0.5f, 50L, 100L),
        )
        val transition = reduceUpscalerDownload(
            current = current,
            state = ModelDownloadService.DownloadState.Extracting("upscaler_other"),
            knownUpscalerIds = setOf("upscaler_anime"),
        )
        assertEquals(current, transition.state)
        assertNull(transition.refreshUpscalerId)
        assertNull(transition.feedback)
    }

    @Test
    fun reduceUpscalerDownload_successResetsUiAndRefreshesUpscaler() {
        val transition = reduceUpscalerDownload(
            current = UpscalerDownloadUiState(
                downloadingUpscalerId = "upscaler_anime",
                downloadProgress = DownloadProgress(0.75f, 75L, 100L),
            ),
            state = ModelDownloadService.DownloadState.Success("upscaler_anime"),
            knownUpscalerIds = emptySet(),
        )
        assertEquals(UpscalerDownloadUiState(), transition.state)
        assertEquals("upscaler_anime", transition.refreshUpscalerId)
        assertEquals(UpscalerDownloadFeedback.Completed, transition.feedback)
    }

    @Test
    fun reduceUpscalerDownload_errorResetsUiAndSurfacesMessage() {
        val transition = reduceUpscalerDownload(
            current = UpscalerDownloadUiState(
                downloadingUpscalerId = "upscaler_anime",
                downloadProgress = DownloadProgress(0.75f, 75L, 100L),
            ),
            state = ModelDownloadService.DownloadState.Error("upscaler_anime", "network down"),
            knownUpscalerIds = setOf("upscaler_anime"),
        )
        assertEquals(UpscalerDownloadUiState(), transition.state)
        assertNull(transition.refreshUpscalerId)
        assertEquals(UpscalerDownloadFeedback.Failed("network down"), transition.feedback)
    }

    @Test
    fun reduceUpscalerDownload_idleClearsIndeterminateDownload() {
        val transition = reduceUpscalerDownload(
            current = UpscalerDownloadUiState(
                downloadingUpscalerId = "upscaler_anime",
                downloadProgress = null,
            ),
            state = ModelDownloadService.DownloadState.Idle,
            knownUpscalerIds = setOf("upscaler_anime"),
        )
        assertEquals(UpscalerDownloadUiState(), transition.state)
        assertNull(transition.refreshUpscalerId)
        assertNull(transition.feedback)
    }

    @Test
    fun reduceUpscalerDownload_idleKeepsActiveDownloadWithProgress() {
        val current = UpscalerDownloadUiState(
            downloadingUpscalerId = "upscaler_anime",
            downloadProgress = DownloadProgress(0.4f, 40L, 100L),
        )
        val transition = reduceUpscalerDownload(
            current = current,
            state = ModelDownloadService.DownloadState.Idle,
            knownUpscalerIds = setOf("upscaler_anime"),
        )
        assertEquals(current, transition.state)
        assertNull(transition.feedback)
    }

    @Test
    fun reduceUpscalerDownload_idleWithoutDownloadIsNoOp() {
        val current = UpscalerDownloadUiState()
        val transition = reduceUpscalerDownload(
            current = current,
            state = ModelDownloadService.DownloadState.Idle,
            knownUpscalerIds = setOf("upscaler_anime"),
        )
        assertEquals(current, transition.state)
        assertNull(transition.refreshUpscalerId)
        assertNull(transition.feedback)
    }
}
