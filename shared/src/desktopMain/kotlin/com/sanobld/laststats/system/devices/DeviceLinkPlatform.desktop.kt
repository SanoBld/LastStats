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
}

@Composable
actual fun rememberRadioPermission(): ((Boolean) -> Unit) -> Unit = { it(false) }
