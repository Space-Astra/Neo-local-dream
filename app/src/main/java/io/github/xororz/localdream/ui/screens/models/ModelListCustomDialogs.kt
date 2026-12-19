package io.github.xororz.localdream.ui.screens.models

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.documentfile.provider.DocumentFile
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.ModelStorage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class LoRAFile(val uri: Uri, val weight: Float = 1.0f)

private fun getCleanFileName(uri: Uri): String = cleanPickerFileName(uri.lastPathSegment)

@Composable
fun CustomNpuModelDialog(context: Context, onDismiss: () -> Unit, onModelAdded: (String, Uri) -> Unit) {
    var modelName by remember { mutableStateOf("") }
    var selectedZipUri by remember { mutableStateOf<Uri?>(null) }
    val isIdReserved = isCustomModelIdReserved(modelName, ModelStorage.ignoresCase(context))

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let {
            selectedZipUri = it
            if (modelName.isBlank()) {
                getFileNameFromUri(context, it)?.let { fileName ->
                    modelName = deriveCustomNpuModelName(fileName)
                }
            }
        }
    }

    val selectedZipFileName = selectedZipUri?.let { getCleanFileName(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_custom_npu_model)) },
        text = {
            CustomNpuModelDialogContent(
                modelName = modelName,
                onModelNameChange = { modelName = it },
                isIdReserved = isIdReserved,
                selectedZipFileName = selectedZipFileName,
                onPickZip = { zipPickerLauncher.launch("application/zip") },
            )
        },
        confirmButton = {
            val canConfirm = canConfirmCustomModelImport(
                modelName = modelName,
                hasSelectedFile = selectedZipUri != null,
                isIdReserved = isIdReserved,
            )
            TextButton(
                onClick = {
                    val zipUri = selectedZipUri
                    if (canConfirmCustomModelImport(modelName, zipUri != null, isIdReserved)) {
                        onModelAdded(modelName, zipUri!!)
                    }
                },
                enabled = canConfirm,
            ) {
                Text(stringResource(R.string.add_model))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@Composable
fun CustomModelDialog(
    context: Context,
    onDismiss: () -> Unit,
    onModelAdded: (String, Uri, Int, List<LoRAFile>) -> Unit,
) {
    var modelName by remember { mutableStateOf("") }
    var selectedFileUri by remember { mutableStateOf<Uri?>(null) }
    var clipSkip by remember { mutableIntStateOf(1) }
    var selectedLoraFiles by remember { mutableStateOf<List<LoRAFile>>(emptyList()) }
    val isIdReserved = isCustomModelIdReserved(modelName, ModelStorage.ignoresCase(context))

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let {
            selectedFileUri = it
            if (modelName.isBlank()) {
                getFileNameFromUri(context, it)?.let { fileName ->
                    modelName = deriveCustomModelName(fileName)
                }
            }
        }
    }

    val loraPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let { picked ->
            selectedLoraFiles = appendLoRAIfAbsent(
                selectedLoraFiles,
                LoRAFile(picked),
            ) { existing, candidate -> existing.uri == candidate.uri }
        }
    }

    var savedLoras by remember { mutableStateOf<List<File>>(emptyList()) }
    var showSavedLoraPicker by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        savedLoras = withContext(Dispatchers.IO) {
            val dir = ModelStorage.lorasDir(context)
            if (dir.isDirectory) {
                sortLoraLibraryFiles(dir.listFiles()?.toList().orEmpty())
            } else {
                emptyList()
            }
        }
    }

    if (showSavedLoraPicker) {
        CustomSavedLoraPickerDialog(
            savedLoras = savedLoras,
            onPick = { file ->
                val fileUri = Uri.fromFile(file)
                selectedLoraFiles = appendLoRAIfAbsent(
                    selectedLoraFiles,
                    LoRAFile(fileUri),
                ) { existing, candidate -> existing.uri == candidate.uri }
                showSavedLoraPicker = false
            },
            onDismiss = { showSavedLoraPicker = false },
        )
    }

    val selectedFileName = selectedFileUri?.let { getCleanFileName(it) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_custom_model)) },
        text = {
            CustomModelDialogContent(
                modelName = modelName,
                onModelNameChange = { modelName = it },
                isIdReserved = isIdReserved,
                clipSkip = clipSkip,
                onClipSkipChange = { clipSkip = it },
                selectedFileName = selectedFileName,
                onPickFile = { filePickerLauncher.launch("application/octet-stream") },
                selectedLoraFiles = selectedLoraFiles,
                hasSavedLoras = savedLoras.isNotEmpty(),
                onAddLora = { loraPickerLauncher.launch("application/octet-stream") },
                onOpenSavedLoras = { showSavedLoraPicker = true },
                onRemoveLora = { index ->
                    selectedLoraFiles = removeLoRAAt(selectedLoraFiles, index)
                },
                onLoraWeightChange = { index, newWeight ->
                    selectedLoraFiles = updateLoRAWeightAt(
                        selectedLoraFiles,
                        index,
                        newWeight,
                    ) { file, weight -> file.copy(weight = weight) }
                },
            )
        },
        confirmButton = {
            val canConfirm = canConfirmCustomModelImport(
                modelName = modelName,
                hasSelectedFile = selectedFileUri != null,
                isIdReserved = isIdReserved,
            )
            TextButton(
                onClick = {
                    val fileUri = selectedFileUri
                    if (canConfirmCustomModelImport(modelName, fileUri != null, isIdReserved)) {
                        onModelAdded(modelName, fileUri!!, clipSkip, selectedLoraFiles)
                    }
                },
                enabled = canConfirm,
            ) {
                Text(stringResource(R.string.add_model))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

private fun getFileNameFromUri(context: Context, uri: Uri): String? = try {
    when (uri.scheme) {
        "content" -> {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex != -1) {
                    cursor.getString(nameIndex)
                } else {
                    null
                }
            }
        }

        "file" -> {
            uri.lastPathSegment
        }

        else -> {
            DocumentFile.fromSingleUri(context, uri)?.name
        }
    }
} catch (e: Exception) {
    Log.e("GetFileName", "Get file name from uri failed", e)
    null
}
