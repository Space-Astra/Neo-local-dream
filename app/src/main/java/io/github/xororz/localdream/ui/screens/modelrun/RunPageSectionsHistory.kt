package io.github.xororz.localdream.ui.screens.modelrun

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.theme.Motion
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Fading empty-state illustration shown when no history row matches. */
@Composable
internal fun RunPageSectionsHistoryEmptyState() {
    var emptyVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { emptyVisible = true }
    val emptyAlpha by animateFloatAsState(
        targetValue = if (emptyVisible) 1f else 0f,
        animationSpec = Motion.Fade,
        label = "emptyAlpha",
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(emptyAlpha),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.offset(y = (-60).dp),
        ) {
            Icon(
                imageVector = Icons.Default.Image,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.no_history),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(R.string.no_history_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** One square history cell with favorite badge, timestamp overlay and selection indicator. */
@Composable
internal fun RunPageSectionsHistoryGridItem(
    item: HistoryItem,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    timestampFormat: SimpleDateFormat,
    locale: Locale,
    onItemClick: (HistoryItem) -> Unit,
    onItemLongClick: (HistoryItem) -> Unit,
) {
    val context = LocalContext.current
    val gridImageRequest = remember(item.imageFile.path) {
        ImageRequest.Builder(context)
            .data(item.imageFile)
            .size(512)
            .crossfade(true)
            .build()
    }
    Card(
        modifier = Modifier.aspectRatio(1f),
        shape = MaterialTheme.shapes.medium,
        elevation = CardDefaults.cardElevation(
            defaultElevation = 2.dp,
        ),
    ) {
        // Clickable inside the card so its ripple is clipped
        // to the rounded shape (square corners otherwise).
        Box(
            modifier = Modifier.combinedClickable(
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(item) },
            ),
        ) {
            AsyncImage(
                model = gridImageRequest,
                contentDescription = "Generated image",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            MaterialTheme.colorScheme.primary.copy(
                                alpha = 0.2f,
                            ),
                        ),
                )
            }

            if (item.favorite) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = "favorited",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(16.dp),
                )
            }

            // Timestamp overlay
            Surface(
                modifier = Modifier.align(Alignment.BottomStart),
                shape = RoundedCornerShape(
                    topStart = 0.dp,
                    topEnd = 4.dp,
                    bottomStart = 12.dp,
                    bottomEnd = 0.dp,
                ),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
                    .copy(alpha = 0.8f),
            ) {
                Text(
                    text = remember(item.timestamp, locale) {
                        timestampFormat.format(Date(item.timestamp))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(
                        horizontal = 6.dp,
                        vertical = 3.dp,
                    ),
                )
            }

            // Selection indicator
            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(24.dp)
                        .background(
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f)
                            },
                            shape = CircleShape,
                        )
                        .border(
                            width = 2.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                Color.White
                            },
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Floating bottom toolbar for history selection mode (exit, select all, save, delete). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RunPageSectionsHistorySelectionToolbar(
    selectedCount: Int,
    totalCount: Int,
    isBatchSaving: Boolean,
    onExitSelection: () -> Unit,
    onToggleSelectAll: () -> Unit,
    onBatchSave: () -> Unit,
    onBatchDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAllSelected = isAllHistorySelected(totalCount, selectedCount)
    HorizontalFloatingToolbar(
        expanded = true,
        modifier = modifier.padding(16.dp),
        leadingContent = {
            IconButton(
                onClick = onExitSelection,
                enabled = !isBatchSaving,
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Exit selection mode",
                )
            }
        },
        trailingContent = {
            CompositionLocalProvider(
                LocalMinimumInteractiveComponentSize provides Dp.Unspecified,
            ) {
                IconButton(
                    onClick = onToggleSelectAll,
                    enabled = !isBatchSaving,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(
                        imageVector = if (isAllSelected) {
                            Icons.Default.CheckCircle
                        } else {
                            Icons.Default.CheckCircleOutline
                        },
                        contentDescription = if (isAllSelected) "Deselect all" else "Select all",
                    )
                }
                IconButton(
                    onClick = onBatchSave,
                    enabled = selectedCount > 0 && !isBatchSaving,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.primary,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = "Save selected",
                    )
                }
                IconButton(
                    onClick = onBatchDelete,
                    enabled = selectedCount > 0 && !isBatchSaving,
                    colors = IconButtonDefaults.iconButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete selected",
                    )
                }
            }
        },
    ) {
        Text(
            text = pluralStringResource(
                R.plurals.selected_items_count,
                selectedCount,
                selectedCount,
            ),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}
