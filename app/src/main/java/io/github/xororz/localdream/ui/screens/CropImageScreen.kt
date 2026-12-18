package io.github.xororz.localdream.ui.screens

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.xororz.localdream.R
import io.github.xororz.localdream.ui.screens.crop.clampCropPan
import io.github.xororz.localdream.ui.screens.crop.computeCropFrame
import io.github.xororz.localdream.ui.screens.crop.computeCropRectPx
import io.github.xororz.localdream.ui.screens.crop.coverScale
import java.io.ByteArrayOutputStream
import java.util.Base64
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_CROP_SOURCE_SIDE = 4096
private const val MIN_CROP_ZOOM = 1f
private const val MAX_CROP_ZOOM = 4f

/**
 * Self-contained crop screen (no third-party crop state inspected via
 * reflection). The source image is decoded once into a working bitmap capped
 * at [MAX_CROP_SOURCE_SIDE] on the long side; a fixed-aspect frame stays
 * centered while the image is panned/zoomed underneath it. Confirming maps the
 * frame back to source pixels with the pure helpers in
 * `ui/screens/crop/CropGeometry.kt`, crops the bitmap there and reports the
 * exact integer crop rectangle alongside the cropped PNG.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }

    val targetAspect = if (width > 0 && height > 0) {
        width.toFloat() / height.toFloat()
    } else {
        1f
    }
    val paddingPx = with(density) { 16.dp.toPx() }

    LaunchedEffect(imageUri) {
        isLoading = true
        errorMessage = null
        val decoded = withContext(Dispatchers.IO) {
            try {
                ImageDecoder.decodeBitmap(
                    ImageDecoder.createSource(context.contentResolver, imageUri),
                ) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val sourceWidth = info.size.width
                    val sourceHeight = info.size.height
                    val longSide = maxOf(sourceWidth, sourceHeight)
                    if (longSide > MAX_CROP_SOURCE_SIDE) {
                        val ratio = MAX_CROP_SOURCE_SIDE.toFloat() / longSide
                        decoder.setTargetSize(
                            (sourceWidth * ratio).roundToInt().coerceAtLeast(1),
                            (sourceHeight * ratio).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } catch (e: Exception) {
                null
            }
        }
        if (decoded == null) {
            errorMessage = msgErrorWithDetail.format(msgUnknownError)
        } else {
            previewBitmap = decoded
            zoom = 1f
            pan = Offset.Zero
        }
        isLoading = false
    }

    val frame = remember(viewportSize, targetAspect, paddingPx) {
        if (viewportSize.width > 0 && viewportSize.height > 0) {
            computeCropFrame(
                viewportWidth = viewportSize.width.toFloat(),
                viewportHeight = viewportSize.height.toFloat(),
                targetAspect = targetAspect,
                padding = paddingPx,
            )
        } else {
            null
        }
    }
    val bitmap = previewBitmap
    val baseScale = remember(bitmap, frame) {
        if (bitmap != null && frame != null) {
            coverScale(bitmap.width, bitmap.height, frame.width, frame.height)
        } else {
            1f
        }
    }

    fun confirmCrop() {
        val bmp = previewBitmap ?: return
        val activeFrame = frame ?: return
        if (isProcessing) return
        isProcessing = true
        coroutineScope.launch {
            try {
                val rectPx = computeCropRectPx(
                    imageWidth = bmp.width,
                    imageHeight = bmp.height,
                    frame = activeFrame,
                    baseScale = baseScale,
                    zoom = zoom,
                    panX = pan.x,
                    panY = pan.y,
                )
                val (cropped, payload) = withContext(Dispatchers.Default) {
                    val crop = Bitmap.createBitmap(
                        bmp,
                        rectPx.left,
                        rectPx.top,
                        rectPx.width,
                        rectPx.height,
                    )
                    val baos = ByteArrayOutputStream()
                    crop.compress(Bitmap.CompressFormat.PNG, 100, baos)
                    crop to Base64.getEncoder().encodeToString(baos.toByteArray())
                }
                onCropComplete(
                    payload,
                    cropped,
                    AndroidRect(
                        rectPx.left,
                        rectPx.top,
                        rectPx.left + rectPx.width,
                        rectPx.top + rectPx.height,
                    ),
                )
            } catch (e: Exception) {
                errorMessage = msgErrorWithDetail.format(e.message ?: msgUnknownError)
            } finally {
                isProcessing = false
            }
        }
    }

    BackHandler {
        if (!isProcessing) onCancel()
    }

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.crop_image)) },
                navigationIcon = {
                    IconButton(onClick = onCancel, enabled = !isProcessing) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = { confirmCrop() },
                        enabled = bitmap != null && frame != null && !isLoading && !isProcessing,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = stringResource(R.string.draw_select),
                        )
                    }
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
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { viewportSize = it.size }
                        .pointerInput(bitmap, frame, baseScale) {
                            detectTransformGestures { centroid, panChange, gestureZoom, _ ->
                                val oldZoom = zoom
                                val newZoom = (oldZoom * gestureZoom)
                                    .coerceIn(MIN_CROP_ZOOM, MAX_CROP_ZOOM)
                                val actualZoomChange = newZoom / oldZoom
                                val scaledW = bitmap.width * baseScale * newZoom
                                val scaledH = bitmap.height * baseScale * newZoom
                                val focusX = centroid.x - frame.centerX
                                val focusY = centroid.y - frame.centerY
                                val newPanX = clampCropPan(
                                    pan.x + panChange.x + (focusX - pan.x) * (1f - actualZoomChange),
                                    scaledW,
                                    frame.width,
                                )
                                val newPanY = clampCropPan(
                                    pan.y + panChange.y + (focusY - pan.y) * (1f - actualZoomChange),
                                    scaledH,
                                    frame.height,
                                )
                                zoom = newZoom
                                pan = if (newZoom <= MIN_CROP_ZOOM + 1e-4f) {
                                    Offset.Zero
                                } else {
                                    Offset(newPanX, newPanY)
                                }
                            }
                        },
                ) {
                    val effective = baseScale * zoom
                    val scaledW = bitmap.width * effective
                    val scaledH = bitmap.height * effective
                    val originX = frame.centerX - scaledW / 2f + pan.x
                    val originY = frame.centerY - scaledH / 2f + pan.y
                    drawImage(
                        image = bitmap.asImageBitmap(),
                        dstOffset = IntOffset(originX.roundToInt(), originY.roundToInt()),
                        dstSize = IntSize(
                            scaledW.roundToInt().coerceAtLeast(1),
                            scaledH.roundToInt().coerceAtLeast(1),
                        ),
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

                Column(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallFloatingActionButton(
                        onClick = {
                            zoom = 1f
                            pan = Offset.Zero
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = stringResource(R.string.upscale_reset_view),
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = MaterialTheme.shapes.small,
                        contentColor = Color.White,
                    ) {
                        Text(
                            text = "${(zoom * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            } else {
                // The viewport must still be measured while the image decodes
                // (or when it failed) so a successful decode has a frame ready.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { viewportSize = it.size },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isLoading) {
                        ContainedLoadingIndicator()
                    }
                }
            }

            if (isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ContainedLoadingIndicator()
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .align(Alignment.BottomCenter),
            ) {
                Text(
                    text = stringResource(R.string.crop_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            errorMessage?.let { error ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    ) {
                        Text(
                            text = error,
                            modifier = Modifier.padding(16.dp),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                    }
                }
            }
        }
    }
}
