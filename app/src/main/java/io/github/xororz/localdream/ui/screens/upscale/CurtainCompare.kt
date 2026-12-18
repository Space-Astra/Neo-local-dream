package io.github.xororz.localdream.ui.screens.upscale

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.xororz.localdream.R
import kotlin.math.roundToInt

const val MIN_CURTAIN_SPLIT = 0.02f
const val MAX_CURTAIN_SPLIT = 0.98f

/** Keeps the curtain divider inside the visible viewport after a horizontal drag. */
fun applyCurtainDrag(split: Float, dragAmountPx: Float, containerWidthPx: Float): Float {
    if (containerWidthPx <= 0f) return split
    return (split + dragAmountPx / containerWidthPx).coerceIn(MIN_CURTAIN_SPLIT, MAX_CURTAIN_SPLIT)
}

/**
 * Left/right curtain comparison between the original image and the upscaled
 * result. The original is clipped at the draggable divider (screen space),
 * while both layers share the same pinch-zoom / pan transform.
 */
@Composable
fun CurtainCompareView(
    originalUri: Uri?,
    upscaledUri: Uri?,
    split: Float,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    onSplitChange: (Float) -> Unit,
    onTransform: (scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var containerWidthPx by remember { mutableFloatStateOf(0f) }
    val currentSplit by rememberUpdatedState(split)
    var currentScale by remember { mutableFloatStateOf(scale) }
    var currentOffsetX by remember { mutableFloatStateOf(offsetX) }
    var currentOffsetY by remember { mutableFloatStateOf(offsetY) }
    LaunchedEffect(scale, offsetX, offsetY) {
        currentScale = scale
        currentOffsetX = offsetX
        currentOffsetY = offsetY
    }
    val originalRequest = remember(originalUri) {
        ImageRequest.Builder(context)
            .data(originalUri)
            .size(CURTAIN_DISPLAY_MAX_DIMENSION, CURTAIN_DISPLAY_MAX_DIMENSION)
            .memoryCacheKey(originalUri.toString() + "_display")
            .build()
    }
    val upscaledRequest = remember(upscaledUri) {
        ImageRequest.Builder(context)
            .data(upscaledUri)
            .size(CURTAIN_DISPLAY_MAX_DIMENSION, CURTAIN_DISPLAY_MAX_DIMENSION)
            .memoryCacheKey(upscaledUri.toString() + "_display")
            .build()
    }
    val handleSize = 40.dp
    Box(
        modifier = modifier
            .clipToBounds()
            .onGloballyPositioned { containerWidthPx = it.size.width.toFloat() }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (currentScale * zoom).coerceIn(1f, 5f)
                    currentScale = newScale
                    currentOffsetX += pan.x
                    currentOffsetY += pan.y
                    onTransform(newScale, currentOffsetX, currentOffsetY)
                }
            },
    ) {
        // Base layer (visible on the right of the divider): upscaled result.
        AsyncImage(
            model = upscaledRequest,
            contentDescription = stringResource(R.string.upscaled_image),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = currentScale
                    scaleY = currentScale
                    translationX = currentOffsetX
                    translationY = currentOffsetY
                },
        )
        // Left layer: original image clipped at the divider in screen space.
        AsyncImage(
            model = originalRequest,
            contentDescription = stringResource(R.string.selected_image),
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    clipRect(right = size.width * split) {
                        this@drawWithContent.drawContent()
                    }
                }
                .graphicsLayer {
                    scaleX = currentScale
                    scaleY = currentScale
                    translationX = currentOffsetX
                    translationY = currentOffsetY
                },
        )
        Canvas(modifier = Modifier.fillMaxSize()) {
            val x = size.width * split
            drawLine(
                color = Color.White.copy(alpha = 0.9f),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 2.dp.toPx(),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .offset {
                    val halfPx = handleSize.toPx() / 2f
                    IntOffset((containerWidthPx * split - halfPx).roundToInt(), 0)
                }
                .size(handleSize)
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, dragAmount ->
                        change.consume()
                        onSplitChange(
                            applyCurtainDrag(currentSplit, dragAmount, containerWidthPx),
                        )
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.65f),
                contentColor = Color.White,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.CompareArrows,
                    contentDescription = stringResource(R.string.upscale_compare_hint),
                    modifier = Modifier
                        .padding(8.dp)
                        .size(20.dp),
                )
            }
        }
        // Corner legend (bottom-right keeps clear of the save button and the
        // size badge).
        Surface(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(12.dp),
            shape = MaterialTheme.shapes.small,
            color = Color.Black.copy(alpha = 0.55f),
            contentColor = Color.White,
        ) {
            Text(
                text = stringResource(R.string.upscale_compare),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
    }
}

private const val CURTAIN_DISPLAY_MAX_DIMENSION = 4096
