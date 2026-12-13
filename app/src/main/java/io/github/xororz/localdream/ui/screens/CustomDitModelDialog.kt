package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DitEngine
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.storage.SharedBlobRecord
import io.github.xororz.localdream.data.storage.SharedComponentStore
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

sealed class DitSlotSource {
    data class LocalUri(val uri: Uri, val displayName: String) : DitSlotSource()
    data class SharedBlob(val record: SharedBlobRecord) : DitSlotSource()
}

data class CustomDitAssemblyRequest(
    val modelName: String,
    val ditKind: String,
    val ditWeight: DitSlotSource,
    val llm: DitSlotSource,
    val llmVision: DitSlotSource?,
    val vae: DitSlotSource,
    val tokenizer: DitSlotSource,
)

internal object CustomDitAssemblyHelper {
    val SUPPORTED_DIT_KINDS = listOf("zimage", "klein", "qwen21", "krea2turbo")

    fun requiresVisionProjector(ditKind: String): Boolean = ditKind == "qwen21" || ditKind == "krea2turbo"

    fun resolveDitWeightFileName(originalFileName: String): String {
        val lower = originalFileName.lowercase()
        return when {
            lower.endsWith(".gguf") -> "dit.gguf"
            lower.contains("convrot") || lower.contains("w4a4") || lower.contains("int4") -> DitEngine.CONVROT_DIT
            else -> "dit.safetensors"
        }
    }
}

