package io.github.xororz.localdream.ui.screens.upscale

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Why a decoded upscale source was rejected before entering the preview. */
enum class UpscaleImageRejection { UNREADABLE, TOO_LARGE }

/**
 * Shared picker / gallery-preload validation: missing dimensions mean the
 * decode failed, otherwise the flavor pixel budget decides.
 */
fun upscaleImageRejection(
    width: Int?,
    height: Int?,
    enforceMaxPixels: Boolean,
): UpscaleImageRejection? = when {
    width == null || height == null -> UpscaleImageRejection.UNREADABLE

    exceedsUpscaleInputBudget(width = width, height = height, enforceMaxPixels = enforceMaxPixels) ->
        UpscaleImageRejection.TOO_LARGE

    else -> null
}

/** Decodes a picker URI off the main thread; null when the stream cannot be decoded. */
suspend fun decodeUpscaleImage(context: Context, uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
    context.contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream)
    }
}

/**
 * Decodes the gallery-preloaded source off the main thread and applies the same
 * pixel-budget check and error reporting as the picker path.
 */
suspend fun applyInitialUpscaleImage(
    holder: UpscaleSessionStateHolder,
    initialImagePath: String,
    enforceMaxPixels: Boolean,
    tooLargeMessage: (width: Int, height: Int) -> String,
    unreadableMessage: String,
) {
    val file = File(initialImagePath)
    val bitmap = withContext(Dispatchers.IO) {
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }
    if (bitmap == null) {
        holder.showError(unreadableMessage)
        return
    }
    val rejection = upscaleImageRejection(
        width = bitmap.width,
        height = bitmap.height,
        enforceMaxPixels = enforceMaxPixels,
    )
    if (rejection == UpscaleImageRejection.TOO_LARGE) {
        holder.showError(tooLargeMessage(bitmap.width, bitmap.height))
    } else {
        holder.applySelectedImage(Uri.fromFile(file), bitmap)
    }
}
