package io.github.xororz.localdream.ui.screens.models

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

/** Search box above the model tabs. */
@Composable
internal fun ModelListSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.model_search_placeholder)) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = onClearQuery) {
                    Icon(
                        imageVector = Icons.Default.Clear,
                        contentDescription = stringResource(R.string.model_filter_clear),
                    )
                }
            }
        } else {
            null
        },
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
    )
}

/** Install-status chips shared by all model tabs. */
@Composable
internal fun ModelInstallFilterRow(
    selected: ModelInstallFilter,
    onSelect: (ModelInstallFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ModelInstallFilter.entries.forEach { filter ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = {
                    Text(
                        text = stringResource(
                            when (filter) {
                                ModelInstallFilter.ALL -> R.string.model_filter_all
                                ModelInstallFilter.INSTALLED -> R.string.model_filter_installed
                                ModelInstallFilter.DOWNLOADABLE -> R.string.model_filter_downloadable
                            },
                        ),
                    )
                },
            )
        }
    }
}

/** Architecture chips shown per page when that page has more than one bucket. */
@Composable
internal fun ModelArchFilterRow(
    options: List<ModelArchFilter>,
    selected: ModelArchFilter,
    onSelect: (ModelArchFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEach { arch ->
            FilterChip(
                selected = selected == arch,
                onClick = { onSelect(arch) },
                label = {
                    Text(
                        text = stringResource(
                            when (arch) {
                                ModelArchFilter.ALL -> R.string.model_filter_all
                                ModelArchFilter.SD15 -> R.string.model_arch_sd15
                                ModelArchFilter.SDXL -> R.string.model_arch_sdxl
                                ModelArchFilter.ANIMA -> R.string.model_arch_anima
                            },
                        ),
                    )
                },
            )
        }
    }
}

/**
 * Status strip shown above the tabs while connected-device mode is active:
 * which host the listed models come from, whether it is reachable, and the
 * refresh/disconnect actions.
 */
@Composable
internal fun RemoteModeBanner(
    deviceName: String,
    online: Boolean,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onDisconnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (online) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.errorContainer
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Default.Devices,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (online) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                },
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.remote_banner_connected, deviceName),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (online) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onErrorContainer
                    },
                )
                if (!online) {
                    Text(
                        text = stringResource(R.string.remote_banner_offline),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                    )
                }
            }
            TextButton(onClick = onRefresh, enabled = !refreshing) {
                Text(stringResource(R.string.remote_refresh_models_short))
            }
            TextButton(onClick = onDisconnect) {
                Text(stringResource(R.string.remote_disconnect))
            }
        }
    }
}
