package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Composable
import io.github.xororz.localdream.data.db.GenerationPresetEntity

/** Prompt-page preset row section; presets can only be applied while idle. */
@Composable
internal fun RunBodyPromptSectionsPresetRow(
    presets: List<GenerationPresetEntity>,
    enabled: Boolean,
    onApplyPreset: (GenerationPresetEntity) -> Unit,
) {
    PromptPresetRow(
        presets = presets,
        enabled = enabled,
        onApplyPreset = { preset -> onApplyPreset(preset) },
    )
}
