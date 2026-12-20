package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.ui.screens.PromptFieldController
import io.github.xororz.localdream.ui.screens.defaultGenerationSize
import io.github.xororz.localdream.ui.screens.rememberPromptFieldController
import io.github.xororz.localdream.utils.ParamShareField
import kotlinx.coroutines.CoroutineScope

private const val RUN_CORE_TAG_SUGGESTION_COUNT = 128

/**
 * Core input slice of the run screen: prompt/tag-autocomplete controllers,
 * generation parameters, embedding suggestions and parameter share/import.
 * The existing holders stay authoritative for their domains; this coordinator
 * exposes the small cross-domain actions that used to be local closures in the
 * screen (prompt persistence binding, reproduce writeback with img2img
 * invalidation, live share construction from current controls).
 */
@Stable
internal class RunCoreInputs(
    val promptBody: RunBodyPromptStateHolder,
    val promptField: PromptFieldController,
    val negativePromptField: PromptFieldController,
    val parameters: GenerationParameterStateHolder,
    val shareParams: ShareParamsStateHolder,
    val tagAutocompleteRepository: TagAutocompleteRepository,
    val tagAutocompleteAvailable: Boolean,
    val useImg2img: Boolean,
    val shareUseBase64: Boolean,
    val shareClearClipboardOnImport: Boolean,
) {
    /** Both prompt fields persist through the parameter holder on each text commit. */
    fun bindPromptCommitPersistence() {
        promptField.onTextCommitted = parameters::saveAllFields
        negativePromptField.onTextCommitted = parameters::saveAllFields
    }

    /**
     * Applies selected recorded parameters and clears the img2img base image
     * only when the live aspect ratio actually changed.
     */
    fun applyReproducedParams(
        params: GenerationParameters,
        selectedFields: Set<ParamShareField>,
        isFixedCanvas: Boolean,
        clearImg2imgState: () -> Unit,
    ) {
        val aspectRatioChanged = parameters.applyReproducedParams(
            params = params,
            selectedFields = selectedFields,
            isFixedCanvas = isFixedCanvas,
            useImg2img = useImg2img,
        )
        if (aspectRatioChanged) {
            clearImg2imgState()
        }
    }

    /**
     * Opens parameter sharing with a snapshot of the live prompt-page controls.
     * The generation mode follows the same native-edit > inpaint > img2img >
     * txt2img precedence used by recorded results.
     */
    fun openLiveShare(
        modelId: String,
        supportsReferenceEditing: Boolean,
        hasBaseImage: Boolean,
        hasEditReferences: Boolean,
        isInpaintMode: Boolean,
        runOnCpu: Boolean,
    ) {
        val live = parameters.state
        shareParams.openLiveShare(
            modelId = modelId,
            mode = resolveLiveShareMode(
                supportsReferenceEditing = supportsReferenceEditing,
                hasBaseImage = hasBaseImage,
                hasEditReferences = hasEditReferences,
                isInpaintMode = isInpaintMode,
            ),
            steps = live.steps.toInt(),
            cfg = live.cfg,
            seedText = live.seed,
            prompt = promptField.text,
            negativePrompt = negativePromptField.text,
            width = live.width,
            height = live.height,
            runOnCpu = runOnCpu,
            denoiseStrength = live.denoiseStrength,
            useOpenCL = live.useOpenCl,
            scheduler = live.scheduler,
        )
    }
}

/**
 * Creates the run screen's core input holders with explicit model/preference
 * inputs. Snapshot preferences are read once per screen entry like before;
 * share preferences keep observing so the state holder can mirror changes.
 */
