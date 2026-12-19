package io.github.xororz.localdream.ui.screens.draw

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Undo/redo history for committed strokes. Undone strokes leave the canvas in
 * LIFO order and can be restored; any new stroke or clearing the canvas drops
 * the redo history. [committedVersion] changes whenever the committed layer
 * needs to be redrawn off the history itself.
 */
@Stable
class DrawHistoryStateHolder<T> {
    var strokes by mutableStateOf<List<T>>(emptyList())
        private set

    private var redoStrokes by mutableStateOf<List<T>>(emptyList())

    var committedVersion by mutableStateOf(0)
        private set

    val strokeCount: Int
        get() = strokes.size

    val canUndo: Boolean
        get() = strokes.isNotEmpty()

    val canRedo: Boolean
        get() = redoStrokes.isNotEmpty()

    fun record(stroke: T) {
        strokes = strokes + stroke
        redoStrokes = emptyList()
        committedVersion++
    }

    fun undo(): Boolean {
        if (strokes.isEmpty()) return false
        redoStrokes = redoStrokes + strokes.last()
        strokes = strokes.dropLast(1)
        committedVersion++
        return true
    }

    fun redo(): Boolean {
        if (redoStrokes.isEmpty()) return false
        strokes = strokes + redoStrokes.last()
        redoStrokes = redoStrokes.dropLast(1)
        committedVersion++
        return true
    }

    fun clear() {
        strokes = emptyList()
        redoStrokes = emptyList()
    }

    /** Immutable snapshot for off-thread rendering. */
    fun snapshot(): List<T> = strokes
}
