package io.github.xororz.localdream.ui.screens.modelrun

import android.content.Context
import android.graphics.ImageDecoder
import android.net.Uri
import io.github.xororz.localdream.ui.screens.bitmapToBase64Jpeg

/**
 * Decodes one picked native-edit reference: software bitmap, optionally
 * downscaled to about one megapixel, encoded as quality-95 JPEG. Reference
 * conditioning is VAE-encoded rather than pasted back pixel-for-pixel, so
 * high-quality JPEG keeps the payloads small without visible cost.
 */
internal fun decodeRunCleanupReference(
    context: Context,
    uri: Uri,
): EditReferenceSelection {
    val source = ImageDecoder.createSource(context.contentResolver, uri)
    val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        val target = planRunCleanupReferenceDownscale(
            width = info.size.width,
            height = info.size.height,
        )
        if (target != null) {
            decoder.setTargetSize(target.width, target.height)
        }
    }
    return EditReferenceSelection(
        uri = uri,
        bitmap = bitmap,
        base64 = bitmapToBase64Jpeg(bitmap, 95),
    )
}
