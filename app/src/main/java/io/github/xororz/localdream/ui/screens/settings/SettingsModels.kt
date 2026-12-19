package io.github.xororz.localdream.ui.screens.settings

import androidx.compose.runtime.Immutable

/** Download-source choices; [storedValue] and URLs mirror persisted preferences. */
enum class DownloadSourceOption(
    val storedValue: String,
    val fixedBaseUrl: String?,
) {
    HUGGING_FACE("huggingface", "https://huggingface.co/"),
    HF_MIRROR("hf-mirror", "https://hf-mirror.com/"),
    CUSTOM("custom", null),
    ;

    val isCustom: Boolean
        get() = fixedBaseUrl == null

    /** URL used when this option is selected; custom starts from the https:// prefix. */
    val selectionBaseUrl: String
        get() = fixedBaseUrl ?: CUSTOM_INITIAL_URL

    /** Read-only display for fixed presets; custom keeps the live input. */
    fun displayUrl(customBaseUrl: String): String = fixedBaseUrl ?: customBaseUrl

    companion object {
        const val CUSTOM_INITIAL_URL = "https://"

        fun fromStored(storedValue: String): DownloadSourceOption = entries.firstOrNull { it.storedValue == storedValue } ?: HUGGING_FACE
    }
}

/** SharedPreferences keys read and written by the settings screen. */
object AppSettingsPreferenceKeys {
    const val USE_IMG2IMG = "use_img2img"
    const val SHOW_DIFFUSION_PROCESS = "show_diffusion_process"
    const val SHOW_DIFFUSION_STRIDE = "show_diffusion_stride"
    const val ENABLE_LOG_CAPTURE = "enable_log_capture"
    const val LISTEN_ON_ALL_ADDRESSES = "listen_on_all_addresses"
    const val ENABLE_TAG_AUTOCOMPLETE = "enable_tag_autocomplete"
    const val SDXL_LOWRAM = "sdxl_lowram"
    const val ANIMA_LOWRAM = "anima_lowram"
    const val ANIMA_SEQ_DIT = "anima_seq_dit"
}

const val PREVIEW_STRIDE_MIN = 1f
const val PREVIEW_STRIDE_MAX = 10f
const val PREVIEW_STRIDE_STEPS = 8

@Immutable
data class AppSettingsSnapshot(
    val useImg2img: Boolean = true,
    val showProcess: Boolean = false,
    val previewStride: Float = PREVIEW_STRIDE_MIN,
    val captureLogs: Boolean = false,
    val listenOnAllAddresses: Boolean = false,
    val enableTagAutocomplete: Boolean = true,
    val sdxlLowRam: Boolean = true,
    val animaLowRam: Boolean = true,
    val animaSeqDit: Boolean = false,
)

/** Reads the preference-backed feature switches, falling back to their defaults. */
fun readAppSettingsSnapshot(
    readBoolean: (key: String, defaultValue: Boolean) -> Boolean,
    readInt: (key: String, defaultValue: Int) -> Int,
): AppSettingsSnapshot = AppSettingsSnapshot(
    useImg2img = readBoolean(AppSettingsPreferenceKeys.USE_IMG2IMG, true),
    showProcess = readBoolean(AppSettingsPreferenceKeys.SHOW_DIFFUSION_PROCESS, false),
    previewStride = readInt(AppSettingsPreferenceKeys.SHOW_DIFFUSION_STRIDE, 1).toFloat(),
    captureLogs = readBoolean(AppSettingsPreferenceKeys.ENABLE_LOG_CAPTURE, false),
    listenOnAllAddresses = readBoolean(AppSettingsPreferenceKeys.LISTEN_ON_ALL_ADDRESSES, false),
    enableTagAutocomplete = readBoolean(AppSettingsPreferenceKeys.ENABLE_TAG_AUTOCOMPLETE, true),
    sdxlLowRam = readBoolean(AppSettingsPreferenceKeys.SDXL_LOWRAM, true),
    animaLowRam = readBoolean(AppSettingsPreferenceKeys.ANIMA_LOWRAM, true),
    animaSeqDit = readBoolean(AppSettingsPreferenceKeys.ANIMA_SEQ_DIT, false),
)

/** Remote mode exposes the entry only when the host advertises an upscaler. */
fun shouldShowUpscaleEntry(
    remoteActive: Boolean,
    hasRemoteUpscalers: Boolean,
    isQualcommDevice: Boolean,
    hasLocalMnnUpscaler: Boolean,
): Boolean = if (remoteActive) {
    hasRemoteUpscalers
} else {
    isQualcommDevice || hasLocalMnnUpscaler
}

fun canSyncRemoteCatalog(isSyncing: Boolean, urlInput: String): Boolean = !isSyncing && urlInput.isNotBlank()

fun shouldShowCatalogClearAction(hasRemoteCache: Boolean, urlInput: String): Boolean = hasRemoteCache || urlInput.isNotBlank()
