package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import io.github.xororz.localdream.data.GenerationDefaults
import io.github.xororz.localdream.ui.screens.inferAspectRatioString
import io.github.xororz.localdream.ui.screens.snapDitSize

/**
 * Owns the prompt-page Compose controls and maps writeback payloads (preset,
 * reproduce, import, initial load, reset) onto them. Prompt text itself stays
 * in PromptFieldController; callers inject the replace callbacks so prompt
 * edits still flow through the existing field controller.
 */
internal class ParamStateControls(
    initial: GenerationParameterState,
    initialUltrafix: UltrafixParameterState,
    private val replacePrompt: (String) -> Unit = {},
    private val replaceNegativePrompt: (String) -> Unit = {},
) {
    val stepsState: MutableFloatState = mutableFloatStateOf(initial.steps)
    val cfgState: MutableFloatState = mutableFloatStateOf(initial.cfg)
    val seedState: MutableState<String> = mutableStateOf(initial.seed)
    val denoiseStrengthState: MutableFloatState = mutableFloatStateOf(initial.denoiseStrength)
    val useOpenClState: MutableState<Boolean> = mutableStateOf(initial.useOpenCl)
    val batchCountsState: MutableIntState = mutableIntStateOf(initial.batchCounts)
    val schedulerState: MutableState<String> = mutableStateOf(initial.scheduler)
    val aspectRatioState: MutableState<String> = mutableStateOf(initial.aspectRatio)
    val widthState: MutableIntState = mutableIntStateOf(initial.width)
    val heightState: MutableIntState = mutableIntStateOf(initial.height)
    val ultrafixStepsState: MutableFloatState = mutableFloatStateOf(initialUltrafix.steps)
    val ultrafixDenoiseStepsState: MutableIntState = mutableIntStateOf(initialUltrafix.denoiseSteps)
    val ultrafixQualityDenoiseState: MutableState<Boolean> = mutableStateOf(initialUltrafix.qualityDenoise)

    fun snapshot(prompt: String, negativePrompt: String): GenerationParameterState = GenerationParameterState(
        prompt = prompt,
        negativePrompt = negativePrompt,
        steps = stepsState.floatValue,
        cfg = cfgState.floatValue,
        seed = seedState.value,
        denoiseStrength = denoiseStrengthState.floatValue,
        useOpenCl = useOpenClState.value,
        batchCounts = batchCountsState.intValue,
        scheduler = schedulerState.value,
        aspectRatio = aspectRatioState.value,
        width = widthState.intValue,
        height = heightState.intValue,
    )

    val ultrafixSnapshot: UltrafixParameterState
        get() = UltrafixParameterState(
            steps = ultrafixStepsState.floatValue,
            denoiseSteps = ultrafixDenoiseStepsState.intValue,
            qualityDenoise = ultrafixQualityDenoiseState.value,
        )

    fun applySquareSize(value: Float) {
        val newSize = snapSquareSliderSize(value)
        widthState.intValue = newSize
        heightState.intValue = newSize
    }

    fun applyDitWidth(value: Float) {
        val newWidth = snapDitSize(value)
        widthState.intValue = newWidth
        aspectRatioState.value = inferAspectRatioString(newWidth, heightState.intValue)
    }

    fun applyDitHeight(value: Float) {
        val newHeight = snapDitSize(value)
        heightState.intValue = newHeight
        aspectRatioState.value = inferAspectRatioString(widthState.intValue, newHeight)
    }

    fun applyPreset(applied: PresetApplication) {
        applied.prompt?.let(replacePrompt)
        applied.negativePrompt?.let(replaceNegativePrompt)
        applied.steps?.let { stepsState.floatValue = it }
        applied.cfg?.let { cfgState.floatValue = it }
        applied.seed?.let { seedState.value = it }
        applied.scheduler?.let { schedulerState.value = it }
        applied.denoiseStrength?.let { denoiseStrengthState.floatValue = it }
    }

    fun applyReproduceUpdate(update: ReproduceParameterUpdate) {
        update.prompt?.let(replacePrompt)
        update.negativePrompt?.let(replaceNegativePrompt)
        update.steps?.let { stepsState.floatValue = it }
        update.cfg?.let { cfgState.floatValue = it }
        update.seed?.let { seedState.value = it }
        update.scheduler?.let { schedulerState.value = it }
        update.denoiseStrength?.let { denoiseStrengthState.floatValue = it }
        update.ultrafixSteps?.let { ultrafixStepsState.floatValue = it }
        update.ultrafixDenoiseSteps?.let { ultrafixDenoiseStepsState.intValue = it }
        update.aspectRatio?.let { aspectRatioState.value = it }
    }

    fun applyImportedUpdate(update: ImportedParamsUpdate) {
        update.prompt?.let(replacePrompt)
        update.negativePrompt?.let(replaceNegativePrompt)
        update.steps?.let { stepsState.floatValue = it }
        update.cfg?.let { cfgState.floatValue = it }
        update.seed?.let { seedState.value = it }
        update.scheduler?.let { schedulerState.value = it }
        update.denoiseStrength?.let { denoiseStrengthState.floatValue = it }
    }

    fun applyInitialState(state: GenerationParameterState) {
        replacePrompt(state.prompt)
        replaceNegativePrompt(state.negativePrompt)
        stepsState.floatValue = state.steps
        cfgState.floatValue = state.cfg
        seedState.value = state.seed
        denoiseStrengthState.floatValue = state.denoiseStrength
        useOpenClState.value = state.useOpenCl
        batchCountsState.intValue = state.batchCounts
        schedulerState.value = state.scheduler
        aspectRatioState.value = state.aspectRatio
        widthState.intValue = state.width
        heightState.intValue = state.height
    }

    fun applyResetDefaults(defaults: GenerationDefaults) {
        stepsState.floatValue = defaults.steps
        cfgState.floatValue = defaults.cfg
        seedState.value = defaults.seed
        batchCountsState.intValue = defaults.batchCounts
        schedulerState.value = defaults.scheduler
        aspectRatioState.value = defaults.aspectRatio
        replacePrompt(defaults.prompt)
        replaceNegativePrompt(defaults.negativePrompt)
        denoiseStrengthState.floatValue = defaults.denoiseStrength
    }

    fun applyLoadedUltrafix(steps: Float, denoiseSteps: Int, qualityDenoise: Boolean) {
        ultrafixStepsState.floatValue = steps
        ultrafixDenoiseStepsState.intValue = clampUltrafixDenoiseSteps(steps, denoiseSteps)
        ultrafixQualityDenoiseState.value = qualityDenoise
    }

    fun updateUltrafixSteps(value: Float) {
        ultrafixStepsState.floatValue = value
        val currentDenoiseSteps = ultrafixDenoiseStepsState.intValue
        val clampedDenoiseSteps = clampUltrafixDenoiseStepsDown(
            currentDenoiseSteps = currentDenoiseSteps,
            steps = value,
        )
        if (clampedDenoiseSteps != currentDenoiseSteps) {
            ultrafixDenoiseStepsState.intValue = clampedDenoiseSteps
        }
    }

    fun updateUltrafixDenoiseSteps(value: Int) {
        ultrafixDenoiseStepsState.intValue = value
    }

    fun updateUltrafixQualityDenoise(enabled: Boolean) {
        ultrafixQualityDenoiseState.value = enabled
    }

    fun restoreUltrafixDefaults() {
        ultrafixStepsState.floatValue = GenerationDefaults.GLOBAL.ultrafixSteps
        ultrafixDenoiseStepsState.intValue = GenerationDefaults.GLOBAL.ultrafixDenoiseSteps
        ultrafixQualityDenoiseState.value = GenerationDefaults.GLOBAL.ultrafixQualityDenoise
    }
}
