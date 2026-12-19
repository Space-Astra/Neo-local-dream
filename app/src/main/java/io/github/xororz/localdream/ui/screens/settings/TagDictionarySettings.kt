package io.github.xororz.localdream.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DictionaryState

@Composable
internal fun TagDictionarySettings(
    dictionaryState: DictionaryState,
    importInProgress: Boolean,
    onImportMainCsv: () -> Unit,
    onImportTranslationCsv: () -> Unit,
    onClearMainCsv: () -> Unit,
    onClearTranslationCsv: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.tag_main_dictionary),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = if (dictionaryState.mainImported) {
                pluralStringResource(
                    R.plurals.tag_imported_status,
                    dictionaryState.mainEntryCount,
                    dictionaryState.mainFileName ?: "",
                    dictionaryState.mainEntryCount,
                )
            } else {
                stringResource(R.string.tag_main_dictionary_hint)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onImportMainCsv,
                enabled = !importInProgress,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    stringResource(
                        if (dictionaryState.mainImported) {
                            R.string.tag_reimport
                        } else {
                            R.string.tag_import
                        },
                    ),
                )
            }
            if (dictionaryState.mainImported) {
                OutlinedButton(
                    onClick = onClearMainCsv,
                    enabled = !importInProgress,
                ) {
                    Text(stringResource(R.string.tag_clear))
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        Text(
            text = stringResource(R.string.tag_translation_dictionary),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = if (dictionaryState.translationImported) {
                pluralStringResource(
                    R.plurals.tag_imported_status,
                    dictionaryState.translationEntryCount,
                    dictionaryState.translationFileName ?: "",
                    dictionaryState.translationEntryCount,
                )
            } else {
                stringResource(R.string.tag_translation_dictionary_hint)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onImportTranslationCsv,
                enabled = !importInProgress,
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    stringResource(
                        if (dictionaryState.translationImported) {
                            R.string.tag_reimport
                        } else {
                            R.string.tag_import
                        },
                    ),
                )
            }
            if (dictionaryState.translationImported) {
                OutlinedButton(
                    onClick = onClearTranslationCsv,
                    enabled = !importInProgress,
                ) {
                    Text(stringResource(R.string.tag_clear))
                }
            }
        }
    }
}
