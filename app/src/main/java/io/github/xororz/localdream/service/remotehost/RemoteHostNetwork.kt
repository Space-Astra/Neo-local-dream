package io.github.xororz.localdream.service.remotehost

import java.net.Inet4Address
import java.net.NetworkInterface

internal data class RemoteHostNetworkAddress(
    val isIpv4: Boolean,
    val hostAddress: String?,
)

internal data class RemoteHostNetworkInterface(
    val isUp: Boolean,
    val isLoopback: Boolean,
    val addresses: Sequence<RemoteHostNetworkAddress>,
)

internal object RemoteHostNetworkRules {
    fun localIpv4Addresses(interfaces: Sequence<RemoteHostNetworkInterface>): List<String> = interfaces
        .filter { it.isUp && !it.isLoopback }
        .flatMap { it.addresses }
        .filter { it.isIpv4 }
        .mapNotNull { it.hostAddress }
        .toList()
}

internal object RemoteHostNetwork {
    /** Non-loopback IPv4 addresses of this device, for display. */
    fun localIpv4Addresses(): List<String> = try {
        val interfaces = NetworkInterface.getNetworkInterfaces().toList().asSequence().map { nif ->
            RemoteHostNetworkInterface(
                isUp = nif.isUp,
                isLoopback = nif.isLoopback,
                addresses = sequence {
                    nif.inetAddresses.toList().forEach { address ->
                        yield(
                            RemoteHostNetworkAddress(
                                isIpv4 = address is Inet4Address,
                                hostAddress = address.hostAddress,
                            ),
                        )
                    }
                },
            )
        }
        RemoteHostNetworkRules.localIpv4Addresses(interfaces)
    } catch (_: Exception) {
        emptyList()
    }
}
