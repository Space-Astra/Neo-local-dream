package io.github.xororz.localdream.ui.screens.assets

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.UpscalerModel
import io.github.xororz.localdream.data.assets.UpscalerAssetItem
import io.github.xororz.localdream.service.ModelDownloadService
import io.github.xororz.localdream.ui.components.SmoothLinearWavyProgressIndicator

@Composable
internal fun AssetUpscalersTabContent(
    upscalers: List<UpscalerAssetItem>,
    downloadState: ModelDownloadService.DownloadState,
    onImportClick: () -> Unit,
    onStartDownload: (UpscalerModel) -> Unit,
    deleteTarget: UpscalerAssetItem?,
    onDeleteRequest: (UpscalerAssetItem) -> Unit,
    onConfirmDelete: (UpscalerAssetItem) -> Unit,
    onDismissDelete: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "upscaler_import_card") {
            AssetUpscalersImportCard(onImportClick = onImportClick)
        }

        items(upscalers, key = { it.upscaler.id }) { item ->
            AssetUpscalerCard(
                item = item,
                downloadState = downloadState,
                onStartDownload = onStartDownload,
                onDeleteRequest = onDeleteRequest,
            )
        }
    }

    deleteTarget?.let { target ->
        AssetUpscalerDeleteDialog(
            target = target,
            onConfirm = { onConfirmDelete(target) },
            onDismiss = onDismissDelete,
        )
    }
}

@Composable
internal fun AssetUpscalersImportCard(
    onImportClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = stringResource(R.string.assets_upscalers_import_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FilledTonalButton(
                onClick = onImportClick,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.assets_upscalers_import))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AssetUpscalerCard(
    item: UpscalerAssetItem,
    downloadState: ModelDownloadService.DownloadState,
    onStartDownload: (UpscalerModel) -> Unit,
    onDeleteRequest: (UpscalerAssetItem) -> Unit,
) {
    val activeDownload = upscalerActiveDownload(downloadState, item.upscaler.id)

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
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = item.upscaler.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Surface(
                            shape = MaterialTheme.shapes.extraSmall,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = upscalerBadgeLabel(
                                    backendLabel = item.backendLabel,
                                    isCustom = item.upscaler.isCustom,
                                    customLabel = stringResource(R.string.assets_upscalers_custom),
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = item.upscaler.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = upscalerSizeLabel(
                            isDownloaded = item.upscaler.isDownloaded,
                            sizeBytes = item.sizeBytes,
                            notDownloadedLabel = stringResource(R.string.assets_upscalers_not_downloaded),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                when (upscalerPrimaryAction(item.upscaler.isDownloaded, item.upscaler.isCustom)) {
                    UpscalerPrimaryAction.DOWNLOAD -> {
                        FilledTonalButton(
                            onClick = { onStartDownload(item.upscaler) },
                            enabled = activeDownload == null,
                        ) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.download))
                        }
                    }

                    UpscalerPrimaryAction.DELETE -> {
                        IconButton(
                            onClick = { onDeleteRequest(item) },
                            colors = IconButtonDefaults.iconButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                        }
                    }

                    UpscalerPrimaryAction.NONE -> Unit
                }
            }

            if (activeDownload != null) {
                SmoothLinearWavyProgressIndicator(
                    progress = clampedDownloadProgress(activeDownload.progress),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun AssetUpscalerDeleteDialog(
    target: UpscalerAssetItem,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete)) },
        text = {
            Text(stringResource(R.string.assets_upscalers_delete_confirm, target.upscaler.name))
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(stringResource(R.string.delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel))
            }
        },
    )
}
