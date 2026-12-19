package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.draw.BrushDefaults
import io.github.xororz.localdream.ui.screens.draw.BrushSettingsStateHolder
import io.github.xororz.localdream.ui.screens.draw.BrushToolsComponent
import io.github.xororz.localdream.ui.screens.draw.DrawActiveStrokeStateHolder
import io.github.xororz.localdream.ui.screens.draw.DrawHistoryStateHolder
import io.github.xororz.localdream.ui.screens.draw.DrawToolModeStateHolder
import io.github.xororz.localdream.ui.screens.draw.DrawTopBar
import io.github.xororz.localdream.ui.screens.draw.DrawViewportStateHolder
import io.github.xororz.localdream.ui.screens.draw.SimpleColorPickerDialog
import io.github.xororz.localdream.ui.screens.draw.cloneSelectionCrop
import io.github.xororz.localdream.ui.screens.draw.createCloneShader
import io.github.xororz.localdream.ui.screens.draw.drawStrokePaths
import io.github.xororz.localdream.ui.screens.draw.handleDrawCanvasGestures
import io.github.xororz.localdream.ui.screens.draw.renderDrawingForExport
import io.github.xororz.localdream.ui.screens.draw.renderDrawingLayer as renderDrawingLayerImpl
import io.github.xororz.localdream.ui.screens.draw.snapshotStrokes
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

typealias CloneMode = io.github.xororz.localdream.ui.screens.draw.CloneMode
typealias StrokePath = io.github.xororz.localdream.ui.screens.draw.StrokePath

