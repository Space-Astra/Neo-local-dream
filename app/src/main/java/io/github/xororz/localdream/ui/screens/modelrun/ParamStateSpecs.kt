package io.github.xororz.localdream.ui.screens.modelrun

import io.github.xororz.localdream.data.GenerationDefaults
import kotlin.math.roundToInt

internal const val DEFAULT_PARAMETER_DIMENSION = 512
internal const val SIZE_SLIDER_STEP = 64
internal const val SIZE_SLIDER_MIN = 128
internal const val SIZE_SLIDER_MAX = 512

/** Snaps a square-size slider value to 64px steps inside the 128..512 range. */
internal fun snapSquareSliderSize(value: Float): Int = ((value / SIZE_SLIDER_STEP).roundToInt() * SIZE_SLIDER_STEP)
    .coerceIn(SIZE_SLIDER_MIN, SIZE_SLIDER_MAX)

/** Rounds a batch-count slider value and clamps it to the supported range. */
internal fun normalizeBatchCounts(value: Float): Int = value.roundToInt().coerceIn(PARAM_BATCH_MIN, PARAM_BATCH_MAX)

/** Upper bound for UltraFix denoise steps given the total step count. */
internal fun maxUltrafixDenoiseSteps(steps: Float): Int = minOf(
    GenerationDefaults.ULTRAFIX_DENOISE_STEPS_MAX,
    steps.roundToInt(),
)

/** Clamps a persisted UltraFix denoise step count into 0..min(max, steps). */
internal fun clampUltrafixDenoiseSteps(steps: Float, denoiseSteps: Int): Int = denoiseSteps.coerceIn(
    0,
    maxUltrafixDenoiseSteps(steps),
)

/**
 * Clamps down an existing UltraFix denoise count when total steps shrink.
 * Raising steps never bumps the existing denoise step count.
 */
internal fun clampUltrafixDenoiseStepsDown(currentDenoiseSteps: Int, steps: Float): Int {
    val maxDenoise = maxUltrafixDenoiseSteps(steps)
    return if (currentDenoiseSteps > maxDenoise) maxDenoise else currentDenoiseSteps
}
