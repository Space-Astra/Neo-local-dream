package io.github.xororz.localdream.service

import android.content.Context
import android.util.Log
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.storage.SharedComponentStore
import io.github.xororz.localdream.service.download.PackageDownloadExecutor
import io.github.xororz.localdream.service.download.ResumableFileDownloader
import io.github.xororz.localdream.service.download.extractZipEntries
import io.github.xororz.localdream.service.download.moveDownloadedFile
import io.github.xororz.localdream.service.download.resolveExtractTempDirName
import io.github.xororz.localdream.service.download.resolveSinglePartFileName
import io.github.xororz.localdream.service.download.resolveUpscalerStorageFileName
import io.github.xororz.localdream.service.download.verifyDownloadedFileOrThrow
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

internal interface DownloadProgressSink {
    fun onProgress(
        modelId: String,
        modelName: String,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        etaSeconds: Long,
        reusedComponents: Int,
    )

    fun onVerifying(modelName: String)
    fun onExtracting(modelId: String, modelName: String)
}

/**
 * Executes resumable single-file and multi-file DiT package downloads with
 * HTTP Range resume, streaming SHA-256 verification, and [SharedComponentStore]
 * deduplication.
 */
internal class ModelDownloadEngine(
    private val context: Context,
    client: OkHttpClient,
    private val sharedStore: SharedComponentStore,
) {
    private val fileDownloader = ResumableFileDownloader(
        client = client,
        formatDownloadError = { detail -> context.getString(R.string.error_download_failed, detail) },
    )

    private val packageDownloadExecutor = PackageDownloadExecutor(
        client = client,
        sharedStore = sharedStore,
        fileDownloader = fileDownloader,
        sha256MismatchMessage = { context.getString(R.string.download_sha256_mismatch) },
    )

    suspend fun executeTask(
        spec: DownloadTaskSpec,
        hfToken: String?,
        sink: DownloadProgressSink,
    ) {
        if (spec.modelType == ModelDownloadService.TYPE_MULTI_FILE) {
            packageDownloadExecutor.execute(
                spec = spec,
                hfToken = hfToken,
                sink = sink,
                modelsDirProvider = { ModelStorage.modelsDir(context) },
            )
            return
        }

        val tempDir = ModelStorage.tempDownloadsDir(context).apply { mkdirs() }
        val partFile = File(tempDir, resolveSinglePartFileName(spec.modelId))
        var extractTempDir: File? = null
        try {
            val estimator = EmaSpeedEstimator()
            fileDownloader.download(
                url = spec.fileUrl,
                partFile = partFile,
                modelId = spec.modelId,
                modelName = spec.modelName,
                hfToken = hfToken,
                expectedTotalBytes = -1L,
                packageOffset = 0L,
                packageTotal = 0L,
                reusedComponents = 0,
                estimator = estimator,
                sink = sink,
            )

            verifyDownloadedFileOrThrow(
                file = partFile,
                expectedSha256 = spec.expectedSha256,
                onVerifying = { sink.onVerifying(spec.modelName) },
                mismatchMessage = { context.getString(R.string.download_sha256_mismatch) },
            )

            when (spec.modelType) {
                ModelDownloadService.TYPE_SD -> {
                    if (spec.isZip) {
                        val modelDir = File(ModelStorage.modelsDir(context), spec.modelId)
                        if (modelDir.exists()) modelDir.deleteRecursively()
                        modelDir.mkdirs()

                        extractTempDir = File(tempDir, resolveExtractTempDirName(spec.modelId)).apply {
                            if (exists()) deleteRecursively()
                            mkdirs()
                        }

                        sink.onExtracting(spec.modelId, spec.modelName)
                        unzipFile(partFile, extractTempDir)

                        extractTempDir.listFiles()?.forEach { file ->
                            moveDownloadedFile(source = file, destination = File(modelDir, file.name))
                        }
                        extractTempDir.deleteRecursively()
                        extractTempDir = null
                    }
                }

                ModelDownloadService.TYPE_UPSCALER -> {
                    val upscalerDir = File(ModelStorage.modelsDir(context), spec.modelId).apply { mkdirs() }
                    val resolvedFileName = resolveUpscalerStorageFileName(
                        targetFileName = spec.targetFileName,
                        mnnFileName = Model.UPSCALER_MNN_FILE_NAME,
                        defaultFileName = Model.UPSCALER_FILE_NAME,
                    )
                    moveDownloadedFile(
                        source = partFile,
                        destination = File(upscalerDir, resolvedFileName),
                        deleteDestinationFirst = true,
                    )
                }
            }
            partFile.delete()
        } catch (e: Exception) {
            extractTempDir?.deleteRecursively()
            throw e
        }
    }

    fun discardPartialFiles(spec: DownloadTaskSpec) {
        if (spec.modelType == ModelDownloadService.TYPE_MULTI_FILE) {
            val modelDir = File(ModelStorage.modelsDir(context), spec.modelId)
            modelDir.listFiles { file -> file.isFile && file.name.endsWith(".part") }
                ?.forEach { part ->
                    if (part.delete()) Log.i(TAG, "Removed partial file ${part.name}")
                }
        } else {
            val tempDir = ModelStorage.tempDownloadsDir(context)
            File(tempDir, resolveSinglePartFileName(spec.modelId)).delete()
            File(tempDir, resolveExtractTempDirName(spec.modelId)).deleteRecursively()
        }
    }

    private suspend fun unzipFile(zipFile: File, destDir: File) = withContext(Dispatchers.IO) {
        extractZipEntries(zipFile, destDir)
    }

    companion object {
        private const val TAG = "ModelDownloadEngine"
    }
}
