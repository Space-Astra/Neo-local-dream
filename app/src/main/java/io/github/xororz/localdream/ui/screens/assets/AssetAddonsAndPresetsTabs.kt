package io.github.xororz.localdream.ui.screens.assets

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.SettingsBackupRestore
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DictionaryState
import io.github.xororz.localdream.data.ImportResult
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.PresetRepository
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.EmbeddingArch
import io.github.xororz.localdream.data.assets.EmbeddingAssetItem
import io.github.xororz.localdream.data.assets.LoraAssetItem
import io.github.xororz.localdream.data.assets.StorageOverview
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import io.github.xororz.localdream.ui.screens.ModelStorageSection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AssetAddonsTab(
    embeddings: List<EmbeddingAssetItem>,
    loras: List<LoraAssetItem>,
    inventoryRepo: AssetInventoryRepository,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var embeddingToDelete by remember { mutableStateOf<EmbeddingAssetItem?>(null) }
    var loraToDelete by remember { mutableStateOf<LoraAssetItem?>(null) }

    val msgEmbeddingImported = stringResource(R.string.embedding_imported)
    val msgEmbeddingFailed = stringResource(R.string.embedding_import_failed)
    val msgLoraImported = stringResource(R.string.assets_loras_import_success)
    val msgLoraFailed = stringResource(R.string.assets_loras_import_failed)
    val msgTriggerCopied = stringResource(R.string.assets_trigger_copied)
    val msgDeleted = stringResource(R.string.delete_success)
    val msgUnknown = stringResource(R.string.unknown_error)

    val embeddingPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            inventoryRepo.importEmbedding(uri)
                .onSuccess { Toast.makeText(context, msgEmbeddingImported, Toast.LENGTH_SHORT).show() }
                .onFailure { err ->
                    Toast.makeText(
                        context,
                        msgEmbeddingFailed.format(err.message ?: msgUnknown),
                        Toast.LENGTH_LONG,
                    ).show()
                }
        }
    }

    val loraPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            inventoryRepo.importLora(uri)
                .onSuccess { file ->
                    Toast.makeText(
                        context,
                        msgLoraImported.format(file.nameWithoutExtension),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                .onFailure { err ->
                    Toast.makeText(
                        context,
                        msgLoraFailed.format(err.message ?: msgUnknown),
                        Toast.LENGTH_LONG,
                    ).show()
                }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "section_embeddings_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.assets_embeddings_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                FilledTonalButton(onClick = { embeddingPicker.launch("application/octet-stream") }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.import_embedding))
                }
            }
        }

        if (embeddings.isEmpty()) {
            item(key = "embeddings_empty") {
                Text(
                    text = stringResource(R.string.no_embeddings),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        } else {
            items(embeddings, key = { "emb_${it.file.absolutePath}" }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = item.triggerWord,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (item.arch != EmbeddingArch.UNKNOWN) {
                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = MaterialTheme.colorScheme.tertiaryContainer,
                                    ) {
                                        Text(
                                            text = item.arch.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                            Text(
                                text = AssetInventoryRepository.formatBytes(item.sizeBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row {
                            IconButton(
                                onClick = {
                                    copyToClipboard(context, item.triggerWord, item.triggerWord)
                                    Toast.makeText(
                                        context,
                                        msgTriggerCopied.format(item.triggerWord),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                },
                            ) {
                                Icon(
                                    Icons.Default.ContentCopy,
                                    contentDescription = stringResource(R.string.assets_copy_trigger),
                                )
                            }
                            IconButton(
                                onClick = { embeddingToDelete = item },
                                colors = IconButtonDefaults.iconButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                            }
                        }
                    }
                }
            }
        }

        item(key = "section_loras_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.assets_loras_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                FilledTonalButton(onClick = { loraPicker.launch("application/octet-stream") }) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.assets_loras_import))
                }
            }
        }

        if (loras.isEmpty()) {
            item(key = "loras_empty") {
                Text(
                    text = stringResource(R.string.assets_loras_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        } else {
            items(loras, key = { "lora_${it.file.absolutePath}" }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = AssetInventoryRepository.formatBytes(item.sizeBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { loraToDelete = item },
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }
                }
            }
        }
    }

    embeddingToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { embeddingToDelete = null },
            title = { Text(stringResource(R.string.delete_embedding)) },
            text = { Text(stringResource(R.string.delete_embedding_confirm, target.file.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        embeddingToDelete = null
                        scope.launch {
                            if (inventoryRepo.deleteEmbedding(target.file)) {
                                Toast.makeText(context, msgDeleted, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { embeddingToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    loraToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { loraToDelete = null },
            title = { Text(stringResource(R.string.delete)) },
            text = { Text(stringResource(R.string.assets_loras_delete_confirm, target.displayName)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        loraToDelete = null
                        scope.launch {
                            if (inventoryRepo.deleteLora(target.file)) {
                                Toast.makeText(context, msgDeleted, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { loraToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
internal fun AssetDictionariesAndPresetsTab(
    tagState: DictionaryState,
    tagRepo: TagAutocompleteRepository,
    presets: List<GenerationPresetEntity>,
    presetRepo: PresetRepository,
    onChanged: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var tagImportBusy by remember { mutableStateOf(false) }
    var editingPreset by remember { mutableStateOf<GenerationPresetEntity?>(null) }
    var showCreatePresetDialog by remember { mutableStateOf(false) }
    var presetToDelete by remember { mutableStateOf<GenerationPresetEntity?>(null) }

    val msgTagImportFailed = stringResource(R.string.tag_import_failed)
    val msgPresetCopied = stringResource(R.string.assets_preset_copied)
    val msgPresetInvalid = stringResource(R.string.assets_preset_import_invalid)

    val mainCsvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        tagImportBusy = true
        scope.launch {
            val name = queryDisplayName(context, uri)
            val result = tagRepo.importMainCsv(uri, name)
            tagImportBusy = false
            val msg = when (result) {
                is ImportResult.Success -> resources.getQuantityString(
                    R.plurals.tag_import_success,
                    result.lineCount,
                    result.lineCount,
                )

                is ImportResult.Error -> msgTagImportFailed
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            onChanged()
        }
    }

    val translationCsvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        tagImportBusy = true
        scope.launch {
            val name = queryDisplayName(context, uri)
            val result = tagRepo.importTranslationCsv(uri, name)
            tagImportBusy = false
            val msg = when (result) {
                is ImportResult.Success -> resources.getQuantityString(
                    R.plurals.tag_import_success,
                    result.lineCount,
                    result.lineCount,
                )

                is ImportResult.Error -> msgTagImportFailed
            }
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            onChanged()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "tag_dict_section") {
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
                    Text(
                        text = stringResource(R.string.tag_main_dictionary),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        text = if (tagState.mainImported) {
                            pluralStringResource(
                                R.plurals.tag_imported_status,
                                tagState.mainEntryCount,
                                tagState.mainFileName ?: "",
                                tagState.mainEntryCount,
                            )
                        } else {
                            stringResource(R.string.tag_main_dictionary_hint)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { mainCsvPicker.launch("*/*") },
                            enabled = !tagImportBusy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                stringResource(
                                    if (tagState.mainImported) R.string.tag_reimport else R.string.tag_import,
                                ),
                            )
                        }
                        if (tagState.mainImported) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { tagRepo.clearMainCsv() }
                                        onChanged()
                                    }
                                },
                                enabled = !tagImportBusy,
                            ) {
                                Text(stringResource(R.string.tag_clear))
                            }
                        }
                    }

                    Text(
                        text = stringResource(R.string.tag_translation_dictionary),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    Text(
                        text = if (tagState.translationImported) {
                            pluralStringResource(
                                R.plurals.tag_imported_status,
                                tagState.translationEntryCount,
                                tagState.translationFileName ?: "",
                                tagState.translationEntryCount,
                            )
                        } else {
                            stringResource(R.string.tag_translation_dictionary_hint)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(
                            onClick = { translationCsvPicker.launch("*/*") },
                            enabled = !tagImportBusy,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                stringResource(
                                    if (tagState.translationImported) R.string.tag_reimport else R.string.tag_import,
                                ),
                            )
                        }
                        if (tagState.translationImported) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        withContext(Dispatchers.IO) { tagRepo.clearTranslationCsv() }
                                        onChanged()
                                    }
                                },
                                enabled = !tagImportBusy,
                            ) {
                                Text(stringResource(R.string.tag_clear))
                            }
                        }
                    }
                }
            }
        }

        item(key = "presets_header") {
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
                        onClick = { showCreatePresetDialog = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.assets_preset_add))
                    }
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clipText = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                            if (clipText.isNullOrBlank()) {
                                Toast.makeText(context, msgPresetInvalid, Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            scope.launch {
                                val imported = presetRepo.importFromSharePayload(
                                    name = "Preset ${presets.size + 1}",
                                    rawClipboard = clipText,
                                )
                                if (imported == null) {
                                    Toast.makeText(context, msgPresetInvalid, Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.assets_preset_import_clipboard))
                    }
                }
            }
        }

        if (presets.isEmpty()) {
            item(key = "presets_empty") {
                Text(
                    text = stringResource(R.string.assets_presets_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
        } else {
            items(presets, key = { "preset_${it.id}" }) { preset ->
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
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            presetRepo.toggleFavorite(preset.id, !preset.favorite)
                                        }
                                    },
                                ) {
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
                                IconButton(
                                    onClick = {
                                        val payload = presetRepo.exportToSharePayload(preset, useBase64 = true)
                                        copyToClipboard(context, preset.name, payload)
                                        Toast.makeText(context, msgPresetCopied, Toast.LENGTH_SHORT).show()
                                    },
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null)
                                }
                                IconButton(onClick = { editingPreset = preset }) {
                                    Icon(Icons.Default.Edit, contentDescription = null)
                                }
                                IconButton(
                                    onClick = { presetToDelete = preset },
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
                        val meta = buildList {
                            preset.steps?.let { add("Steps $it") }
                            preset.cfg?.let { add("CFG $it") }
                            preset.scheduler?.takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                        if (meta.isNotEmpty()) {
                            Text(
                                text = meta.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePresetDialog || editingPreset != null) {
        PresetEditorDialog(
            initial = editingPreset,
            onDismiss = {
                showCreatePresetDialog = false
                editingPreset = null
            },
            onSave = { entity ->
                showCreatePresetDialog = false
                editingPreset = null
                scope.launch { presetRepo.savePreset(entity) }
            },
        )
    }

    presetToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { presetToDelete = null },
            title = { Text(stringResource(R.string.delete)) },
            text = { Text(stringResource(R.string.assets_preset_delete_confirm, target.name)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        presetToDelete = null
                        scope.launch { presetRepo.deletePreset(target.id) }
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { presetToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun PresetEditorDialog(
    initial: GenerationPresetEntity?,
    onDismiss: () -> Unit,
    onSave: (GenerationPresetEntity) -> Unit,
) {
    var name by remember(initial) { mutableStateOf(initial?.name ?: "") }
    var category by remember(initial) { mutableStateOf(initial?.category ?: "") }
    var prompt by remember(initial) { mutableStateOf(initial?.prompt ?: "") }
    var negative by remember(initial) { mutableStateOf(initial?.negativePrompt ?: "") }
    var stepsText by remember(initial) { mutableStateOf(initial?.steps?.toString() ?: "") }
    var cfgText by remember(initial) { mutableStateOf(initial?.cfg?.toString() ?: "") }
    var scheduler by remember(initial) { mutableStateOf(initial?.scheduler ?: "") }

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
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.assets_preset_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text(stringResource(R.string.assets_preset_category)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = prompt,
                    onValueChange = { prompt = it },
                    label = { Text(stringResource(R.string.assets_preset_prompt)) },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = negative,
                    onValueChange = { negative = it },
                    label = { Text(stringResource(R.string.assets_preset_negative)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stepsText,
                        onValueChange = { stepsText = it },
                        label = { Text(stringResource(R.string.assets_preset_steps)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = cfgText,
                        onValueChange = { cfgText = it },
                        label = { Text(stringResource(R.string.assets_preset_cfg)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = scheduler,
                    onValueChange = { scheduler = it },
                    label = { Text(stringResource(R.string.assets_preset_scheduler)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initial ?: GenerationPresetEntity(name = name.trim())).copy(
                            name = name.trim(),
                            category = category.trim(),
                            prompt = prompt,
                            negativePrompt = negative,
                            steps = stepsText.trim().toIntOrNull(),
                            cfg = cfgText.trim().toFloatOrNull(),
                            scheduler = scheduler.trim().ifBlank { null },
                        ),
                    )
                },
                enabled = name.isNotBlank(),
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

@Composable
internal fun AssetStorageAndCacheTab(
    overview: StorageOverview,
    inventoryRepo: AssetInventoryRepository,
    onOpenBackup: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val msgFreed = stringResource(R.string.assets_cache_cleared_bytes)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "cache_breakdown") {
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
                        text = stringResource(R.string.assets_cache_breakdown),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    CacheActionRow(
                        title = stringResource(R.string.assets_cache_temp_files),
                        sizeBytes = overview.cleanableTempBytes,
                        onClear = {
                            scope.launch {
                                val freed = inventoryRepo.cleanTempFiles()
                                Toast.makeText(
                                    context,
                                    msgFreed.format(AssetInventoryRepository.formatBytes(freed)),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                    CacheActionRow(
                        title = stringResource(R.string.assets_cache_image_cache),
                        sizeBytes = overview.appCacheBytes,
                        onClear = {
                            scope.launch {
                                val freed = inventoryRepo.clearAppImageCache()
                                Toast.makeText(
                                    context,
                                    msgFreed.format(AssetInventoryRepository.formatBytes(freed)),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                    CacheActionRow(
                        title = stringResource(R.string.assets_cache_model_caches),
                        sizeBytes = overview.modelCacheBytes,
                        onClear = {
                            scope.launch {
                                val freed = inventoryRepo.clearAllModelCaches()
                                Toast.makeText(
                                    context,
                                    msgFreed.format(AssetInventoryRepository.formatBytes(freed)),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                        },
                    )
                }
            }
        }

        if (ModelStorage.isChoiceShown(context)) {
            item(key = "storage_location_section") {
                ModelStorageSection()
            }
        }

        item(key = "backup_restore_card") {
            Card(
                onClick = onOpenBackup,
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.SettingsBackupRestore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.backup_restore),
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}

@Composable
private fun CacheActionRow(
    title: String,
    sizeBytes: Long,
    onClear: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = AssetInventoryRepository.formatBytes(sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(
            onClick = onClear,
            enabled = sizeBytes > 0L,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(stringResource(R.string.assets_cache_clear_action))
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private suspend fun queryDisplayName(context: Context, uri: android.net.Uri): String? = withContext(Dispatchers.IO) {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
    }
}
