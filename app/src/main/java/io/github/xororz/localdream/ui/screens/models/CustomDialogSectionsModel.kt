package io.github.xororz.localdream.ui.screens.models

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import java.io.File

@Composable
internal fun CustomModelDialogContent(
    modelName: String,
    onModelNameChange: (String) -> Unit,
    isIdReserved: Boolean,
    clipSkip: Int,
    onClipSkipChange: (Int) -> Unit,
    selectedFileName: String?,
    onPickFile: () -> Unit,
    selectedLoraFiles: List<LoRAFile>,
    hasSavedLoras: Boolean,
    onAddLora: () -> Unit,
    onOpenSavedLoras: () -> Unit,
    onRemoveLora: (Int) -> Unit,
    onLoraWeightChange: (Int, Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.custom_model_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        CustomModelNameField(
            modelName = modelName,
            onModelNameChange = onModelNameChange,
            isIdReserved = isIdReserved,
        )
        CustomClipSkipSection(clipSkip = clipSkip, onClipSkipChange = onClipSkipChange)
        CustomFilledPickerButton(
            icon = Icons.Default.Folder,
            text = selectedFileName?.let { stringResource(R.string.file_selected) }
                ?: stringResource(R.string.select_model_file),
            onClick = onPickFile,
        )
        selectedFileName?.let { CustomSelectedFileLabel(fileName = it) }
        CustomLoraSection(
            selectedLoraFiles = selectedLoraFiles,
            hasSavedLoras = hasSavedLoras,
            onAddLora = onAddLora,
            onOpenSavedLoras = onOpenSavedLoras,
            onRemoveLora = onRemoveLora,
            onLoraWeightChange = onLoraWeightChange,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CustomClipSkipSection(clipSkip: Int, onClipSkipChange: (Int) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                ButtonGroupDefaults.ConnectedSpaceBetween,
            ),
        ) {
            ToggleButton(
                checked = clipSkip == 1,
                onCheckedChange = { checked -> if (checked) onClipSkipChange(1) },
                shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                modifier = Modifier.weight(1f),
            ) {
                Text("Clip Skip 1")
            }
            ToggleButton(
                checked = clipSkip == 2,
                onCheckedChange = { checked -> if (checked) onClipSkipChange(2) },
                shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                modifier = Modifier.weight(1f),
            ) {
                Text("Clip Skip 2")
            }
        }
        Text(
            text = stringResource(R.string.clip_skip_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
internal fun CustomLoraSection(
    selectedLoraFiles: List<LoRAFile>,
    hasSavedLoras: Boolean,
    onAddLora: () -> Unit,
    onOpenSavedLoras: () -> Unit,
    onRemoveLora: (Int) -> Unit,
    onLoraWeightChange: (Int, Float) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = stringResource(R.string.lora_files_optional),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        CustomFilledPickerButton(
            icon = Icons.Default.Add,
            text = stringResource(R.string.add_lora_file),
            onClick = onAddLora,
        )
        if (hasSavedLoras) {
            Spacer(modifier = Modifier.height(6.dp))
            CustomOutlinedPickerButton(
                icon = Icons.Default.Folder,
                text = stringResource(R.string.assets_lora_pick_from_library),
                onClick = onOpenSavedLoras,
            )
        }
        if (selectedLoraFiles.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.selected_lora_files),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            selectedLoraFiles.forEachIndexed { index, loraFile ->
                key(loraFile.uri.toString()) {
                    CustomLoraRow(
                        index = index,
                        fileName = cleanPickerFileName(loraFile.uri.lastPathSegment),
                        weight = loraFile.weight,
                        onRemove = { onRemoveLora(index) },
                        onWeightChange = { newWeight -> onLoraWeightChange(index, newWeight) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomLoraRow(
    index: Int,
    fileName: String,
    weight: Float,
    onRemove: () -> Unit,
    onWeightChange: (Float) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "${index + 1}. $fileName",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            IconButton(
                onClick = onRemove,
                modifier = Modifier.size(24.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "delete",
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.lora_weight),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Slider(
                value = weight,
                onValueChange = onWeightChange,
                valueRange = 0f..2f,
                steps = 39,
                modifier = Modifier
                    .weight(1f)
                    .height(24.dp),
            )
            Text(
                text = "%.2f".format(weight),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(35.dp),
            )
        }
    }
}

@Composable
internal fun CustomSavedLoraPickerDialog(
    savedLoras: List<File>,
    onPick: (File) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.assets_lora_pick_from_library)) },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 280.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(savedLoras, key = { it.absolutePath }) { file ->
                    Card(
                        onClick = { onPick(file) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = file.nameWithoutExtension,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        },
    )
}