internal fun renderDrawingLayer(
    paths: List<StrokePath>,
    viewportWidth: Int,
    viewportHeight: Int,
    bitmapWidth: Int,
    bitmapHeight: Int,
): Bitmap = renderDrawingLayerImpl(paths, viewportWidth, viewportHeight, bitmapWidth, bitmapHeight)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DrawScreen(
    originalBitmap: Bitmap,
    onDrawingSaved: suspend (Bitmap, Bitmap) -> Unit,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSaving by remember { mutableStateOf(false) }
    val prefs = remember { context.getSharedPreferences("brush_prefs", Context.MODE_PRIVATE) }
    val settings = remember {
        BrushSettingsStateHolder(
            initialColorArgb = prefs.getInt("brush_color", BrushDefaults.COLOR_ARGB),
            initialBrushSize = prefs.getFloat("brush_size", BrushDefaults.BRUSH_SIZE),
            initialBrushAlpha = prefs.getFloat("brush_alpha", BrushDefaults.BRUSH_ALPHA),
            initialBrushBlur = prefs.getFloat("brush_blur", BrushDefaults.BRUSH_BLUR),
            initialEraserSize = prefs.getFloat("eraser_size", BrushDefaults.ERASER_SIZE),
            initialEraserAlpha = prefs.getFloat("eraser_alpha", BrushDefaults.ERASER_ALPHA),
            initialEraserBlur = prefs.getFloat("eraser_blur", BrushDefaults.ERASER_BLUR),
        )
    }
    val tools = remember { DrawToolModeStateHolder() }
    val history = remember { DrawHistoryStateHolder<StrokePath>() }
    val viewport = remember { DrawViewportStateHolder() }
    val activeStroke = remember { DrawActiveStrokeStateHolder() }
    var activeCloneShader by remember { mutableStateOf<BitmapShader?>(null) }
    var showColorPickerDialog by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }

    // Debounce preference persistence off the main thread while sliders or eyedropper drag.
    LaunchedEffect(
        settings.colorArgb,
        settings.brushSize,
        settings.brushAlpha,
        settings.brushBlur,
        settings.eraserSize,
        settings.eraserAlpha,
        settings.eraserBlur,
    ) {
        delay(250)
        withContext(Dispatchers.IO) {
            prefs.edit {
                putInt("brush_color", settings.colorArgb)
                putFloat("brush_size", settings.brushSize)
                putFloat("brush_alpha", settings.brushAlpha)
                putFloat("brush_blur", settings.brushBlur)
                putFloat("eraser_size", settings.eraserSize)
                putFloat("eraser_alpha", settings.eraserAlpha)
                putFloat("eraser_blur", settings.eraserBlur)
            }
        }
    }

    val isEraserMode = tools.eraserMode
    val currentSize = settings.activeSize(isEraserMode)
    val currentAlpha = settings.activeAlpha(isEraserMode)
    val currentBlur = settings.activeBlur(isEraserMode)
    val viewportWidth = viewport.width
    val viewportHeight = viewport.height
    val originalImageBitmap = remember(originalBitmap) { originalBitmap.asImageBitmap() }
    val committedBitmap = remember(viewportWidth, viewportHeight) {
        if (viewportWidth > 0 && viewportHeight > 0) {
            createBitmap(viewportWidth, viewportHeight)
        } else {
            null
        }
    }
    val committedImageBitmap = remember(committedBitmap) { committedBitmap?.asImageBitmap() }
    val previewBitmap = remember(viewportWidth, viewportHeight) {
        if (viewportWidth > 0 && viewportHeight > 0) {
            createBitmap(viewportWidth, viewportHeight)
        } else {
            null
        }
    }
    val previewImageBitmap = remember(previewBitmap) { previewBitmap?.asImageBitmap() }
    val previewCanvas = remember(previewBitmap) { previewBitmap?.let { Canvas(it) } }
    val committedCopyPaint = remember {
        Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC) }
    }

    LaunchedEffect(history.committedVersion, viewportWidth, viewportHeight, history.strokeCount) {
        committedBitmap?.let { layer ->
            layer.eraseColor(android.graphics.Color.TRANSPARENT)
            drawStrokePaths(Canvas(layer), history.strokes)
            activeStroke.invalidate()
        }
    }

    BackHandler {
        if (!isSaving) onNavigateBack()
    }

    Scaffold(
        topBar = {
            DrawTopBar(
                isSaving = isSaving,
                onNavigateBack = onNavigateBack,
                onDone = {
                    if (history.strokeCount == 0) {
                        onNavigateBack()
                    } else if (viewport.hasViewport && viewport.width > 0 && viewport.height > 0) {
                        val saveViewportWidth = viewport.width
                        val saveViewportHeight = viewport.height
                        // Keep the saved strokes stable while rendering off the UI thread.
                        val savedPaths = snapshotStrokes(history.snapshot())
                        isSaving = true
                        scope.launch {
                            try {
                                val (result, drawing) = withContext(Dispatchers.Default) {
                                    renderDrawingForExport(
                                        originalBitmap = originalBitmap,
                                        paths = savedPaths,
                                        viewportWidth = saveViewportWidth,
                                        viewportHeight = saveViewportHeight,
                                    )
                                }
                                onDrawingSaved(result, drawing)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Toast.makeText(context, "Failed to save drawing: ${e.message}", Toast.LENGTH_LONG).show()
                            } finally {
                                isSaving = false
                            }
                        }
                    }
                },
            )
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface)
                    .windowInsetsPadding(WindowInsets.navigationBars),
            ) {
                Column {
                    BrushToolsComponent(
                        currentColor = Color(settings.colorArgb),
                        onColorClick = { showColorPickerDialog = true },
                        currentSize = currentSize,
                        onSizeChange = { value ->
                            settings.setSize(value, tools.eraserMode)
                            tools.updateAdjustingBrush(true)
                        },
                        currentAlpha = currentAlpha,
                        onAlphaChange = { value ->
                            settings.setAlpha(value, tools.eraserMode)
                            tools.updateAdjustingBrush(true)
                        },
                        currentBlur = currentBlur,
                        onBlurChange = { value ->
                            settings.setBlur(value, tools.eraserMode)
                            tools.updateAdjustingBrush(true)
                        },
                        isEraserMode = tools.eraserMode,
                        onEraserModeChange = { tools.updateEraserMode(it) },
                        isPickerMode = tools.pickerMode,
                        onPickerModeChange = { tools.updatePickerMode(it) },
                        isZoomMode = tools.zoomMode,
                        onZoomModeChange = { tools.updateZoomMode(it) },
                        isTouchpadMode = tools.touchpadMode,
                        onTouchpadModeChange = { tools.updateTouchpadMode(it) },
                        onUndo = { history.undo() },
                        onRedo = { history.redo() },
                        canUndo = history.canUndo && !isSaving,
                        canRedo = history.canRedo && !isSaving,
                        onClearAll = {
                            showClearDialog = true
                        },
                        onAdjustmentStateChange = { isDragging -> tools.updateAdjustingBrush(isDragging) },
                        cloneMode = tools.cloneMode,
                        onCloneModeClick = {
                            tools.toggleCloneMode(
                                confirmSelection = {
                                    if (!viewport.hasViewport || viewport.width <= 0 || viewport.height <= 0) {
                                        false
                                    } else {
                                        val crop = cloneSelectionCrop(
                                            pointX = viewport.previewOffsetX,
                                            pointY = viewport.previewOffsetY,
                                            viewportWidth = viewport.width,
                                            viewportHeight = viewport.height,
                                            bitmapWidth = originalBitmap.width,
                                            bitmapHeight = originalBitmap.height,
                                            brushSize = settings.activeSize(tools.eraserMode),
                                        )
                                        if (crop != null) {
                                            activeCloneShader = createCloneShader(originalBitmap, crop)
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                },
                                onCloneCleared = { activeCloneShader = null },
                            )
                        },
                    )
                }
            }
        },
    ) { paddingValues ->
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
                            cloneShader = { activeCloneShader },
                            onColorPicked = { settings.setColor(it) },
                            onPickerFinished = {
                                Toast.makeText(context, "Color changed", Toast.LENGTH_SHORT).show()
                            },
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
                                        cloneShader = if (tools.cloneMode == CloneMode.DRAWING) activeCloneShader else null,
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
            if (showColorPickerDialog) {
                SimpleColorPickerDialog(
                    initialColor = Color(settings.colorArgb),
                    onColorSelected = { pickedColor ->
                        settings.setColor(pickedColor.toArgb())
                        prefs.edit {
                            putInt(
                                "brush_color",
                                pickedColor.toArgb(),
                            )
                        }
                    },
                    onDismiss = { showColorPickerDialog = false },
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(text = stringResource(R.string.draw_clear_title)) },
            text = { Text(text = stringResource(R.string.draw_clear_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        history.clear()
                        viewport.resetForClear()
                        // Close dialog
                        showClearDialog = false
                    },
                ) {
                    Text(stringResource(R.string.draw_clear_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}
