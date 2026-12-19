package io.github.xororz.localdream.ui.screens.crop

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

/** Draws the pannable/zoomable preview, scrim, thirds grid and crop frame. */
@Composable
fun CropEditorCanvas(
    bitmap: Bitmap,
    frame: CropFrame,
    baseScale: Float,
    zoom: Float,
    panX: Float,
    panY: Float,
    accentColor: Color,
    onViewportSizeChanged: (IntSize) -> Unit,
    onTransformGesture: (centroid: Offset, panChange: Offset, gestureZoom: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentOnViewportSizeChanged by rememberUpdatedState(onViewportSizeChanged)
    val currentOnTransformGesture by rememberUpdatedState(onTransformGesture)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { currentOnViewportSizeChanged(it.size) }
            .pointerInput(bitmap, frame, baseScale) {
                detectTransformGestures { centroid, panChange, gestureZoom, _ ->
                    currentOnTransformGesture(centroid, panChange, gestureZoom)
                }
            },
    ) {
        val metrics = computeCropDrawMetrics(
            imageWidth = bitmap.width,
            imageHeight = bitmap.height,
            frame = frame,
            baseScale = baseScale,
            zoom = zoom,
            panX = panX,
            panY = panY,
        )
        drawImage(
            image = bitmap.asImageBitmap(),
            dstOffset = IntOffset(metrics.dstX, metrics.dstY),
            dstSize = IntSize(metrics.dstWidth, metrics.dstHeight),
        )
        // Dim everything outside the fixed-aspect frame.
        val scrim = Color.Black.copy(alpha = 0.55f)
        drawRect(scrim, Offset.Zero, Size(size.width, frame.top))
        drawRect(
            scrim,
            Offset(0f, frame.bottom),
            Size(size.width, (size.height - frame.bottom).coerceAtLeast(0f)),
        )
        drawRect(scrim, Offset(0f, frame.top), Size(frame.left, frame.height))
        drawRect(
            scrim,
            Offset(frame.right, frame.top),
            Size((size.width - frame.right).coerceAtLeast(0f), frame.height),
        )
        // Rule-of-thirds grid + frame border.
        val thin = 1.dp.toPx()
        val gridColor = accentColor.copy(alpha = 0.45f)
        for (index in 1..2) {
            val x = frame.left + frame.width * index / 3f
            drawLine(gridColor, Offset(x, frame.top), Offset(x, frame.bottom), thin)
            val y = frame.top + frame.height * index / 3f
            drawLine(gridColor, Offset(frame.left, y), Offset(frame.right, y), thin)
        }
        drawRect(
            color = accentColor,
            topLeft = Offset(frame.left, frame.top),
            size = Size(frame.width, frame.height),
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}
