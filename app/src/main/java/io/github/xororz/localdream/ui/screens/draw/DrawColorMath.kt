package io.github.xororz.localdream.ui.screens.draw

const val COLOR_SAMPLE_RADIUS = 5

/**
 * Averages the ARGB channels in a square window around [centerX]/[centerY],
 * clamping samples to the bitmap bounds. Mirrors the eyedropper's sampling.
 */
fun averageSampledColor(
    centerX: Int,
    centerY: Int,
    bitmapWidth: Int,
    bitmapHeight: Int,
    sampleRadius: Int = COLOR_SAMPLE_RADIUS,
    pixelAt: (x: Int, y: Int) -> Int,
): Int {
    var totalRed = 0f
    var totalGreen = 0f
    var totalBlue = 0f
    var totalAlpha = 0f
    var count = 0

    for (dx in -sampleRadius..sampleRadius) {
        for (dy in -sampleRadius..sampleRadius) {
            val x = (centerX + dx).coerceIn(0, bitmapWidth - 1)
            val y = (centerY + dy).coerceIn(0, bitmapHeight - 1)
            val pixel = pixelAt(x, y)
            totalRed += ((pixel shr 16) and 0xFF).toFloat()
            totalGreen += ((pixel shr 8) and 0xFF).toFloat()
            totalBlue += (pixel and 0xFF).toFloat()
            totalAlpha += ((pixel ushr 24) and 0xFF).toFloat()
            count++
        }
    }

    val avgRed = (totalRed / count).toInt()
    val avgGreen = (totalGreen / count).toInt()
    val avgBlue = (totalBlue / count).toInt()
    val avgAlpha = (totalAlpha / count).toInt()
    return (avgAlpha shl 24) or (avgRed shl 16) or (avgGreen shl 8) or avgBlue
}
