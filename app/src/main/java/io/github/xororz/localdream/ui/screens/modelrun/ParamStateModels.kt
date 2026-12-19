package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.data.GenerationDefaults

/** Immutable snapshot of the prompt-page generation controls (prompts included). */
@Immutable
data class GenerationParameterState(
    val prompt: String = "",
    val negativePrompt: String = "",
    val steps: Float = GenerationDefaults.GLOBAL.steps,
    val cfg: Float = GenerationDefaults.GLOBAL.cfg,
    val seed: String = GenerationDefaults.GLOBAL.seed,
    val denoiseStrength: Float = GenerationDefaults.GLOBAL.denoiseStrength,
    val useOpenCl: Boolean = false,
    val batchCounts: Int = GenerationDefaults.GLOBAL.batchCounts,
    val scheduler: String = GenerationDefaults.GLOBAL.scheduler,
    val aspectRatio: String = GenerationDefaults.GLOBAL.aspectRatio,
    val width: Int = DEFAULT_PARAMETER_DIMENSION,
    val height: Int = DEFAULT_PARAMETER_DIMENSION,
)

/** Immutable snapshot of the UltraFix-specific parameters (persisted separately). */
@Immutable
data class UltrafixParameterState(
    val steps: Float = GenerationDefaults.GLOBAL.ultrafixSteps,
    val denoiseSteps: Int = GenerationDefaults.GLOBAL.ultrafixDenoiseSteps,
    val qualityDenoise: Boolean = GenerationDefaults.GLOBAL.ultrafixQualityDenoise,
)
