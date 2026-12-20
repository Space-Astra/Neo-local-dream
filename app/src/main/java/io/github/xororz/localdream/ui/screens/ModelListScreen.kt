package io.github.xororz.localdream.ui.screens

import android.content.Context
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import io.github.xororz.localdream.ui.screens.models.ModelDownloadSessionStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelImportStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelListActionsStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelListDownloadServiceEffect
import io.github.xororz.localdream.ui.screens.models.ModelListFilterStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelListHomeCardClickHandler
import io.github.xororz.localdream.ui.screens.models.ModelListHomeContent
import io.github.xororz.localdream.ui.screens.models.ModelListHomeDialogHosts
import io.github.xororz.localdream.ui.screens.models.ModelListHomeOverlays
import io.github.xororz.localdream.ui.screens.models.ModelListHomeStartupEffect
import io.github.xororz.localdream.ui.screens.models.ModelListHomeStateHolder
import io.github.xororz.localdream.ui.screens.models.ModelSelectionStateHolder
import io.github.xororz.localdream.ui.screens.models.deriveModelListBuckets
import io.github.xororz.localdream.ui.screens.models.shouldEnterSelection
import io.github.xororz.localdream.ui.screens.models.toggleSelectedPins
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModelListScreen(navController: NavController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // String resources hoisted to composable scope (lint: LocalContextGetResourceValueCall).
    val msgUnsupportNpu = stringResource(R.string.unsupport_npu)
    val msgRemoteOffline = stringResource(R.string.remote_banner_offline)

    val preferences = remember {
        context.getSharedPreferences("app_prefs", Context.MODE_PRIVATE)
    }
    val homeState = remember {
        ModelListHomeStateHolder(
            isFirstLaunch = preferences.getBoolean("is_first_launch", true),
            savedPage = preferences.getInt("last_viewed_page", 0),
        )
    }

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

    ModelListHomeStartupEffect(
        homeState = homeState,
        modelRepository = modelRepository,
        remoteRepository = remoteRepository,
        onFirstLaunchConsumed = {
            preferences.edit { putBoolean("is_first_launch", false) }
        },
    )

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

    val pagerState = rememberPagerState(
        initialPage = homeState.initialPage,
        pageCount = { homeState.pageCount },
    )

    LaunchedEffect(pagerState.currentPage) {
        preferences.edit { putInt("last_viewed_page", pagerState.currentPage) }
    }

    val ditSupported = remember { DitEngine.isSupportedDevice() }

    ModelListDownloadServiceEffect(
        downloadSession = downloadSession,
        modelRepository = modelRepository,
        snackbarHostState = snackbarHostState,
        scope = scope,
    )

    val cardClickHandler = ModelListHomeCardClickHandler(
        localDeviceSupported = { Model.isDeviceSupported() },
        navigateRemote = { modelId ->
            navController.navigate(Screen.ModelRun.createRoute(modelId, remote = true))
        },
        navigateLocal = { modelId ->
            navController.navigate(Screen.ModelRun.createRoute(modelId))
        },
        showRemoteOffline = { scope.launch { snackbarHostState.showSnackbar(msgRemoteOffline) } },
        showUnsupportedNpu = { scope.launch { snackbarHostState.showSnackbar(msgUnsupportNpu) } },
        toggleSelection = selection::toggleSelection,
        requestDownload = actions::requestDownloadConfirm,
    )

    ModelListHomeDialogHosts(
        context = context,
        homeState = homeState,
        selection = selection,
        actions = actions,
        downloadSession = downloadSession,
        generationPreferences = generationPreferences,
        importState = importState,
        inventoryRepository = inventoryRepository,
        modelRepository = modelRepository,
        snackbarHostState = snackbarHostState,
        scope = scope,
    )

    ModelListHomeContent(
        context = context,
        selection = selection,
        filterHolder = filterHolder,
        downloadSession = downloadSession,
        importState = importState,
        snackbarHostState = snackbarHostState,
        scrollBehavior = scrollBehavior,
        remoteActive = remoteActive,
        remoteDeviceName = remoteRepository.connection?.deviceName ?: "",
        remoteOnline = remoteRepository.online,
        remoteRefreshing = remoteRepository.refreshing,
        onRemoteRefresh = { scope.launch { remoteRepository.refresh() } },
        onRemoteDisconnect = { remoteRepository.disconnect() },
        tabTitles = tabTitles,
        pagerState = pagerState,
        buckets = buckets,
        pinnedIds = pinnedIds,
        ditSupported = ditSupported,
        isLoaded = modelRepository.isLoaded,
        onShowHelp = { homeState.requestHelp() },
        onTogglePin = {
            toggleSelectedPins(
                selection = selection,
                pin = { PinnedModels.pin(context, it) },
                unpin = { PinnedModels.unpin(context, it) },
                readPinned = { PinnedModels.get(context) },
            )
        },
        onSelectPage = { index ->
            scope.launch {
                pagerState.animateScrollToPage(index)
            }
        },
        onModelClick = { model ->
            cardClickHandler.onClick(
                model = model,
                remoteActive = remoteActive,
                remoteOnline = remoteRepository.online,
                isSelectionMode = selection.isSelectionMode,
            )
        },
        onModelLongClick = { model ->
            if (shouldEnterSelection(model, remoteActive, selection.isSelectionMode)) {
                selection.enterSelection(model)
            }
        },
        modifier = modifier,
    )

    ModelListHomeOverlays(
        importState = importState,
        modelRepository = modelRepository,
        upscalerRepository = upscalerRepository,
        inventoryRepository = inventoryRepository,
        scope = scope,
    )
}

internal fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024 * 1024 * 1024 -> "${bytes / (1024 * 1024)} MB"
    else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}
