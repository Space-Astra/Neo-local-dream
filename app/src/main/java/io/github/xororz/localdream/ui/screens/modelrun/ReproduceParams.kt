package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.GenerationDefaults
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.ui.screens.inferAspectRatioString
import io.github.xororz.localdream.utils.ParamShareField
import kotlin.math.roundToInt

/**
 * Field-by-field update computed from a recorded [GenerationParameters] and
 * the fields the user chose to reproduce. Null means "leave the live value
 * alone". UltraFix results carry their steps/denoise in a separate state, so
 * those fields are routed to `ultrafixSteps`/`ultrafixDenoiseSteps` instead.
 */
@Immutable
data class ReproduceParameterUpdate(
    val prompt: String? = null,
    val negativePrompt: String? = null,
    val steps: Float? = null,
    val cfg: Float? = null,
    val seed: String? = null,
    val scheduler: String? = null,
    val denoiseStrength: Float? = null,
    val ultrafixSteps: Float? = null,
    val ultrafixDenoiseSteps: Int? = null,
    val aspectRatio: String? = null,
    val needSaveUltrafixParams: Boolean = false,
)

/**
 * Pure mapping from recorded parameters to a live-control update. Shared by
 * the in-run reproduce dialog and the global-gallery handoff.
 *
 * UltraFix notes: its denoise is stored as a strength but edited as a step
 * count, so the recorded strength is converted back to steps with the same
 * `(strength * total + 0.5).roundToInt()` inverse used by the dialog; the
 * existing denoise step count is clamped when only steps are selected.
 */
fun buildReproduceParameterUpdate(
    params: GenerationParameters,
    selectedFields: Set<ParamShareField>,
    isFixedCanvas: Boolean,
    useImg2img: Boolean,
    currentAspectRatio: String,
    currentUltrafixDenoiseSteps: Int,
): ReproduceParameterUpdate {
    val isUltrafix = params.mode == GenerationMode.ULTRAFIX
    var update = ReproduceParameterUpdate()
    if (ParamShareField.PROMPT in selectedFields) {
        update = update.copy(prompt = params.prompt)
    }
    if (ParamShareField.NEGATIVE_PROMPT in selectedFields) {
        update = update.copy(negativePrompt = params.negativePrompt)
    }
    if (ParamShareField.STEPS in selectedFields) {
        if (isUltrafix) {
            val maxDenoiseSteps = minOf(
                GenerationDefaults.ULTRAFIX_DENOISE_STEPS_MAX,
                params.steps,
            )
            update = update.copy(
                ultrafixSteps = params.steps.toFloat(),
                ultrafixDenoiseSteps = currentUltrafixDenoiseSteps.coerceIn(0, maxDenoiseSteps),
            )
        } else {
            update = update.copy(steps = params.steps.toFloat())
        }
    }
    if (ParamShareField.CFG in selectedFields) {
        update = update.copy(cfg = params.cfg)
    }
    if (ParamShareField.SEED in selectedFields) {
        update = update.copy(seed = params.seed?.toString() ?: "")
    }
    if (ParamShareField.SCHEDULER in selectedFields) {
        update = update.copy(scheduler = params.scheduler)
    }
    if (ParamShareField.DENOISE_STRENGTH in selectedFields) {
        if (isUltrafix) {
            // Invert strength = (steps - 0.5) / total -> steps.
            val total = params.steps
            val maxDenoiseSteps = minOf(
                GenerationDefaults.ULTRAFIX_DENOISE_STEPS_MAX,
                total,
            )
            val denoiseSteps = (params.denoiseStrength * total + 0.5f).roundToInt()
                .coerceIn(0, maxDenoiseSteps)
            update = update.copy(ultrafixDenoiseSteps = denoiseSteps)
        } else {
            update = update.copy(denoiseStrength = params.denoiseStrength)
        }
    }
    if (isFixedCanvas && useImg2img) {
        val newRatio = inferAspectRatioString(params.width, params.height)
        if (newRatio != currentAspectRatio) {
            update = update.copy(aspectRatio = newRatio)
        }
    }
    if (isUltrafix) {
        update = update.copy(needSaveUltrafixParams = true)
    }
    return update
}
