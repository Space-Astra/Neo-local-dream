package io.github.xororz.localdream.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Rect as AndroidRect
import android.net.Uri
import android.os.Build
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickMultipleVisualMedia
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.scale
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavController
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.xororz.localdream.BuildConfig
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationDefaults
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.PatchScanner
import io.github.xororz.localdream.data.PresetRepository
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.Resolution
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.TagMatchType
import io.github.xororz.localdream.data.TagSuggestion
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.navigation.popBackStackIfResumed
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.service.BackgroundGenerationService.GenerationState
import io.github.xororz.localdream.ui.components.BlockingProgressOverlay
import io.github.xororz.localdream.ui.components.ReproduceParametersDialog
import io.github.xororz.localdream.ui.screens.modelrun.BatchDeleteConfirmDialog
import io.github.xororz.localdream.ui.screens.modelrun.BatchSaveConfirmDialog
import io.github.xororz.localdream.ui.screens.modelrun.EditReferenceSelection
import io.github.xororz.localdream.ui.screens.modelrun.GalleryRunAction
import io.github.xororz.localdream.ui.screens.modelrun.GenerationBatchRequest
import io.github.xororz.localdream.ui.screens.modelrun.GenerationBatchRunner
import io.github.xororz.localdream.ui.screens.modelrun.GenerationErrorBanner
import io.github.xororz.localdream.ui.screens.modelrun.GenerationParameterState
import io.github.xororz.localdream.ui.screens.modelrun.GenerationParameterStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.GenerationProgressCard
import io.github.xororz.localdream.ui.screens.modelrun.GenerationProgressUiState
import io.github.xororz.localdream.ui.screens.modelrun.HistoryDeleteConfirmDialog
import io.github.xororz.localdream.ui.screens.modelrun.HistoryDetailOverlay
import io.github.xororz.localdream.ui.screens.modelrun.HistoryParametersDialog
import io.github.xororz.localdream.ui.screens.modelrun.HistorySessionStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.HistorySessionStore
import io.github.xororz.localdream.ui.screens.modelrun.ImportSharedParamsDialogHost
import io.github.xororz.localdream.ui.screens.modelrun.ModelLoadingBanner
import io.github.xororz.localdream.ui.screens.modelrun.ParameterQuickEditSheet
import io.github.xororz.localdream.ui.screens.modelrun.ParameterSummaryChips
import io.github.xororz.localdream.ui.screens.modelrun.PromptPresetRow
import io.github.xororz.localdream.ui.screens.modelrun.PromptReferenceStrip
import io.github.xororz.localdream.ui.screens.modelrun.QuickParameterField
import io.github.xororz.localdream.ui.screens.modelrun.ResultSourceSnapshot
import io.github.xororz.localdream.ui.screens.modelrun.RunFlowResultOverlays
import io.github.xororz.localdream.ui.screens.modelrun.RunFlowResultStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.RunFlowUltrafixDialogs
import io.github.xororz.localdream.ui.screens.modelrun.ShareParamsDialogHost
import io.github.xororz.localdream.ui.screens.modelrun.ShareParamsStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.ULTRAFIX_PENDING_FILE
import io.github.xororz.localdream.ui.screens.modelrun.canOfferUltrafixAction
import io.github.xororz.localdream.ui.screens.modelrun.canOfferUpscaleAction
import io.github.xororz.localdream.ui.screens.modelrun.canStartGeneration
import io.github.xororz.localdream.ui.screens.modelrun.clearPrimaryClipboard
import io.github.xororz.localdream.ui.screens.modelrun.effectiveBatchCount
import io.github.xororz.localdream.ui.screens.modelrun.evaluateUltrafixReadiness
import io.github.xororz.localdream.ui.screens.modelrun.fitsUltrafixWindow
import io.github.xororz.localdream.ui.screens.modelrun.formatGenerationDuration
import io.github.xororz.localdream.ui.screens.modelrun.launchRunFlowUpscale
import io.github.xororz.localdream.ui.screens.modelrun.readClipboardText
import io.github.xororz.localdream.ui.screens.modelrun.resolveLiveShareMode
import io.github.xororz.localdream.ui.screens.modelrun.shouldApplyGalleryHandoff
import io.github.xororz.localdream.ui.screens.modelrun.toServiceExtras
import io.github.xororz.localdream.ui.screens.modelrun.ultrafixTileSize
import io.github.xororz.localdream.ui.theme.Motion
import io.github.xororz.localdream.utils.LogCapture
import io.github.xororz.localdream.utils.ParamShareField
import io.github.xororz.localdream.utils.saveImage
import io.github.xororz.localdream.utils.saveImageFromFile
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray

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
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val generationPreferences = remember { GenerationPreferences(context) }
    val coroutineScope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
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
    val msgImageSaved = stringResource(R.string.image_saved)
    val msgDeleted = stringResource(R.string.deleted)
    val msgDeleteFailedMessage = stringResource(R.string.delete_failed_message)
    val msgImportApplied = stringResource(R.string.import_applied)
    val msgUpscaleFailed = stringResource(R.string.upscale_failed)
    val msgUltrafixFailed = stringResource(R.string.ultrafix_failed)
    val msgSavedCountWithFailed = stringResource(R.string.saved_count_with_failed)
    val msgDeletedCountWithFailed = stringResource(R.string.deleted_count_with_failed)
    val msgUnknownError = stringResource(R.string.unknown_error)
    val msgSaveFailed = stringResource(R.string.save_failed_detail)
    val msgImg2imgFailed = stringResource(R.string.img2img_failed_detail)
    val msgPleaseCropFirst = stringResource(R.string.please_crop_first)
    val msgReportSuccess = stringResource(R.string.report_success)
    val msgReportFailed = stringResource(R.string.report_failed)
    val msgNoImageAvailable = stringResource(R.string.no_image_available)
    val msgImageLoadFailed = stringResource(R.string.image_load_failed)
    val msgHistoryItemUnavailable = stringResource(R.string.history_item_unavailable)
    val msgUltrafixPendingMissing = stringResource(R.string.ultrafix_pending_missing)
    val msgUltrafixTooSmall = stringResource(R.string.ultrafix_imported_too_small)
    val msgGenerationInterrupted = stringResource(R.string.generation_interrupted)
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
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var showOpenCLWarningDialog by remember { mutableStateOf(false) }
    var showInterruptDialog by remember { mutableStateOf(false) }

    // Result/output state and result-action dialogs live in the holder; the
    // snapshot below is read-only Compose state for the screen body.
    val resultFlow = remember(modelId) {
        RunFlowResultStateHolder<Bitmap, Uri, AndroidRect>(modelId)
    }
    val resultState = resultFlow.state

    // History state
    var historyFilter by remember(modelId) {
        mutableStateOf(HistoryFilter(modelIds = setOf(modelId)))
    }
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
    var showHistoryFilterSheet by remember { mutableStateOf(false) }
    var showReproduceParamsDialog by remember { mutableStateOf(false) }
    var pendingReproduceParams by remember { mutableStateOf<GenerationParameters?>(null) }

    // Share/import preference flows feed the state holder created below.
    val shareUseBase64 by remember { generationPreferences.observeShareUseBase64() }
        .collectAsState(initial = true)
    val shareClearClipboardOnImport by remember {
        generationPreferences.observeShareClearClipboardOnImport()
    }.collectAsState(initial = true)

    var generationParamsTmp by remember {
        mutableStateOf(
            GenerationParameters(
                steps = 0,
                cfg = 0f,
                seed = 0,
                prompt = "",
                negativePrompt = "",
                generationTime = "",
                width = defaultGenerationSize(
                    model?.usesFixedCanvas == true,
                    model?.runOnCpu == true,
                    model?.isDit == true,
                ),
                height = defaultGenerationSize(
                    model?.usesFixedCanvas == true,
                    model?.runOnCpu == true,
                    model?.isDit == true,
                ),
                runOnCpu = model?.runOnCpu ?: false,
            ),
        )
    }
    var showCustomAspectRatioDialog by remember { mutableStateOf(false) }
    var currentBatchIndex by remember { mutableIntStateOf(0) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    val editReferenceImages = remember { mutableStateListOf<EditReferenceSelection>() }
    // Native-edit references are independent of the base image, so they track their
    // own decode state instead of sharing base64EncodeDone.
    var editReferencesLoading by remember { mutableStateOf(false) }
    var showReferenceEditMenu by remember { mutableStateOf(false) }
    var base64EncodeDone by remember { mutableStateOf(false) }
    var returnedSeed by remember { mutableStateOf<Long?>(null) }
    var isRunning by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isCheckingBackend by remember { mutableStateOf(true) }

    // True only after a health check succeeded (and reset when a restart
    // begins). Gates tokenizer calls: "checking finished" alone also covers
    // the failure case, where firing tokenize requests is pointless.
    var backendReady by remember { mutableStateOf(false) }
    // Prompt-page quick parameter editor (null = closed).
    var quickEditField by remember { mutableStateOf<QuickParameterField?>(null) }
    val presetRepository = remember { PresetRepository(context) }
    val presets by remember { presetRepository.observePresets() }
        .collectAsState(initial = emptyList())
    // Wall clock sampled while generating, used to extrapolate remaining time.
    var progressClockMillis by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        if (isRemote) {
            // After process recreation the remote catalog is empty; re-fetch it
            // from the saved host so the model resolves again.
            remoteRepository.restore()
            if (remoteRepository.models.isEmpty()) {
                remoteRepository.refresh()
            }
            if (remoteRepository.models.none { it.id == modelId }) {
                // Host unreachable or the model is gone from it: drop the
                // loading overlay so the offline body below is visible.
                isCheckingBackend = false
            }
        }
    }
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })
    var generationStartTime by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(isRunning) {
        if (!isRunning) {
            progressClockMillis = 0L
            return@LaunchedEffect
        }
        while (true) {
            progressClockMillis = System.currentTimeMillis()
            delay(500)
        }
    }
    var hasInitialized by remember { mutableStateOf(false) }
    // Global-gallery handoff (reproduce / send to img2img) runs at most once.
    var galleryHandoffConsumed by remember { mutableStateOf(false) }

    // The prompt fields live on page 0. When the user swipes to the result or
    // history page the suggestion popup is anchored absolutely and would linger,
    // so drop focus (which clears the suggestions) as soon as we leave page 0.
    LaunchedEffect(pagerState.currentPage) {
        if (pagerState.currentPage != 0) {
            focusManager.clearFocus()
        }
    }

    var availableResolutions by remember { mutableStateOf<List<Resolution>>(emptyList()) }
    var showResolutionChangeDialog by remember { mutableStateOf(false) }
    var pendingResolution by remember { mutableStateOf<Resolution?>(null) }
    var backendRestartTrigger by remember { mutableIntStateOf(0) }
    var showAdvancedSettings by remember { mutableStateOf(false) }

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

    // Names of imported textual-inversion embeddings (filename stems). Refreshed
    // when either prompt field gains focus so newly-imported embeddings show up
    // without re-entering the screen.
    var embeddingNames by remember { mutableStateOf<List<String>>(emptyList()) }

    // Build embedding TagSuggestion rows for the current query. Returns at most
    // `limit` entries: prefix matches first, then contains matches. Comparison
    // normalizes spaces/dashes to underscores so users typing either form match.
    fun embeddingSuggestionsFor(query: String, limit: Int = 5): List<TagSuggestion> {
        if (embeddingNames.isEmpty()) return emptyList()
        val q = query.trim()
            .lowercase()
            .replace(' ', '_')
            .replace('-', '_')
        if (q.isEmpty()) return emptyList()
        val prefix = mutableListOf<TagSuggestion>()
        val contains = mutableListOf<TagSuggestion>()
        for (name in embeddingNames) {
            val normalized = name.lowercase().replace(' ', '_').replace('-', '_')
            val idx = normalized.indexOf(q)
            if (idx < 0) continue
            val suggestion = TagSuggestion(
                replacementTag = name,
                primaryText = name,
                secondaryText = null,
                matchType = TagMatchType.Embedding,
                category = 0,
                postCount = 0,
                score = 0,
            )
            if (idx == 0) prefix += suggestion else contains += suggestion
        }
        return (prefix + contains).take(limit)
    }

    val promptField = rememberPromptFieldController(
        repository = tagAutocompleteRepository,
        suggestionCount = tagSuggestionCount,
        embeddingSuggestionsFor = { embeddingSuggestionsFor(it) },
    )
    val negativePromptField = rememberPromptFieldController(
        repository = tagAutocompleteRepository,
        suggestionCount = tagSuggestionCount,
        embeddingSuggestionsFor = { embeddingSuggestionsFor(it) },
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
    val shareState = shareParamsHolder.state

    LaunchedEffect(promptField.isFocused, negativePromptField.isFocused) {
        if (!promptField.isFocused && !negativePromptField.isFocused) return@LaunchedEffect
        val names = withContext(Dispatchers.IO) {
            ModelStorage.embeddingsDir(context)
                .takeIf { it.isDirectory }
                ?.listFiles()
                ?.asSequence()
                ?.filter { it.isFile && it.extension.equals("safetensors", ignoreCase = true) }
                ?.map { it.nameWithoutExtension }
                ?.sortedBy { it.lowercase() }
                ?.toList()
                .orEmpty()
        }
        embeddingNames = names
    }

    var showCropScreen by remember { mutableStateOf(false) }
    var imageUriForCrop by remember { mutableStateOf<Uri?>(null) }
    var croppedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    var showInpaintScreen by remember { mutableStateOf(false) }
    var maskBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isInpaintMode by remember { mutableStateOf(false) }
    var savedPathHistory by remember { mutableStateOf<List<PathData>?>(null) }
    var savedMaskInverted by remember { mutableStateOf(false) }
    var cropRect by remember { mutableStateOf<AndroidRect?>(null) }

    var showDrawScreen by remember { mutableStateOf(false) }
    // Transparent edits are also retained for full-image inpaint exports.
    var drawingOverlayBitmap by remember { mutableStateOf<Bitmap?>(null) }

    // True only when selectedImageUri points to a real source image from the gallery picker.
    // False when img2img was seeded from a result/history bitmap (selectedImageUri is a
    // synthetic tmp.txt path that holds base64, not a decodable image).
    var hasOriginalImageForStitch by remember { mutableStateOf(false) }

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

    var batchGenerationJob: Job? by remember { mutableStateOf(null) }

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

    // (effectiveWidth, effectiveHeight) is the size of the visible result.
    // For SDXL with non-1:1 aspect_ratio it equals the centered target_w/target_h
    // inside the 1024x1024 generation canvas; otherwise it equals the canvas itself.
    val effectiveSize = remember(model?.usesFixedCanvas, aspectRatio, currentWidth, currentHeight) {
        computeAspectTargetSize(model?.usesFixedCanvas == true, aspectRatio)
            ?: Pair(currentWidth, currentHeight)
    }
    val effectiveWidth = effectiveSize.first
    val effectiveHeight = effectiveSize.second
    val ultrafixReadiness = remember(model?.isSdxl, useImg2img, cfg) {
        evaluateUltrafixReadiness(
            isSdxl = model?.isSdxl == true,
            useImg2img = useImg2img,
            cfg = cfg,
        )
    }

    fun clearImg2imgState() {
        selectedImageUri = null
        editReferenceImages.clear()
        val refFile = File(context.filesDir, "dit_references.json")
        scope.launch(Dispatchers.IO) { refFile.delete() }
        croppedBitmap = null
        drawingOverlayBitmap = null
        maskBitmap = null
        isInpaintMode = false
        cropRect = null
        savedPathHistory = null
        savedMaskInverted = false
        base64EncodeDone = false
        hasOriginalImageForStitch = false
    }

    fun saveAllFields() {
        parameterState.saveAllFields()
    }

    fun applyPreset(preset: GenerationPresetEntity) {
        parameterState.applyPreset(preset)
        Toast.makeText(
            context,
            context.getString(R.string.run_preset_applied, preset.name),
            Toast.LENGTH_SHORT,
        ).show()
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

    val onStepsChange: (Float) -> Unit = parameterState::onStepsChange
    val onCfgChange: (Float) -> Unit = parameterState::onCfgChange
    val onSizeChange: (Float) -> Unit = parameterState::onSizeChange
    // DiT models take the requested size directly, so width and height are two
    // plain controls; aspectRatio is kept in step for the img2img crop and for
    // whatever reads it back from history.
    val onDitWidthChange: (Float) -> Unit = parameterState::onDitWidthChange
    val onDitHeightChange: (Float) -> Unit = parameterState::onDitHeightChange
    val onDenoiseStrengthChange: (Float) -> Unit = parameterState::onDenoiseStrengthChange
    val onSeedChange: (String) -> Unit = parameterState::onSeedChange
    promptField.onTextCommitted = { saveAllFields() }
    negativePromptField.onTextCommitted = { saveAllFields() }

    PromptTokenCountEffect(promptField, backendReady = backendReady, backendHost = backendHost)
    PromptTokenCountEffect(negativePromptField, backendReady = backendReady, backendHost = backendHost)

    val onBatchCountsChange: (Float) -> Unit = parameterState::onBatchCountsChange

    fun processSelectedImage(uri: Uri) {
        imageUriForCrop = uri
        showCropScreen = true
    }

    @Suppress("UnusedParameter") // base64String from the crop screen is re-derived below
    fun handleCropComplete(base64String: String, bitmap: Bitmap, rect: AndroidRect) {
        showCropScreen = false
        val sourceUri = imageUriForCrop
        selectedImageUri = sourceUri
        imageUriForCrop = null
        hasOriginalImageForStitch = true

        // CropImageScreen reports the exact integer crop rectangle in its
        // decoded bitmap's coordinate space and crops that region itself.
        // Re-crop the same rectangle from the full-resolution source through
        // BitmapRegionDecoder so the uploaded patch keeps the original's detail
        // (the crop screen decodes a working copy capped at 4096 px on the long
        // side), and fall back to the supplied bitmap if that region decode
        // fails. The rectangle is clamped to the original bounds and the clamped
        // value is saved so stitching later paints to the exact same pixels we
        // cropped from.
        scope.launch(Dispatchers.IO) {
            try {
                base64EncodeDone = false
                val aspectTarget =
                    computeAspectTargetSize(model?.usesFixedCanvas == true, aspectRatio)
                val targetW = aspectTarget?.first ?: currentWidth
                val targetH = aspectTarget?.second ?: currentHeight

                var clampedRect = rect
                val freshCropped: Bitmap? = try {
                    sourceUri?.let { uri ->
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            @Suppress("DEPRECATION")
                            val decoder = BitmapRegionDecoder.newInstance(input, false)
                                ?: throw IllegalStateException(
                                    "BitmapRegionDecoder.newInstance returned null",
                                )
                            try {
                                val safeLeft = rect.left.coerceAtLeast(0)
                                val safeTop = rect.top.coerceAtLeast(0)
                                val safeRight = rect.right.coerceAtMost(decoder.width)
                                val safeBottom = rect.bottom.coerceAtMost(decoder.height)
                                if (safeRight > safeLeft && safeBottom > safeTop) {
                                    val region = snapInpaintCropRect(
                                        rect = AndroidRect(safeLeft, safeTop, safeRight, safeBottom),
                                        imageWidth = decoder.width,
                                        imageHeight = decoder.height,
                                        tolerance = (2f * context.resources.displayMetrics.density)
                                            .roundToInt().coerceAtLeast(1),
                                    )
                                    clampedRect = region
                                    decoder.decodeRegion(region, BitmapFactory.Options())
                                } else {
                                    null
                                }
                            } finally {
                                decoder.recycle()
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.w(
                        "ModelRunScreen",
                        "BitmapRegionDecoder failed, falling back to crop bitmap: ${e.message}",
                    )
                    null
                }

                val sourceBitmap = freshCropped ?: bitmap

                val scaled = withContext(Dispatchers.Default) {
                    if (sourceBitmap.width != targetW || sourceBitmap.height != targetH) {
                        sourceBitmap.scale(targetW, targetH)
                    } else {
                        sourceBitmap
                    }
                }

                val needsPad =
                    scaled.width != currentWidth || scaled.height != currentHeight
                val payload = if (needsPad) {
                    bitmapToBase64Png(padBitmapToCanvas(scaled, currentWidth, currentHeight))
                } else {
                    bitmapToBase64Png(scaled)
                }

                withContext(Dispatchers.Main) {
                    cropRect = clampedRect
                    croppedBitmap = scaled
                    drawingOverlayBitmap = null
                }

                val tmpFile = File(context.filesDir, "tmp.txt")
                tmpFile.writeText(payload)
                base64EncodeDone = true
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        msgSaveFailed.format(e.message ?: msgUnknownError),
                        Toast.LENGTH_SHORT,
                    ).show()
                    selectedImageUri = null
                    croppedBitmap = null
                    drawingOverlayBitmap = null
                    cropRect = null
                    hasOriginalImageForStitch = false
                }
            }
        }
    }

    fun handleInpaintComplete(
        maskBase64: String,
        maskBmp: Bitmap,
        pathHistory: List<PathData>,
        maskInverted: Boolean,
    ) {
        showInpaintScreen = false
        isInpaintMode = true
        maskBitmap = maskBmp
        savedPathHistory = pathHistory
        savedMaskInverted = maskInverted

        scope.launch(Dispatchers.IO) {
            try {
                // The mask comes back at target size (matching the cropped image fed
                // into InpaintScreen). For SDXL aspect-pad mode we re-encode after
                // padding to currentWidth x currentHeight so it lines up with the
                // padded image upload.
                val needsPad = maskBmp.width != currentWidth || maskBmp.height != currentHeight
                val payload = if (needsPad) {
                    bitmapToBase64Png(padBitmapToCanvas(maskBmp, currentWidth, currentHeight))
                } else {
                    maskBase64
                }
                val maskFile = File(context.filesDir, "mask.txt")
                maskFile.writeText(payload)

                withContext(Dispatchers.Main) {
                    base64EncodeDone = true
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        context,
                        msgSaveFailed.format(e.message ?: msgUnknownError),
                        Toast.LENGTH_SHORT,
                    ).show()
                    isInpaintMode = false
                    maskBitmap = null
                    savedPathHistory = null
                    savedMaskInverted = false
                }
            }
        }
    }

    fun sendBitmapToImg2img(bitmap: Bitmap) {
        scope.launch {
            val ready = try {
                base64EncodeDone = false
                val aspectTarget = computeAspectTargetSize(model?.usesFixedCanvas == true, aspectRatio)
                val targetW = aspectTarget?.first ?: currentWidth
                val targetH = aspectTarget?.second ?: currentHeight

                // 1) Center-crop+scale the source to (targetW, targetH).
                // 2) If aspect padding is in effect, pad up to (currentWidth, currentHeight).
                val resized = withContext(Dispatchers.Default) {
                    val srcRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
                    val dstRatio = targetW.toFloat() / targetH.toFloat()
                    val centerCropped = if (kotlin.math.abs(srcRatio - dstRatio) < 1e-3f) {
                        bitmap
                    } else {
                        val (cropW, cropH) = if (srcRatio > dstRatio) {
                            Pair((bitmap.height * dstRatio).toInt(), bitmap.height)
                        } else {
                            Pair(bitmap.width, (bitmap.width / dstRatio).toInt())
                        }
                        val cx = (bitmap.width - cropW) / 2
                        val cy = (bitmap.height - cropH) / 2
                        Bitmap.createBitmap(bitmap, cx, cy, cropW, cropH)
                    }
                    val scaled =
                        if (centerCropped.width != targetW || centerCropped.height != targetH) {
                            centerCropped.scale(targetW, targetH)
                        } else {
                            centerCropped.copy(Bitmap.Config.ARGB_8888, false)
                        }
                    scaled
                }

                val displayBitmap = resized
                val uploadBitmap =
                    if (resized.width != currentWidth || resized.height != currentHeight) {
                        padBitmapToCanvas(resized, currentWidth, currentHeight)
                    } else {
                        resized
                    }

                val base64String = withContext(Dispatchers.IO) {
                    bitmapToBase64Png(uploadBitmap)
                }

                withContext(Dispatchers.IO) {
                    File(context.filesDir, "tmp.txt").writeText(base64String)
                }

                croppedBitmap = displayBitmap
                drawingOverlayBitmap = null
                cropRect = AndroidRect(0, 0, displayBitmap.width, displayBitmap.height)
                selectedImageUri = Uri.fromFile(File(context.filesDir, "tmp.txt"))
                hasOriginalImageForStitch = false
                base64EncodeDone = true
                true
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    msgImg2imgFailed.format(e.message ?: msgUnknownError),
                    Toast.LENGTH_SHORT,
                ).show()
                base64EncodeDone = false
                selectedImageUri = null
                croppedBitmap = null
                drawingOverlayBitmap = null
                cropRect = null
                hasOriginalImageForStitch = false
                false
            }

            if (ready) {
                try {
                    pagerState.animateScrollToPage(0)
                } catch (_: kotlinx.coroutines.CancellationException) {
                    // Animation interrupted by another scroll — img2img data is already set, ignore
                }
            }
        }
    }

    // Runs tiled img2img ("ultrafix") over the currently displayed (upscaled)
    // bitmap at its full resolution, using the prompt-page parameters. The
    // base image goes through its own file so a pending img2img selection in
    // tmp.txt is left untouched.
    fun startUltrafix() {
        val bmp = resultFlow.state.currentImage ?: return
        val tileSize = maxOf(currentWidth, currentHeight)
        val totalSteps = ultrafixSteps.roundToInt()
        // Derive the strength that makes the backend run exactly the chosen
        // number of denoise steps (clamped to the total).
        val ultrafixDenoiseStrength = ultrafixDenoiseStrength(ultrafixDenoiseSteps, totalSteps)
        // When quality-denoise is on (default), UltraFix runs on neutral quality
        // tags instead of the prompt-page prompt; off uses the box prompt.
        val ultrafixPrompt =
            if (ultrafixQualityDenoise) GenerationDefaults.ULTRAFIX_QUALITY_PROMPT else promptField.text
        resultFlow.beginUltrafixPreparation()
        generationParamsTmp = GenerationParameters(
            steps = totalSteps,
            cfg = cfg,
            seed = 0,
            // Record the prompt UltraFix actually ran with (quality tags when
            // the toggle is on), so history reflects what produced the result.
            prompt = ultrafixPrompt,
            negativePrompt = negativePromptField.text,
            generationTime = "",
            width = bmp.width,
            height = bmp.height,
            runOnCpu = false,
            denoiseStrength = ultrafixDenoiseStrength,
            useOpenCL = false,
            scheduler = scheduler,
        )
        batchGenerationJob = coroutineScope.launch {
            // The progress card lives on the prompt page; bring it into view.
            try {
                pagerState.animateScrollToPage(0)
            } catch (_: kotlinx.coroutines.CancellationException) {
                // Scroll interrupted by another gesture; the run still starts.
            }
            val started = try {
                withContext(Dispatchers.IO) {
                    File(context.filesDir, "ultrafix.txt").writeText(bitmapToBase64Jpeg(bmp))
                }
                resultFlow.markUltrafixPending()
                val intent = Intent(context, BackgroundGenerationService::class.java).apply {
                    putExtra("prompt", ultrafixPrompt)
                    putExtra("negative_prompt", negativePromptField.text)
                    putExtra("steps", totalSteps)
                    putExtra("cfg", cfg)
                    seed.toLongOrNull()?.let { putExtra("seed", it) }
                    putExtra("width", bmp.width)
                    putExtra("height", bmp.height)
                    putExtra("effective_width", bmp.width)
                    putExtra("effective_height", bmp.height)
                    putExtra("denoise_strength", ultrafixDenoiseStrength)
                    putExtra("scheduler", scheduler)
                    putExtra("ultrafix", true)
                    putExtra("ultrafix_tile_size", tileSize)
                    putExtra("backend_host", backendHost)
                }
                context.startForegroundService(intent)
                true
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                resultFlow.clearPendingUltrafix()
                Toast.makeText(
                    context,
                    msgUltrafixFailed.format(e.message ?: "Unknown error"),
                    Toast.LENGTH_SHORT,
                ).show()
                false
            } finally {
                resultFlow.finishUltrafixPreparation()
            }
            if (!started) return@launch

            // Same teardown as the batch loop: wait for the terminal state and
            // the service stop, then clear the running flag so the prompt-page
            // progress card doesn't linger at 0%.
            BackgroundGenerationService.generationState.first { state ->
                state is GenerationState.Complete || state is GenerationState.Error
            }
            withTimeoutOrNull(5000L) {
                BackgroundGenerationService.isServiceRunning.first { !it }
            }
            BackgroundGenerationService.resetState()
            isRunning = false
        }
    }

    // Appends to the current reference set, so references can be picked in
    // several rounds. There is deliberately no count limit: each reference
    // lengthens the DiT sequence, and how many fit is left to the user.
    fun processEditReferences(uris: List<Uri>) {
        val existing = editReferenceImages.map { it.uri }.toSet()
        val selected = uris.distinct().filterNot { it in existing }
        if (selected.isEmpty() || editReferencesLoading) return
        scope.launch {
            editReferencesLoading = true
            try {
                val decoded = withContext(Dispatchers.IO) {
                    selected.map { uri ->
                        val source = ImageDecoder.createSource(context.contentResolver, uri)
                        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                            val maxPixels = 1024L * 1024L
                            val pixels = info.size.width.toLong() * info.size.height
                            if (pixels > maxPixels) {
                                val scale = sqrt(maxPixels.toDouble() / pixels)
                                decoder.setTargetSize(
                                    (info.size.width * scale).roundToInt().coerceAtLeast(1),
                                    (info.size.height * scale).roundToInt().coerceAtLeast(1),
                                )
                            }
                        }
                        EditReferenceSelection(
                            uri = uri,
                            bitmap = bitmap,
                            // Reference conditioning is VAE-encoded rather than
                            // pasted back pixel-for-pixel, so high-quality JPEG
                            // keeps the payloads small without visible cost.
                            base64 = bitmapToBase64Jpeg(bitmap, 95),
                        )
                    }
                }
                editReferenceImages.addAll(decoded)
            } catch (e: Exception) {
                Toast.makeText(
                    context,
                    msgSaveFailed.format(e.message ?: msgUnknownError),
                    Toast.LENGTH_SHORT,
                ).show()
            } finally {
                editReferencesLoading = false
            }
        }
    }

    fun removeEditReference(index: Int) {
        if (index in editReferenceImages.indices) editReferenceImages.removeAt(index)
    }

    // Drops only the native-edit base image (and its mask), keeping references.
    fun clearBaseImageState() {
        selectedImageUri = null
        croppedBitmap = null
        drawingOverlayBitmap = null
        maskBitmap = null
        isInpaintMode = false
        cropRect = null
        savedPathHistory = null
        savedMaskInverted = false
        base64EncodeDone = false
        hasOriginalImageForStitch = false
    }

    // A DiT base image is cropped to the exact output size, so any size change
    // (sliders, imported params, restored preferences) invalidates it and its
    // mask; the user has to crop again. References have no size tie and stay.
    LaunchedEffect(currentWidth, currentHeight) {
        val base = croppedBitmap
        if (model?.isDit == true && base != null &&
            (base.width != currentWidth || base.height != currentHeight)
        ) {
            clearBaseImageState()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        PickVisualMedia(),
    ) { uri ->
        uri?.let { processSelectedImage(it) }
    }

    val editPhotoPickerLauncher = rememberLauncherForActivityResult(
        PickMultipleVisualMedia(),
    ) { uris -> processEditReferences(uris) }

    val editContentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetMultipleContents(),
    ) { uris -> processEditReferences(uris) }

    val contentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let { processSelectedImage(it) }
    }

    val requestStoragePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            contentPickerLauncher.launch("image/*")
        } else {
            Toast.makeText(
                context,
                msgMediaPermissionHint,
                Toast.LENGTH_SHORT,
            ).show()
        }
    }

    fun onAddEditReferencesClick() {
        if (Build.VERSION.SDK_INT >= 33) {
            editPhotoPickerLauncher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
        } else {
            editContentPickerLauncher.launch("image/*")
        }
    }

    fun onSelectImageClick() {
        when {
            // Android 13+
            Build.VERSION.SDK_INT >= 33 -> {
                // PhotoPicker API
                photoPickerLauncher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
            }

            // Android 12-
            else -> {
                when {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_EXTERNAL_STORAGE,
                    ) == PackageManager.PERMISSION_GRANTED -> {
                        contentPickerLauncher.launch("image/*")
                    }

                    else -> {
                        requestStoragePermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                }
            }
        }
    }

    fun handleSaveImage(context: Context, bitmap: Bitmap, onSuccess: () -> Unit, onError: (String) -> Unit) {
        if (!checkStoragePermission(context)) {
            onError("need storage permission to save image")
            return
        }

        val snapshot = resultFlow.state.sourceSnapshot
        val shouldStitch = resultFlow.state.shouldStitchOnSave

        coroutineScope.launch {
            if (shouldStitch) {
                withContext(Dispatchers.IO) {
                    try {
                        val originalBitmap =
                            context.contentResolver.openInputStream(snapshot.selectedImageUri!!)!!
                                .use { BitmapFactory.decodeStream(it) }

                        val mutableOriginal =
                            originalBitmap.copy(Bitmap.Config.ARGB_8888, true)

                        snapshot.drawingOverlayBitmap?.let { drawing ->
                            drawImageOverlay(mutableOriginal, drawing, snapshot.cropRect!!)
                        }

                        val rectW = snapshot.cropRect!!.width()
                        val rectH = snapshot.cropRect!!.height()
                        val resizedPatch = bitmap.scale(rectW, rectH)

                        // Feather-blend along the mask instead of pasting the
                        // whole rectangle: the patch's unmasked pixels went
                        // through a resample round trip and differ subtly from
                        // the original, which shows up as a square seam.
                        drawInpaintPatch(
                            target = mutableOriginal,
                            patch = resizedPatch,
                            mask = snapshot.maskBitmap,
                            left = snapshot.cropRect!!.left,
                            top = snapshot.cropRect!!.top,
                        )

                        saveImage(
                            context = context,
                            bitmap = mutableOriginal,
                            onSuccess = onSuccess,
                            onError = onError,
                        )
                    } catch (e: Exception) {
                        withContext(Dispatchers.Main) {
                            onError("Failed to create composite image: ${e.localizedMessage}")
                        }
                    }
                }
            } else {
                saveImage(
                    context = context,
                    bitmap = bitmap,
                    onSuccess = onSuccess,
                    onError = onError,
                )
            }
        }
    }

    fun cleanup() {
        try {
            resultFlow.clearResultForCleanup()
            BackgroundGenerationService.stop(context)
            if (isRemote) {
                // Ask the host to unload its backend, mirroring the local
                // teardown semantics (leaving the screen releases the model).
                // Scoped to this model id: the host ignores the stop if a
                // newer selection (e.g. the next screen's model) has landed
                // first, so a delayed stop can never kill it.
                remoteRepository.stopHostBackendAsync(modelId)
            } else {
                // Use an explicit STOP command instead of stopService(): when the
                // backend was just started, its Service may not have reached
                // onCreate yet, and stopService() on a not-yet-running Service is a
                // no-op that would leak the native process. Routing through
                // onStartCommand(ACTION_STOP) guarantees the stop is honored after
                // the pending start, mirroring BackgroundGenerationService.stop().
                val backendServiceIntent = Intent(context, BackendService::class.java)
                    .setAction(BackendService.ACTION_STOP)
                context.startForegroundService(backendServiceIntent)
            }
            isRunning = false
            progress = 0f
            errorMessage = null
            currentBatchIndex = 0
            generationStartTime = null
            BackgroundGenerationService.resetState()
            coroutineScope.launch {
                pagerState.scrollToPage(0)
            }
            parameterState.cancelPendingSaveAll()
            batchGenerationJob?.cancel()
        } catch (e: Exception) {
            Log.e("ModelRunScreen", "error", e)
        }
    }

    fun handleExit() {
        cleanup()
        BackgroundGenerationService.clearCompleteState()
        navController.popBackStackIfResumed()
    }

    // Stops the in-flight generation (single or batch) but keeps the backend
    // and the screen alive, so the user can immediately generate again.
    fun interruptGeneration() {
        batchGenerationJob?.cancel()
        batchGenerationJob = null
        BackgroundGenerationService.stop(context)
        BackgroundGenerationService.resetState()
        resultFlow.onGenerationInterrupted()
        isRunning = false
        progress = 0f
        currentBatchIndex = 0
        generationStartTime = null
        Toast.makeText(
            context,
            msgGenerationInterrupted,
            Toast.LENGTH_SHORT,
        ).show()
    }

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
            // Safety net for paths that bypass handleExit() (e.g. predictive back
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
            availableResolutions = allResolutions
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
            hasInitialized = true
        }
    }

    LaunchedEffect(hasInitialized) {
        if (hasInitialized) {
            if (isRemote) {
                // Ask the host to start (or keep serving) this model, and only
                // then kick off the health check (via the restart trigger):
                // polling in parallel could see the host still Ready on a
                // previous selection.
                val ok = remoteClient?.selectModel(modelId, currentWidth, currentHeight)
                    ?: false
                if (ok) {
                    backendRestartTrigger++
                } else {
                    isCheckingBackend = false
                    errorMessage = msgRemoteSelectFailed
                }
            } else {
                // Always declare the target; BackendService reconciles idempotently
                // (reuses a live process for the same model, restarts otherwise).
                // Reading the shared backendState here to decide would race with the
                // previous screen's still-pending stop and could skip the start.
                val intent = Intent(context, BackendService::class.java).apply {
                    putExtra("modelId", model?.id)
                    putExtra("backendType", model?.backendType)
                    putExtra("width", currentWidth)
                    putExtra("height", currentHeight)
                    putExtra("use_opencl", useOpenCL)
                }
                context.startForegroundService(intent)
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_DESTROY -> {
                    cleanup()
                }

                else -> {}
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            cleanup()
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

    LaunchedEffect(serviceState) {
        when (val state = serviceState) {
            is GenerationState.Progress -> {
                if (generationStartTime == null) {
                    generationStartTime = System.currentTimeMillis()
                }
                progress = state.progress
                isRunning = true
                resultFlow.onProgressIntermediate(state.intermediateImage)
            }

            is GenerationState.Complete -> {
                resultFlow.clearIntermediateImage()
                withContext(Dispatchers.Main) {
                    Log.d("ModelRunScreen", "update bitmap")

                    state.seed?.let { returnedSeed = it }
                    progress = 0f

                    val genTime = generationStartTime?.let { startTime ->
                        formatGenerationDuration(System.currentTimeMillis() - startTime)
                    }
                    val snapshot = ResultSourceSnapshot<Bitmap, Uri, AndroidRect>(
                        isInpaintMode = isInpaintMode,
                        selectedImageUri = selectedImageUri,
                        cropRect = cropRect,
                        maskBitmap = if (isInpaintMode) maskBitmap else null,
                        drawingOverlayBitmap = drawingOverlayBitmap,
                        hasOriginalImage = hasOriginalImageForStitch,
                    )
                    val newParams = resultFlow.onGenerationCompleted(
                        bitmap = state.bitmap,
                        bitmapWidth = state.bitmap.width,
                        bitmapHeight = state.bitmap.height,
                        template = generationParamsTmp,
                        seed = returnedSeed,
                        generationTime = genTime,
                        runOnCpu = model?.runOnCpu ?: false,
                        modelId = modelId,
                        supportsReferenceEditing = supportsReferenceEditing,
                        hasEditReferences = editReferenceImages.isNotEmpty(),
                        snapshot = snapshot,
                    )
                    val wasUltrafix = newParams.mode == GenerationMode.ULTRAFIX

                    // Save to disk and update history list. The saved item's id is
                    // forwarded to the holder so handleSaveImage can later confirm
                    // the user is still looking at this generation (and not a
                    // different history thumbnail).
                    coroutineScope.launch(Dispatchers.IO) {
                        val savedItem = historyManager.saveGeneratedImage(
                            modelId = modelId,
                            bitmap = state.bitmap,
                            params = newParams,
                            mode = newParams.mode,
                        )
                        if (savedItem != null) {
                            withContext(Dispatchers.Main) {
                                // An ultrafix result is a standalone image, not a
                                // stitchable inpaint patch.
                                resultFlow.onGeneratedImagePersisted(
                                    savedId = savedItem.id,
                                    wasUltrafix = wasUltrafix,
                                )
                            }
                        }
                    }

                    Log.d(
                        "ModelRunScreen",
                        "params update: ${newParams.steps}, ${newParams.cfg}",
                    )

                    generationStartTime = null

                    if (pagerState.currentPage == 0 && !showAdvancedSettings) {
                        try {
                            pagerState.animateScrollToPage(1)
                        } finally {
                            BackgroundGenerationService.markBitmapConsumed()
                        }
                    } else {
                        BackgroundGenerationService.markBitmapConsumed()
                    }
                }
            }

            is GenerationState.Error -> {
                resultFlow.onGenerationError()
                errorMessage = state.message
                isRunning = false
                progress = 0f
                generationStartTime = null
            }

            else -> {
                isRunning = false
                progress = 0f
            }
        }
    }

    // Only intercept back while a generation is running: back then offers to
    // interrupt the generation and stays on the screen (a second back exits).
    // In idle state the predictive back gesture can show NavHost's peek of
    // the previous destination.
    if (isRunning) {
        BackHandler { showInterruptDialog = true }
    }

    if (showInterruptDialog) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.interrupt_generation),
            text = stringResource(R.string.interrupt_generation_hint),
            onConfirm = {
                showInterruptDialog = false
                interruptGeneration()
            },
            onDismiss = { showInterruptDialog = false },
        )
    }
    if (showOpenCLWarningDialog) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.gpu_runtime_warning_title),
            text = stringResource(R.string.opencl_warning),
            onConfirm = {
                showOpenCLWarningDialog = false
                parameterState.onUseOpenClChange(true)
            },
            onDismiss = { showOpenCLWarningDialog = false },
        )
    }

    if (showCustomAspectRatioDialog) {
        CustomAspectRatioDialog(
            onConfirm = { newRatio ->
                if (parameterState.applyAspectRatio(newRatio)) {
                    clearImg2imgState()
                }
                showCustomAspectRatioDialog = false
            },
            onDismiss = { showCustomAspectRatioDialog = false },
        )
    }

    if (showResolutionChangeDialog && pendingResolution != null) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.switch_resolution),
            text = stringResource(R.string.switch_resolution_hint),
            onConfirm = {
                pendingResolution?.let { resolution ->
                    // Check aspect ratio change
                    val oldRatio =
                        if (currentHeight > 0) currentWidth.toFloat() / currentHeight.toFloat() else 1f
                    val newRatio =
                        if (resolution.height >
                            0
                        ) {
                            resolution.width.toFloat() / resolution.height.toFloat()
                        } else {
                            1f
                        }

                    if (kotlin.math.abs(oldRatio - newRatio) > 0.01f) {
                        clearImg2imgState()
                    }

                    parameterState.applyResolution(
                        resolution.width,
                        resolution.height,
                    )
                    if (isRemote) {
                        // The host's BackendService reconciles the new
                        // resolution into a restart on its own. The health
                        // check only passes once the host reports the new
                        // resolution, so triggering it alongside the in-flight
                        // select is safe.
                        isCheckingBackend = true
                        backendReady = false
                        scope.launch {
                            val ok = remoteClient?.selectModel(
                                modelId,
                                resolution.width,
                                resolution.height,
                            ) ?: false
                            if (!ok) {
                                isCheckingBackend = false
                                errorMessage = msgRemoteSelectFailed
                            }
                        }
                        backendRestartTrigger++
                    } else {
                        model?.let { m ->
                            val serviceIntent =
                                Intent(context, BackendService::class.java).apply {
                                    action = BackendService.ACTION_RESTART
                                    putExtra("modelId", modelId)
                                    putExtra("backendType", m.backendType)
                                    putExtra("width", resolution.width)
                                    putExtra("height", resolution.height)
                                }
                            context.startForegroundService(serviceIntent)
                            isCheckingBackend = true
                            backendReady = false
                            backendRestartTrigger++
                        }
                    }
                }
                showResolutionChangeDialog = false
                pendingResolution = null
                showAdvancedSettings = false
            },
            onDismiss = {
                showResolutionChangeDialog = false
                pendingResolution = null
            },
        )
    }

    if (showResetConfirmDialog) {
        ModelRunConfirmDialog(
            title = stringResource(R.string.reset),
            text = stringResource(R.string.reset_hint),
            destructiveConfirm = true,
            onConfirm = {
                parameterState.applyResetDefaults(
                    defaults = model?.defaults ?: GenerationDefaults.GLOBAL,
                    usesFixedCanvas = model?.usesFixedCanvas == true,
                    runOnCpu = model?.runOnCpu == true,
                    isDit = model?.isDit == true,
                )
                showResetConfirmDialog = false
            },
            onDismiss = { showResetConfirmDialog = false },
        )
    }

    // Local mode reads the shared BackendService state; remote mode polls the
    // host's /status endpoint plus its generation port's /health. Remote Ready
    // additionally requires the host's (model, width, height) to match this
    // screen's current config, so a process left over from an older
    // resolution can never be mistaken for ready.
    suspend fun awaitBackendReady() {
        if (isRemote) {
            val client = remoteClient
            if (client == null) {
                isCheckingBackend = false
                errorMessage = msgBackendFailed
                return
            }
            checkRemoteBackendHealth(
                client = client,
                expectedModelId = modelId,
                expectedWidth = currentWidth,
                expectedHeight = currentHeight,
                onHealthy = {
                    isCheckingBackend = false
                    backendReady = true
                },
                onUnhealthy = {
                    isCheckingBackend = false
                    errorMessage = msgBackendFailed
                },
            )
        } else {
            checkBackendHealth(
                backendState = BackendService.backendState,
                servingModelId = BackendService.servingModelId,
                expectedModelId = modelId,
                onHealthy = {
                    isCheckingBackend = false
                    backendReady = true
                },
                onUnhealthy = {
                    isCheckingBackend = false
                    errorMessage = msgBackendFailed
                },
            )
        }
    }

    // Remote mode starts its health check only after /select has been sent
    // (in the hasInitialized effect); checking in parallel could see the host
    // still Ready on a previous model and race the switch.
    LaunchedEffect(Unit) {
        if (!isRemote) {
            awaitBackendReady()
        }
    }

    LaunchedEffect(backendRestartTrigger) {
        if (backendRestartTrigger > 0) {
            delay(500)
            awaitBackendReady()
        }
    }

    // === Page Composable Functions ===
    @Composable
    fun PromptPage() {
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
                visible = resultState.intermediateImage == null,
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
                                                    showReferenceEditMenu = true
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
                                            onDismissRequest = { showReferenceEditMenu = false },
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text(stringResource(R.string.flux_base_image)) },
                                                leadingIcon = {
                                                    Icon(Icons.Default.Image, contentDescription = null)
                                                },
                                                onClick = {
                                                    showReferenceEditMenu = false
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
                                                enabled = !editReferencesLoading,
                                                onClick = {
                                                    showReferenceEditMenu = false
                                                    onAddEditReferencesClick()
                                                },
                                            )
                                        }
                                    }
                                }
                                TextButton(
                                    onClick = { showAdvancedSettings = true },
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
                            if (showAdvancedSettings) {
                                AdvancedSettingsDialog(
                                    isSdxl = model?.usesFixedCanvas == true,
                                    isDit = model?.isDit == true,
                                    onDitWidthChange = onDitWidthChange,
                                    onDitHeightChange = onDitHeightChange,
                                    runOnCpu = model?.runOnCpu ?: false,
                                    useImg2img = useImg2img,
                                    isRunning = isRunning,
                                    aspectRatio = aspectRatio,
                                    availableResolutions = availableResolutions,
                                    currentWidth = currentWidth,
                                    currentHeight = currentHeight,
                                    scheduler = scheduler,
                                    steps = steps,
                                    cfg = cfg,
                                    useOpenCL = useOpenCL,
                                    batchCounts = batchCounts,
                                    denoiseStrength = denoiseStrength,
                                    seed = seed,
                                    returnedSeed = returnedSeed,
                                    onAspectRatioSelected = { ratio ->
                                        if (!isRunning && parameterState.applyAspectRatio(ratio)) {
                                            clearImg2imgState()
                                        }
                                    },
                                    onCustomAspectRatioClick = {
                                        if (!isRunning) {
                                            showCustomAspectRatioDialog = true
                                        }
                                    },
                                    onResolutionSelected = { resolution ->
                                        if (!isRunning &&
                                            (
                                                resolution.width != currentWidth ||
                                                    resolution.height != currentHeight
                                                )
                                        ) {
                                            pendingResolution = resolution
                                            showResolutionChangeDialog = true
                                        }
                                    },
                                    onSchedulerChange = parameterState::onSchedulerChange,
                                    onStepsChange = onStepsChange,
                                    onCfgChange = onCfgChange,
                                    onSizeChange = onSizeChange,
                                    onCpuSelected = { parameterState.onUseOpenClChange(false) },
                                    onGpuSelected = { showOpenCLWarningDialog = true },
                                    onBatchCountsChange = onBatchCountsChange,
                                    onDenoiseStrengthChange = onDenoiseStrengthChange,
                                    onSeedChange = onSeedChange,
                                    onUseLastSeed = { parameterState.onUseLastSeed(returnedSeed) },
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
                                                hasBaseImage = selectedImageUri != null,
                                                hasEditReferences = editReferenceImages.isNotEmpty(),
                                                isInpaintMode = isInpaintMode,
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
                                    onReset = { showResetConfirmDialog = true },
                                    onDismiss = { showAdvancedSettings = false },
                                )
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
                            onApplyPreset = { preset -> applyPreset(preset) },
                        )

                        ParameterSummaryChips(
                            isFixedCanvas = model?.usesFixedCanvas == true,
                            aspectRatio = aspectRatio,
                            width = currentWidth,
                            height = currentHeight,
                            steps = steps.roundToInt(),
                            cfg = cfg,
                            batchCounts = batchCounts,
                            denoiseStrength = denoiseStrength,
                            useImg2img = useImg2img,
                            seed = seed,
                            scheduler = scheduler,
                            enabled = !isRunning,
                            onChipClick = { field ->
                                if (field == QuickParameterField.SIZE) {
                                    showAdvancedSettings = true
                                } else {
                                    quickEditField = field
                                }
                            },
                        )

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                resultFlow.clearPendingUltrafix()
                                Log.d(
                                    "ModelRunScreen",
                                    "start generation",
                                )
                                generationParamsTmp = GenerationParameters(
                                    steps = steps.roundToInt(),
                                    cfg = cfg,
                                    seed = 0,
                                    prompt = promptField.text,
                                    negativePrompt = negativePromptField.text,
                                    generationTime = "",
                                    width = currentWidth,
                                    height = currentHeight,
                                    runOnCpu = model?.runOnCpu ?: false,
                                    denoiseStrength = denoiseStrength,
                                    useOpenCL = useOpenCL,
                                    scheduler = scheduler,
                                )

                                Log.d(
                                    "ModelRunScreen",
                                    "start generation batch: $batchCounts times",
                                )

                                // If seed is set, only generate once regardless of batch count
                                val actualBatchCount = effectiveBatchCount(seed, batchCounts)

                                batchGenerationJob = coroutineScope.launch {
                                    // Freeze the selected reference set for the
                                    // whole batch and persist it immediately
                                    // before the first service request. This
                                    // also closes races with rapid thumbnail
                                    // removals rewriting the scratch file.
                                    val editReferencePayloads =
                                        if (supportsReferenceEditing) {
                                            editReferenceImages.map { it.base64 }
                                        } else {
                                            emptyList()
                                        }
                                    val hasReferenceImages = editReferencePayloads.isNotEmpty()
                                    if (hasReferenceImages) {
                                        withContext(Dispatchers.IO) {
                                            val json = JSONArray()
                                            editReferencePayloads.forEach { json.put(it) }
                                            File(context.filesDir, "dit_references.json")
                                                .writeText(json.toString())
                                        }
                                    }
                                    val runner = GenerationBatchRunner(
                                        startBatch = { request, index ->
                                            val batchIntent = Intent(
                                                context,
                                                BackgroundGenerationService::class.java,
                                            ).apply {
                                                request.toServiceExtras(index, backendHost)
                                                    .forEach { (key, value) ->
                                                        when (value) {
                                                            is Int -> putExtra(key, value)
                                                            is Long -> putExtra(key, value)
                                                            is Float -> putExtra(key, value)
                                                            is Boolean -> putExtra(key, value)
                                                            is String -> putExtra(key, value)
                                                            else -> Unit
                                                        }
                                                    }
                                            }
                                            context.startForegroundService(batchIntent)
                                        },
                                        awaitTerminal = {
                                            BackgroundGenerationService.generationState
                                                .first { state ->
                                                    state is GenerationState.Complete ||
                                                        state is GenerationState.Error
                                                }
                                        },
                                        awaitServiceStopped = {
                                            withTimeoutOrNull(5000L) {
                                                BackgroundGenerationService.isServiceRunning
                                                    .first { !it }
                                            }
                                        },
                                        resetServiceState = {
                                            BackgroundGenerationService.resetState()
                                        },
                                    )
                                    runner.run(
                                        count = actualBatchCount,
                                        requestProvider = {
                                            GenerationBatchRequest(
                                                prompt = promptField.text,
                                                negativePrompt = negativePromptField.text,
                                                steps = steps.roundToInt(),
                                                cfg = cfg,
                                                seed = seed.toLongOrNull(),
                                                width = currentWidth,
                                                height = currentHeight,
                                                effectiveWidth = effectiveWidth,
                                                effectiveHeight = effectiveHeight,
                                                denoiseStrength = denoiseStrength,
                                                useOpenCl = useOpenCL,
                                                scheduler = scheduler,
                                                aspectRatio = aspectRatio,
                                                hasReferenceImages = hasReferenceImages,
                                                hasImage = selectedImageUri != null &&
                                                    base64EncodeDone,
                                                hasMask = isInpaintMode && maskBitmap != null,
                                            )
                                        },
                                        onBatchStart = { batchNumber ->
                                            currentBatchIndex = batchNumber
                                            // Refresh the recorded params every
                                            // iteration so edits made during the
                                            // batch apply to the next image.
                                            generationParamsTmp = GenerationParameters(
                                                steps = steps.roundToInt(),
                                                cfg = cfg,
                                                seed = 0,
                                                prompt = promptField.text,
                                                negativePrompt = negativePromptField.text,
                                                generationTime = "",
                                                width = currentWidth,
                                                height = currentHeight,
                                                runOnCpu = model?.runOnCpu ?: false,
                                                denoiseStrength = denoiseStrength,
                                                useOpenCL = useOpenCL,
                                                scheduler = scheduler,
                                            )
                                        },
                                        onFinished = {
                                            currentBatchIndex = 0
                                            isRunning = false
                                            Log.d(
                                                "ModelRunScreen",
                                                "batch finished or interrupted, isRunning reset",
                                            )
                                        },
                                    )
                                }
                            },
                            enabled = canStartGeneration(
                                serviceProgress = serviceState is GenerationState.Progress,
                                isRunning = isRunning,
                                isUpscaling = resultState.isUpscaling,
                                isUltrafixPreparing = resultState.isUltrafixPreparing,
                                backendReady = backendReady,
                                isCheckingBackend = isCheckingBackend,
                                hasPendingImage = selectedImageUri != null,
                                imageEncodeDone = base64EncodeDone,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                        ) {
                            AnimatedContent(
                                targetState = serviceState is GenerationState.Progress ||
                                    resultState.isUpscaling,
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
                onDismiss = { errorMessage = null },
            )
            GenerationProgressCard(
                state = GenerationProgressUiState(
                    visible = isRunning,
                    progress = progress,
                    currentBatchIndex = currentBatchIndex,
                    batchCount = batchCounts,
                    startedAtMillis = generationStartTime,
                    clockMillis = progressClockMillis,
                ),
                intermediatePreview = resultState.intermediateImage,
                onStop = { interruptGeneration() },
            )
            PromptReferenceStrip(
                visible = (selectedImageUri != null && base64EncodeDone) ||
                    editReferenceImages.isNotEmpty() || editReferencesLoading,
                selectedImageUri = selectedImageUri,
                croppedBitmap = croppedBitmap,
                maskBitmap = maskBitmap,
                isInpaintMode = isInpaintMode,
                supportsReferenceEditing = supportsReferenceEditing,
                isRunning = isRunning,
                references = editReferenceImages,
                referencesLoading = editReferencesLoading,
                onRemoveBaseImage = {
                    if (supportsReferenceEditing) {
                        clearBaseImageState()
                    } else {
                        clearImg2imgState()
                    }
                },
                onDrawClick = { showDrawScreen = true },
                onCreateMaskClick = {
                    if (croppedBitmap != null) {
                        showInpaintScreen = true
                    } else {
                        Toast.makeText(
                            context,
                            msgPleaseCropFirst,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                },
                onEditMaskClick = {
                    if (croppedBitmap != null && maskBitmap != null) {
                        showInpaintScreen = true
                    }
                },
                onClearMask = {
                    maskBitmap = null
                    isInpaintMode = false
                    savedPathHistory = null
                    savedMaskInverted = false
                },
                onRemoveReference = { index -> removeEditReference(index) },
                onAddReferencesClick = { onAddEditReferencesClick() },
            )
        }
    }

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
                        if (scrollBehavior.state.collapsedFraction < 0.5f) {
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
                                showInterruptDialog = true
                            } else {
                                handleExit()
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
                                val selected = pagerState.currentPage == index
                                TextButton(
                                    onClick = {
                                        coroutineScope.launch {
                                            focusManager.clearFocus()
                                            pagerState.animateScrollToPage(index)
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
            if (model == null && isRemote && !isCheckingBackend) {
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
                        0 -> PromptPage()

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
                                remoteHasUpscalers = remoteRepository.upscalerPaths.isNotEmpty(),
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
                                    scope.launch(Dispatchers.IO) {
                                        historyManager.setFavorite(id, !current)
                                    }
                                }
                            },
                            onReportClick = resultFlow::onReportClick,
                            onUpscaleClick = resultFlow::openUpscalerDialog,
                            onUltrafixClick = resultFlow::openUltrafixConfirmDialog,
                            onSaveClick = { bitmap ->
                                handleSaveImage(
                                    context = context,
                                    bitmap = bitmap,
                                    onSuccess = {
                                        Toast.makeText(
                                            context,
                                            msgImageSaved,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    onError = { error ->
                                        Toast.makeText(
                                            context,
                                            error,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                )
                            },
                            onPreviewClick = resultFlow::onPreviewClick,
                            onShowParameters = resultFlow::onShowParametersClick,
                            onHistoryThumbClick = { item ->
                                scope.launch {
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
                                coroutineScope.launch {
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
                            onFilterChange = { historyFilter = it },
                            onShowFilterSheet = { showHistoryFilterSheet = true },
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
        if (showCropScreen && imageUriForCrop != null) {
            val aspectTarget = computeAspectTargetSize(model?.usesFixedCanvas == true, aspectRatio)
            val cropW = aspectTarget?.first ?: currentWidth
            val cropH = aspectTarget?.second ?: currentHeight
            CropImageScreen(
                imageUri = imageUriForCrop!!,
                width = cropW,
                height = cropH,
                onCropComplete = { base64String, bitmap, rect ->
                    handleCropComplete(base64String, bitmap, rect)
                },
                onCancel = {
                    showCropScreen = false
                    imageUriForCrop = null
                    selectedImageUri = null
                    hasOriginalImageForStitch = false
                },
            )
        }
        if (showInpaintScreen && croppedBitmap != null) {
            InpaintScreen(
                originalBitmap = croppedBitmap!!,
                existingMaskBitmap = if (isInpaintMode) maskBitmap else null,
                existingPathHistory = savedPathHistory,
                existingMaskInverted = if (isInpaintMode) savedMaskInverted else false,
                onInpaintComplete = { maskBase64, originalBitmap, maskBitmap, pathHistory, maskInverted ->
                    handleInpaintComplete(maskBase64, maskBitmap, pathHistory, maskInverted)
                },
                onCancel = {
                    showInpaintScreen = false
                },
            )
        }
        if (showDrawScreen && croppedBitmap != null) {
            DrawScreen(
                originalBitmap = croppedBitmap!!,
                onDrawingSaved = { sketchedBitmap, drawing ->
                    val previousDrawing = drawingOverlayBitmap
                    val combinedDrawing = withContext(Dispatchers.Default) {
                        mergeDrawingLayers(previousDrawing, drawing)
                    }
                    withContext(Dispatchers.IO) {
                        // Match the upload canvas used by cropping and by the inpaint mask.
                        val upload = padBitmapToCanvas(sketchedBitmap, currentWidth, currentHeight)
                        val payload = bitmapToBase64Png(upload)
                        File(context.filesDir, "tmp.txt").writeText(payload)
                        if (upload !== sketchedBitmap) upload.recycle()
                    }
                    croppedBitmap = sketchedBitmap
                    drawingOverlayBitmap = combinedDrawing
                    showDrawScreen = false
                },
                onNavigateBack = {
                    showDrawScreen = false
                },
            )
        }
    }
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
                pendingReproduceParams = it
                resultFlow.dismissParametersDialog()
                showReproduceParamsDialog = true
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

    quickEditField?.let { field ->
        ParameterQuickEditSheet(
            field = field,
            steps = steps,
            cfg = cfg,
            batchCounts = batchCounts,
            denoiseStrength = denoiseStrength,
            seed = seed,
            returnedSeed = returnedSeed,
            scheduler = scheduler,
            onStepsChange = onStepsChange,
            onCfgChange = onCfgChange,
            onBatchCountsChange = { value -> onBatchCountsChange(value.toFloat()) },
            onDenoiseStrengthChange = onDenoiseStrengthChange,
            onSeedChange = onSeedChange,
            onSchedulerChange = parameterState::onSchedulerChange,
            onDismiss = { quickEditField = null },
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

    if (showHistoryFilterSheet) {
        HistoryFilterSheet(
            initialFilter = historyFilter,
            knownModelIds = knownModelIds,
            knownSchedulers = knownSchedulers,
            knownSizes = knownSizes,
            onApply = {
                historyFilter = it
                showHistoryFilterSheet = false
            },
            onDismiss = { showHistoryFilterSheet = false },
        )
    }

    fun loadHistoryDetailIntoResultAndRun(
        item: HistoryItem,
        fallbackBitmap: Bitmap?,
        onLoaded: () -> Unit,
    ) {
        scope.launch {
            val fullBmp = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(item.imageFile.absolutePath)
            } ?: fallbackBitmap
            if (fullBmp != null) {
                resultFlow.onHistoryResultShown(
                    bitmap = fullBmp,
                    params = item.params,
                    modelId = item.modelId,
                    historyId = item.id,
                )
                historySession.dismissDetail()
                onLoaded()
            }
        }
    }

    // History detail overlay. The click path loads the full-resolution image
    // into the result-page state before launching upscale/ultrafix so preview
    // downsampling never lowers output quality.
    historyState.visibleDetailItem?.let { item ->
        HistoryDetailOverlay(
            item = item,
            detailIdle = !isRunning && resultState.resultActionsIdle,
            modelRunOnCpu = model?.runOnCpu,
            isRemote = isRemote,
            remoteHasUpscalers = remoteRepository.upscalerPaths.isNotEmpty(),
            useImg2img = useImg2img,
            modelIsSdxl = model?.isSdxl == true,
            cfg = cfg,
            canvasWidth = currentWidth,
            canvasHeight = currentHeight,
            onDismiss = historySession::dismissDetail,
            onViewParameters = historySession::showDetailParameters,
            onToggleFavorite = { historySession.toggleDetailFavorite() },
            onUpscale = { fallbackBitmap ->
                loadHistoryDetailIntoResultAndRun(item, fallbackBitmap) {
                    resultFlow.openUpscalerDialog()
                }
            },
            onUltrafix = { fallbackBitmap ->
                loadHistoryDetailIntoResultAndRun(item, fallbackBitmap) {
                    resultFlow.openUltrafixConfirmDialog()
                }
            },
            onSaveToGallery = {
                scope.launch {
                    saveImageFromFile(
                        context = context,
                        sourceFile = item.imageFile,
                        onSuccess = {
                            Toast.makeText(
                                context,
                                msgImageSaved,
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                        onError = { errorMsg ->
                            Toast.makeText(
                                context,
                                errorMsg,
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                }
            },
            onDelete = historySession::requestDeleteDetail,
        )
    }

    // History parameters dialog
    val detailItem = historyState.detailItem
    if (historyState.isDetailParametersVisible && detailItem != null) {
        val params = detailItem.params
        HistoryParametersDialog(
            item = detailItem,
            showImg2imgButton = useImg2img,
            onShare = {
                shareParamsHolder.openShare(params, detailItem.modelId)
            },
            onSendToImg2img = {
                scope.launch {
                    val bmp = withContext(Dispatchers.IO) {
                        BitmapFactory.decodeFile(detailItem.imageFile.absolutePath)
                    }
                    if (bmp != null) {
                        sendBitmapToImg2img(bmp)
                        historySession.dismissDetail()
                    } else {
                        Toast.makeText(
                            context,
                            msgImageLoadFailed,
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            },
            onReproduce = {
                pendingReproduceParams = params
                historySession.dismissDetailParameters()
                showReproduceParamsDialog = true
            },
            onDismiss = historySession::dismissDetailParameters,
        )
    }

    // Reproduce parameters dialog
    if (showReproduceParamsDialog && pendingReproduceParams != null) {
        val params = pendingReproduceParams!!
        ReproduceParametersDialog(
            params = params,
            onApply = { selectedFields ->
                applyReproducedParams(params, selectedFields)

                showReproduceParamsDialog = false
                pendingReproduceParams = null
                historySession.dismissDetail()
                scope.launch {
                    pagerState.animateScrollToPage(0)
                }
            },
            onDismiss = {
                showReproduceParamsDialog = false
                pendingReproduceParams = null
                historySession.dismissDetail()
            },
        )
    }

    // Delete confirmation dialog
    if (historyState.isDetailDeleteConfirmVisible && historyState.detailItem != null) {
        HistoryDeleteConfirmDialog(
            onConfirm = {
                historySession.confirmDetailDelete { success ->
                    Toast.makeText(
                        context,
                        if (success) msgDeleted else msgDeleteFailedMessage,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onDismiss = historySession::dismissDeleteDetailConfirm,
        )
    }

    // Batch save confirmation dialog
    if (historyState.isBatchSaveConfirmVisible && historyState.selectedIds.isNotEmpty()) {
        BatchSaveConfirmDialog(
            selectedCount = historyState.selectedIds.size,
            onConfirm = {
                historySession.confirmBatchSave { outcome ->
                    val message = if (outcome.failed == 0) {
                        resources.getQuantityString(
                            R.plurals.saved_count,
                            outcome.saved,
                            outcome.saved,
                        )
                    } else {
                        msgSavedCountWithFailed.format(outcome.saved, outcome.failed)
                    }
                    Toast.makeText(
                        context,
                        message,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onDismiss = historySession::dismissBatchSaveConfirm,
        )
    }

    // Batch save progress dialog (modal — blocks other interactions)
    if (historyState.isBatchSaving) {
        BatchSaveProgressDialog(
            current = historyState.batchSaveCurrent,
            total = historyState.batchSaveTotal,
        )
    }

    // Batch delete confirmation dialog
    if (historyState.isBatchDeleteConfirmVisible && historyState.selectedIds.isNotEmpty()) {
        BatchDeleteConfirmDialog(
            selectedCount = historyState.selectedIds.size,
            onConfirm = {
                historySession.confirmBatchDelete { outcome ->
                    val message = if (outcome.failedCount == 0) {
                        resources.getQuantityString(
                            R.plurals.deleted_count,
                            outcome.successCount,
                            outcome.successCount,
                        )
                    } else {
                        msgDeletedCountWithFailed.format(outcome.successCount, outcome.failedCount)
                    }
                    Toast.makeText(
                        context,
                        message,
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            },
            onDismiss = historySession::dismissBatchDeleteConfirm,
        )
    }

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

    // Share parameters dialog
    ShareParamsDialogHost(
        state = shareState,
        onUseBase64Changed = shareParamsHolder::onUseBase64Changed,
        onCopied = shareParamsHolder::onShareCopied,
        onDismiss = shareParamsHolder::dismissShare,
    )

    // Import shared parameters dialog
    ImportSharedParamsDialogHost(
        state = shareState,
        onClearClipboardChanged = shareParamsHolder::onClearClipboardOnImportChanged,
        onApply = { selectedFields, clearClipboard ->
            shareParamsHolder.applyPendingImport(selectedFields, clearClipboard) {
                Toast.makeText(
                    context,
                    msgImportApplied,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        },
        onDismiss = shareParamsHolder::dismissPendingImport,
    )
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
