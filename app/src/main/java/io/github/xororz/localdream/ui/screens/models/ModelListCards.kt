package io.github.xororz.localdream.ui.screens.models

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.xororz.localdream.data.Model

@Composable
internal fun TabPageIndicator(pageCount: Int, currentPage: Int, modifier: Modifier = Modifier) {
    ModelListTabPageIndicator(
        pageCount = pageCount,
        currentPage = currentPage,
        modifier = modifier,
    )
}

@Composable
internal fun ModelCard(
    model: Model,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPinned: Boolean = false,
) {
    ModelListModelCard(
        model = model,
        isSelected = isSelected,
        isSelectionMode = isSelectionMode,
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier,
        isPinned = isPinned,
    )
}

@Composable
internal fun AddCustomModelButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    ModelListAddCustomModelCard(
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
internal fun AddModelOutlinedCard(
    label: String,
    onClick: () -> Unit,
    accent: Boolean,
    modifier: Modifier = Modifier,
) {
    ModelListAddModelCard(
        label = label,
        onClick = onClick,
        accent = accent,
        modifier = modifier,
    )
}

@Composable
internal fun ModelListEmptyState(
    filterActive: Boolean,
    page: Int,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModelListEmptyStateContent(
        filterActive = filterActive,
        page = page,
        onClearFilters = onClearFilters,
        modifier = modifier,
    )
}
