package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.db.GenerationPresetEntity

/**
 * Quick preset picker on the prompt page: a few one-tap chips (favorites
 * first, as ordered by the DAO) plus a full sheet for the rest. Shows a
 * discoverable entry even when the library is empty so users learn where
 * presets are managed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PromptPresetRow(
    presets: List<GenerationPresetEntity>,
    enabled: Boolean,
    onApplyPreset: (GenerationPresetEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showAll by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AssistChip(
            onClick = { showAll = true },
            label = { Text(stringResource(R.string.run_preset_all)) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Bookmarks,
                    contentDescription = null,
                    modifier = Modifier.size(AssistChipDefaults.IconSize),
                )
            },
        )
        presets.take(INLINE_PRESET_LIMIT).forEach { preset ->
            SuggestionChip(
                onClick = { onApplyPreset(preset) },
                enabled = enabled,
                label = {
                    Text(
                        text = preset.name,
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
        }
    }
    if (showAll) {
        ModalBottomSheet(onDismissRequest = { showAll = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 32.dp),
            ) {
                Text(
                    text = stringResource(R.string.run_preset_sheet_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                if (presets.isEmpty()) {
                    Text(
                        text = stringResource(R.string.run_preset_none),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                    )
                } else {
                    presets.forEach { preset ->
                        ListItem(
                            headlineContent = { Text(preset.name) },
                            supportingContent = if (preset.category.isNotBlank()) {
                                { Text(preset.category) }
                            } else {
                                null
                            },
                            leadingContent = {
                                Icon(
                                    imageVector = if (preset.favorite) {
                                        Icons.Default.Favorite
                                    } else {
                                        Icons.Default.FavoriteBorder
                                    },
                                    contentDescription = null,
                                )
                            },
                            trailingContent = {
                                TextButton(
                                    onClick = {
                                        showAll = false
                                        onApplyPreset(preset)
                                    },
                                    enabled = enabled,
                                ) {
                                    Text(stringResource(R.string.param_edit_apply))
                                }
                            },
                            modifier = Modifier.clickable(enabled = enabled) {
                                showAll = false
                                onApplyPreset(preset)
                            },
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

private const val INLINE_PRESET_LIMIT = 6
