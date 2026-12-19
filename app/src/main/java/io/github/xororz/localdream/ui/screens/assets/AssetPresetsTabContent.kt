package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DictionaryState
import io.github.xororz.localdream.data.db.GenerationPresetEntity

@Composable
internal fun AssetPresetsTagDictionaryCard(
    tagState: DictionaryState,
    busy: Boolean,
    onImportMainClick: () -> Unit,
    onClearMainClick: () -> Unit,
    onImportTranslationClick: () -> Unit,
    onClearTranslationClick: () -> Unit,
) {
    val mainStatusText = if (tagState.mainImported) {
        pluralStringResource(
            R.plurals.tag_imported_status,
            tagState.mainEntryCount,
            tagState.mainFileName ?: "",
            tagState.mainEntryCount,
        )
    } else {
        stringResource(R.string.tag_main_dictionary_hint)
    }
    val mainActionLabel = stringResource(
        if (tagState.mainImported) R.string.tag_reimport else R.string.tag_import,
    )
    val translationStatusText = if (tagState.translationImported) {
        pluralStringResource(
            R.plurals.tag_imported_status,
            tagState.translationEntryCount,
            tagState.translationFileName ?: "",
            tagState.translationEntryCount,
        )
    } else {
        stringResource(R.string.tag_translation_dictionary_hint)
    }
    val translationActionLabel = stringResource(
        if (tagState.translationImported) R.string.tag_reimport else R.string.tag_import,
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = stringResource(R.string.assets_tag_dicts_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            TagDictionarySection(
                title = stringResource(R.string.tag_main_dictionary),
                statusText = mainStatusText,
                actionLabel = mainActionLabel,
                busy = busy,
                showClear = tagState.mainImported,
                onImportClick = onImportMainClick,
                onClearClick = onClearMainClick,
            )
            TagDictionarySection(
                title = stringResource(R.string.tag_translation_dictionary),
                statusText = translationStatusText,
                actionLabel = translationActionLabel,
                busy = busy,
                showClear = tagState.translationImported,
                onImportClick = onImportTranslationClick,
                onClearClick = onClearTranslationClick,
                titleModifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun ColumnScope.TagDictionarySection(
    title: String,
    statusText: String,
    actionLabel: String,
    busy: Boolean,
    showClear: Boolean,
    onImportClick: () -> Unit,
    onClearClick: () -> Unit,
    titleModifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        modifier = titleModifier,
    )
    Text(
        text = statusText,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(
            onClick = onImportClick,
            enabled = !busy,
            modifier = Modifier.weight(1f),
        ) {
            Text(actionLabel)
        }
        if (showClear) {
            OutlinedButton(
                onClick = onClearClick,
                enabled = !busy,
            ) {
                Text(stringResource(R.string.tag_clear))
            }
        }
    }
}

@Composable
internal fun AssetPresetsHeader(
    onAddClick: () -> Unit,
    onImportClipboardClick: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.assets_presets_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onAddClick,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.assets_preset_add))
            }
            OutlinedButton(
                onClick = onImportClipboardClick,
                modifier = Modifier.weight(1f),
            ) {
                Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(stringResource(R.string.assets_preset_import_clipboard))
            }
        }
    }
}

@Composable
internal fun AssetPresetsEmptyHint(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp),
    )
}

@Composable
internal fun AssetPresetCard(
    preset: GenerationPresetEntity,
    meta: String?,
    onToggleFavoriteClick: () -> Unit,
    onCopyClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = preset.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (preset.category.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = preset.category,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Row {
                    IconButton(onClick = onToggleFavoriteClick) {
                        Icon(
                            imageVector = if (preset.favorite) {
                                Icons.Default.Favorite
                            } else {
                                Icons.Default.FavoriteBorder
                            },
                            contentDescription = null,
                            tint = if (preset.favorite) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(onClick = onCopyClick) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                    }
                    IconButton(onClick = onEditClick) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        colors = IconButtonDefaults.iconButtonColors(
                            contentColor = MaterialTheme.colorScheme.error,
                        ),
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                    }
                }
            }
            if (preset.prompt.isNotBlank()) {
                Text(
                    text = preset.prompt,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (meta != null) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
internal fun AssetPresetsDeleteConfirmDialog(
    presetName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete)) },
        text = { Text(stringResource(R.string.assets_preset_delete_confirm, presetName)) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
