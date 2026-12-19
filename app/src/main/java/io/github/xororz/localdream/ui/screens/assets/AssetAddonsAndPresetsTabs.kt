package io.github.xororz.localdream.ui.screens.assets

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DictionaryState
import io.github.xororz.localdream.data.ImportResult
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.PresetRepository
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.EmbeddingAssetItem
import io.github.xororz.localdream.data.assets.LoraAssetItem
import io.github.xororz.localdream.data.assets.StorageOverview
import io.github.xororz.localdream.data.db.GenerationPresetEntity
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
    val uiState = remember { AssetAddonsStateHolder() }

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
            AssetAddonsSectionHeader(
                title = stringResource(R.string.assets_embeddings_title),
                actionLabel = stringResource(R.string.import_embedding),
                onImportClick = { embeddingPicker.launch("application/octet-stream") },
            )
        }

        if (embeddings.isEmpty()) {
            item(key = "embeddings_empty") {
                AssetAddonsEmptyHint(text = stringResource(R.string.no_embeddings))
            }
        } else {
            items(embeddings, key = { "emb_${it.file.absolutePath}" }) { item ->
                AssetEmbeddingCard(
                    triggerWord = item.triggerWord,
                    archLabel = embeddingArchBadgeLabel(item.arch),
                    sizeLabel = AssetInventoryRepository.formatBytes(item.sizeBytes),
                    onCopyClick = {
                        copyToClipboard(context, item.triggerWord, item.triggerWord)
                        Toast.makeText(
                            context,
                            msgTriggerCopied.format(item.triggerWord),
                            Toast.LENGTH_SHORT,
                        ).show()
                    },
                    onDeleteClick = { uiState.requestEmbeddingDelete(item) },
                )
            }
        }

        item(key = "section_loras_header") {
            AssetAddonsSectionHeader(
                title = stringResource(R.string.assets_loras_title),
                actionLabel = stringResource(R.string.assets_loras_import),
                onImportClick = { loraPicker.launch("application/octet-stream") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
            )
        }

        if (loras.isEmpty()) {
            item(key = "loras_empty") {
                AssetAddonsEmptyHint(text = stringResource(R.string.assets_loras_empty))
            }
        } else {
            items(loras, key = { "lora_${it.file.absolutePath}" }) { item ->
                AssetLoraCard(
                    displayName = item.displayName,
                    sizeLabel = AssetInventoryRepository.formatBytes(item.sizeBytes),
                    onDeleteClick = { uiState.requestLoraDelete(item) },
                )
            }
        }
    }

    uiState.state.embeddingToDelete?.let { target ->
        AssetAddonsDeleteConfirmDialog(
            title = stringResource(R.string.delete_embedding),
            message = stringResource(R.string.delete_embedding_confirm, target.file.name),
            onConfirm = {
                uiState.dismissEmbeddingDelete()
                scope.launch {
                    if (inventoryRepo.deleteEmbedding(target.file)) {
                        Toast.makeText(context, msgDeleted, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = uiState::dismissEmbeddingDelete,
        )
    }

    uiState.state.loraToDelete?.let { target ->
        AssetAddonsDeleteConfirmDialog(
            title = stringResource(R.string.delete),
            message = stringResource(R.string.assets_loras_delete_confirm, target.displayName),
            onConfirm = {
                uiState.dismissLoraDelete()
                scope.launch {
                    if (inventoryRepo.deleteLora(target.file)) {
                        Toast.makeText(context, msgDeleted, Toast.LENGTH_SHORT).show()
                    }
                }
            },
            onDismiss = uiState::dismissLoraDelete,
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
    val uiState = remember { AssetPresetsStateHolder() }

    val msgTagImportFailed = stringResource(R.string.tag_import_failed)
    val msgPresetCopied = stringResource(R.string.assets_preset_copied)
    val msgPresetInvalid = stringResource(R.string.assets_preset_import_invalid)

    val mainCsvPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        uiState.setTagImportBusy(true)
        scope.launch {
            val name = queryDisplayName(context, uri)
            val result = tagRepo.importMainCsv(uri, name)
            uiState.setTagImportBusy(false)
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
        uiState.setTagImportBusy(true)
        scope.launch {
            val name = queryDisplayName(context, uri)
            val result = tagRepo.importTranslationCsv(uri, name)
            uiState.setTagImportBusy(false)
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
            AssetPresetsTagDictionaryCard(
                tagState = tagState,
                busy = uiState.state.tagImportBusy,
                onImportMainClick = { mainCsvPicker.launch("*/*") },
                onClearMainClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { tagRepo.clearMainCsv() }
                        onChanged()
                    }
                },
                onImportTranslationClick = { translationCsvPicker.launch("*/*") },
                onClearTranslationClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { tagRepo.clearTranslationCsv() }
                        onChanged()
                    }
                },
            )
        }

        item(key = "presets_header") {
            AssetPresetsHeader(
                onAddClick = uiState::requestCreatePreset,
                onImportClipboardClick = {
                    val clipText = readClipboardText(context)
                    if (clipText.isNullOrBlank()) {
                        Toast.makeText(context, msgPresetInvalid, Toast.LENGTH_SHORT).show()
                    } else {
                        scope.launch {
                            val imported = presetRepo.importFromSharePayload(
                                name = presetImportName(presets.size),
                                rawClipboard = clipText,
                            )
                            if (imported == null) {
                                Toast.makeText(context, msgPresetInvalid, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                },
            )
        }

        if (presets.isEmpty()) {
            item(key = "presets_empty") {
                AssetPresetsEmptyHint(text = stringResource(R.string.assets_presets_empty))
            }
        } else {
            items(presets, key = { "preset_${it.id}" }) { preset ->
                AssetPresetCard(
                    preset = preset,
                    meta = presetMetaSummary(preset.steps, preset.cfg, preset.scheduler),
                    onToggleFavoriteClick = {
                        scope.launch {
                            presetRepo.toggleFavorite(preset.id, !preset.favorite)
                        }
                    },
                    onCopyClick = {
                        val payload = presetRepo.exportToSharePayload(preset, useBase64 = true)
                        copyToClipboard(context, preset.name, payload)
                        Toast.makeText(context, msgPresetCopied, Toast.LENGTH_SHORT).show()
                    },
                    onEditClick = { uiState.requestEditPreset(preset) },
                    onDeleteClick = { uiState.requestDeletePreset(preset) },
                )
            }
        }
    }

    if (uiState.state.isEditorVisible) {
        AssetPresetsEditorDialog(
            initial = uiState.state.editorInitial,
            onDismiss = uiState::dismissPresetEditor,
            onSave = { entity ->
                uiState.dismissPresetEditor()
                scope.launch { presetRepo.savePreset(entity) }
            },
        )
    }

    uiState.state.presetToDelete?.let { target ->
        AssetPresetsDeleteConfirmDialog(
            presetName = target.name,
            onConfirm = {
                uiState.dismissDeletePreset()
                scope.launch { presetRepo.deletePreset(target.id) }
            },
            onDismiss = uiState::dismissDeletePreset,
        )
    }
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
    val showStorageLocation = ModelStorage.isChoiceShown(context)

    AssetPresetsStorageContent(
        overview = overview,
        showStorageLocation = showStorageLocation,
        onOpenBackup = onOpenBackup,
        onClearTemp = {
            scope.launch {
                val freed = inventoryRepo.cleanTempFiles()
                Toast.makeText(
                    context,
                    msgFreed.format(AssetInventoryRepository.formatBytes(freed)),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        },
        onClearImageCache = {
            scope.launch {
                val freed = inventoryRepo.clearAppImageCache()
                Toast.makeText(
                    context,
                    msgFreed.format(AssetInventoryRepository.formatBytes(freed)),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        },
        onClearModelCaches = {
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
