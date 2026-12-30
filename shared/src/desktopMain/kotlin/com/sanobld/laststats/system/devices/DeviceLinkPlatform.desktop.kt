package com.sanobld.laststats.system.devices

import androidx.compose.runtime.Composable

actual object DeviceLinkPlatform {
    actual fun defaultName(): String {
        val host = runCatching { java.net.InetAddress.getLocalHost().hostName }.getOrNull()
            ?: System.getenv("COMPUTERNAME") ?: System.getenv("HOSTNAME")
        val os = System.getProperty("os.name").orEmpty()
        return (host?.substringBefore('.')?.takeIf { it.isNotBlank() && it != "localhost" } ?: os.ifEmpty { "Computer" }).take(40)
    }

    actual fun acquireMulticast(): () -> Unit = {}

    // The JVM has no Bluetooth Low Energy: the computer meets people on the same Wi-Fi only
    actual val radio: NearbyRadio? = null

    actual fun lanAddresses(): List<String> = runCatching {
        // Every private IPv4 (192.168.x, 10.x, 172.16-31.x) of an interface that is up. Wi-Fi and Ethernet first,
        // virtual cards (virtual machines, VPN, containers) last: another device can't reach those.
        val virtual = listOf("virtual", "vmware", "vbox", "hyper-v", "vethernet", "wsl", "docker", "br-", "tap", "tun", "vpn", "rmnet", "ccmni")
        java.net.NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback && !it.isPointToPoint }
            .sortedBy { n ->
                val names = (n.name + " " + n.displayName.orEmpty()).lowercase()
                if (n.isVirtual || virtual.any { it in names }) 2 else if (listOf("wlan", "en", "eth", "wl", "ap", "swlan").any { n.name.startsWith(it) }) 0 else 1
            }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<java.net.Inet4Address>()
            .filter { it.isSiteLocalAddress }
            .mapNotNull { it.hostAddress }
    }.getOrDefault(emptyList())
}

@Composable
actual fun rememberRadioPermission(): ((Boolean) -> Unit) -> Unit = { it(false) }
