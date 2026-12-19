package io.github.xororz.localdream.ui.screens.crop

import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

const val MAX_CROP_SOURCE_SIDE = 4096
const val MIN_CROP_ZOOM = 1f
const val MAX_CROP_ZOOM = 4f

/** Target size for the working bitmap decoded from the crop source. */
data class CropDecodeTarget(
    val width: Int,
    val height: Int,
    val shouldResize: Boolean,
)

/** Rounded destination bounds for drawing the image under the crop frame. */
data class CropDrawMetrics(
    val dstX: Int,
    val dstY: Int,
    val dstWidth: Int,
    val dstHeight: Int,
)

/** User zoom/pan applied to the preview in viewport pixels. */
data class CropViewTransform(
    val zoom: Float = MIN_CROP_ZOOM,
    val panX: Float = 0f,
    val panY: Float = 0f,
)

/** Cropped bitmap plus its Base64-encoded PNG payload. */
data class CropEncodedImage<TImage>(
    val image: TImage,
    val base64Png: String,
)

/**
 * Immutable snapshot of the crop screen: the decoded preview, loading and
 * processing flags, error text, measured viewport and current zoom/pan.
 * [TImage] keeps the holder independent of Android bitmap types for JVM tests.
 */
data class CropSessionState<TImage>(
    val previewBitmap: TImage? = null,
    val isLoading: Boolean = true,
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val viewportWidth: Int = 0,
    val viewportHeight: Int = 0,
    val zoom: Float = MIN_CROP_ZOOM,
    val panX: Float = 0f,
    val panY: Float = 0f,
)

/** Target aspect ratio for the crop frame, defaulting to square for invalid sizes. */
fun resolveCropTargetAspect(width: Int, height: Int): Float = if (width > 0 && height > 0) {
    width.toFloat() / height.toFloat()
} else {
    1f
}

/** Frame for the measured viewport, or null until a non-empty layout arrives. */
fun computeCropViewportFrame(
    viewportWidth: Int,
    viewportHeight: Int,
    targetAspect: Float,
    padding: Float,
): CropFrame? = if (viewportWidth > 0 && viewportHeight > 0) {
    computeCropFrame(
        viewportWidth = viewportWidth.toFloat(),
        viewportHeight = viewportHeight.toFloat(),
        targetAspect = targetAspect,
        padding = padding,
    )
} else {
    null
}

/**
 * Decoded working-bitmap size: sources with a long side over [maxSide] are
 * scaled down proportionally and rounded, never collapsing below 1x1.
 */
fun computeCropDecodeTarget(
    sourceWidth: Int,
    sourceHeight: Int,
    maxSide: Int = MAX_CROP_SOURCE_SIDE,
): CropDecodeTarget {
    val longSide = maxOf(sourceWidth, sourceHeight)
    return if (longSide > maxSide) {
        val ratio = maxSide.toFloat() / longSide
        CropDecodeTarget(
            width = (sourceWidth * ratio).roundToInt().coerceAtLeast(1),
            height = (sourceHeight * ratio).roundToInt().coerceAtLeast(1),
            shouldResize = true,
        )
    } else {
        CropDecodeTarget(width = sourceWidth, height = sourceHeight, shouldResize = false)
    }
}

/** Whole-number percentage shown by the zoom badge. */
fun cropZoomPercent(zoom: Float): Int = (zoom * 100).roundToInt()

/**
 * Focal-point pinch/pan update for the preview: clamps zoom, keeps the image
 * covering the fixed frame and drops pan when fully zoomed out.
 */
fun computeCropTransformGesture(
    currentZoom: Float,
    currentPanX: Float,
    currentPanY: Float,
    centroidX: Float,
    centroidY: Float,
    panChangeX: Float,
    panChangeY: Float,
    gestureZoom: Float,
    imageWidth: Int,
    imageHeight: Int,
    baseScale: Float,
    frame: CropFrame,
): CropViewTransform {
    val oldZoom = currentZoom
    val newZoom = (oldZoom * gestureZoom).coerceIn(MIN_CROP_ZOOM, MAX_CROP_ZOOM)
    val actualZoomChange = newZoom / oldZoom
    val scaledW = imageWidth * baseScale * newZoom
    val scaledH = imageHeight * baseScale * newZoom
    val focusX = centroidX - frame.centerX
    val focusY = centroidY - frame.centerY
    val newPanX = clampCropPan(
        currentPanX + panChangeX + (focusX - currentPanX) * (1f - actualZoomChange),
        scaledW,
        frame.width,
    )
    val newPanY = clampCropPan(
        currentPanY + panChangeY + (focusY - currentPanY) * (1f - actualZoomChange),
        scaledH,
        frame.height,
    )
    return if (newZoom <= MIN_CROP_ZOOM + 1e-4f) {
        CropViewTransform(zoom = newZoom, panX = 0f, panY = 0f)
    } else {
        CropViewTransform(zoom = newZoom, panX = newPanX, panY = newPanY)
    }
}

