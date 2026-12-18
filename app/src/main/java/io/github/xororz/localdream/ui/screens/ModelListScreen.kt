package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.navigation.NavController
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DitEngine
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.PinnedModels
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.navigation.Screen
import io.github.xororz.localdream.service.ModelDownloadService
import io.github.xororz.localdream.ui.screens.models.ModelCardClickAction
import io.github.xororz.localdream.ui.screens.models.ModelConversionOverlay
import io.github.xororz.localdream.ui.screens.models.ModelDownloadSessionStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelDownloadStatusCard
import io.github.xororz.localdream.ui.screens.models.ModelImportStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelInstallFilterRow
import io.github.xororz.localdream.ui.screens.models.ModelListActionsStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelListCapturedLogsDialogHost
import io.github.xororz.localdream.ui.screens.models.ModelListDownloadConfirmHost
import io.github.xororz.localdream.ui.screens.models.ModelListDownloadServiceEffect
import io.github.xororz.localdream.ui.screens.models.ModelListFilterStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelListHelpDialog
import io.github.xororz.localdream.ui.screens.models.ModelListImportDialogs
import io.github.xororz.localdream.ui.screens.models.ModelListPageIndicator
import io.github.xororz.localdream.ui.screens.models.ModelListPager
import io.github.xororz.localdream.ui.screens.models.ModelListSearchField
import io.github.xororz.localdream.ui.screens.models.ModelListSelectionDialogs
import io.github.xororz.localdream.ui.screens.models.ModelListTabRow
import io.github.xororz.localdream.ui.screens.models.ModelListTopBar
import io.github.xororz.localdream.ui.screens.models.ModelSelectionStateHolder
import io.github.xororz.localdream.ui.screens.models.RemoteModeBanner
import io.github.xororz.localdream.ui.screens.models.coerceInitialModelPage
import io.github.xororz.localdream.ui.screens.models.deriveModelListBuckets
import io.github.xororz.localdream.ui.screens.models.resolveModelCardClick
import io.github.xororz.localdream.ui.screens.models.shouldEnterSelection
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun ModelListScreen(navController: NavController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // String resources hoisted to composable scope (lint: LocalContextGetResourceValueCall).
    val msgUnsupportNpu = stringResource(R.string.unsupport_npu)
    val msgRemoteOffline = stringResource(R.string.remote_banner_offline)

    val downloadSession = remember { ModelDownloadSessionStateHolder() }
    // Pending download confirmation dialog target.
    val actions = remember { ModelListActionsStateHolder() }
    // Selection mode, selected models, pinned ids and rename/delete dialog state.
    val selection = remember { ModelSelectionStateHolder(PinnedModels.get(context)) }
    // Search box + install-status chip state for each model page.
    val filterHolder = remember { ModelListFilterStateHolder() }

    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior =
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    val importState = remember { ModelImportStateHolder() }

    val modelRepository = remember { ModelRepository.getInstance(context) }
    val generationPreferences = remember { GenerationPreferences(context) }
    val upscalerRepository = remember { UpscalerRepository.getInstance(context) }
    val remoteRepository = remember { RemoteRepository.getInstance(context) }
    val inventoryRepository = remember { AssetInventoryRepository.getInstance(context) }
    // Connected-device mode: the list shows the host device's installed
    // models; all local management actions (download/import/delete/rename)
    // are hidden because they would act on this device's storage.
    val remoteActive = remoteRepository.isActive

    var showHelpDialog by remember { mutableStateOf(false) }

    val isFirstLaunch = remember {
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
            .getBoolean("is_first_launch", true)
    }

    LaunchedEffect(Unit) {
        if (isFirstLaunch) {
            showHelpDialog = true
            // Written here instead of inside remember: composition may be
            // discarded, effects only run once it is committed.
            context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
                .edit { putBoolean("is_first_launch", false) }
        }
        modelRepository.ensureLoaded()
        // Re-establish a saved device link and pull a fresh catalog; on
        // failure the offline banner offers a retry.
        remoteRepository.restore()
        if (remoteRepository.isActive) {
            remoteRepository.refresh()
        }
    }

    val listedModels = if (remoteActive) remoteRepository.models else modelRepository.models
    val pinnedIds = selection.pinnedIds
    val buckets = remember(listedModels, pinnedIds) {
        deriveModelListBuckets(listedModels, pinnedIds)
    }

    val tabTitles = listOf(
        stringResource(R.string.cpu_models),
        stringResource(R.string.npu_models),
        stringResource(R.string.dit_models),
    )

    val lastViewedPage = remember {
        val preferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        preferences.getInt("last_viewed_page", 0)
    }

    val pagerState = rememberPagerState(
        initialPage = coerceInitialModelPage(lastViewedPage, tabTitles.size),
        pageCount = { tabTitles.size },
    )

    LaunchedEffect(pagerState.currentPage) {
        val preferences = context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
        preferences.edit { putInt("last_viewed_page", pagerState.currentPage) }
    }

    val ditSupported = remember { DitEngine.isSupportedDevice() }

    ModelListDownloadServiceEffect(
        downloadSession = downloadSession,
        modelRepository = modelRepository,
        snackbarHostState = snackbarHostState,
        scope = scope,
    )

    if (selection.isSelectionMode) {
        BackHandler {
            selection.exitSelection()
        }
    }
    if (showHelpDialog) {
        ModelListHelpDialog(onDismiss = { showHelpDialog = false })
    }

    ModelListCapturedLogsDialogHost(
        context = context,
        snackbarHostState = snackbarHostState,
        scope = scope,
    )

    ModelListImportDialogs(
        context = context,
        importState = importState,
        modelRepository = modelRepository,
        inventoryRepository = inventoryRepository,
        snackbarHostState = snackbarHostState,
        scope = scope,
    )

    ModelListSelectionDialogs(
        context = context,
        selection = selection,
        modelRepository = modelRepository,
        snackbarHostState = snackbarHostState,
        scope = scope,
    )

    ModelListDownloadConfirmHost(
        context = context,
        actions = actions,
        downloadSession = downloadSession,
        generationPreferences = generationPreferences,
        modelRepository = modelRepository,
        scope = scope,
    )

    Scaffold(
        topBar = {
            ModelListTopBar(
                isSelectionMode = selection.isSelectionMode,
                selectedCount = selection.selectedCount,
                allSelectedPinned = selection.allSelectedPinned,
                canRename = selection.renameCandidate != null,
                onExitSelection = { selection.exitSelection() },
                onTogglePin = {
                    val ids = selection.selectedModels.map { it.id }
                    if (selection.allSelectedPinned) {
                        PinnedModels.unpin(context, ids)
                    } else {
                        PinnedModels.pin(context, ids)
                    }
                    selection.finishPinToggle(PinnedModels.get(context))
                },
                onRename = {
                    selection.renameCandidate?.let { selection.requestRename(it) }
                },
                onDelete = { selection.requestDelete() },
                onShowHelp = { showHelpDialog = true },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .nestedScroll(scrollBehavior.nestedScrollConnection),
        ) {
            if (remoteActive) {
                RemoteModeBanner(
                    deviceName = remoteRepository.connection?.deviceName ?: "",
                    online = remoteRepository.online,
                    refreshing = remoteRepository.refreshing,
                    onRefresh = { scope.launch { remoteRepository.refresh() } },
                    onDisconnect = { remoteRepository.disconnect() },
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            val filterState = filterHolder.state
            ModelListSearchField(
                query = filterState.query,
                onQueryChange = { filterHolder.setQuery(it) },
                onClearQuery = { filterHolder.setQuery("") },
            )
            ModelInstallFilterRow(
                selected = filterState.installFilter,
                onSelect = { filterHolder.setInstallFilter(it) },
            )
            val activeDownload = downloadSession.state.toBannerState()
            ModelDownloadStatusCard(
                state = activeDownload,
                onCancel = {
                    activeDownload?.let { active ->
                        val cancelIntent = Intent(context, ModelDownloadService::class.java).apply {
                            action = ModelDownloadService.ACTION_CANCEL_DOWNLOAD
                            putExtra(ModelDownloadService.EXTRA_MODEL_ID, active.modelId)
                        }
                        context.startService(cancelIntent)
                    }
                },
            )
            ModelListTabRow(
                titles = tabTitles,
                selectedPage = pagerState.currentPage,
                onSelectPage = { index ->
                    scope.launch {
                        pagerState.animateScrollToPage(index)
                    }
                },
            )

            ModelListPager(
                pagerState = pagerState,
                buckets = buckets,
                filterState = filterState,
                remoteActive = remoteActive,
                ditSupported = ditSupported,
                isLoaded = modelRepository.isLoaded,
                selectedModels = selection.selectedModels,
                isSelectionMode = selection.isSelectionMode,
                pinnedIds = pinnedIds,
                onArchFilterSelect = { filterHolder.setArchFilter(it) },
                onClearFilters = { filterHolder.clear() },
                onAddCustomModel = { importState.openCustomModelDialog() },
                onAddCustomNpuModel = { importState.openCustomNpuModelDialog() },
                onAddCustomDitModel = { importState.openCustomDitModelDialog() },
                onModelClick = { model ->
                    val action = resolveModelCardClick(
                        model = model,
                        remoteActive = remoteActive,
                        remoteOnline = remoteRepository.online,
                        deviceSupported = if (remoteActive) false else Model.isDeviceSupported(),
                        isSelectionMode = selection.isSelectionMode,
                    )
                    when (action) {
                        ModelCardClickAction.NAVIGATE_REMOTE ->
                            navController.navigate(
                                Screen.ModelRun.createRoute(model.id, remote = true),
                            )

                        ModelCardClickAction.NAVIGATE_LOCAL ->
                            navController.navigate(Screen.ModelRun.createRoute(model.id))

                        ModelCardClickAction.SHOW_REMOTE_OFFLINE ->
                            scope.launch { snackbarHostState.showSnackbar(msgRemoteOffline) }

                        ModelCardClickAction.SHOW_UNSUPPORTED_NPU ->
                            scope.launch { snackbarHostState.showSnackbar(msgUnsupportNpu) }

                        ModelCardClickAction.TOGGLE_SELECTION ->
                            selection.toggleSelection(model)

                        ModelCardClickAction.REQUEST_DOWNLOAD ->
                            actions.requestDownloadConfirm(model)
                    }
                },
                onModelLongClick = { model ->
                    if (shouldEnterSelection(model, remoteActive, selection.isSelectionMode)) {
                        selection.enterSelection(model)
                    }
                },
                modifier = Modifier.weight(1f),
            )

            ModelListPageIndicator(
                pageCount = pagerState.pageCount,
                currentPage = pagerState.currentPage,
            )
        }
    }

    ModelStorageMoveOverlay(onModelsChanged = {
        scope.launch {
            modelRepository.refreshAllModels()
            upscalerRepository.refreshBaseUrl()
            inventoryRepository.refresh()
        }
    })

    ModelConversionOverlay(
        isConverting = importState.state.isConverting,
        conversionProgress = importState.state.conversionProgress,
        extractByteProgress = importState.state.extractByteProgress,
    )
}

internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
    else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}
