package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import io.github.xororz.localdream.data.GenerationDefaults
import io.github.xororz.localdream.data.GenerationPrefs
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.ImportedParams
import io.github.xororz.localdream.utils.ParamShareField
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private const val PARAM_SAVE_DELAY_MILLIS = 1000L
private const val ULTRAFIX_SAVE_DELAY_MILLIS = 500L

/**
 * Owns the prompt-page generation parameter domain and its persistence.
 *
 * The prompt text itself stays in the existing `PromptFieldController`
 * (undo/redo, autocomplete and caret state); this holder samples the latest
 * text through [promptText]/[negativePromptText] whenever it builds a snapshot
 * or persists, and writes prompt changes back through
 * [replacePrompt]/[replaceNegativePrompt]. The Compose controls themselves are
 * owned by [ParamStateControls], debounced persistence by
 * [ParamStateDebouncedPersister], and initial/reset resolution by
 * [resolveInitialGenerationParameters]/[buildResetDefaultsSnapshot]. Persistence
 * and coroutine plumbing are injected so the whole thing is JVM unit-testable.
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
    private val controls = ParamStateControls(
        initial = initial,
        initialUltrafix = initialUltrafix,
        replacePrompt = replacePrompt,
        replaceNegativePrompt = replaceNegativePrompt,
    )

    private val saveAllPersister = ParamStateDebouncedPersister<GenerationParameterState>(
        scope = scope,
        ioDispatcher = ioDispatcher,
        delayMillis = saveAllDelayMillis,
        sample = { state },
        persist = persistAllFields,
    )
    private val saveUltrafixPersister = ParamStateDebouncedPersister<UltrafixParameterState>(
        scope = scope,
        ioDispatcher = ioDispatcher,
        delayMillis = saveUltrafixDelayMillis,
        sample = { ultrafixState },
        persist = persistUltrafix,
    )

    // Exposed as Compose state so the screen can keep thin `by` delegates for
    // the many existing read sites; ownership stays in [ParamStateControls].
    val stepsState: MutableFloatState = controls.stepsState
    val cfgState: MutableFloatState = controls.cfgState
    val seedState: MutableState<String> = controls.seedState
    val denoiseStrengthState: MutableFloatState = controls.denoiseStrengthState
    val useOpenClState: MutableState<Boolean> = controls.useOpenClState
    val batchCountsState: MutableIntState = controls.batchCountsState
    val schedulerState: MutableState<String> = controls.schedulerState
    val aspectRatioState: MutableState<String> = controls.aspectRatioState
    val widthState: MutableIntState = controls.widthState
    val heightState: MutableIntState = controls.heightState
    val ultrafixStepsState: MutableFloatState = controls.ultrafixStepsState
    val ultrafixDenoiseStepsState: MutableIntState = controls.ultrafixDenoiseStepsState
    val ultrafixQualityDenoiseState: MutableState<Boolean> = controls.ultrafixQualityDenoiseState

    /** Current immutable snapshot, including the live prompt text. */
    val state: GenerationParameterState
        get() = controls.snapshot(promptText(), negativePromptText())

    /** Current immutable UltraFix snapshot. */
    val ultrafixState: UltrafixParameterState
        get() = controls.ultrafixSnapshot

    /** Schedules the debounced full parameter save; sampled when the delay fires. */
    fun saveAllFields() {
        saveAllPersister.schedule()
    }

    /** Schedules the debounced UltraFix settings save. */
    fun saveUltrafixParams() {
        saveUltrafixPersister.schedule()
    }

    /** Cancels a pending debounced full save (screen teardown mirrors the old cleanup). */
    fun cancelPendingSaveAll() {
        saveAllPersister.cancel()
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
        controls.applySquareSize(value)
        saveAllFields()
    }

    // DiT models take the requested size directly, so width and height are two
    // plain controls; aspectRatio is kept in step for the img2img crop and for
    // whatever reads it back from history.
    fun onDitWidthChange(value: Float) {
        controls.applyDitWidth(value)
        saveAllFields()
    }

    fun onDitHeightChange(value: Float) {
        controls.applyDitHeight(value)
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
        batchCountsState.intValue = normalizeBatchCounts(value)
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
        controls.applyPreset(buildPresetApplication(preset))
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
        controls.applyReproduceUpdate(update)
        if (update.needSaveUltrafixParams) {
            saveUltrafixParams()
        }
        saveAllFields()
        return update.aspectRatio != null
    }

    /** Applies the selected fields of shared clipboard parameters and persists. */
    fun applyImportedParams(imported: ImportedParams, selectedFields: Set<ParamShareField>) {
        controls.applyImportedUpdate(buildImportedParamsUpdate(imported, selectedFields))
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
        controls.applyResetDefaults(defaults)
        val snapshot = buildResetDefaultsSnapshot(
            defaults = defaults,
            usesFixedCanvas = usesFixedCanvas,
            runOnCpu = runOnCpu,
            isDit = isDit,
            useOpenCl = useOpenClState.value,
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
        controls.applyInitialState(resolved.state)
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
        controls.applyLoadedUltrafix(
            steps = steps,
            denoiseSteps = denoiseSteps,
            qualityDenoise = qualityDenoise,
        )
    }

    fun onUltrafixStepsChange(value: Float) {
        controls.updateUltrafixSteps(value)
        saveUltrafixParams()
    }

    fun onUltrafixDenoiseStepsChange(value: Int) {
        controls.updateUltrafixDenoiseSteps(value)
        saveUltrafixParams()
    }

    fun onUltrafixQualityDenoiseChange(enabled: Boolean) {
        controls.updateUltrafixQualityDenoise(enabled)
        saveUltrafixParams()
    }

    fun restoreUltrafixDefaults() {
        controls.restoreUltrafixDefaults()
        saveUltrafixParams()
    }

    /** Updates the live resolution and persists it immediately (not debounced). */
    fun applyResolution(width: Int, height: Int) {
        widthState.intValue = width
        heightState.intValue = height
        scope.launch(ioDispatcher) { persistResolution(width, height) }
    }
}
