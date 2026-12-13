package io.github.xororz.localdream.service

import android.content.Context
import android.util.Log
import io.github.xororz.localdream.R
import io.github.xororz.localdream.data.Model
import io.github.xororz.localdream.data.ModelStorage
import io.github.xororz.localdream.data.storage.MaterializeResult
import io.github.xororz.localdream.data.storage.SharedComponentStore
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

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
    private val client: OkHttpClient,
    private val sharedStore: SharedComponentStore,
) {
    suspend fun executeTask(
        spec: DownloadTaskSpec,
        hfToken: String?,
        sink: DownloadProgressSink,
    ) {
        if (spec.modelType == ModelDownloadService.TYPE_MULTI_FILE) {
            downloadPackageFiles(spec, hfToken, sink)
            return
        }

        val tempDir = ModelStorage.tempDownloadsDir(context).apply { mkdirs() }
        val partFile = File(tempDir, "${spec.modelId}.part")
        var extractTempDir: File? = null
        try {
            val estimator = EmaSpeedEstimator()
            downloadSingleFileResumable(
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

            if (!spec.expectedSha256.isNullOrBlank()) {
                sink.onVerifying(spec.modelName)
                if (!DownloadTransferHelpers.verifyFileSha256(partFile, spec.expectedSha256)) {
                    partFile.delete()
                    throw IOException(context.getString(R.string.download_sha256_mismatch))
                }
            }

            when (spec.modelType) {
                ModelDownloadService.TYPE_SD -> {
                    if (spec.isZip) {
                        val modelDir = File(ModelStorage.modelsDir(context), spec.modelId)
                        if (modelDir.exists()) modelDir.deleteRecursively()
                        modelDir.mkdirs()

                        extractTempDir = File(tempDir, "${spec.modelId}_extract").apply {
                            if (exists()) deleteRecursively()
                            mkdirs()
                        }

                        sink.onExtracting(spec.modelId, spec.modelName)
                        unzipFile(partFile, extractTempDir)

                        extractTempDir.listFiles()?.forEach { file ->
                            val dest = File(modelDir, file.name)
                            if (!file.renameTo(dest)) {
                                file.copyTo(dest, overwrite = true)
                                file.delete()
                            }
                        }
                        extractTempDir.deleteRecursively()
                        extractTempDir = null
                    }
                }

                ModelDownloadService.TYPE_UPSCALER -> {
                    val upscalerDir = File(ModelStorage.modelsDir(context), spec.modelId).apply { mkdirs() }
                    val resolvedFileName = if (spec.targetFileName == Model.UPSCALER_MNN_FILE_NAME) {
                        Model.UPSCALER_MNN_FILE_NAME
                    } else {
                        Model.UPSCALER_FILE_NAME
                    }
                    val targetFile = File(upscalerDir, resolvedFileName)
                    if (targetFile.exists()) targetFile.delete()
                    if (!partFile.renameTo(targetFile)) {
                        partFile.copyTo(targetFile, overwrite = true)
                    }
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
            File(tempDir, "${spec.modelId}.part").delete()
            File(tempDir, "${spec.modelId}_extract").deleteRecursively()
        }
    }

    private suspend fun downloadPackageFiles(
        spec: DownloadTaskSpec,
        hfToken: String?,
        sink: DownloadProgressSink,
    ) = withContext(Dispatchers.IO) {
        require(spec.fileEntries.isNotEmpty()) { "empty package file list" }
        val modelDir = File(ModelStorage.modelsDir(context), spec.modelId).apply { mkdirs() }
        val base = spec.fileUrl.removeSuffix("/")

        val sizes = spec.fileEntries.associate { entry ->
            entry.remote to remoteSize("$base/${entry.remote}", hfToken)
        }
        val totalBytes = sizes.values.sumOf { it.coerceAtLeast(0L) }
        var completedBytes = 0L
        var reusedCount = 0
        val estimator = EmaSpeedEstimator()

        for (entry in spec.fileEntries) {
            val dest = File(modelDir, entry.local)
            val expected = sizes[entry.remote] ?: -1L

            if (dest.isFile && expected > 0L && dest.length() == expected) {
                completedBytes += expected
                Log.i(TAG, "Package file already complete: ${entry.local}")
                sink.onProgress(
                    spec.modelId,
                    spec.modelName,
                    completedBytes,
                    totalBytes,
                    0L,
                    -1L,
                    reusedCount,
                )
                continue
            }

            if (!entry.sharedKey.isNullOrBlank()) {
                val materialized = sharedStore.materializeIntoModel(
                    sharedKey = entry.sharedKey,
                    modelId = spec.modelId,
                    targetFile = dest,
                    expectedSize = expected,
                    expectedSha256 = entry.sha256,
                ) ?: tryAdoptSiblingComponent(entry, spec.modelId, dest, expected)

                if (materialized != null) {
                    reusedCount++
                    completedBytes += if (expected > 0L) expected else dest.length()
                    Log.i(
                        TAG,
                        "Reused shared component ${entry.sharedKey} (${materialized.linkMode}) for ${spec.modelId}",
                    )
                    sink.onProgress(
                        spec.modelId,
                        spec.modelName,
                        completedBytes,
                        totalBytes,
                        0L,
                        -1L,
                        reusedCount,
                    )
                    continue
                }
            }

            val part = File(modelDir, "${entry.local}.part")
            downloadSingleFileResumable(
                url = "$base/${entry.remote}",
                partFile = part,
                modelId = spec.modelId,
                modelName = spec.modelName,
                hfToken = hfToken,
                expectedTotalBytes = expected,
                packageOffset = completedBytes,
                packageTotal = totalBytes,
                reusedComponents = reusedCount,
                estimator = estimator,
                sink = sink,
            )

            if (!entry.sha256.isNullOrBlank()) {
                sink.onVerifying(spec.modelName)
                if (!DownloadTransferHelpers.verifyFileSha256(part, entry.sha256)) {
                    part.delete()
                    throw IOException(context.getString(R.string.download_sha256_mismatch))
                }
            }

            if (!entry.sharedKey.isNullOrBlank()) {
                sharedStore.ingestFromDownloadedFile(
                    sharedKey = entry.sharedKey,
                    fileName = entry.local,
                    sourceRemote = entry.remote,
                    sha256 = entry.sha256,
                    downloadedFile = part,
                    modelId = spec.modelId,
                    targetFile = dest,
                )
            } else {
                if (dest.exists()) dest.delete()
                if (!part.renameTo(dest)) {
                    part.copyTo(dest, overwrite = true)
                    part.delete()
                }
            }
            completedBytes += if (expected > 0L) expected else dest.length()
        }

        if (!spec.markerFile.isNullOrEmpty()) {
            File(modelDir, spec.markerFile).createNewFile()
        }
    }

    private fun tryAdoptSiblingComponent(
        entry: DownloadFileEntry,
        targetModelId: String,
        targetDest: File,
        expectedSize: Long,
    ): MaterializeResult? {
        val sharedKey = entry.sharedKey ?: return null
        if (expectedSize <= 0L) return null
        val modelsDir = ModelStorage.modelsDir(context)
        val siblingDir = modelsDir.listFiles()?.firstOrNull { dir ->
            dir.isDirectory &&
                dir.name != targetModelId &&
                File(dir, entry.local).let { it.isFile && it.length() == expectedSize }
        } ?: return null
        val siblingFile = File(siblingDir, entry.local)
        if (!DownloadTransferHelpers.verifyFileSha256(siblingFile, entry.sha256)) return null
        sharedStore.adoptExistingModelFile(
            sharedKey = sharedKey,
            fileName = entry.local,
            sourceRemote = entry.remote,
            existingModelFile = siblingFile,
            existingModelId = siblingDir.name,
        ) ?: return null
        return sharedStore.materializeIntoModel(
            sharedKey = sharedKey,
            modelId = targetModelId,
            targetFile = targetDest,
            expectedSize = expectedSize,
            expectedSha256 = entry.sha256,
        )
    }

    private suspend fun downloadSingleFileResumable(
        url: String,
        partFile: File,
        modelId: String,
        modelName: String,
        hfToken: String?,
        expectedTotalBytes: Long,
        packageOffset: Long,
        packageTotal: Long,
        reusedComponents: Int,
        estimator: EmaSpeedEstimator,
        sink: DownloadProgressSink,
        allowResetRetry: Boolean = true,
    ): Unit = withContext(Dispatchers.IO) {
        partFile.parentFile?.mkdirs()
        val existingBytes = if (partFile.isFile) partFile.length() else 0L

        val requestBuilder = Request.Builder().url(url)
        if (DownloadTransferHelpers.shouldAttachHfToken(url, hfToken)) {
            requestBuilder.header("Authorization", "Bearer $hfToken")
        }
        DownloadTransferHelpers.buildRangeHeader(existingBytes)?.let { rangeHeader ->
            requestBuilder.header("Range", rangeHeader)
        }

        var shouldRetryFromZero = false
        client.newCall(requestBuilder.build()).execute().use { response ->
            val body = response.body
            val contentLength = body?.contentLength() ?: -1L
            val decision = DownloadTransferHelpers.evaluateRangeResponse(
                httpCode = response.code,
                existingBytes = existingBytes,
                contentLength = contentLength,
                contentRangeHeader = response.header("Content-Range"),
                expectedTotalBytes = expectedTotalBytes,
            )

            when (decision) {
                is RangeDecision.AlreadyComplete -> {
                    Log.i(TAG, "Partial file already complete at ${decision.totalBytes} bytes: ${partFile.name}")
                    return@use
                }

                is RangeDecision.ResetAndRetry -> {
                    if (!allowResetRetry) {
                        throw IOException(context.getString(R.string.error_download_failed, response.code.toString()))
                    }
                    partFile.delete()
                    shouldRetryFromZero = true
                    return@use
                }

                is RangeDecision.HttpError -> {
                    throw IOException(context.getString(R.string.error_download_failed, decision.code.toString()))
                }

                is RangeDecision.AppendFrom, is RangeDecision.OverwriteFromZero -> {
                    val responseBody = body ?: throw IOException("Response body is null")
                    val append = decision is RangeDecision.AppendFrom
                    val startOffset = if (decision is RangeDecision.AppendFrom) decision.offset else 0L
                    val finalFileBytes = when (decision) {
                        is RangeDecision.AppendFrom -> decision.expectedFinalBytes
                        is RangeDecision.OverwriteFromZero -> decision.expectedFinalBytes
                        else -> -1L
                    }

                    var downloadedFileBytes = startOffset
                    var lastUiUpdateMs = 0L
                    estimator.reset(initialBytes = packageOffset + startOffset, nowMs = System.currentTimeMillis())

                    BufferedOutputStream(FileOutputStream(partFile, append), 64 * 1024).use { output ->
                        responseBody.byteStream().buffered(64 * 1024).use { input ->
                            val buffer = ByteArray(64 * 1024)
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                output.write(buffer, 0, n)
                                downloadedFileBytes += n

                                val now = System.currentTimeMillis()
                                val reportedDone = packageOffset + downloadedFileBytes
                                val reportedTotal = if (packageTotal > 0L) packageTotal else finalFileBytes
                                if (now - lastUiUpdateMs >= 400L ||
                                    (finalFileBytes > 0L && downloadedFileBytes == finalFileBytes)
                                ) {
                                    lastUiUpdateMs = now
                                    val speed = estimator.sample(reportedDone, now)
                                    val eta = estimator.estimateEtaSeconds(reportedDone, reportedTotal)
                                    sink.onProgress(
                                        modelId = modelId,
                                        modelName = modelName,
                                        downloadedBytes = reportedDone,
                                        totalBytes = reportedTotal,
                                        speedBytesPerSec = speed,
                                        etaSeconds = eta,
                                        reusedComponents = reusedComponents,
                                    )
                                }
                            }
                        }
                    }

                    if (finalFileBytes > 0L && downloadedFileBytes != finalFileBytes) {
                        throw IOException(
                            context.getString(R.string.error_download_failed, "$downloadedFileBytes/$finalFileBytes"),
                        )
                    }
                }
            }
        }

        if (shouldRetryFromZero) {
            downloadSingleFileResumable(
                url = url,
                partFile = partFile,
                modelId = modelId,
                modelName = modelName,
                hfToken = hfToken,
                expectedTotalBytes = expectedTotalBytes,
                packageOffset = packageOffset,
                packageTotal = packageTotal,
                reusedComponents = reusedComponents,
                estimator = estimator,
                sink = sink,
                allowResetRetry = false,
            )
        }
    }

    private fun remoteSize(url: String, hfToken: String?): Long {
        val builder = Request.Builder().url(url).head()
        if (DownloadTransferHelpers.shouldAttachHfToken(url, hfToken)) {
            builder.header("Authorization", "Bearer $hfToken")
        }
        return runCatching {
            client.newCall(builder.build()).execute().use { response ->
                if (response.isSuccessful) {
                    response.header("Content-Length")?.toLongOrNull() ?: -1L
                } else {
                    -1L
                }
            }
        }.getOrDefault(-1L)
    }

    private suspend fun unzipFile(zipFile: File, destDir: File) = withContext(Dispatchers.IO) {
        ZipInputStream(zipFile.inputStream().buffered()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val fileName = entry.name.substringAfterLast('/')
                    if (fileName.isNotEmpty() && !fileName.startsWith(".") && !fileName.startsWith("__MACOSX")) {
                        val file = File(destDir, fileName)
                        BufferedOutputStream(FileOutputStream(file)).use { output ->
                            zis.copyTo(output)
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
    }

    companion object {
        private const val TAG = "ModelDownloadEngine"
    }
}
