package io.github.xororz.localdream.ui.screens.draw

data class ColorFieldSelection(
    val saturation: Float,
    val value: Float,
)

/** Maps a touch inside the saturation/value square to normalized HSV values. */
fun colorFieldSelection(x: Float, y: Float, width: Float, height: Float): ColorFieldSelection {
    val saturation = (x / width).coerceIn(0f, 1f)
    val value = 1f - (y / height).coerceIn(0f, 1f)
    return ColorFieldSelection(saturation = saturation, value = value)
}
