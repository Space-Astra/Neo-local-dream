package io.github.xororz.localdream.ui.screens.draw

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import kotlin.math.roundToInt

@Composable
internal fun DrawRemainingCanvasSection(
    paddingValues: PaddingValues,
    originalBitmap: Bitmap,
    originalImageBitmap: ImageBitmap,
    committedBitmap: Bitmap?,
    committedImageBitmap: ImageBitmap?,
    previewCanvas: Canvas?,
    previewImageBitmap: ImageBitmap?,
    committedCopyPaint: Paint,
    settings: BrushSettingsStateHolder,
    tools: DrawToolModeStateHolder,
    history: DrawHistoryStateHolder<StrokePath>,
    viewport: DrawViewportStateHolder,
    activeStroke: DrawActiveStrokeStateHolder,
    activeCloneShader: () -> BitmapShader?,
    isSaving: Boolean,
    showColorPickerDialog: Boolean,
    onColorSelected: (Int) -> Unit,
    onColorPickerDismiss: () -> Unit,
    onPickerFinished: () -> Unit,
) {
    val isEraserMode = tools.eraserMode
    val currentSize = settings.activeSize(isEraserMode)
    val currentAlpha = settings.activeAlpha(isEraserMode)
    val currentBlur = settings.activeBlur(isEraserMode)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .background(Color.Black)
            .clipToBounds(),
        contentAlignment = Alignment.TopStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned {
                    viewport.onViewportMeasured(it.size.width, it.size.height)
                }
                .testTag("drawing_canvas")
                .graphicsLayer {
                    scaleX = viewport.zoomScale
                    scaleY = viewport.zoomScale
                    translationX = viewport.zoomOffsetX
                    translationY = viewport.zoomOffsetY
                }
                .pointerInput(
                    tools.zoomMode,
                    tools.pickerMode,
                    tools.touchpadMode,
                    tools.cloneMode,
                    isSaving,
                ) {
                    if (isSaving) return@pointerInput
                    handleDrawCanvasGestures(
                        tools = tools,
                        viewport = viewport,
                        history = history,
                        settings = settings,
                        activeStroke = activeStroke,
                        originalBitmap = originalBitmap,
                        cloneShader = activeCloneShader,
                        onColorPicked = { settings.setColor(it) },
                        onPickerFinished = onPickerFinished,
                    )
                },
        ) {
            Image(
                bitmap = originalImageBitmap,
                contentDescription = stringResource(R.string.draw_original_background),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
            ComposeCanvas(
                modifier = Modifier.fillMaxSize(),
                onDraw = {
                    activeStroke.redrawTrigger
                    val committed = committedBitmap
                    val activePath = activeStroke.activePath
                    if (activePath == null) {
                        committedImageBitmap?.let { drawImage(it) }
                    } else if (committed != null && previewCanvas != null && previewImageBitmap != null) {
                        // Copy committed layer once and draw only the active stroke on top,
                        // avoiding O(N) full-history software redraws on every pointer move.
                        previewCanvas.drawBitmap(committed, 0f, 0f, committedCopyPaint)
                        drawStrokePaths(
                            previewCanvas,
                            listOf(
                                StrokePath(
                                    path = activePath,
                                    color = Color(settings.colorArgb),
                                    strokeWidth = currentSize,
                                    alpha = currentAlpha,
                                    isEraser = isEraserMode,
                                    blurRadius = currentBlur,
                                    cloneShader = if (tools.cloneMode == CloneMode.DRAWING) {
                                        activeCloneShader()
                                    } else {
                                        null
                                    },
                                ),
                            ),
                        )
                        drawImage(previewImageBitmap)
                    }
                },
            )
            if (tools.showPreview) {
                val density = LocalDensity.current
                val brushSizeInDp = with(density) { currentSize.toDp() }
                val isSelecting = tools.cloneMode == CloneMode.SELECTING
                val baseColor = if (isEraserMode) {
                    Color.White
                } else if (isSelecting) {
                    Color.Cyan
                } else {
                    Color(settings.colorArgb)
                }
                val finalAlpha = if (isEraserMode) {
                    0.4f
                } else if (isSelecting) {
                    0.6f
                } else {
                    currentAlpha
                }

                Box(
                    modifier = Modifier
                        .size(brushSizeInDp)
                        .offset {
                            IntOffset(
                                (viewport.previewOffsetX - currentSize / 2f).roundToInt(),
                                (viewport.previewOffsetY - currentSize / 2f).roundToInt(),
                            )
                        }
                        .testTag("brush_indicator")
                        .border(
                            width = if (isSelecting) 2.5.dp else 1.5.dp,
                            color = if (isEraserMode) {
                                Color.Red
                            } else if (isSelecting) {
                                Color.Cyan
                            } else {
                                Color.White
                            },
                            shape = if (isSelecting) RectangleShape else CircleShape,
                        ),
                ) {
                    if (tools.cloneMode != CloneMode.SELECTING) {
                        ComposeCanvas(modifier = Modifier.fillMaxSize()) {
                            val radius = size.minDimension / 2f
                            if (currentBlur > 0f) {
                                val ratio = (currentBlur / currentSize).coerceIn(0f, 0.5f)
                                val startRadiusRatio = (1f - ratio * 2f).coerceIn(0f, 1f)
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        colorStops = arrayOf(
                                            0.0f to baseColor.copy(alpha = finalAlpha),
                                            startRadiusRatio to baseColor.copy(alpha = finalAlpha),
                                            1.0f to Color.Transparent,
                                        ),
                                        center = center,
                                        radius = radius,
                                    ),
                                    radius = radius,
                                    center = center,
                                )
                            } else {
                                drawCircle(color = baseColor.copy(alpha = finalAlpha), radius = radius, center = center)
                            }
                        }
                    }
                }
            }
        }
        DrawRemainingColorPickerDialog(
            visible = showColorPickerDialog,
            colorArgb = settings.colorArgb,
            onColorSelected = onColorSelected,
            onDismiss = onColorPickerDismiss,
        )
    }
}
