package io.github.xororz.localdream.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.PresetRepository
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.navigation.popBackStackIfResumed
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState
import io.github.xororz.localdream.ui.components.BlockingProgressOverlay
import io.github.xororz.localdream.ui.screens.modelrun.EditReferenceSelection
import io.github.xororz.localdream.ui.screens.modelrun.GalleryRunAction
import io.github.xororz.localdream.ui.screens.modelrun.HistorySessionStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.HistorySessionStore
import io.github.xororz.localdream.ui.screens.modelrun.RunBodyResultSaveCoordinator
import io.github.xororz.localdream.ui.screens.modelrun.RunCleanupImageEditStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.RunCoreEffectsHost
import io.github.xororz.localdream.ui.screens.modelrun.RunFlowResultOverlays
import io.github.xororz.localdream.ui.screens.modelrun.RunFlowResultStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.RunFlowUltrafixDialogs
import io.github.xororz.localdream.ui.screens.modelrun.RunGenerationCoordinator
import io.github.xororz.localdream.ui.screens.modelrun.RunGenerationEffectsHost
import io.github.xororz.localdream.ui.screens.modelrun.RunGenerationStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.RunScreenDialogsStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.RunScreenHistoryDialogsHost
import io.github.xororz.localdream.ui.screens.modelrun.RunScreenParameterDialogsHost
import io.github.xororz.localdream.ui.screens.modelrun.RunTailScreenHost
import io.github.xororz.localdream.ui.screens.modelrun.RunTailShellStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.addRunCleanupEditReferences
import io.github.xororz.localdream.ui.screens.modelrun.evaluateUltrafixReadiness
import io.github.xororz.localdream.ui.screens.modelrun.fitsUltrafixWindow
import io.github.xororz.localdream.ui.screens.modelrun.initialGenerationTemplate
import io.github.xororz.localdream.ui.screens.modelrun.launchRunFlowUpscale
import io.github.xororz.localdream.ui.screens.modelrun.rememberRunBodyMediaPickers
import io.github.xororz.localdream.ui.screens.modelrun.rememberRunCoreInputs
import io.github.xororz.localdream.ui.screens.modelrun.runCleanupClearImg2imgState
import io.github.xororz.localdream.ui.screens.modelrun.sendRunCleanupBitmapToImg2img
import io.github.xororz.localdream.ui.screens.modelrun.ultrafixTileSize
import io.github.xororz.localdream.utils.ParamShareField
import io.github.xororz.localdream.utils.saveImageFromFile
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@SuppressLint("DefaultLocale")
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ModelRunScreen(
    modelId: String,
    navController: NavController,
    modifier: Modifier = Modifier,
    isRemote: Boolean = false,
    initialAction: String = GalleryRunAction.NONE.wire,
    initialHistoryId: Long = -1L,
) {
    val serviceState by BackgroundGenerationService.generationState.collectAsState()
    val backendState by BackendService.backendState.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val generationPreferences = remember { GenerationPreferences(context) }
    val coroutineScope = rememberCoroutineScope()
    val modelRepository = remember { ModelRepository.getInstance(context) }
    val remoteRepository = remember { RemoteRepository.getInstance(context) }
    // Control client for the host device; null in local mode. The generation
    // host feeds every backend HTTP call (generate/tokenize/health).
    val remoteClient = remember(remoteRepository.connection) {
        if (isRemote) remoteRepository.client() else null
    }
    val backendHost = remoteClient?.generationHost
        ?: BackgroundGenerationService.LOCAL_BACKEND_HOST

    // String resources hoisted to composable scope (lint: LocalContextGetResourceValueCall).
    val msgMediaPermissionHint = stringResource(R.string.media_permission_hint)
    val msgBackendFailed = stringResource(R.string.backend_failed)
    val msgImportNoParams = stringResource(R.string.import_no_params)
    val msgUpscaleFailed = stringResource(R.string.upscale_failed)
    val msgUltrafixFailed = stringResource(R.string.ultrafix_failed)
    val msgUnknownError = stringResource(R.string.unknown_error)
    val msgSaveFailed = stringResource(R.string.save_failed_detail)
    val msgImg2imgFailed = stringResource(R.string.img2img_failed_detail)
    val msgReportSuccess = stringResource(R.string.report_success)
    val msgReportFailed = stringResource(R.string.report_failed)
    val msgNoImageAvailable = stringResource(R.string.no_image_available)
    val msgRemoteSelectFailed = stringResource(R.string.remote_select_failed)
    // Reaches the screen with the repository already loaded on the normal
    // navigation path; resolves asynchronously after process recreation.
    val model = if (isRemote) {
        remember(remoteRepository.models) { remoteRepository.models.find { it.id == modelId } }
    } else {
        remember(modelRepository.models) { modelRepository.models.find { it.id == modelId } }
    }
    val supportsReferenceEditing = model?.ditKind == "klein" ||
        model?.ditKind == "qwen21"
    val historyManager = remember { HistoryManager(context) }
    val historySession = remember(historyManager, context, scope) {
        HistorySessionStateHolder(
            scope = scope,
            store = HistoryManagerSessionStore(historyManager) { item ->
                var success = false
                saveImageFromFile(
                    context = context,
                    sourceFile = item.imageFile,
                    onSuccess = { success = true },
                    onError = { },
                )
                success
            },
        )
    }
    val historyState = historySession.state

    // Result/output state and result-action dialogs live in the holder; the
    // snapshot below is read-only Compose state for the screen body.
    val resultFlow = remember(modelId) {
        RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>(modelId)
    }
    val resultState = resultFlow.state
    val resultSave = remember(resultFlow) {
        RunBodyResultSaveCoordinator(
            context = context,
            scope = coroutineScope,
            resultFlow = resultFlow,
        )
    }

    // Generation execution state (progress, backend readiness, batch position,
    // returned seed, recorded template) lives in its holder; the aliases below
    // are read-only Compose snapshots and every write goes through the flow.
    val generationFlow = remember(modelId) {
        RunGenerationStateHolder(
            initialTemplate = initialGenerationTemplate(
                usesFixedCanvas = model?.usesFixedCanvas == true,
                runOnCpu = model?.runOnCpu == true,
                isDit = model?.isDit == true,
            ),
        )
    }
    val generationState = generationFlow.state
    val isRunning = generationState.isRunning
    val errorMessage = generationState.errorMessage
    val isCheckingBackend = generationState.isCheckingBackend
    val backendReady = generationState.backendReady
    val returnedSeed = generationState.returnedSeed
    val backendRestartTrigger = generationState.backendRestartTrigger
    val hasInitialized = generationState.hasInitialized

    // Dialog/panel visibility and history-filter state live in the holder.
    val screenDialogs = remember(modelId) { RunScreenDialogsStateHolder(modelId) }
    val dialogsState = screenDialogs.state
    val historyFilter = dialogsState.historyFilter

    // History state
    val pagedHistory = remember(historyFilter) { historyManager.pager(historyFilter) }
        .collectAsLazyPagingItems()
    val historyTotalCount by remember(historyFilter) { historyManager.observeCount(historyFilter) }
        .collectAsState(initial = 0)
    // Bounded newest-first feed for the result-page thumbnail strip and the
    // seed-on-open effect; avoids materializing the full history.
    val recentHistory by remember(historyFilter) { historyManager.observeRecent(historyFilter, 20) }
        .collectAsState(initial = emptyList())
    val knownModelIds by remember { historyManager.observeKnownModelIds() }
        .collectAsState(initial = emptyList())
    val knownSchedulers by remember { historyManager.observeKnownSchedulers() }
        .collectAsState(initial = emptyList())
    val knownSizes by remember { historyManager.observeKnownSizes() }
        .collectAsState(initial = emptyList())
    // Prompt image-edit slice: crop, inpaint mask, drawing overlay, native-edit
    // references and their editor flags live in the holder; `editState` is the
    // read-only Compose snapshot and every write goes through editFlow.
    val editFlow = remember(modelId) {
        RunCleanupImageEditStateHolder<Bitmap, Uri, AndroidRect, EditReferenceSelection, PathData>(
            referenceUri = { it.uri },
        )
    }
    val editState = editFlow.state

    val presetRepository = remember { PresetRepository(context) }
    val presets by remember { presetRepository.observePresets() }
        .collectAsState(initial = emptyList())

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    val shellState = remember { RunTailShellStateHolder() }
    // Core inputs (tag/prompt controllers, parameters, share/import and their
    // cross-domain actions) live in the core coordinator; the aliases below
    // keep the existing host wiring and parameter read sites thin.
    val core = rememberRunCoreInputs(
        modelId = modelId,
        scope = scope,
        generationPreferences = generationPreferences,
        isRemote = isRemote,
        remoteUseImg2img = remoteRepository.useImg2img,
        usesFixedCanvas = model?.usesFixedCanvas == true,
        runOnCpu = model?.runOnCpu == true,
        isDit = model?.isDit == true,
    )
    val promptField = core.promptField
    val negativePromptField = core.negativePromptField
    val parameterState = core.parameters
    val shareParamsHolder = core.shareParams
    val useImg2img = core.useImg2img
    val tagAutocompleteAvailable = core.tagAutocompleteAvailable

    val cfg by parameterState.cfgState
    val aspectRatio by parameterState.aspectRatioState
    val currentWidth by parameterState.widthState
    val currentHeight by parameterState.heightState
    val ultrafixSteps by parameterState.ultrafixStepsState
    val ultrafixDenoiseSteps by parameterState.ultrafixDenoiseStepsState
    val ultrafixQualityDenoise by parameterState.ultrafixQualityDenoiseState

    // Generation execution coordinator: owns service intents, health polling,
    // batch/UltraFix jobs and teardown; the holder owns the observable state.
    val generationCoordinator = remember(modelId) {
        RunGenerationCoordinator(
            context = context,
            scope = scope,
            isRemote = isRemote,
            modelId = modelId,
            generation = generationFlow,
            resultFlow = resultFlow,
            editFlow = editFlow,
            parameters = parameterState,
            promptField = promptField,
            negativePromptField = negativePromptField,
            historyManager = historyManager,
            pagerState = pagerState,
            remoteRepository = remoteRepository,
        )
    }

    // History-item ids whose bitmaps may be stitched back into the inpaint source
    // (the just-completed inpaint generation plus its upscaled copies), the
    // inpaint snapshot and all result-action dialog flags live in resultFlow.
    // Favorite flag of the image currently on the result page, looked up by id
    // so it stays correct even when the row isn't in a loaded history page.
    val displayedFavorite by remember(resultState.currentDisplayedHistoryId) {
        resultState.currentDisplayedHistoryId
            ?.let { historyManager.observeFavorite(it) }
            ?: flowOf(null)
    }.collectAsState(initial = null)

    val upscalerRepository = remember { UpscalerRepository.getInstance(context) }
    val upscalerPreferences =
        remember { context.getSharedPreferences("upscaler_prefs", Context.MODE_PRIVATE) }

    val ultrafixReadiness = remember(model?.isSdxl, useImg2img, cfg) {
        evaluateUltrafixReadiness(
            isSdxl = model?.isSdxl == true,
            useImg2img = useImg2img,
            cfg = cfg,
        )
    }

    fun clearImg2imgState() {
        runCleanupClearImg2imgState(context = context, scope = scope, editFlow = editFlow)
    }

    /**
     * Applies the selected fields of recorded [params] to the live controls.
     * Shared by the in-run reproduce dialog and the global-gallery handoff.
     * UltraFix results route steps/denoise into the separate UltraFix state
     * (their denoise is stored as a strength but edited as a step count).
     */
    fun applyReproducedParams(params: GenerationParameters, selectedFields: Set<ParamShareField>) {
        core.applyReproducedParams(
            params = params,
            selectedFields = selectedFields,
            isFixedCanvas = model?.usesFixedCanvas == true,
            clearImg2imgState = { clearImg2imgState() },
        )
    }

    fun sendBitmapToImg2img(bitmap: Bitmap) {
        sendRunCleanupBitmapToImg2img(
            context = context,
            scope = scope,
            editFlow = editFlow,
            pagerState = pagerState,
            bitmap = bitmap,
            usesFixedCanvas = model?.usesFixedCanvas == true,
            aspectRatio = aspectRatio,
            currentWidth = currentWidth,
            currentHeight = currentHeight,
            img2imgFailedMessage = msgImg2imgFailed,
            unknownErrorMessage = msgUnknownError,
        )
    }

    // Runs tiled img2img ("ultrafix") over the currently displayed (upscaled)
    // bitmap at its full resolution, using the prompt-page parameters. The
    // base image goes through its own file so a pending img2img selection in
    // tmp.txt is left untouched.
    fun startUltrafix() {
        generationCoordinator.startUltrafix(
            backendHost = backendHost,
            failureMessage = msgUltrafixFailed,
        )
    }

    // A DiT base image is cropped to the exact output size, so any size change
    // (sliders, imported params, restored preferences) invalidates it and its
    // mask; the user has to crop again. References have no size tie and stay.
    LaunchedEffect(currentWidth, currentHeight) {
        val base = editState.croppedBitmap
        editFlow.clearBaseImageIfCanvasChanged(
            isDit = model?.isDit == true,
            baseWidth = base?.width,
            baseHeight = base?.height,
            canvasWidth = currentWidth,
            canvasHeight = currentHeight,
        )
    }

    // Base-image picker routes through the crop editor; edit references append
    // to the current reference set (no count limit: each reference lengthens
    // the DiT sequence, and how many fit is left to the user).
    val mediaPickers = rememberRunBodyMediaPickers(
        onBaseImagePicked = editFlow::beginCrop,
        onEditReferencesPicked = { uris ->
            addRunCleanupEditReferences(
                context = context,
                scope = scope,
                editFlow = editFlow,
                uris = uris,
                saveFailedMessage = msgSaveFailed,
                unknownErrorMessage = msgUnknownError,
            )
        },
        mediaPermissionHint = msgMediaPermissionHint,
    )

    // Core input, startup, handoff and lifecycle effects live in the host;
    // it receives the existing holders explicitly and installs one-shot
    // claims through RunCoreSessionStateHolder.
    RunCoreEffectsHost(
        inputs = core,
        modelId = modelId,
        model = model,
        isRemote = isRemote,
        initialAction = initialAction,
        initialHistoryId = initialHistoryId,
        hasInitialized = hasInitialized,
        backendHost = backendHost,
        backendReady = backendReady,
        backendState = backendState,
        isCheckingBackend = isCheckingBackend,
        errorMessage = errorMessage,
        generationPreferences = generationPreferences,
        modelRepository = modelRepository,
        remoteRepository = remoteRepository,
        historyManager = historyManager,
        screenDialogs = screenDialogs,
        generationFlow = generationFlow,
        resultFlow = resultFlow,
        recentHistory = recentHistory,
        pagerState = pagerState,
        ultrafixReadiness = ultrafixReadiness,
        onApplyReproducedParams = { params, selectedFields ->
            applyReproducedParams(params, selectedFields)
        },
        onSendBitmapToImg2img = { bitmap -> sendBitmapToImg2img(bitmap) },
    )

    RunGenerationEffectsHost(
        generationFlow = generationFlow,
        generationState = generationState,
        coordinator = generationCoordinator,
        serviceState = serviceState,
        backendRestartTrigger = backendRestartTrigger,
        hasInitialized = hasInitialized,
        supportsReferenceEditing = supportsReferenceEditing,
        runOnCpu = model?.runOnCpu ?: false,
        showAdvancedSettings = dialogsState.showAdvancedSettings,
        remoteClient = remoteClient,
        model = model,
        backendFailedMessage = msgBackendFailed,
        remoteSelectFailedMessage = msgRemoteSelectFailed,
    )

    RunTailScreenHost(
        shell = shellState,
        pagerState = pagerState,
        modelId = modelId,
        model = model,
        backendHost = backendHost,
        isRemote = isRemote,
        isCheckingBackend = isCheckingBackend,
        isRunning = isRunning,
        serviceInProgress = serviceState is GenerationState.Progress,
        backendReady = backendReady,
        errorMessage = errorMessage,
        useImg2img = useImg2img,
        supportsReferenceEditing = supportsReferenceEditing,
        remoteHasUpscalers = remoteRepository.upscalerPaths.isNotEmpty(),
        ultrafixReadiness = ultrafixReadiness,
        presets = presets,
        promptField = promptField,
        negativePromptField = negativePromptField,
        tagAutocompleteAvailable = tagAutocompleteAvailable,
        mediaPickers = mediaPickers,
        generationFlow = generationFlow,
        generationCoordinator = generationCoordinator,
        resultFlow = resultFlow,
        resultSave = resultSave,
        editFlow = editFlow,
        parameterState = parameterState,
        screenDialogs = screenDialogs,
        historySession = historySession,
        historyManager = historyManager,
        historyFilter = historyFilter,
        pagedHistory = pagedHistory,
        historyTotalCount = historyTotalCount,
        recentHistory = recentHistory,
        displayedFavorite = displayedFavorite,
        onExit = {
            generationCoordinator.cleanup()
            BackgroundGenerationService.clearCompleteState()
            navController.popBackStackIfResumed()
        },
    )

    RunFlowResultOverlays(
        reportVisible = resultState.showReportDialog,
        parametersVisible = resultState.showParametersDialog,
        previewVisible = resultState.isPreviewMode,
        bitmap = resultState.currentImage,
        params = resultState.generationParams,
        paramsModelId = resultState.generationParamsModelId,
        modelName = model?.name ?: "",
        useImg2img = useImg2img,
        reportSuccessMessage = msgReportSuccess,
        reportFailedMessage = msgReportFailed,
        onDismissReport = resultFlow::dismissReportDialog,
        onShareParams = {
            val current = resultFlow.state
            current.generationParams?.let { params ->
                shareParamsHolder.openShare(params, current.generationParamsModelId)
            }
        },
        onSendToImg2img = {
            val bmp = resultFlow.state.currentImage
            if (bmp != null) {
                sendBitmapToImg2img(bmp)
                resultFlow.dismissParametersDialog()
            } else {
                Toast.makeText(
                    context,
                    msgNoImageAvailable,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        },
        onReproduce = {
            resultFlow.state.generationParams?.let {
                screenDialogs.requestReproduce(it)
                resultFlow.dismissParametersDialog()
            }
        },
        onDismissParameters = resultFlow::dismissParametersDialog,
        onDismissPreview = resultFlow::dismissPreview,
    )

    RunFlowUltrafixDialogs(
        readiness = ultrafixReadiness,
        currentCfg = cfg,
        showGuidance = resultState.showUltrafixGuidanceDialog,
        showImport = resultState.showUltrafixImportDialog,
        showConfirm = resultState.showUltrafixConfirmDialog,
        sourceBitmap = resultState.currentImage,
        canvasSize = maxOf(currentWidth, currentHeight),
        tileSize = ultrafixTileSize(currentWidth, currentHeight),
        ultrafixSteps = ultrafixSteps,
        ultrafixDenoiseSteps = ultrafixDenoiseSteps,
        ultrafixQualityDenoise = ultrafixQualityDenoise,
        promptText = promptField.text,
        negativePromptText = negativePromptField.text,
        onApplyRecommended = {
            if (resultFlow.applyUltrafixRecommendedCfg(ultrafixReadiness)) {
                parameterState.onCfgChange(1f)
            }
        },
        onDismissGuidance = resultFlow::dismissUltrafixGuidanceDialog,
        onDismissImport = resultFlow::dismissUltrafixImportDialog,
        onImportConfirmed = { bitmap ->
            resultFlow.confirmUltrafixImport(
                bitmap = bitmap,
                bitmapWidth = bitmap.width,
                bitmapHeight = bitmap.height,
                cfg = cfg,
                modelId = modelId,
                fitsWindow = fitsUltrafixWindow(
                    bitmap.width,
                    bitmap.height,
                    ultrafixTileSize(currentWidth, currentHeight),
                ),
            )
        },
        onStepsChange = parameterState::onUltrafixStepsChange,
        onDenoiseStepsChange = parameterState::onUltrafixDenoiseStepsChange,
        onQualityDenoiseChange = parameterState::onUltrafixQualityDenoiseChange,
        onRestoreDefaults = parameterState::restoreUltrafixDefaults,
        onConfirm = {
            resultFlow.dismissUltrafixConfirmDialog()
            startUltrafix()
        },
        onDismissConfirm = resultFlow::dismissUltrafixConfirmDialog,
    )

    RunScreenParameterDialogsHost(
        dialogs = dialogsState,
        holder = screenDialogs,
        parameterState = parameterState,
        shareParamsHolder = shareParamsHolder,
        isSdxl = model?.usesFixedCanvas == true,
        isDit = model?.isDit == true,
        runOnCpu = model?.runOnCpu == true,
        useImg2img = useImg2img,
        isRunning = isRunning,
        returnedSeed = returnedSeed,
        modelDefaults = model?.defaults,
        onClearImg2imgState = { clearImg2imgState() },
        onRestartBackendForResolution = { resolution ->
            generationCoordinator.restartBackendForResolution(
                resolution = resolution,
                model = model,
                remoteClient = remoteClient,
                remoteSelectFailedMessage = msgRemoteSelectFailed,
            )
        },
        onImportFromClipboard = {
            if (!shareParamsHolder.importFromClipboard()) {
                Toast.makeText(
                    context,
                    msgImportNoParams,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        },
        onShare = {
            core.openLiveShare(
                modelId = modelId,
                supportsReferenceEditing = supportsReferenceEditing,
                hasBaseImage = editState.hasSelectedImage,
                hasEditReferences = editState.hasEditReferences,
                isInpaintMode = editState.isInpaintMode,
                runOnCpu = model?.runOnCpu ?: false,
            )
        },
    )

    // Upscaler dialog
    if (resultState.showUpscalerDialog) {
        UpscalerPickerFlow(
            modelId = modelId,
            upscalerRepository = upscalerRepository,
            upscalerPreferences = upscalerPreferences,
            upscalersOverride = if (isRemote) remoteRepository.remoteUpscalers() else null,
            onDismiss = resultFlow::dismissUpscalerDialog,
            onUpscalerConfirmed = { selectedUpscaler, selectedScale ->
                resultFlow.dismissUpscalerDialog()
                val current = resultFlow.state
                current.currentImage?.let { bitmap ->
                    launchRunFlowUpscale(
                        context = context,
                        scope = scope,
                        bitmap = bitmap,
                        modelId = modelId,
                        selectedUpscaler = selectedUpscaler,
                        selectedScale = selectedScale,
                        sourceIsStitchable = current.isDisplayedHistoryStitchable,
                        backendHost = backendHost,
                        remoteUpscalerPath = if (isRemote) {
                            remoteRepository.upscalerPaths[selectedUpscaler.id]
                        } else {
                            null
                        },
                        historyManager = historyManager,
                        resultFlow = resultFlow,
                        upscaleFailedMessage = msgUpscaleFailed,
                    )
                }
            },
        )
    }

    BlockingProgressOverlay(visible = resultState.isUpscaling) {
        ContainedLoadingIndicator()
        Text(
            text = stringResource(R.string.upscaling_image),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }

    BlockingProgressOverlay(visible = resultState.isUltrafixPreparing) {
        ContainedLoadingIndicator()
        Text(
            text = stringResource(R.string.ultrafix_preparing),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }

    RunScreenHistoryDialogsHost(
        dialogs = dialogsState,
        holder = screenDialogs,
        historyState = historyState,
        historySession = historySession,
        resultFlow = resultFlow,
        knownModelIds = knownModelIds,
        knownSchedulers = knownSchedulers,
        knownSizes = knownSizes,
        detailIdle = !isRunning && resultState.resultActionsIdle,
        modelRunOnCpu = model?.runOnCpu,
        isRemote = isRemote,
        remoteHasUpscalers = remoteRepository.upscalerPaths.isNotEmpty(),
        useImg2img = useImg2img,
        modelIsSdxl = model?.isSdxl == true,
        cfg = cfg,
        canvasWidth = currentWidth,
        canvasHeight = currentHeight,
        onSendBitmapToImg2img = { bitmap -> sendBitmapToImg2img(bitmap) },
        onShareParams = { params, paramsModelId ->
            shareParamsHolder.openShare(params, paramsModelId)
        },
        onApplyReproducedParams = { params, selectedFields ->
            applyReproducedParams(params, selectedFields)
        },
        onScrollToPrompt = {
            coroutineScope.launch {
                pagerState.animateScrollToPage(0)
            }
        },
    )
}

private class HistoryManagerSessionStore(
    private val historyManager: HistoryManager,
    private val saveImage: suspend (HistoryItem) -> Boolean,
) : HistorySessionStore {
    override suspend fun queryIds(filter: HistoryFilter): List<Long> = historyManager.queryIds(filter)

    override suspend fun getItems(ids: Collection<Long>): List<HistoryItem> = historyManager.getItems(ids)

    override suspend fun deleteItem(item: HistoryItem): Boolean = historyManager.deleteHistoryItem(item)

    override suspend fun deleteItems(items: List<HistoryItem>): Int = historyManager.deleteHistoryItems(items)

    override suspend fun setFavorite(id: Long, favorite: Boolean): Boolean = historyManager.setFavorite(id, favorite)

    override suspend fun saveImageToGallery(item: HistoryItem): Boolean = saveImage(item)
}
