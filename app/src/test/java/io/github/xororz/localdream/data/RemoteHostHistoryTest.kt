package io.github.xororz.localdream.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteHostHistoryTest {
    private fun host(
        ip: String,
        port: Int = 8808,
        name: String = ip,
        at: Long = 1000L,
    ) = SavedRemoteHost(host = ip, port = port, deviceName = name, lastConnectedAt = at)

    @Test
    fun merge_putsNewestFirstAndDeduplicatesByHostAndPort() {
        val existing = listOf(
            host("192.168.1.10", at = 3000L),
            host("192.168.1.11", at = 2000L),
        )
        val merged = mergeRecentRemoteHost(existing, host("192.168.1.10", name = "Desk", at = 4000L))
        assertEquals(2, merged.size)
        assertEquals("Desk", merged[0].deviceName)
        assertEquals(4000L, merged[0].lastConnectedAt)
        assertEquals("192.168.1.11", merged[1].host)
    }

    @Test
    fun merge_keepsSameHostOnDifferentPortsSeparate() {
        val existing = listOf(host("192.168.1.10", port = 8808))
        val merged = mergeRecentRemoteHost(existing, host("192.168.1.10", port = 9000, at = 5000L))
        assertEquals(2, merged.size)
        assertEquals(9000, merged[0].port)
        assertEquals(8808, merged[1].port)
    }

    @Test
    fun merge_capsEntries() {
        var list = emptyList<SavedRemoteHost>()
        for (i in 1..12) {
            list = mergeRecentRemoteHost(list, host("10.0.0.$i", at = i.toLong()), maxEntries = 8)
        }
        assertEquals(8, list.size)
        assertEquals("10.0.0.12", list.first().host)
        assertEquals("10.0.0.5", list.last().host)
        assertTrue(mergeRecentRemoteHost(emptyList(), host("10.0.0.1"), maxEntries = 0).size == 1)
    }

    @Test
    fun codec_roundTripsSpecialCharacters() {
        val hosts = listOf(
            host("192.168.1.10", port = 8808, name = "Desk\ttab\\slash\nline", at = 123456789L),
            host("192.168.1.11", port = 9000, name = "", at = 42L),
        )
        val encoded = encodeSavedRemoteHosts(hosts)
        val decoded = decodeSavedRemoteHosts(encoded)
        assertEquals(2, decoded.size)
        assertEquals("Desk\ttab\\slash\nline", decoded[0].deviceName)
        assertEquals(123456789L, decoded[0].lastConnectedAt)
        assertEquals("192.168.1.11", decoded[1].deviceName)
    }

    @Test
    fun decode_ignoresMalformedLinesAndEmptyInput() {
        assertTrue(decodeSavedRemoteHosts("").isEmpty())
        assertTrue(decodeSavedRemoteHosts("garbage\n\t\t\t\n192.168.1.2\tabc\tx\t1").isEmpty())
        val valid = decodeSavedRemoteHosts("bad\n192.168.1.2\t8808\tPhone\t99")
        assertEquals(1, valid.size)
        assertEquals("Phone", valid[0].deviceName)
    }

    @Test
    fun inputText_omitsDefaultPortOnly() {
        assertEquals("192.168.1.10", host("192.168.1.10").inputText)
        assertEquals("192.168.1.10:9000", host("192.168.1.10", port = 9000).inputText)
    }
}
