package io.github.xororz.localdream.ui.screens.assets

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.UpscalerAssetItem
import io.github.xororz.localdream.service.DownloadQueueItem
import io.github.xororz.localdream.service.DownloadTaskStatus
import io.github.xororz.localdream.service.DownloadTransferHelpers
import io.github.xororz.localdream.service.ModelDownloadService
import io.github.xororz.localdream.ui.components.SmoothLinearWavyProgressIndicator
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AssetDownloadsTab(
    downloadState: ModelDownloadService.DownloadState,
    onBrowseModels: () -> Unit,
) {
    val context = LocalContext.current
    val queue by ModelDownloadService.queueState.collectAsState()

    fun dispatchDownloadAction(action: String, modelId: String? = null) {
        val intent = Intent(context, ModelDownloadService::class.java).apply {
            this.action = action
            if (modelId != null) putExtra(ModelDownloadService.EXTRA_MODEL_ID, modelId)
        }
        context.startService(intent)
    }

    val hasAnyItem = queue.activeItem != null ||
        queue.queuedItems.isNotEmpty() ||
        queue.pausedItems.isNotEmpty() ||
        queue.failedItems.isNotEmpty() ||
        downloadState is ModelDownloadService.DownloadState.Downloading ||
        downloadState is ModelDownloadService.DownloadState.Extracting

    if (!hasAnyItem) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.CloudDownload,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.assets_downloads_idle),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringResource(R.string.assets_downloads_idle_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onBrowseModels) {
                    Text(stringResource(R.string.assets_downloads_browse_models))
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        queue.activeItem?.let { active ->
            item(key = "active_${active.spec.modelId}") {
                ActiveDownloadCard(
                    item = active,
                    onPause = { dispatchDownloadAction(ModelDownloadService.ACTION_PAUSE_DOWNLOAD, active.spec.modelId) },
                    onCancel = { dispatchDownloadAction(ModelDownloadService.ACTION_CANCEL_DOWNLOAD, active.spec.modelId) },
                )
            }
        }

        if (queue.queuedItems.isNotEmpty()) {
            item(key = "header_queued") {
                Text(
                    text = stringResource(R.string.download_queue_section, queue.queuedItems.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(queue.queuedItems, key = { "queued_${it.spec.modelId}" }) { item ->
                QueuedOrPausedDownloadCard(
                    item = item,
                    primaryLabel = stringResource(R.string.download_pause),
                    primaryIcon = Icons.Default.Pause,
                    onPrimary = { dispatchDownloadAction(ModelDownloadService.ACTION_PAUSE_DOWNLOAD, item.spec.modelId) },
                    onCancel = { dispatchDownloadAction(ModelDownloadService.ACTION_CANCEL_DOWNLOAD, item.spec.modelId) },
                )
            }
        }

        if (queue.pausedItems.isNotEmpty()) {
            item(key = "header_paused") {
                Text(
                    text = stringResource(R.string.download_paused_section, queue.pausedItems.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            }
            items(queue.pausedItems, key = { "paused_${it.spec.modelId}" }) { item ->
                QueuedOrPausedDownloadCard(
                    item = item,
                    primaryLabel = stringResource(R.string.download_resume),
                    primaryIcon = Icons.Default.PlayArrow,
                    onPrimary = { dispatchDownloadAction(ModelDownloadService.ACTION_RESUME_DOWNLOAD, item.spec.modelId) },
                    onCancel = { dispatchDownloadAction(ModelDownloadService.ACTION_CANCEL_DOWNLOAD, item.spec.modelId) },
                )
            }
        }

        if (queue.failedItems.isNotEmpty()) {
            item(key = "header_failed") {
                Text(
                    text = stringResource(R.string.download_failed_section, queue.failedItems.size),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            items(queue.failedItems, key = { "failed_${it.spec.modelId}" }) { item ->
                QueuedOrPausedDownloadCard(
                    item = item,
                    primaryLabel = stringResource(R.string.download_retry),
                    primaryIcon = Icons.Default.Refresh,
                    onPrimary = { dispatchDownloadAction(ModelDownloadService.ACTION_RETRY_DOWNLOAD, item.spec.modelId) },
                    onCancel = { dispatchDownloadAction(ModelDownloadService.ACTION_DISMISS_FAILED, item.spec.modelId) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ActiveDownloadCard(
    item: DownloadQueueItem,
    onPause: () -> Unit,
    onCancel: () -> Unit,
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val title = when (item.status) {
                DownloadTaskStatus.EXTRACTING -> stringResource(R.string.assets_downloads_extracting, item.spec.modelName)
                DownloadTaskStatus.VERIFYING -> stringResource(R.string.download_verifying, item.spec.modelName)
                else -> stringResource(R.string.assets_downloads_active, item.spec.modelName)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            if (item.status == DownloadTaskStatus.EXTRACTING || item.status == DownloadTaskStatus.VERIFYING) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                SmoothLinearWavyProgressIndicator(
                    progress = item.progress.coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            val bytesPart = if (item.totalBytes > 0L) {
                "${(item.progress * 100).toInt()}% · " +
                    "${AssetInventoryRepository.formatBytes(item.downloadedBytes)} / " +
                    AssetInventoryRepository.formatBytes(item.totalBytes)
            } else {
                AssetInventoryRepository.formatBytes(item.downloadedBytes)
            }
            val speedText = DownloadTransferHelpers.formatSpeed(item.speedBytesPerSec)
            val etaText = DownloadTransferHelpers.formatEta(item.etaSeconds)
            val metaLine = buildList {
                add(bytesPart)
                if (speedText.isNotEmpty()) add(speedText)
                if (etaText.isNotEmpty()) add("ETA $etaText")
            }.joinToString(" · ")

            Text(
                text = metaLine,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (item.reusedComponents > 0) {
                Text(
                    text = stringResource(R.string.download_reused_components, item.reusedComponents),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (item.status == DownloadTaskStatus.DOWNLOADING) {
                    FilledTonalButton(onClick = onPause) {
                        Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.download_pause))
                    }
                }
                OutlinedButton(
                    onClick = onCancel,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.assets_downloads_cancel))
                }
            }
        }
    }
}

@Composable
private fun QueuedOrPausedDownloadCard(
    item: DownloadQueueItem,
    primaryLabel: String,
    primaryIcon: androidx.compose.ui.graphics.vector.ImageVector,
    onPrimary: () -> Unit,
    onCancel: () -> Unit,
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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = item.spec.modelName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
            if (item.downloadedBytes > 0L && item.totalBytes > 0L) {
                Text(
                    text = "${(item.progress * 100).toInt()}% · " +
                        "${AssetInventoryRepository.formatBytes(item.downloadedBytes)} / " +
                        AssetInventoryRepository.formatBytes(item.totalBytes),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!item.errorMessage.isNullOrBlank()) {
                Text(
                    text = item.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onPrimary) {
                    Icon(primaryIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(primaryLabel)
                }
                OutlinedButton(
                    onClick = onCancel,
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun AssetUpscalersTab(
    upscalers: List<UpscalerAssetItem>,
    downloadState: ModelDownloadService.DownloadState,
    inventoryRepo: AssetInventoryRepository,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var deleteTarget by remember { mutableStateOf<UpscalerAssetItem?>(null) }

    val msgImportSuccess = stringResource(R.string.assets_upscalers_import_success)
    val msgImportFailed = stringResource(R.string.assets_upscalers_import_failed)
    val msgDeleted = stringResource(R.string.delete_success)
    val msgUnknown = stringResource(R.string.unknown_error)

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = inventoryRepo.importCustomUpscaler(uri)
            result.onSuccess { model ->
                Toast.makeText(
                    context,
                    msgImportSuccess.format(model.name),
                    Toast.LENGTH_SHORT,
                ).show()
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    msgImportFailed.format(err.message ?: msgUnknown),
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "upscaler_import_card") {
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
                        onClick = { importLauncher.launch("*/*") },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.assets_upscalers_import))
                    }
                }
            }
        }

        items(upscalers, key = { it.upscaler.id }) { item ->
            val activeDownload = (downloadState as? ModelDownloadService.DownloadState.Downloading)
                ?.takeIf { it.modelId == item.upscaler.id }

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
                                        text = if (item.upscaler.isCustom) {
                                            "${item.backendLabel} · ${stringResource(R.string.assets_upscalers_custom)}"
                                        } else {
                                            item.backendLabel
                                        },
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
                                text = if (item.upscaler.isDownloaded) {
                                    AssetInventoryRepository.formatBytes(item.sizeBytes)
                                } else {
                                    stringResource(R.string.assets_upscalers_not_downloaded)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (!item.upscaler.isDownloaded && !item.upscaler.isCustom) {
                            FilledTonalButton(
                                onClick = { item.upscaler.startDownload(context) },
                                enabled = activeDownload == null,
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.download))
                            }
                        } else if (item.upscaler.isDownloaded) {
                            IconButton(
                                onClick = { deleteTarget = item },
                                colors = IconButtonDefaults.iconButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error,
                                ),
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.delete))
                            }
                        }
                    }

                    if (activeDownload != null) {
                        SmoothLinearWavyProgressIndicator(
                            progress = activeDownload.progress.coerceIn(0f, 1f),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.delete)) },
            text = {
                Text(stringResource(R.string.assets_upscalers_delete_confirm, target.upscaler.name))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        deleteTarget = null
                        scope.launch {
                            if (inventoryRepo.deleteUpscaler(target.upscaler.id)) {
                                Toast.makeText(context, msgDeleted, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text(stringResource(R.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
