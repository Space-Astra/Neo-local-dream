package io.github.xororz.localdream.ui.screens.assets

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DictionaryState
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.PresetRepository
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.EmbeddingAssetItem
import io.github.xororz.localdream.data.assets.LoraAssetItem
import io.github.xororz.localdream.data.assets.StorageOverview
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import kotlinx.coroutines.launch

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

    val addonPickers = rememberAssetCatalogAddonImportPickers(
        scope = scope,
        inventoryRepo = inventoryRepo,
        context = context,
        embeddingImportedMessage = msgEmbeddingImported,
        embeddingFailedTemplate = msgEmbeddingFailed,
        loraImportedTemplate = msgLoraImported,
        loraFailedTemplate = msgLoraFailed,
        unknownError = msgUnknown,
    )

    AssetCatalogSectionsAddonsList(
        embeddings = embeddings,
        loras = loras,
        onImportEmbeddingClick = { addonPickers.launchEmbedding() },
        onImportLoraClick = { addonPickers.launchLora() },
        onCopyTriggerClick = { trigger ->
            copyToClipboard(context, trigger, trigger)
            Toast.makeText(context, msgTriggerCopied.format(trigger), Toast.LENGTH_SHORT).show()
        },
        onDeleteEmbeddingClick = uiState::requestEmbeddingDelete,
        onDeleteLoraClick = uiState::requestLoraDelete,
    )

    AssetCatalogSectionsAddonsDialogs(
        embeddingToDelete = uiState.state.embeddingToDelete,
        loraToDelete = uiState.state.loraToDelete,
        onConfirmEmbeddingDelete = { target ->
            uiState.dismissEmbeddingDelete()
            scope.launch {
                if (inventoryRepo.deleteEmbedding(target.file)) {
                    Toast.makeText(context, msgDeleted, Toast.LENGTH_SHORT).show()
                }
            }
        },
        onDismissEmbeddingDelete = uiState::dismissEmbeddingDelete,
        onConfirmLoraDelete = { target ->
            uiState.dismissLoraDelete()
            scope.launch {
                if (inventoryRepo.deleteLora(target.file)) {
                    Toast.makeText(context, msgDeleted, Toast.LENGTH_SHORT).show()
                }
            }
        },
        onDismissLoraDelete = uiState::dismissLoraDelete,
    )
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

    val csvPickers = rememberAssetCatalogTagCsvPickers(
        scope = scope,
        context = context,
        resources = resources,
        uiState = uiState,
        tagRepo = tagRepo,
        failedMessage = msgTagImportFailed,
        onChanged = onChanged,
    )

    AssetCatalogSectionsPresetsList(
        tagState = tagState,
        tagImportBusy = uiState.state.tagImportBusy,
        presets = presets,
        onImportMainClick = csvPickers.launchMain,
        onClearMainClick = {
            launchAssetCatalogTagCsvClear(scope, onChanged, tagRepo::clearMainCsv)
        },
        onImportTranslationClick = csvPickers.launchTranslation,
        onClearTranslationClick = {
            launchAssetCatalogTagCsvClear(scope, onChanged, tagRepo::clearTranslationCsv)
        },
        onAddPresetClick = uiState::requestCreatePreset,
        onImportClipboardClick = {
            val request = prepareAssetCatalogPresetImport(presets.size, readClipboardText(context))
            if (request == null) {
                Toast.makeText(context, msgPresetInvalid, Toast.LENGTH_SHORT).show()
            } else {
                scope.launch {
                    val imported = presetRepo.importFromSharePayload(request.name, request.rawClipboard)
                    if (imported == null) {
                        Toast.makeText(context, msgPresetInvalid, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        },
        onToggleFavoriteClick = { preset ->
            scope.launch { presetRepo.toggleFavorite(preset.id, !preset.favorite) }
        },
        onCopyPresetClick = { preset ->
            val payload = presetRepo.exportToSharePayload(preset, useBase64 = true)
            copyToClipboard(context, preset.name, payload)
            Toast.makeText(context, msgPresetCopied, Toast.LENGTH_SHORT).show()
        },
        onEditPresetClick = uiState::requestEditPreset,
        onDeletePresetClick = uiState::requestDeletePreset,
    )

    AssetCatalogSectionsPresetDialogs(
        isEditorVisible = uiState.state.isEditorVisible,
        editorInitial = uiState.state.editorInitial,
        presetToDelete = uiState.state.presetToDelete,
        onDismissEditor = uiState::dismissPresetEditor,
        onSavePreset = { entity ->
            uiState.dismissPresetEditor()
            scope.launch { presetRepo.savePreset(entity) }
        },
        onConfirmDelete = { target ->
            uiState.dismissDeletePreset()
            scope.launch { presetRepo.deletePreset(target.id) }
        },
        onDismissDelete = uiState::dismissDeletePreset,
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
