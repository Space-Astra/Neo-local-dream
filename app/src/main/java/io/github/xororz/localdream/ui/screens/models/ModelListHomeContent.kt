package io.github.xororz.localdream.ui.screens.models

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.service.ModelDownloadService

/** Selection-aware app bar for the model-list home. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModelListHomeTopBar(
    selection: ModelSelectionStateHolder,
    scrollBehavior: TopAppBarScrollBehavior,
    onTogglePin: () -> Unit,
    onShowHelp: () -> Unit,
) {
    ModelListTopBar(
        isSelectionMode = selection.isSelectionMode,
        selectedCount = selection.selectedCount,
        allSelectedPinned = selection.allSelectedPinned,
        canRename = selection.renameCandidate != null,
        onExitSelection = { selection.exitSelection() },
        onTogglePin = onTogglePin,
        onRename = {
            selection.renameCandidate?.let { selection.requestRename(it) }
        },
        onDelete = { selection.requestDelete() },
        onShowHelp = onShowHelp,
        scrollBehavior = scrollBehavior,
    )
}

/**
 * Filter bar above the list: optional remote-mode banner, search box,
 * install-status chips, active download card and the CPU/NPU/DiT tabs.
 * Emits its children directly into the caller's Column to keep the original
 * flat layout and `weight` behavior of the pager below it.
 */
@Composable
internal fun ModelListHomeControls(
    context: Context,
    remoteActive: Boolean,
    remoteDeviceName: String,
    remoteOnline: Boolean,
    remoteRefreshing: Boolean,
    onRemoteRefresh: () -> Unit,
    onRemoteDisconnect: () -> Unit,
    filterHolder: ModelListFilterStateHolder,
    downloadSession: ModelDownloadSessionStateHolder,
    tabTitles: List<String>,
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
) {
    if (remoteActive) {
        RemoteModeBanner(
            deviceName = remoteDeviceName,
            online = remoteOnline,
            refreshing = remoteRefreshing,
            onRefresh = onRemoteRefresh,
            onDisconnect = onRemoteDisconnect,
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
                context.cancelActiveDownload(active)
            }
        },
    )
    ModelListTabRow(
        titles = tabTitles,
        selectedPage = selectedPage,
        onSelectPage = onSelectPage,
    )
}

/** Pager content plus dot indicator for the three model tabs. */
@Composable
internal fun ModelListHomePagerSection(
    pagerState: PagerState,
    buckets: ModelListBuckets,
    filterHolder: ModelListFilterStateHolder,
    remoteActive: Boolean,
    ditSupported: Boolean,
    isLoaded: Boolean,
    selection: ModelSelectionStateHolder,
    pinnedIds: List<String>,
    importState: ModelImportStateHolder,
    onModelClick: (Model) -> Unit,
    onModelLongClick: (Model) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filterState = filterHolder.state
    ModelListPager(
        pagerState = pagerState,
        buckets = buckets,
        filterState = filterState,
        remoteActive = remoteActive,
        ditSupported = ditSupported,
        isLoaded = isLoaded,
        selectedModels = selection.selectedModels,
        isSelectionMode = selection.isSelectionMode,
        pinnedIds = pinnedIds,
        onArchFilterSelect = { filterHolder.setArchFilter(it) },
        onClearFilters = { filterHolder.clear() },
        onAddCustomModel = { importState.openCustomModelDialog() },
        onAddCustomNpuModel = { importState.openCustomNpuModelDialog() },
        onAddCustomDitModel = { importState.openCustomDitModelDialog() },
        onModelClick = onModelClick,
        onModelLongClick = onModelLongClick,
        modifier = modifier,
    )
    ModelListPageIndicator(
        pageCount = pagerState.pageCount,
        currentPage = pagerState.currentPage,
    )
}

/**
 * Model-list page shell: app bar, snackbar host and the column wiring the
 * filter controls to the pager section. All state and actions are passed in
 * explicitly by the screen host.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModelListHomeContent(
    context: Context,
    selection: ModelSelectionStateHolder,
    filterHolder: ModelListFilterStateHolder,
    downloadSession: ModelDownloadSessionStateHolder,
    importState: ModelImportStateHolder,
    snackbarHostState: SnackbarHostState,
    scrollBehavior: TopAppBarScrollBehavior,
    remoteActive: Boolean,
    remoteDeviceName: String,
    remoteOnline: Boolean,
    remoteRefreshing: Boolean,
    onRemoteRefresh: () -> Unit,
    onRemoteDisconnect: () -> Unit,
    tabTitles: List<String>,
    pagerState: PagerState,
    buckets: ModelListBuckets,
    pinnedIds: List<String>,
    ditSupported: Boolean,
    isLoaded: Boolean,
    onShowHelp: () -> Unit,
    onTogglePin: () -> Unit,
    onSelectPage: (Int) -> Unit,
    onModelClick: (Model) -> Unit,
    onModelLongClick: (Model) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        topBar = {
            ModelListHomeTopBar(
                selection = selection,
                scrollBehavior = scrollBehavior,
                onTogglePin = onTogglePin,
                onShowHelp = onShowHelp,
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
            ModelListHomeControls(
                context = context,
                remoteActive = remoteActive,
                remoteDeviceName = remoteDeviceName,
                remoteOnline = remoteOnline,
                remoteRefreshing = remoteRefreshing,
                onRemoteRefresh = onRemoteRefresh,
                onRemoteDisconnect = onRemoteDisconnect,
                filterHolder = filterHolder,
                downloadSession = downloadSession,
                tabTitles = tabTitles,
                selectedPage = pagerState.currentPage,
                onSelectPage = onSelectPage,
            )
            ModelListHomePagerSection(
                pagerState = pagerState,
                buckets = buckets,
                filterHolder = filterHolder,
                remoteActive = remoteActive,
                ditSupported = ditSupported,
                isLoaded = isLoaded,
                selection = selection,
                pinnedIds = pinnedIds,
                importState = importState,
                onModelClick = onModelClick,
                onModelLongClick = onModelLongClick,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private fun Context.cancelActiveDownload(active: ModelDownloadBannerState) {
    val cancelIntent = Intent(this, ModelDownloadService::class.java).apply {
        action = ModelDownloadService.ACTION_CANCEL_DOWNLOAD
        putExtra(ModelDownloadService.EXTRA_MODEL_ID, active.modelId)
    }
    startService(cancelIntent)
}
