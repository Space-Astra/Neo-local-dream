package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import io.github.xororz.localdream.data.GenerationDefaults
import io.github.xororz.localdream.data.GenerationPrefs
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.ui.screens.defaultGenerationSize
import io.github.xororz.localdream.ui.screens.inferAspectRatioString
import io.github.xororz.localdream.ui.screens.snapDitSize
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShareField
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DEFAULT_PARAMETER_DIMENSION = 512
private const val PARAM_SAVE_DELAY_MILLIS = 1000L
private const val ULTRAFIX_SAVE_DELAY_MILLIS = 500L
private const val SIZE_SLIDER_STEP = 64
private const val SIZE_SLIDER_MIN = 128
private const val SIZE_SLIDER_MAX = 512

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

/** Result of resolving per-model preferences/defaults on first composition. */
@Immutable
data class InitialGenerationParameters(
    val state: GenerationParameterState,
    val shouldPersist: Boolean,
)

/**
 * Resolves the prompt-page controls when the screen first loads a model.
 * First runs start from the model's resolved defaults; later runs restore
 * per-model preferences (global fallbacks are baked into [GenerationPrefs]),
 * clamp DiT sizes to supported steps, and drop remote resolutions the host
 * does not offer.
 */
fun resolveInitialGenerationParameters(
    prefs: GenerationPrefs,
    defaults: GenerationDefaults,
    usesFixedCanvas: Boolean,
    runOnCpu: Boolean,
    isDit: Boolean,
    useImg2img: Boolean,
    allowedRemoteSizes: List<Resolution>? = null,
): InitialGenerationParameters {
    val isFirstRun = !prefs.hasSaved
    val defaultSize = defaultGenerationSize(
        usesFixedCanvas = usesFixedCanvas,
        runOnCpu = runOnCpu,
        isDit = isDit,
    )
    var width = when {
        usesFixedCanvas -> 1024
        prefs.width == -1 -> defaultSize
        else -> if (isDit) snapDitSize(prefs.width.toFloat()) else prefs.width
    }
    var height = when {
        usesFixedCanvas -> 1024
        prefs.height == -1 -> defaultSize
        else -> if (isDit) snapDitSize(prefs.height.toFloat()) else prefs.height
    }
    // Preferences are keyed by bare modelId and shared with a local model of
    // the same id, so the saved resolution may be a patch the HOST doesn't
    // have (e.g. 768 saved locally, host only has 512). Sending it would make
    // the host silently fall back to 512 while this screen still generates at
    // 768 - shape mismatch.
    if (allowedRemoteSizes != null && !usesFixedCanvas && !runOnCpu && !isDit) {
        if (allowedRemoteSizes.none { it.width == width && it.height == height }) {
            width = 512
            height = 512
        }
    }
    val state = GenerationParameterState(
        prompt = if (isFirstRun) defaults.prompt else prefs.prompt,
        negativePrompt = if (isFirstRun) defaults.negativePrompt else prefs.negativePrompt,
        steps = if (isFirstRun) defaults.steps else prefs.steps,
        cfg = if (isFirstRun) defaults.cfg else prefs.cfg,
        seed = prefs.seed,
        denoiseStrength = if (isFirstRun) defaults.denoiseStrength else prefs.denoiseStrength,
        useOpenCl = prefs.useOpenCL,
        batchCounts = prefs.batchCounts,
        scheduler = if (isFirstRun) defaults.scheduler else prefs.scheduler,
        // Without img2img the backend has no VAE encoder, so a stored
        // non-1:1 ratio would silently fall back to 1024x1024 anyway.
        aspectRatio = if (useImg2img) prefs.aspectRatio else "1:1",
        width = width,
        height = height,
    )
    val shouldPersist = isFirstRun ||
        (isDit && (prefs.width != width || prefs.height != height))
    return InitialGenerationParameters(state = state, shouldPersist = shouldPersist)
}

private fun snapSquareSliderSize(value: Float): Int = ((value / SIZE_SLIDER_STEP).roundToInt() * SIZE_SLIDER_STEP)
    .coerceIn(SIZE_SLIDER_MIN, SIZE_SLIDER_MAX)

private fun clampUltrafixDenoiseSteps(steps: Float, denoiseSteps: Int): Int = denoiseSteps.coerceIn(
    0,
    minOf(GenerationDefaults.ULTRAFIX_DENOISE_STEPS_MAX, steps.roundToInt()),
)

