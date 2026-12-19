package io.github.xororz.localdream.ui.screens.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsModelsTest {
    private fun readSnapshot(values: Map<String, Any>): AppSettingsSnapshot = readAppSettingsSnapshot(
        readBoolean = { key, defaultValue -> values[key] as? Boolean ?: defaultValue },
        readInt = { key, defaultValue -> values[key] as? Int ?: defaultValue },
    )

    @Test
    fun downloadSourceOptions_preserveStoredValuesAndUrls() {
        assertEquals(
            listOf(
                DownloadSourceOption.HUGGING_FACE,
                DownloadSourceOption.HF_MIRROR,
                DownloadSourceOption.CUSTOM,
            ),
            DownloadSourceOption.entries,
        )
        assertEquals("huggingface", DownloadSourceOption.HUGGING_FACE.storedValue)
        assertEquals("https://huggingface.co/", DownloadSourceOption.HUGGING_FACE.fixedBaseUrl)
        assertEquals("hf-mirror", DownloadSourceOption.HF_MIRROR.storedValue)
        assertEquals("https://hf-mirror.com/", DownloadSourceOption.HF_MIRROR.fixedBaseUrl)
        assertEquals("custom", DownloadSourceOption.CUSTOM.storedValue)
        assertNull(DownloadSourceOption.CUSTOM.fixedBaseUrl)
        assertFalse(DownloadSourceOption.HUGGING_FACE.isCustom)
        assertFalse(DownloadSourceOption.HF_MIRROR.isCustom)
        assertTrue(DownloadSourceOption.CUSTOM.isCustom)
    }

    @Test
    fun downloadSourceOption_displaysFixedOrCustomUrlAndSeedsSelection() {
        assertEquals(
            "https://huggingface.co/",
            DownloadSourceOption.HUGGING_FACE.displayUrl("https://custom.example/"),
        )
        assertEquals(
            "https://hf-mirror.com/",
            DownloadSourceOption.HF_MIRROR.displayUrl("https://custom.example/"),
        )
        assertEquals(
            "https://custom.example/",
            DownloadSourceOption.CUSTOM.displayUrl("https://custom.example/"),
        )
        assertEquals(
            "https://huggingface.co/",
            DownloadSourceOption.HUGGING_FACE.selectionBaseUrl,
        )
        assertEquals(
            "https://hf-mirror.com/",
            DownloadSourceOption.HF_MIRROR.selectionBaseUrl,
        )
        assertEquals("https://", DownloadSourceOption.CUSTOM.selectionBaseUrl)
    }

    @Test
    fun downloadSourceOption_roundTripsStoredValuesAndFallsBackToHuggingFace() {
        DownloadSourceOption.entries.forEach { option ->
            assertEquals(option, DownloadSourceOption.fromStored(option.storedValue))
        }
        assertEquals(
            DownloadSourceOption.HUGGING_FACE,
            DownloadSourceOption.fromStored("legacy-unknown"),
        )
    }

    @Test
    fun appSettingsPreferenceKeys_matchLegacySharedPreferencesKeys() {
        assertEquals("use_img2img", AppSettingsPreferenceKeys.USE_IMG2IMG)
        assertEquals("show_diffusion_process", AppSettingsPreferenceKeys.SHOW_DIFFUSION_PROCESS)
        assertEquals("show_diffusion_stride", AppSettingsPreferenceKeys.SHOW_DIFFUSION_STRIDE)
        assertEquals("enable_log_capture", AppSettingsPreferenceKeys.ENABLE_LOG_CAPTURE)
        assertEquals("listen_on_all_addresses", AppSettingsPreferenceKeys.LISTEN_ON_ALL_ADDRESSES)
        assertEquals("enable_tag_autocomplete", AppSettingsPreferenceKeys.ENABLE_TAG_AUTOCOMPLETE)
        assertEquals("sdxl_lowram", AppSettingsPreferenceKeys.SDXL_LOWRAM)
        assertEquals("anima_lowram", AppSettingsPreferenceKeys.ANIMA_LOWRAM)
        assertEquals("anima_seq_dit", AppSettingsPreferenceKeys.ANIMA_SEQ_DIT)
    }

    @Test
    fun readAppSettingsSnapshot_usesPersistedDefaultsWhenKeysAreMissing() {
        assertEquals(AppSettingsSnapshot(), readSnapshot(emptyMap()))
    }

    @Test
    fun readAppSettingsSnapshot_readsEveryPreferenceAndConvertsStrideToFloat() {
        val snapshot = readSnapshot(
            mapOf(
                AppSettingsPreferenceKeys.USE_IMG2IMG to false,
                AppSettingsPreferenceKeys.SHOW_DIFFUSION_PROCESS to true,
                AppSettingsPreferenceKeys.SHOW_DIFFUSION_STRIDE to 7,
                AppSettingsPreferenceKeys.ENABLE_LOG_CAPTURE to true,
                AppSettingsPreferenceKeys.LISTEN_ON_ALL_ADDRESSES to true,
                AppSettingsPreferenceKeys.ENABLE_TAG_AUTOCOMPLETE to false,
                AppSettingsPreferenceKeys.SDXL_LOWRAM to false,
                AppSettingsPreferenceKeys.ANIMA_LOWRAM to false,
                AppSettingsPreferenceKeys.ANIMA_SEQ_DIT to true,
            ),
        )

        assertEquals(
            AppSettingsSnapshot(
                useImg2img = false,
                showProcess = true,
                previewStride = 7f,
                captureLogs = true,
                listenOnAllAddresses = true,
                enableTagAutocomplete = false,
                sdxlLowRam = false,
                animaLowRam = false,
                animaSeqDit = true,
            ),
            snapshot,
        )
    }

    @Test
    fun shouldShowUpscaleEntry_remoteModeUsesHostUpscalersAndLocalModeUsesDeviceSupport() {
        assertTrue(
            shouldShowUpscaleEntry(
                remoteActive = true,
                hasRemoteUpscalers = true,
                isQualcommDevice = false,
                hasLocalMnnUpscaler = false,
            ),
        )
        assertFalse(
            shouldShowUpscaleEntry(
                remoteActive = true,
                hasRemoteUpscalers = false,
                isQualcommDevice = true,
                hasLocalMnnUpscaler = true,
            ),
        )
        assertTrue(
            shouldShowUpscaleEntry(
                remoteActive = false,
                hasRemoteUpscalers = false,
                isQualcommDevice = true,
                hasLocalMnnUpscaler = false,
            ),
        )
        assertTrue(
            shouldShowUpscaleEntry(
                remoteActive = false,
                hasRemoteUpscalers = false,
                isQualcommDevice = false,
                hasLocalMnnUpscaler = true,
            ),
        )
        assertFalse(
            shouldShowUpscaleEntry(
                remoteActive = false,
                hasRemoteUpscalers = true,
                isQualcommDevice = false,
                hasLocalMnnUpscaler = false,
            ),
        )
    }

    @Test
    fun remoteCatalogActions_gateSyncAndClearOnInputAndCacheState() {
        assertTrue(canSyncRemoteCatalog(isSyncing = false, urlInput = "https://example.com/catalog.json"))
        assertFalse(canSyncRemoteCatalog(isSyncing = true, urlInput = "https://example.com/catalog.json"))
        assertFalse(canSyncRemoteCatalog(isSyncing = false, urlInput = ""))
        assertFalse(canSyncRemoteCatalog(isSyncing = false, urlInput = "   "))

        assertTrue(shouldShowCatalogClearAction(hasRemoteCache = true, urlInput = ""))
        assertTrue(shouldShowCatalogClearAction(hasRemoteCache = false, urlInput = "https://example.com"))
        assertFalse(shouldShowCatalogClearAction(hasRemoteCache = false, urlInput = ""))
        assertFalse(shouldShowCatalogClearAction(hasRemoteCache = false, urlInput = "   "))
    }
}
