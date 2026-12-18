package io.github.xororz.localdream.ui.screens.models

import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.ui.theme.Motion

/**
 * Immutable snapshot of one pager page: architecture chips, filtered models
 * and which add-custom-model affordance (if any) belongs on this page.
 */
@Immutable
data class ModelListPageSpec(
    val page: Int,
    val archOptions: List<ModelArchFilter>,
    val effectiveArch: ModelArchFilter,
    val models: List<Model>,
    val showCustomModelCard: Boolean = false,
    val showCustomNpuCard: Boolean = false,
    val showCustomDitCard: Boolean = false,
)

/**
 * Pure derivation for a model-list page: resolves the page's architecture
 * chips (falling back to ALL when the selected chip is absent on this page)
 * and filters its models accordingly.
 */
fun deriveModelListPageSpec(
    page: Int,
    allModels: List<Model>,
    filterState: ModelListFilterState,
    remoteActive: Boolean,
    ditSupported: Boolean,
): ModelListPageSpec {
    val archOptions = architectureFilterOptions(allModels)
    val effectiveArch = filterState.archFilter.takeIf { it in archOptions } ?: ModelArchFilter.ALL
    return ModelListPageSpec(
        page = page,
        archOptions = archOptions,
        effectiveArch = effectiveArch,
        models = filterModels(allModels, filterState.copy(archFilter = effectiveArch)),
        showCustomModelCard = page == 0 && !remoteActive,
        showCustomNpuCard = page == 1 && !remoteActive,
        showCustomDitCard = page == 2 && !remoteActive && ditSupported,
    )
}

/**
 * Hosts the [HorizontalPager] for the three model tabs and derives each page's
 * [ModelListPageSpec] from the selected tab and current filters.
 */
@Composable
internal fun ModelListPager(
    pagerState: PagerState,
    buckets: ModelListBuckets,
    filterState: ModelListFilterState,
    remoteActive: Boolean,
    ditSupported: Boolean,
    isLoaded: Boolean,
    selectedModels: Set<Model>,
    isSelectionMode: Boolean,
    pinnedIds: List<String>,
    onArchFilterSelect: (ModelArchFilter) -> Unit,
    onClearFilters: () -> Unit,
    onAddCustomModel: () -> Unit,
    onAddCustomNpuModel: () -> Unit,
    onAddCustomDitModel: () -> Unit,
    onModelClick: (Model) -> Unit,
    onModelLongClick: (Model) -> Unit,
    modifier: Modifier = Modifier,
) {
    HorizontalPager(
        state = pagerState,
        modifier = modifier,
    ) { page ->
        val spec = deriveModelListPageSpec(
            page = page,
            allModels = buckets.modelsForPage(page),
            filterState = filterState,
            remoteActive = remoteActive,
            ditSupported = ditSupported,
        )
        ModelListPagerContent(
            spec = spec,
            filterActive = filterState.isActive,
            isLoaded = isLoaded,
            selectedModels = selectedModels,
            isSelectionMode = isSelectionMode,
            pinnedIds = pinnedIds,
            onArchFilterSelect = onArchFilterSelect,
            onClearFilters = onClearFilters,
            onAddCustomModel = onAddCustomModel,
            onAddCustomNpuModel = onAddCustomNpuModel,
            onAddCustomDitModel = onAddCustomDitModel,
            onModelClick = onModelClick,
            onModelLongClick = onModelLongClick,
        )
    }
}

/**
 * Body of a single model-list pager page: optional architecture chips, the
 * add-custom-model card for that tab, filtered model cards and the empty state.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ModelListPagerContent(
    spec: ModelListPageSpec,
    filterActive: Boolean,
    isLoaded: Boolean,
    selectedModels: Set<Model>,
    isSelectionMode: Boolean,
    pinnedIds: List<String>,
    onArchFilterSelect: (ModelArchFilter) -> Unit,
    onClearFilters: () -> Unit,
    onAddCustomModel: () -> Unit,
    onAddCustomNpuModel: () -> Unit,
    onAddCustomDitModel: () -> Unit,
    onModelClick: (Model) -> Unit,
    onModelLongClick: (Model) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        if (spec.archOptions.size > 1) {
            ModelArchFilterRow(
                options = spec.archOptions,
                selected = spec.effectiveArch,
                onSelect = onArchFilterSelect,
            )
        }
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (spec.showCustomModelCard) {
                item {
                    AddCustomModelButton(
                        onClick = onAddCustomModel,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (spec.showCustomNpuCard) {
                item {
                    AddModelOutlinedCard(
                        label = stringResource(R.string.add_custom_npu_model),
                        accent = true,
                        onClick = onAddCustomNpuModel,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            if (spec.showCustomDitCard) {
                item {
                    AddModelOutlinedCard(
                        label = stringResource(R.string.add_custom_dit_model),
                        accent = true,
                        onClick = onAddCustomDitModel,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            items(
                items = spec.models,
                key = { model -> model.id },
            ) { model ->
                ModelCard(
                    model = model,
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(Motion.DurationMedium),
                        fadeOutSpec = tween(Motion.DurationMedium),
                        placementSpec = Motion.springExpressiveSpatial(),
                    ),
                    isSelected = selectedModels.contains(model),
                    isSelectionMode = isSelectionMode,
                    isPinned = model.id in pinnedIds,
                    onClick = { onModelClick(model) },
                    onLongClick = { onModelLongClick(model) },
                )
            }

            if (spec.models.isEmpty() && isLoaded) {
                item {
                    ModelListEmptyState(
                        filterActive = filterActive,
                        page = spec.page,
                        onClearFilters = onClearFilters,
                    )
                }
            }
        }
    }
}

/** Tab strip above the model pager. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ModelListTabRow(
    titles: List<String>,
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    PrimaryTabRow(
        selectedTabIndex = selectedPage,
        modifier = modifier.fillMaxWidth(),
    ) {
        titles.forEachIndexed { index, title ->
            Tab(
                selected = selectedPage == index,
                onClick = { onSelectPage(index) },
                text = {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                    )
                },
            )
        }
    }
}

/** Dot page indicator pinned under the model pager. */
@Composable
internal fun ModelListPageIndicator(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        TabPageIndicator(
            pageCount = pageCount,
            currentPage = currentPage,
        )
    }
}
