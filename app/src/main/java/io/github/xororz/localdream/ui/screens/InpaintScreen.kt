package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.core.graphics.createBitmap
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.inpaint.BrushColorPickerDialog
import io.github.xororz.localdream.ui.screens.inpaint.INPAINT_TOUCH_TOLERANCE_DP
import io.github.xororz.localdream.ui.screens.inpaint.InpaintClearMaskDialog
import io.github.xororz.localdream.ui.screens.inpaint.InpaintControlsPanel
import io.github.xororz.localdream.ui.screens.inpaint.InpaintErrorOverlay
import io.github.xororz.localdream.ui.screens.inpaint.InpaintLoadingOverlay
import io.github.xororz.localdream.ui.screens.inpaint.InpaintTopBar
import io.github.xororz.localdream.ui.screens.inpaint.InpaintTransformedPreview
import io.github.xororz.localdream.ui.screens.inpaint.addInpaintPath
import io.github.xororz.localdream.ui.screens.inpaint.brushSizeToImagePixels
import io.github.xororz.localdream.ui.screens.inpaint.canvasToContentPoint
import io.github.xororz.localdream.ui.screens.inpaint.computeFittedImageRect
import io.github.xororz.localdream.ui.screens.inpaint.computeZoomPanUpdate
import io.github.xororz.localdream.ui.screens.inpaint.invertMaskAlphaInPlace
import io.github.xororz.localdream.ui.screens.inpaint.mapCanvasToImagePoint
import io.github.xororz.localdream.ui.screens.inpaint.recolorBrushPaths
import io.github.xororz.localdream.ui.screens.inpaint.redoInpaintPath
import io.github.xororz.localdream.ui.screens.inpaint.toolModeFromName
import io.github.xororz.localdream.ui.screens.inpaint.undoInpaintPath
import java.io.ByteArrayOutputStream
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class ToolMode {
    BRUSH,
    ERASER,
}