/** Rounded destination bounds for the scaled preview image. */
fun computeCropDrawMetrics(
    imageWidth: Int,
    imageHeight: Int,
    frame: CropFrame,
    baseScale: Float,
    zoom: Float,
    panX: Float,
    panY: Float,
): CropDrawMetrics {
    val effective = baseScale * zoom
    val scaledW = imageWidth * effective
    val scaledH = imageHeight * effective
    val originX = frame.centerX - scaledW / 2f + panX
    val originY = frame.centerY - scaledH / 2f + panY
    return CropDrawMetrics(
        dstX = originX.roundToInt(),
        dstY = originY.roundToInt(),
        dstWidth = scaledW.roundToInt().coerceAtLeast(1),
        dstHeight = scaledH.roundToInt().coerceAtLeast(1),
    )
}

/**
 * Owns the crop screen's state transitions and confirm/encode orchestration.
 * Android decoding and PNG encoding stay behind [encodeCrop], and snapshots
 * are reported through [onStateChanged] so the holder itself stays plain JVM
 * code with no Android or Compose state dependency.
 */
class CropSessionStateHolder<TImage>(
    private val scope: CoroutineScope,
    private val encodeCrop: suspend (TImage, CropRectPx) -> CropEncodedImage<TImage>,
    private val onStateChanged: (CropSessionState<TImage>) -> Unit = {},
) {
    var state: CropSessionState<TImage> = CropSessionState()
        private set

    private fun updateState(next: CropSessionState<TImage>) {
        state = next
        onStateChanged(next)
    }

    fun beginDecode() {
        updateState(state.copy(isLoading = true, errorMessage = null))
    }

    fun onDecodeSuccess(bitmap: TImage) {
        updateState(
            state.copy(
                previewBitmap = bitmap,
                isLoading = false,
                zoom = MIN_CROP_ZOOM,
                panX = 0f,
                panY = 0f,
            ),
        )
    }

    fun onDecodeFailed(message: String) {
        updateState(state.copy(isLoading = false, errorMessage = message))
    }

    fun onViewportSizeChanged(width: Int, height: Int) {
        updateState(state.copy(viewportWidth = width, viewportHeight = height))
    }

    fun onTransformGesture(
        centroidX: Float,
        centroidY: Float,
        panChangeX: Float,
        panChangeY: Float,
        gestureZoom: Float,
        imageWidth: Int,
        imageHeight: Int,
        baseScale: Float,
        frame: CropFrame,
    ) {
        val update = computeCropTransformGesture(
            currentZoom = state.zoom,
            currentPanX = state.panX,
            currentPanY = state.panY,
            centroidX = centroidX,
            centroidY = centroidY,
            panChangeX = panChangeX,
            panChangeY = panChangeY,
            gestureZoom = gestureZoom,
            imageWidth = imageWidth,
            imageHeight = imageHeight,
            baseScale = baseScale,
            frame = frame,
        )
        updateState(state.copy(zoom = update.zoom, panX = update.panX, panY = update.panY))
    }

    fun resetView() {
        updateState(state.copy(zoom = MIN_CROP_ZOOM, panX = 0f, panY = 0f))
    }

    fun confirmCrop(
        frame: CropFrame?,
        imageWidth: Int,
        imageHeight: Int,
        baseScale: Float,
        onCropComplete: (CropEncodedImage<TImage>, CropRectPx) -> Unit,
        formatError: (String?) -> String,
    ) {
        val bitmap = state.previewBitmap ?: return
        val activeFrame = frame ?: return
        if (state.isProcessing) return
        updateState(state.copy(isProcessing = true))
        scope.launch {
            try {
                val rectPx = computeCropRectPx(
                    imageWidth = imageWidth,
                    imageHeight = imageHeight,
                    frame = activeFrame,
                    baseScale = baseScale,
                    zoom = state.zoom,
                    panX = state.panX,
                    panY = state.panY,
                )
                val encoded = encodeCrop(bitmap, rectPx)
                onCropComplete(encoded, rectPx)
            } catch (e: Exception) {
                updateState(state.copy(errorMessage = formatError(e.message)))
            } finally {
                updateState(state.copy(isProcessing = false))
            }
        }
    }
}
