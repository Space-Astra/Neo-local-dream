package io.github.xororz.localdream.ui.screens.draw

import android.graphics.BitmapShader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path

enum class CloneMode { OFF, SELECTING, DRAWING }

data class StrokePath(
    val path: Path,
    val color: Color,
    val strokeWidth: Float,
    val alpha: Float,
    val isEraser: Boolean = false,
    val blurRadius: Float = 0f,
    val cloneShader: BitmapShader? = null,
)
