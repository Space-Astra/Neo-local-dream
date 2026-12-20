package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.PromptFieldController
import kotlinx.coroutines.CoroutineScope

/**
 * Prompt tab of the run pager. Reads the live parameter/edit/result slices and
 * wires [RunBodyPromptPage] with the screen's existing actions: preset apply
 * toast, batch generation start (frozen canvas/CPU mode), stop/interrupt,
 * base-image clearing (native references vs. img2img scratch file), mask/draw
 * editors and reference removal. Rendering stays in [RunBodyPromptPage].
 */
@Composable
internal fun RunTailSectionsPromptPage(
    backendHost: String,
    isCheckingBackend: Boolean,
    isRunning: Boolean,
    serviceInProgress: Boolean,
    backendReady: Boolean,
    errorMessage: String?,
    useImg2img: Boolean,
    supportsReferenceEditing: Boolean,
    usesFixedCanvas: Boolean,
    runOnCpu: Boolean,
    tagAutocompleteAvailable: Boolean,
    presets: List<GenerationPresetEntity>,
    promptField: PromptFieldController,
    negativePromptField: PromptFieldController,
    mediaPickers: RunBodyMediaPickerActions,
    generationFlow: RunGenerationStateHolder,
    generationCoordinator: RunGenerationCoordinator,
    resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    editFlow: RunCleanupAndroidEditFlow,
    parameterState: GenerationParameterStateHolder,
    screenDialogs: RunScreenDialogsStateHolder,
    scope: CoroutineScope,
) {
    val context = LocalContext.current
    val msgPleaseCropFirst = stringResource(R.string.please_crop_first)
    val msgGenerationInterrupted = stringResource(R.string.generation_interrupted)

    val generationState = generationFlow.state
    val resultState = resultFlow.state
    val editState = editFlow.state

    val steps by parameterState.stepsState
    val cfg by parameterState.cfgState
    val seed by parameterState.seedState
    val denoiseStrength by parameterState.denoiseStrengthState
    val batchCounts by parameterState.batchCountsState
    val scheduler by parameterState.schedulerState
    val aspectRatio by parameterState.aspectRatioState
    val currentWidth by parameterState.widthState
    val currentHeight by parameterState.heightState

    RunBodyPromptPage(
        isCheckingBackend = isCheckingBackend,
        intermediateImageVisible = resultState.intermediateImage == null,
        useImg2img = useImg2img,
        supportsReferenceEditing = supportsReferenceEditing,
        showReferenceEditMenu = editState.showReferenceEditMenu,
        canAddReferences = editState.canAddReferences,
        promptField = promptField,
        negativePromptField = negativePromptField,
        tagAutocompleteAvailable = tagAutocompleteAvailable,
        presets = presets,
        isRunning = isRunning,
        isFixedCanvas = usesFixedCanvas,
        aspectRatio = aspectRatio,
        width = currentWidth,
        height = currentHeight,
        steps = steps,
        cfg = cfg,
        batchCounts = batchCounts,
        denoiseStrength = denoiseStrength,
        seed = seed,
        scheduler = scheduler,
        serviceInProgress = serviceInProgress,
        isUpscaling = resultState.isUpscaling,
        isUltrafixPreparing = resultState.isUltrafixPreparing,
        backendReady = backendReady,
        hasPendingImage = editState.hasSelectedImage,
        imageEncodeDone = editState.base64EncodeDone,
        errorMessage = errorMessage,
        progressState = generationState.toProgressUiState(batchCounts),
        intermediatePreview = resultState.intermediateImage,
        editState = editState,
        onOpenReferenceEditMenu = editFlow::openReferenceEditMenu,
        onDismissReferenceEditMenu = editFlow::dismissReferenceEditMenu,
        onSelectImageClick = mediaPickers::onSelectImageClick,
        onAddEditReferencesClick = mediaPickers::onAddEditReferencesClick,
        onOpenAdvancedSettings = screenDialogs::openAdvancedSettings,
        onApplyPreset = { preset ->
            parameterState.applyPreset(preset)
            Toast.makeText(
                context,
                context.getString(R.string.run_preset_applied, preset.name),
                Toast.LENGTH_SHORT,
            ).show()
        },
        onParameterChipClick = screenDialogs::onParameterChipClick,
        onGenerate = {
            generationCoordinator.startBatchGeneration(
                backendHost = backendHost,
                supportsReferenceEditing = supportsReferenceEditing,
                usesFixedCanvas = usesFixedCanvas,
                runOnCpu = runOnCpu,
            )
        },
        onDismissError = generationFlow::dismissError,
        onStop = {
            generationCoordinator.interruptGeneration(msgGenerationInterrupted)
        },
        onRemoveBaseImage = {
            if (supportsReferenceEditing) {
                editFlow.clearBaseImage()
            } else {
                runCleanupClearImg2imgState(
                    context = context,
                    scope = scope,
                    editFlow = editFlow,
                )
            }
        },
        onDrawClick = editFlow::openDrawEditor,
        onCreateMaskClick = {
            if (!editFlow.openInpaintEditor()) {
                Toast.makeText(
                    context,
                    msgPleaseCropFirst,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        },
        onEditMaskClick = {
            editFlow.openInpaintEditor(requireExistingMask = true)
        },
        onClearMask = editFlow::clearMask,
        onRemoveReference = editFlow::removeReferenceAt,
    )
}
