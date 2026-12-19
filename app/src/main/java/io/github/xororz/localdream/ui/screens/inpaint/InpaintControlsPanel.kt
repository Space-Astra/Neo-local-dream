package io.github.xororz.localdream.ui.screens.inpaint

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.ToolMode

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun InpaintControlsPanel(
    toolMode: ToolMode,
    brushSizeDp: Float,
    brushColor: Int,
    undoEnabled: Boolean,
    redoEnabled: Boolean,
    clearEnabled: Boolean,
    invertEnabled: Boolean,
    resetViewEnabled: Boolean,
    onToolModeSelect: (ToolMode) -> Unit,
    onBrushSizeChange: (Float) -> Unit,
    onColorSwatchClick: () -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onClearRequest: () -> Unit,
    onToggleInvert: () -> Unit,
    onResetView: () -> Unit,
) {
    val density = LocalDensity.current
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
        ) {
            Text(
                stringResource(R.string.inpaint_hint),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = 12.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(
                        ButtonGroupDefaults.ConnectedSpaceBetween,
                    ),
                ) {
                    ToggleButton(
                        checked = toolMode == ToolMode.BRUSH,
                        onCheckedChange = { if (it) onToolModeSelect(ToolMode.BRUSH) },
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(
                            Icons.Default.Brush,
                            contentDescription = "Brush Tool",
                            modifier = Modifier.size(ToggleButtonDefaults.IconSize),
                        )
                    }
                    ToggleButton(
                        checked = toolMode == ToolMode.ERASER,
                        onCheckedChange = { if (it) onToolModeSelect(ToolMode.ERASER) },
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                    ) {
                        Icon(
                            Icons.Default.FormatPaint,
                            contentDescription = "Eraser Tool",
                            modifier = Modifier.size(ToggleButtonDefaults.IconSize),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                ) {
                    Slider(
                        value = brushSizeDp,
                        onValueChange = onBrushSizeChange,
                        valueRange = 5f..50f,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Box(
                    modifier = Modifier
                        .width(50.dp)
                        .padding(start = 4.dp)
                        .aspectRatio(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    val indicatorSize = with(density) { brushSizeDp.dp }
                    val eraserColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    val borderColor = MaterialTheme.colorScheme.outlineVariant
                    // Visible color ring + palette glyph so the swatch
                    // reads as a button that opens the color picker.
                    Box(
                        modifier = Modifier
                            .size(indicatorSize.coerceAtMost(50.dp))
                            .clip(CircleShape)
                            .background(
                                if (toolMode == ToolMode.BRUSH) {
                                    ComposeColor(brushColor)
                                } else {
                                    eraserColor
                                },
                            )
                            .border(
                                width = 2.dp,
                                color = if (toolMode == ToolMode.BRUSH) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    borderColor
                                },
                                shape = CircleShape,
                            )
                            .clickable(enabled = toolMode == ToolMode.BRUSH) {
                                if (toolMode == ToolMode.BRUSH) {
                                    onColorSwatchClick()
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (toolMode == ToolMode.BRUSH) {
                            Icon(
                                imageVector = Icons.Default.Palette,
                                contentDescription = stringResource(R.string.brush_color),
                                tint = ComposeColor(contrastTintFor(brushColor)),
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(
                    16.dp,
                    Alignment.CenterHorizontally,
                ),
            ) {
                Button(
                    onClick = onUndo,
                    enabled = undoEnabled,
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = "Undo",
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.undo))
                }

                Button(
                    onClick = onRedo,
                    enabled = redoEnabled,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Redo,
                        contentDescription = "Redo",
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.redo))
                }
            }

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(
                    8.dp,
                    Alignment.CenterHorizontally,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onClearRequest,
                    enabled = clearEnabled,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.inpaint_clear_action))
                }
                FilledTonalButton(
                    onClick = onToggleInvert,
                    enabled = invertEnabled,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.inpaint_invert))
                }
                FilledTonalButton(
                    onClick = onResetView,
                    enabled = resetViewEnabled,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(stringResource(R.string.inpaint_reset_view))
                }
            }
        }
    }
}
