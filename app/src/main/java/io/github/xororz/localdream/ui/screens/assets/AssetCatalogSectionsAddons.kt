package io.github.xororz.localdream.ui.screens.assets

import android.content.Context
import android.net.Uri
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
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.EmbeddingAssetItem
import io.github.xororz.localdream.data.assets.LoraAssetItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Composable
internal fun AssetCatalogSectionsAddonsList(
    embeddings: List<EmbeddingAssetItem>,
    loras: List<LoraAssetItem>,
    onImportEmbeddingClick: () -> Unit,
    onImportLoraClick: () -> Unit,
    onCopyTriggerClick: (String) -> Unit,
    onDeleteEmbeddingClick: (EmbeddingAssetItem) -> Unit,
    onDeleteLoraClick: (LoraAssetItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "section_embeddings_header") {
            AssetAddonsSectionHeader(
                title = stringResource(R.string.assets_embeddings_title),
                actionLabel = stringResource(R.string.import_embedding),
                onImportClick = onImportEmbeddingClick,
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
                    onCopyClick = { onCopyTriggerClick(item.triggerWord) },
                    onDeleteClick = { onDeleteEmbeddingClick(item) },
                )
            }
        }

        item(key = "section_loras_header") {
            AssetAddonsSectionHeader(
                title = stringResource(R.string.assets_loras_title),
                actionLabel = stringResource(R.string.assets_loras_import),
                onImportClick = onImportLoraClick,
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
                    onDeleteClick = { onDeleteLoraClick(item) },
                )
            }
        }
    }
}

@Composable
internal fun AssetCatalogSectionsAddonsDialogs(
    embeddingToDelete: EmbeddingAssetItem?,
    loraToDelete: LoraAssetItem?,
    onConfirmEmbeddingDelete: (EmbeddingAssetItem) -> Unit,
    onDismissEmbeddingDelete: () -> Unit,
    onConfirmLoraDelete: (LoraAssetItem) -> Unit,
    onDismissLoraDelete: () -> Unit,
) {
    embeddingToDelete?.let { target ->
        AssetAddonsDeleteConfirmDialog(
            title = stringResource(R.string.delete_embedding),
            message = stringResource(R.string.delete_embedding_confirm, target.file.name),
            onConfirm = { onConfirmEmbeddingDelete(target) },
            onDismiss = onDismissEmbeddingDelete,
        )
    }
    loraToDelete?.let { target ->
        AssetAddonsDeleteConfirmDialog(
            title = stringResource(R.string.delete),
            message = stringResource(R.string.assets_loras_delete_confirm, target.displayName),
            onConfirm = { onConfirmLoraDelete(target) },
            onDismiss = onDismissLoraDelete,
        )
    }
}

/** Launch handles for the embedding and LoRA document pickers. */
@Stable
internal class AssetCatalogAddonImportPickers(
    val launchEmbedding: () -> Unit,
    val launchLora: () -> Unit,
)

@Composable
internal fun rememberAssetCatalogAddonImportPickers(
    scope: CoroutineScope,
    inventoryRepo: AssetInventoryRepository,
    context: Context,
    embeddingImportedMessage: String,
    embeddingFailedTemplate: String,
    loraImportedTemplate: String,
    loraFailedTemplate: String,
    unknownError: String,
): AssetCatalogAddonImportPickers {
    val embeddingPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            launchAssetCatalogEmbeddingImport(
                uri = uri,
                scope = scope,
                inventoryRepo = inventoryRepo,
                context = context,
                importedMessage = embeddingImportedMessage,
                failedTemplate = embeddingFailedTemplate,
                unknownError = unknownError,
            )
        }
    }
    val loraPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            launchAssetCatalogLoraImport(
                uri = uri,
                scope = scope,
                inventoryRepo = inventoryRepo,
                context = context,
                importedTemplate = loraImportedTemplate,
                failedTemplate = loraFailedTemplate,
                unknownError = unknownError,
            )
        }
    }
    return remember(embeddingPicker, loraPicker) {
        AssetCatalogAddonImportPickers(
            launchEmbedding = { embeddingPicker.launch("application/octet-stream") },
            launchLora = { loraPicker.launch("application/octet-stream") },
        )
    }
}

internal fun launchAssetCatalogEmbeddingImport(
    uri: Uri,
    scope: CoroutineScope,
    inventoryRepo: AssetInventoryRepository,
    context: Context,
    importedMessage: String,
    failedTemplate: String,
    unknownError: String,
) {
    scope.launch {
        when (val outcome = assetCatalogImportOutcome(inventoryRepo.importEmbedding(uri), unknownError)) {
            is AssetCatalogImportOutcome.Imported ->
                Toast.makeText(context, importedMessage, Toast.LENGTH_SHORT).show()

            is AssetCatalogImportOutcome.Failed ->
                Toast.makeText(context, failedTemplate.format(outcome.detail), Toast.LENGTH_LONG).show()
        }
    }
}

internal fun launchAssetCatalogLoraImport(
    uri: Uri,
    scope: CoroutineScope,
    inventoryRepo: AssetInventoryRepository,
    context: Context,
    importedTemplate: String,
    failedTemplate: String,
    unknownError: String,
) {
    scope.launch {
        when (val outcome = assetCatalogImportOutcome(inventoryRepo.importLora(uri), unknownError)) {
            is AssetCatalogImportOutcome.Imported -> Toast.makeText(
                context,
                importedTemplate.format(outcome.fileNameWithoutExtension),
                Toast.LENGTH_SHORT,
            ).show()

            is AssetCatalogImportOutcome.Failed -> Toast.makeText(
                context,
                failedTemplate.format(outcome.detail),
                Toast.LENGTH_LONG,
            ).show()
        }
    }
}
