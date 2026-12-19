package io.github.xororz.localdream.utils.image

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import io.github.xororz.localdream.R
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val saveSequence = AtomicLong(0L)

private fun nextSaveFilename(extension: String): String {
    val ts = System.currentTimeMillis()
    val seq = saveSequence.getAndIncrement()
    return formatImageSaveFilename(ts, seq, extension)
}

internal suspend fun saveBitmapToGallery(
    context: Context,
    bitmap: Bitmap,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    withContext(Dispatchers.IO) {
        try {
            val startTime = System.currentTimeMillis()
            Log.d(
                "SaveImage",
                "Start saving image - size: ${bitmap.width}x${bitmap.height}",
            )

            // Transparent output (notably Qwen Image 2.1) must stay PNG. Opaque
            // large images retain the existing JPEG space optimization.
            val encoding = resolveImageSaveEncoding(
                hasAlpha = bitmap.hasAlpha(),
                width = bitmap.width,
                height = bitmap.height,
            )
            val format = if (encoding.usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            Log.d("SaveImage", "Save format: ${if (encoding.usePng) "PNG" else "JPEG"}")

            val filename = nextSaveFilename(encoding.extension)
            writeBitmapToGallery(
                context = context,
                bitmap = bitmap,
                filename = filename,
                mimeType = encoding.mimeType,
                format = format,
                quality = encoding.quality,
            )

            val totalTime = System.currentTimeMillis() - startTime
            Log.d("SaveImage", "Save complete - total time: ${totalTime}ms")

            withContext(Dispatchers.Main) {
                onSuccess()
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                onError(
                    context.getString(
                        R.string.save_failed_detail,
                        e.localizedMessage ?: context.getString(R.string.unknown_error),
                    ),
                )
            }
        }
    }
}

private fun writeBitmapToGallery(
    context: Context,
    bitmap: Bitmap,
    filename: String,
    mimeType: String,
    format: Bitmap.CompressFormat,
    quality: Int,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        // Android 10 MediaStore API
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/LocalDream",
            )
        }

        val resolver = context.contentResolver
        val createUriTime = System.currentTimeMillis()
        val uri =
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                ?: throw IOException("Failed to create MediaStore entry")
        Log.d(
            "SaveImage",
            "Create URI took: ${System.currentTimeMillis() - createUriTime}ms",
        )

        val compressStartTime = System.currentTimeMillis()
        resolver.openOutputStream(uri)?.use { outputStream ->
            bitmap.compress(format, quality, outputStream)
        } ?: throw IOException("Failed to open output stream")
        Log.d(
            "SaveImage",
            "Compression and writing took: ${System.currentTimeMillis() - compressStartTime}ms",
        )
    } else {
        // Android 9
        val imagesDir = File(
            Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_PICTURES,
            ),
            "LocalDream",
        )

        if (!imagesDir.exists()) {
            imagesDir.mkdirs()
        }

        val file = File(imagesDir, filename)
        val compressStartTime = System.currentTimeMillis()
        FileOutputStream(file).use { out ->
            bitmap.compress(format, quality, out)
        }
        Log.d(
            "SaveImage",
            "Compression and writing took: ${System.currentTimeMillis() - compressStartTime}ms",
        )

        MediaScannerConnection.scanFile(
            context,
            arrayOf(file.toString()),
            arrayOf(mimeType),
            null,
        )
    }
}

internal suspend fun saveFileToGallery(
    context: Context,
    sourceFile: File,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
) {
    withContext(Dispatchers.IO) {
        try {
            val exportInfo = resolveImageFileExportInfo(sourceFile.extension)
            val filename = nextSaveFilename(exportInfo.extension)
            writeFileToGallery(
                context = context,
                sourceFile = sourceFile,
                filename = filename,
                mimeType = exportInfo.mimeType,
            )

            withContext(Dispatchers.Main) { onSuccess() }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                onError(
                    context.getString(
                        R.string.save_failed_detail,
                        e.localizedMessage ?: context.getString(R.string.unknown_error),
                    ),
                )
            }
        }
    }
}

private fun writeFileToGallery(
    context: Context,
    sourceFile: File,
    filename: String,
    mimeType: String,
) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, filename)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            put(
                MediaStore.Images.Media.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/LocalDream",
            )
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            contentValues,
        ) ?: throw IOException("Failed to create MediaStore entry")

        resolver.openOutputStream(uri)?.use { out ->
            sourceFile.inputStream().use { input -> input.copyTo(out) }
        } ?: throw IOException("Failed to open output stream")
    } else {
        val imagesDir = File(
            Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_PICTURES,
            ),
            "LocalDream",
        )
        if (!imagesDir.exists()) imagesDir.mkdirs()
        val outFile = File(imagesDir, filename)
        sourceFile.inputStream().use { input ->
            FileOutputStream(outFile).use { out -> input.copyTo(out) }
        }
        MediaScannerConnection.scanFile(
            context,
            arrayOf(outFile.toString()),
            arrayOf(mimeType),
            null,
        )
    }
}