@Composable
internal fun DownloadModelConfirmDialog(
    model: Model,
    isAnotherDownloadActive: Boolean,
    onConfirm: (variantKey: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val variants = remember(model) { model.availableVariants.values.toList() }
    var chosenVariantKey by remember(model.id) { mutableStateOf(model.selectedVariantKey) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isAnotherDownloadActive) R.string.download_enqueue_title else R.string.download_model,
                ),
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        if (isAnotherDownloadActive) {
                            R.string.download_enqueue_hint
                        } else {
                            R.string.download_model_hint
                        },
                        model.name,
                    ),
                )

                if (variants.size > 1) {
                    HorizontalDivider()
                    Text(
                        text = stringResource(R.string.download_variant_picker_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    variants.forEach { variant ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = chosenVariantKey == variant.key,
                                onClick = { chosenVariantKey = variant.key },
                            )
                            Column(modifier = Modifier.padding(start = 4.dp)) {
                                Text(
                                    text = variant.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                )
                                val sizeText = variant.approximateSize ?: model.approximateSize
                                Text(
                                    text = sizeText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val overrideKey = if (variants.size > 1) chosenVariantKey else null
                    onConfirm(overrideKey)
                },
            ) {
                Text(
                    stringResource(
                        if (isAnotherDownloadActive) R.string.download_enqueue_action else R.string.confirm,
                    ),
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CustomDitModelDialog(
    context: Context,
    existingIds: Set<String>,
    onDismiss: () -> Unit,
    onAssemble: (CustomDitAssemblyRequest) -> Unit,
) {
    var modelName by remember { mutableStateOf("") }
    var ditKind by remember { mutableStateOf("zimage") }
    var ditSlot by remember { mutableStateOf<DitSlotSource?>(null) }
    var llmSlot by remember { mutableStateOf<DitSlotSource?>(null) }
    var visionSlot by remember { mutableStateOf<DitSlotSource?>(null) }
    var vaeSlot by remember { mutableStateOf<DitSlotSource?>(null) }
    var tokenizerSlot by remember { mutableStateOf<DitSlotSource?>(null) }
    var sharedBlobs by remember { mutableStateOf<List<SharedBlobRecord>>(emptyList()) }

    LaunchedEffect(Unit) {
        sharedBlobs = withContext(Dispatchers.IO) {
            SharedComponentStore.getInstance(context).listAvailableBlobs()
        }
    }

    val needsVision = CustomDitAssemblyHelper.requiresVisionProjector(ditKind)
    val derivedId = modelName.replace(" ", "")
    val isReserved = derivedId.isNotEmpty() &&
        ModelRepository.isReservedModelId(derivedId, ModelStorage.ignoresCase(context))
    val isDuplicate = derivedId.isNotEmpty() && derivedId in existingIds
    val nameError = when {
        isReserved -> stringResource(R.string.custom_model_id_reserved)
        isDuplicate -> stringResource(R.string.rename_name_exists)
        else -> null
    }

    val ditPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) ditSlot = DitSlotSource.LocalUri(uri, queryUriDisplayName(context, uri))
    }
    val llmPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) llmSlot = DitSlotSource.LocalUri(uri, queryUriDisplayName(context, uri))
    }
    val visionPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) visionSlot = DitSlotSource.LocalUri(uri, queryUriDisplayName(context, uri))
    }
    val vaePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vaeSlot = DitSlotSource.LocalUri(uri, queryUriDisplayName(context, uri))
    }
    val tokPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) tokenizerSlot = DitSlotSource.LocalUri(uri, queryUriDisplayName(context, uri))
    }

    val canAssemble = derivedId.isNotEmpty() &&
        nameError == null &&
        ditSlot != null &&
        llmSlot != null &&
        vaeSlot != null &&
        tokenizerSlot != null &&
        (!needsVision || visionSlot != null)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.custom_dit_dialog_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.custom_dit_dialog_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text(stringResource(R.string.rename_model_label)) },
                    singleLine = true,
                    isError = nameError != null,
                    supportingText = nameError?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.custom_dit_arch_label),
                    style = MaterialTheme.typography.labelLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CustomDitAssemblyHelper.SUPPORTED_DIT_KINDS.forEach { kind ->
                        FilterChip(
                            selected = ditKind == kind,
                            onClick = { ditKind = kind },
                            label = { Text(kind.uppercase()) },
                        )
                    }
                }

                DitComponentSlotRow(
                    title = stringResource(R.string.custom_dit_slot_dit),
                    source = ditSlot,
                    matchingShared = emptyList(),
                    onPickLocal = { ditPicker.launch(arrayOf("*/*")) },
                    onPickShared = { ditSlot = DitSlotSource.SharedBlob(it) },
                )
                DitComponentSlotRow(
                    title = stringResource(R.string.custom_dit_slot_llm),
                    source = llmSlot,
                    matchingShared = sharedBlobs.filter { it.fileName == "llm.gguf" },
                    onPickLocal = { llmPicker.launch(arrayOf("*/*")) },
                    onPickShared = { llmSlot = DitSlotSource.SharedBlob(it) },
                )
                if (needsVision) {
                    DitComponentSlotRow(
                        title = stringResource(R.string.custom_dit_slot_vision),
                        source = visionSlot,
                        matchingShared = sharedBlobs.filter { it.fileName == "llm_vision.gguf" },
                        onPickLocal = { visionPicker.launch(arrayOf("*/*")) },
                        onPickShared = { visionSlot = DitSlotSource.SharedBlob(it) },
                    )
                }
                DitComponentSlotRow(
                    title = stringResource(R.string.custom_dit_slot_vae),
                    source = vaeSlot,
                    matchingShared = sharedBlobs.filter { it.fileName == "vae.safetensors" },
                    onPickLocal = { vaePicker.launch(arrayOf("*/*")) },
                    onPickShared = { vaeSlot = DitSlotSource.SharedBlob(it) },
                )
                DitComponentSlotRow(
                    title = stringResource(R.string.custom_dit_slot_tokenizer),
                    source = tokenizerSlot,
                    matchingShared = sharedBlobs.filter { it.fileName == "tokenizer.json" },
                    onPickLocal = { tokPicker.launch(arrayOf("*/*")) },
                    onPickShared = { tokenizerSlot = DitSlotSource.SharedBlob(it) },
                )
            }
        },
        confirmButton = {
            Button(
                enabled = canAssemble,
                onClick = {
                    onAssemble(
                        CustomDitAssemblyRequest(
                            modelName = derivedId,
                            ditKind = ditKind,
                            ditWeight = ditSlot!!,
                            llm = llmSlot!!,
                            llmVision = if (needsVision) visionSlot else null,
                            vae = vaeSlot!!,
                            tokenizer = tokenizerSlot!!,
                        ),
                    )
                },
            ) {
                Text(stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DitComponentSlotRow(
    title: String,
    source: DitSlotSource?,
    matchingShared: List<SharedBlobRecord>,
    onPickLocal: () -> Unit,
    onPickShared: (SharedBlobRecord) -> Unit,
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
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            val summary = when (source) {
                is DitSlotSource.LocalUri -> source.displayName

                is DitSlotSource.SharedBlob -> stringResource(
                    R.string.custom_dit_reusing_shared,
                    source.record.sharedKey,
                    AssetInventoryRepository.formatBytes(source.record.sizeBytes),
                )

                null -> stringResource(R.string.custom_dit_not_selected)
            }
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = if (source != null) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            OutlinedButton(
                onClick = onPickLocal,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.custom_dit_pick_file))
            }
            if (matchingShared.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    matchingShared.forEach { blob ->
                        FilterChip(
                            selected = (source as? DitSlotSource.SharedBlob)?.record?.sharedKey == blob.sharedKey,
                            onClick = { onPickShared(blob) },
                            label = { Text(blob.sharedKey) },
                        )
                    }
                }
            }
        }
    }
}

