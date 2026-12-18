package io.github.xororz.localdream.ui.screens.models

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Writes captured logs to Downloads/LocalDream and returns a display path, or
 * null when saving failed.
 */
internal suspend fun saveCapturedLogs(context: Context, logs: String): String? = withContext(Dispatchers.IO) {
    try {
        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)
            .format(Date())
        val filename = "local_dream_log_$timestamp.log"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, filename)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(
                    MediaStore.Downloads.RELATIVE_PATH,
                    Environment.DIRECTORY_DOWNLOADS + "/LocalDream",
                )
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                values,
            ) ?: throw java.io.IOException("MediaStore insert failed")
            resolver.openOutputStream(uri)?.use { out ->
                out.write(logs.toByteArray(Charsets.UTF_8))
            } ?: throw java.io.IOException("openOutputStream failed")
            "Downloads/LocalDream/$filename"
        } else {
            val dir = File(
                Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS,
                ),
                "LocalDream",
            )
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, filename)
            FileOutputStream(file).use { out ->
                out.write(logs.toByteArray(Charsets.UTF_8))
            }
            file.absolutePath
        }
    } catch (e: Exception) {
        Log.e("LogCapture", "save failed", e)
        null
    }
}
