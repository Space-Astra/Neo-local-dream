package io.github.xororz.localdream.ui.screens.upscale

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import io.github.xororz.localdream.service.BackendService
import io.github.xororz.localdream.ui.screens.checkBackendHealth
import io.github.xororz.localdream.ui.screens.modelrun.ULTRAFIX_PENDING_FILE
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Local upscaler runs through the shared BackendService in its
// --upscaler_mode (same lifecycle/reconcile path as host mode), so the
// screen never spawns its own process.
fun requestUpscalerStart(context: Context, modelId: String) {
    val intent = Intent(context, BackendService::class.java).apply {
        putExtra("modelId", modelId)
        putExtra("backendType", BackendService.BACKEND_TYPE_UPSCALER)
        putExtra("width", 512)
        putExtra("height", 512)
    }
    context.startForegroundService(intent)
}

fun requestUpscalerStop(context: Context) {
    val intent = Intent(context, BackendService::class.java)
        .setAction(BackendService.ACTION_STOP)
    context.startForegroundService(intent)
}

// Waits until BackendService serves this screen's upscaler process and
// /health answers (bounded by checkBackendHealth's 60s window).
suspend fun awaitLocalUpscalerReady(modelId: String): Boolean {
    var healthy = false
    checkBackendHealth(
        backendState = BackendService.backendState,
        servingModelId = BackendService.servingModelId,
        expectedModelId = modelId,
        onHealthy = { healthy = true },
        onUnhealthy = {},
    )
    return healthy
}

/** Deletes cache previews left behind by previous upscale runs. Runs on the caller's IO thread. */
fun cleanupUpscaledTempFiles(cacheDir: File) {
    try {
        cacheDir.listFiles { file ->
            isUpscaledTempFileName(file.name)
        }?.forEach { file ->
            if (file.delete()) {
                Log.d("UpscaleScreen", "Deleted temp file: ${file.name}")
            }
        }
    } catch (e: Exception) {
        Log.e("UpscaleScreen", "Failed to clean temp files", e)
    }
}

/**
 * Writes the upscaled result to a cache preview file, preserving alpha by
 * choosing PNG (otherwise JPEG 95). Returns null when the write fails.
 */
suspend fun persistUpscaledImage(cacheDir: File, bitmap: Bitmap): Uri? = withContext(Dispatchers.IO) {
    try {
        val usePng = bitmap.hasAlpha()
        val tempFile = File(
            cacheDir,
            upscaledTempFileName(System.currentTimeMillis(), usePng),
        )
        FileOutputStream(tempFile).use { out ->
            bitmap.compress(
                if (usePng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG,
                if (usePng) 100 else 95,
                out,
            )
        }
        Uri.fromFile(tempFile)
    } catch (e: Exception) {
        Log.e("UpscaleScreen", "Failed to save temp file", e)
        null
    }
}

/**
 * Stages the upscaled result in filesDir (the cache temp is cleaned on the
 * next UpscaleScreen entry) so the target run screen can pick it up as an
 * UltraFix action.
 */
suspend fun stageUltrafixResult(filesDir: File, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
    try {
        val file = File(filesDir, ULTRAFIX_PENDING_FILE)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        true
    } catch (e: Exception) {
        Log.e("UpscaleScreen", "Failed to stage UltraFix", e)
        false
    }
}
