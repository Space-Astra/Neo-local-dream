package io.github.xororz.localdream.ui.screens.draw

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.createBitmap

private val eraserXfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)

internal fun drawStrokePaths(canvas: Canvas, paths: List<StrokePath>) {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    var lastBlurRadius = 0f
    var cachedBlurFilter: BlurMaskFilter? = null
    paths.forEach { stroke ->
        paint.strokeWidth = stroke.strokeWidth
        paint.maskFilter = if (stroke.blurRadius > 0f) {
            if (stroke.blurRadius != lastBlurRadius || cachedBlurFilter == null) {
                lastBlurRadius = stroke.blurRadius
                cachedBlurFilter = BlurMaskFilter(stroke.blurRadius, BlurMaskFilter.Blur.NORMAL)
            }
            cachedBlurFilter
        } else {
            null
        }
        paint.color = stroke.color.toArgb()
        paint.alpha = (stroke.alpha * 255).toInt()
        paint.shader = if (stroke.isEraser) null else stroke.cloneShader
        paint.xfermode = if (stroke.isEraser) eraserXfermode else null
        canvas.drawPath(stroke.path.asAndroidPath(), paint)
    }
}

internal fun renderDrawingLayer(
    paths: List<StrokePath>,
    viewportWidth: Int,
    viewportHeight: Int,
    bitmapWidth: Int,
    bitmapHeight: Int,
): Bitmap {
    val scale = minOf(viewportWidth.toFloat() / bitmapWidth, viewportHeight.toFloat() / bitmapHeight)
    val offsetX = (viewportWidth - bitmapWidth * scale) / 2f
    val offsetY = (viewportHeight - bitmapHeight * scale) / 2f
    val layer = createBitmap(bitmapWidth, bitmapHeight)
    val canvas = Canvas(layer)
    canvas.scale(1f / scale, 1f / scale)
    canvas.translate(-offsetX, -offsetY)
    drawStrokePaths(canvas, paths)
    return layer
}

/** Copies stroke paths so export can render a stable snapshot off the UI thread. */
internal fun snapshotStrokes(paths: List<StrokePath>): List<StrokePath> = paths.map { stroke ->
    stroke.copy(path = Path().apply { addPath(stroke.path) })
}

/** Composes the rendered drawing over a mutable copy of the original image. */
internal fun renderDrawingForExport(
    originalBitmap: Bitmap,
    paths: List<StrokePath>,
    viewportWidth: Int,
    viewportHeight: Int,
): Pair<Bitmap, Bitmap> {
    val layer = renderDrawingLayer(
        paths = paths,
        viewportWidth = viewportWidth,
        viewportHeight = viewportHeight,
        bitmapWidth = originalBitmap.width,
        bitmapHeight = originalBitmap.height,
    )
    val result = originalBitmap.copy(Bitmap.Config.ARGB_8888, true)
    Canvas(result).drawBitmap(layer, 0f, 0f, null)
    return result to layer
}

internal fun createCloneShader(originalBitmap: Bitmap, crop: CloneCrop): BitmapShader {
    val croppedBitmap = Bitmap.createBitmap(originalBitmap, crop.startX, crop.startY, crop.width, crop.height)
    val shader = BitmapShader(croppedBitmap, Shader.TileMode.MIRROR, Shader.TileMode.MIRROR)
    val matrix = Matrix()
    matrix.postScale(crop.scale, crop.scale)
    matrix.postTranslate(crop.startX * crop.scale + crop.offsetX, crop.startY * crop.scale + crop.offsetY)
    shader.setLocalMatrix(matrix)
    return shader
}
