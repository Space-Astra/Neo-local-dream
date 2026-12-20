package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.PathData
import io.github.xororz.localdream.ui.screens.PromptFieldController

/**
 * Prompt tab body: prompt settings card (image-edit entry, advanced settings,
 * prompt/negative fields, presets, summary chips, generate button), error/
 * progress banners and the reference-image strip. Purely presentational: all
 * state comes from the caller's snapshots/controllers and every action is an
 * explicit callback so the screen keeps only thin wiring.
 */
@Composable
internal fun RunBodyPromptPage(
    isCheckingBackend: Boolean,
    intermediateImageVisible: Boolean,
    useImg2img: Boolean,
    supportsReferenceEditing: Boolean,
    showReferenceEditMenu: Boolean,
    canAddReferences: Boolean,
    promptField: PromptFieldController,
    negativePromptField: PromptFieldController,
    tagAutocompleteAvailable: Boolean,
    presets: List<GenerationPresetEntity>,
    isRunning: Boolean,
    isFixedCanvas: Boolean,
    aspectRatio: String,
    width: Int,
    height: Int,
    steps: Float,
    cfg: Float,
    batchCounts: Int,
    denoiseStrength: Float,
    seed: String,
    scheduler: String,
    serviceInProgress: Boolean,
    isUpscaling: Boolean,
    isUltrafixPreparing: Boolean,
    backendReady: Boolean,
    hasPendingImage: Boolean,
    imageEncodeDone: Boolean,
    errorMessage: String?,
    progressState: GenerationProgressUiState,
    intermediatePreview: Bitmap?,
    editState: RunCleanupImageEditState<Bitmap, Uri, AndroidRect, EditReferenceSelection, PathData>,
    onOpenReferenceEditMenu: () -> Unit,
    onDismissReferenceEditMenu: () -> Unit,
    onSelectImageClick: () -> Unit,
    onAddEditReferencesClick: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onApplyPreset: (GenerationPresetEntity) -> Unit,
    onParameterChipClick: (QuickParameterField) -> Unit,
    onGenerate: () -> Unit,
    onDismissError: () -> Unit,
    onStop: () -> Unit,
    onRemoveBaseImage: () -> Unit,
    onDrawClick: () -> Unit,
    onCreateMaskClick: () -> Unit,
    onEditMaskClick: () -> Unit,
    onClearMask: () -> Unit,
    onRemoveReference: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            // Reserve the IME area so the scroll viewport ends above the
            // keyboard; the focused prompt field is then scrolled above the IME
            // (which also keeps its window position accurate for the popup).
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        RunBodyPromptSectionsLoadingBanner(visible = isCheckingBackend)
        RunBodyPromptSectionsSettingsCard(
            intermediateImageVisible = intermediateImageVisible,
            useImg2img = useImg2img,
            supportsReferenceEditing = supportsReferenceEditing,
            showReferenceEditMenu = showReferenceEditMenu,
            canAddReferences = canAddReferences,
            promptField = promptField,
            negativePromptField = negativePromptField,
            tagAutocompleteAvailable = tagAutocompleteAvailable,
            presets = presets,
            isRunning = isRunning,
            isFixedCanvas = isFixedCanvas,
            aspectRatio = aspectRatio,
            width = width,
            height = height,
            steps = steps,
            cfg = cfg,
            batchCounts = batchCounts,
            denoiseStrength = denoiseStrength,
            seed = seed,
            scheduler = scheduler,
            serviceInProgress = serviceInProgress,
            isUpscaling = isUpscaling,
            isUltrafixPreparing = isUltrafixPreparing,
            backendReady = backendReady,
            isCheckingBackend = isCheckingBackend,
            hasPendingImage = hasPendingImage,
            imageEncodeDone = imageEncodeDone,
            onOpenReferenceEditMenu = onOpenReferenceEditMenu,
            onDismissReferenceEditMenu = onDismissReferenceEditMenu,
            onSelectImageClick = onSelectImageClick,
            onAddEditReferencesClick = onAddEditReferencesClick,
            onOpenAdvancedSettings = onOpenAdvancedSettings,
            onApplyPreset = onApplyPreset,
            onParameterChipClick = onParameterChipClick,
            onGenerate = onGenerate,
        )
        RunBodyPromptSectionsErrorBanner(
            message = errorMessage,
            onDismiss = onDismissError,
        )
        RunBodyPromptSectionsProgressCard(
            state = progressState,
            intermediatePreview = intermediatePreview,
            onStop = onStop,
        )
        RunBodyPromptSectionsReferenceStrip(
            editState = editState,
            supportsReferenceEditing = supportsReferenceEditing,
            isRunning = isRunning,
            onRemoveBaseImage = onRemoveBaseImage,
            onDrawClick = onDrawClick,
            onCreateMaskClick = onCreateMaskClick,
            onEditMaskClick = onEditMaskClick,
            onClearMask = onClearMask,
            onRemoveReference = onRemoveReference,
            onAddReferencesClick = onAddEditReferencesClick,
        )
    }
}
