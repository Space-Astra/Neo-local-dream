package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.db.GenerationPresetEntity

@Composable
internal fun AssetPresetsEditorDialog(
    initial: GenerationPresetEntity?,
    onDismiss: () -> Unit,
    onSave: (GenerationPresetEntity) -> Unit,
) {
    var draft by remember(initial) { mutableStateOf(AssetPresetEditorDraft.from(initial)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.assets_preset_add else R.string.assets_preset_edit,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = draft.name,
                    onValueChange = { draft = draft.copy(name = it) },
                    label = { Text(stringResource(R.string.assets_preset_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.category,
                    onValueChange = { draft = draft.copy(category = it) },
                    label = { Text(stringResource(R.string.assets_preset_category)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.prompt,
                    onValueChange = { draft = draft.copy(prompt = it) },
                    label = { Text(stringResource(R.string.assets_preset_prompt)) },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = draft.negativePrompt,
                    onValueChange = { draft = draft.copy(negativePrompt = it) },
                    label = { Text(stringResource(R.string.assets_preset_negative)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.stepsText,
                        onValueChange = { draft = draft.copy(stepsText = it) },
                        label = { Text(stringResource(R.string.assets_preset_steps)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = draft.cfgText,
                        onValueChange = { draft = draft.copy(cfgText = it) },
                        label = { Text(stringResource(R.string.assets_preset_cfg)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = draft.scheduler,
                    onValueChange = { draft = draft.copy(scheduler = it) },
                    label = { Text(stringResource(R.string.assets_preset_scheduler)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(draft.toEntity(initial)) },
                enabled = draft.canSave,
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
