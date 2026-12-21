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

    actual fun lanAddress(): String? = runCatching {
        // Private IPv4 of an interface that is up (192.168.x, 10.x, 172.16-31.x), Wi-Fi / Ethernet before the others
        val cards = java.net.NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual && !it.isPointToPoint }
            .sortedBy { n -> val nm = n.name.lowercase(); if (nm.startsWith("wlan") || nm.startsWith("en") || nm.startsWith("eth") || nm.startsWith("wl")) 0 else 1 }
        cards.asSequence()
            .flatMap { it.inetAddresses.toList().asSequence() }
            .filterIsInstance<java.net.Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()
}

@Composable
actual fun rememberRadioPermission(): ((Boolean) -> Unit) -> Unit = { it(false) }
