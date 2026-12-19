package io.github.xororz.localdream.ui.screens.inpaint

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.xororz.localdream.ui.screens.PathData
import io.github.xororz.localdream.ui.screens.ToolMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

const val INPAINT_DEFAULT_BRUSH_COLOR: Int = 0xFFFFFFFF.toInt()
const val INPAINT_DEFAULT_BRUSH_SIZE_DP: Float = 30f

/** Brush palette order presented by the color picker: white, red, green, blue, yellow, cyan, magenta, black. */
val INPAINT_BRUSH_COLOR_OPTIONS: List<Int> = listOf(
    0xFFFFFFFF.toInt(),
    0xFFFF0000.toInt(),
    0xFF00FF00.toInt(),
    0xFF0000FF.toInt(),
    0xFFFFFF00.toInt(),
    0xFF00FFFF.toInt(),
    0xFFFF00FF.toInt(),
    0xFF000000.toInt(),
)

/** Immutable mask history and inversion flags handed to the background export encoder. */
@Immutable
data class InpaintExportSnapshot(
    val paths: List<PathData>,
    val maskInverted: Boolean,
)

/**
 * Owns the inpaint editor's state transitions: brush settings, stroke
 * gestures, committed/redo history, mask inversion, zoom/pan, dialogs and the
 * export loading/error flow. Android bitmap rendering and PNG encoding are
 * injected through [encodeMask], and export delivery goes through
 * [onExportReady]; a [maskRevision] bump tells the screen to rebuild the
 * committed preview mask.
 */
