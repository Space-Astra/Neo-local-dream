package io.github.xororz.localdream.utils.image

internal data class UpscalePixelBuffers(
    val rgbBytes: ByteArray,
    val alphaBytes: ByteArray?,
    val hasTransparency: Boolean,
)

internal fun convertPixelsForUpscale(pixels: IntArray, includeAlpha: Boolean): UpscalePixelBuffers {
    val rgbBytes = ByteArray(pixels.size * 3)
    val alphaBytes = if (includeAlpha) ByteArray(pixels.size) else null
    var hasTransparency = false
    for (i in pixels.indices) {
        val pixel = pixels[i]
        rgbBytes[i * 3] = ((pixel shr 16) and 0xFF).toByte()
        rgbBytes[i * 3 + 1] = ((pixel shr 8) and 0xFF).toByte()
        rgbBytes[i * 3 + 2] = (pixel and 0xFF).toByte()
        if (alphaBytes != null) {
            val alpha = (pixel ushr 24) and 0xFF
            alphaBytes[i] = alpha.toByte()
            if (alpha != 0xFF) hasTransparency = true
        }
    }
    return UpscalePixelBuffers(
        rgbBytes = rgbBytes,
        alphaBytes = alphaBytes,
        hasTransparency = hasTransparency,
    )
}

internal data class UpscaleTargetSize(
    val scale: Int,
    val width: Int,
    val height: Int,
)

internal fun resolveUpscaleTargetSize(
    sourceWidth: Int,
    sourceHeight: Int,
    targetScale: Int,
    nativeScale: Int,
): UpscaleTargetSize? {
    val clampedScale = targetScale.coerceIn(1, nativeScale)
    if (clampedScale == nativeScale) return null
    return UpscaleTargetSize(
        scale = clampedScale,
        width = sourceWidth * clampedScale,
        height = sourceHeight * clampedScale,
    )
}

internal data class UpscaleResponseMetadata(
    val outputWidth: Int,
    val outputHeight: Int,
    val durationMs: Int,
)

internal fun parseUpscaleResponseMetadata(
    outputWidthHeader: String?,
    outputHeightHeader: String?,
    durationMsHeader: String?,
    fallbackWidth: Int,
    fallbackHeight: Int,
): UpscaleResponseMetadata = UpscaleResponseMetadata(
    outputWidth = outputWidthHeader?.toIntOrNull() ?: fallbackWidth,
    outputHeight = outputHeightHeader?.toIntOrNull() ?: fallbackHeight,
    durationMs = durationMsHeader?.toIntOrNull() ?: 0,
)
