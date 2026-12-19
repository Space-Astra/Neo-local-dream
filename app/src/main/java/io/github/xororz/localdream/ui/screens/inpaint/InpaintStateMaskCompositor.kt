package io.github.xororz.localdream.ui.screens.inpaint

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import io.github.xororz.localdream.ui.screens.PathData
import io.github.xororz.localdream.ui.screens.ToolMode
import java.io.ByteArrayOutputStream
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Owns the Android bitmap and paint buffers behind the inpaint editor: the
 * editable export mask plus the double-buffered committed preview mask.
 * Rendering consumes path snapshots so [InpaintEditorStateHolder] stays plain
 * JVM-testable.
 */
@Stable
class InpaintMaskCompositor(
    originalBitmap: Bitmap,
    existingMaskBitmap: Bitmap?,
) {
    val maskBitmap: Bitmap = if (existingMaskBitmap != null) {
        existingMaskBitmap.copy(existingMaskBitmap.config ?: Bitmap.Config.ARGB_8888, true)
    } else {
        createBitmap(originalBitmap.width, originalBitmap.height).apply {
            val canvas = Canvas(this)
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        }
    }

    private val committedBuffers: Array<Bitmap> = Array(2) {
        createBitmap(originalBitmap.width, originalBitmap.height).apply {
            Canvas(this).drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
        }
    }
    private var activeBufferIndex = 0

    var committedMaskImage by mutableStateOf(committedBuffers[0].asImageBitmap())
        private set

    private val androidPath = Path()

    private val brushPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
    }

    private val eraserPaint = Paint().apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    private val finalPaint = Paint().apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
    }

    /** Re-renders the committed preview mask into the back buffer and swaps buffers. */
    fun rebuild(paths: List<PathData>, maskInverted: Boolean) {
        val nextIndex = 1 - activeBufferIndex
        val target = committedBuffers[nextIndex]
        val canvas = Canvas(target)
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        paths.forEach { pathData ->
            if (pathData.points.size > 1) {
                val paint = when (pathData.mode) {
                    ToolMode.BRUSH -> brushPaint.apply { color = pathData.color }
                    ToolMode.ERASER -> eraserPaint
                }

                paint.strokeWidth = pathData.size

                androidPath.reset()
                androidPath.moveTo(pathData.points[0].x, pathData.points[0].y)
                for (i in 1 until pathData.points.size) {
                    androidPath.lineTo(pathData.points[i].x, pathData.points[i].y)
                }
                canvas.drawPath(androidPath, paint)
            }
        }

        if (maskInverted) {
            invertMaskAlphaInPlace(target)
        }
        activeBufferIndex = nextIndex
        committedMaskImage = target.asImageBitmap()
    }

    /**
     * Re-renders [maskBitmap] from [snapshot] on [Dispatchers.Default] and
     * returns the Base64 PNG. The snapshot is immutable, so continued editing
     * never leaks into an export already in flight.
     */
    suspend fun encodeMask(snapshot: InpaintExportSnapshot): String = withContext(Dispatchers.Default) {
        val exportPath = Path()
        val exportBrush = Paint(finalPaint)
        val exportEraser = Paint(eraserPaint)
        val finalMaskCanvas = Canvas(maskBitmap)
        finalMaskCanvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        for (pathData in snapshot.paths) {
            if (pathData.points.isEmpty()) continue

            val paint = when (pathData.mode) {
                ToolMode.BRUSH -> exportBrush
                ToolMode.ERASER -> exportEraser
            }

            paint.strokeWidth = pathData.size

            exportPath.reset()
            exportPath.moveTo(pathData.points[0].x, pathData.points[0].y)
            for (i in 1 until pathData.points.size) {
                exportPath.lineTo(pathData.points[i].x, pathData.points[i].y)
            }
            finalMaskCanvas.drawPath(exportPath, paint)
        }
        if (snapshot.maskInverted) {
            invertMaskAlphaInPlace(maskBitmap)
        }

        val byteArrayOutputStream = ByteArrayOutputStream()
        maskBitmap.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream)
        val byteArray = byteArrayOutputStream.toByteArray()
        Base64.getEncoder().encodeToString(byteArray)
    }
}
