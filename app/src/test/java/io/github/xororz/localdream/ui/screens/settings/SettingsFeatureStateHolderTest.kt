package io.github.xororz.localdream.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsFeatureStateHolderTest {
    @Test
    fun startsFromInitialSnapshot() {
        val initial = AppSettingsSnapshot(
            useImg2img = false,
            showProcess = true,
            previewStride = 6f,
            captureLogs = true,
            listenOnAllAddresses = true,
            enableTagAutocomplete = false,
            sdxlLowRam = false,
            animaLowRam = false,
            animaSeqDit = true,
        )

        val holder = SettingsFeatureStateHolder(initial = initial)

        assertEquals(initial, holder.snapshot())
    }

    @Test
    fun booleanUpdatesChangeStateAndPersistEachLegacyPreferenceKey() {
        val persisted = mutableListOf<Pair<String, Boolean>>()
        val holder = SettingsFeatureStateHolder(
            persistBoolean = { key, value -> persisted += key to value },
        )

        holder.updateUseImg2img(false)
        holder.updateShowProcess(true)
        holder.updateCaptureLogs(true)
        holder.updateListenOnAllAddresses(true)
        holder.updateEnableTagAutocomplete(false)
        holder.updateSdxlLowRam(false)
        holder.updateAnimaLowRam(false)
        holder.updateAnimaSeqDit(true)

        assertFalse(holder.useImg2img)
        assertTrue(holder.showProcess)
        assertTrue(holder.captureLogs)
        assertTrue(holder.listenOnAllAddresses)
        assertFalse(holder.enableTagAutocomplete)
        assertFalse(holder.sdxlLowRam)
        assertFalse(holder.animaLowRam)
        assertTrue(holder.animaSeqDit)
        assertEquals(
            listOf(
                "use_img2img" to false,
                "show_diffusion_process" to true,
                "enable_log_capture" to true,
                "listen_on_all_addresses" to true,
                "enable_tag_autocomplete" to false,
                "sdxl_lowram" to false,
                "anima_lowram" to false,
                "anima_seq_dit" to true,
            ),
            persisted,
        )
    }

    @Test
    fun previewStrideUpdatesImmediatelyAndPersistsOnlyOnCommit() {
        val persisted = mutableListOf<Int>()
        val holder = SettingsFeatureStateHolder(
            persistPreviewStride = { persisted += it },
        )

        assertEquals(1f, holder.previewStride)
        holder.updatePreviewStride(4.8f)
        assertEquals(4.8f, holder.previewStride)
        assertTrue(persisted.isEmpty())

        holder.commitPreviewStride()
        assertEquals(listOf(4), persisted)
    }

    @Test
    fun applyLoadedReplacesEveryFieldWithoutPersisting() {
        val persistedBooleans = mutableListOf<Pair<String, Boolean>>()
        val persistedStrides = mutableListOf<Int>()
        val holder = SettingsFeatureStateHolder(
            persistBoolean = { key, value -> persistedBooleans += key to value },
            persistPreviewStride = { persistedStrides += it },
        )
        val loaded = AppSettingsSnapshot(
            useImg2img = false,
            showProcess = true,
            previewStride = 8f,
            captureLogs = true,
            listenOnAllAddresses = true,
            enableTagAutocomplete = false,
            sdxlLowRam = false,
            animaLowRam = false,
            animaSeqDit = true,
        )

        holder.applyLoaded(loaded)

        assertEquals(loaded, holder.snapshot())
        assertTrue(persistedBooleans.isEmpty())
        assertTrue(persistedStrides.isEmpty())
    }

    private fun SettingsFeatureStateHolder.snapshot() = AppSettingsSnapshot(
        useImg2img = useImg2img,
        showProcess = showProcess,
        previewStride = previewStride,
        captureLogs = captureLogs,
        listenOnAllAddresses = listenOnAllAddresses,
        enableTagAutocomplete = enableTagAutocomplete,
        sdxlLowRam = sdxlLowRam,
        animaLowRam = animaLowRam,
        animaSeqDit = animaSeqDit,
    )
}
