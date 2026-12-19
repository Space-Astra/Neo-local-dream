package io.github.xororz.localdream.ui.screens.modelrun

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import androidx.core.graphics.createBitmap
import java.io.ByteArrayOutputStream
import java.util.Base64

/**
 * Pads `src` (already at targetW x targetH) into a canvas of size canvasW x canvasH
 * with a centered placement and black borders. If src already matches canvas size,
 * returns the source unchanged.
 */
internal fun padBitmapOntoCanvas(src: Bitmap, canvasW: Int, canvasH: Int): Bitmap {
    if (src.width == canvasW && src.height == canvasH) return src
    val out = createBitmap(canvasW, canvasH)
    val canvas = Canvas(out)
    canvas.drawColor(android.graphics.Color.BLACK)
    val left = ((canvasW - src.width) / 2).toFloat()
    val top = ((canvasH - src.height) / 2).toFloat()
    canvas.drawBitmap(src, left, top, null)
    return out
}

/** Snap before decoding the crop so generation and stitching use the same pixels. */
internal fun snapInpaintCropBounds(rect: Rect, imageWidth: Int, imageHeight: Int, tolerance: Int): Rect {
    val result = Rect(rect)
    if (imageWidth - result.width() <= tolerance) {
        result.left = 0
        result.right = imageWidth
    } else if (result.right >= imageWidth - tolerance) {
        result.offset(imageWidth - result.right, 0)
    } else if (result.left <= tolerance) {
        result.offset(-result.left, 0)
    }
    if (imageHeight - result.height() <= tolerance) {
        result.top = 0
        result.bottom = imageHeight
    } else if (result.bottom >= imageHeight - tolerance) {
        result.offset(0, imageHeight - result.bottom)
    } else if (result.top <= tolerance) {
        result.offset(0, -result.top)
    }
    return result
}

internal fun composeDrawingLayers(previous: Bitmap?, drawing: Bitmap): Bitmap {
    if (previous == null) return drawing
    return previous.copy(Bitmap.Config.ARGB_8888, true).apply {
        Canvas(this).drawBitmap(drawing, 0f, 0f, null)
    }
}

internal fun drawOverlayBitmap(target: Bitmap, drawing: Bitmap, crop: Rect) {
    Canvas(target).drawBitmap(drawing, null, crop, Paint(Paint.FILTER_BITMAP_FLAG))
}

/**
 * PNG-compresses the bitmap (lossless; the quality argument is ignored by the
 * PNG encoder) and returns it as a base64 string for backend upload.
 *
 * Uploads must stay lossless: inpaint pastes the unmasked region of the
 * uploaded base image verbatim into the final result (laplacian blend), so
 * any compression artifacts would survive into the output. Masks need exact
 * pixel values anyway.
 */
internal fun encodeBitmapAsBase64Png(bitmap: Bitmap): String {
    val baos = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
    return Base64.getEncoder().encodeToString(baos.toByteArray())
}

/**
 * JPEG-compresses the bitmap for backend upload. Unlike inpaint uploads
 * (which must stay lossless because unmasked pixels are pasted back into the
 * result verbatim), an ultrafix base image has every pixel re-encoded through
 * the VAE and renoised, so JPEG artifacts at this quality are immaterial,
 * while PNG-encoding a 4x-class image would take several seconds and tens
 * of MB.
 */
internal fun encodeBitmapAsBase64Jpeg(bitmap: Bitmap, quality: Int): String {
    val baos = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
    return Base64.getEncoder().encodeToString(baos.toByteArray())
}
