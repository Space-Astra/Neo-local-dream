package io.github.xororz.localdream.ui.screens.historyfilter

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

@Composable
internal fun HistoryFilterSizeSection(
    selectedSizes: Set<String>?,
    knownSizes: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Section(
        title = stringResource(R.string.history_filter_size),
        modifier = modifier,
    ) {
        ToneAssistChip(
            onClick = onClick,
            active = selectedSizes != null,
            label = {
                Text(summaryLabel(selectedSizes, knownSizes.size))
            },
        )
    }
}
