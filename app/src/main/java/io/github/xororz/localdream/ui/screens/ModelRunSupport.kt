package io.github.xororz.localdream.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import io.github.xororz.localdream.data.DitResolution
import io.github.xororz.localdream.data.GenerationMode
import io.github.xororz.localdream.remote.RemoteApiClient
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.ui.screens.modelrun.aspectRatioFromSize
import io.github.xororz.localdream.ui.screens.modelrun.aspectTargetSize
import io.github.xororz.localdream.ui.screens.modelrun.awaitBackendHealth
import io.github.xororz.localdream.ui.screens.modelrun.awaitRemoteBackendHealth
import io.github.xororz.localdream.ui.screens.modelrun.composeDrawingLayers
import io.github.xororz.localdream.ui.screens.modelrun.denoiseStrengthForTargetSteps
import io.github.xororz.localdream.ui.screens.modelrun.drawFeatheredInpaintPatch
import io.github.xororz.localdream.ui.screens.modelrun.drawOverlayBitmap
import io.github.xororz.localdream.ui.screens.modelrun.encodeBitmapAsBase64Jpeg
import io.github.xororz.localdream.ui.screens.modelrun.encodeBitmapAsBase64Png
import io.github.xororz.localdream.ui.screens.modelrun.padBitmapOntoCanvas
import io.github.xororz.localdream.ui.screens.modelrun.requestPromptTokenization
import io.github.xororz.localdream.ui.screens.modelrun.resolveDefaultGenerationSize
import io.github.xororz.localdream.ui.screens.modelrun.snapInpaintCropBounds
import kotlinx.coroutines.flow.StateFlow

internal fun checkStoragePermission(context: Context): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    true // Android 10
} else {
    ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.WRITE_EXTERNAL_STORAGE,
    ) == PackageManager.PERMISSION_GRANTED
}

internal data class TokenizeResult(val count: Int, val maxLength: Int, val overflowOffset: Int)

internal suspend fun tokenizePromptRequest(
    text: String,
    backendHost: String = BackgroundGenerationService.LOCAL_BACKEND_HOST,
): TokenizeResult? = requestPromptTokenization(text, backendHost)

internal suspend fun checkBackendHealth(
    backendState: StateFlow<BackendService.BackendState>,
    servingModelId: StateFlow<String?>,
    expectedModelId: String,
    onHealthy: () -> Unit,
    onUnhealthy: () -> Unit,
) = awaitBackendHealth(backendState, servingModelId, expectedModelId, onHealthy, onUnhealthy)

/**
 * Remote counterpart of [checkBackendHealth]: waits until the host device's
 * backend is serving [expectedModelId] at exactly [expectedWidth] x
 * [expectedHeight] and its generation port answers /health. The resolution
 * match matters: the host may still be serving the same model at an older
 * resolution when the check starts (the /select that switches it races this
 * poll), and declaring Ready then would send generations to the wrong patch.
 */
internal suspend fun checkRemoteBackendHealth(
    client: RemoteApiClient,
    expectedModelId: String,
    expectedWidth: Int,
    expectedHeight: Int,
    onHealthy: () -> Unit,
    onUnhealthy: () -> Unit,
) = awaitRemoteBackendHealth(client, expectedModelId, expectedWidth, expectedHeight, onHealthy, onUnhealthy)

/**
 * For a fixed-1024-canvas model (SDXL / Anima) with a non-1:1 aspectRatio,
 * returns the centered (target_w, target_h) region inside the 1024x1024
 * generation canvas. The longest side is forced to canvasMax (1024), the
 * shortest side is scaled by the ratio and aligned down to a multiple of 8.
 * Returns null in all other cases (non-fixed-canvas, 1:1, malformed), meaning
 * "no padding, use canvas size directly."
 */
fun computeAspectTargetSize(
    usesFixedCanvas: Boolean,
    aspectRatio: String,
    canvasMax: Int = 1024,
): Pair<Int, Int>? = aspectTargetSize(usesFixedCanvas, aspectRatio, canvasMax)

/**
 * Width and height a DiT model will actually run, snapped to
 * [DitResolution.SIZE_STEP].
 */
const val DIT_MIN_SIZE = DitResolution.MIN_SIZE
const val DIT_MAX_SIZE = DitResolution.MAX_SIZE
const val DIT_SIZE_STEP = DitResolution.SIZE_STEP

/** Slider positions between DIT_MIN_SIZE and DIT_MAX_SIZE, exclusive of both. */
const val DIT_SIZE_STEPS = DitResolution.SLIDER_STEPS

