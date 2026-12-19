package io.github.xororz.localdream.ui.screens.inpaint

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path as ComposePath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import io.github.xororz.localdream.ui.screens.ToolMode

/**
 * Draws the original image and the mask overlay inside the zoom/pan transform, including the
 * in-progress live stroke.
 */
@Composable
fun InpaintTransformedPreview(
    originalImageBitmap: ImageBitmap,
    committedMaskImage: ImageBitmap,
    imageWidth: Int,
    imageHeight: Int,
    imageRect: Rect?,
    zoomScale: Float,
    offsetX: Float,
    offsetY: Float,
    redrawTick: Int,
    isDrawing: Boolean,
    currentPathPoints: List<Offset>,
    brushSizeDp: Float,
    toolMode: ToolMode,
    brushColor: Int,
) {
    val density = LocalDensity.current
    val liveComposePath = remember { ComposePath() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = zoomScale
                scaleY = zoomScale
                translationX = offsetX
                translationY = offsetY
            },
    ) {
        Image(
            bitmap = originalImageBitmap,
            contentDescription = "Original Image",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = 0.6f
                },
        ) {
            redrawTick
            val rect = imageRect ?: return@Canvas
            drawImage(
                image = committedMaskImage,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(imageWidth, imageHeight),
                dstOffset = IntOffset(rect.left.toInt(), rect.top.toInt()),
                dstSize = IntSize(rect.width.toInt(), rect.height.toInt()),
            )

            if (isDrawing && currentPathPoints.size > 1) {
                val scaleX = rect.width / imageWidth.toFloat()
                val scaleY = rect.height / imageHeight.toFloat()
                liveComposePath.reset()
                val p0 = currentPathPoints[0]
                liveComposePath.moveTo(
                    rect.left + p0.x * scaleX,
                    rect.top + p0.y * scaleY,
                )
                for (i in 1 until currentPathPoints.size) {
                    val pt = currentPathPoints[i]
                    liveComposePath.lineTo(
                        rect.left + pt.x * scaleX,
                        rect.top + pt.y * scaleY,
                    )
                }
                val strokePx = brushSizeDp * density.density / zoomScale
                drawPath(
                    path = liveComposePath,
                    color = if (toolMode == ToolMode.BRUSH) {
                        ComposeColor(brushColor)
                    } else {
                        ComposeColor.Transparent
                    },
                    style = Stroke(
                        width = strokePx,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                    blendMode = if (toolMode == ToolMode.BRUSH) {
                        BlendMode.Src
                    } else {
                        BlendMode.Clear
                    },
                )
            }
        }
    }
}
