package io.github.xororz.localdream.ui.screens.assets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.assets.AssetInventoryRepository
import io.github.xororz.localdream.data.assets.StorageOverview

@Composable
internal fun AssetsHomeStorageOverviewCard(
    overview: StorageOverview,
    isLoaded: Boolean,
    onQuickClean: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val segments = assetsHomeStorageSegments(overview)

    Card(
        modifier = modifier.fillMaxWidth(),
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
            AssetsHomeStorageHeader(
                overview = overview,
                isLoaded = isLoaded,
                onQuickClean = onQuickClean,
            )
            AssetsHomeStorageBar(segments = segments)
            AssetsHomeStorageLegend(segments = segments)
        }
    }
}

@Composable
private fun AssetsHomeStorageHeader(
    overview: StorageOverview,
    isLoaded: Boolean,
    onQuickClean: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = Icons.Default.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column {
                Text(
                    text = stringResource(
                        R.string.assets_storage_total_managed,
                        if (isLoaded) {
                            AssetInventoryRepository.formatBytes(overview.totalManagedBytes)
                        } else {
                            "…"
                        },
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                val locLabel = when (overview.location) {
                    ModelStorage.Location.INTERNAL -> stringResource(R.string.model_storage_internal)

                    ModelStorage.Location.DOWNLOADS -> stringResource(
                        R.string.model_storage_public,
                        ModelStorage.PUBLIC_FOLDER,
                    )
                }
                Text(
                    text = "$locLabel · " + stringResource(
                        R.string.assets_storage_free,
                        if (isLoaded) AssetInventoryRepository.formatBytes(overview.freeBytes) else "…",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isLoaded && overview.savedByDedupBytes > 0L) {
                    Text(
                        text = stringResource(
                            R.string.assets_storage_saved_by_dedup,
                            AssetInventoryRepository.formatBytes(overview.savedByDedupBytes),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        FilledTonalButton(
            onClick = onQuickClean,
            enabled = assetsHomeCanQuickClean(isLoaded, overview),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
            Icon(
                imageVector = Icons.Default.CleaningServices,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.assets_quick_clean),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}

@Composable
private fun AssetsHomeStorageBar(
    segments: List<AssetsHomeStorageSegment>,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(5.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        segments.forEach { segment ->
            if (segment.isVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .weight(segment.fraction)
                        .background(AssetsHomeStorageSegmentColor(segment.kind)),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssetsHomeStorageLegend(
    segments: List<AssetsHomeStorageSegment>,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        segments.forEach { segment ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(AssetsHomeStorageSegmentColor(segment.kind)),
                )
                Text(
                    text = "${AssetsHomeStorageSegmentLabel(segment.kind)} " +
                        AssetInventoryRepository.formatBytes(segment.bytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AssetsHomeStorageSegmentColor(kind: AssetsHomeStorageSegmentKind): Color = when (kind) {
    AssetsHomeStorageSegmentKind.MODELS -> MaterialTheme.colorScheme.primary
    AssetsHomeStorageSegmentKind.UPSCALERS -> MaterialTheme.colorScheme.tertiary
    AssetsHomeStorageSegmentKind.HISTORY -> MaterialTheme.colorScheme.secondary
    AssetsHomeStorageSegmentKind.ADDONS -> Color(0xFF43A047)
    AssetsHomeStorageSegmentKind.CACHES -> MaterialTheme.colorScheme.error
}

@Composable
private fun AssetsHomeStorageSegmentLabel(kind: AssetsHomeStorageSegmentKind): String = stringResource(
    when (kind) {
        AssetsHomeStorageSegmentKind.MODELS -> R.string.assets_storage_models_label
        AssetsHomeStorageSegmentKind.UPSCALERS -> R.string.assets_storage_upscalers_label
        AssetsHomeStorageSegmentKind.HISTORY -> R.string.assets_storage_history_label
        AssetsHomeStorageSegmentKind.ADDONS -> R.string.assets_storage_addons_label
        AssetsHomeStorageSegmentKind.CACHES -> R.string.assets_storage_caches_label
    },
)
