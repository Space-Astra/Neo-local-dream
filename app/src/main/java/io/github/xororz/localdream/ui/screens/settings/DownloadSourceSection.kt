package io.github.xororz.localdream.ui.screens.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadSourceSection(
    selectedSource: DownloadSourceOption,
    customBaseUrl: String,
    onCustomBaseUrlChange: (String) -> Unit,
    onCustomBaseUrlFocusLost: () -> Unit,
    onSourceSelected: (DownloadSourceOption) -> Unit,
) {
    Column {
        SectionHeader(
            icon = Icons.Default.CloudDownload,
            title = stringResource(R.string.download_source),
        )
        Text(
            stringResource(R.string.download_settings_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )

        var expanded by remember { mutableStateOf(false) }
        val focusRequester = remember { FocusRequester() }

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
        ) {
            OutlinedTextField(
                value = selectedSource.displayUrl(customBaseUrl),
                onValueChange = {
                    if (selectedSource.isCustom) onCustomBaseUrlChange(it)
                },
                label = { Text(stringResource(R.string.download_from)) },
                readOnly = !selectedSource.isCustom,
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(
                        ExposedDropdownMenuAnchorType.PrimaryEditable,
                        enabled = true,
                    )
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState ->
                        if (!focusState.isFocused && selectedSource.isCustom) {
                            onCustomBaseUrlFocusLost()
                        }
                    },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                },
                singleLine = true,
            )

            LaunchedEffect(selectedSource) {
                if (selectedSource.isCustom) {
                    focusRequester.requestFocus()
                }
            }

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                DownloadSourceOption.entries.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(
                                    when (option) {
                                        DownloadSourceOption.HUGGING_FACE -> R.string.source_huggingface
                                        DownloadSourceOption.HF_MIRROR -> R.string.source_hf_mirror
                                        DownloadSourceOption.CUSTOM -> R.string.source_custom
                                    },
                                ),
                            )
                        },
                        onClick = {
                            expanded = false
                            onSourceSelected(option)
                        },
                    )
                }
            }
        }
    }
}
