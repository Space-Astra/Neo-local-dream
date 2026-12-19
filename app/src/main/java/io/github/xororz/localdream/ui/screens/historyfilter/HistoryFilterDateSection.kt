package io.github.xororz.localdream.ui.screens.historyfilter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun HistoryFilterDateSection(
    from: Long?,
    to: Long?,
    onClickDateRange: () -> Unit,
    onClearDateRange: () -> Unit,
) {
    Section(stringResource(R.string.history_filter_time_range)) {
        val df = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()) }
        val label = formatDateRangeLabel(
            from = from,
            to = to,
            format = { df.format(Date(it)) },
            anyLabel = stringResource(R.string.history_filter_time_any),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToneAssistChip(
                onClick = onClickDateRange,
                active = from != null || to != null,
                label = { Text(label) },
            )
            if (from != null || to != null) {
                TextButton(
                    onClick = onClearDateRange,
                    contentPadding = PaddingValues(
                        horizontal = 8.dp,
                    ),
                ) {
                    Text(stringResource(R.string.history_filter_reset))
                }
            }
        }
    }
}
