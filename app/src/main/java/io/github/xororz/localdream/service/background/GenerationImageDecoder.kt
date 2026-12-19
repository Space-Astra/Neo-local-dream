package io.github.xororz.localdream.service.background

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import androidx.core.graphics.createBitmap
import java.io.IOException
import java.util.Base64

internal class GenerationImageDecoder(
    private val bitmapFactory: (Int, Int) -> Bitmap = { width, height -> createBitmap(width, height) },
    private val byteArrayDecoder: (ByteArray) -> Bitmap? = { bytes ->
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    },
) {
    // Reused across progress previews: with the diffusion process shown every
    // step would otherwise allocate a fresh width*height IntArray (4 MB at 1024x1024).
    private val previewPixels = PreviewPixelBuffer()

    fun decodePreview(
        base64: String,
        format: String,
        effectiveWidth: Int,
        effectiveHeight: Int,
    ): Bitmap? {
        if (base64.isEmpty()) return null
        return try {
            val imageBytes = Base64.getDecoder().decode(base64)
            if (format == "raw") {
                // Progress previews are cropped to (effectiveWidth, effectiveHeight)
                // by the backend so the SDXL aspect-pad path doesn't ship the 1024
                // canvas every step.
                val pixels = previewPixels.pixelsFor(effectiveWidth, effectiveHeight)
                GenerationImageCodec.rgbBytesToPixels(imageBytes, pixels)
                bitmapFactory(effectiveWidth, effectiveHeight).also {
                    it.setPixels(
                        pixels,
                        0,
                        effectiveWidth,
                        0,
                        0,
                        effectiveWidth,
                        effectiveHeight,
                    )
                }
            } else {
                // jpeg/png: native decode.
                byteArrayDecoder(imageBytes)
            }
        } catch (e: Exception) {
            Log.e("BgGenService", "Failed to decode intermediate image", e)
            null
        }
    }

    fun decodeComplete(event: GenerationStreamEvent.Complete): Bitmap {
        if (event.image.isEmpty()) {
            throw IOException("no image data")
        }
        val imageBytes = Base64.getDecoder().decode(event.image)
        if (event.format != "raw") {
            return byteArrayDecoder(imageBytes) ?: throw IOException("Failed to decode result image")
        }
        GenerationImageCodec.validateRawResult(
            channels = event.channels,
            width = event.width,
            height = event.height,
            decodedSize = imageBytes.size,
        )
        val pixels = IntArray(event.width * event.height)
        if (event.channels == 4) {
            GenerationImageCodec.rgbaBytesToPixels(imageBytes, pixels)
        } else {
            GenerationImageCodec.rgbBytesToPixels(imageBytes, pixels)
        }
        return bitmapFactory(event.width, event.height).also {
            it.setPixels(
                pixels,
                0,
                event.width,
                0,
                0,
                event.width,
                event.height,
            )
            it.setHasAlpha(event.channels == 4)
        }
    }
}
