package com.sanobld.laststats.ui.screens.settings

// settings-search: devices

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.repository.FriendsRepository
import com.sanobld.laststats.system.devices.DeviceLink
import com.sanobld.laststats.system.devices.DeviceLinkPlatform
import com.sanobld.laststats.system.devices.LinkAsk
import com.sanobld.laststats.system.devices.LinkKind
import com.sanobld.laststats.system.devices.NearbyDevice
import com.sanobld.laststats.system.devices.PairedDevice
import com.sanobld.laststats.system.devices.rememberRadioPermission
import com.sanobld.laststats.ui.components.M3ButtonKind
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3LoadingIndicator
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.QrCamera
import com.sanobld.laststats.ui.components.QrCameraView
import com.sanobld.laststats.ui.components.QrCode
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.navigation.ProfileLauncher
import kotlinx.coroutines.launch

private fun platformIcon(p: String): ImageVector = when (p) {
    "android" -> Icons.Rounded.PhoneAndroid
    "ios" -> Icons.Rounded.PhoneIphone
    else -> Icons.Rounded.Computer
}

private fun kindLabel(k: LinkKind): String = when (k) {
    LinkKind.Theme -> tx("dev_k_theme")
    LinkKind.Settings -> tx("dev_k_settings")
    LinkKind.Account -> tx("dev_k_account")
    LinkKind.History -> tx("dev_k_history")
    LinkKind.Open -> tx("dev_k_open")
}

