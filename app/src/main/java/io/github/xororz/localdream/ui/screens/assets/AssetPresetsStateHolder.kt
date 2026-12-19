package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.db.GenerationPresetEntity

/** Dialog and busy flags owned by the dictionaries and presets tab. */
@Immutable
data class AssetPresetsUiState(
    val tagImportBusy: Boolean = false,
    val showCreatePresetDialog: Boolean = false,
    val editingPreset: GenerationPresetEntity? = null,
    val presetToDelete: GenerationPresetEntity? = null,
) {
    val isEditorVisible: Boolean
        get() = showCreatePresetDialog || editingPreset != null

    val editorInitial: GenerationPresetEntity?
        get() = editingPreset
}

/** Local UI state only; CSV and preset persistence stays in the tab coroutines. */
@Stable
class AssetPresetsStateHolder {
    var state by mutableStateOf(AssetPresetsUiState())
        private set

    fun setTagImportBusy(busy: Boolean) {
        state = state.copy(tagImportBusy = busy)
    }

    fun requestCreatePreset() {
        state = state.copy(showCreatePresetDialog = true, editingPreset = null)
    }

    fun requestEditPreset(preset: GenerationPresetEntity) {
        state = state.copy(showCreatePresetDialog = false, editingPreset = preset)
    }

    fun dismissPresetEditor() {
        state = state.copy(showCreatePresetDialog = false, editingPreset = null)
    }

    fun requestDeletePreset(preset: GenerationPresetEntity) {
        state = state.copy(presetToDelete = preset)
    }

    fun dismissDeletePreset() {
        state = state.copy(presetToDelete = null)
    }
}
