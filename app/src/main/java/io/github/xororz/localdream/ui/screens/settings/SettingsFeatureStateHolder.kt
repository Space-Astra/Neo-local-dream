package io.github.xororz.localdream.ui.screens.settings

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Owns the feature switches in the settings card and their preference writes.
 * Persistence and loading stay behind callbacks so the whole holder is
 * JVM-testable without Android preferences.
 */
@Stable
class SettingsFeatureStateHolder(
    initial: AppSettingsSnapshot = AppSettingsSnapshot(),
    private val persistBoolean: (key: String, value: Boolean) -> Unit = { _, _ -> },
    private val persistPreviewStride: (value: Int) -> Unit = {},
) {
    var useImg2img by mutableStateOf(initial.useImg2img)
        private set
    var showProcess by mutableStateOf(initial.showProcess)
        private set
    var previewStride by mutableFloatStateOf(initial.previewStride)
        private set
    var captureLogs by mutableStateOf(initial.captureLogs)
        private set
    var listenOnAllAddresses by mutableStateOf(initial.listenOnAllAddresses)
        private set
    var enableTagAutocomplete by mutableStateOf(initial.enableTagAutocomplete)
        private set
    var sdxlLowRam by mutableStateOf(initial.sdxlLowRam)
        private set
    var animaLowRam by mutableStateOf(initial.animaLowRam)
        private set
    var animaSeqDit by mutableStateOf(initial.animaSeqDit)
        private set

    fun applyLoaded(snapshot: AppSettingsSnapshot) {
        useImg2img = snapshot.useImg2img
        showProcess = snapshot.showProcess
        previewStride = snapshot.previewStride
        captureLogs = snapshot.captureLogs
        listenOnAllAddresses = snapshot.listenOnAllAddresses
        enableTagAutocomplete = snapshot.enableTagAutocomplete
        sdxlLowRam = snapshot.sdxlLowRam
        animaLowRam = snapshot.animaLowRam
        animaSeqDit = snapshot.animaSeqDit
    }

    fun updateUseImg2img(value: Boolean) {
        useImg2img = value
        persistBoolean(AppSettingsPreferenceKeys.USE_IMG2IMG, value)
    }

    fun updateShowProcess(value: Boolean) {
        showProcess = value
        persistBoolean(AppSettingsPreferenceKeys.SHOW_DIFFUSION_PROCESS, value)
    }

    fun updatePreviewStride(value: Float) {
        previewStride = value
    }

    /** Persists the integer stride after the slider drag finishes. */
    fun commitPreviewStride() {
        persistPreviewStride(previewStride.toInt())
    }

    fun updateCaptureLogs(value: Boolean) {
        captureLogs = value
        persistBoolean(AppSettingsPreferenceKeys.ENABLE_LOG_CAPTURE, value)
    }

    fun updateListenOnAllAddresses(value: Boolean) {
        listenOnAllAddresses = value
        persistBoolean(AppSettingsPreferenceKeys.LISTEN_ON_ALL_ADDRESSES, value)
    }

    fun updateEnableTagAutocomplete(value: Boolean) {
        enableTagAutocomplete = value
        persistBoolean(AppSettingsPreferenceKeys.ENABLE_TAG_AUTOCOMPLETE, value)
    }

    fun updateSdxlLowRam(value: Boolean) {
        sdxlLowRam = value
        persistBoolean(AppSettingsPreferenceKeys.SDXL_LOWRAM, value)
    }

    fun updateAnimaLowRam(value: Boolean) {
        animaLowRam = value
        persistBoolean(AppSettingsPreferenceKeys.ANIMA_LOWRAM, value)
    }

    fun updateAnimaSeqDit(value: Boolean) {
        animaSeqDit = value
        persistBoolean(AppSettingsPreferenceKeys.ANIMA_SEQ_DIT, value)
    }
}
