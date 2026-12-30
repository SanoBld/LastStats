package com.sanobld.laststats.system.devices

import androidx.compose.runtime.Composable
import platform.UIKit.UIDevice

actual object DeviceLinkPlatform {
    actual fun defaultName(): String = UIDevice.currentDevice.name.ifBlank { "iPhone" }.take(40)

    actual fun acquireMulticast(): () -> Unit = {}

    // Not yet: iOS needs CoreBluetooth and the multicast entitlement. QR codes and direct links work.
    actual val radio: NearbyRadio? = null

    // The route trick of DeviceLink.localIp() answers on iOS
    actual fun lanAddresses(): List<String> = emptyList()
}

@Composable
actual fun rememberRadioPermission(): ((Boolean) -> Unit) -> Unit = { it(false) }
