package io.github.xororz.localdream.ui.screens.remote

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.SavedRemoteHost

/** Divider, title and saved-host rows shown under the connect form. */
@Composable
fun RemoteRecentHostsSection(
    recentHosts: List<SavedRemoteHost>,
    onSelectHost: (SavedRemoteHost) -> Unit,
    onRemoveHost: (SavedRemoteHost) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (recentHosts.isEmpty()) return
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        HorizontalDivider()
        Text(
            stringResource(R.string.remote_recent_hosts),
            style = MaterialTheme.typography.titleSmall,
        )
        recentHosts.forEach { saved ->
            RemoteSavedHostRow(
                saved = saved,
                onSelect = { onSelectHost(saved) },
                onRemove = { onRemoveHost(saved) },
            )
        }
    }
}

/** One remembered host: tap to fill the host field, trailing icon removes it. */
@Composable
fun RemoteSavedHostRow(
    saved: SavedRemoteHost,
    onSelect: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(saved.deviceName, style = MaterialTheme.typography.bodyLarge)
            Text(
                formatRemoteHostEndpoint(saved.host, saved.port),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(
                    R.string.remote_host_remove,
                    saved.deviceName,
                ),
            )
        }
    }
}