data class PathData(val points: List<Offset>, val size: Float, val mode: ToolMode, val color: Int = Color.WHITE)

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun InpaintScreen(
    originalBitmap: Bitmap,
    existingMaskBitmap: Bitmap? = null,
    existingPathHistory: List<PathData>? = null,
    existingMaskInverted: Boolean = false,
    onInpaintComplete: (String, Bitmap, Bitmap, List<PathData>, Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current

    val msgErrorWithDetail = stringResource(R.string.error_with_detail)
    val msgUnknownError = stringResource(R.string.unknown_error)

    val sharedPrefs =
        remember { context.getSharedPreferences("inpaint_prefs", Context.MODE_PRIVATE) }
    val defaultColor = Color.WHITE
    val savedColor = remember { sharedPrefs.getInt("brush_color", defaultColor) }
    val savedToolModeName = remember { sharedPrefs.getString("tool_mode", ToolMode.BRUSH.name) }

    var brushColor by remember { mutableIntStateOf(savedColor) }
    var showColorPicker by remember { mutableStateOf(false) }
    var currentToolMode by remember { mutableStateOf(toolModeFromName(savedToolModeName)) }

    LaunchedEffect(currentToolMode) {
        sharedPrefs.edit { putString("tool_mode", currentToolMode.name) }
    }

    val colorOptions = remember {
        listOf(
            Color.WHITE,
            Color.RED,
            Color.GREEN,
            Color.BLUE,
            Color.YELLOW,
            Color.CYAN,
            Color.MAGENTA,
            Color.BLACK,
        )
    }

    val maskBitmap = remember {
        if (existingMaskBitmap != null) {
            existingMaskBitmap.copy(existingMaskBitmap.config ?: Bitmap.Config.ARGB_8888, true)
        } else {
            createBitmap(originalBitmap.width, originalBitmap.height).apply {
                val canvas = Canvas(this)
                canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            }
        }
    }

    val originalImageBitmap = remember(originalBitmap) { originalBitmap.asImageBitmap() }

    val committedBuffers = remember(originalBitmap.width, originalBitmap.height) {
        Array(2) {
            createBitmap(originalBitmap.width, originalBitmap.height).apply {
                Canvas(this).drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            }
        }
    }
    var activeBufferIndex by remember { mutableIntStateOf(0) }
    var committedMaskImage by remember { mutableStateOf(committedBuffers[0].asImageBitmap()) }

    val androidPath = remember { Path() }
    var brushSizeDpValue by remember { mutableFloatStateOf(30f) }
    var isDrawing by remember { mutableStateOf(false) }
    val currentPathPoints = remember { mutableStateListOf<Offset>() }
    var liveStrokeTick by remember { mutableIntStateOf(0) }

    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    val pathHistory = remember {
        mutableStateListOf<PathData>().apply {
            existingPathHistory?.let { addAll(it) }
        }
    }
    val redoStack = remember { mutableStateListOf<PathData>() }
    // When true the effective mask is the complement of the painted strokes.
    // Preview, export and the state handed back to the run screen all agree.
    var maskInverted by remember { mutableStateOf(existingMaskInverted) }
    var showClearMaskConfirm by remember { mutableStateOf(false) }

    val brushPaint = remember {
        Paint().apply {
            color = brushColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
        }
    }

    val eraserPaint = remember {
        Paint().apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        }
    }

    val finalPaint = remember {
        Paint().apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
            isAntiAlias = true
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
        }
    }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var imageRect by remember { mutableStateOf<Rect?>(null) }

    var displayUpdateTrigger by remember { mutableIntStateOf(0) }

    fun updateAllBrushPaths(newColor: Int) {
        val updatedPaths = recolorBrushPaths(pathHistory, newColor)
        for (index in updatedPaths.indices) {
            if (updatedPaths[index] !== pathHistory[index]) {
                pathHistory[index] = updatedPaths[index]
            }
        }
    }

    LaunchedEffect(brushColor) {
        brushPaint.color = brushColor
        updateAllBrushPaths(brushColor)
        sharedPrefs.edit { putInt("brush_color", brushColor) }
        displayUpdateTrigger++
    }

    fun mapToImageCoordinate(canvasPoint: Offset): Offset? = mapCanvasToImagePoint(
        canvasPoint = canvasPoint,
        imageRect = imageRect,
        touchTolerancePx = INPAINT_TOUCH_TOLERANCE_DP * density.density,
        imageWidth = originalBitmap.width,
        imageHeight = originalBitmap.height,
    )

    fun rebuildCommittedMask() {
        val nextIndex = 1 - activeBufferIndex
        val target = committedBuffers[nextIndex]
        val canvas = Canvas(target)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        pathHistory.forEach { pathData ->
            if (pathData.points.size > 1) {
                val paint = when (pathData.mode) {
                    ToolMode.BRUSH -> brushPaint.apply { color = pathData.color }
                    ToolMode.ERASER -> eraserPaint
                }

                paint.strokeWidth = pathData.size

                androidPath.reset()
                androidPath.moveTo(pathData.points[0].x, pathData.points[0].y)
                for (i in 1 until pathData.points.size) {
                    androidPath.lineTo(pathData.points[i].x, pathData.points[i].y)
                }
                canvas.drawPath(androidPath, paint)
            }
        }

        if (maskInverted) {
            invertMaskAlphaInPlace(target)
        }
        activeBufferIndex = nextIndex
        committedMaskImage = target.asImageBitmap()
    }

    fun processMask() {
        coroutineScope.launch {
            isLoading = true
            errorMessage = null
            try {
                val historySnapshot = pathHistory.toList()
                val base64String = withContext(Dispatchers.Default) {
                    val exportPath = Path()
                    val exportBrush = Paint(finalPaint)
                    val exportEraser = Paint(eraserPaint)
                    val finalMaskCanvas = Canvas(maskBitmap)
                    finalMaskCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

                    for (pathData in historySnapshot) {
                        if (pathData.points.isEmpty()) continue

                        val paint = when (pathData.mode) {
                            ToolMode.BRUSH -> exportBrush
                            ToolMode.ERASER -> exportEraser
                        }

                        paint.strokeWidth = pathData.size

                        exportPath.reset()
                        exportPath.moveTo(pathData.points[0].x, pathData.points[0].y)
                        for (i in 1 until pathData.points.size) {
                            exportPath.lineTo(pathData.points[i].x, pathData.points[i].y)
                        }
                        finalMaskCanvas.drawPath(exportPath, paint)
                    }
                    if (maskInverted) {
                        invertMaskAlphaInPlace(maskBitmap)
                    }

                    val byteArrayOutputStream = ByteArrayOutputStream()
                    maskBitmap.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream)
                    val byteArray = byteArrayOutputStream.toByteArray()
                    Base64.getEncoder().encodeToString(byteArray)
                }
                onInpaintComplete(
                    base64String,
                    originalBitmap,
                    maskBitmap,
                    historySnapshot,
                    maskInverted,
                )
            } catch (e: Exception) {
                errorMessage = msgErrorWithDetail.format(e.message ?: msgUnknownError)
                e.printStackTrace()
            } finally {
                isLoading = false
            }
        }
    }

    fun undoLastPath() {
        if (undoInpaintPath(pathHistory, redoStack) != null) {
            rebuildCommittedMask()
        }
    }

    fun redoLastPath() {
        if (redoInpaintPath(pathHistory, redoStack) != null) {
            rebuildCommittedMask()
        }
    }

    fun clearMask() {
        pathHistory.clear()
        redoStack.clear()
        currentPathPoints.clear()
        isDrawing = false
        maskInverted = false
        liveStrokeTick++
    }

    BackHandler { onCancel() }

    LaunchedEffect(
        pathHistory.size,
        displayUpdateTrigger,
        maskInverted,
    ) {
        rebuildCommittedMask()
    }

    if (showClearMaskConfirm) {
        InpaintClearMaskDialog(
            onDismiss = { showClearMaskConfirm = false },
            onConfirm = {
                showClearMaskConfirm = false
                clearMask()
            },
        )
    }

    if (showColorPicker) {
        BrushColorPickerDialog(
            colorOptions = colorOptions,
            selectedColor = brushColor,
            onSelectColor = { selected ->
                brushColor = selected
                showColorPicker = false
            },
            onDismiss = { showColorPicker = false },
        )
    }

    Scaffold(
        topBar = {
            InpaintTopBar(
                confirmEnabled = !isLoading,
                onBack = onCancel,
                onConfirm = { if (!isLoading) processMask() },
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clipToBounds()
                        .onGloballyPositioned { coordinates ->
                            val size = coordinates.size
                            val newRect = computeFittedImageRect(
                                containerWidth = size.width.toFloat(),
                                containerHeight = size.height.toFloat(),
                                imageWidth = originalBitmap.width,
                                imageHeight = originalBitmap.height,
                            )
                            if (newRect != imageRect) {
                                imageRect = newRect
                            }
                        }
                        .pointerInput(Unit) {
                            val containerWidth = size.width.toFloat()
                            val containerHeight = size.height.toFloat()

                            awaitEachGesture {
                                val firstDown = awaitFirstDown(requireUnconsumed = false)
                                var isMultiTouch = false
                                var drawStarted = false

                                fun touchToContent(pos: Offset): Offset = canvasToContentPoint(
                                    canvasPoint = pos,
                                    scale = scale,
                                    offsetX = offsetX,
                                    offsetY = offsetY,
                                    pivotX = containerWidth / 2f,
                                    pivotY = containerHeight / 2f,
                                )

                                val contentPos = touchToContent(firstDown.position)
                                val firstImgPt = mapToImageCoordinate(contentPos)
                                if (firstImgPt != null) {
                                    drawStarted = true
                                    isDrawing = true
                                    currentPathPoints.clear()
                                    currentPathPoints.add(firstImgPt)
                                }

                                var prevPointers: List<Offset> = listOf(firstDown.position)

                                while (true) {
                                    val event = awaitPointerEvent()
                                    val activeChanges = event.changes.filter { it.pressed }

                                    if (activeChanges.isEmpty()) {
                                        if (drawStarted && !isMultiTouch) {
                                            isDrawing = false
                                            if (currentPathPoints.isNotEmpty()) {
                                                val imgPxSize = brushSizeToImagePixels(
                                                    brushSizeDp = brushSizeDpValue,
                                                    screenDensity = density.density,
                                                    imageRect = imageRect,
                                                    originalWidth = originalBitmap.width,
                                                ) / scale
                                                addInpaintPath(
                                                    paths = pathHistory,
                                                    redoStack = redoStack,
                                                    path = PathData(
                                                        points = currentPathPoints.toList(),
                                                        size = imgPxSize,
                                                        mode = currentToolMode,
                                                        color = brushColor,
                                                    ),
                                                )
                                                currentPathPoints.clear()
                                                liveStrokeTick++
                                            }
                                        } else {
                                            isDrawing = false
                                            currentPathPoints.clear()
                                            liveStrokeTick++
                                        }
                                        break
                                    }

                                    if (activeChanges.size >= 2) {
                                        val positions = activeChanges.map { it.position }
                                        if (!isMultiTouch) {
                                            isMultiTouch = true
                                            isDrawing = false
                                            currentPathPoints.clear()
                                            drawStarted = false
                                            prevPointers = positions
                                        }

                                        val update = computeZoomPanUpdate(
                                            prevPointers = prevPointers,
                                            currentPointers = positions,
                                            scale = scale,
                                            offsetX = offsetX,
                                            offsetY = offsetY,
                                            containerWidth = containerWidth,
                                            containerHeight = containerHeight,
                                        )
                                        scale = update.scale
                                        offsetX = update.offsetX
                                        offsetY = update.offsetY

                                        prevPointers = positions
                                        activeChanges.forEach { it.consume() }
                                    } else if (!isMultiTouch && drawStarted) {
                                        val change = activeChanges.first()
                                        val cPos = touchToContent(change.position)
                                        val imgPt = mapToImageCoordinate(cPos)
                                        if (imgPt != null) {
                                            currentPathPoints.add(imgPt)
                                            liveStrokeTick++
                                        }
                                        change.consume()
                                        prevPointers = listOf(change.position)
                                    }
                                }
                            }
                        },
                ) {
                    InpaintTransformedPreview(
                        originalImageBitmap = originalImageBitmap,
                        committedMaskImage = committedMaskImage,
                        imageWidth = originalBitmap.width,
                        imageHeight = originalBitmap.height,
                        imageRect = imageRect,
                        zoomScale = scale,
                        offsetX = offsetX,
                        offsetY = offsetY,
                        redrawTick = liveStrokeTick,
                        isDrawing = isDrawing,
                        currentPathPoints = currentPathPoints,
                        brushSizeDp = brushSizeDpValue,
                        toolMode = currentToolMode,
                        brushColor = brushColor,
                    )
                }

                InpaintControlsPanel(
                    toolMode = currentToolMode,
                    brushSizeDp = brushSizeDpValue,
                    brushColor = brushColor,
                    undoEnabled = pathHistory.isNotEmpty() && !isLoading,
                    redoEnabled = redoStack.isNotEmpty() && !isLoading,
                    clearEnabled = (pathHistory.isNotEmpty() || maskInverted) && !isLoading,
                    invertEnabled = !isLoading,
                    resetViewEnabled = (scale != 1f || offsetX != 0f || offsetY != 0f) && !isLoading,
                    onToolModeSelect = { currentToolMode = it },
                    onBrushSizeChange = { brushSizeDpValue = it },
                    onColorSwatchClick = { showColorPicker = true },
                    onUndo = { undoLastPath() },
                    onRedo = { redoLastPath() },
                    onClearRequest = { showClearMaskConfirm = true },
                    onToggleInvert = { maskInverted = !maskInverted },
                    onResetView = {
                        scale = 1f
                        offsetX = 0f
                        offsetY = 0f
                    },
                )
            }

            InpaintLoadingOverlay(visible = isLoading)

            errorMessage?.let { message ->
                InpaintErrorOverlay(
                    message = message,
                    onDismiss = { errorMessage = null },
                )
            }
        }
    }
}
