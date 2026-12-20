package io.github.xororz.localdream.ui.screens

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.PatchScanner
import io.github.xororz.localdream.data.PresetRepository
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.navigation.popBackStackIfResumed
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState
import io.github.xororz.localdream.ui.components.BlockingProgressOverlay
import io.github.xororz.localdream.ui.screens.modelrun.EditReferenceSelection
import io.github.xororz.localdream.ui.screens.modelrun.GalleryRunAction
import io.github.xororz.localdream.ui.screens.modelrun.GenerationParameterState
import io.github.xororz.localdream.ui.screens.modelrun.GenerationParameterStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.HistorySessionStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.HistorySessionStore
import io.github.xororz.localdream.ui.screens.modelrun.RunBodyPromptStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.RunBodyResultSaveCoordinator
import io.github.xororz.localdream.ui.screens.modelrun.RunCleanupImageEditStateHolder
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
import io.github.xororz.localdream.ui.screens.modelrun.ShareParamsStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.ULTRAFIX_PENDING_FILE
import io.github.xororz.localdream.ui.screens.modelrun.addRunCleanupEditReferences
import io.github.xororz.localdream.ui.screens.modelrun.clearPrimaryClipboard
import io.github.xororz.localdream.ui.screens.modelrun.evaluateUltrafixReadiness
import io.github.xororz.localdream.ui.screens.modelrun.fitsUltrafixWindow
import io.github.xororz.localdream.ui.screens.modelrun.initialGenerationTemplate
import io.github.xororz.localdream.ui.screens.modelrun.launchRunFlowUpscale
import io.github.xororz.localdream.ui.screens.modelrun.loadRunBodyEmbeddingNames
import io.github.xororz.localdream.ui.screens.modelrun.readClipboardText
import io.github.xororz.localdream.ui.screens.modelrun.rememberRunBodyMediaPickers
import io.github.xororz.localdream.ui.screens.modelrun.resolveLiveShareMode
import io.github.xororz.localdream.ui.screens.modelrun.runCleanupClearImg2imgState
import io.github.xororz.localdream.ui.screens.modelrun.sendRunCleanupBitmapToImg2img
import io.github.xororz.localdream.ui.screens.modelrun.shouldApplyGalleryHandoff
import io.github.xororz.localdream.ui.screens.modelrun.ultrafixTileSize
import io.github.xororz.localdream.utils.LogCapture
import io.github.xororz.localdream.utils.ParamShareField
import io.github.xororz.localdream.utils.saveImageFromFile
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val msgImportApplied = stringResource(R.string.import_applied)
    val msgUpscaleFailed = stringResource(R.string.upscale_failed)
    val msgUltrafixFailed = stringResource(R.string.ultrafix_failed)
    val msgUnknownError = stringResource(R.string.unknown_error)
    val msgSaveFailed = stringResource(R.string.save_failed_detail)
    val msgImg2imgFailed = stringResource(R.string.img2img_failed_detail)
    val msgReportSuccess = stringResource(R.string.report_success)
    val msgReportFailed = stringResource(R.string.report_failed)
    val msgNoImageAvailable = stringResource(R.string.no_image_available)
    val msgImageLoadFailed = stringResource(R.string.image_load_failed)
    val msgHistoryItemUnavailable = stringResource(R.string.history_item_unavailable)
    val msgUltrafixPendingMissing = stringResource(R.string.ultrafix_pending_missing)
    val msgUltrafixTooSmall = stringResource(R.string.ultrafix_imported_too_small)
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
    LaunchedEffect(Unit) {
        if (!isRemote) {
            modelRepository.ensureLoaded()
        }
    }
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

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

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
    // Share/import preference flows feed the state holder created below.
    val shareUseBase64 by remember { generationPreferences.observeShareUseBase64() }
        .collectAsState(initial = true)
    val shareClearClipboardOnImport by remember {
        generationPreferences.observeShareClearClipboardOnImport()
    }.collectAsState(initial = true)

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
    // Global-gallery handoff (reproduce / send to img2img) runs at most once.
    var galleryHandoffConsumed by remember { mutableStateOf(false) }

    val preferences = remember {
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    }
    // Both settings can only change on the model list screen, so a snapshot
    // taken once per screen entry is enough; re-reading on every recomposition
    // would hit SharedPreferences in the hottest path of this composable.
    // In remote mode the img2img capability is the host's, not this device's.
    val localUseImg2img = remember { preferences.getBoolean("use_img2img", true) }
    val useImg2img = if (isRemote) remoteRepository.useImg2img else localUseImg2img
    val enableTagAutocomplete = remember { preferences.getBoolean("enable_tag_autocomplete", true) }
    val tagSuggestionCount = 128
    val tagAutocompleteRepository = remember { TagAutocompleteRepository.getInstance(context) }
    val tagDictState by tagAutocompleteRepository.state.collectAsState()
    val tagAutocompleteAvailable = enableTagAutocomplete && tagDictState.mainImported

    LaunchedEffect(tagAutocompleteAvailable) {
        if (tagAutocompleteAvailable) {
            tagAutocompleteRepository.warmUp()
        }
    }

    // Imported textual-inversion embeddings (filename stems) and their
    // suggestion ranking live in the prompt state holder; refreshed whenever
    // either prompt field gains focus so newly-imported embeddings show up
    // without re-entering the screen.
    val promptBody = remember {
        RunBodyPromptStateHolder(
            loadEmbeddingNames = { loadRunBodyEmbeddingNames(context) },
        )
    }
    val promptField = rememberPromptFieldController(
        repository = tagAutocompleteRepository,
        suggestionCount = tagSuggestionCount,
        embeddingSuggestionsFor = { promptBody.embeddingSuggestionsFor(it) },
    )
    val negativePromptField = rememberPromptFieldController(
        repository = tagAutocompleteRepository,
        suggestionCount = tagSuggestionCount,
        embeddingSuggestionsFor = { promptBody.embeddingSuggestionsFor(it) },
    )
    promptField.autocompleteAvailable = tagAutocompleteAvailable
    negativePromptField.autocompleteAvailable = tagAutocompleteAvailable

    // Prompt-page generation parameters belong to this holder. The local
    // delegates below are thin Compose bridges so the many existing prompt-page
    // read sites keep working; every write that needs normalization or
    // persistence goes through the holder's methods.
    val parameterState = remember(modelId) {
        val initialSize = defaultGenerationSize(
            model?.usesFixedCanvas == true,
            model?.runOnCpu == true,
            model?.isDit == true,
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
    val steps by parameterState.stepsState
    val cfg by parameterState.cfgState
    val seed by parameterState.seedState
    val denoiseStrength by parameterState.denoiseStrengthState
    val useOpenCL by parameterState.useOpenClState
    val batchCounts by parameterState.batchCountsState
    val scheduler by parameterState.schedulerState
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

    // Parameter share/import slice: share source, pending clipboard import,
    // one-shot clipboard probe and share preferences live in the holder.
    val shareParamsHolder = remember(modelId) {
        ShareParamsStateHolder(
            scope = scope,
            persistUseBase64 = { value -> generationPreferences.setShareUseBase64(value) },
            persistClearClipboardOnImport = { value ->
                generationPreferences.setShareClearClipboardOnImport(value)
            },
            readClipboardText = { readClipboardText(context) },
            clearClipboardAction = { clearPrimaryClipboard(context) },
            applyImportedParams = { imported, selectedFields ->
                parameterState.applyImportedParams(imported, selectedFields)
            },
            useBase64Initial = shareUseBase64,
            clearClipboardOnImportInitial = shareClearClipboardOnImport,
        )
    }
    LaunchedEffect(shareUseBase64, shareClearClipboardOnImport) {
        shareParamsHolder.syncPreferences(
            useBase64 = shareUseBase64,
            clearClipboardOnImport = shareClearClipboardOnImport,
        )
    }
    LaunchedEffect(promptField.isFocused, negativePromptField.isFocused) {
        promptBody.refreshEmbeddingNamesIfFocused(
            promptFocused = promptField.isFocused,
            negativePromptFocused = negativePromptField.isFocused,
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

    LaunchedEffect(Unit) {
        parameterState.applyLoadedUltrafixPreferences(
            steps = generationPreferences.observeUltrafixSteps(modelId).first(),
            denoiseSteps = generationPreferences.observeUltrafixDenoiseSteps(modelId).first(),
            qualityDenoise = generationPreferences.observeUltrafixQualityDenoise(modelId).first(),
        )
    }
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

    fun saveAllFields() {
        parameterState.saveAllFields()
    }

    /**
     * Applies the selected fields of recorded [params] to the live controls.
     * Shared by the in-run reproduce dialog and the global-gallery handoff.
     * UltraFix results route steps/denoise into the separate UltraFix state
     * (their denoise is stored as a strength but edited as a step count).
     */
    fun applyReproducedParams(params: GenerationParameters, selectedFields: Set<ParamShareField>) {
        val aspectRatioChanged = parameterState.applyReproducedParams(
            params = params,
            selectedFields = selectedFields,
            isFixedCanvas = model?.usesFixedCanvas == true,
            useImg2img = useImg2img,
        )
        if (aspectRatioChanged) {
            clearImg2imgState()
        }
    }

    promptField.onTextCommitted = { saveAllFields() }
    negativePromptField.onTextCommitted = { saveAllFields() }

    PromptTokenCountEffect(promptField, backendReady = backendReady, backendHost = backendHost)
    PromptTokenCountEffect(negativePromptField, backendReady = backendReady, backendHost = backendHost)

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

    DisposableEffect(modelId) {
        val prefs = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        val captureEnabled = prefs.getBoolean("enable_log_capture", false)
        if (captureEnabled) {
            LogCapture.start()
        }
        onDispose {
            if (captureEnabled) {
                LogCapture.stopAndPublish()
            }
            // Safety net for paths that bypass the top-bar exit (e.g. predictive back
            // popping the destination while not running).
            BackgroundGenerationService.clearCompleteState()
        }
    }

    LaunchedEffect(modelId, model?.runOnCpu) {
        if (model?.runOnCpu == false && !model.usesFixedCanvas && !model.isDit) {
            val baseResolution = Resolution(512, 512)
            // Remote models report the host's patch resolutions in the
            // catalog; local ones are scanned from the model directory.
            val patchResolutions = if (isRemote) {
                remoteRepository.resolutionsFor(modelId)
            } else {
                withContext(Dispatchers.IO) {
                    PatchScanner.scanAvailableResolutions(context, modelId)
                }
            }

            val allResolutions =
                (listOf(baseResolution) + patchResolutions).distinctBy { "${it.width}x${it.height}" }
            screenDialogs.onAvailableResolutionsLoaded(allResolutions)
        }
    }

    LaunchedEffect(modelId, model) {
        if (!hasInitialized && model != null) {
            val prefs = generationPreferences.getPreferences(modelId).first()
            val allowedRemoteSizes = if (
                isRemote && !model.usesFixedCanvas && !model.runOnCpu && !model.isDit
            ) {
                listOf(Resolution(512, 512)) + remoteRepository.resolutionsFor(modelId)
            } else {
                null
            }
            parameterState.applyInitialParameters(
                prefs = prefs,
                defaults = model.defaults,
                usesFixedCanvas = model.usesFixedCanvas,
                runOnCpu = model.runOnCpu,
                isDit = model.isDit,
                useImg2img = useImg2img,
                allowedRemoteSizes = allowedRemoteSizes,
            )
            generationFlow.markInitialized()
        }
    }

    // Seed the result page with the most recent history image when nothing
    // has been generated this session yet; the empty state only remains for
    // models without any history. Re-checked after the decode so a result
    // that completed meanwhile is never overwritten.
    LaunchedEffect(recentHistory) {
        if (resultFlow.state.currentImage != null) return@LaunchedEffect
        val item = recentHistory.firstOrNull() ?: return@LaunchedEffect
        val bitmap = withContext(Dispatchers.IO) {
            BitmapFactory.decodeFile(item.imageFile.absolutePath)
        }
        if (bitmap != null && resultFlow.state.currentImage == null) {
            resultFlow.onHistoryResultShown(
                bitmap = bitmap,
                params = item.params,
                modelId = item.modelId,
                historyId = item.id,
            )
        }
    }

    // One-shot handoff from the global gallery ("reproduce" / "send to
    // img2img"). Runs after saved preferences/defaults are initialized so the
    // model's aspect/size logic is already settled, and validates that the
    // history item still exists and belongs to this model.
    LaunchedEffect(hasInitialized, initialAction, initialHistoryId) {
        val action = GalleryRunAction.fromWire(initialAction)
        if (!shouldApplyGalleryHandoff(
                action = action,
                historyId = initialHistoryId,
                initialized = hasInitialized,
                alreadyApplied = galleryHandoffConsumed,
            )
        ) {
            return@LaunchedEffect
        }
        galleryHandoffConsumed = true
        // Handoff from the standalone Upscale screen: staged PNG -> result
        // slot -> UltraFix confirm dialog when the image fits the tiled window.
        // CFG 1.0 is applied automatically when it is the only blocker; other
        // blockers surface the same guidance dialog as the explicit entry.
        if (action == GalleryRunAction.ULTRAFIX) {
            if (!ultrafixReadiness.canRunInline && !ultrafixReadiness.canApplyRecommended) {
                resultFlow.openUltrafixGuidanceDialog()
                return@LaunchedEffect
            }
            if (ultrafixReadiness.canApplyRecommended) {
                parameterState.onCfgChange(1f)
            }
            val stagedFile = File(context.filesDir, ULTRAFIX_PENDING_FILE)
            val bitmap = withContext(Dispatchers.IO) {
                val decoded = if (stagedFile.exists()) {
                    BitmapFactory.decodeFile(stagedFile.absolutePath)
                } else {
                    null
                }
                stagedFile.delete()
                decoded
            }
            if (bitmap == null) {
                Toast.makeText(context, msgUltrafixPendingMissing, Toast.LENGTH_SHORT).show()
                return@LaunchedEffect
            }
            resultFlow.applyUltrafixImport(
                bitmap = bitmap,
                bitmapWidth = bitmap.width,
                bitmapHeight = bitmap.height,
                cfg = cfg,
                modelId = modelId,
            )
            val tile = ultrafixTileSize(currentWidth, currentHeight)
            val fitsWindow = fitsUltrafixWindow(bitmap.width, bitmap.height, tile)
            if (fitsWindow) {
                resultFlow.openUltrafixConfirmDialog()
            } else {
                Toast.makeText(context, msgUltrafixTooSmall, Toast.LENGTH_SHORT).show()
            }
            coroutineScope.launch { pagerState.animateScrollToPage(1) }
            return@LaunchedEffect
        }
        val item = withContext(Dispatchers.IO) {
            historyManager.getItems(listOf(initialHistoryId)).firstOrNull()
        }
        if (item == null || item.modelId != modelId) {
            Toast.makeText(context, msgHistoryItemUnavailable, Toast.LENGTH_SHORT).show()
            return@LaunchedEffect
        }
        applyReproducedParams(item.params, ParamShareField.entries.toSet())
        when (action) {
            GalleryRunAction.REPRODUCE -> {
                Toast.makeText(context, msgImportApplied, Toast.LENGTH_SHORT).show()
                coroutineScope.launch { pagerState.animateScrollToPage(0) }
            }

            GalleryRunAction.EDIT -> {
                val source = withContext(Dispatchers.IO) {
                    BitmapFactory.decodeFile(item.imageFile.absolutePath)
                }
                if (source == null) {
                    Toast.makeText(context, msgImageLoadFailed, Toast.LENGTH_SHORT).show()
                } else {
                    sendBitmapToImg2img(source)
                }
            }

            GalleryRunAction.ULTRAFIX -> Unit

            // handled above
            GalleryRunAction.NONE -> Unit
        }
    }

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
            shareParamsHolder.openLiveShare(
                modelId = modelId,
                mode = resolveLiveShareMode(
                    supportsReferenceEditing = supportsReferenceEditing,
                    hasBaseImage = editState.hasSelectedImage,
                    hasEditReferences = editState.hasEditReferences,
                    isInpaintMode = editState.isInpaintMode,
                ),
                steps = steps.toInt(),
                cfg = cfg,
                seedText = seed,
                prompt = promptField.text,
                negativePrompt = negativePromptField.text,
                width = currentWidth,
                height = currentHeight,
                runOnCpu = model?.runOnCpu ?: false,
                denoiseStrength = denoiseStrength,
                useOpenCL = useOpenCL,
                scheduler = scheduler,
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

    // Detect shared params on the clipboard once the model is ready. Remote
    // mode has no local backend, so readiness is the health check finishing.
    LaunchedEffect(backendState, hasInitialized, isCheckingBackend) {
        shareParamsHolder.probeClipboardIfReady(
            hasInitialized = hasInitialized,
            isRemote = isRemote,
            isCheckingBackend = isCheckingBackend,
            hasError = errorMessage != null,
            localBackendRunning = backendState is BackendService.BackendState.Running,
        )
    }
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
