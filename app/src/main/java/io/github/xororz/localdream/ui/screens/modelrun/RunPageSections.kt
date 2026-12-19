package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.HistoryItem
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.ui.theme.Motion

/** Empty placeholder shown on the result tab until the first image exists. */
@Composable
internal fun RunPageSectionsResultEmptyState(
    onGoToGenerate: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.padding(16.dp),
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val iconScale = remember { Animatable(1f) }
            LaunchedEffect(Unit) {
                iconScale.animateTo(
                    targetValue = 1.1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1500),
                        repeatMode = RepeatMode.Reverse,
                    ),
                )
            }
            Icon(
                imageVector = Icons.Default.Image,
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .graphicsLayer {
                        scaleX = iconScale.value
                        scaleY = iconScale.value
                    },
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.no_results),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                stringResource(R.string.no_results_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onGoToGenerate,
                modifier = Modifier.padding(top = 8.dp),
            ) {
                Text(stringResource(R.string.go_to_generate))
            }
        }
    }
}

/** Title row of the result card with favorite, report, upscale, UltraFix and save actions. */
@Composable
internal fun RunPageSectionsResultHeader(
    currentBitmap: Bitmap?,
    isFavorite: Boolean?,
    showReportButton: Boolean,
    showUpscaleButton: Boolean,
    upscaleEnabled: Boolean,
    showUltrafixButton: Boolean,
    ultrafixEnabled: Boolean,
    onFavoriteClick: () -> Unit,
    onReportClick: () -> Unit,
    onUpscaleClick: () -> Unit,
    onUltrafixClick: () -> Unit,
    onSaveClick: (Bitmap) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(R.string.result_tab),
            style = MaterialTheme.typography.titleMedium,
        )
        currentBitmap?.let { bitmap ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(
                    8.dp,
                ),
            ) {
                if (isFavorite != null) {
                    FilledTonalIconButton(
                        onClick = onFavoriteClick,
                    ) {
                        Icon(
                            imageVector = if (isFavorite) {
                                Icons.Default.Favorite
                            } else {
                                Icons.Default.FavoriteBorder
                            },
                            contentDescription = "toggle favorite",
                        )
                    }
                }

                if (showReportButton) {
                    FilledTonalIconButton(
                        onClick = onReportClick,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Report,
                            contentDescription = "report inappropriate content",
                        )
                    }
                }

                if (showUpscaleButton) {
                    FilledTonalIconButton(
                        onClick = onUpscaleClick,
                        enabled = upscaleEnabled,
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = "upscale image",
                        )
                    }
                }

                if (showUltrafixButton) {
                    FilledTonalIconButton(
                        onClick = onUltrafixClick,
                        enabled = ultrafixEnabled,
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "ultrafix image",
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = { onSaveClick(bitmap) },
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = "save image",
                    )
                }
            }
        }
    }
}

/** Tappable result preview with a static shadowed surface and crossfaded image. */
@Composable
internal fun RunPageSectionsResultPreview(
    currentBitmap: Bitmap?,
    imageVersion: Int,
    onPreviewClick: () -> Unit,
) {
    // The shadowed Surface stays outside AnimatedContent: a
    // drop shadow rendered inside the crossfade's alpha layer
    // composites with a rectangular outline and flashes square
    // corners. Keeping it static lets only the image crossfade,
    // clipped to the rounded shape.
    Surface(
        onClick = onPreviewClick,
        enabled = currentBitmap != null,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        shape = MaterialTheme.shapes.medium,
        shadowElevation = 4.dp,
    ) {
        AnimatedContent(
            targetState = imageVersion to currentBitmap,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                fadeIn(animationSpec = Motion.Fade) togetherWith
                    fadeOut(animationSpec = Motion.FadeOut)
            },
            label = "ImagePreviewCrossfade",
        ) { (_, bitmap) ->
            val context = LocalContext.current
            bitmap?.let {
                val previewRequest = remember(it) {
                    ImageRequest.Builder(context)
                        .data(it)
                        .size(coil.size.Size.ORIGINAL)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = previewRequest,
                    contentDescription = "generated image",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** Recent thumbnails below the preview; snaps back to the head when a new result arrives. */
@Composable
internal fun RunPageSectionsResultThumbnailStrip(
    recentHistory: List<HistoryItem>,
    onHistoryThumbClick: (HistoryItem) -> Unit,
) {
    if (recentHistory.size > 1) {
        val thumbListState = rememberLazyListState()
        val newestId = recentHistory.firstOrNull()?.id
        LaunchedEffect(newestId) {
            // New items are inserted at the head and the keyed lazy list anchors
            // to the currently visible thumb; the snap is ordered after the
            // anchoring measure pass via the frame wait.
            if (
                shouldSnapThumbStripToNewest(
                    newestId = newestId,
                    firstVisibleItemIndex = thumbListState.firstVisibleItemIndex,
                    firstVisibleItemScrollOffset = thumbListState.firstVisibleItemScrollOffset,
                )
            ) {
                withFrameNanos {}
                thumbListState.scrollToItem(0)
            }
        }
        LazyRow(
            state = thumbListState,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(
                8.dp,
            ),
        ) {
            items(
                recentHistory.take(RESULT_THUMBNAIL_LIMIT),
                key = { it.id },
            ) { item ->
                val context = LocalContext.current
                val thumbRequest = remember(item.imageFile.path) {
                    ImageRequest.Builder(context)
                        .data(item.imageFile)
                        .size(256)
                        .crossfade(true)
                        .build()
                }
                Card(
                    onClick = { onHistoryThumbClick(item) },
                    modifier = Modifier.size(72.dp),
                    shape = MaterialTheme.shapes.small,
                ) {
                    AsyncImage(
                        model = thumbRequest,
                        contentDescription = "thumb",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/** Generation parameter summary card; tap opens the full parameter dialog. */
@Composable
internal fun RunPageSectionsResultParamsCard(
    generationParams: GenerationParameters?,
    onShowParameters: () -> Unit,
) {
    Card(
        onClick = onShowParameters,
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.generation_params),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Icon(
                    Icons.Default.Info,
                    contentDescription = "view details",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            generationParams?.let { params ->
                Text(
                    stringResource(
                        R.string.result_params,
                        params.steps,
                        params.cfg,
                        params.seed.toString(),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    stringResource(
                        R.string.result_params_2,
                        params.width,
                        params.height,
                        params.generationTime
                            ?: "unknown",
                        resultBackendLabel(params.runOnCpu, params.useOpenCL),
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Explicit UltraFix local-image import entry on the result tab. */
@Composable
internal fun RunPageSectionsUltrafixImportCard(
    ultrafixImportEnabled: Boolean,
    onImportUltrafixClick: () -> Unit,
) {
    Card(
        onClick = onImportUltrafixClick,
        enabled = ultrafixImportEnabled,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.ultrafix_import_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = stringResource(R.string.ultrafix_import_entry_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}
