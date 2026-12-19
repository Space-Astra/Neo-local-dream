package io.github.xororz.localdream.ui.screens.draw

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

object BrushDefaults {
    const val COLOR_ARGB: Int = 0xFFFF0000.toInt()
    const val BRUSH_SIZE = 60f
    const val BRUSH_ALPHA = 1f
    const val BRUSH_BLUR = 10f
    const val ERASER_SIZE = 60f
    const val ERASER_ALPHA = 1f
    const val ERASER_BLUR = 0f
}

/**
 * Brush and eraser settings kept as separate channels so switching tools
 * preserves each tool's size/alpha/blur. The color is stored as ARGB so the
 * holder stays free of Android/Compose graphics dependencies.
 */
@Stable
class BrushSettingsStateHolder(
    initialColorArgb: Int = BrushDefaults.COLOR_ARGB,
    initialBrushSize: Float = BrushDefaults.BRUSH_SIZE,
    initialBrushAlpha: Float = BrushDefaults.BRUSH_ALPHA,
    initialBrushBlur: Float = BrushDefaults.BRUSH_BLUR,
    initialEraserSize: Float = BrushDefaults.ERASER_SIZE,
    initialEraserAlpha: Float = BrushDefaults.ERASER_ALPHA,
    initialEraserBlur: Float = BrushDefaults.ERASER_BLUR,
) {
    var colorArgb by mutableStateOf(initialColorArgb)
        private set
    var brushSize by mutableStateOf(initialBrushSize)
        private set
    var brushAlpha by mutableStateOf(initialBrushAlpha)
        private set
    var brushBlur by mutableStateOf(initialBrushBlur)
        private set
    var eraserSize by mutableStateOf(initialEraserSize)
        private set
    var eraserAlpha by mutableStateOf(initialEraserAlpha)
        private set
    var eraserBlur by mutableStateOf(initialEraserBlur)
        private set

    fun setColor(argb: Int) {
        colorArgb = argb
    }

    fun setSize(value: Float, isEraser: Boolean) {
        if (isEraser) eraserSize = value else brushSize = value
    }

    fun setAlpha(value: Float, isEraser: Boolean) {
        if (isEraser) eraserAlpha = value else brushAlpha = value
    }

    fun setBlur(value: Float, isEraser: Boolean) {
        if (isEraser) eraserBlur = value else brushBlur = value
    }

    fun activeSize(isEraser: Boolean): Float = if (isEraser) eraserSize else brushSize

    fun activeAlpha(isEraser: Boolean): Float = if (isEraser) eraserAlpha else brushAlpha

    fun activeBlur(isEraser: Boolean): Float = if (isEraser) eraserBlur else brushBlur
}
