package io.github.xororz.localdream.ui.screens.draw

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Approval
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Colorize
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrushToolsComponent(
    currentColor: Color,
    onColorClick: () -> Unit,
    currentSize: Float,
    onSizeChange: (Float) -> Unit,
    currentAlpha: Float,
    onAlphaChange: (Float) -> Unit,
    currentBlur: Float,
    onBlurChange: (Float) -> Unit,
    isEraserMode: Boolean,
    onEraserModeChange: (Boolean) -> Unit,
    isPickerMode: Boolean,
    onPickerModeChange: (Boolean) -> Unit,
    isZoomMode: Boolean,
    onZoomModeChange: (Boolean) -> Unit,
    isTouchpadMode: Boolean,
    onTouchpadModeChange: (Boolean) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    canUndo: Boolean,
    canRedo: Boolean,
    onClearAll: () -> Unit,
    onAdjustmentStateChange: (Boolean) -> Unit,
    cloneMode: CloneMode,
    onCloneModeClick: () -> Unit,
) {
    val sizeInteractionSource = remember { MutableInteractionSource() }
    val alphaInteractionSource = remember { MutableInteractionSource() }
    val blurInteractionSource = remember { MutableInteractionSource() }
    val isSizeDragged by sizeInteractionSource.collectIsDraggedAsState()
    val isAlphaDragged by alphaInteractionSource.collectIsDraggedAsState()
    val isBlurDragged by blurInteractionSource.collectIsDraggedAsState()

    LaunchedEffect(isSizeDragged, isAlphaDragged, isBlurDragged) {
        onAdjustmentStateChange(isSizeDragged || isAlphaDragged || isBlurDragged)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Slider(
                    value = currentSize,
                    onValueChange = onSizeChange,
                    valueRange = 5f..200f,
                    interactionSource = sizeInteractionSource,
                )
                Text(
                    text = stringResource(R.string.draw_size, currentSize.toInt()),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Slider(
                    value = currentAlpha,
                    onValueChange = onAlphaChange,
                    valueRange = 0.1f..1f,
                    interactionSource = alphaInteractionSource,
                )
                Text(
                    text = stringResource(R.string.draw_transparency, (currentAlpha * 100).toInt()),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Slider(
                    value = currentBlur,
                    onValueChange = onBlurChange,
                    valueRange = 0f..100f,
                    interactionSource = blurInteractionSource,
                )
                Text(
                    text = stringResource(R.string.draw_blur, currentBlur.toInt()),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            // Current color / Select color
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                FilledIconButton(
                    onClick = onColorClick,
                    enabled = !isEraserMode && cloneMode == CloneMode.OFF,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = currentColor,
                        contentColor = if (currentColor.luminance() > 0.5f) {
                            Color.Black
                        } else {
                            Color.White
                        },
                        disabledContainerColor = currentColor.copy(alpha = 0.38f),
                    ),
                ) {
                    Icon(
                        imageVector = Icons.Default.Palette,
                        contentDescription = stringResource(R.string.draw_color),
                        modifier = Modifier.size(20.dp),
                    )
                }
                ToolLabel(stringResource(R.string.draw_color))
            }
            DrawToolButton(
                checked = isPickerMode,
                onCheckedChange = onPickerModeChange,
                icon = Icons.Default.Colorize,
                label = stringResource(R.string.draw_pipette),
            )
            DrawToolButton(
                checked = cloneMode != CloneMode.OFF,
                onCheckedChange = { onCloneModeClick() },
                icon = when (cloneMode) {
                    CloneMode.OFF -> Icons.Default.Approval
                    CloneMode.SELECTING -> Icons.Default.SelectAll
                    CloneMode.DRAWING -> Icons.Default.Brush
                },
                label = stringResource(R.string.draw_clone),
            )
            DrawToolButton(
                checked = isEraserMode,
                onCheckedChange = onEraserModeChange,
                icon = Icons.Default.FormatPaint,
                label = stringResource(R.string.draw_eraser),
            )
            DrawToolButton(
                checked = false,
                onCheckedChange = { if (canUndo) onUndo() },
                icon = Icons.AutoMirrored.Filled.Undo,
                label = stringResource(R.string.undo),
                enabled = canUndo,
            )
            DrawToolButton(
                checked = false,
                onCheckedChange = { if (canRedo) onRedo() },
                icon = Icons.AutoMirrored.Filled.Redo,
                label = stringResource(R.string.redo),
                enabled = canRedo,
            )
            DrawToolButton(
                checked = isZoomMode,
                onCheckedChange = onZoomModeChange,
                icon = Icons.Default.Search,
                label = stringResource(R.string.draw_zoom),
            )
            DrawToolButton(
                checked = isTouchpadMode,
                onCheckedChange = onTouchpadModeChange,
                icon = Icons.Default.TouchApp,
                label = stringResource(R.string.draw_touchpad),
            )
            DrawToolButton(
                checked = false,
                onCheckedChange = { onClearAll() },
                icon = Icons.Default.Delete,
                label = stringResource(R.string.draw_clear_all),
            )
        }
    }
}

@Composable
private fun ToolLabel(label: String) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        maxLines = 1,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun DrawToolButton(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledIconToggleButton(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(20.dp),
            )
        }
        ToolLabel(label)
    }
}
