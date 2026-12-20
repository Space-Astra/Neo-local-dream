package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.PromptFieldController

/**
 * Prompt settings card: header entries, positive/negative prompts, presets,
 * parameter summary and the Generate button. Collapses away once an
 * intermediate image takes over the prompt tab.
 */
@Composable
internal fun RunBodyPromptSectionsSettingsCard(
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
    isCheckingBackend: Boolean,
    hasPendingImage: Boolean,
    imageEncodeDone: Boolean,
    onOpenReferenceEditMenu: () -> Unit,
    onDismissReferenceEditMenu: () -> Unit,
    onSelectImageClick: () -> Unit,
    onAddEditReferencesClick: () -> Unit,
    onOpenAdvancedSettings: () -> Unit,
    onApplyPreset: (GenerationPresetEntity) -> Unit,
    onParameterChipClick: (QuickParameterField) -> Unit,
    onGenerate: () -> Unit,
) {
    AnimatedVisibility(
        visible = intermediateImageVisible,
        enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
        exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top),
    ) {
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                RunBodyPromptSectionsHeader(
                    useImg2img = useImg2img,
                    supportsReferenceEditing = supportsReferenceEditing,
                    showReferenceEditMenu = showReferenceEditMenu,
                    canAddReferences = canAddReferences,
                    onOpenReferenceEditMenu = onOpenReferenceEditMenu,
                    onDismissReferenceEditMenu = onDismissReferenceEditMenu,
                    onSelectImageClick = onSelectImageClick,
                    onAddEditReferencesClick = onAddEditReferencesClick,
                    onOpenAdvancedSettings = onOpenAdvancedSettings,
                )

                RunBodyPromptSectionsPromptFields(
                    promptField = promptField,
                    negativePromptField = negativePromptField,
                    tagAutocompleteAvailable = tagAutocompleteAvailable,
                )

                RunBodyPromptSectionsPresetRow(
                    presets = presets,
                    enabled = !isRunning,
                    onApplyPreset = onApplyPreset,
                )

                RunBodyPromptSectionsParameterSummary(
                    isFixedCanvas = isFixedCanvas,
                    aspectRatio = aspectRatio,
                    width = width,
                    height = height,
                    steps = steps,
                    cfg = cfg,
                    batchCounts = batchCounts,
                    denoiseStrength = denoiseStrength,
                    useImg2img = useImg2img,
                    seed = seed,
                    scheduler = scheduler,
                    enabled = !isRunning,
                    onParameterChipClick = onParameterChipClick,
                )

                RunBodyPromptSectionsGenerateButton(
                    serviceInProgress = serviceInProgress,
                    isRunning = isRunning,
                    isUpscaling = isUpscaling,
                    isUltrafixPreparing = isUltrafixPreparing,
                    backendReady = backendReady,
                    isCheckingBackend = isCheckingBackend,
                    hasPendingImage = hasPendingImage,
                    imageEncodeDone = imageEncodeDone,
                    onGenerate = onGenerate,
                )
            }
        }
    }
}
