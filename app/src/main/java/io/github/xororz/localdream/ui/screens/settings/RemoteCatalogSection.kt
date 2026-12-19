package io.github.xororz.localdream.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.catalog.CatalogSyncStatus

@Composable
internal fun RemoteCatalogSection(
    remoteCatalogUrlInput: String,
    onRemoteCatalogUrlInputChange: (String) -> Unit,
    catalogSyncing: Boolean,
    catalogSyncStatus: CatalogSyncStatus,
    hfTokenInput: String,
    onHfTokenInputChange: (String) -> Unit,
    onSyncCatalog: () -> Unit,
    onClearCatalog: () -> Unit,
    onSaveHfToken: () -> Unit,
    onClearHfToken: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(
            icon = Icons.Default.CloudDownload,
            title = stringResource(R.string.catalog_remote_title),
        )
        Text(
            text = stringResource(R.string.catalog_remote_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = remoteCatalogUrlInput,
            onValueChange = onRemoteCatalogUrlInputChange,
            label = { Text(stringResource(R.string.catalog_remote_url_label)) },
            placeholder = { Text("https://example.com/model_catalog.json") },
            singleLine = true,
            enabled = !catalogSyncing,
            modifier = Modifier.fillMaxWidth(),
        )
        if (catalogSyncStatus.hasRemoteCache) {
            Text(
                text = stringResource(
                    R.string.catalog_remote_status,
                    catalogSyncStatus.remoteModelCount,
                    catalogSyncStatus.remoteUpdatedAt ?: "-",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (!catalogSyncStatus.lastError.isNullOrBlank()) {
            Text(
                text = catalogSyncStatus.lastError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onSyncCatalog,
                enabled = canSyncRemoteCatalog(catalogSyncing, remoteCatalogUrlInput),
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.catalog_sync_action))
            }
            if (
                shouldShowCatalogClearAction(
                    hasRemoteCache = catalogSyncStatus.hasRemoteCache,
                    urlInput = remoteCatalogUrlInput,
                )
            ) {
                OutlinedButton(
                    onClick = onClearCatalog,
                    enabled = !catalogSyncing,
                ) {
                    Text(stringResource(R.string.catalog_clear_action))
                }
            }
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
        Text(
            text = stringResource(R.string.hf_token_title),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = stringResource(R.string.hf_token_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = hfTokenInput,
            onValueChange = onHfTokenInputChange,
            label = { Text(stringResource(R.string.hf_token_label)) },
            placeholder = { Text("hf_...") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onSaveHfToken,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.confirm))
            }
            if (hfTokenInput.isNotBlank()) {
                OutlinedButton(onClick = onClearHfToken) {
                    Text(stringResource(R.string.tag_clear))
                }
            }
        }
    }
}
