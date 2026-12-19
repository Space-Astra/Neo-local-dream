package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.ModelAssetItem

@Composable
internal fun ModelAssetList(
    models: List<ModelAssetItem>,
    onOpenDetail: (ModelAssetItem) -> Unit,
    onClearCache: (ModelAssetItem) -> Unit,
    onDeleteRequest: (ModelAssetItem) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(models, key = { it.id }) { item ->
            ModelAssetCard(
                item = item,
                onOpenDetail = onOpenDetail,
                onClearCache = onClearCache,
                onDeleteRequest = onDeleteRequest,
            )
        }
    }
}

@Composable
internal fun ModelAssetEmptyState() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Memory,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.assets_models_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModelAssetCard(
    item: ModelAssetItem,
    onOpenDetail: (ModelAssetItem) -> Unit,
    onClearCache: (ModelAssetItem) -> Unit,
    onDeleteRequest: (ModelAssetItem) -> Unit,
) {
    Card(
        onClick = { onOpenDetail(item) },
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = modelAssetSummary(
                            backendLabel = item.backendLabel,
                            totalBytes = item.totalBytes,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ModelAssetHealthBadge(isHealthy = item.isHealthy)
            }

            ModelAssetChips(
                item = item,
                onOpenDetail = onOpenDetail,
                onClearCache = onClearCache,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = { onDeleteRequest(item) },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.delete))
                }
            }
        }
    }
}

@Composable
internal fun ModelAssetHealthBadge(isHealthy: Boolean) {
    val health = modelAssetHealth(isHealthy)
    val containerColor = when (health) {
        ModelAssetHealth.HEALTHY -> MaterialTheme.colorScheme.secondaryContainer
        ModelAssetHealth.INCOMPLETE -> MaterialTheme.colorScheme.errorContainer
    }
    val contentColor = when (health) {
        ModelAssetHealth.HEALTHY -> MaterialTheme.colorScheme.onSecondaryContainer
        ModelAssetHealth.INCOMPLETE -> MaterialTheme.colorScheme.onErrorContainer
    }
    val icon = when (health) {
        ModelAssetHealth.HEALTHY -> Icons.Default.CheckCircle
        ModelAssetHealth.INCOMPLETE -> Icons.Default.Warning
    }
    val labelRes = when (health) {
        ModelAssetHealth.HEALTHY -> R.string.assets_model_healthy
        ModelAssetHealth.INCOMPLETE -> R.string.assets_model_incomplete
    }

    Surface(
        shape = MaterialTheme.shapes.small,
        color = containerColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = contentColor,
            )
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ModelAssetChips(
    item: ModelAssetItem,
    onOpenDetail: (ModelAssetItem) -> Unit,
    onClearCache: (ModelAssetItem) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        AssistChip(
            onClick = { onOpenDetail(item) },
            label = {
                Text(
                    text = stringResource(R.string.assets_model_files, item.fileCount),
                    style = MaterialTheme.typography.labelSmall,
                )
            },
            leadingIcon = {
                Icon(
                    Icons.Default.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                )
            },
        )
        if (modelAssetHasCache(item.cacheBytes)) {
            AssistChip(
                onClick = { onClearCache(item) },
                label = {
                    Text(
                        text = stringResource(
                            R.string.assets_model_cache_size,
                            AssetInventoryRepository.formatBytes(item.cacheBytes),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
                leadingIcon = {
                    Icon(
                        Icons.Default.CleaningServices,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                },
            )
        }
        val patchSummary = modelAssetPatchSummary(item.patchResolutions)
        if (patchSummary != null) {
            AssistChip(
                onClick = { onOpenDetail(item) },
                label = {
                    Text(
                        text = stringResource(R.string.assets_model_patches, patchSummary),
                        style = MaterialTheme.typography.labelSmall,
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModelAssetDeleteDialog(
    target: ModelAssetItem,
    onDismiss: () -> Unit,
    onConfirmDelete: (ModelAssetItem, Boolean) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_model)) },
        text = { Text(stringResource(R.string.delete_confirm, target.displayName)) },
        confirmButton = {
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.End,
            ) {
                TextButton(onClick = { onConfirmDelete(target, true) }) {
                    Text(stringResource(R.string.assets_model_delete_keep_history))
                }
                TextButton(
                    onClick = { onConfirmDelete(target, false) },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.assets_model_delete_with_history))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
