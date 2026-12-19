package io.github.xororz.localdream.utils.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.utils.Http
import io.github.xororz.localdream.utils.UPSCALER_NATIVE_SCALE
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

// A single upscale call covers model load + tiled inference, which can take
// minutes for large inputs.
private val upscaleClient: OkHttpClient by lazy {
    Http.client.newBuilder()
        .connectTimeout(300, TimeUnit.SECONDS)
        .writeTimeout(300, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .build()
}

internal suspend fun performUpscaleOperation(
    context: Context,
    bitmap: Bitmap,
    upscalerId: String,
    targetScale: Int,
    backendHost: String,
    remoteUpscalerPath: String?,
): Bitmap = withContext(Dispatchers.IO) {
    val totalStartTime = System.currentTimeMillis()

    val upscalerPath = remoteUpscalerPath ?: run {
        val upscalerFile = Model.resolveUpscalerFile(context, upscalerId)
            ?: throw Exception("Upscaler model file not found for: $upscalerId")
        upscalerFile.absolutePath
    }

    // Convert bitmap to RGB bytes
    val prepareStartTime = System.currentTimeMillis()
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

    val pixelBuffers = convertPixelsForUpscale(pixels, bitmap.hasAlpha())
    val rgbBytes = pixelBuffers.rgbBytes
    val alphaBytes = pixelBuffers.alphaBytes
    val hasTransparency = pixelBuffers.hasTransparency
    Log.d(
        "UpscaleBinary",
        "Prepare RGB data took: ${System.currentTimeMillis() - prepareStartTime}ms",
    )

    // Binary protocol: raw RGB in, JPEG out, metadata in headers.
    val request = Request.Builder()
        .url("http://$backendHost/upscale")
        .header("X-Image-Width", width.toString())
        .header("X-Image-Height", height.toString())
        .header("X-Upscaler-Path", upscalerPath)
        .post(rgbBytes.toRequestBody("application/octet-stream".toMediaTypeOrNull()))
        .build()

    upscaleClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
            val errorBody = response.body?.string()
            throw Exception("Upscale failed with response code: ${response.code}, error: $errorBody")
        }

        // Read JPEG binary data
        val readStartTime = System.currentTimeMillis()
        val imageBytes = response.body?.bytes() ?: throw Exception("Empty upscale response")
        Log.d(
            "UpscaleBinary",
            "Receive JPEG data took: ${System.currentTimeMillis() - readStartTime}ms, size: ${imageBytes.size / 1024}KB",
        )

        // Decode JPEG to Bitmap
        val decodeStartTime = System.currentTimeMillis()
        var resultBitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            ?: throw Exception("Failed to decode JPEG response")
        Log.d(
            "UpscaleBinary",
            "Decode JPEG took: ${System.currentTimeMillis() - decodeStartTime}ms",
        )

        val metadata = parseUpscaleResponseMetadata(
            outputWidthHeader = response.header("X-Output-Width"),
            outputHeightHeader = response.header("X-Output-Height"),
            durationMsHeader = response.header("X-Duration-Ms"),
            fallbackWidth = resultBitmap.width,
            fallbackHeight = resultBitmap.height,
        )
        val resultWidth = metadata.outputWidth
        val resultHeight = metadata.outputHeight
        val durationMs = metadata.durationMs

        Log.d("UpscaleBinary", "=== Upscale complete ===")
        Log.d("UpscaleBinary", "Server processing took: ${durationMs}ms")
        Log.d(
            "UpscaleBinary",
            "Client total time: ${System.currentTimeMillis() - totalStartTime}ms",
        )
        Log.d("UpscaleBinary", "Output size: ${resultWidth}x$resultHeight")

        // The model only runs at its native ratio; emulate a smaller scale by
        // downscaling the native result to targetScale x the source dimensions.
        val targetSize = resolveUpscaleTargetSize(
            sourceWidth = width,
            sourceHeight = height,
            targetScale = targetScale,
            nativeScale = UPSCALER_NATIVE_SCALE,
        )
        if (
            targetSize != null &&
            (resultBitmap.width != targetSize.width || resultBitmap.height != targetSize.height)
        ) {
            val scaled = Bitmap.createScaledBitmap(
                resultBitmap,
                targetSize.width,
                targetSize.height,
                true,
            )
            if (scaled != resultBitmap) {
                resultBitmap.recycle()
            }
            Log.d(
                "UpscaleBinary",
                "Resized to ${targetSize.width}x${targetSize.height} (${targetSize.scale}x)",
            )
            resultBitmap = scaled
        }

        // The neural upscalers are RGB-only. Preserve a Qwen RGBA result by
        // scaling its alpha plane separately and applying it after RGB
        // upscaling; opaque inputs keep the existing JPEG-sized memory path.
        if (hasTransparency && alphaBytes != null) {
            applyScaledAlpha(resultBitmap, alphaBytes, width, height)
        } else {
            resultBitmap
        }
    }
}
