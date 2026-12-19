package io.github.xororz.localdream.service.download

import io.github.xororz.localdream.service.DownloadTransferHelpers
import okhttp3.OkHttpClient
import okhttp3.Request

internal fun resolveDownloadRequestHeaders(
    url: String,
    hfToken: String?,
    existingBytes: Long,
): List<Pair<String, String>> = buildList {
    if (DownloadTransferHelpers.shouldAttachHfToken(url, hfToken)) {
        add("Authorization" to "Bearer $hfToken")
    }
    DownloadTransferHelpers.buildRangeHeader(existingBytes)?.let { rangeHeader ->
        add("Range" to rangeHeader)
    }
}

internal fun buildDownloadRequest(
    url: String,
    hfToken: String?,
    existingBytes: Long,
): Request {
    val builder = Request.Builder().url(url)
    resolveDownloadRequestHeaders(url, hfToken, existingBytes).forEach { (name, value) ->
        builder.header(name, value)
    }
    return builder.build()
}

internal fun queryRemoteResourceSize(
    client: OkHttpClient,
    url: String,
    hfToken: String?,
): Long {
    val builder = Request.Builder().url(url).head()
    resolveDownloadRequestHeaders(url, hfToken, existingBytes = 0L).forEach { (name, value) ->
        builder.header(name, value)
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