internal suspend fun assembleCustomDitModel(
    context: Context,
    request: CustomDitAssemblyRequest,
    onProgress: (String) -> Unit,
): Result<Unit> = withContext(Dispatchers.IO) {
    val modelId = request.modelName
    val modelDir = File(Model.getModelsDir(context), modelId)
    val sharedStore = SharedComponentStore.getInstance(context)
    runCatching {
        require(!modelDir.exists()) { "Model directory already exists: $modelId" }
        modelDir.mkdirs()

        val ditFileName = when (val src = request.ditWeight) {
            is DitSlotSource.LocalUri -> CustomDitAssemblyHelper.resolveDitWeightFileName(src.displayName)
            is DitSlotSource.SharedBlob -> CustomDitAssemblyHelper.resolveDitWeightFileName(src.record.fileName)
        }
        val slots = buildList {
            add(ditFileName to request.ditWeight)
            add("llm.gguf" to request.llm)
            request.llmVision?.let { add("llm_vision.gguf" to it) }
            add("vae.safetensors" to request.vae)
            add("tokenizer.json" to request.tokenizer)
        }

        for ((targetName, source) in slots) {
            withContext(Dispatchers.Main) { onProgress(targetName) }
            val dest = File(modelDir, targetName)
            when (source) {
                is DitSlotSource.SharedBlob -> {
                    val res = sharedStore.materializeIntoModel(
                        sharedKey = source.record.sharedKey,
                        modelId = modelId,
                        targetFile = dest,
                    )
                    if (res == null) {
                        throw IOException("Shared component missing: ${source.record.sharedKey}")
                    }
                }

                is DitSlotSource.LocalUri -> {
                    context.contentResolver.openInputStream(source.uri)?.use { input ->
                        dest.outputStream().buffered(64 * 1024).use { output ->
                            input.copyTo(output, bufferSize = 64 * 1024)
                        }
                    } ?: throw IOException("Cannot open selected file: ${source.displayName}")
                    if (dest.length() <= 0L) {
                        throw IOException("Selected file is empty: ${source.displayName}")
                    }
                }
            }
        }

        val marker = Model.markerFileName(request.ditKind)
        require(marker.isNotEmpty()) { "Unsupported DiT kind: ${request.ditKind}" }
        File(modelDir, marker).createNewFile()
        Unit
    }.onFailure {
        sharedStore.releaseModelRefs(modelId)
        modelDir.deleteRecursively()
    }
}

private fun queryUriDisplayName(context: Context, uri: Uri): String = context.contentResolver
    .query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file"
