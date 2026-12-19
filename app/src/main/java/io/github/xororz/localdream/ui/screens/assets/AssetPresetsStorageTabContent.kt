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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.SettingsBackupRestore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.StorageOverview
import io.github.xororz.localdream.ui.screens.ModelStorageSection

@Composable
internal fun AssetPresetsStorageContent(
    overview: StorageOverview,
    showStorageLocation: Boolean,
    onOpenBackup: () -> Unit,
    onClearTemp: () -> Unit,
    onClearImageCache: () -> Unit,
    onClearModelCaches: () -> Unit,
) {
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
                    AssetPresetsCacheActionRow(
                        title = stringResource(R.string.assets_cache_temp_files),
                        sizeBytes = overview.cleanableTempBytes,
                        onClear = onClearTemp,
                    )
                    AssetPresetsCacheActionRow(
                        title = stringResource(R.string.assets_cache_image_cache),
                        sizeBytes = overview.appCacheBytes,
                        onClear = onClearImageCache,
                    )
                    AssetPresetsCacheActionRow(
                        title = stringResource(R.string.assets_cache_model_caches),
                        sizeBytes = overview.modelCacheBytes,
                        onClear = onClearModelCaches,
                    )
                }
            }
        }

        if (showStorageLocation) {
            item(key = "storage_location_section") {
                ModelStorageSection()
            }
        }

        item(key = "backup_restore_card") {
            AssetPresetsBackupRestoreCard(onClick = onOpenBackup)
        }
    }
}

@Composable
private fun AssetPresetsCacheActionRow(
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

@Composable
private fun AssetPresetsBackupRestoreCard(onClick: () -> Unit) {
    Card(
        onClick = onClick,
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
