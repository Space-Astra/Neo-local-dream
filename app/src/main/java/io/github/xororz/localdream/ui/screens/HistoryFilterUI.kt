package io.github.xororz.localdream.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.HistoryFilter
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterActionRow
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterDateRangeDialog
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterDateSection
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterDeviceSection
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterFavoriteSection
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterModeSection
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterModelPickerDialog
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterModelSection
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterPromptSection
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterSchedulerPickerDialog
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterSchedulerSection
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterSheetState
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterSizePickerDialog
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterSizeSection
import io.github.xororz.localdream.ui.screens.historyfilter.HistoryFilterSortSection
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HistoryFilterBar(
    filter: HistoryFilter,
    currentModelId: String?,
    onShowFilterSheet: () -> Unit,
    onSetCurrentModelOnly: () -> Unit,
    onSetAllModels: () -> Unit,
) {
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // The current/all shortcut only makes sense inside a model run
            // screen; the global history screen scopes models via the sheet.
            if (currentModelId != null) {
                val isCurrentOnly = filter.modelIds == setOf(currentModelId)
                val isAllModels = filter.modelIds == null
                Row(
                    horizontalArrangement = Arrangement.spacedBy(
                        ButtonGroupDefaults.ConnectedSpaceBetween,
                    ),
                ) {
                    ToggleButton(
                        checked = isCurrentOnly,
                        onCheckedChange = { checked -> if (checked) onSetCurrentModelOnly() },
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    ) {
                        Text(stringResource(R.string.history_filter_current_model_only))
                    }
                    ToggleButton(
                        checked = isAllModels,
                        onCheckedChange = { checked -> if (checked) onSetAllModels() },
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    ) {
                        Text(stringResource(R.string.history_filter_all_models))
                    }
                }
            }
            val advanced = filter.hasAdvancedFilters()
            AssistChip(
                onClick = onShowFilterSheet,
                label = { Text(stringResource(R.string.history_view_filter)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.FilterList,
                        contentDescription = null,
                        modifier = Modifier.height(18.dp),
                    )
                },
                colors = AssistChipDefaults.assistChipColors(
                    containerColor = if (advanced) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer
                    },
                    labelColor = if (advanced) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    leadingIconContentColor = if (advanced) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                ),
                border = null,
                shape = CircleShape,
                modifier = Modifier.height(40.dp),
            )
        }
    }
}

internal fun HistoryFilter.hasAdvancedFilters(includeModelIds: Boolean = false): Boolean = (includeModelIds && modelIds != null) ||
    modes != null ||
    from != null ||
    to != null ||
    sizes != null ||
    schedulers != null ||
    devices != null ||
    !promptSubstring.isNullOrBlank() ||
    !favorites.isNullOrEmpty() ||
    !descending

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HistoryFilterSheet(
    initialFilter: HistoryFilter,
    knownModelIds: List<String>,
    knownSchedulers: List<String>,
    knownSizes: List<String>,
    onApply: (HistoryFilter) -> Unit,
    onDismiss: () -> Unit,
    preserveModelIdsOnReset: Boolean = true,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val scope = rememberCoroutineScope()
    val state = remember { HistoryFilterSheetState(initialFilter) }
    val draft = state.draft

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            HistoryFilterModeSection(
                selectedModes = draft.modes,
                onToggleMode = state::toggleMode,
            )

            HistoryFilterFavoriteSection(
                selectedFavorites = draft.favorites,
                onToggleFavorite = state::toggleFavorite,
            )

            if (knownModelIds.isNotEmpty() || knownSizes.isNotEmpty() || knownSchedulers.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    if (knownModelIds.isNotEmpty()) {
                        HistoryFilterModelSection(
                            selectedModelIds = draft.modelIds,
                            knownModelIds = knownModelIds,
                            onClick = state::openModelPicker,
                            modifier = Modifier,
                        )
                    }
                    if (knownSizes.isNotEmpty()) {
                        HistoryFilterSizeSection(
                            selectedSizes = draft.sizes,
                            knownSizes = knownSizes,
                            onClick = state::openSizePicker,
                            modifier = Modifier,
                        )
                    }
                    if (knownSchedulers.isNotEmpty()) {
                        HistoryFilterSchedulerSection(
                            selectedSchedulers = draft.schedulers,
                            knownSchedulers = knownSchedulers,
                            onClick = state::openSchedulerPicker,
                            modifier = Modifier,
                        )
                    }
                }
            }

            HistoryFilterDateSection(
                from = draft.from,
                to = draft.to,
                onClickDateRange = state::openDatePicker,
                onClearDateRange = state::clearDateRange,
            )

            HistoryFilterDeviceSection(
                selectedDevices = draft.devices,
                onToggleDevice = state::toggleDevice,
            )

            HistoryFilterSortSection(
                descending = draft.descending,
                onSelectDescending = state::selectDescending,
                onSelectAscending = state::selectAscending,
            )

            HistoryFilterPromptSection(
                promptSubstring = draft.promptSubstring,
                onPromptChange = state::onPromptChange,
            )

            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            HistoryFilterActionRow(
                onReset = {
                    // In model-run history, top-level chips own modelIds;
                    // in global history, reset clears modelIds too.
                    state.reset(preserveModelIdsOnReset)
                },
                onApply = {
                    scope.launch {
                        sheetState.hide()
                        onApply(state.draft)
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (state.showDatePicker) {
        HistoryFilterDateRangeDialog(
            initialFrom = state.draft.from,
            initialTo = state.draft.to,
            onDismiss = state::dismissDatePicker,
            onConfirm = state::confirmDateRange,
        )
    }

    if (state.showModelPicker) {
        HistoryFilterModelPickerDialog(
            knownModelIds = knownModelIds,
            selectedModelIds = state.draft.modelIds,
            onDismiss = state::dismissModelPicker,
            onConfirm = { selected ->
                state.confirmModelPicker(selected, knownModelIds.size)
            },
        )
    }

    if (state.showSizePicker) {
        HistoryFilterSizePickerDialog(
            knownSizes = knownSizes,
            selectedSizes = state.draft.sizes,
            onDismiss = state::dismissSizePicker,
            onConfirm = { selected ->
                state.confirmSizePicker(selected, knownSizes.size)
            },
        )
    }

    if (state.showSchedulerPicker) {
        HistoryFilterSchedulerPickerDialog(
            knownSchedulers = knownSchedulers,
            selectedSchedulers = state.draft.schedulers,
            onDismiss = state::dismissSchedulerPicker,
            onConfirm = { selected ->
                state.confirmSchedulerPicker(selected, knownSchedulers.size)
            },
        )
    }
}
