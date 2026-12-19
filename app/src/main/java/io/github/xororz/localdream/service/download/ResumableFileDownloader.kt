package io.github.xororz.localdream.service.download

import android.util.Log
import io.github.xororz.localdream.service.DownloadProgressSink
import io.github.xororz.localdream.service.DownloadTransferHelpers
import io.github.xororz.localdream.service.EmaSpeedEstimator
import java.io.File
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

internal class ResumableFileDownloader(
    private val client: OkHttpClient,
    private val formatDownloadError: (String) -> String,
) {
    suspend fun download(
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
        val request = buildDownloadRequest(url, hfToken, existingBytes)

        var shouldRetryFromZero = false
        client.newCall(request).execute().use { response ->
            val body = response.body
            val contentLength = body?.contentLength() ?: -1L
            val decision = DownloadTransferHelpers.evaluateRangeResponse(
                httpCode = response.code,
                existingBytes = existingBytes,
                contentLength = contentLength,
                contentRangeHeader = response.header("Content-Range"),
                expectedTotalBytes = expectedTotalBytes,
            )
            when (val plan = planDownloadResponse(decision, allowResetRetry, response.code)) {
                is DownloadResponsePlan.AlreadyComplete -> {
                    Log.i(TAG, "Partial file already complete at ${plan.totalBytes} bytes: ${partFile.name}")
                    return@use
                }

                DownloadResponsePlan.RetryFromZero -> {
                    partFile.delete()
                    shouldRetryFromZero = true
                    return@use
                }

                is DownloadResponsePlan.RejectReset -> {
                    throw IOException(formatDownloadError(plan.httpCode.toString()))
                }

                is DownloadResponsePlan.HttpError -> {
                    throw IOException(formatDownloadError(plan.code.toString()))
                }

                is DownloadResponsePlan.Stream -> {
                    val responseBody = body ?: throw IOException("Response body is null")
                    streamDownloadBody(
                        input = responseBody.byteStream(),
                        partFile = partFile,
                        append = plan.append,
                        startOffset = plan.startOffset,
                        finalFileBytes = plan.expectedFinalBytes,
                        packageOffset = packageOffset,
                        packageTotal = packageTotal,
                        modelId = modelId,
                        modelName = modelName,
                        reusedComponents = reusedComponents,
                        estimator = estimator,
                        sink = sink,
                        mismatchMessage = { downloaded, finalBytes ->
                            formatDownloadError("$downloaded/$finalBytes")
                        },
                    )
                }
            }
        }

        if (shouldRetryFromZero) {
            download(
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

    companion object {
        private const val TAG = "ModelDownloadEngine"
    }
}
