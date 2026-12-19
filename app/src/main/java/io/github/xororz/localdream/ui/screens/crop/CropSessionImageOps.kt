package io.github.xororz.localdream.ui.screens.crop

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Rect as AndroidRect
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Decodes the crop source off the main thread, capping its long side. */
suspend fun decodeCropSource(
    context: Context,
    imageUri: Uri,
): Bitmap? = withContext(Dispatchers.IO) {
    try {
        ImageDecoder.decodeBitmap(
            ImageDecoder.createSource(context.contentResolver, imageUri),
        ) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val target = computeCropDecodeTarget(
                sourceWidth = info.size.width,
                sourceHeight = info.size.height,
            )
            if (target.shouldResize) {
                decoder.setTargetSize(target.width, target.height)
            }
        }
    } catch (e: Exception) {
        null
    }
}

/** Crops the working bitmap to [rectPx] and encodes the result as PNG Base64. */
suspend fun encodeCropPng(
    bitmap: Bitmap,
    rectPx: CropRectPx,
): CropEncodedImage<Bitmap> = withContext(Dispatchers.Default) {
    val crop = Bitmap.createBitmap(
        bitmap,
        rectPx.left,
        rectPx.top,
        rectPx.width,
        rectPx.height,
    )
    val baos = ByteArrayOutputStream()
    crop.compress(Bitmap.CompressFormat.PNG, 100, baos)
    CropEncodedImage(
        image = crop,
        base64Png = Base64.getEncoder().encodeToString(baos.toByteArray()),
    )
}

/** Maps the pure crop rectangle to the Android rect reported to the caller. */
fun CropRectPx.toAndroidCropRect(): AndroidRect = AndroidRect(
    left,
    top,
    left + width,
    top + height,
)
