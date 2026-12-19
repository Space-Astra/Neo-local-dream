package io.github.xororz.localdream.ui.screens.assets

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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.service.DownloadQueueItem
import io.github.xororz.localdream.service.DownloadTaskStatus
import io.github.xororz.localdream.service.ModelDownloadService
import io.github.xororz.localdream.ui.components.SmoothLinearWavyProgressIndicator

@Composable
internal fun AssetDownloadsTabContent(
    uiState: AssetDownloadsUiState,
    onBrowseModels: () -> Unit,
    onDownloadAction: (action: String, modelId: String?) -> Unit,
) {
    if (!uiState.hasAnyItem) {
        AssetDownloadsIdleState(onBrowseModels = onBrowseModels)
        return
    }

    val queuedTitle = stringResource(R.string.download_queue_section, uiState.queuedItems.size)
    val queuedTitleColor = MaterialTheme.colorScheme.primary
    val pausedTitle = stringResource(R.string.download_paused_section, uiState.pausedItems.size)
    val pausedTitleColor = MaterialTheme.colorScheme.tertiary
    val failedTitle = stringResource(R.string.download_failed_section, uiState.failedItems.size)
    val failedTitleColor = MaterialTheme.colorScheme.error
    val pauseLabel = stringResource(R.string.download_pause)
    val resumeLabel = stringResource(R.string.download_resume)
    val retryLabel = stringResource(R.string.download_retry)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        uiState.activeItem?.let { active ->
            item(key = "active_${active.spec.modelId}") {
                ActiveDownloadCard(
                    item = active,
                    onPause = {
                        onDownloadAction(ModelDownloadService.ACTION_PAUSE_DOWNLOAD, active.spec.modelId)
                    },
                    onCancel = {
                        onDownloadAction(ModelDownloadService.ACTION_CANCEL_DOWNLOAD, active.spec.modelId)
                    },
                )
            }
        }

        downloadQueueSection(
            title = queuedTitle,
            titleColor = queuedTitleColor,
            itemKeyPrefix = "queued",
            sectionItems = uiState.queuedItems,
            primaryLabel = pauseLabel,
            primaryIcon = Icons.Default.Pause,
            onPrimary = { item ->
                onDownloadAction(ModelDownloadService.ACTION_PAUSE_DOWNLOAD, item.spec.modelId)
            },
            onCancel = { item ->
                onDownloadAction(ModelDownloadService.ACTION_CANCEL_DOWNLOAD, item.spec.modelId)
            },
        )

        downloadQueueSection(
            title = pausedTitle,
            titleColor = pausedTitleColor,
            itemKeyPrefix = "paused",
            sectionItems = uiState.pausedItems,
            primaryLabel = resumeLabel,
            primaryIcon = Icons.Default.PlayArrow,
            onPrimary = { item ->
                onDownloadAction(ModelDownloadService.ACTION_RESUME_DOWNLOAD, item.spec.modelId)
            },
            onCancel = { item ->
                onDownloadAction(ModelDownloadService.ACTION_CANCEL_DOWNLOAD, item.spec.modelId)
            },
        )

        downloadQueueSection(
            title = failedTitle,
            titleColor = failedTitleColor,
            itemKeyPrefix = "failed",
            sectionItems = uiState.failedItems,
            primaryLabel = retryLabel,
            primaryIcon = Icons.Default.Refresh,
            onPrimary = { item ->
                onDownloadAction(ModelDownloadService.ACTION_RETRY_DOWNLOAD, item.spec.modelId)
            },
            onCancel = { item ->
                onDownloadAction(ModelDownloadService.ACTION_DISMISS_FAILED, item.spec.modelId)
            },
        )
    }
}

@Composable
internal fun AssetDownloadsIdleState(
    onBrowseModels: () -> Unit,
) {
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
}

private fun LazyListScope.downloadQueueSection(
    title: String,
    titleColor: Color,
    itemKeyPrefix: String,
    sectionItems: List<DownloadQueueItem>,
    primaryLabel: String,
    primaryIcon: ImageVector,
    onPrimary: (DownloadQueueItem) -> Unit,
    onCancel: (DownloadQueueItem) -> Unit,
) {
    if (sectionItems.isEmpty()) return
    item(key = "header_$itemKeyPrefix") {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = titleColor,
        )
    }
    items(sectionItems, key = { "${itemKeyPrefix}_${it.spec.modelId}" }) { item ->
        QueuedOrPausedDownloadCard(
            item = item,
            primaryLabel = primaryLabel,
            primaryIcon = primaryIcon,
            onPrimary = { onPrimary(item) },
            onCancel = { onCancel(item) },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ActiveDownloadCard(
    item: DownloadQueueItem,
    onPause: () -> Unit,
    onCancel: () -> Unit,
) {
    val phase = activeDownloadPhase(item.status)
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
            val title = when (phase) {
                ActiveDownloadPhase.EXTRACTING -> stringResource(R.string.assets_downloads_extracting, item.spec.modelName)
                ActiveDownloadPhase.VERIFYING -> stringResource(R.string.download_verifying, item.spec.modelName)
                ActiveDownloadPhase.TRANSFERRING -> stringResource(R.string.assets_downloads_active, item.spec.modelName)
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )

            if (phase == ActiveDownloadPhase.EXTRACTING || phase == ActiveDownloadPhase.VERIFYING) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            } else {
                SmoothLinearWavyProgressIndicator(
                    progress = clampedDownloadProgress(item.progress),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Text(
                text = activeDownloadMetaLine(item),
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
internal fun QueuedOrPausedDownloadCard(
    item: DownloadQueueItem,
    primaryLabel: String,
    primaryIcon: ImageVector,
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
                    text = downloadProgressSummary(
                        progress = item.progress,
                        downloadedBytes = item.downloadedBytes,
                        totalBytes = item.totalBytes,
                    ),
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
