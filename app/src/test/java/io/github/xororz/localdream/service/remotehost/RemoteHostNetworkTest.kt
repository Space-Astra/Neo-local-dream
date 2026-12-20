package io.github.xororz.localdream.service.remotehost

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class RemoteHostNetworkTest {
    private fun ipv4(address: String?) = RemoteHostNetworkAddress(isIpv4 = true, hostAddress = address)

    private fun ipv6(address: String = "fe80::1") = RemoteHostNetworkAddress(isIpv4 = false, hostAddress = address)

    private fun networkInterface(
        up: Boolean = true,
        loopback: Boolean = false,
        addresses: List<RemoteHostNetworkAddress> = emptyList(),
    ) = RemoteHostNetworkInterface(
        isUp = up,
        isLoopback = loopback,
        addresses = addresses.asSequence(),
    )

    @Test
    fun keepsOnlyUpNonLoopbackIpv4AddressesInOrder() {
        val interfaces = sequenceOf(
            networkInterface(
                addresses = listOf(
                    ipv4("192.168.1.10"),
                    ipv6("fe80::1"),
                    ipv4("10.0.0.2"),
                ),
            ),
            networkInterface(
                up = false,
                addresses = listOf(ipv4("192.168.1.99")),
            ),
            networkInterface(
                loopback = true,
                addresses = listOf(ipv4("127.0.0.1")),
            ),
            networkInterface(addresses = listOf(ipv4("172.16.0.5"))),
        )

        assertEquals(
            listOf("192.168.1.10", "10.0.0.2", "172.16.0.5"),
            RemoteHostNetworkRules.localIpv4Addresses(interfaces),
        )
    }

    @Test
    fun skipsNullHostAddressesAndEmptyInterfaceLists() {
        val interfaces = sequenceOf(
            networkInterface(
                addresses = listOf(
                    ipv4(null),
                    ipv4("192.168.2.2"),
                    ipv6("2001:db8::1"),
                    ipv4(null),
                ),
            ),
        )

        assertEquals(
            listOf("192.168.2.2"),
            RemoteHostNetworkRules.localIpv4Addresses(interfaces),
        )
        assertEquals(
            emptyList<String>(),
            RemoteHostNetworkRules.localIpv4Addresses(emptySequence()),
        )
    }

    @Test
    fun addressesOfFilteredInterfacesAreNotConsumed() {
        var downAddressesRead = false
        var loopbackAddressesRead = false
        val down = RemoteHostNetworkInterface(
            isUp = false,
            isLoopback = false,
            addresses = sequence {
                downAddressesRead = true
                yield(ipv4("10.0.0.9"))
            },
        )
        val loopback = RemoteHostNetworkInterface(
            isUp = true,
            isLoopback = true,
            addresses = sequence {
                loopbackAddressesRead = true
                yield(ipv4("127.0.0.1"))
            },
        )
        val active = networkInterface(addresses = listOf(ipv4("10.0.0.1")))

        assertEquals(
            listOf("10.0.0.1"),
            RemoteHostNetworkRules.localIpv4Addresses(sequenceOf(down, loopback, active)),
        )
        assertFalse(downAddressesRead)
        assertFalse(loopbackAddressesRead)
    }
}
