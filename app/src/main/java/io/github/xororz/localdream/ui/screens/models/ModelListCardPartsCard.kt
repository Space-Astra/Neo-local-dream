package io.github.xororz.localdream.ui.screens.models

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.ui.theme.Motion

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
internal fun ModelListModelCard(
    model: Model,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    isPinned: Boolean = false,
) {
    val interaction = resolveModelCardInteraction(
        isDownloaded = model.isDownloaded,
        isSelectionMode = isSelectionMode,
    )
    val isDisabledInSelection = interaction.isDisabledInSelection

    val elevation by animateFloatAsState(
        targetValue = if (isSelected) 4f else 1f,
        animationSpec = Motion.springExpressiveSpatial(),
        label = "CardElevationAnimation",
    )

    val targetContainer = when {
        isSelected -> MaterialTheme.colorScheme.secondaryContainer
        isDisabledInSelection -> MaterialTheme.colorScheme.surfaceContainerLow
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val backgroundColor by animateColorAsState(
        targetValue = targetContainer,
        animationSpec = tween(Motion.DurationMedium, easing = Motion.Standard),
        label = "CardBackgroundColorAnimation",
    )

    val primaryContent = when {
        isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
        isDisabledInSelection -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        else -> MaterialTheme.colorScheme.onSurface
    }
    val secondaryContent = when {
        isSelected -> MaterialTheme.colorScheme.onSecondaryContainer
        isDisabledInSelection -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    ElevatedCard(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.elevatedCardColors(
            containerColor = backgroundColor,
            contentColor = primaryContent,
        ),
        elevation = CardDefaults.elevatedCardElevation(
            defaultElevation = elevation.dp,
        ),
        shape = MaterialTheme.shapes.large,
    ) {
        // The clickable lives inside the card so its press/ripple indication is
        // clipped to the card's rounded shape. On the outer modifier the ripple
        // would render as a rectangle and show square corners on long-press.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = {
                        if (interaction.clickEnabled) onClick()
                    },
                    onLongClick = {
                        if (interaction.longClickEnabled) onLongClick()
                    },
                ),
        ) {
            ModelCardAcceleratorBadge(
                runOnCpu = model.runOnCpu,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            )

            ModelCardBody(
                model = model,
                isPinned = isPinned,
                isSelected = isSelected,
                primaryContent = primaryContent,
                secondaryContent = secondaryContent,
            )
        }
    }
}

@Composable
private fun ModelCardBody(
    model: Model,
    isPinned: Boolean,
    isSelected: Boolean,
    primaryContent: Color,
    secondaryContent: Color,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
    ) {
        ModelCardHeader(
            name = model.name,
            isPinned = isPinned,
            primaryContent = primaryContent,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = model.description,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            color = secondaryContent,
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ModelCardInfoChips(
                approximateSize = model.approximateSize,
                runOnCpu = model.runOnCpu,
                generationSize = model.generationSize,
                color = secondaryContent,
                modifier = Modifier.weight(1f),
            )
            ModelCardStatusArea(
                isDownloaded = model.isDownloaded,
                isSelected = isSelected,
                contentColor = secondaryContent,
            )
        }
    }
}

@Composable
private fun ModelCardHeader(
    name: String,
    isPinned: Boolean,
    primaryContent: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (isPinned) {
            Icon(
                imageVector = Icons.Default.PushPin,
                contentDescription = stringResource(R.string.pin_to_top),
                tint = primaryContent,
                modifier = Modifier.size(18.dp),
            )
        }
        Text(
            text = name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Normal,
            color = primaryContent,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

@Composable
private fun ModelCardInfoChips(
    approximateSize: String,
    runOnCpu: Boolean,
    generationSize: Int,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        InfoChip(
            icon = Icons.Default.SdStorage,
            label = approximateSize,
            color = color,
        )
        InfoChip(
            icon = Icons.Default.AspectRatio,
            label = modelResolutionLabel(runOnCpu = runOnCpu, generationSize = generationSize),
            color = color,
        )
    }
}

@Composable
private fun ModelCardStatusArea(
    isDownloaded: Boolean,
    isSelected: Boolean,
    contentColor: Color,
) {
    if (isDownloaded) {
        ModelCardDownloadedStatus(isSelected = isSelected)
    } else {
        InfoChip(
            icon = Icons.Default.CloudDownload,
            label = stringResource(R.string.download),
            color = contentColor,
        )
    }
}
