package io.github.xororz.localdream.utils.image

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import java.nio.ByteBuffer

internal fun applyScaledAlpha(
    rgbBitmap: Bitmap,
    alphaBytes: ByteArray,
    sourceWidth: Int,
    sourceHeight: Int,
): Bitmap {
    val sourceAlpha = Bitmap.createBitmap(sourceWidth, sourceHeight, Bitmap.Config.ALPHA_8)
    val alphaBuffer = alignAlphaRows(
        alphaBytes = alphaBytes,
        sourceWidth = sourceWidth,
        sourceHeight = sourceHeight,
        targetRowBytes = sourceAlpha.rowBytes,
    )
    sourceAlpha.copyPixelsFromBuffer(ByteBuffer.wrap(alphaBuffer))
    val scaledAlpha = if (
        sourceWidth == rgbBitmap.width && sourceHeight == rgbBitmap.height
    ) {
        sourceAlpha
    } else {
        Bitmap.createScaledBitmap(sourceAlpha, rgbBitmap.width, rgbBitmap.height, true)
    }

    val rgbaBitmap = rgbBitmap.copy(Bitmap.Config.ARGB_8888, true)
        ?: throw IllegalStateException("Failed to allocate RGBA upscale result")
    rgbaBitmap.setHasAlpha(true)
    val alphaPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    Canvas(rgbaBitmap).drawBitmap(scaledAlpha, 0f, 0f, alphaPaint)
    alphaPaint.xfermode = null

    if (scaledAlpha !== sourceAlpha) scaledAlpha.recycle()
    sourceAlpha.recycle()
    if (rgbaBitmap !== rgbBitmap) rgbBitmap.recycle()
    return rgbaBitmap
}
