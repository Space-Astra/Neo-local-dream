package io.github.xororz.localdream.ui.screens.upscale

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Compare
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.ZoomableImage
import io.github.xororz.localdream.ui.theme.Motion

/**
 * Upscaled result card (curtain comparison or zoomed result), the save button,
 * and the action row for compare/reset/send-to-UltraFix.
 */
@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun ColumnScope.UpscaleResultPane(
    originalUri: Uri?,
    upscaledUri: Uri?,
    upscaledBitmap: Bitmap?,
    compareMode: Boolean,
    compareSplit: Float,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    isUpscaling: Boolean,
    onCompareModeChange: (Boolean) -> Unit,
    onSplitChange: (Float) -> Unit,
    onTransform: (scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    onResetView: () -> Unit,
    onSave: () -> Unit,
    onSendToUltrafix: () -> Unit,
) {
    AnimatedVisibility(
        visible = upscaledUri != null,
        enter = fadeIn(animationSpec = Motion.Fade) +
            expandVertically(expandFrom = Alignment.Top, animationSpec = Motion.Expand),
        exit = fadeOut(animationSpec = Motion.FadeOut) +
            shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = Motion.Shrink),
        modifier = Modifier
            .fillMaxWidth()
            .weight(1f),
    ) {
        ElevatedCard(
            modifier = Modifier.fillMaxSize(),
            shape = MaterialTheme.shapes.large,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (compareMode && originalUri != null) {
                    CurtainCompareView(
                        originalUri = originalUri,
                        upscaledUri = upscaledUri,
                        split = compareSplit,
                        scale = scale,
                        offsetX = offsetX,
                        offsetY = offsetY,
                        onSplitChange = onSplitChange,
                        onTransform = onTransform,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                    )
                } else {
                    ZoomableImage(
                        imageUri = upscaledUri,
                        contentDescription = stringResource(R.string.upscaled_image),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        scale = scale,
                        offsetX = offsetX,
                        offsetY = offsetY,
                        onTransform = onTransform,
                        useOriginalSize = true,
                    )
                }

                FilledTonalIconButton(
                    onClick = onSave,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Save,
                        contentDescription = stringResource(R.string.save_image),
                    )
                }

                upscaledBitmap?.let { shown ->
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small,
                    ) {
                        Text(
                            text = "${shown.width} × ${shown.height}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
    if (upscaledUri != null) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                8.dp,
                Alignment.CenterHorizontally,
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            FilterChip(
                selected = compareMode,
                onClick = { onCompareModeChange(!compareMode) },
                enabled = originalUri != null,
                label = { Text(stringResource(R.string.upscale_compare)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Compare,
                        contentDescription = null,
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                    )
                },
            )
            FilledTonalButton(
                onClick = onResetView,
                enabled = !UpscaleViewTransform(
                    scale = scale,
                    offsetX = offsetX,
                    offsetY = offsetY,
                ).isDefault,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(stringResource(R.string.upscale_reset_view))
            }
            FilledTonalButton(
                onClick = onSendToUltrafix,
                enabled = !isUpscaling,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.upscale_send_to_ultrafix))
            }
        }
    }
    if (upscaledUri == null) {
        Spacer(modifier = Modifier.weight(1f))
    }
}
