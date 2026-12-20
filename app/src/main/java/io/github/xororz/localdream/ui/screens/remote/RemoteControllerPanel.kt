package io.github.xororz.localdream.ui.screens.remote

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.RemoteConnection
import io.github.xororz.localdream.data.SavedRemoteHost
import io.github.xororz.localdream.remote.RemoteProtocol

/**
 * Controller-mode panel: either the active host link with refresh/disconnect
 * or the address form, inline failure and recent-host shortcuts.
 */
@Composable
fun RemoteControllerPanel(
    connection: RemoteConnection?,
    refreshing: Boolean,
    connectState: RemoteConnectUiState,
    onHostInputChange: (String) -> Unit,
    onConnect: () -> Unit,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
    onSelectRecentHost: (SavedRemoteHost) -> Unit,
    onRemoveRecentHost: (SavedRemoteHost) -> Unit,
    onScannedHost: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showScanner by remember { mutableStateOf(false) }
    Column(modifier = modifier) {
        RemoteSectionHeader(
            icon = Icons.Default.Wifi,
            title = stringResource(R.string.remote_connect_section),
        )
        Text(
            stringResource(R.string.remote_connect_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 12.dp),
        )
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (connection != null) {
                    RemoteConnectedSummary(
                        connection = connection,
                        refreshing = refreshing,
                        onRefresh = onRefresh,
                        onDisconnect = onDisconnect,
                    )
                } else {
                    RemoteConnectForm(
                        connectState = connectState,
                        onHostInputChange = onHostInputChange,
                        onConnect = onConnect,
                        onSelectRecentHost = onSelectRecentHost,
                        onRemoveRecentHost = onRemoveRecentHost,
                        onScanQr = { showScanner = true },
                    )
                }
            }
        }
    }
    if (showScanner) {
        RemoteQrScannerDialog(
            onScanned = { payload ->
                showScanner = false
                onScannedHost(payload)
            },
            onDismiss = { showScanner = false },
        )
    }
}

@Composable
private fun RemoteConnectedSummary(
    connection: RemoteConnection,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(
                R.string.remote_connected_to,
                connection.deviceName,
            ),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            formatRemoteHostEndpoint(connection.host, connection.port),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedButton(
                onClick = onRefresh,
                enabled = !refreshing,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.remote_refresh_models))
            }
            OutlinedButton(
                onClick = onDisconnect,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.remote_disconnect))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RemoteConnectForm(
    connectState: RemoteConnectUiState,
    onHostInputChange: (String) -> Unit,
    onConnect: () -> Unit,
    onSelectRecentHost: (SavedRemoteHost) -> Unit,
    onRemoveRecentHost: (SavedRemoteHost) -> Unit,
    onScanQr: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
            value = connectState.hostInput,
            onValueChange = onHostInputChange,
            label = { Text(stringResource(R.string.remote_host_field)) },
            placeholder = {
                Text("192.168.1.100")
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedButton(
            onClick = onScanQr,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.remote_qr_scan))
        }
        if (connectState.connectFailed) {
            Text(
                stringResource(R.string.remote_connect_failed_unreachable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Button(
            onClick = onConnect,
            enabled = connectState.canConnect,
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (connectState.connecting) {
                LoadingIndicator(
                    modifier = Modifier.size(24.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            } else {
                Text(stringResource(R.string.remote_connect))
            }
        }
        Text(
            stringResource(
                R.string.remote_port_hint,
                RemoteProtocol.CONTROL_PORT,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RemoteRecentHostsSection(
            recentHosts = connectState.recentHosts,
            onSelectHost = onSelectRecentHost,
            onRemoveHost = onRemoveRecentHost,
        )
    }
}
