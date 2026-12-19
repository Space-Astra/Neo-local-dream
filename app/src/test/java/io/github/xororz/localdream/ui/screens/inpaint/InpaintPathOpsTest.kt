package io.github.xororz.localdream.ui.screens.inpaint

import androidx.compose.ui.geometry.Offset
import io.github.xororz.localdream.ui.screens.PathData
import io.github.xororz.localdream.ui.screens.ToolMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class InpaintPathOpsTest {
    private val white = 0xFFFFFFFF.toInt()
    private val red = 0xFFFF0000.toInt()
    private val blue = 0xFF0000FF.toInt()

    private fun stroke(mode: ToolMode, color: Int, x: Float = 0f) = PathData(
        points = listOf(Offset(x, 0f), Offset(x + 10f, 10f)),
        size = 12f,
        mode = mode,
        color = color,
    )

    @Test
    fun recolorBrushPaths_updatesOnlyBrushStrokes() {
        val brush = stroke(ToolMode.BRUSH, white, x = 0f)
        val eraser = stroke(ToolMode.ERASER, red, x = 20f)
        val paths = listOf(brush, eraser)

        val updated = recolorBrushPaths(paths, blue)

        assertEquals(2, updated.size)
        assertEquals(blue, updated[0].color)
        assertEquals(brush.mode, updated[0].mode)
        assertEquals(brush.points, updated[0].points)
        assertEquals(brush.size, updated[0].size, 0.001f)

        // Eraser strokes are the same instance and keep their original color.
        assertSame(eraser, updated[1])
        assertEquals(red, updated[1].color)
        // The input list is not mutated.
        assertEquals(white, paths[0].color)
    }

    @Test
    fun addInpaintPath_appendsStrokeAndClearsRedoBranch() {
        val first = stroke(ToolMode.BRUSH, white, x = 0f)
        val second = stroke(ToolMode.ERASER, white, x = 10f)
        val third = stroke(ToolMode.BRUSH, red, x = 20f)
        val paths = mutableListOf(first)
        val redo = mutableListOf(second)

        addInpaintPath(paths, redo, third)

        assertEquals(listOf(first, third), paths)
        assertTrue(redo.isEmpty())
    }

    @Test
    fun undoInpaintPath_movesNewestStrokeToRedoUntilEmpty() {
        val first = stroke(ToolMode.BRUSH, white, x = 0f)
        val second = stroke(ToolMode.BRUSH, white, x = 10f)
        val paths = mutableListOf(first, second)
        val redo = mutableListOf<PathData>()

        val undoneSecond = undoInpaintPath(paths, redo)
        assertSame(second, undoneSecond)
        assertEquals(listOf(first), paths)
        assertEquals(listOf(second), redo)

        val undoneFirst = undoInpaintPath(paths, redo)
        assertSame(first, undoneFirst)
        assertTrue(paths.isEmpty())
        assertEquals(listOf(second, first), redo)

        assertNull(undoInpaintPath(paths, redo))
        assertEquals(listOf(second, first), redo)
    }

    @Test
    fun redoInpaintPath_replaysNewestRedoStrokeUntilEmpty() {
        val first = stroke(ToolMode.BRUSH, white, x = 0f)
        val second = stroke(ToolMode.BRUSH, white, x = 10f)
        val paths = mutableListOf<PathData>()
        val redo = mutableListOf(second, first)

        val redoneFirst = redoInpaintPath(paths, redo)
        assertSame(first, redoneFirst)
        assertEquals(listOf(first), paths)
        assertEquals(listOf(second), redo)

        val redoneSecond = redoInpaintPath(paths, redo)
        assertSame(second, redoneSecond)
        assertEquals(listOf(first, second), paths)
        assertTrue(redo.isEmpty())

        assertNull(redoInpaintPath(paths, redo))
        assertEquals(listOf(first, second), paths)
    }

    @Test
    fun newStrokeAfterUndoDropsRedoHistory() {
        val first = stroke(ToolMode.BRUSH, white, x = 0f)
        val second = stroke(ToolMode.BRUSH, white, x = 10f)
        val third = stroke(ToolMode.BRUSH, red, x = 20f)
        val paths = mutableListOf(first, second)
        val redo = mutableListOf<PathData>()

        undoInpaintPath(paths, redo)
        addInpaintPath(paths, redo, third)

        assertEquals(listOf(first, third), paths)
        assertTrue(redo.isEmpty())
        assertNull(redoInpaintPath(paths, redo))
    }

    @Test
    fun toolModeFromName_parsesSavedModeAndFallsBackToBrush() {
        assertEquals(ToolMode.BRUSH, toolModeFromName("BRUSH"))
        assertEquals(ToolMode.ERASER, toolModeFromName("ERASER"))
        assertEquals(ToolMode.BRUSH, toolModeFromName(null))
        assertEquals(ToolMode.BRUSH, toolModeFromName("UNKNOWN"))
        assertEquals(ToolMode.BRUSH, toolModeFromName(""))
    }
}
