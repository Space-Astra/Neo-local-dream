package io.github.xororz.localdream.service.download

import android.util.Log
import io.github.xororz.localdream.data.storage.MaterializeResult
import io.github.xororz.localdream.data.storage.SharedComponentStore
import io.github.xororz.localdream.service.DownloadFileEntry
import io.github.xororz.localdream.service.DownloadProgressSink
import io.github.xororz.localdream.service.DownloadTaskSpec
import io.github.xororz.localdream.service.DownloadTransferHelpers
import io.github.xororz.localdream.service.EmaSpeedEstimator
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

internal class PackageDownloadExecutor(
    private val client: OkHttpClient,
    private val sharedStore: SharedComponentStore,
    private val fileDownloader: ResumableFileDownloader,
    private val sha256MismatchMessage: () -> String,
) {
    suspend fun execute(
        spec: DownloadTaskSpec,
        hfToken: String?,
        sink: DownloadProgressSink,
        modelsDirProvider: () -> File,
    ) = withContext(Dispatchers.IO) {
        require(spec.fileEntries.isNotEmpty()) { "empty package file list" }
        val modelsDir = modelsDirProvider()
        val modelDir = File(modelsDir, spec.modelId).apply { mkdirs() }
        val base = spec.fileUrl.removeSuffix("/")

        val sizes = spec.fileEntries.associate { entry ->
            entry.remote to queryRemoteResourceSize(client, "$base/${entry.remote}", hfToken)
        }
        val totalBytes = resolvePackageTotalBytes(sizes.values)
        var completedBytes = 0L
        var reusedCount = 0
        val estimator = EmaSpeedEstimator()

        for (entry in spec.fileEntries) {
            val dest = File(modelDir, entry.local)
            val expected = sizes[entry.remote] ?: -1L

            if (isPackageFileAlreadyComplete(dest.isFile, dest.length(), expected)) {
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
                ) ?: tryAdoptSiblingComponent(
                    modelsDir = modelsDir,
                    entry = entry,
                    targetModelId = spec.modelId,
                    targetDest = dest,
                    expectedSize = expected,
                )

                if (materialized != null) {
                    reusedCount++
                    completedBytes += resolveCompletedBytes(expected, dest.length())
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

            val part = File(modelDir, resolvePackagePartFileName(entry.local))
            fileDownloader.download(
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
            verifyDownloadedFileOrThrow(
                file = part,
                expectedSha256 = entry.sha256,
                onVerifying = { sink.onVerifying(spec.modelName) },
                mismatchMessage = sha256MismatchMessage,
            )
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
                moveDownloadedFile(
                    source = part,
                    destination = dest,
                    deleteDestinationFirst = true,
                )
            }
            completedBytes += resolveCompletedBytes(expected, dest.length())
        }

        if (!spec.markerFile.isNullOrEmpty()) {
            File(modelDir, spec.markerFile).createNewFile()
        }
    }

    private fun tryAdoptSiblingComponent(
        modelsDir: File,
        entry: DownloadFileEntry,
        targetModelId: String,
        targetDest: File,
        expectedSize: Long,
    ): MaterializeResult? {
        val sharedKey = entry.sharedKey ?: return null
        if (expectedSize <= 0L) return null
        val siblingDir = modelsDir.listFiles()?.firstOrNull { dir ->
            val candidate = File(dir, entry.local)
            isAdoptableSiblingCandidate(
                directoryName = dir.name,
                targetModelId = targetModelId,
                isDirectory = dir.isDirectory,
                fileIsFile = candidate.isFile,
                fileSize = candidate.length(),
                expectedSize = expectedSize,
            )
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

    companion object {
        private const val TAG = "ModelDownloadEngine"
    }
}
