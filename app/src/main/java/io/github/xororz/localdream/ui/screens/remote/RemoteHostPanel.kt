package io.github.xororz.localdream.ui.screens.remote

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.service.RemoteHostService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Host-mode panel: starts/stops the host service and, while running, shows
 * this device's reachable addresses and the model currently being served.
 */
@Composable
fun RemoteHostPanel(
    hostRunning: Boolean,
    servingModelId: String?,
    onStartHost: () -> Unit,
    onStopHost: () -> Unit,
    onOpenScreenShield: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val msgAddressCopied = stringResource(R.string.remote_ip_copied)
    var showQrDialog by remember { mutableStateOf(false) }

    Column(modifier = modifier) {
        RemoteSectionHeader(
            icon = Icons.Default.Devices,
            title = stringResource(R.string.remote_host_section),
        )
        Text(
            stringResource(R.string.remote_host_hint),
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
                if (hostRunning) {
                    Text(
                        stringResource(R.string.remote_host_addresses),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val addresses by produceState<List<String>>(emptyList(), hostRunning) {
                        value = if (hostRunning) {
                            withContext(Dispatchers.IO) {
                                RemoteHostService.localIpAddresses()
                            }
                        } else {
                            emptyList()
                        }
                    }
                    RemoteHostAddressList(
                        addresses = addresses,
                        onCopyAddress = { address ->
                            val clipboard = context.getSystemService(
                                Context.CLIPBOARD_SERVICE,
                            ) as? ClipboardManager
                            clipboard?.setPrimaryClip(
                                ClipData.newPlainText("host_address", address),
                            )
                            Toast.makeText(
                                context,
                                msgAddressCopied,
                                Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                    OutlinedButton(
                        onClick = { showQrDialog = true },
                        enabled = addresses.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.remote_qr_show))
                    }
                    if (showQrDialog && addresses.isNotEmpty()) {
                        HostQrCodeDialog(
                            addresses = addresses,
                            onDismiss = { showQrDialog = false },
                        )
                    }
                    HorizontalDivider()
                    Text(
                        servingModelId?.let {
                            stringResource(R.string.remote_host_serving, it)
                        } ?: stringResource(R.string.remote_host_no_model),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Button(
                        onClick = onOpenScreenShield,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.remote_screen_shield))
                    }
                    OutlinedButton(
                        onClick = onStopHost,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.remote_host_stop))
                    }
                } else {
                    Button(
                        onClick = onStartHost,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.remote_host_start))
                    }
                }
            }
        }
    }
}

/** Copyable address rows, or the no-network message when none were found. */
@Composable
fun RemoteHostAddressList(
    addresses: List<String>,
    onCopyAddress: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (addresses.isEmpty()) {
        Text(
            stringResource(R.string.remote_no_network),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
    } else {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            addresses.forEach { address ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        address,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { onCopyAddress(address) },
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(
                                R.string.remote_copy_address,
                            ),
                        )
                    }
                }
            }
        }
    }
}
