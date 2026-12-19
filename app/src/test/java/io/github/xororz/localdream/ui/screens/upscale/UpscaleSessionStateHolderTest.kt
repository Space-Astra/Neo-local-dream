package io.github.xororz.localdream.ui.screens.upscale

import io.github.xororz.localdream.data.Model
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpscaleSessionStateHolderTest {
    private fun model(
        id: String,
        downloaded: Boolean = true,
        sdxl: Boolean = true,
    ) = Model(
        id = id,
        name = id,
        description = "",
        baseUrl = "",
        isDownloaded = downloaded,
        isSdxl = sdxl,
    )

    @Test
    fun initialState_matchesScreenDefaults() {
        val holder = UpscaleSessionStateHolder()

        assertNull(holder.selectedImageUri)
        assertNull(holder.selectedBitmap)
        assertNull(holder.upscaledImageUri)
        assertNull(holder.upscaledBitmap)
        assertFalse(holder.isUpscaling)
        assertNull(holder.errorMessage)
        assertTrue(holder.compareMode)
        assertEquals(0.5f, holder.compareSplit, 0f)
        assertEquals(UpscaleViewTransform(), holder.viewTransform)
        assertFalse(holder.showUpscalerDialog)
        assertFalse(holder.showUltrafixModelPicker)
        assertFalse(holder.fabEnabled)
    }

    @Test
    fun errorBanner_showsReplacesAndDismisses() {
        val holder = UpscaleSessionStateHolder()

        holder.showError("first error")
        assertEquals("first error", holder.errorMessage)

        holder.showError("second error")
        assertEquals("second error", holder.errorMessage)

        holder.dismissError()
        assertNull(holder.errorMessage)
    }

    @Test
    fun onTransform_updatesAllThreeViewportComponents() {
        val holder = UpscaleSessionStateHolder()

        holder.onTransform(scale = 2.5f, offsetX = 24f, offsetY = -12f)

        assertEquals(
            UpscaleViewTransform(scale = 2.5f, offsetX = 24f, offsetY = -12f),
            holder.viewTransform,
        )
    }

    @Test
    fun resetView_restoresDefaultAfterTransform() {
        val holder = UpscaleSessionStateHolder()
        holder.onTransform(scale = 3f, offsetX = 40f, offsetY = 18f)

        holder.resetView()

        assertEquals(UpscaleViewTransform(), holder.viewTransform)
    }

    @Test
    fun clearImage_resetsViewTransform() {
        val holder = UpscaleSessionStateHolder()
        holder.onTransform(scale = 1.8f, offsetX = -30f, offsetY = 16f)

        holder.clearImage()

        assertNull(holder.selectedImageUri)
        assertNull(holder.selectedBitmap)
        assertEquals(UpscaleViewTransform(), holder.viewTransform)
    }

    @Test
    fun compareSettings_toggleAndResetSplitForNewResult() {
        val holder = UpscaleSessionStateHolder()

        holder.onCompareModeChange(false)
        holder.onSplitChange(0.32f)
        assertFalse(holder.compareMode)
        assertEquals(0.32f, holder.compareSplit, 0f)

        holder.resetCompareForNewResult()
        assertEquals(0.5f, holder.compareSplit, 0f)
        assertFalse(holder.compareMode)

        holder.onCompareModeChange(true)
        assertTrue(holder.compareMode)
    }

    @Test
    fun upscalingState_togglesRunFlag() {
        val holder = UpscaleSessionStateHolder()

        holder.onUpscalingChange(true)
        assertTrue(holder.isUpscaling)
        assertFalse(holder.fabEnabled)

        holder.onUpscalingChange(false)
        assertFalse(holder.isUpscaling)
    }

    @Test
    fun upscaleFabEnabled_requiresSelectedImageAndIdleRun() {
        assertFalse(upscaleFabEnabled(hasSelectedImage = false, isUpscaling = false))
        assertTrue(upscaleFabEnabled(hasSelectedImage = true, isUpscaling = false))
        assertFalse(upscaleFabEnabled(hasSelectedImage = true, isUpscaling = true))
        assertFalse(upscaleFabEnabled(hasSelectedImage = false, isUpscaling = true))
    }

    @Test
    fun requestRunDialog_staysClosedWithoutSelectedImage() {
        val holder = UpscaleSessionStateHolder()

        holder.requestRunDialog()

        assertFalse(holder.showUpscalerDialog)
    }

    @Test
    fun requestRunDialog_staysClosedWhileMarkedUpscaling() {
        val holder = UpscaleSessionStateHolder()
        holder.onUpscalingChange(true)

        holder.requestRunDialog()

        assertFalse(holder.showUpscalerDialog)

        holder.dismissRunDialog()
        assertFalse(holder.showUpscalerDialog)
    }

    @Test
    fun ultrafixHandoff_remoteShortCircuitsWithoutOpeningPicker() {
        val holder = UpscaleSessionStateHolder()
        var queried = false

        val decision = holder.requestUltrafixHandoff(isRemote = true) {
            queried = true
            true
        }

        assertEquals(UltrafixHandoffDecision.SHOW_LOCAL_ONLY, decision)
        assertFalse(queried)
        assertFalse(holder.showUltrafixModelPicker)
    }

    @Test
    fun ultrafixHandoff_localWithoutSdxlShowsEmptyAndDoesNotOpenPicker() {
        val holder = UpscaleSessionStateHolder()

        val decision = holder.requestUltrafixHandoff(isRemote = false) { false }

        assertEquals(UltrafixHandoffDecision.SHOW_EMPTY, decision)
        assertFalse(holder.showUltrafixModelPicker)
    }

    @Test
    fun ultrafixHandoff_localWithSdxlOpensPicker() {
        val holder = UpscaleSessionStateHolder()

        val decision = holder.requestUltrafixHandoff(isRemote = false) { true }

        assertEquals(UltrafixHandoffDecision.OPEN_PICKER, decision)
        assertTrue(holder.showUltrafixModelPicker)
    }

    @Test
    fun consumeUltrafixResult_closesPickerAndReturnsNullWithoutResult() {
        val holder = UpscaleSessionStateHolder()
        holder.requestUltrafixHandoff(isRemote = false) { true }
        assertTrue(holder.showUltrafixModelPicker)

        val result = holder.consumeUltrafixResult()

        assertNull(result)
        assertFalse(holder.showUltrafixModelPicker)
    }

    @Test
    fun dismissUltrafixModelPicker_closesPickerWithoutConsuming() {
        val holder = UpscaleSessionStateHolder()
        holder.requestUltrafixHandoff(isRemote = false) { true }

        holder.dismissUltrafixModelPicker()

        assertFalse(holder.showUltrafixModelPicker)
        assertNull(holder.upscaledBitmap)

        // The picker can be opened again through the same handoff gate.
        assertEquals(
            UltrafixHandoffDecision.OPEN_PICKER,
            holder.requestUltrafixHandoff(isRemote = false) { true },
        )
        assertTrue(holder.showUltrafixModelPicker)
    }

    @Test
    fun downloadedSdxlModels_keepsOnlyDownloadedSdxlInOrder() {
        val models = listOf(
            model("ready-sdxl"),
            model("missing-sdxl", downloaded = false),
            model("ready-sd15", sdxl = false),
            model("missing-sd15", downloaded = false, sdxl = false),
            model("second-ready-sdxl"),
        )

        assertEquals(
            listOf("ready-sdxl", "second-ready-sdxl"),
            downloadedSdxlModels(models).map { it.id },
        )
        assertTrue(downloadedSdxlModels(emptyList()).isEmpty())
    }

    @Test
    fun resolveUpscaleBackendHost_prefersRemoteHostAndFallsBackToLocalHost() {
        assertEquals(
            "192.168.1.20:8081",
            resolveUpscaleBackendHost("192.168.1.20:8081"),
        )
        assertEquals("localhost:8081", resolveUpscaleBackendHost(null))
    }
}
