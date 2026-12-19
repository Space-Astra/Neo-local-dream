package io.github.xororz.localdream.data.model

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Immutable
import io.github.xororz.localdream.service.ModelDownloadService

@Immutable
data class UpscalerModel(
    val id: String,
    val name: String,
    val description: String,
    val baseUrl: String,
    val fileUri: String,
    val isDownloaded: Boolean = false,
    val isCustom: Boolean = false,
    val fileName: String = UpscalerFiles.BIN_FILE_NAME,
    val sha256: String? = null,
    val isFromRemoteCatalog: Boolean = false,
) {
    val isMnn: Boolean get() = fileName.endsWith(".mnn", ignoreCase = true)

    fun startDownload(context: Context) {
        if (isCustom || fileUri.isEmpty()) return
        val intent = Intent(context, ModelDownloadService::class.java).apply {
            action = ModelDownloadService.ACTION_START_DOWNLOAD
            putExtra(ModelDownloadService.EXTRA_MODEL_ID, id)
            putExtra(ModelDownloadService.EXTRA_MODEL_NAME, name)
            putExtra(ModelDownloadService.EXTRA_FILE_URL, "${baseUrl.removeSuffix("/")}/$fileUri")
            putExtra(ModelDownloadService.EXTRA_IS_ZIP, false)
            putExtra(ModelDownloadService.EXTRA_MODEL_TYPE, ModelDownloadService.TYPE_UPSCALER)
            putExtra(ModelDownloadService.EXTRA_TARGET_FILE_NAME, fileName)
            if (!sha256.isNullOrBlank()) {
                putExtra(ModelDownloadService.EXTRA_EXPECTED_SHA256, sha256)
            }
        }

        context.startForegroundService(intent)
    }
}
