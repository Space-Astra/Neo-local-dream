package io.github.xororz.localdream.data

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.core.content.edit
import io.github.xororz.localdream.remote.RemoteProtocol

/** A host that was connected successfully before, remembered for quick re-entry. */
@Immutable
data class SavedRemoteHost(
    val host: String,
    val port: Int,
    val deviceName: String,
    val lastConnectedAt: Long,
) {
    /** What the host field expects: bare IP unless a non-default port was used. */
    val inputText: String
        get() = if (port == RemoteProtocol.CONTROL_PORT) host else "$host:$port"
}

const val MAX_REMOTE_HOST_HISTORY = 8

/**
 * Puts [entry] at the head of [existing] (newest first), replacing any older
 * record for the same host:port, and caps the list at [maxEntries].
 */
fun mergeRecentRemoteHost(
    existing: List<SavedRemoteHost>,
    entry: SavedRemoteHost,
    maxEntries: Int = MAX_REMOTE_HOST_HISTORY,
): List<SavedRemoteHost> {
    val deduped = existing.filterNot { it.host == entry.host && it.port == entry.port }
    return (listOf(entry) + deduped).take(maxEntries.coerceAtLeast(1))
}

private fun escapeHostField(value: String): String = buildString {
    for (ch in value) {
        when (ch) {
            '\\' -> append("\\\\")
            '\t' -> append("\\t")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            else -> append(ch)
        }
    }
}

private fun unescapeHostField(value: String): String = buildString {
    var i = 0
    while (i < value.length) {
        val ch = value[i]
        if (ch == '\\' && i + 1 < value.length) {
            when (val next = value[i + 1]) {
                't' -> append('\t')
                'n' -> append('\n')
                'r' -> append('\r')
                '\\' -> append('\\')
                else -> append(next)
            }
            i += 2
        } else {
            append(ch)
            i++
        }
    }
}

fun encodeSavedRemoteHosts(hosts: List<SavedRemoteHost>): String = hosts.joinToString("\n") { host ->
    listOf(
        escapeHostField(host.host),
        host.port.toString(),
        escapeHostField(host.deviceName),
        host.lastConnectedAt.toString(),
    ).joinToString("\t")
}

fun decodeSavedRemoteHosts(raw: String): List<SavedRemoteHost> {
    if (raw.isBlank()) return emptyList()
    return raw.split('\n').mapNotNull { line ->
        val parts = line.split('\t')
        if (parts.size != 4) return@mapNotNull null
        val port = parts[1].toIntOrNull() ?: return@mapNotNull null
        val timestamp = parts[3].toLongOrNull() ?: return@mapNotNull null
        val host = unescapeHostField(parts[0]).trim()
        if (host.isEmpty()) return@mapNotNull null
        SavedRemoteHost(
            host = host,
            port = port,
            deviceName = unescapeHostField(parts[2]).ifBlank { host },
            lastConnectedAt = timestamp,
        )
    }
}

/** SharedPreferences-backed list of successfully connected hosts. */
class RemoteHostHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_FILE, Context.MODE_PRIVATE)

    fun load(): List<SavedRemoteHost> = decodeSavedRemoteHosts(prefs.getString(KEY_HOSTS, null).orEmpty())

    fun record(
        host: String,
        port: Int,
        deviceName: String,
        timestamp: Long = System.currentTimeMillis(),
    ): List<SavedRemoteHost> {
        val updated = mergeRecentRemoteHost(
            existing = load(),
            entry = SavedRemoteHost(
                host = host.trim(),
                port = port,
                deviceName = deviceName.ifBlank { host.trim() },
                lastConnectedAt = timestamp,
            ),
        )
        prefs.edit { putString(KEY_HOSTS, encodeSavedRemoteHosts(updated)) }
        return updated
    }

    fun remove(entry: SavedRemoteHost): List<SavedRemoteHost> {
        val updated = load().filterNot { it.host == entry.host && it.port == entry.port }
        prefs.edit { putString(KEY_HOSTS, encodeSavedRemoteHosts(updated)) }
        return updated
    }

    private companion object {
        const val PREFS_FILE = "remote_host_history"
        const val KEY_HOSTS = "hosts"
    }
}
