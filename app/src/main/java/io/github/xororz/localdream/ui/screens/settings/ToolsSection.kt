package io.github.xororz.localdream.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

@Composable
internal fun ToolsSection(
    showUpscaleEntry: Boolean,
    onOpenUpscale: () -> Unit,
    onOpenRemoteLink: () -> Unit,
    onOpenAssets: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader(
            icon = Icons.Default.Build,
            title = stringResource(R.string.tools_section),
        )
        if (showUpscaleEntry) {
            ToolActionCard(
                icon = Icons.Default.AutoFixHigh,
                title = stringResource(R.string.image_upscale),
                subtitle = stringResource(R.string.tools_upscale_desc),
                onClick = onOpenUpscale,
            )
        }
        ToolActionCard(
            icon = Icons.Default.Devices,
            title = stringResource(R.string.remote_link),
            subtitle = stringResource(R.string.tools_remote_desc),
            onClick = onOpenRemoteLink,
        )
        ToolActionCard(
            icon = Icons.Default.Inventory2,
            title = stringResource(R.string.assets_title),
            subtitle = stringResource(R.string.tools_assets_shortcut_desc),
            onClick = onOpenAssets,
        )
    }
}
