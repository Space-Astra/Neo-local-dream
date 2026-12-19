package io.github.xororz.localdream.ui.screens.draw

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Path

/**
 * State for the stroke currently under the user's finger (not yet committed to
 * history). [redrawTrigger] is bumped on every mutation so the canvas repaints
 * even though the [Path] itself is mutated in place.
 */
@Stable
class DrawActiveStrokeStateHolder {
    var activePath by mutableStateOf<Path?>(null)
        private set
    var redrawTrigger by mutableIntStateOf(0)
        private set

    fun startAt(x: Float, y: Float) {
        activePath = Path().apply { moveTo(x, y) }
        redrawTrigger++
    }

    fun lineTo(x: Float, y: Float) {
        activePath?.lineTo(x, y)
        redrawTrigger++
    }

    fun clear() {
        activePath = null
        redrawTrigger++
    }

    fun invalidate() {
        redrawTrigger++
    }
}
