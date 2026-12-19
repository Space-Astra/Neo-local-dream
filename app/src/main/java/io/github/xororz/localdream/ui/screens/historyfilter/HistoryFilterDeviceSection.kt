package io.github.xororz.localdream.ui.screens.historyfilter

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DeviceFilter

@Composable
internal fun HistoryFilterDeviceSection(
    selectedDevices: Set<DeviceFilter>?,
    onToggleDevice: (DeviceFilter) -> Unit,
) {
    Section(stringResource(R.string.history_filter_device)) {
        ChipRow {
            listOf(
                DeviceFilter.NPU to "NPU",
                DeviceFilter.CPU to "CPU",
                DeviceFilter.GPU to "GPU",
            ).forEach { (device, label) ->
                ToneFilterChip(
                    selected = selectedDevices?.contains(device) == true,
                    onClick = { onToggleDevice(device) },
                    label = { Text(label) },
                )
            }
        }
    }
}
