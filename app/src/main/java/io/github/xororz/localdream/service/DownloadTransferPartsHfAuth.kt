package io.github.xororz.localdream.service

import java.net.URI
import java.util.Locale

private val ALLOWED_HF_HOSTS = setOf(
    "huggingface.co",
    "hf.co",
    "hf-mirror.com",
)

internal fun shouldAttachHfAuthToken(url: String, token: String?): Boolean {
    if (token.isNullOrBlank()) return false
    return runCatching {
        val uri = URI(url)
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        ALLOWED_HF_HOSTS.any { allowed -> host == allowed || host.endsWith(".$allowed") }
    }.getOrDefault(false)
}
