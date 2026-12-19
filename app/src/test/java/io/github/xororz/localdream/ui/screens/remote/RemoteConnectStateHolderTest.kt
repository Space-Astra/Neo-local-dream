package io.github.xororz.localdream.ui.screens.remote

import io.github.xororz.localdream.data.RemoteConnectResult
import io.github.xororz.localdream.data.SavedRemoteHost
import io.github.xororz.localdream.remote.RemoteProtocol
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteConnectStateHolderTest {
    private fun savedHost(
        host: String = "192.168.1.10",
        port: Int = RemoteProtocol.CONTROL_PORT,
        name: String = host,
        at: Long = 1000L,
    ) = SavedRemoteHost(host = host, port = port, deviceName = name, lastConnectedAt = at)

    @Test
    fun canSubmitRemoteConnect_requiresNonBlankInputAndIdleState() {
        assertFalse(canSubmitRemoteConnect(hostInput = "", connecting = false))
        assertFalse(canSubmitRemoteConnect(hostInput = "   \t", connecting = false))
        assertTrue(canSubmitRemoteConnect(hostInput = "192.168.1.10", connecting = false))
        assertTrue(canSubmitRemoteConnect(hostInput = " 192.168.1.10 ", connecting = false))
        assertFalse(canSubmitRemoteConnect(hostInput = "192.168.1.10", connecting = true))
    }

    @Test
    fun normalizeRemoteHostInput_trimsSurroundingWhitespaceOnly() {
        assertEquals("192.168.1.10:9000", normalizeRemoteHostInput("  192.168.1.10:9000 \t\n"))
        assertEquals("192.168.1.10", normalizeRemoteHostInput("192.168.1.10"))
        assertEquals("", normalizeRemoteHostInput("   "))
    }

    @Test
    fun formatRemoteHostEndpoint_alwaysIncludesPort() {
        assertEquals("192.168.1.10:8808", formatRemoteHostEndpoint("192.168.1.10", 8808))
        assertEquals("desk.local:9000", formatRemoteHostEndpoint("desk.local", 9000))
    }

    @Test
    fun uiState_derivesCanConnectFromInputAndConnecting() {
        assertFalse(RemoteConnectUiState().canConnect)
        assertFalse(RemoteConnectUiState(hostInput = "   ").canConnect)
        assertTrue(RemoteConnectUiState(hostInput = "host").canConnect)
        assertFalse(RemoteConnectUiState(hostInput = "host", connecting = true).canConnect)
    }

    @Test
    fun holder_loadsRecentHostsOnceOnCreation() = runBlocking {
        val hosts = listOf(savedHost(host = "192.168.1.10"), savedHost(host = "192.168.1.11"))
        var loads = 0
        val holder = RemoteConnectStateHolder(
            scope = this,
            connectAction = { RemoteConnectResult.Unreachable },
            loadRecentHosts = {
                loads++
                hosts
            },
            removeRecentHostFromStore = { emptyList() },
        )
        assertEquals(1, loads)
        assertEquals(hosts, holder.state.recentHosts)
        assertTrue(holder.state.hostInput.isEmpty())
        assertFalse(holder.state.connecting)
        assertFalse(holder.state.connectFailed)
    }

    @Test
    fun holder_removeRecentHost_appliesStoreResultAndKeepsFormState() = runBlocking {
        val phone = savedHost(host = "192.168.1.10", name = "Phone")
        val desk = savedHost(host = "192.168.1.11", name = "Desk")
        val removed = mutableListOf<SavedRemoteHost>()
        val holder = RemoteConnectStateHolder(
            scope = this,
            connectAction = { RemoteConnectResult.Unreachable },
            loadRecentHosts = { listOf(phone, desk) },
            removeRecentHostFromStore = { entry ->
                removed += entry
                listOf(desk)
            },
        )
        holder.onHostInputChange("192.168.1.12")

        holder.removeRecentHost(phone)

        assertEquals(listOf(phone), removed)
        assertEquals(listOf(desk), holder.state.recentHosts)
        assertEquals("192.168.1.12", holder.state.hostInput)
    }

    @Test
    fun holder_connect_trimsInputAndReportsSuccess() = runBlocking {
        val connectedInputs = mutableListOf<String>()
        val successNames = mutableListOf<String>()
        val holder = RemoteConnectStateHolder(
            scope = this,
            connectAction = { input ->
                connectedInputs += input
                RemoteConnectResult.Success("Living Room PC")
            },
            loadRecentHosts = { emptyList() },
            removeRecentHostFromStore = { emptyList() },
        )
        holder.onHostInputChange("  192.168.1.30:9000  ")

        holder.connect { deviceName -> successNames += deviceName }

        assertTrue(holder.state.connecting)
        assertFalse(holder.state.canConnect)
        assertEquals(emptyList<String>(), connectedInputs)

        yield()

        assertEquals(listOf("192.168.1.30:9000"), connectedInputs)
        assertEquals(listOf("Living Room PC"), successNames)
        assertFalse(holder.state.connecting)
        assertFalse(holder.state.connectFailed)
        assertEquals("  192.168.1.30:9000  ", holder.state.hostInput)
    }

    @Test
    fun holder_connect_failureShowsInlineErrorUntilNextAttemptOrSelection() = runBlocking {
        val results = ArrayDeque(
            listOf(
                RemoteConnectResult.Unreachable,
                RemoteConnectResult.Success("Office PC"),
            ),
        )
        val connectedInputs = mutableListOf<String>()
        val successNames = mutableListOf<String>()
        val holder = RemoteConnectStateHolder(
            scope = this,
            connectAction = { input ->
                connectedInputs += input
                results.removeFirst()
            },
            loadRecentHosts = { emptyList() },
            removeRecentHostFromStore = { emptyList() },
        )
        holder.onHostInputChange("192.168.1.50")

        holder.connect { successNames += it }
        yield()

        assertTrue(holder.state.connectFailed)
        assertFalse(holder.state.connecting)
        assertEquals("192.168.1.50", holder.state.hostInput)
        assertTrue(successNames.isEmpty())

        // Editing keeps the inline failure, matching the original form.
        holder.onHostInputChange("192.168.1.51")
        assertTrue(holder.state.connectFailed)

        // A fresh attempt clears the failure while it is in flight.
        holder.connect { successNames += it }
        assertFalse(holder.state.connectFailed)
        assertTrue(holder.state.connecting)
        yield()

        assertFalse(holder.state.connectFailed)
        assertFalse(holder.state.connecting)
        assertEquals(listOf("192.168.1.50", "192.168.1.51"), connectedInputs)
        assertEquals(listOf("Office PC"), successNames)
    }

    @Test
    fun holder_selectRecentHost_fillsDefaultAndCustomPortFormsAndClearsFailure() = runBlocking {
        val defaultPort = savedHost(host = "192.168.1.20", name = "Default")
        val customPort = savedHost(
            host = "192.168.1.21",
            port = 9000,
            name = "Custom",
        )
        val holder = RemoteConnectStateHolder(
            scope = this,
            connectAction = { RemoteConnectResult.Unreachable },
            loadRecentHosts = { listOf(customPort, defaultPort) },
            removeRecentHostFromStore = { emptyList() },
        )
        holder.onHostInputChange("bad-host")
        holder.connect()
        yield()
        assertTrue(holder.state.connectFailed)

        holder.selectRecentHost(defaultPort)

        assertEquals("192.168.1.20", holder.state.hostInput)
        assertFalse(holder.state.connectFailed)

        holder.onHostInputChange("bad-host")
        holder.connect()
        yield()
        assertTrue(holder.state.connectFailed)

        holder.selectRecentHost(customPort)

        assertEquals("192.168.1.21:9000", holder.state.hostInput)
        assertFalse(holder.state.connectFailed)
    }

    @Test
    fun holder_connect_ignoresBlankInput() = runBlocking {
        var calls = 0
        var successes = 0
        val holder = RemoteConnectStateHolder(
            scope = this,
            connectAction = {
                calls++
                RemoteConnectResult.Success("unexpected")
            },
            loadRecentHosts = { emptyList() },
            removeRecentHostFromStore = { emptyList() },
        )
        holder.onHostInputChange("   ")

        holder.connect { successes++ }
        yield()

        assertEquals(0, calls)
        assertEquals(0, successes)
        assertFalse(holder.state.connecting)
        assertFalse(holder.state.connectFailed)
    }

    @Test
    fun holder_connect_ignoresSecondSubmissionWhileInFlightAndKeepsTypedEdits() = runBlocking {
        val gate = CompletableDeferred<RemoteConnectResult>()
        val connectedInputs = mutableListOf<String>()
        val successNames = mutableListOf<String>()
        val holder = RemoteConnectStateHolder(
            scope = this,
            connectAction = { input ->
                connectedInputs += input
                gate.await()
            },
            loadRecentHosts = { emptyList() },
            removeRecentHostFromStore = { emptyList() },
        )
        holder.onHostInputChange("192.168.1.60")

        holder.connect { successNames += it }
        assertTrue(holder.state.connecting)
        holder.connect { successNames += "duplicate" }
        yield()

        assertEquals(listOf("192.168.1.60"), connectedInputs)
        assertTrue(holder.state.connecting)
        holder.onHostInputChange("192.168.1.61")
        holder.connect { successNames += "duplicate" }
        yield()
        assertEquals(listOf("192.168.1.60"), connectedInputs)

        gate.complete(RemoteConnectResult.Success("Studio PC"))
        yield()

        assertEquals(listOf("Studio PC"), successNames)
        assertFalse(holder.state.connecting)
        assertEquals("192.168.1.61", holder.state.hostInput)
    }
}
