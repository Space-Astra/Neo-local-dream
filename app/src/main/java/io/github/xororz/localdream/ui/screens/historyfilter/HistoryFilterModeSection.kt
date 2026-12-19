package io.github.xororz.localdream.ui.screens.historyfilter

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.GenerationMode

@Composable
internal fun HistoryFilterModeSection(
    selectedModes: Set<GenerationMode>?,
    onToggleMode: (GenerationMode) -> Unit,
) {
    Section(stringResource(R.string.history_filter_modes)) {
        ChipRow {
            val modeOptions = listOf(
                GenerationMode.TXT2IMG to "txt2img",
                GenerationMode.IMG2IMG to "img2img",
                GenerationMode.INPAINT to "inpaint",
                GenerationMode.EDIT to "edit",
                GenerationMode.ULTRAFIX to "ultrafix",
            )
            modeOptions.forEach { (mode, label) ->
                ToneFilterChip(
                    selected = selectedModes?.contains(mode) == true,
                    onClick = { onToggleMode(mode) },
                    label = { Text(label) },
                )
            }
        }
    }
}
