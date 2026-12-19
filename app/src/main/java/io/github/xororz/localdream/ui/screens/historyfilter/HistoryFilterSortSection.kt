package io.github.xororz.localdream.ui.screens.historyfilter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun HistoryFilterSortSection(
    descending: Boolean,
    onSelectDescending: () -> Unit,
    onSelectAscending: () -> Unit,
) {
    Section(stringResource(R.string.history_filter_sort)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(
                ButtonGroupDefaults.ConnectedSpaceBetween,
            ),
        ) {
            ToggleButton(
                checked = descending,
                onCheckedChange = { checked ->
                    if (checked) onSelectDescending()
                },
                shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
            ) {
                Text(stringResource(R.string.history_filter_sort_desc))
            }
            ToggleButton(
                checked = !descending,
                onCheckedChange = { checked ->
                    if (checked) onSelectAscending()
                },
                shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
            ) {
                Text(stringResource(R.string.history_filter_sort_asc))
            }
        }
    }
}