fun snapDitSize(value: Float): Int = DitResolution.snap(value)

/**
 * GCD-reduces (width, height) into a "W:H" aspect-ratio string.
 * Used by reproduce/import paths to recover an aspect from a recorded result size.
 */
fun inferAspectRatioString(width: Int, height: Int): String = aspectRatioFromSize(width, height)

/**
 * Pads `src` (already at targetW x targetH) into a canvas of size canvasW x canvasH
 * with a centered placement and black borders. If src already matches canvas size,
 * returns the source unchanged.
 */
fun padBitmapToCanvas(src: Bitmap, canvasW: Int, canvasH: Int): Bitmap = padBitmapOntoCanvas(src, canvasW, canvasH)

/** Snap before decoding the crop so generation and stitching use the same pixels. */
internal fun snapInpaintCropRect(rect: Rect, imageWidth: Int, imageHeight: Int, tolerance: Int): Rect = snapInpaintCropBounds(rect, imageWidth, imageHeight, tolerance)

internal fun mergeDrawingLayers(previous: Bitmap?, drawing: Bitmap): Bitmap = composeDrawingLayers(previous, drawing)

internal fun drawImageOverlay(target: Bitmap, drawing: Bitmap, crop: Rect) = drawOverlayBitmap(target, drawing, crop)

/**
 * Draws an inpaint result [patch] onto [target] at ([left], [top]).
 *
 * When [mask] has painted pixels the patch is feather-blended so no
 * rectangular seam appears; otherwise falls back to an opaque paste.
 * [mask] may be any size; it is scaled to the patch's aspect space.
 */
internal fun drawInpaintPatch(target: Bitmap, patch: Bitmap, mask: Bitmap?, left: Int, top: Int) = drawFeatheredInpaintPatch(target, patch, mask, left, top)

/**
 * PNG-compresses the bitmap (lossless; the quality argument is ignored by the
 * PNG encoder) and returns it as a base64 string for backend upload.
 *
 * Uploads must stay lossless: inpaint pastes the unmasked region of the
 * uploaded base image verbatim into the final result (laplacian blend), so
 * any compression artifacts would survive into the output. Masks need exact
 * pixel values anyway.
 */
internal fun bitmapToBase64Png(bitmap: Bitmap): String = encodeBitmapAsBase64Png(bitmap)

/**
 * JPEG-compresses the bitmap for backend upload. Unlike inpaint uploads
 * (which must stay lossless because unmasked pixels are pasted back into the
 * result verbatim), an ultrafix base image has every pixel re-encoded through
 * the VAE and renoised, so JPEG artifacts at this quality are immaterial,
 * while PNG-encoding a 4x-class image would take several seconds and tens
 * of MB.
 */
internal fun bitmapToBase64Jpeg(bitmap: Bitmap, quality: Int = 95): String = encodeBitmapAsBase64Jpeg(bitmap, quality)

/** Default generation canvas side length for a model class. */
internal fun defaultGenerationSize(
    usesFixedCanvas: Boolean,
    runOnCpu: Boolean,
    isDit: Boolean = false,
): Int = resolveDefaultGenerationSize(usesFixedCanvas, runOnCpu, isDit)

/**
 * Maps a target UltraFix denoise-step count to the denoise_strength the backend
 * needs to run exactly that many steps.
 *
 * The backend derives its start step as floor(steps * (1 - strength)) and then
 * runs (steps - start) denoising steps. Solving for a result of [denoiseSteps]
 * and aiming at the midpoint of the target integer interval gives
 * strength = (denoiseSteps - 0.5) / totalSteps: the half-step offset keeps the
 * backend's float product safely inside the right interval, so rounding error
 * (e.g. a 0.40001 that a naive ceil() would push to the next step) can never tip
 * it across an integer boundary. [denoiseSteps] is clamped to [0, totalSteps];
 * 0 collapses to the backend's minimum since it never runs zero steps.
 */
internal fun ultrafixDenoiseStrength(denoiseSteps: Int, totalSteps: Int): Float = denoiseStrengthForTargetSteps(denoiseSteps, totalSteps)

@Immutable
data class GenerationParameters(
    val steps: Int,
    val cfg: Float,
    val seed: Long?,
    val prompt: String,
    val negativePrompt: String,
    val generationTime: String?,
    val width: Int,
    val height: Int,
    val runOnCpu: Boolean,
    val denoiseStrength: Float = 0.6f,
    val useOpenCL: Boolean = false,
    val scheduler: String = "dpm",
    val mode: GenerationMode = GenerationMode.UNKNOWN,
)
