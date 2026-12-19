package io.github.xororz.localdream.utils

import android.content.Context
import android.graphics.Bitmap
import io.github.xororz.localdream.service.BackgroundGenerationService
import io.github.xororz.localdream.ui.screens.GenerationParameters
import io.github.xororz.localdream.utils.image.decodeSampledBitmapFile
import io.github.xororz.localdream.utils.image.performUpscaleOperation
import io.github.xororz.localdream.utils.image.resolveInSampleSize
import io.github.xororz.localdream.utils.image.saveBitmapToGallery
import io.github.xororz.localdream.utils.image.saveFileToGallery
import io.github.xororz.localdream.utils.image.sendImageReport
import java.io.File

// The upscaler models are fixed 4x; smaller target scales are produced by
// downscaling the native result on the client.
const val UPSCALER_NATIVE_SCALE = 4

// Upper bound for decoding preview bitmaps into hardware-accelerated Canvas.
// Keeps 4K/8K upscaled results under GPU texture limits and avoids OOM spikes.
const val MAX_DISPLAY_BITMAP_DIMENSION = 2048

internal fun calculateInSampleSize(rawWidth: Int, rawHeight: Int, maxDimension: Int): Int = resolveInSampleSize(rawWidth, rawHeight, maxDimension)

/**
 * Decodes [path] bounded by [maxDimension] on its longest edge so full-screen
 * previews of 4K+ upscaled/UltraFix outputs stay well within JVM heap and
 * hardware Canvas texture limits.
 */
fun decodeSampledBitmapForDisplay(
    path: String,
    maxDimension: Int = MAX_DISPLAY_BITMAP_DIMENSION,
): Bitmap? = decodeSampledBitmapFile(path, maxDimension)

/**
 * Upscales [bitmap] with the model identified by [upscalerId].
 *
 * The backend always emits a [UPSCALER_NATIVE_SCALE]x result. When [targetScale]
 * is smaller, the result is downscaled to [targetScale]x of the source on the
 * client, since the model itself only runs at its native ratio.
 *
 * In connected-device mode, [backendHost] points at the host's generation
 * port and [remoteUpscalerPath] is the weight file's path on the HOST's
 * filesystem (from its catalog); the native /upscale endpoint loads whatever
 * X-Upscaler-Path names on the machine it runs on.
 */
suspend fun performUpscale(
    context: Context,
    bitmap: Bitmap,
    upscalerId: String,
    targetScale: Int = UPSCALER_NATIVE_SCALE,
    backendHost: String = BackgroundGenerationService.LOCAL_BACKEND_HOST,
    remoteUpscalerPath: String? = null,
): Bitmap = performUpscaleOperation(
    context = context,
    bitmap = bitmap,
    upscalerId = upscalerId,
    targetScale = targetScale,
    backendHost = backendHost,
    remoteUpscalerPath = remoteUpscalerPath,
)

suspend fun reportImage(
    bitmap: Bitmap,
    modelName: String,
    params: GenerationParameters,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    sendImageReport(bitmap, modelName, params, onSuccess, onError)
}

suspend fun saveImage(
    context: Context,
    bitmap: Bitmap,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    saveBitmapToGallery(context, bitmap, onSuccess, onError)
}

/**
 * Copies a pre-encoded image file (PNG/JPEG) into the Pictures/LocalDream gallery
 * folder without decoding + re-encoding. Used for batch-saving history items
 * where the source file is already in the format we want to export.
 */
suspend fun saveImageFromFile(
    context: Context,
    sourceFile: File,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    saveFileToGallery(context, sourceFile, onSuccess, onError)
}
