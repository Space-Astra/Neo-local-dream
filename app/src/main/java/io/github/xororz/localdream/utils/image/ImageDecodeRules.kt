package io.github.xororz.localdream.utils.image

internal fun resolveInSampleSize(rawWidth: Int, rawHeight: Int, maxDimension: Int): Int {
    if (rawWidth <= 0 || rawHeight <= 0 || maxDimension <= 0) return 1
    var inSampleSize = 1
    while ((rawWidth / inSampleSize) > maxDimension || (rawHeight / inSampleSize) > maxDimension) {
        inSampleSize *= 2
    }
    return inSampleSize
}
