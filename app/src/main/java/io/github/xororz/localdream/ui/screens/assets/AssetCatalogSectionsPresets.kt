package io.github.xororz.localdream.ui.screens.assets

import android.content.Context
import android.content.res.Resources
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.DictionaryState
import io.github.xororz.localdream.data.ImportResult
import io.github.xororz.localdream.data.TagAutocompleteRepository
import io.github.xororz.localdream.data.db.GenerationPresetEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun AssetCatalogSectionsPresetsList(
    tagState: DictionaryState,
    tagImportBusy: Boolean,
    presets: List<GenerationPresetEntity>,
    onImportMainClick: () -> Unit,
    onClearMainClick: () -> Unit,
    onImportTranslationClick: () -> Unit,
    onClearTranslationClick: () -> Unit,
    onAddPresetClick: () -> Unit,
    onImportClipboardClick: () -> Unit,
    onToggleFavoriteClick: (GenerationPresetEntity) -> Unit,
    onCopyPresetClick: (GenerationPresetEntity) -> Unit,
    onEditPresetClick: (GenerationPresetEntity) -> Unit,
    onDeletePresetClick: (GenerationPresetEntity) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "tag_dict_section") {
            AssetPresetsTagDictionaryCard(
                tagState = tagState,
                busy = tagImportBusy,
                onImportMainClick = onImportMainClick,
                onClearMainClick = onClearMainClick,
                onImportTranslationClick = onImportTranslationClick,
                onClearTranslationClick = onClearTranslationClick,
            )
        }

        item(key = "presets_header") {
            AssetPresetsHeader(
                onAddClick = onAddPresetClick,
                onImportClipboardClick = onImportClipboardClick,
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
                    onToggleFavoriteClick = { onToggleFavoriteClick(preset) },
                    onCopyClick = { onCopyPresetClick(preset) },
                    onEditClick = { onEditPresetClick(preset) },
                    onDeleteClick = { onDeletePresetClick(preset) },
                )
            }
        }
    }
}

@Composable
internal fun AssetCatalogSectionsPresetDialogs(
    isEditorVisible: Boolean,
    editorInitial: GenerationPresetEntity?,
    presetToDelete: GenerationPresetEntity?,
    onDismissEditor: () -> Unit,
    onSavePreset: (GenerationPresetEntity) -> Unit,
    onConfirmDelete: (GenerationPresetEntity) -> Unit,
    onDismissDelete: () -> Unit,
) {
    if (isEditorVisible) {
        AssetPresetsEditorDialog(
            initial = editorInitial,
            onDismiss = onDismissEditor,
            onSave = onSavePreset,
        )
    }

    presetToDelete?.let { target ->
        AssetPresetsDeleteConfirmDialog(
            presetName = target.name,
            onConfirm = { onConfirmDelete(target) },
            onDismiss = onDismissDelete,
        )
    }
}

/** Launch handles for the main and translation tag CSV document pickers. */
@Stable
internal class AssetCatalogTagCsvPickers(
    val launchMain: () -> Unit,
    val launchTranslation: () -> Unit,
)

@Composable
internal fun rememberAssetCatalogTagCsvPickers(
    scope: CoroutineScope,
    context: Context,
    resources: Resources,
    uiState: AssetPresetsStateHolder,
    tagRepo: TagAutocompleteRepository,
    failedMessage: String,
    onChanged: () -> Unit,
): AssetCatalogTagCsvPickers {
    val mainPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            launchAssetCatalogTagCsvImport(
                uri = uri,
                scope = scope,
                context = context,
                resources = resources,
                uiState = uiState,
                failedMessage = failedMessage,
                importCsv = tagRepo::importMainCsv,
                onChanged = onChanged,
            )
        }
    }
    val translationPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            launchAssetCatalogTagCsvImport(
                uri = uri,
                scope = scope,
                context = context,
                resources = resources,
                uiState = uiState,
                failedMessage = failedMessage,
                importCsv = tagRepo::importTranslationCsv,
                onChanged = onChanged,
            )
        }
    }
    return remember(mainPicker, translationPicker) {
        AssetCatalogTagCsvPickers(
            launchMain = { mainPicker.launch("*/*") },
            launchTranslation = { translationPicker.launch("*/*") },
        )
    }
}

internal fun launchAssetCatalogTagCsvImport(
    uri: Uri,
    scope: CoroutineScope,
    context: Context,
    resources: Resources,
    uiState: AssetPresetsStateHolder,
    failedMessage: String,
    importCsv: suspend (Uri, String?) -> ImportResult,
    onChanged: () -> Unit,
) {
    uiState.setTagImportBusy(true)
    scope.launch {
        val name = queryDisplayName(context, uri)
        val result = importCsv(uri, name)
        uiState.setTagImportBusy(false)
        val lineCount = assetCatalogTagImportLineCount(result)
        val message = if (lineCount != null) {
            resources.getQuantityString(R.plurals.tag_import_success, lineCount, lineCount)
        } else {
            failedMessage
        }
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        onChanged()
    }
}

internal fun launchAssetCatalogTagCsvClear(
    scope: CoroutineScope,
    onChanged: () -> Unit,
    clear: () -> Unit,
) {
    scope.launch {
        withContext(Dispatchers.IO) { clear() }
        onChanged()
    }
}
