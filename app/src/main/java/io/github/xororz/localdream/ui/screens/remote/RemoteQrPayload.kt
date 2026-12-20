package io.github.xororz.localdream.ui.screens.remote

/**
 * Host QR codes encode `host:port` (see [hostQrPayloads]). Only accept that
 * strict shape for the controller field so arbitrary QR codes (URLs, Wi-Fi
 * configs, text) never overwrite the address input.
 */
private val HOSTNAME_LABEL = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?$")
private val IPV4_ADDRESS = Regex("^(?:(?:25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)\\.){3}(?:25[0-5]|2[0-4]\\d|1\\d\\d|[1-9]?\\d)$")

/**
 * Returns the canonical `host:port` text when [raw] is a valid Local Dream
 * host payload, or null when it is anything else. Supports IPv4 or a simple
 * DNS hostname plus an explicit port in 1..65535 (the host QR always includes
 * the port, even for the default control port).
 */
internal fun parseRemoteQrPayload(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isEmpty() || trimmed.count { it == ':' } != 1) return null
    val host = trimmed.substringBefore(':')
    val portText = trimmed.substringAfter(':')
    if (portText.length !in 1..5 || portText.any { !it.isDigit() }) return null
    val port = portText.toIntOrNull() ?: return null
    if (port !in 1..65535) return null
    if (host.isEmpty() || host.length > 253) return null
    val labels = host.split('.')
    val numericOnly = host.all { it.isDigit() || it == '.' }
    val validHost = IPV4_ADDRESS.matches(host) ||
        (!numericOnly && labels.all { HOSTNAME_LABEL.matches(it) })
    if (!validHost) return null
    return "$host:$port"
}
