package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.paging.compose.LazyPagingItems
import io.github.xororz.localdream.BuildConfig
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.ModelRunHistoryPage
import io.github.xororz.localdream.ui.screens.ModelRunResultPage
import io.github.xororz.localdream.ui.screens.PromptFieldController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Explicit-parameter host for the run screen's main surface: the top bar,
 * prompt/result/history pager and the crop/mask/draw editors layered above it.
 * [RunTailShellStateHolder] owns tab selection while the domain state remains
 * in the passed holders; the generation interrupt guard/dialog live here with
 * the stop action so `ModelRunScreen` is left as thin wiring.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RunTailScreenHost(
    shell: RunTailShellStateHolder,
    pagerState: PagerState,
    modelId: String,
    model: Model?,
    backendHost: String,
    isRemote: Boolean,
    isCheckingBackend: Boolean,
    isRunning: Boolean,
    serviceInProgress: Boolean,
    backendReady: Boolean,
    errorMessage: String?,
    useImg2img: Boolean,
    supportsReferenceEditing: Boolean,
    remoteHasUpscalers: Boolean,
    ultrafixReadiness: UltrafixReadiness,
    presets: List<GenerationPresetEntity>,
    promptField: PromptFieldController,
    negativePromptField: PromptFieldController,
    tagAutocompleteAvailable: Boolean,
    mediaPickers: RunBodyMediaPickerActions,
    generationFlow: RunGenerationStateHolder,
    generationCoordinator: RunGenerationCoordinator,
    resultFlow: RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>,
    resultSave: RunBodyResultSaveCoordinator,
    editFlow: RunCleanupAndroidEditFlow,
    parameterState: GenerationParameterStateHolder,
    screenDialogs: RunScreenDialogsStateHolder,
    historySession: HistorySessionStateHolder,
    historyManager: HistoryManager,
    historyFilter: HistoryFilter,
    pagedHistory: LazyPagingItems<HistoryItem>,
    historyTotalCount: Int,
    recentHistory: List<HistoryItem>,
    displayedFavorite: Boolean?,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val uiScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val interactionSource = remember { MutableInteractionSource() }

    val msgImageSaved = stringResource(R.string.image_saved)
    val msgPleaseCropFirst = stringResource(R.string.please_crop_first)
    val msgSaveFailed = stringResource(R.string.save_failed_detail)
    val msgUnknownError = stringResource(R.string.unknown_error)
    val msgGenerationInterrupted = stringResource(R.string.generation_interrupted)

    val generationState = generationFlow.state
    val resultState = resultFlow.state
    val editState = editFlow.state
    val historyState = historySession.state

    val steps by parameterState.stepsState
    val cfg by parameterState.cfgState
    val seed by parameterState.seedState
    val denoiseStrength by parameterState.denoiseStrengthState
    val batchCounts by parameterState.batchCountsState
    val scheduler by parameterState.schedulerState
    val aspectRatio by parameterState.aspectRatioState
    val currentWidth by parameterState.widthState
    val currentHeight by parameterState.heightState

    // The prompt fields live on page 0. When the user swipes to the result or
    // history page the suggestion popup is anchored absolutely and would linger,
    // so drop focus (which clears the suggestions) as soon as we leave page 0,
    // and keep the top-bar tab highlight in sync with the visible pager page.
    LaunchedEffect(pagerState.currentPage) {
        shell.onVisiblePageChanged(pagerState.currentPage)
        if (shouldClearPromptFocusOnPageChange(pagerState.currentPage)) {
            focusManager.clearFocus()
        }
    }

    // Only intercept back while a generation is running: back then offers to
    // interrupt the generation and stays on the screen (a second back exits).
    // In idle state the predictive back gesture can show NavHost's peek of
    // the previous destination.
    if (isRunning) {
        BackHandler { generationFlow.requestInterruptDialog() }
    }

    RunGenerationInterruptDialogHost(
        visible = generationState.isInterruptDialogVisible,
        onConfirm = {
            generationFlow.dismissInterruptDialog()
            generationCoordinator.interruptGeneration(msgGenerationInterrupted)
        },
        onDismiss = generationFlow::dismissInterruptDialog,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
            ) {
                focusManager.clearFocus()
            },
    ) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                LargeTopAppBar(
                    title = {
                        // Hide title when collapsed
                        if (shouldShowRunTailTitle(scrollBehavior.state.collapsedFraction)) {
                            Column {
                                Text(
                                    text = model?.name ?: "Running Model",
                                    fontWeight = FontWeight.Normal,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                )
                                Text(
                                    text = model?.description ?: "",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            if (isRunning) {
                                generationFlow.requestInterruptDialog()
                            } else {
                                onExit()
                            }
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    scrollBehavior = scrollBehavior,
                    actions = {
                        Row {
                            val tabs = listOf(
                                stringResource(R.string.prompt_tab),
                                stringResource(R.string.result_tab),
                                stringResource(R.string.history_tab),
                            )
                            tabs.forEachIndexed { index, label ->
                                val selected = shell.isTabSelected(index)
                                TextButton(
                                    onClick = {
                                        val targetPage = shell.requestTabSelection(index)
                                        if (targetPage != null) {
                                            uiScope.launch {
                                                focusManager.clearFocus()
                                                pagerState.animateScrollToPage(targetPage)
                                            }
                                        }
                                    },
                                    colors = ButtonDefaults.textButtonColors(
                                        contentColor = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    ),
                                ) {
                                    Text(label)
                                }
                            }
                        }
                    },
                )
            },
        ) { paddingValues ->
            if (
                shouldShowRunTailOfflineState(
                    hasModel = model != null,
                    isRemote = isRemote,
                    isCheckingBackend = isCheckingBackend,
                )
            ) {
                // Process recreation with the host unreachable (or the model
                // removed from it): the catalog re-fetch failed, so there is
                // no model to render. Show an explicit state instead of an
                // empty scaffold.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.remote_banner_offline),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (model != null) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(paddingValues)
                        // Mark the Scaffold insets (incl. the navigation bar) as
                        // consumed so the prompt page's imePadding only reserves the
                        // remaining IME height, instead of double-counting the nav
                        // bar and leaving a background strip above the keyboard.
                        .consumeWindowInsets(paddingValues),
                ) { page ->
                    when (page) {
                        0 -> RunBodyPromptPage(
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
                            isFixedCanvas = model?.usesFixedCanvas == true,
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
                                    usesFixedCanvas = model?.usesFixedCanvas == true,
                                    runOnCpu = model?.runOnCpu ?: false,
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
                                        scope = uiScope,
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

                        1 -> ModelRunResultPage(
                            currentBitmap = resultState.currentImage,
                            imageVersion = resultState.imageVersion,
                            generationParams = resultState.generationParams,
                            recentHistory = recentHistory,
                            showReportButton = BuildConfig.FLAVOR == "filter",
                            // Upscaling is only offered for the NPU runtime and resolutions <= 1024.
                            // A CPU diffusion backend never initializes the QNN
                            // runtime, so its /upscale cannot load the .bin
                            // upscaler; that holds for the host's backend too.
                            // Remote mode additionally needs an upscaler
                            // installed on the host.
                            showUpscaleButton = canOfferUpscaleAction(
                                runOnCpu = model.runOnCpu,
                                isRemote = isRemote,
                                remoteHasUpscalers = remoteHasUpscalers,
                                params = resultState.generationParams,
                            ),
                            upscaleEnabled = !isRunning && resultState.resultActionsIdle,
                            // Ultrafix takes over where upscaling stops: SDXL
                            // only (SD1.5 quality was not worth it), restricted
                            // to DMD2-class few-step checkpoints (detected via
                            // cfg = 1 - the inversion/injection recipe is tuned
                            // for that regime), image larger than the upscale
                            // ceiling, every UNet/VAE tile fitting inside the
                            // shorter edge, and a backend started with its VAE
                            // encoder (useImg2img).
                            showUltrafixButton = canOfferUltrafixAction(
                                useImg2img = useImg2img,
                                isSdxl = model.isSdxl,
                                cfg = cfg,
                                params = resultState.generationParams,
                                canvasWidth = currentWidth,
                                canvasHeight = currentHeight,
                            ),
                            ultrafixEnabled = !isRunning && resultState.resultActionsIdle,
                            // Explicit import card on the result tab: open the
                            // import flow when prerequisites hold, otherwise
                            // explain what is missing (and offer a one-tap CFG
                            // fix when that is the only blocker).
                            ultrafixImportEnabled = !isRunning && resultState.resultActionsIdle,
                            onImportUltrafixClick = {
                                resultFlow.onImportUltrafixClick(ultrafixReadiness)
                            },
                            isFavorite = if (resultState.currentDisplayedHistoryId != null) {
                                displayedFavorite
                            } else {
                                null
                            },
                            onFavoriteClick = {
                                val id = resultFlow.state.currentDisplayedHistoryId
                                val current = displayedFavorite
                                if (id != null && current != null) {
                                    uiScope.launch(Dispatchers.IO) {
                                        historyManager.setFavorite(id, !current)
                                    }
                                }
                            },
                            onReportClick = resultFlow::onReportClick,
                            onUpscaleClick = resultFlow::openUpscalerDialog,
                            onUltrafixClick = resultFlow::openUltrafixConfirmDialog,
                            onSaveClick = { bitmap ->
                                resultSave.saveWithToasts(bitmap, msgImageSaved)
                            },
                            onPreviewClick = resultFlow::onPreviewClick,
                            onShowParameters = resultFlow::onShowParametersClick,
                            onHistoryThumbClick = { item ->
                                uiScope.launch {
                                    val bitmap = withContext(Dispatchers.IO) {
                                        BitmapFactory.decodeFile(item.imageFile.absolutePath)
                                    }
                                    if (bitmap != null) {
                                        resultFlow.onHistoryResultShown(
                                            bitmap = bitmap,
                                            params = item.params,
                                            modelId = item.modelId,
                                            historyId = item.id,
                                        )
                                    }
                                }
                            },
                            onGoToGenerate = {
                                uiScope.launch {
                                    pagerState.animateScrollToPage(0)
                                }
                            },
                        )

                        2 -> ModelRunHistoryPage(
                            historyFilter = historyFilter,
                            currentModelId = modelId,
                            pagedItems = pagedHistory,
                            totalCount = historyTotalCount,
                            isSelectionMode = historyState.isSelectionMode,
                            selectedIds = historyState.selectedIds,
                            isBatchSaving = historyState.isBatchSaving,
                            onFilterChange = screenDialogs::updateHistoryFilter,
                            onShowFilterSheet = screenDialogs::openHistoryFilter,
                            onItemClick = historySession::onHistoryItemClick,
                            onItemLongClick = historySession::onHistoryItemLongClick,
                            onExitSelection = historySession::exitSelection,
                            onToggleSelectAll = {
                                // Select-all covers every match via an id query,
                                // not only the loaded pages.
                                historySession.toggleSelectAll(historyFilter, historyTotalCount)
                            },
                            onBatchSave = historySession::requestBatchSave,
                            onBatchDelete = historySession::requestBatchDelete,
                        )
                    }
                }
            }
        }
        RunPromptHostsCropEditor(
            visible = editState.showCropScreen,
            imageUri = editState.imageUriForCrop,
            usesFixedCanvas = model?.usesFixedCanvas == true,
            aspectRatio = aspectRatio,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            onCropComplete = { bitmap, rect ->
                handleRunCleanupCropComplete(
                    context = context,
                    scope = uiScope,
                    editFlow = editFlow,
                    bitmap = bitmap,
                    rect = rect,
                    usesFixedCanvas = model?.usesFixedCanvas == true,
                    aspectRatio = aspectRatio,
                    currentWidth = currentWidth,
                    currentHeight = currentHeight,
                    saveFailedMessage = msgSaveFailed,
                    unknownErrorMessage = msgUnknownError,
                )
            },
            onCancel = editFlow::cancelCrop,
        )
        RunPromptHostsMaskDrawingEditors(
            croppedBitmap = editState.croppedBitmap,
            maskBitmap = editState.maskBitmap,
            isInpaintMode = editState.isInpaintMode,
            savedPathHistory = editState.savedPathHistory,
            savedMaskInverted = editState.savedMaskInverted,
            showInpaintScreen = editState.showInpaintScreen,
            showDrawScreen = editState.showDrawScreen,
            onInpaintComplete = { maskBase64, maskBmp, pathHistory, maskInverted ->
                handleRunCleanupInpaintComplete(
                    context = context,
                    scope = uiScope,
                    editFlow = editFlow,
                    maskBase64 = maskBase64,
                    maskBmp = maskBmp,
                    pathHistory = pathHistory,
                    maskInverted = maskInverted,
                    currentWidth = currentWidth,
                    currentHeight = currentHeight,
                    saveFailedMessage = msgSaveFailed,
                    unknownErrorMessage = msgUnknownError,
                )
            },
            onInpaintCancel = editFlow::cancelInpaintEditor,
            onDrawingSaved = { sketchedBitmap, drawing ->
                saveRunCleanupDrawing(
                    context = context,
                    editFlow = editFlow,
                    sketchedBitmap = sketchedBitmap,
                    drawing = drawing,
                    currentWidth = currentWidth,
                    currentHeight = currentHeight,
                )
            },
            onDrawCancel = editFlow::cancelDrawEditor,
        )
    }
}
