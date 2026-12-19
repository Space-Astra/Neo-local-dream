package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.db.GenerationPresetEntity

/** Default name for a preset imported from the clipboard. */
fun presetImportName(existingCount: Int): String = "Preset ${existingCount + 1}"

/** Compact metadata line shown under a preset card, or null when empty. */
fun presetMetaSummary(steps: Int?, cfg: Float?, scheduler: String?): String? {
    val meta = buildList {
        steps?.let { add("Steps $it") }
        cfg?.let { add("CFG $it") }
        scheduler?.takeIf { it.isNotBlank() }?.let { add(it) }
    }
    return meta.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

/** Editable text fields backing [AssetPresetsEditorDialog]. */
@Immutable
data class AssetPresetEditorDraft(
    val name: String = "",
    val category: String = "",
    val prompt: String = "",
    val negativePrompt: String = "",
    val stepsText: String = "",
    val cfgText: String = "",
    val scheduler: String = "",
) {
    val canSave: Boolean
        get() = name.isNotBlank()

    /**
     * Applies the editor fields without dropping fields the dialog does not
     * expose (id, seed, denoise, favorite, updatedAt) from [initial].
     */
    fun toEntity(initial: GenerationPresetEntity?): GenerationPresetEntity {
        val base = initial ?: GenerationPresetEntity(name = name.trim())
        return base.copy(
            name = name.trim(),
            category = category.trim(),
            prompt = prompt,
            negativePrompt = negativePrompt,
            steps = stepsText.trim().toIntOrNull(),
            cfg = cfgText.trim().toFloatOrNull(),
            scheduler = scheduler.trim().ifBlank { null },
        )
    }

    companion object {
        fun from(initial: GenerationPresetEntity?): AssetPresetEditorDraft = AssetPresetEditorDraft(
            name = initial?.name ?: "",
            category = initial?.category ?: "",
            prompt = initial?.prompt ?: "",
            negativePrompt = initial?.negativePrompt ?: "",
            stepsText = initial?.steps?.toString() ?: "",
            cfgText = initial?.cfg?.toString() ?: "",
            scheduler = initial?.scheduler ?: "",
        )
    }
}
