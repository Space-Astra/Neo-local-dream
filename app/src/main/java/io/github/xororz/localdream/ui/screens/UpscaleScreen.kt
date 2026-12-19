package io.github.xororz.localdream.ui.screens

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavController
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.xororz.localdream.data.ModelRepository
import io.github.xororz.localdream.data.RemoteRepository
import io.github.xororz.localdream.data.UpscalerRepository
import io.github.xororz.localdream.ui.screens.upscale.UpscaleSessionContent
import io.github.xororz.localdream.ui.screens.upscale.UpscaleSessionStateHolder
import io.github.xororz.localdream.ui.screens.upscale.UpscaleViewTransform
import io.github.xororz.localdream.ui.screens.upscale.applyUpscaleGesture

@Composable
fun UpscaleScreen(
    navController: NavController,
    initialImagePath: String? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val holder = remember { UpscaleSessionStateHolder() }
    val upscalerRepository = remember { UpscalerRepository.getInstance(context) }
    val modelRepository = remember { ModelRepository.getInstance(context) }
    val remoteRepository = remember { RemoteRepository.getInstance(context) }
    // Connected-device mode snapshot at entry: the host runs its native
    // backend in upscaler mode and does the actual work; this device never
    // spawns a local process. restore() first so a process-recreated entry
    // doesn't misread a saved connection as local mode.
    val isRemote = remember {
        remoteRepository.restore()
        remoteRepository.isActive
    }
    val remoteClient = remember { if (isRemote) remoteRepository.client() else null }
    val upscalerPreferences =
        remember { context.getSharedPreferences("upscaler_prefs", Context.MODE_PRIVATE) }

    UpscaleSessionContent(
        navController = navController,
        holder = holder,
        modelId = "upscaler_standalone",
        isRemote = isRemote,
        remoteClient = remoteClient,
        upscalerRepository = upscalerRepository,
        modelRepository = modelRepository,
        remoteRepository = remoteRepository,
        upscalerPreferences = upscalerPreferences,
        initialImagePath = initialImagePath,
        modifier = modifier,
    )
}

// Longest-side cap for previewing high-res images. 4096 is the universal max GPU texture
// size, and 4096^2 * 4 = 67MB stays under the hardware Canvas ~100MB per-bitmap limit.
private const val MAX_DISPLAY_DIMENSION = 4096

@Composable
fun ZoomableImage(
    imageUri: Uri?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    scale: Float,
    offsetX: Float,
    offsetY: Float,
    onTransform: (scale: Float, offsetX: Float, offsetY: Float) -> Unit,
    useOriginalSize: Boolean = false,
) {
    val context = LocalContext.current

    var currentScale by remember { mutableFloatStateOf(1f) }
    var currentOffsetX by remember { mutableFloatStateOf(0f) }
    var currentOffsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(scale, offsetX, offsetY) {
        currentScale = scale
        currentOffsetX = offsetX
        currentOffsetY = offsetY
    }

    val imageRequest = remember(imageUri, useOriginalSize) {
        ImageRequest.Builder(context)
            .data(imageUri)
            .apply {
                if (useOriginalSize) {
                    // Cap the decoded preview to MAX_DISPLAY_DIMENSION on the long side.
                    // A hardware Canvas refuses to draw bitmaps over ~100MB
                    // (RecordingCanvas: "trying to draw too large bitmap"), and an upscaled
                    // result can easily exceed that (e.g. 5760x5760 = 132MB). The cap keeps
                    // the preview under the Canvas/GPU-texture limit while staying sharp under
                    // zoom; saving still uses the full-resolution bitmap.
                    size(MAX_DISPLAY_DIMENSION, MAX_DISPLAY_DIMENSION)
                    memoryCacheKey(imageUri.toString() + "_display")
                }
            }
            .build()
    }

    Box(
        modifier = modifier
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val next = applyUpscaleGesture(
                        current = UpscaleViewTransform(
                            scale = currentScale,
                            offsetX = currentOffsetX,
                            offsetY = currentOffsetY,
                        ),
                        panX = pan.x,
                        panY = pan.y,
                        zoom = zoom,
                    )
                    currentScale = next.scale
                    currentOffsetX = next.offsetX
                    currentOffsetY = next.offsetY
                    onTransform(next.scale, next.offsetX, next.offsetY)
                }
            },
    ) {
        AsyncImage(
            model = imageRequest,
            contentDescription = contentDescription,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = currentScale
                    scaleY = currentScale
                    translationX = currentOffsetX
                    translationY = currentOffsetY
                },
            contentScale = ContentScale.Fit,
        )
    }
}
