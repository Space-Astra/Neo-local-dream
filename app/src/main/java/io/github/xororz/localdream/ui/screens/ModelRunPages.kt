package io.github.xororz.localdream.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.screens.modelrun.RunPageSectionsHistoryEmptyState
import io.github.xororz.localdream.ui.screens.modelrun.RunPageSectionsHistoryGridItem
import io.github.xororz.localdream.ui.screens.modelrun.RunPageSectionsHistorySelectionToolbar
import io.github.xororz.localdream.ui.screens.modelrun.RunPageSectionsResultEmptyState
import io.github.xororz.localdream.ui.screens.modelrun.RunPageSectionsResultHeader
import io.github.xororz.localdream.ui.screens.modelrun.RunPageSectionsResultParamsCard
import io.github.xororz.localdream.ui.screens.modelrun.RunPageSectionsResultPreview
import io.github.xororz.localdream.ui.screens.modelrun.RunPageSectionsResultThumbnailStrip
import io.github.xororz.localdream.ui.screens.modelrun.RunPageSectionsUltrafixImportCard
import io.github.xororz.localdream.ui.screens.modelrun.shouldShowHistoryEmptyState

/** Result tab of the run screen: latest image, quick actions and recent thumbnails. */
@Composable
internal fun ModelRunResultPage(
    currentBitmap: Bitmap?,
    imageVersion: Int,
    generationParams: GenerationParameters?,
    // Newest few items only (bounded query); drives the thumbnail strip.
    recentHistory: List<HistoryItem>,
    showReportButton: Boolean,
    showUpscaleButton: Boolean,
    upscaleEnabled: Boolean,
    showUltrafixButton: Boolean,
    ultrafixEnabled: Boolean,
    // Explicit local-image import entry for UltraFix; shown as its own card so
    // the feature no longer hides behind a long-press gesture.
    ultrafixImportEnabled: Boolean,
    onImportUltrafixClick: () -> Unit,
    // null when the displayed image has no history row to mark (hides the
    // favorite button).
    isFavorite: Boolean?,
    onFavoriteClick: () -> Unit,
    onReportClick: () -> Unit,
    onUpscaleClick: () -> Unit,
    onUltrafixClick: () -> Unit,
    onSaveClick: (Bitmap) -> Unit,
    onPreviewClick: () -> Unit,
    onShowParameters: () -> Unit,
    onHistoryThumbClick: (HistoryItem) -> Unit,
    onGoToGenerate: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Crossfade(
            targetState = currentBitmap != null,
            label = "result_crossfade",
        ) { hasResult ->
            if (!hasResult) {
                RunPageSectionsResultEmptyState(
                    onGoToGenerate = onGoToGenerate,
                )
            } else {
                ElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RunPageSectionsResultHeader(
                            currentBitmap = currentBitmap,
                            isFavorite = isFavorite,
                            showReportButton = showReportButton,
                            showUpscaleButton = showUpscaleButton,
                            upscaleEnabled = upscaleEnabled,
                            showUltrafixButton = showUltrafixButton,
                            ultrafixEnabled = ultrafixEnabled,
                            onFavoriteClick = onFavoriteClick,
                            onReportClick = onReportClick,
                            onUpscaleClick = onUpscaleClick,
                            onUltrafixClick = onUltrafixClick,
                            onSaveClick = onSaveClick,
                        )
                        RunPageSectionsResultPreview(
                            currentBitmap = currentBitmap,
                            imageVersion = imageVersion,
                            onPreviewClick = onPreviewClick,
                        )
                        RunPageSectionsResultThumbnailStrip(
                            recentHistory = recentHistory,
                            onHistoryThumbClick = onHistoryThumbClick,
                        )
                        RunPageSectionsResultParamsCard(
                            generationParams = generationParams,
                            onShowParameters = onShowParameters,
                        )
                    }
                }
            }
        }
        RunPageSectionsUltrafixImportCard(
            ultrafixImportEnabled = ultrafixImportEnabled,
            onImportUltrafixClick = onImportUltrafixClick,
        )
    }
}

/** History tab of the run screen: filter bar, image grid and selection toolbar. */
@Composable
internal fun ModelRunHistoryPage(
    historyFilter: HistoryFilter,
    currentModelId: String?,
    pagedItems: LazyPagingItems<HistoryItem>,
    totalCount: Int,
    isSelectionMode: Boolean,
    selectedIds: Set<Long>,
    isBatchSaving: Boolean,
    onFilterChange: (HistoryFilter) -> Unit,
    onShowFilterSheet: () -> Unit,
    onItemClick: (HistoryItem) -> Unit,
    onItemLongClick: (HistoryItem) -> Unit,
    onExitSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onBatchSave: () -> Unit,
    onBatchDelete: () -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val timestampFormat = remember(locale) {
        java.text.SimpleDateFormat("MM/dd HH:mm", locale)
    }
    // Handle back button in selection mode
    BackHandler(enabled = isSelectionMode && !isBatchSaving) {
        onExitSelection()
    }

    Column(
        modifier = Modifier.fillMaxSize(),
    ) {
        // The global history screen hosts its filter entry in the top app
        // bar; only the model run screen (which has no app bar of its own for
        // this tab) shows the inline current/all + filter bar.
        if (currentModelId != null) {
            HistoryFilterBar(
                filter = historyFilter,
                currentModelId = currentModelId,
                onShowFilterSheet = onShowFilterSheet,
                onSetCurrentModelOnly = {
                    onFilterChange(historyFilter.copy(modelIds = setOf(currentModelId)))
                },
                onSetAllModels = {
                    onFilterChange(historyFilter.copy(modelIds = null))
                },
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize(),
        ) {
            // Only show the empty state once the initial load has settled, so
            // it never flashes while the first page is still being fetched.
            val isEmpty = shouldShowHistoryEmptyState(
                itemCount = pagedItems.itemCount,
                refreshSettled = pagedItems.loadState.refresh is LoadState.NotLoading,
            )
            if (isEmpty) {
                RunPageSectionsHistoryEmptyState()
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        top = 16.dp,
                        end = 16.dp,
                        bottom = if (isSelectionMode) 96.dp else 16.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        count = pagedItems.itemCount,
                        key = pagedItems.itemKey { it.id },
                    ) { index ->
                        // With placeholders disabled, get() returns non-null for
                        // every index below itemCount; guard anyway for safety.
                        val item = pagedItems[index] ?: return@items
                        RunPageSectionsHistoryGridItem(
                            item = item,
                            isSelected = item.id in selectedIds,
                            isSelectionMode = isSelectionMode,
                            timestampFormat = timestampFormat,
                            locale = locale,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                        )
                    }
                }
            }

            // Floating selection mode bottom bar
            if (isSelectionMode) {
                RunPageSectionsHistorySelectionToolbar(
                    selectedCount = selectedIds.size,
                    totalCount = totalCount,
                    isBatchSaving = isBatchSaving,
                    onExitSelection = onExitSelection,
                    onToggleSelectAll = onToggleSelectAll,
                    onBatchSave = onBatchSave,
                    onBatchDelete = onBatchDelete,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}
