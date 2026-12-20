package io.github.xororz.localdream.ui.screens.remote

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.xororz.localdream.data.RemoteConnectResult
import io.github.xororz.localdream.data.SavedRemoteHost
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Whether the controller connect button accepts the current input. */
fun canSubmitRemoteConnect(hostInput: String, connecting: Boolean): Boolean = !connecting && hostInput.isNotBlank()

/** The host field is trimmed before the repository parses host[:port]. */
fun normalizeRemoteHostInput(hostInput: String): String = hostInput.trim()

/** Display form ("host:port") shared by the connected summary and saved hosts. */
fun formatRemoteHostEndpoint(host: String, port: Int): String = "$host:$port"

/** UI state of the controller connect form and its recent-host shortcuts. */
@Immutable
data class RemoteConnectUiState(
    val hostInput: String = "",
    val connecting: Boolean = false,
    val connectFailed: Boolean = false,
    val recentHosts: List<SavedRemoteHost> = emptyList(),
) {
    val canConnect: Boolean
        get() = canSubmitRemoteConnect(hostInput, connecting)
}

/**
 * Owns the controller-side connect form: host input, in-flight flag, inline
 * failure and recent hosts. Network and storage work are injected so the state
 * transitions stay JVM-testable.
 */
@Stable
class RemoteConnectStateHolder(
    private val scope: CoroutineScope,
    private val connectAction: suspend (String) -> RemoteConnectResult,
    private val loadRecentHosts: () -> List<SavedRemoteHost>,
    private val removeRecentHostFromStore: (SavedRemoteHost) -> List<SavedRemoteHost>,
) {
    var state by mutableStateOf(
        RemoteConnectUiState(recentHosts = loadRecentHosts()),
    )
        private set

    fun onHostInputChange(value: String) {
        state = state.copy(hostInput = value)
    }

    /** Fills the field from a saved host and dismisses any stale failure. */
    fun selectRecentHost(saved: SavedRemoteHost) {
        state = state.copy(
            hostInput = saved.inputText,
            connectFailed = false,
        )
    }

    fun removeRecentHost(saved: SavedRemoteHost) {
        state = state.copy(recentHosts = removeRecentHostFromStore(saved))
    }

    /**
     * Fills the host field from a scanned host QR payload (`host:port`).
     * Returns false and leaves the form untouched for any other QR content.
     */
    fun applyScannedHost(raw: String): Boolean {
        val payload = parseRemoteQrPayload(raw) ?: return false
        state = state.copy(hostInput = payload, connectFailed = false)
        return true
    }

    /**
     * Attempts a connection to the trimmed input. [onConnected] runs on
     * success (toast + back navigation); an unreachable host surfaces the
     * inline failure and leaves the input in place.
     */
    fun connect(onConnected: (String) -> Unit = {}) {
        val snapshot = state
        if (!snapshot.canConnect) return
        state = snapshot.copy(connecting = true, connectFailed = false)
        scope.launch {
            val result = connectAction(normalizeRemoteHostInput(snapshot.hostInput))
            state = state.copy(connecting = false)
            when (result) {
                is RemoteConnectResult.Success -> onConnected(result.deviceName)
                is RemoteConnectResult.Unreachable -> state = state.copy(connectFailed = true)
            }
        }
    }
}
