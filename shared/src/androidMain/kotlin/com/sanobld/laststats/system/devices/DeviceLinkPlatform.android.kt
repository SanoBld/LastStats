package com.sanobld.laststats.system.devices

import android.Manifest
import android.bluetooth.BluetoothManager
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.ParcelUuid
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import com.sanobld.laststats.AndroidPlatform

actual object DeviceLinkPlatform {
    actual fun defaultName(): String {
        // The name the person gave the phone in the system settings, else the model
        val given = runCatching { Settings.Global.getString(AndroidPlatform.app.contentResolver, Settings.Global.DEVICE_NAME) }.getOrNull()
        if (!given.isNullOrBlank()) return given.take(40)
        val maker = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        return (if (model.startsWith(maker, ignoreCase = true)) model else "$maker $model").trim().ifEmpty { "Android" }.take(40)
    }

    actual fun acquireMulticast(): () -> Unit {
        // Many phones drop broadcast packets to save battery unless an app holds this lock
        val wifi = AndroidPlatform.app.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return {}
        val lock = runCatching { wifi.createMulticastLock("laststats-devices").apply { setReferenceCounted(false); acquire() } }.getOrNull()
        return { runCatching { lock?.release() } }
    }

    actual val radio: NearbyRadio? = BleRadio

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

/** Bluetooth Low Energy meet radio: a service UUID in the advert, "LS" + the Last.fm name in the scan response. */
private object BleRadio : NearbyRadio {
    private val service = ParcelUuid.fromString("6f4c5a10-2c6e-4b8a-9a4e-4c4153544154")
    private const val MAKER = 0xFFFF // "no company": reserved for tests and private use
    private var adv: AdvertiseCallback? = null
    private var scan: ScanCallback? = null

    private fun adapter() = (AndroidPlatform.app.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    override fun start(username: String, onFound: (String) -> Unit) {
        stop()
        val adapter = adapter() ?: return
        if (!hasPermissions(AndroidPlatform.app)) return
        try {
            if (!adapter.isEnabled) return
            val advertiser = adapter.bluetoothLeAdvertiser
            if (advertiser != null) {
                val cb = object : AdvertiseCallback() {}
                adv = cb
                val settings = AdvertiseSettings.Builder()
                    .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_BALANCED)
                    .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM)
                    .setConnectable(false)
                    .build()
                val data = AdvertiseData.Builder().addServiceUuid(service).setIncludeDeviceName(false).build()
                val payload = ("LS" + username).encodeToByteArray().copyOf(minOf(26, 2 + username.encodeToByteArray().size))
                val response = AdvertiseData.Builder().addManufacturerData(MAKER, payload).build()
                advertiser.startAdvertising(settings, data, response, cb)
            }
            val scanner = adapter.bluetoothLeScanner ?: return
            val cb = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    val bytes = result.scanRecord?.getManufacturerSpecificData(MAKER) ?: return
                    val text = bytes.decodeToString()
                    if (text.startsWith("LS") && text.length > 2) onFound(text.substring(2).trim())
                }

                override fun onBatchScanResults(results: MutableList<ScanResult>) {
                    results.forEach { onScanResult(0, it) }
                }
            }
            scan = cb
            scanner.startScan(
                listOf(ScanFilter.Builder().setServiceUuid(service).build()),
                ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_BALANCED).build(),
                cb,
            )
        } catch (_: SecurityException) {
            stop()
        }
    }

    override fun stop() {
        val adapter = adapter()
        try {
            adv?.let { adapter?.bluetoothLeAdvertiser?.stopAdvertising(it) }
            scan?.let { adapter?.bluetoothLeScanner?.stopScan(it) }
        } catch (_: Throwable) {
            // Bluetooth turned off meanwhile: nothing left to stop.
        }
        adv = null
        scan = null
    }
}

private fun blePermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

private fun hasPermissions(ctx: Context): Boolean =
    blePermissions().all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

@Composable
actual fun rememberRadioPermission(): ((Boolean) -> Unit) -> Unit {
    val pending = remember { arrayOfNulls<(Boolean) -> Unit>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        pending[0]?.invoke(res.values.all { it })
        pending[0] = null
    }
    return remember(launcher) {
        { done ->
            if (hasPermissions(AndroidPlatform.app)) {
                done(true)
            } else {
                pending[0] = done
                launcher.launch(blePermissions())
            }
        }
    }
}
