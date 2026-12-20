package io.github.xororz.localdream.ui.screens.remote

import io.github.xororz.localdream.data.RemoteConnectResult
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteQrPayloadTest {
    @Test
    fun parse_acceptsHostPortFromHostQrGenerator() {
        assertEquals("192.168.1.20:8808", parseRemoteQrPayload(" 192.168.1.20:8808 \n"))
        assertEquals("10.0.0.5:9000", parseRemoteQrPayload("10.0.0.5:9000"))
        assertEquals("desk.local:8808", parseRemoteQrPayload("desk.local:8808"))
        assertEquals("localhost:8808", parseRemoteQrPayload("localhost:8808"))
        assertEquals("host-qr-1.lan:65535", parseRemoteQrPayload("host-qr-1.lan:65535"))
        assertEquals("172.16.0.9:1", parseRemoteQrPayload("172.16.0.9:1"))
    }

    @Test
    fun parse_roundTripsEveryHostQrPayload() {
        val payloads = hostQrPayloads(listOf("192.168.1.20", "10.8.0.2"), port = 8808)
        assertEquals(payloads, payloads.map { parseRemoteQrPayload(it) })
    }

    @Test
    fun parse_rejectsBlankAndMissingPort() {
        assertNull(parseRemoteQrPayload(""))
        assertNull(parseRemoteQrPayload("   "))
        assertNull(parseRemoteQrPayload("192.168.1.20"))
        assertNull(parseRemoteQrPayload("192.168.1.20:"))
        assertNull(parseRemoteQrPayload(":8808"))
    }

    @Test
    fun parse_rejectsInvalidPorts() {
        listOf("0", "65536", "99999", "-1", "+80", "abc", "80a", "8 8").forEach { port ->
            assertNull("port=$port", parseRemoteQrPayload("192.168.1.20:$port"))
        }
        assertNull(parseRemoteQrPayload("192.168.1.20:8808:1"))
    }

    @Test
    fun parse_rejectsNonHostQrContent() {
        listOf(
            "https://github.com/Space-Astra/Neo-laocal-dream",
            "WIFI:T:WPA;S:home;P:secret;;",
            "hello world",
            "192.168.1.20:8808/extra",
            "192.168.1.300:8808",
            "999.1.1.1:8808",
            "192.168.1:8808",
            "bad_host:8808",
            "-leading.example:8808",
            "trailing-.example:8808",
            "host name:8808",
            "a..b:8808",
        ).forEach { raw -> assertNull("raw=$raw", parseRemoteQrPayload(raw)) }
    }

    @Test
    fun stateHolder_applyScannedHostFillsFieldAndClearsFailure() = runBlocking {
        val holder = RemoteConnectStateHolder(
            scope = this,
            connectAction = { RemoteConnectResult.Unreachable },
            loadRecentHosts = { emptyList() },
            removeRecentHostFromStore = { emptyList() },
        )
        holder.onHostInputChange("192.168.1.99")
        holder.connect()
        while (holder.state.connecting) yield()
        assertTrue(holder.state.connectFailed)

        assertTrue(holder.applyScannedHost("10.0.0.5:9000"))
        assertEquals("10.0.0.5:9000", holder.state.hostInput)
        assertFalse(holder.state.connectFailed)
        assertTrue(holder.state.canConnect)

        assertFalse(holder.applyScannedHost("https://example.com/not-a-host"))
        assertEquals("10.0.0.5:9000", holder.state.hostInput)
    }
}
