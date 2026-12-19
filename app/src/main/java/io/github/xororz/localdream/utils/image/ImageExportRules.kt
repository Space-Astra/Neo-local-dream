package io.github.xororz.localdream.utils.image

internal data class ImageSaveEncoding(
    val usePng: Boolean,
    val extension: String,
    val mimeType: String,
    val quality: Int,
)

internal fun resolveImageSaveEncoding(hasAlpha: Boolean, width: Int, height: Int): ImageSaveEncoding {
    val isLargeImage = width > 1024 || height > 1024
    val usePng = hasAlpha || !isLargeImage
    return ImageSaveEncoding(
        usePng = usePng,
        extension = if (usePng) "png" else "jpg",
        mimeType = if (usePng) "image/png" else "image/jpeg",
        quality = if (usePng) 100 else 95,
    )
}

internal data class ImageFileExportInfo(
    val extension: String,
    val mimeType: String,
)

internal fun resolveImageFileExportInfo(rawExtension: String): ImageFileExportInfo {
    val extension = rawExtension.lowercase().ifEmpty { "png" }
    val mimeType = when (extension) {
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "image/*"
    }
    return ImageFileExportInfo(extension = extension, mimeType = mimeType)
}

internal fun formatImageSaveFilename(timestampMs: Long, sequence: Long, extension: String): String = "generated_image_${timestampMs}_$sequence.$extension"
