package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShareField

/**
 * Field-by-field update computed from imported clipboard parameters and the
 * fields the user chose to apply. Null means "leave the live value alone"; an
 * empty [seed] clears the field back to random.
 */
@Immutable
data class ImportedParamsUpdate(
    val prompt: String? = null,
    val negativePrompt: String? = null,
    val steps: Float? = null,
    val cfg: Float? = null,
    val seed: String? = null,
    val scheduler: String? = null,
    val denoiseStrength: Float? = null,
)

/** Pure mapping from shared clipboard parameters to a live-control update. */
fun buildImportedParamsUpdate(
    imported: ImportedParams,
    selectedFields: Set<ParamShareField>,
): ImportedParamsUpdate {
    var update = ImportedParamsUpdate()
    if (ParamShareField.PROMPT in selectedFields) {
        update = update.copy(prompt = imported.prompt)
    }
    if (ParamShareField.NEGATIVE_PROMPT in selectedFields) {
        update = update.copy(negativePrompt = imported.negativePrompt)
    }
    if (ParamShareField.STEPS in selectedFields) {
        update = update.copy(steps = imported.steps?.toFloat())
    }
    if (ParamShareField.CFG in selectedFields) {
        update = update.copy(cfg = imported.cfg)
    }
    if (ParamShareField.SEED in selectedFields) {
        update = update.copy(seed = imported.seed?.toString() ?: "")
    }
    if (ParamShareField.SCHEDULER in selectedFields) {
        update = update.copy(scheduler = imported.scheduler)
    }
    if (ParamShareField.DENOISE_STRENGTH in selectedFields) {
        update = update.copy(denoiseStrength = imported.denoiseStrength)
    }
    return update
}