/**
 * Owns the prompt-page generation parameter domain and its persistence.
 *
 * The prompt text itself stays in the existing `PromptFieldController`
 * (undo/redo, autocomplete and caret state); this holder samples the latest
 * text through [promptText]/[negativePromptText] whenever it builds a snapshot
 * or persists, and writes prompt changes back through
 * [replacePrompt]/[replaceNegativePrompt]. Every other parameter, the UltraFix
 * settings, the debounced saves, initial preference resolution and the
 * preset / reproduce / import / reset writebacks live here. Persistence and
 * coroutine plumbing are injected so the whole thing is JVM unit-testable.
 */
@Stable
class GenerationParameterStateHolder(
    private val scope: CoroutineScope,
    private val persistAllFields: suspend (GenerationParameterState) -> Unit,
    initial: GenerationParameterState = GenerationParameterState(),
    initialUltrafix: UltrafixParameterState = UltrafixParameterState(),
    private val promptText: () -> String = { "" },
    private val negativePromptText: () -> String = { "" },
    private val replacePrompt: (String) -> Unit = {},
    private val replaceNegativePrompt: (String) -> Unit = {},
    private val persistUltrafix: suspend (UltrafixParameterState) -> Unit = {},
    private val persistResolution: suspend (width: Int, height: Int) -> Unit = { _, _ -> },
    private val saveAllDelayMillis: Long = PARAM_SAVE_DELAY_MILLIS,
    private val saveUltrafixDelayMillis: Long = ULTRAFIX_SAVE_DELAY_MILLIS,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    // Exposed as Compose state so the screen can keep thin `by` delegates for
    // the many existing read sites; ownership stays in this holder.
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

    private var saveAllJob: Job? = null
    private var saveUltrafixJob: Job? = null

    /** Current immutable snapshot, including the live prompt text. */
    val state: GenerationParameterState
        get() = GenerationParameterState(
            prompt = promptText(),
            negativePrompt = negativePromptText(),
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

    /** Current immutable UltraFix snapshot. */
    val ultrafixState: UltrafixParameterState
        get() = UltrafixParameterState(
            steps = ultrafixStepsState.floatValue,
            denoiseSteps = ultrafixDenoiseStepsState.intValue,
            qualityDenoise = ultrafixQualityDenoiseState.value,
        )

    /** Schedules the debounced full parameter save; sampled when the delay fires. */
    fun saveAllFields() {
        saveAllJob?.cancel()
        saveAllJob = scope.launch(ioDispatcher) {
            delay(saveAllDelayMillis)
            persistAllFields(state)
        }
    }

    /** Schedules the debounced UltraFix settings save. */
    fun saveUltrafixParams() {
        saveUltrafixJob?.cancel()
        saveUltrafixJob = scope.launch(ioDispatcher) {
            delay(saveUltrafixDelayMillis)
            persistUltrafix(ultrafixState)
        }
    }

    /** Cancels a pending debounced full save (screen teardown mirrors the old cleanup). */
    fun cancelPendingSaveAll() {
        saveAllJob?.cancel()
        saveAllJob = null
    }

    fun onStepsChange(value: Float) {
        stepsState.floatValue = value
        saveAllFields()
    }

    fun onCfgChange(value: Float) {
        cfgState.floatValue = value
        saveAllFields()
    }

    fun onSizeChange(value: Float) {
        val newSize = snapSquareSliderSize(value)
        widthState.intValue = newSize
        heightState.intValue = newSize
        saveAllFields()
    }

    // DiT models take the requested size directly, so width and height are two
    // plain controls; aspectRatio is kept in step for the img2img crop and for
    // whatever reads it back from history.
    fun onDitWidthChange(value: Float) {
        val newWidth = snapDitSize(value)
        widthState.intValue = newWidth
        aspectRatioState.value = inferAspectRatioString(newWidth, heightState.intValue)
        saveAllFields()
    }

    fun onDitHeightChange(value: Float) {
        val newHeight = snapDitSize(value)
        heightState.intValue = newHeight
        aspectRatioState.value = inferAspectRatioString(widthState.intValue, newHeight)
        saveAllFields()
    }

    fun onDenoiseStrengthChange(value: Float) {
        denoiseStrengthState.floatValue = value
        saveAllFields()
    }

    fun onSeedChange(value: String) {
        seedState.value = value
        saveAllFields()
    }

    fun onSchedulerChange(value: String) {
        schedulerState.value = value
        saveAllFields()
    }

    fun onBatchCountsChange(value: Float) {
        batchCountsState.intValue = value.roundToInt().coerceIn(PARAM_BATCH_MIN, PARAM_BATCH_MAX)
        saveAllFields()
    }

    fun onUseOpenClChange(enabled: Boolean) {
        useOpenClState.value = enabled
        saveAllFields()
    }

    fun onUseLastSeed(returnedSeed: Long?) {
        seedState.value = returnedSeed.toString()
        saveAllFields()
    }

    /**
     * Applies [ratio] when it actually changed and schedules a save; returns
     * true so the caller can clear its img2img state exactly like before.
     */
    fun applyAspectRatio(ratio: String): Boolean {
        if (aspectRatioState.value == ratio) return false
        aspectRatioState.value = ratio
        saveAllFields()
        return true
    }

    /** Applies a saved preset and persists; the caller owns the confirmation toast. */
    fun applyPreset(preset: GenerationPresetEntity) {
        val applied = buildPresetApplication(preset)
        applied.prompt?.let { replacePrompt(it) }
        applied.negativePrompt?.let { replaceNegativePrompt(it) }
        applied.steps?.let { stepsState.floatValue = it }
        applied.cfg?.let { cfgState.floatValue = it }
        applied.seed?.let { seedState.value = it }
        applied.scheduler?.let { schedulerState.value = it }
        applied.denoiseStrength?.let { denoiseStrengthState.floatValue = it }
        saveAllFields()
    }

    /**
     * Applies the selected fields of recorded [params] to the live controls.
     * Shared by the in-run reproduce dialog and the global-gallery handoff.
     * UltraFix results route steps/denoise into the separate UltraFix state
     * (their denoise is stored as a strength but edited as a step count).
     *
     * Returns true when the aspect ratio changed so the caller can clear
     * img2img state, preserving the previous inline side effect.
     */
    fun applyReproducedParams(
        params: GenerationParameters,
        selectedFields: Set<ParamShareField>,
        isFixedCanvas: Boolean,
        useImg2img: Boolean,
    ): Boolean {
        val update = buildReproduceParameterUpdate(
            params = params,
            selectedFields = selectedFields,
            isFixedCanvas = isFixedCanvas,
            useImg2img = useImg2img,
            currentAspectRatio = aspectRatioState.value,
            currentUltrafixDenoiseSteps = ultrafixDenoiseStepsState.intValue,
        )
        update.prompt?.let { replacePrompt(it) }
        update.negativePrompt?.let { replaceNegativePrompt(it) }
        update.steps?.let { stepsState.floatValue = it }
        update.cfg?.let { cfgState.floatValue = it }
        update.seed?.let { seedState.value = it }
        update.scheduler?.let { schedulerState.value = it }
        update.denoiseStrength?.let { denoiseStrengthState.floatValue = it }
        update.ultrafixSteps?.let { ultrafixStepsState.floatValue = it }
        update.ultrafixDenoiseSteps?.let { ultrafixDenoiseStepsState.intValue = it }
        update.aspectRatio?.let { aspectRatioState.value = it }
        if (update.needSaveUltrafixParams) {
            saveUltrafixParams()
        }
        saveAllFields()
        return update.aspectRatio != null
    }

    /** Applies the selected fields of shared clipboard parameters and persists. */
    fun applyImportedParams(imported: ImportedParams, selectedFields: Set<ParamShareField>) {
        val update = buildImportedParamsUpdate(imported, selectedFields)
        update.prompt?.let { replacePrompt(it) }
        update.negativePrompt?.let { replaceNegativePrompt(it) }
        update.steps?.let { stepsState.floatValue = it }
        update.cfg?.let { cfgState.floatValue = it }
        update.seed?.let { seedState.value = it }
        update.scheduler?.let { schedulerState.value = it }
        update.denoiseStrength?.let { denoiseStrengthState.floatValue = it }
        saveAllFields()
    }

    /**
     * Restores the prompt-page defaults. Keeps the old reset semantics: the
     * live width/height controls are left untouched, while the persisted record
     * gets the default canvas size for this model class and saves immediately.
     */
    fun applyResetDefaults(
        defaults: GenerationDefaults,
        usesFixedCanvas: Boolean,
        runOnCpu: Boolean,
        isDit: Boolean,
    ) {
        stepsState.floatValue = defaults.steps
        cfgState.floatValue = defaults.cfg
        seedState.value = defaults.seed
        batchCountsState.intValue = defaults.batchCounts
        schedulerState.value = defaults.scheduler
        aspectRatioState.value = defaults.aspectRatio
        replacePrompt(defaults.prompt)
        replaceNegativePrompt(defaults.negativePrompt)
        denoiseStrengthState.floatValue = defaults.denoiseStrength
        val defaultSize = defaultGenerationSize(
            usesFixedCanvas = usesFixedCanvas,
            runOnCpu = runOnCpu,
            isDit = isDit,
        )
        val snapshot = GenerationParameterState(
            prompt = defaults.prompt,
            negativePrompt = defaults.negativePrompt,
            steps = defaults.steps,
            cfg = defaults.cfg,
            seed = defaults.seed,
            denoiseStrength = defaults.denoiseStrength,
            useOpenCl = useOpenClState.value,
            batchCounts = defaults.batchCounts,
            scheduler = defaults.scheduler,
            aspectRatio = defaults.aspectRatio,
            width = defaultSize,
            height = defaultSize,
        )
        scope.launch(ioDispatcher) { persistAllFields(snapshot) }
    }

    /** Applies the first-load preference resolution and schedules a save when needed. */
    fun applyInitialParameters(
        prefs: GenerationPrefs,
        defaults: GenerationDefaults,
        usesFixedCanvas: Boolean,
        runOnCpu: Boolean,
        isDit: Boolean,
        useImg2img: Boolean,
        allowedRemoteSizes: List<Resolution>? = null,
    ) {
        val resolved = resolveInitialGenerationParameters(
            prefs = prefs,
            defaults = defaults,
            usesFixedCanvas = usesFixedCanvas,
            runOnCpu = runOnCpu,
            isDit = isDit,
            useImg2img = useImg2img,
            allowedRemoteSizes = allowedRemoteSizes,
        )
        replacePrompt(resolved.state.prompt)
        replaceNegativePrompt(resolved.state.negativePrompt)
        stepsState.floatValue = resolved.state.steps
        cfgState.floatValue = resolved.state.cfg
        seedState.value = resolved.state.seed
        denoiseStrengthState.floatValue = resolved.state.denoiseStrength
        useOpenClState.value = resolved.state.useOpenCl
        batchCountsState.intValue = resolved.state.batchCounts
        schedulerState.value = resolved.state.scheduler
        aspectRatioState.value = resolved.state.aspectRatio
        widthState.intValue = resolved.state.width
        heightState.intValue = resolved.state.height
        if (resolved.shouldPersist) {
            saveAllFields()
        }
    }

    /** Applies the persisted UltraFix settings loaded for this model. */
    fun applyLoadedUltrafixPreferences(
        steps: Float,
        denoiseSteps: Int,
        qualityDenoise: Boolean,
    ) {
        ultrafixStepsState.floatValue = steps
        ultrafixDenoiseStepsState.intValue = clampUltrafixDenoiseSteps(steps, denoiseSteps)
        ultrafixQualityDenoiseState.value = qualityDenoise
    }

    fun onUltrafixStepsChange(value: Float) {
        ultrafixStepsState.floatValue = value
        val maxDenoise = minOf(
            GenerationDefaults.ULTRAFIX_DENOISE_STEPS_MAX,
            value.roundToInt(),
        )
        if (ultrafixDenoiseStepsState.intValue > maxDenoise) {
            ultrafixDenoiseStepsState.intValue = maxDenoise
        }
        saveUltrafixParams()
    }

    fun onUltrafixDenoiseStepsChange(value: Int) {
        ultrafixDenoiseStepsState.intValue = value
        saveUltrafixParams()
    }

    fun onUltrafixQualityDenoiseChange(enabled: Boolean) {
        ultrafixQualityDenoiseState.value = enabled
        saveUltrafixParams()
    }

    fun restoreUltrafixDefaults() {
        ultrafixStepsState.floatValue = GenerationDefaults.GLOBAL.ultrafixSteps
        ultrafixDenoiseStepsState.intValue = GenerationDefaults.GLOBAL.ultrafixDenoiseSteps
        ultrafixQualityDenoiseState.value = GenerationDefaults.GLOBAL.ultrafixQualityDenoise
        saveUltrafixParams()
    }

    /** Updates the live resolution and persists it immediately (not debounced). */
    fun applyResolution(width: Int, height: Int) {
        widthState.intValue = width
        heightState.intValue = height
        scope.launch(ioDispatcher) { persistResolution(width, height) }
    }
}
