package io.github.xororz.localdream.ui.screens.historyfilter

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DateRangePickerDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HistoryFilterDateRangeDialog(
    initialFrom: Long?,
    initialTo: Long?,
    onDismiss: () -> Unit,
    onConfirm: (Long?, Long?) -> Unit,
) {
    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialFrom,
        initialSelectedEndDateMillis = initialTo,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val toEod = dateRangeEndOfDayMillis(pickerState.selectedEndDateMillis)
                onConfirm(pickerState.selectedStartDateMillis, toEod)
            }) {
                Text(stringResource(R.string.history_filter_apply))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    ) {
        DateRangePicker(
            state = pickerState,
            title = {
                DateRangePickerDefaults.DateRangePickerTitle(
                    displayMode = pickerState.displayMode,
                    modifier = Modifier.padding(
                        start = 64.dp,
                        end = 12.dp,
                        top = 16.dp,
                        bottom = 12.dp,
                    ),
                )
            },
            dateFormatter = DatePickerDefaults.dateFormatter(selectedDateSkeleton = "yMd"),
        )
    }
}