/** Settings > Devices: this device, the paired ones, those on the same Wi-Fi, and people around (meet mode). */
@Composable
fun DevicesPage(nav: NavController) {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.instance.settings
    DisposableEffect(Unit) {
        DeviceLink.hold("page")
        onDispose { DeviceLink.release("page") }
    }
    val paired by DeviceLink.paired.collectAsState()
    val nearby by DeviceLink.nearby.collectAsState()
    val people by DeviceLink.people.collectAsState()
    val running by DeviceLink.running.collectAsState()
    val meet by DeviceLink.meet.collectAsState()
    val autoTheme by settings.collectAsState(DeviceLink.autoThemePref)
    val enabled by settings.collectAsState(DeviceLink.enabledPref)
    val username by settings.collectAsState(com.sanobld.laststats.data.local.Prefs.username)
    var renaming by remember { mutableStateOf(false) }
    var showQr by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<PairedDevice?>(null) }
    var pairing by remember { mutableStateOf<Pair<NearbyDevice, String>?>(null) }
    val askRadio = rememberRadioPermission()

    SettingsPageFrame(nav, tx("dev_title")) {
        SettingsStatusCard(
            on = running,
            iconOn = Icons.Rounded.WifiTethering,
            iconOff = Icons.Rounded.Devices,
            title = DeviceLink.deviceName,
            subtitle = if (!enabled) tx("dev_off") else if (running) tx("dev_visible") else tx("dev_offline"),
        )

        // The whole feature can be turned off: nothing listens on the Wi-Fi then
        SettingsSection(tx("dev_title"), footer = tx("dev_enable_s")) {
            row {
                SettingSwitchRow(
                    Icons.Rounded.Devices, tx("dev_enable"), enabled,
                    { settings.put(DeviceLink.enabledPref, it) },
                )
            }
        }
        if (!enabled) return@SettingsPageFrame

        SettingsSection(tx("dev_this")) {
            row {
                SettingActionRow(
                    Icons.Rounded.Edit, tx("dev_name"), subtitle = DeviceLink.deviceName,
                    onClick = { renaming = true },
                )
            }
            row {
                SettingSwitchRow(
                    Icons.Rounded.Sync, tx("dev_auto_theme"), autoTheme,
                    { settings.put(DeviceLink.autoThemePref, it) },
                    subtitle = tx("dev_auto_theme_s"),
                )
            }
        }

        SettingsSection(tx("dev_mine"), footer = if (paired.isEmpty()) tx("dev_mine_empty") else null) {
            for (d in paired) {
                row {
                    val online = nearby.any { it.id == d.id }
                    SettingActionRow(
                        platformIcon(d.platform), d.name,
                        subtitle = if (online) tx("dev_online") else tx("dev_away"),
                        onClick = { selected = d },
                    )
                }
            }
            row {
                SettingActionRow(Icons.Rounded.QrCode2, tx("dev_show_qr"), subtitle = tx("dev_show_qr_s"), onClick = { showQr = true })
            }
            if (QrCamera.supported) {
                row {
                    SettingActionRow(Icons.Rounded.QrCodeScanner, tx("dev_scan_qr"), subtitle = tx("dev_scan_qr_s"), onClick = { scanning = true })
                }
            }
        }

        val strangers = nearby.filter { n -> paired.none { it.id == n.id } }
        SettingsSection(tx("dev_around"), footer = tx("dev_around_s")) {
            if (strangers.isEmpty()) {
                row {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        M3LoadingIndicator(size = 28.dp, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(16.dp))
                        Text(tx("dev_searching"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            for (n in strangers) {
                row {
                    SettingActionRow(
                        platformIcon(n.platform), n.name, subtitle = tx("dev_tap_pair"),
                        onClick = { pairing = n to DeviceLink.newCode() },
                    )
                }
            }
        }

        SettingsSection(tx("dev_meet"), footer = tx(if (DeviceLinkPlatform.radio != null) "dev_meet_s_bt" else "dev_meet_s")) {
            row {
                SettingSwitchRow(
                    if (DeviceLinkPlatform.radio != null) Icons.Rounded.Bluetooth else Icons.Rounded.WifiTethering,
                    tx("dev_meet_on"), meet,
                    onChanged = if (username.isEmpty()) null else { on ->
                        if (on && DeviceLinkPlatform.radio != null) {
                            askRadio { ok ->
                                DeviceLink.setMeet(true)
                                if (!ok) M3Overlay.toast(tx("dev_bt_denied"))
                            }
                        } else {
                            DeviceLink.setMeet(on)
                        }
                    },
                    subtitle = if (meet) tx("dev_meet_as", mapOf("name" to username)) else tx("dev_meet_off"),
                )
            }
            if (meet) {
                if (people.isEmpty()) {
                    row {
                        Text(
                            tx("dev_meet_none"), Modifier.fillMaxWidth().padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                for (p in people) {
                    row {
                        SettingActionRow(
                            Icons.Rounded.Person, p, subtitle = tx("dev_meet_open"),
                            onClick = { ProfileLauncher.open(p) },
                            trailing = {
                                val added = FriendsRepository.isFavorite(p)
                                M3LabelButton(
                                    if (added) tx("dev_meet_added") else tx("dev_meet_add"),
                                    onClick = { FriendsRepository.setProfileFavorite(p, !added) },
                                    kind = if (added) M3ButtonKind.Tonal else M3ButtonKind.Filled,
                                    icon = Icons.Rounded.PersonAdd,
                                    height = 40.dp,
                                )
                            },
                        )
                    }
                }
            }
        }
    }

    if (renaming) {
        var name by remember { mutableStateOf(DeviceLink.deviceName) }
        AlertDialog(
            onDismissRequest = { renaming = false },
            title = { Text(tx("dev_name")) },
            text = { OutlinedTextField(name, { name = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = com.sanobld.laststats.core.L.commonCancel,
                    onDismiss = { renaming = false },
                    confirmLabel = tx("dev_ok"),
                    onConfirm = { DeviceLink.rename(name); renaming = false },
                    confirmEnabled = name.isNotBlank(),
                )
            },
        )
    }

    if (showQr) QrDialog { showQr = false }

    if (scanning) {
        ScanDialog(onDismiss = { scanning = false }) { target ->
            scanning = false
            scope.launch {
                val r = DeviceLink.pair(target.host, target.port, token = target.token)
                M3Overlay.toast(resultText(r, target.name))
            }
        }
    }

    pairing?.let { (dev, code) ->
        // The code shows here while the other device asks its owner to check it
        var busy by remember(dev.id) { mutableStateOf(true) }
        LaunchedEffect(dev.id) {
            val r = DeviceLink.pair(dev.host, dev.port, code = code)
            busy = false
            M3Overlay.toast(resultText(r, dev.name))
            pairing = null
        }
        AlertDialog(
            onDismissRequest = { pairing = null },
            icon = { Icon(platformIcon(dev.platform), null) },
            title = { Text(tx("dev_pair_t", mapOf("name" to dev.name))) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(tx("dev_pair_s"), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    CodeView(code)
                    if (busy) {
                        Spacer(Modifier.height(16.dp))
                        M3LoadingIndicator(size = 36.dp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            },
            confirmButton = { TextButton({ pairing = null }) { Text(com.sanobld.laststats.core.L.commonCancel) } },
        )
    }

    selected?.let { d -> PairedSheet(d) { selected = null } }
}

private fun resultText(r: DeviceLink.Result, name: String): String = when (r) {
    DeviceLink.Result.Ok -> tx("dev_paired_with", mapOf("name" to name))
    DeviceLink.Result.Refused -> tx("dev_refused")
    DeviceLink.Result.Unreachable -> tx("dev_unreachable")
}

@Composable
private fun CodeView(code: String) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.clip(RoundedCornerShape(20.dp)).background(scheme.primaryContainer).padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            code.chunked(3).joinToString(" "), fontSize = 34.sp, fontWeight = FontWeight.Black,
            color = scheme.onPrimaryContainer, letterSpacing = 4.sp,
        )
    }
}

/** What to do with one paired device: send or fetch the theme, the settings, the account, the history. */
@Composable
private fun PairedSheet(d: PairedDevice, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    fun run(label: String, block: suspend () -> DeviceLink.Result) {
        if (busy != null) return
        busy = label
        scope.launch {
            val r = block()
            busy = null
            M3Overlay.toast(
                when (r) {
                    DeviceLink.Result.Ok -> tx("dev_done")
                    DeviceLink.Result.Refused -> tx("dev_refused")
                    DeviceLink.Result.Unreachable -> tx("dev_unreachable")
                },
            )
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(platformIcon(d.platform), null) },
        title = { Text(d.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tx("dev_send"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                for ((k, icon) in listOf(LinkKind.Theme to Icons.Rounded.Palette, LinkKind.Settings to Icons.Rounded.Settings, LinkKind.Account to Icons.Rounded.Badge, LinkKind.History to Icons.Rounded.History)) {
                    SheetAction(icon, kindLabel(k), busy == "s" + k.id) { run("s" + k.id) { DeviceLink.push(d, k) } }
                }
                Spacer(Modifier.height(8.dp))
                Text(tx("dev_fetch"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                for ((k, icon) in listOf(LinkKind.Theme to Icons.Rounded.Palette, LinkKind.Settings to Icons.Rounded.Settings, LinkKind.Account to Icons.Rounded.Badge, LinkKind.History to Icons.Rounded.History)) {
                    SheetAction(icon, kindLabel(k), busy == "p" + k.id, download = true) { run("p" + k.id) { DeviceLink.pull(d, k) } }
                }
            }
        },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = tx("dev_forget"),
                onDismiss = { scope.launch { DeviceLink.forget(d) }; onDismiss() },
                confirmLabel = tx("dev_ok"),
                onConfirm = onDismiss,
            )
        },
    )
}

@Composable
private fun SheetAction(icon: ImageVector, label: String, busy: Boolean, download: Boolean = false, onClick: () -> Unit) {
    M3LabelButton(
        label, onClick, Modifier.fillMaxWidth(), kind = M3ButtonKind.Tonal,
        icon = if (download) Icons.Rounded.Download else icon, loading = busy, height = 44.dp,
    )
}

/** This device's QR code: scanning it from another device pairs both, without a question. */
@Composable
private fun QrDialog(onDismiss: () -> Unit) {
    var payload by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    val token by DeviceLink.qrToken.collectAsState()
    LaunchedEffect(token) {
        // The link starts with the page: give it a moment to open its port
        repeat(20) {
            payload = DeviceLink.qrPayload()
            if (payload != null) return@LaunchedEffect
            kotlinx.coroutines.delay(250)
        }
        failed = true
    }
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tx("dev_show_qr")) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(tx("dev_qr_s"), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(16.dp))
                val p = payload
                Box(
                    // Black on white whatever the theme: many scanners can't read a light-on-dark code
                    Modifier.size(236.dp).clip(RoundedCornerShape(28.dp)).background(if (payload != null) androidx.compose.ui.graphics.Color.White else scheme.surfaceContainerHighest).padding(18.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        p != null -> QrCode(p, androidx.compose.ui.graphics.Color.Black, Modifier.size(200.dp))
                        failed -> Text(tx("dev_no_network"), textAlign = TextAlign.Center)
                        else -> M3LoadingIndicator(size = 48.dp, color = scheme.primary)
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(tx("dev_ok")) } },
    )
}

/** Camera that reads another device's QR code. */
@Composable
private fun ScanDialog(onDismiss: () -> Unit, onFound: (DeviceLink.QrTarget) -> Unit) {
    var done by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tx("dev_scan_qr")) },
        text = {
            Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(28.dp)).background(androidx.compose.ui.graphics.Color.Black)) {
                QrCameraView(
                    modifier = Modifier.fillMaxWidth().height(300.dp),
                    onCode = { raw ->
                        if (done) return@QrCameraView
                        val t = DeviceLink.parseQr(raw) ?: return@QrCameraView
                        done = true
                        onFound(t)
                    },
                    onStatus = {},
                )
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(com.sanobld.laststats.core.L.commonCancel) } },
    )
}

/**
 * Questions and notices of the device link, above every page: a device asks to pair, sends settings or an
 * account, or asks for them. Mounted once at the root of the app.
 */
@Composable
fun DeviceLinkHost() {
    val ask by DeviceLink.ask.collectAsState()
    val notice by DeviceLink.notices.collectAsState()
    LaunchedEffect(notice) {
        val n = notice ?: return@LaunchedEffect
        M3Overlay.toast(n)
        DeviceLink.notices.value = null
    }
    val q = ask ?: return
    AlertDialog(
        onDismissRequest = { q.reply(false) },
        icon = { Icon(if (q is LinkAsk.Pair) Icons.Rounded.Devices else Icons.Rounded.Send, null) },
        title = {
            Text(
                when (q) {
                    is LinkAsk.Pair -> tx("dev_ask_pair", mapOf("name" to q.from))
                    is LinkAsk.Receive -> tx("dev_ask_receive", mapOf("name" to q.from, "what" to kindLabel(q.kind)))
                    is LinkAsk.Give -> tx("dev_ask_give", mapOf("name" to q.from, "what" to kindLabel(q.kind)))
                },
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                when (q) {
                    is LinkAsk.Pair -> {
                        Text(tx("dev_ask_pair_s"), textAlign = TextAlign.Center)
                        if (q.code.isNotEmpty()) {
                            Spacer(Modifier.height(16.dp))
                            CodeView(q.code)
                        }
                    }
                    is LinkAsk.Receive -> Text(tx(if (q.kind == LinkKind.Account) "dev_ask_receive_acc" else "dev_ask_receive_s"), textAlign = TextAlign.Center)
                    is LinkAsk.Give -> Text(tx(if (q.kind == LinkKind.Account) "dev_ask_give_acc" else "dev_ask_give_s"), textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = tx("dev_refuse"),
                onDismiss = { q.reply(false) },
                confirmLabel = tx("dev_accept"),
                onConfirm = { q.reply(true) },
            )
        },
    )
}

/**
 * First sign-in on a new device: scan the QR code of a device already signed in (phone or tablet), or show
 * this device's QR code to it (computer), or pick it on the same Wi-Fi. The account and settings then come over.
 */
@Composable
fun SetupLinkDialog(onDismiss: () -> Unit, onSignedIn: () -> Unit) {
    val scope = rememberCoroutineScope()
    val settings = AppContainer.instance.settings
    DisposableEffect(Unit) {
        DeviceLink.hold("setup")
        onDispose { DeviceLink.release("setup") }
    }
    val username by settings.collectAsState(com.sanobld.laststats.data.local.Prefs.username)
    val apiKey by settings.collectAsState(com.sanobld.laststats.data.local.Prefs.apiKey)
    // The account can also arrive pushed from the other device (computer flow): signed in as soon as it lands
    LaunchedEffect(username, apiKey) {
        if (username.isNotEmpty() && apiKey.isNotEmpty()) onSignedIn()
    }
    val nearby by DeviceLink.nearby.collectAsState()
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var code by remember { mutableStateOf<String?>(null) }

    suspend fun fetchAccount(host: String, port: Int, token: String, pairCode: String, name: String) {
        busy = true
        status = tx("dev_setup_wait", mapOf("name" to name))
        val r = DeviceLink.pair(host, port, token = token, code = pairCode)
        code = null
        if (r != DeviceLink.Result.Ok) {
            busy = false
            status = resultText(r, name)
            return
        }
        val dev = DeviceLink.paired.value.lastOrNull() ?: run { busy = false; return }
        val p = DeviceLink.pull(dev, LinkKind.Account)
        busy = false
        status = if (p == DeviceLink.Result.Ok) tx("dev_got_account", mapOf("name" to name)) else resultText(p, name)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Devices, null) },
        title = { Text(tx("dev_setup_t")) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    tx(if (QrCamera.supported) "dev_setup_scan" else "dev_setup_show"),
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(16.dp))
                if (QrCamera.supported) {
                    var done by remember { mutableStateOf(false) }
                    Box(Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(28.dp)).background(androidx.compose.ui.graphics.Color.Black)) {
                        if (!busy) {
                            QrCameraView(
                                modifier = Modifier.fillMaxWidth().height(260.dp),
                                onCode = { raw ->
                                    if (done) return@QrCameraView
                                    val t = DeviceLink.parseQr(raw) ?: return@QrCameraView
                                    done = true
                                    scope.launch { fetchAccount(t.host, t.port, t.token, "", t.name); done = false }
                                },
                                onStatus = {},
                            )
                        }
                    }
                } else {
                    var payload by remember { mutableStateOf<String?>(null) }
                    LaunchedEffect(Unit) {
                        repeat(20) {
                            payload = DeviceLink.qrPayload()
                            if (payload != null) return@LaunchedEffect
                            kotlinx.coroutines.delay(250)
                        }
                    }
                    val scheme = MaterialTheme.colorScheme
                    Box(
                        Modifier.size(220.dp).clip(RoundedCornerShape(28.dp)).background(if (payload != null) androidx.compose.ui.graphics.Color.White else scheme.surfaceContainerHighest).padding(16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val p = payload
                        if (p != null) QrCode(p, androidx.compose.ui.graphics.Color.Black, Modifier.size(188.dp)) else M3LoadingIndicator(size = 44.dp, color = scheme.primary)
                    }
                }
                code?.let {
                    Spacer(Modifier.height(12.dp))
                    CodeView(it)
                }
                if (nearby.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(tx("dev_around"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    for (n in nearby.take(4)) {
                        TextButton(
                            onClick = {
                                if (!busy) {
                                    val c = DeviceLink.newCode()
                                    code = c
                                    scope.launch { fetchAccount(n.host, n.port, "", c, n.name) }
                                }
                            },
                        ) {
                            Icon(platformIcon(n.platform), null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(n.name)
                        }
                    }
                }
                status?.let {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (busy) {
                            M3LoadingIndicator(size = 24.dp, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(it, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text(com.sanobld.laststats.core.L.commonCancel) } },
    )
}
