package io.github.xororz.localdream.ui.screens.inpaint

import android.graphics.Bitmap

/** Complement of an 8-bit alpha value (painted <-> unpainted). */
fun invertedAlpha(alpha: Int): Int = 0xFF - alpha.coerceIn(0, 0xFF)

/**
 * Inverts the alpha channel of a white mask bitmap in place: painted pixels
 * become transparent and unpainted pixels become opaque white. Used by the
 * inpaint screen's "invert mask" toggle for both preview and export.
 */
fun invertMaskAlphaInPlace(bitmap: Bitmap) {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
    for (index in pixels.indices) {
        val alpha = pixels[index] ushr 24
        pixels[index] = (invertedAlpha(alpha) shl 24) or 0x00FFFFFF
    }
    bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
}

/**
 * Black or white tint with the best perceived contrast on [background]
 * (0xAARRGGBB or 0xRRGGBB, alpha ignored). Keeps the palette icon legible on
 * both white and dark brush colors.
 */
fun contrastTintFor(background: Int): Int {
    val red = (background shr 16) and 0xFF
    val green = (background shr 8) and 0xFF
    val blue = background and 0xFF
    val luminance = 0.299 * red + 0.587 * green + 0.114 * blue
    return if (luminance > 160.0) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
}
