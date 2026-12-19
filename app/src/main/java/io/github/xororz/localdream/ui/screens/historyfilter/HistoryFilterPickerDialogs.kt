package io.github.xororz.localdream.ui.screens.historyfilter

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.utils.schedulerDisplayName

@Composable
internal fun HistoryFilterModelPickerDialog(
    knownModelIds: List<String>,
    selectedModelIds: Set<String>?,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    HistoryFilterMultiSelectDialog(
        title = stringResource(R.string.history_filter_models),
        allItems = knownModelIds,
        initiallySelected = pickerInitialSelection(selectedModelIds, knownModelIds),
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}

@Composable
internal fun HistoryFilterSizePickerDialog(
    knownSizes: List<String>,
    selectedSizes: Set<String>?,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    HistoryFilterMultiSelectDialog(
        title = stringResource(R.string.history_filter_size),
        allItems = knownSizes,
        initiallySelected = pickerInitialSelection(selectedSizes, knownSizes),
        onDismiss = onDismiss,
        onConfirm = onConfirm,
    )
}

@Composable
internal fun HistoryFilterSchedulerPickerDialog(
    knownSchedulers: List<String>,
    selectedSchedulers: Set<String>?,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    HistoryFilterMultiSelectDialog(
        title = stringResource(R.string.history_filter_scheduler),
        allItems = knownSchedulers,
        initiallySelected = pickerInitialSelection(selectedSchedulers, knownSchedulers),
        onDismiss = onDismiss,
        onConfirm = onConfirm,
        itemLabel = { schedulerDisplayName(it) },
    )
}
