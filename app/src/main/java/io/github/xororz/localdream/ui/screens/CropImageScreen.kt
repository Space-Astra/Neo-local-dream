package io.github.xororz.localdream.ui.screens

import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.crop.CropEditorCanvas
import io.github.xororz.localdream.ui.screens.crop.CropEditorErrorOverlay
import io.github.xororz.localdream.ui.screens.crop.CropEditorHint
import io.github.xororz.localdream.ui.screens.crop.CropEditorProcessingOverlay
import io.github.xororz.localdream.ui.screens.crop.CropEditorTopBar
import io.github.xororz.localdream.ui.screens.crop.CropEditorViewportPlaceholder
import io.github.xororz.localdream.ui.screens.crop.CropEditorZoomControls
import io.github.xororz.localdream.ui.screens.crop.CropSessionState
import io.github.xororz.localdream.ui.screens.crop.CropSessionStateHolder
import io.github.xororz.localdream.ui.screens.crop.computeCropViewportFrame
import io.github.xororz.localdream.ui.screens.crop.coverScale
import io.github.xororz.localdream.ui.screens.crop.decodeCropSource
import io.github.xororz.localdream.ui.screens.crop.encodeCropPng
import io.github.xororz.localdream.ui.screens.crop.resolveCropTargetAspect
import io.github.xororz.localdream.ui.screens.crop.toAndroidCropRect

/**
 * Self-contained crop screen (no third-party crop state inspected via
 * reflection). The source image is decoded once into a working bitmap capped
 * at `MAX_CROP_SOURCE_SIDE` on the long side; a fixed-aspect frame stays
 * centered while the image is panned/zoomed underneath it. Confirming maps the
 * frame back to source pixels with the pure helpers in
 * `ui/screens/crop/CropGeometry.kt`, crops the bitmap there and reports the
 * exact integer crop rectangle alongside the cropped PNG.
 */
@Composable
fun CropImageScreen(
    imageUri: Uri,
    width: Int,
    height: Int,
    onCropComplete: (String, Bitmap, AndroidRect) -> Unit,
    onCancel: () -> Unit,
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val msgErrorWithDetail = stringResource(R.string.error_with_detail)
    val msgUnknownError = stringResource(R.string.unknown_error)
    val accentColor = MaterialTheme.colorScheme.primary
    val sessionState = remember { mutableStateOf(CropSessionState<Bitmap>()) }
    val session = remember(coroutineScope) {
        CropSessionStateHolder<Bitmap>(
            scope = coroutineScope,
            encodeCrop = ::encodeCropPng,
            onStateChanged = { updated -> sessionState.value = updated },
        )
    }
    val state = sessionState.value
    val targetAspect = resolveCropTargetAspect(width, height)
    val paddingPx = with(density) { 16.dp.toPx() }

    LaunchedEffect(imageUri) {
        session.beginDecode()
        val decoded = decodeCropSource(context, imageUri)
        if (decoded == null) {
            session.onDecodeFailed(msgErrorWithDetail.format(msgUnknownError))
        } else {
            session.onDecodeSuccess(decoded)
        }
    }

    val frame = remember(state.viewportWidth, state.viewportHeight, targetAspect, paddingPx) {
        computeCropViewportFrame(
            viewportWidth = state.viewportWidth,
            viewportHeight = state.viewportHeight,
            targetAspect = targetAspect,
            padding = paddingPx,
        )
    }
    val bitmap = state.previewBitmap
    val baseScale = remember(bitmap, frame) {
        if (bitmap != null && frame != null) {
            coverScale(bitmap.width, bitmap.height, frame.width, frame.height)
        } else {
            1f
        }
    }

    BackHandler {
        if (!state.isProcessing) onCancel()
    }

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            CropEditorTopBar(
                confirmEnabled = bitmap != null && frame != null &&
                    !state.isLoading && !state.isProcessing,
                isProcessing = state.isProcessing,
                onBack = onCancel,
                onConfirm = {
                    session.confirmCrop(
                        frame = frame,
                        imageWidth = bitmap?.width ?: 0,
                        imageHeight = bitmap?.height ?: 0,
                        baseScale = baseScale,
                        onCropComplete = { encoded, rectPx ->
                            onCropComplete(
                                encoded.base64Png,
                                encoded.image,
                                rectPx.toAndroidCropRect(),
                            )
                        },
                        formatError = { detail ->
                            msgErrorWithDetail.format(detail ?: msgUnknownError)
                        },
                    )
                },
            )
        },
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
        ) {
            if (bitmap != null && frame != null) {
                CropEditorCanvas(
                    bitmap = bitmap,
                    frame = frame,
                    baseScale = baseScale,
                    zoom = state.zoom,
                    panX = state.panX,
                    panY = state.panY,
                    accentColor = accentColor,
                    onViewportSizeChanged = { size ->
                        session.onViewportSizeChanged(size.width, size.height)
                    },
                    onTransformGesture = { centroid, panChange, gestureZoom ->
                        session.onTransformGesture(
                            centroidX = centroid.x,
                            centroidY = centroid.y,
                            panChangeX = panChange.x,
                            panChangeY = panChange.y,
                            gestureZoom = gestureZoom,
                            imageWidth = bitmap.width,
                            imageHeight = bitmap.height,
                            baseScale = baseScale,
                            frame = frame,
                        )
                    },
                )
                CropEditorZoomControls(
                    zoom = state.zoom,
                    onResetView = session::resetView,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                )
            } else {
                CropEditorViewportPlaceholder(
                    isLoading = state.isLoading,
                    onViewportSizeChanged = { size ->
                        session.onViewportSizeChanged(size.width, size.height)
                    },
                )
            }

            CropEditorProcessingOverlay(visible = state.isProcessing)

            CropEditorHint(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .align(Alignment.BottomCenter),
            )

            CropEditorErrorOverlay(message = state.errorMessage)
        }
    }
}