@Composable
internal fun rememberRunCoreInputs(
    modelId: String,
    scope: CoroutineScope,
    generationPreferences: GenerationPreferences,
    isRemote: Boolean,
    remoteUseImg2img: Boolean,
    usesFixedCanvas: Boolean,
    runOnCpu: Boolean,
    isDit: Boolean,
): RunCoreInputs {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    }
    // Both settings can only change on the model list screen, so a snapshot
    // taken once per screen entry is enough; re-reading on every recomposition
    // would hit SharedPreferences in the hottest path of this composable.
    // In remote mode the img2img capability is the host's, not this device's.
    val localUseImg2img = remember { preferences.getBoolean("use_img2img", true) }
    val useImg2img = if (isRemote) remoteUseImg2img else localUseImg2img
    val enableTagAutocomplete = remember {
        preferences.getBoolean("enable_tag_autocomplete", true)
    }
    val tagAutocompleteRepository = remember {
        TagAutocompleteRepository.getInstance(context)
    }
    val tagDictState by tagAutocompleteRepository.state.collectAsState()
    val tagAutocompleteAvailable = enableTagAutocomplete && tagDictState.mainImported

    // Imported textual-inversion embeddings (filename stems) and their
    // suggestion ranking live in the prompt state holder; refreshed by the
    // core effects host whenever either prompt field gains focus.
    val promptBody = remember {
        RunBodyPromptStateHolder(
            loadEmbeddingNames = { loadRunBodyEmbeddingNames(context) },
        )
    }
    val promptField = rememberPromptFieldController(
        repository = tagAutocompleteRepository,
        suggestionCount = RUN_CORE_TAG_SUGGESTION_COUNT,
        embeddingSuggestionsFor = { promptBody.embeddingSuggestionsFor(it) },
    )
    val negativePromptField = rememberPromptFieldController(
        repository = tagAutocompleteRepository,
        suggestionCount = RUN_CORE_TAG_SUGGESTION_COUNT,
        embeddingSuggestionsFor = { promptBody.embeddingSuggestionsFor(it) },
    )
    promptField.autocompleteAvailable = tagAutocompleteAvailable
    negativePromptField.autocompleteAvailable = tagAutocompleteAvailable

    // Prompt-page generation parameters belong to this holder. Persistence
    // and the live prompt-field bridge are injected here; every write that
    // needs normalization or persistence goes through the holder's methods.
    val parameters = remember(modelId) {
        val initialSize = defaultGenerationSize(
            usesFixedCanvas,
            runOnCpu,
            isDit,
        )
        GenerationParameterStateHolder(
            scope = scope,
            persistAllFields = { snapshot ->
                generationPreferences.saveAllFields(
                    modelId = modelId,
                    prompt = snapshot.prompt,
                    negativePrompt = snapshot.negativePrompt,
                    steps = snapshot.steps,
                    cfg = snapshot.cfg,
                    seed = snapshot.seed,
                    width = snapshot.width,
                    height = snapshot.height,
                    denoiseStrength = snapshot.denoiseStrength,
                    useOpenCL = snapshot.useOpenCl,
                    batchCounts = snapshot.batchCounts,
                    scheduler = snapshot.scheduler,
                    aspectRatio = snapshot.aspectRatio,
                )
            },
            initial = GenerationParameterState(
                width = initialSize,
                height = initialSize,
            ),
            promptText = { promptField.text },
            negativePromptText = { negativePromptField.text },
            replacePrompt = { promptField.replaceText(it) },
            replaceNegativePrompt = { negativePromptField.replaceText(it) },
            persistUltrafix = { ultrafix ->
                generationPreferences.saveUltrafixParams(
                    modelId,
                    ultrafix.steps,
                    ultrafix.denoiseSteps,
                    ultrafix.qualityDenoise,
                )
            },
            persistResolution = { width, height ->
                generationPreferences.saveResolution(modelId, width, height)
            },
        )
    }

    // Share/import preference flows feed the holder created below.
    val shareUseBase64 by remember(generationPreferences) {
        generationPreferences.observeShareUseBase64()
    }.collectAsState(initial = true)
    val shareClearClipboardOnImport by remember(generationPreferences) {
        generationPreferences.observeShareClearClipboardOnImport()
    }.collectAsState(initial = true)

    val shareParams = remember(modelId) {
        ShareParamsStateHolder(
            scope = scope,
            persistUseBase64 = { value -> generationPreferences.setShareUseBase64(value) },
            persistClearClipboardOnImport = { value ->
                generationPreferences.setShareClearClipboardOnImport(value)
            },
            readClipboardText = { readClipboardText(context) },
            clearClipboardAction = { clearPrimaryClipboard(context) },
            applyImportedParams = { imported, selectedFields ->
                parameters.applyImportedParams(imported, selectedFields)
            },
            useBase64Initial = shareUseBase64,
            clearClipboardOnImportInitial = shareClearClipboardOnImport,
        )
    }

    val inputs = RunCoreInputs(
        promptBody = promptBody,
        promptField = promptField,
        negativePromptField = negativePromptField,
        parameters = parameters,
        shareParams = shareParams,
        tagAutocompleteRepository = tagAutocompleteRepository,
        tagAutocompleteAvailable = tagAutocompleteAvailable,
        useImg2img = useImg2img,
        shareUseBase64 = shareUseBase64,
        shareClearClipboardOnImport = shareClearClipboardOnImport,
    )
    inputs.bindPromptCommitPersistence()
    return inputs
}
