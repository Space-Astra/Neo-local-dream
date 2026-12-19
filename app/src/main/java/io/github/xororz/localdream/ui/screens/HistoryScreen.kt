package io.github.xororz.localdream.ui.screens

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationPreferences
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.data.HistoryManager
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.navigation.Screen
import io.github.xororz.localdream.navigation.popBackStackIfResumed
import io.github.xororz.localdream.ui.screens.history.HistoryBatchDialogs
import io.github.xororz.localdream.ui.screens.history.HistoryBatchExecutor
import io.github.xororz.localdream.ui.screens.history.HistoryPreviewDialogHost
import io.github.xororz.localdream.ui.screens.history.HistoryPreviewOverlay
import io.github.xororz.localdream.ui.screens.history.HistoryScreenScaffold
import io.github.xororz.localdream.ui.screens.history.HistoryScreenStateHolder
import io.github.xororz.localdream.ui.screens.modelrun.GalleryRunAction
import io.github.xororz.localdream.utils.saveImageFromFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Global history browser reachable from the model list. Shares the grid,
// filter bar, and filter sheet with the model run screen. Preview actions
// (view, params, favorite, save, delete) stay here; generation-coupled
// actions (reproduce parameters, send to img2img) hand off to the item's
// installed model via route arguments, and upscale opens the standalone
// upscaler preloaded with the item's image.
@Composable
fun HistoryScreen(navController: NavController, isTopLevel: Boolean = false) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val historyManager = remember { HistoryManager(context) }
    val modelRepository = remember { ModelRepository.getInstance(context) }
    LaunchedEffect(Unit) { modelRepository.ensureLoaded() }
    val generationPreferences = remember { GenerationPreferences(context) }
    val shareUseBase64 by remember { generationPreferences.observeShareUseBase64() }
        .collectAsState(initial = false)

    val msgImageSaved = stringResource(R.string.image_saved)
    val msgDeleted = stringResource(R.string.delete_success)
    val msgDeleteFailed = stringResource(R.string.delete_failed)
    val msgSavedCountWithFailed = stringResource(R.string.saved_count_with_failed)
    val msgDeletedCountWithFailed = stringResource(R.string.deleted_count_with_failed)

    var historyFilter by remember { mutableStateOf(HistoryFilter()) }
    val pagedItems = remember(historyFilter) { historyManager.pager(historyFilter) }
        .collectAsLazyPagingItems()
    val totalCount by remember(historyFilter) { historyManager.observeCount(historyFilter) }
        .collectAsState(initial = 0)
    val knownModelIds by remember { historyManager.observeKnownModelIds() }
        .collectAsState(initial = emptyList())
    val knownSchedulers by remember { historyManager.observeKnownSchedulers() }
        .collectAsState(initial = emptyList())
    val knownSizes by remember { historyManager.observeKnownSizes() }
        .collectAsState(initial = emptyList())

    var showFilterSheet by remember { mutableStateOf(false) }
    val screenState = remember { HistoryScreenStateHolder() }
    val batchExecutor = remember(scope) { HistoryBatchExecutor(scope) }
    val state = screenState.state

    // Jumps to the history item's model only when that model is installed
    // locally; otherwise explains why nothing happened instead of dead-ending
    // on an empty run screen.
    fun jumpToModel(item: HistoryItem, action: GalleryRunAction) {
        if (modelRepository.models.none { it.id == item.modelId }) {
            Toast.makeText(
                context,
                context.getString(R.string.gallery_model_unavailable, item.modelId),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        screenState.dismissPreview()
        navController.navigate(
            Screen.ModelRun.createRoute(
                modelId = item.modelId,
                action = action.wire,
                historyId = item.id,
            ),
        )
    }

    HistoryScreenScaffold(
        isTopLevel = isTopLevel,
        hasActiveFilters = historyFilter.hasAdvancedFilters(includeModelIds = true),
        onBackClick = { navController.popBackStackIfResumed() },
        onShowFilterSheet = { showFilterSheet = true },
    ) {
        ModelRunHistoryPage(
            historyFilter = historyFilter,
            currentModelId = null,
            pagedItems = pagedItems,
            totalCount = totalCount,
            isSelectionMode = state.isSelectionMode,
            selectedIds = state.selectedIds,
            isBatchSaving = state.isBatchSaving,
            onFilterChange = { historyFilter = it },
            onShowFilterSheet = { showFilterSheet = true },
            onItemClick = screenState::onItemClick,
            onItemLongClick = { item -> screenState.onItemLongClick(item.id) },
            onExitSelection = screenState::exitSelection,
            onToggleSelectAll = {
                // Select-all spans every match, not just loaded pages, so it
                // queries the full id set rather than reading the grid.
                if (state.isAllSelected(totalCount)) {
                    screenState.exitSelection()
                } else {
                    scope.launch {
                        screenState.replaceSelection(
                            historyManager.queryIds(historyFilter).toSet(),
                        )
                    }
                }
            },
            onBatchSave = screenState::requestBatchSave,
            onBatchDelete = screenState::requestBatchDelete,
        )
    }

    if (showFilterSheet) {
        HistoryFilterSheet(
            initialFilter = historyFilter,
            knownModelIds = knownModelIds,
            knownSchedulers = knownSchedulers,
            knownSizes = knownSizes,
            onApply = {
                historyFilter = it
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false },
            preserveModelIdsOnReset = false,
        )
    }

    state.previewItem?.let { item ->
        HistoryPreviewOverlay(
            item = item,
            onDismiss = screenState::dismissPreview,
            onShowParameters = screenState::showParams,
            onToggleFavorite = {
                screenState.togglePreviewFavorite()
                // Keep the overlay's own copy in sync; the grid refreshes
                // through the observed flow.
                scope.launch(Dispatchers.IO) {
                    historyManager.setFavorite(item.id, !item.favorite)
                }
            },
            onUpscale = {
                screenState.dismissPreview()
                navController.navigate(
                    Screen.Upscale.createRoute(item.imageFile.absolutePath),
                )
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
            onDelete = screenState::requestDelete,
        )

        HistoryPreviewDialogHost(
            item = item,
            shareUseBase64 = shareUseBase64,
            showParamsDialog = state.showParamsDialog,
            showShareDialog = state.showShareDialog,
            showDeleteDialog = state.showDeleteDialog,
            onDismissParams = screenState::dismissParams,
            onShare = screenState::showShare,
            onSendToImg2img = {
                screenState.dismissParams()
                jumpToModel(item, GalleryRunAction.EDIT)
            },
            onReproduce = {
                screenState.dismissParams()
                jumpToModel(item, GalleryRunAction.REPRODUCE)
            },
            onDismissShare = screenState::dismissShare,
            onUseBase64Changed = { value ->
                scope.launch { generationPreferences.setShareUseBase64(value) }
            },
            onConfirmDelete = {
                scope.launch {
                    val success = historyManager.deleteHistoryItem(item)
                    screenState.dismissDelete()
                    if (success) {
                        screenState.dismissPreview()
                        Toast.makeText(context, msgDeleted, Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, msgDeleteFailed, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismissDelete = screenState::dismissDelete,
        )
    }

    HistoryBatchDialogs(
        selectedCount = state.selectedCount,
        showSaveDialog = state.isBatchSaveConfirmVisible,
        isBatchSaving = state.isBatchSaving,
        batchSaveCurrent = state.batchSaveCurrent,
        batchSaveTotal = state.batchSaveTotal,
        showDeleteDialog = state.isBatchDeleteConfirmVisible,
        onConfirmSave = {
            val ids = screenState.beginBatchSave()
            batchExecutor.saveToGallery(
                ids = ids,
                loadItems = { idsToLoad -> historyManager.getItems(idsToLoad) },
                saveImage = { item ->
                    var success = false
                    saveImageFromFile(
                        context = context,
                        sourceFile = item.imageFile,
                        onSuccess = { success = true },
                        onError = { },
                    )
                    success
                },
                onProgress = screenState::addBatchSaveProgress,
                onFinished = { outcome ->
                    val message = if (outcome.failed == 0) {
                        resources.getQuantityString(
                            R.plurals.saved_count,
                            outcome.saved,
                            outcome.saved,
                        )
                    } else {
                        msgSavedCountWithFailed.format(outcome.saved, outcome.failed)
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                    screenState.finishBatchSave()
                },
            )
        },
        onDismissSave = screenState::dismissBatchSave,
        onConfirmDelete = {
            val ids = screenState.beginBatchDelete()
            batchExecutor.deleteItems(
                ids = ids,
                loadItems = { idsToLoad -> historyManager.getItems(idsToLoad) },
                deleteItems = { itemsToDelete -> historyManager.deleteHistoryItems(itemsToDelete) },
                onFinished = { outcome ->
                    screenState.finishBatchDelete()
                    val message = if (outcome.failedCount == 0) {
                        resources.getQuantityString(
                            R.plurals.deleted_count,
                            outcome.successCount,
                            outcome.successCount,
                        )
                    } else {
                        msgDeletedCountWithFailed.format(
                            outcome.successCount,
                            outcome.failedCount,
                        )
                    }
                    Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
                },
            )
        },
        onDismissDelete = screenState::dismissBatchDelete,
    )
}