@Stable
class InpaintEditorStateHolder(
    private val scope: CoroutineScope,
    private val encodeMask: suspend (InpaintExportSnapshot) -> String,
    private val onExportReady: (String, InpaintExportSnapshot) -> Unit,
    private val errorMessageFor: (Throwable) -> String,
    val imageWidth: Int,
    val imageHeight: Int,
    private val screenDensity: Float = 1f,
    initialBrushColor: Int = INPAINT_DEFAULT_BRUSH_COLOR,
    initialToolMode: ToolMode = ToolMode.BRUSH,
    existingPathHistory: List<PathData>? = null,
    initialMaskInverted: Boolean = false,
) {
    var brushColor by mutableIntStateOf(initialBrushColor)
        private set
    var currentToolMode by mutableStateOf(initialToolMode)
        private set
    var brushSizeDp by mutableFloatStateOf(INPAINT_DEFAULT_BRUSH_SIZE_DP)
        private set
    var showColorPicker by mutableStateOf(false)
        private set
    var showClearMaskConfirm by mutableStateOf(false)
        private set

    private val _pathHistory = mutableStateListOf<PathData>()
    val pathHistory: List<PathData> get() = _pathHistory
    private val redoStack = mutableStateListOf<PathData>()
    private val _currentPathPoints = mutableStateListOf<Offset>()
    val currentPathPoints: List<Offset> get() = _currentPathPoints

    var isDrawing by mutableStateOf(false)
        private set
    var liveStrokeTick by mutableIntStateOf(0)
        private set

    // When true the effective mask is the complement of the painted strokes.
    // Preview, export and the state handed back to the run screen all agree.
    var maskInverted by mutableStateOf(initialMaskInverted)
        private set

    /** Bumped whenever the committed mask needs to be re-rendered from [pathHistory]. */
    var maskRevision by mutableIntStateOf(0)
        private set

    var scale by mutableFloatStateOf(1f)
        private set
    var offsetX by mutableFloatStateOf(0f)
        private set
    var offsetY by mutableFloatStateOf(0f)
        private set
    var imageRect by mutableStateOf<Rect?>(null)
        private set

    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    init {
        existingPathHistory?.let { _pathHistory.addAll(recolorBrushPaths(it, initialBrushColor)) }
    }

    val canUndo: Boolean get() = _pathHistory.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()
    val canClear: Boolean get() = _pathHistory.isNotEmpty() || maskInverted
    val isViewTransformed: Boolean get() = scale != 1f || offsetX != 0f || offsetY != 0f
    val undoEnabled: Boolean get() = canUndo && !isLoading
    val redoEnabled: Boolean get() = canRedo && !isLoading
    val clearEnabled: Boolean get() = canClear && !isLoading
    val invertEnabled: Boolean get() = !isLoading
    val resetViewEnabled: Boolean get() = isViewTransformed && !isLoading
    val confirmEnabled: Boolean get() = !isLoading

    fun onContainerMeasured(containerWidth: Float, containerHeight: Float) {
        val newRect = computeFittedImageRect(
            containerWidth = containerWidth,
            containerHeight = containerHeight,
            imageWidth = imageWidth,
            imageHeight = imageHeight,
        )
        if (newRect != imageRect) {
            imageRect = newRect
        }
    }

    private fun mapToImageCoordinate(canvasPoint: Offset): Offset? = mapCanvasToImagePoint(
        canvasPoint = canvasPoint,
        imageRect = imageRect,
        touchTolerancePx = INPAINT_TOUCH_TOLERANCE_DP * screenDensity,
        imageWidth = imageWidth,
        imageHeight = imageHeight,
    )

    private fun canvasToImagePoint(canvasPoint: Offset, pivotX: Float, pivotY: Float): Offset? {
        val contentPoint = canvasToContentPoint(
            canvasPoint = canvasPoint,
            scale = scale,
            offsetX = offsetX,
            offsetY = offsetY,
            pivotX = pivotX,
            pivotY = pivotY,
        )
        return mapToImageCoordinate(contentPoint)
    }

    /** Starts a stroke at [canvasPoint]; returns false when the touch misses the image. */
    fun startStrokeAt(canvasPoint: Offset, pivotX: Float, pivotY: Float): Boolean {
        val imagePoint = canvasToImagePoint(canvasPoint, pivotX, pivotY) ?: return false
        isDrawing = true
        _currentPathPoints.clear()
        _currentPathPoints.add(imagePoint)
        return true
    }

    /** Appends a live-stroke sample while drawing; returns false when ignored. */
    fun extendStrokeTo(canvasPoint: Offset, pivotX: Float, pivotY: Float): Boolean {
        if (!isDrawing) return false
        val imagePoint = canvasToImagePoint(canvasPoint, pivotX, pivotY) ?: return false
        _currentPathPoints.add(imagePoint)
        liveStrokeTick++
        return true
    }

    /** Applies a two-pointer zoom/pan update to the current view transform. */
    fun applyZoomPan(
        prevPointers: List<Offset>,
        currentPointers: List<Offset>,
        containerWidth: Float,
        containerHeight: Float,
    ) {
        val update = computeZoomPanUpdate(
            prevPointers = prevPointers,
            currentPointers = currentPointers,
            scale = scale,
            offsetX = offsetX,
            offsetY = offsetY,
            containerWidth = containerWidth,
            containerHeight = containerHeight,
        )
        scale = update.scale
        offsetX = update.offsetX
        offsetY = update.offsetY
    }

    /** A second finger landed: drop the in-progress stroke without adding it to history. */
    fun abandonStrokeForMultiTouch() {
        isDrawing = false
        _currentPathPoints.clear()
    }

    /** Ends the active stroke and commits it to history with the current brush settings. */
    fun finishStroke() {
        isDrawing = false
        if (_currentPathPoints.isEmpty()) return
        val imgPxSize = brushSizeToImagePixels(
            brushSizeDp = brushSizeDp,
            screenDensity = screenDensity,
            imageRect = imageRect,
            originalWidth = imageWidth,
        ) / scale
        addInpaintPath(
            paths = _pathHistory,
            redoStack = redoStack,
            path = PathData(
                points = _currentPathPoints.toList(),
                size = imgPxSize,
                mode = currentToolMode,
                color = brushColor,
            ),
        )
        _currentPathPoints.clear()
        liveStrokeTick++
        maskRevision++
    }

    /** Ends a gesture that never produced a drawable stroke. */
    fun cancelStroke() {
        isDrawing = false
        _currentPathPoints.clear()
        liveStrokeTick++
    }

    fun selectToolMode(mode: ToolMode) {
        currentToolMode = mode
    }

    fun updateBrushSizeDp(sizeDp: Float) {
        brushSizeDp = sizeDp
    }

    fun requestColorPicker() {
        showColorPicker = true
    }

    fun dismissColorPicker() {
        showColorPicker = false
    }

    /** Picks a brush color, closes the picker and recolors committed brush strokes. */
    fun selectColor(color: Int) {
        brushColor = color
        showColorPicker = false
        val updatedPaths = recolorBrushPaths(_pathHistory, color)
        var anyChanged = false
        for (index in updatedPaths.indices) {
            if (updatedPaths[index] !== _pathHistory[index]) {
                _pathHistory[index] = updatedPaths[index]
                anyChanged = true
            }
        }
        if (anyChanged) {
            maskRevision++
        }
    }

    fun undo(): Boolean {
        if (undoInpaintPath(_pathHistory, redoStack) == null) return false
        maskRevision++
        return true
    }

    fun redo(): Boolean {
        if (redoInpaintPath(_pathHistory, redoStack) == null) return false
        maskRevision++
        return true
    }

    fun requestClearMask() {
        showClearMaskConfirm = true
    }

    fun dismissClearMask() {
        showClearMaskConfirm = false
    }

    fun confirmClearMask() {
        showClearMaskConfirm = false
        clearMask()
    }

    /** Clears history, any live stroke and the inversion flag. */
    fun clearMask() {
        _pathHistory.clear()
        redoStack.clear()
        _currentPathPoints.clear()
        isDrawing = false
        maskInverted = false
        liveStrokeTick++
        maskRevision++
    }

    fun toggleInvert() {
        maskInverted = !maskInverted
        maskRevision++
    }

    fun resetView() {
        scale = 1f
        offsetX = 0f
        offsetY = 0f
    }

    /**
     * Captures an immutable snapshot and exports it through [encodeMask]. The
     * confirm action is ignored while an export is already running; failures
     * surface through [errorMessage] and always end the loading state.
     */
    fun submitExport() {
        if (isLoading) return
        isLoading = true
        errorMessage = null
        val snapshot = InpaintExportSnapshot(
            paths = _pathHistory.toList(),
            maskInverted = maskInverted,
        )
        scope.launch {
            try {
                val base64String = encodeMask(snapshot)
                onExportReady(base64String, snapshot)
            } catch (e: Exception) {
                errorMessage = errorMessageFor(e)
                e.printStackTrace()
            } finally {
                isLoading = false
            }
        }
    }

    fun dismissError() {
        errorMessage = null
    }
}
