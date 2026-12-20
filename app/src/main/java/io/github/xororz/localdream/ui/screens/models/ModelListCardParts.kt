package io.github.xororz.localdream.ui.screens.models

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Badge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

/** Small icon + label chip used for the card's metadata row. */
@Composable
internal fun InfoChip(icon: ImageVector, label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
        )
    }
}

/** Top-end badge distinguishing CPU from NPU models. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModelCardAcceleratorBadge(
    runOnCpu: Boolean,
    modifier: Modifier = Modifier,
) {
    Badge(
        modifier = modifier,
        containerColor = if (runOnCpu) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        },
        contentColor = if (runOnCpu) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onPrimaryContainer
        },
    ) {
        Text(
            text = modelAcceleratorLabel(runOnCpu),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

/** Downloaded check-mark + label shown at the card's trailing edge. */
@Composable
internal fun ModelCardDownloadedStatus(isSelected: Boolean) {
    val statusColor = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer
    } else {
        MaterialTheme.colorScheme.primary
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = "downloaded",
            tint = statusColor,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = stringResource(R.string.downloaded),
            style = MaterialTheme.typography.labelMedium,
            color = statusColor,
        )
    }
}
