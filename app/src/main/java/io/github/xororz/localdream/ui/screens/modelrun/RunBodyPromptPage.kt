package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.ControlledPromptTagTextField
import io.github.xororz.localdream.ui.screens.PathData
import io.github.xororz.localdream.ui.screens.PromptFieldController
import io.github.xororz.localdream.ui.theme.Motion
import kotlin.math.roundToInt

/**
 * Prompt tab body: prompt settings card (image-edit entry, advanced settings,
 * prompt/negative fields, presets, summary chips, generate button), error/
 * progress banners and the reference-image strip. Purely presentational: all
 * state comes from the caller's snapshots/controllers and every action is an
 * explicit callback so the screen keeps only thin wiring.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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
    val focusManager = LocalFocusManager.current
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
        ModelLoadingBanner(visible = isCheckingBackend)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.prompt_settings),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (useImg2img) {
                                // Native edit models take a base image and any number of
                                // references through one entry; a menu picks
                                // which one to add.
                                Box {
                                    TextButton(
                                        onClick = {
                                            if (supportsReferenceEditing) {
                                                onOpenReferenceEditMenu()
                                            } else {
                                                onSelectImageClick()
                                            }
                                        },
                                        contentPadding = PaddingValues(
                                            horizontal = 8.dp,
                                            vertical = 8.dp,
                                        ),
                                    ) {
                                        Text(
                                            if (supportsReferenceEditing) {
                                                stringResource(R.string.flux_edit)
                                            } else {
                                                "img2img"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.padding(end = 4.dp),
                                        )
                                        Icon(
                                            Icons.Default.Image,
                                            contentDescription = "select image",
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = showReferenceEditMenu,
                                        onDismissRequest = onDismissReferenceEditMenu,
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.flux_base_image)) },
                                            leadingIcon = {
                                                Icon(Icons.Default.Image, contentDescription = null)
                                            },
                                            onClick = {
                                                onDismissReferenceEditMenu()
                                                onSelectImageClick()
                                            },
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text(stringResource(R.string.flux_reference_images))
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Default.AddPhotoAlternate,
                                                    contentDescription = null,
                                                )
                                            },
                                            enabled = canAddReferences,
                                            onClick = {
                                                onDismissReferenceEditMenu()
                                                onAddEditReferencesClick()
                                            },
                                        )
                                    }
                                }
                            }
                            TextButton(
                                onClick = onOpenAdvancedSettings,
                                contentPadding = PaddingValues(
                                    horizontal = 8.dp,
                                    vertical = 8.dp,
                                ),
                            ) {
                                Text(
                                    stringResource(R.string.advanced_settings),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(end = 4.dp),
                                )
                                Icon(
                                    Icons.Default.Settings,
                                    contentDescription = stringResource(R.string.settings),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    ControlledPromptTagTextField(
                        controller = promptField,
                        autocompleteAvailable = tagAutocompleteAvailable,
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            PromptCountLabel(
                                label = stringResource(R.string.image_prompt),
                                count = promptField.tokenCount,
                                max = promptField.tokenMax,
                                showCount = promptField.text.isNotEmpty(),
                            )
                        },
                    )

                    ControlledPromptTagTextField(
                        controller = negativePromptField,
                        autocompleteAvailable = tagAutocompleteAvailable,
                        modifier = Modifier.fillMaxWidth(),
                        label = {
                            PromptCountLabel(
                                label = stringResource(R.string.negative_prompt),
                                count = negativePromptField.tokenCount,
                                max = negativePromptField.tokenMax,
                                showCount = negativePromptField.text.isNotEmpty(),
                            )
                        },
                    )

                    PromptPresetRow(
                        presets = presets,
                        enabled = !isRunning,
                        onApplyPreset = { preset -> onApplyPreset(preset) },
                    )

                    ParameterSummaryChips(
                        isFixedCanvas = isFixedCanvas,
                        aspectRatio = aspectRatio,
                        width = width,
                        height = height,
                        steps = steps.roundToInt(),
                        cfg = cfg,
                        batchCounts = batchCounts,
                        denoiseStrength = denoiseStrength,
                        useImg2img = useImg2img,
                        seed = seed,
                        scheduler = scheduler,
                        enabled = !isRunning,
                        onChipClick = onParameterChipClick,
                    )

                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            onGenerate()
                        },
                        enabled = canStartGeneration(
                            serviceProgress = serviceInProgress,
                            isRunning = isRunning,
                            isUpscaling = isUpscaling,
                            isUltrafixPreparing = isUltrafixPreparing,
                            backendReady = backendReady,
                            isCheckingBackend = isCheckingBackend,
                            hasPendingImage = hasPendingImage,
                            imageEncodeDone = imageEncodeDone,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                    ) {
                        AnimatedContent(
                            targetState = serviceInProgress || isUpscaling,
                            transitionSpec = {
                                (
                                    fadeIn(animationSpec = tween(Motion.DurationShort)) + scaleIn(
                                        initialScale = 0.8f,
                                        animationSpec = tween(Motion.DurationShort),
                                    )
                                    )
                                    .togetherWith(
                                        fadeOut(animationSpec = tween(Motion.DurationShort)) + scaleOut(
                                            targetScale = 0.8f,
                                            animationSpec = tween(Motion.DurationShort),
                                        ),
                                    )
                            },
                            label = "GenerateButtonContent",
                        ) { isLoading ->
                            if (isLoading) {
                                LoadingIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Text(stringResource(R.string.generate_image))
                            }
                        }
                    }
                }
            }
        }
        GenerationErrorBanner(
            message = errorMessage,
            onDismiss = onDismissError,
        )
        GenerationProgressCard(
            state = progressState,
            intermediatePreview = intermediatePreview,
            onStop = onStop,
        )
        PromptReferenceStrip(
            visible = editState.isReferenceStripVisible,
            selectedImageUri = editState.selectedImageUri,
            croppedBitmap = editState.croppedBitmap,
            maskBitmap = editState.maskBitmap,
            isInpaintMode = editState.isInpaintMode,
            supportsReferenceEditing = supportsReferenceEditing,
            isRunning = isRunning,
            references = editState.references,
            referencesLoading = editState.referencesLoading,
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

@Composable
private fun PromptCountLabel(label: String, count: Int, max: Int, showCount: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label)
        if (showCount) {
            Spacer(Modifier.width(6.dp))
            Text(if (max == 0) "$count/∞" else "$count/$max")
        }
    }
}
