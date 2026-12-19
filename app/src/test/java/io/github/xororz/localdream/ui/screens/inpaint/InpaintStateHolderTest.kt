package io.github.xororz.localdream.ui.screens.inpaint

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.xororz.localdream.ui.screens.PathData
import io.github.xororz.localdream.ui.screens.ToolMode
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class InpaintStateHolderTest {
    private val white = 0xFFFFFFFF.toInt()
    private val red = 0xFFFF0000.toInt()
    private val blue = 0xFF0000FF.toInt()

    private fun stroke(
        mode: ToolMode = ToolMode.BRUSH,
        color: Int = white,
        x: Float = 10f,
        size: Float = 8f,
    ) = PathData(
        points = listOf(Offset(x, 10f), Offset(x + 10f, 20f)),
        size = size,
        mode = mode,
        color = color,
    )

    private fun assertOffsets(expected: List<Pair<Float, Float>>, actual: List<Offset>) {
        assertEquals(expected.size, actual.size)
        expected.indices.forEach { index ->
            assertEquals(expected[index].first, actual[index].x, 0.001f)
            assertEquals(expected[index].second, actual[index].y, 0.001f)
        }
    }

    private fun createHolder(
        existingPathHistory: List<PathData>? = null,
        initialBrushColor: Int = white,
        initialToolMode: ToolMode = ToolMode.BRUSH,
        initialMaskInverted: Boolean = false,
        screenDensity: Float = 1f,
        scope: CoroutineScope = CoroutineScope(Dispatchers.Unconfined),
        encodeMask: suspend (InpaintExportSnapshot) -> String = { "encoded-mask" },
        onExportReady: (String, InpaintExportSnapshot) -> Unit = { _, _ -> },
        errorMessageFor: (Throwable) -> String = { "failed: ${it.message ?: "unknown"}" },
    ) = InpaintEditorStateHolder(
        scope = scope,
        encodeMask = encodeMask,
        onExportReady = onExportReady,
        errorMessageFor = errorMessageFor,
        imageWidth = 100,
        imageHeight = 100,
        screenDensity = screenDensity,
        initialBrushColor = initialBrushColor,
        initialToolMode = initialToolMode,
        existingPathHistory = existingPathHistory,
        initialMaskInverted = initialMaskInverted,
    )

    @Test
    fun initialState_defaultsAreEmptyIdleAndReady() {
        val holder = createHolder()

        assertEquals(white, holder.brushColor)
        assertEquals(ToolMode.BRUSH, holder.currentToolMode)
        assertEquals(30f, holder.brushSizeDp, 0.001f)
        assertEquals(30f, INPAINT_DEFAULT_BRUSH_SIZE_DP, 0.001f)
        assertTrue(holder.pathHistory.isEmpty())
        assertTrue(holder.currentPathPoints.isEmpty())
        assertNull(holder.imageRect)
        assertFalse(holder.isDrawing)
        assertFalse(holder.maskInverted)
        assertEquals(0, holder.maskRevision)
        assertEquals(0, holder.liveStrokeTick)
        assertEquals(1f, holder.scale, 0.001f)
        assertEquals(0f, holder.offsetX, 0.001f)
        assertEquals(0f, holder.offsetY, 0.001f)
        assertFalse(holder.showColorPicker)
        assertFalse(holder.showClearMaskConfirm)
        assertFalse(holder.isLoading)
        assertNull(holder.errorMessage)
        assertFalse(holder.canUndo)
        assertFalse(holder.canRedo)
        assertFalse(holder.canClear)
        assertFalse(holder.undoEnabled)
        assertFalse(holder.redoEnabled)
        assertFalse(holder.clearEnabled)
        assertTrue(holder.invertEnabled)
        assertFalse(holder.resetViewEnabled)
        assertTrue(holder.confirmEnabled)
    }

    @Test
    fun initialState_restoresSavedSettingsAndRecolorsExistingBrushes() {
        val existingBrush = stroke(ToolMode.BRUSH, red, x = 10f, size = 12f)
        val existingEraser = stroke(ToolMode.ERASER, red, x = 30f, size = 6f)
        val holder = createHolder(
            existingPathHistory = listOf(existingBrush, existingEraser),
            initialBrushColor = blue,
            initialToolMode = ToolMode.ERASER,
            initialMaskInverted = true,
        )

        assertEquals(blue, holder.brushColor)
        assertEquals(ToolMode.ERASER, holder.currentToolMode)
        assertEquals(2, holder.pathHistory.size)
        val restoredBrush = holder.pathHistory[0]
        assertEquals(blue, restoredBrush.color)
        assertEquals(existingBrush.points, restoredBrush.points)
        assertEquals(12f, restoredBrush.size, 0.001f)
        assertEquals(ToolMode.BRUSH, restoredBrush.mode)
        assertSame(existingEraser, holder.pathHistory[1])
        assertEquals(red, holder.pathHistory[1].color)
        assertTrue(holder.maskInverted)
        assertTrue(holder.undoEnabled)
        assertFalse(holder.redoEnabled)
        assertTrue(holder.clearEnabled)
        assertEquals(0, holder.maskRevision)
    }

    @Test
    fun toolModeAndBrushSize_updatesAreKeptInHolder() {
        val holder = createHolder()

        holder.selectToolMode(ToolMode.ERASER)
        assertEquals(ToolMode.ERASER, holder.currentToolMode)
        holder.updateBrushSizeDp(12.5f)
        assertEquals(12.5f, holder.brushSizeDp, 0.001f)
        holder.selectToolMode(ToolMode.BRUSH)
        assertEquals(ToolMode.BRUSH, holder.currentToolMode)
        assertEquals(0, holder.maskRevision)
    }

    @Test
    fun colorPicker_selectColorRecolorsBrushStrokesAndBumpsRevision() {
        val brush = stroke(ToolMode.BRUSH, white, x = 10f)
        val eraser = stroke(ToolMode.ERASER, white, x = 30f)
        val holder = createHolder(existingPathHistory = listOf(brush, eraser))

        holder.requestColorPicker()
        assertTrue(holder.showColorPicker)
        holder.dismissColorPicker()
        assertFalse(holder.showColorPicker)
        assertEquals(white, holder.brushColor)
        assertEquals(0, holder.maskRevision)

        holder.requestColorPicker()
        holder.selectColor(red)

        assertEquals(red, holder.brushColor)
        assertFalse(holder.showColorPicker)
        assertEquals(red, holder.pathHistory[0].color)
        assertEquals(brush.points, holder.pathHistory[0].points)
        assertSame(eraser, holder.pathHistory[1])
        assertEquals(white, holder.pathHistory[1].color)
        assertEquals(1, holder.maskRevision)

        // Selecting a color with only eraser strokes keeps the committed mask unchanged.
        val eraserOnly = createHolder(existingPathHistory = listOf(eraser))
        eraserOnly.selectColor(blue)
        assertEquals(blue, eraserOnly.brushColor)
        assertEquals(0, eraserOnly.maskRevision)
        assertSame(eraser, eraserOnly.pathHistory[0])
    }

    @Test
    fun strokeLifecycle_mapsCanvasPointsAndStoresScaledBrushPath() {
        val holder = createHolder(screenDensity = 2f)
        holder.onContainerMeasured(400f, 400f)
        assertEquals(Rect(0f, 0f, 400f, 400f), holder.imageRect)
        holder.updateBrushSizeDp(10f)

        // Pinch from a 200px spread to 400px around the container center -> 2x zoom.
        holder.applyZoomPan(
            prevPointers = listOf(Offset(100f, 200f), Offset(300f, 200f)),
            currentPointers = listOf(Offset(0f, 200f), Offset(400f, 200f)),
            containerWidth = 400f,
            containerHeight = 400f,
        )
        assertEquals(2f, holder.scale, 0.001f)
        assertEquals(0f, holder.offsetX, 0.001f)
        assertEquals(0f, holder.offsetY, 0.001f)
        assertTrue(holder.resetViewEnabled)
        assertEquals(0, holder.liveStrokeTick)

        // Canvas (40,40) -> content (120,120) -> image (30,30) while zoomed 2x.
        assertTrue(holder.startStrokeAt(Offset(40f, 40f), pivotX = 200f, pivotY = 200f))
        assertTrue(holder.isDrawing)
        assertOffsets(listOf(30f to 30f), holder.currentPathPoints)
        assertEquals(0, holder.liveStrokeTick)

        assertTrue(holder.extendStrokeTo(Offset(80f, 80f), pivotX = 200f, pivotY = 200f))
        assertOffsets(listOf(30f to 30f, 35f to 35f), holder.currentPathPoints)
        assertEquals(1, holder.liveStrokeTick)

        holder.finishStroke()
        assertFalse(holder.isDrawing)
        assertTrue(holder.currentPathPoints.isEmpty())
        assertEquals(2, holder.liveStrokeTick)
        assertEquals(1, holder.maskRevision)
        assertEquals(1, holder.pathHistory.size)
        val path = holder.pathHistory.single()
        assertOffsets(listOf(30f to 30f, 35f to 35f), path.points)
        assertEquals(ToolMode.BRUSH, path.mode)
        assertEquals(white, path.color)
        // brushSizeToImagePixels(10dp, density 2, rect 400px, width 100px) = 5px, divided by zoom 2.
        assertEquals(2.5f, path.size, 0.001f)
    }

    @Test
    fun strokeOutsideImage_isIgnoredAndCancelStrokeOnlyAdvancesTick() {
        val holder = createHolder()
        holder.onContainerMeasured(400f, 400f)

        // Touch tolerance is 5px at density 1: 6px outside the rect is rejected.
        assertFalse(holder.startStrokeAt(Offset(406f, 40f), pivotX = 200f, pivotY = 200f))
        assertFalse(holder.isDrawing)
        assertTrue(holder.currentPathPoints.isEmpty())
        assertFalse(holder.extendStrokeTo(Offset(40f, 40f), pivotX = 200f, pivotY = 200f))
        assertTrue(holder.currentPathPoints.isEmpty())

        // 4px outside the rect is inside the tolerance band and clamps to the edge.
        assertTrue(holder.startStrokeAt(Offset(-4f, 40f), pivotX = 200f, pivotY = 200f))
        assertOffsets(listOf(0f to 10f), holder.currentPathPoints)
        holder.cancelStroke()
        assertFalse(holder.isDrawing)
        assertTrue(holder.currentPathPoints.isEmpty())
        assertEquals(1, holder.liveStrokeTick)
        assertTrue(holder.pathHistory.isEmpty())
        assertEquals(0, holder.maskRevision)
    }

    @Test
    fun multiTouch_abandonsStrokeThenZoomPanAndResetView() {
        val holder = createHolder()
        holder.onContainerMeasured(400f, 400f)
        assertTrue(holder.startStrokeAt(Offset(40f, 40f), pivotX = 200f, pivotY = 200f))
        assertTrue(holder.extendStrokeTo(Offset(60f, 60f), pivotX = 200f, pivotY = 200f))
        assertEquals(1, holder.liveStrokeTick)

        holder.abandonStrokeForMultiTouch()
        assertFalse(holder.isDrawing)
        assertTrue(holder.currentPathPoints.isEmpty())
        assertEquals(1, holder.liveStrokeTick)
        assertTrue(holder.pathHistory.isEmpty())

        holder.applyZoomPan(
            prevPointers = listOf(Offset(150f, 200f), Offset(250f, 200f)),
            currentPointers = listOf(Offset(100f, 200f), Offset(300f, 200f)),
            containerWidth = 400f,
            containerHeight = 400f,
        )
        assertEquals(2f, holder.scale, 0.001f)
        assertEquals(0f, holder.offsetX, 0.001f)
        assertEquals(0f, holder.offsetY, 0.001f)
        assertTrue(holder.resetViewEnabled)

        // Pure pan while zoomed keeps the scale and shifts the offset by the centroid delta.
        holder.applyZoomPan(
            prevPointers = listOf(Offset(100f, 100f), Offset(200f, 100f)),
            currentPointers = listOf(Offset(130f, 140f), Offset(230f, 140f)),
            containerWidth = 400f,
            containerHeight = 400f,
        )
        assertEquals(2f, holder.scale, 0.001f)
        assertEquals(30f, holder.offsetX, 0.001f)
        assertEquals(40f, holder.offsetY, 0.001f)

        holder.resetView()
        assertEquals(1f, holder.scale, 0.001f)
        assertEquals(0f, holder.offsetX, 0.001f)
        assertEquals(0f, holder.offsetY, 0.001f)
        assertFalse(holder.resetViewEnabled)
    }

    @Test
    fun onContainerMeasured_updatesRectOnlyWhenGeometryChanges() {
        val holder = createHolder()
        assertNull(holder.imageRect)

        holder.onContainerMeasured(400f, 400f)
        assertEquals(Rect(0f, 0f, 400f, 400f), holder.imageRect)
        holder.onContainerMeasured(400f, 400f)
        assertEquals(Rect(0f, 0f, 400f, 400f), holder.imageRect)
        holder.onContainerMeasured(800f, 400f)
        assertEquals(Rect(200f, 0f, 600f, 400f), holder.imageRect)
    }

    @Test
    fun undoRedo_movesPathsBetweenStacksAndBumpsRevisionOnlyWhenChanged() {
        val first = stroke(x = 10f)
        val second = stroke(x = 40f)
        val holder = createHolder(existingPathHistory = listOf(first, second))

        assertTrue(holder.undo())
        assertEquals(listOf(first), holder.pathHistory)
        assertTrue(holder.canUndo)
        assertTrue(holder.redoEnabled)
        assertEquals(1, holder.maskRevision)

        assertTrue(holder.undo())
        assertTrue(holder.pathHistory.isEmpty())
        assertFalse(holder.undoEnabled)
        assertTrue(holder.redoEnabled)
        assertEquals(2, holder.maskRevision)

        assertFalse(holder.undo())
        assertEquals(2, holder.maskRevision)

        assertTrue(holder.redo())
        assertEquals(listOf(first), holder.pathHistory)
        assertEquals(3, holder.maskRevision)

        assertTrue(holder.redo())
        assertEquals(listOf(first, second), holder.pathHistory)
        assertFalse(holder.canRedo)
        assertFalse(holder.redoEnabled)
        assertEquals(4, holder.maskRevision)

        assertFalse(holder.redo())
        assertEquals(4, holder.maskRevision)
    }

    @Test
    fun newStrokeAfterUndo_dropsRedoBranch() {
        val holder = createHolder(existingPathHistory = listOf(stroke(x = 10f)))
        holder.onContainerMeasured(400f, 400f)
        assertTrue(holder.undo())
        assertTrue(holder.canRedo)

        assertTrue(holder.startStrokeAt(Offset(40f, 40f), pivotX = 200f, pivotY = 200f))
        assertTrue(holder.extendStrokeTo(Offset(60f, 60f), pivotX = 200f, pivotY = 200f))
        holder.finishStroke()

        assertEquals(1, holder.pathHistory.size)
        assertFalse(holder.canRedo)
        assertEquals(2, holder.maskRevision)
    }

    @Test
    fun toggleInvert_flipsMaskAndClearAvailability() {
        val holder = createHolder()
        assertFalse(holder.canClear)

        holder.toggleInvert()
        assertTrue(holder.maskInverted)
        assertTrue(holder.canClear)
        assertTrue(holder.clearEnabled)
        assertEquals(1, holder.maskRevision)

        holder.toggleInvert()
        assertFalse(holder.maskInverted)
        assertFalse(holder.canClear)
        assertEquals(2, holder.maskRevision)
    }

    @Test
    fun clearMaskDialog_dismissKeepsStateAndConfirmResetsEditor() {
        val holder = createHolder(
            existingPathHistory = listOf(stroke(x = 10f), stroke(x = 40f)),
            initialMaskInverted = true,
        )
        holder.onContainerMeasured(400f, 400f)
        assertTrue(holder.undo())
        assertTrue(holder.startStrokeAt(Offset(40f, 40f), pivotX = 200f, pivotY = 200f))
        assertTrue(holder.isDrawing)
        val revisionBefore = holder.maskRevision
        val tickBefore = holder.liveStrokeTick
        assertEquals(1, revisionBefore)

        holder.requestClearMask()
        assertTrue(holder.showClearMaskConfirm)
        holder.dismissClearMask()
        assertFalse(holder.showClearMaskConfirm)
        assertEquals(1, holder.pathHistory.size)
        assertTrue(holder.canRedo)
        assertTrue(holder.maskInverted)
        assertTrue(holder.isDrawing)
        assertEquals(revisionBefore, holder.maskRevision)

        holder.requestClearMask()
        holder.confirmClearMask()

        assertFalse(holder.showClearMaskConfirm)
        assertTrue(holder.pathHistory.isEmpty())
        assertFalse(holder.canUndo)
        assertFalse(holder.canRedo)
        assertTrue(holder.currentPathPoints.isEmpty())
        assertFalse(holder.isDrawing)
        assertFalse(holder.maskInverted)
        assertEquals(tickBefore + 1, holder.liveStrokeTick)
        assertEquals(revisionBefore + 1, holder.maskRevision)
        assertFalse(holder.clearEnabled)
        assertFalse(holder.undoEnabled)
        assertFalse(holder.redoEnabled)

        // The cleared editor accepts fresh strokes again.
        assertTrue(holder.startStrokeAt(Offset(40f, 40f), pivotX = 200f, pivotY = 200f))
        assertTrue(holder.extendStrokeTo(Offset(60f, 60f), pivotX = 200f, pivotY = 200f))
        holder.finishStroke()
        assertEquals(1, holder.pathHistory.size)
        assertEquals(revisionBefore + 2, holder.maskRevision)
    }

    @Test
    fun submitExport_runsOnceShowsLoadingAndDeliversSnapshot() {
        val gate = CompletableDeferred<Unit>()
        val encodedSnapshots = mutableListOf<InpaintExportSnapshot>()
        val deliveries = mutableListOf<Pair<String, InpaintExportSnapshot>>()
        lateinit var holder: InpaintEditorStateHolder
        var loadingDuringDelivery: Boolean? = null
        holder = createHolder(
            existingPathHistory = listOf(stroke(x = 10f, color = white)),
            initialMaskInverted = true,
            encodeMask = { snapshot ->
                encodedSnapshots.add(snapshot)
                gate.await()
                "base64-mask"
            },
            onExportReady = { encoded, snapshot ->
                deliveries.add(encoded to snapshot)
                loadingDuringDelivery = holder.isLoading
            },
        )
        holder.onContainerMeasured(400f, 400f)
        holder.applyZoomPan(
            prevPointers = listOf(Offset(100f, 200f), Offset(300f, 200f)),
            currentPointers = listOf(Offset(0f, 200f), Offset(400f, 200f)),
            containerWidth = 400f,
            containerHeight = 400f,
        )
        assertTrue(holder.resetViewEnabled)

        holder.submitExport()
        assertTrue(holder.isLoading)
        assertNull(holder.errorMessage)
        assertFalse(holder.confirmEnabled)
        assertFalse(holder.undoEnabled)
        assertFalse(holder.redoEnabled)
        assertFalse(holder.clearEnabled)
        assertFalse(holder.invertEnabled)
        assertFalse(holder.resetViewEnabled)
        assertEquals(1, encodedSnapshots.size)
        assertEquals(1, encodedSnapshots.single().paths.size)
        assertTrue(encodedSnapshots.single().maskInverted)

        // A second confirm while the first export is in flight is ignored.
        holder.submitExport()
        assertEquals(1, encodedSnapshots.size)

        // Edits made while exporting must not leak into the in-flight snapshot.
        holder.clearMask()
        assertEquals(1, encodedSnapshots.single().paths.size)
        assertTrue(encodedSnapshots.single().maskInverted)

        gate.complete(Unit)

        assertEquals(1, deliveries.size)
        assertEquals("base64-mask", deliveries.single().first)
        assertEquals(1, deliveries.single().second.paths.size)
        assertTrue(deliveries.single().second.maskInverted)
        assertEquals(true, loadingDuringDelivery)
        assertFalse(holder.isLoading)
        assertTrue(holder.confirmEnabled)
        assertTrue(holder.invertEnabled)
    }

    @Test
    fun exportFailure_setsFormattedErrorAndAllowsRetry() {
        var shouldFail = true
        val deliveries = mutableListOf<String>()
        val holder = createHolder(
            existingPathHistory = listOf(stroke(x = 10f)),
            encodeMask = {
                if (shouldFail) throw IllegalStateException("encode failed") else "ok-mask"
            },
            onExportReady = { encoded, _ -> deliveries.add(encoded) },
        )

        holder.submitExport()

        assertFalse(holder.isLoading)
        assertEquals("failed: encode failed", holder.errorMessage)
        assertTrue(deliveries.isEmpty())
        assertTrue(holder.confirmEnabled)

        holder.dismissError()
        assertNull(holder.errorMessage)

        shouldFail = false
        holder.submitExport()
        assertNull(holder.errorMessage)
        assertFalse(holder.isLoading)
        assertEquals(listOf("ok-mask"), deliveries)

        val unknownHolder = createHolder(encodeMask = { throw RuntimeException() })
        unknownHolder.submitExport()
        assertEquals("failed: unknown", unknownHolder.errorMessage)
        assertFalse(unknownHolder.isLoading)
    }

    @Test
    fun submitExport_withoutEditsStillExportsEmptySnapshot() {
        val deliveries = mutableListOf<Pair<String, InpaintExportSnapshot>>()
        val holder = createHolder(
            onExportReady = { encoded, snapshot -> deliveries.add(encoded to snapshot) },
        )

        holder.submitExport()

        assertEquals(1, deliveries.size)
        assertTrue(deliveries.single().second.paths.isEmpty())
        assertFalse(deliveries.single().second.maskInverted)
        assertFalse(holder.isLoading)
    }
}
