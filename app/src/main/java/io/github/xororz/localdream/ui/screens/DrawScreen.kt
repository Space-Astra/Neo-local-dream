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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import io.github.xororz.localdream.ui.screens.draw.BrushDefaults
import io.github.xororz.localdream.ui.screens.draw.BrushSettingsStateHolder
import io.github.xororz.localdream.ui.screens.draw.DrawActiveStrokeStateHolder
import io.github.xororz.localdream.ui.screens.draw.DrawHistoryStateHolder
import io.github.xororz.localdream.ui.screens.draw.DrawRemainingBottomBar
import io.github.xororz.localdream.ui.screens.draw.DrawRemainingCanvasSection
import io.github.xororz.localdream.ui.screens.draw.DrawRemainingClearDialog
import io.github.xororz.localdream.ui.screens.draw.DrawRemainingExportExecutor
import io.github.xororz.localdream.ui.screens.draw.DrawRemainingStateHolder
import io.github.xororz.localdream.ui.screens.draw.DrawRemainingTopBar
import io.github.xororz.localdream.ui.screens.draw.DrawToolModeStateHolder
import io.github.xororz.localdream.ui.screens.draw.DrawViewportStateHolder
import io.github.xororz.localdream.ui.screens.draw.drawStrokePaths
import io.github.xororz.localdream.ui.screens.draw.renderDrawingLayer as renderDrawingLayerImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
    val remaining = remember { DrawRemainingStateHolder() }
    val exportExecutor = remember(scope) { DrawRemainingExportExecutor(scope) }
    var activeCloneShader by remember { mutableStateOf<BitmapShader?>(null) }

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
        if (!remaining.isSaving) onNavigateBack()
    }

    Scaffold(
        topBar = {
            DrawRemainingTopBar(
                originalBitmap = originalBitmap,
                viewport = viewport,
                history = history,
                remaining = remaining,
                exportExecutor = exportExecutor,
                onNavigateBack = onNavigateBack,
                onDrawingSaved = onDrawingSaved,
                onSaveError = { error ->
                    Toast.makeText(context, "Failed to save drawing: ${error.message}", Toast.LENGTH_LONG).show()
                },
            )
        },
        bottomBar = {
            DrawRemainingBottomBar(
                settings = settings,
                tools = tools,
                history = history,
                viewport = viewport,
                originalBitmap = originalBitmap,
                isSaving = remaining.isSaving,
                onColorClick = remaining::requestColorPicker,
                onClearAllClick = remaining::requestClearDialog,
                onCloneShaderChanged = { activeCloneShader = it },
            )
        },
    ) { paddingValues ->
        DrawRemainingCanvasSection(
            paddingValues = paddingValues,
            originalBitmap = originalBitmap,
            originalImageBitmap = originalImageBitmap,
            committedBitmap = committedBitmap,
            committedImageBitmap = committedImageBitmap,
            previewCanvas = previewCanvas,
            previewImageBitmap = previewImageBitmap,
            committedCopyPaint = committedCopyPaint,
            settings = settings,
            tools = tools,
            history = history,
            viewport = viewport,
            activeStroke = activeStroke,
            activeCloneShader = { activeCloneShader },
            isSaving = remaining.isSaving,
            showColorPickerDialog = remaining.showColorPickerDialog,
            onColorSelected = { argb ->
                settings.setColor(argb)
                prefs.edit {
                    putInt(
                        "brush_color",
                        argb,
                    )
                }
            },
            onColorPickerDismiss = remaining::dismissColorPicker,
            onPickerFinished = {
                Toast.makeText(context, "Color changed", Toast.LENGTH_SHORT).show()
            },
        )
    }

    DrawRemainingClearDialog(
        visible = remaining.showClearDialog,
        onConfirm = {
            remaining.confirmClear(
                clearHistory = history::clear,
                resetViewport = viewport::resetForClear,
            )
        },
        onDismiss = remaining::dismissClearDialog,
    )
}
