package com.sanobld.laststats.ui.screens.settings

// settings-search: devices

import androidx.compose.ui.focus.focusRequester
import com.sanobld.laststats.core.M3Haptic
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DevicesOther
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.repository.FriendsRepository
import com.sanobld.laststats.system.BackupOptions
import androidx.compose.ui.window.Popup
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.Surface
import com.sanobld.laststats.system.devices.DeviceLink
import com.sanobld.laststats.system.devices.LINK_CODE_LENGTH
import com.sanobld.laststats.system.devices.DeviceLinkPlatform
import com.sanobld.laststats.system.devices.ForgottenDevice
import com.sanobld.laststats.system.devices.LinkAsk
import com.sanobld.laststats.system.devices.LinkKind
import com.sanobld.laststats.system.devices.Linking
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
    LinkKind.Ring -> tx("dev_k_ring")
    LinkKind.Text -> tx("dev_k_text")
    LinkKind.Setup -> tx("dev_k_setup")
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
    var adding by remember { mutableStateOf(false) }
    var entering by remember { mutableStateOf(false) }
    var forgottenSel by remember { mutableStateOf<ForgottenDevice?>(null) }
    val forgotten by DeviceLink.forgotten.collectAsState()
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
            // Nothing searches by itself: adding a device is a button, like Bluetooth
            row {
                SettingActionRow(Icons.Rounded.Add, tx("dev_add"), subtitle = tx("dev_add_s"), onClick = { adding = true })
            }
            row {
                SettingActionRow(Icons.Rounded.Dialpad, tx("dev_enter_code"), subtitle = tx("dev_enter_code_s"), onClick = { entering = true })
            }
            if (QrCamera.supported) {
                row {
                    SettingActionRow(Icons.Rounded.QrCodeScanner, tx("dev_scan_qr"), subtitle = tx("dev_scan_qr_s"), onClick = { scanning = true })
                }
            }
        }

        // Forgotten devices stay listed, like known Wi-Fi networks: they are recognised if they come back
        if (forgotten.isNotEmpty()) {
            SettingsSection(tx("dev_forgotten"), footer = tx("dev_forgotten_s")) {
                for (f in forgotten) {
                    row {
                        val near = nearby.any { it.id == f.id }
                        SettingActionRow(
                            Icons.Rounded.DevicesOther, f.name,
                            subtitle = if (near) tx("dev_forgotten_near") else tx("dev_forgotten_row"),
                            onClick = { forgottenSel = f },
                        )
                    }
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

    if (adding) {
        AddDeviceDialog(
            onDismiss = { adding = false },
            onScan = { adding = false; scanning = true },
            onPick = { n -> adding = false; pairing = n to DeviceLink.newCode() },
        )
    }

    if (entering) EnterCodeDialog { entering = false }

    forgottenSel?.let { f ->
        val near = nearby.firstOrNull { it.id == f.id }
        AlertDialog(
            onDismissRequest = { forgottenSel = null },
            icon = { Icon(platformIcon(f.platform), null) },
            title = { Text(f.name) },
            text = { Text(tx("dev_forgotten_s"), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = tx("dev_clear"),
                    onDismiss = { DeviceLink.clearForgotten(f.id); forgottenSel = null },
                    confirmLabel = tx("dev_reconnect"),
                    onConfirm = {
                        forgottenSel = null
                        // On the Wi-Fi right now: pair straight away with a check code. Otherwise "add a device".
                        if (near != null) pairing = near to DeviceLink.newCode() else adding = true
                    },
                )
            },
        )
    }

    if (scanning) {
        ScanDialog(onDismiss = { scanning = false }) { target ->
            scanning = false
            DeviceLink.connectQr(target)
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
            confirmButton = { com.sanobld.laststats.ui.components.M3DialogButtons(com.sanobld.laststats.core.L.commonCancel, { pairing = null }, null, {}) },
        )
    }

    selected?.let { d -> PairedSheet(d) { selected = null } }
}

private fun resultText(r: DeviceLink.Result, name: String): String = when (r) {
    DeviceLink.Result.Ok -> tx("dev_paired_with", mapOf("name" to name))
    DeviceLink.Result.Refused -> tx("dev_refused")
    DeviceLink.Result.Unreachable -> tx("dev_unreachable")
    DeviceLink.Result.Unprotected -> tx("dev_unprotected")
    DeviceLink.Result.NoRoom -> tx("dev_no_room")
}

@Composable
private fun CodeView(code: String) {
    val scheme = MaterialTheme.colorScheme
    // The 8 characters of a link code are set smaller than 6 digits, to hold on one line of a phone dialog.
    // With a very large system font it breaks between the two groups, and the line height keeps them apart.
    val long = code.length == LINK_CODE_LENGTH
    Box(
        Modifier.clip(RoundedCornerShape(20.dp)).background(scheme.primaryContainer).padding(horizontal = if (long) 16.dp else 24.dp, vertical = 12.dp),
    ) {
        Text(
            code.chunked(if (long) 4 else 3).joinToString(" "), fontSize = if (long) 26.sp else 34.sp,
            lineHeight = if (long) 34.sp else 42.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
            color = scheme.onPrimaryContainer, letterSpacing = if (long) 2.sp else 4.sp,
        )
    }
}

/** What to do with one paired device: send or fetch the theme, the settings, the account, the history. */
@Composable
private fun PairedSheet(d: PairedDevice, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    var writing by remember { mutableStateOf(false) }
    fun run(label: String, block: suspend () -> DeviceLink.Result) {
        if (busy != null) return
        busy = label
        scope.launch {
            val r = block()
            busy = null
            M3Overlay.toast(if (r == DeviceLink.Result.Ok) tx("dev_done") else resultText(r, d.name))
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(platformIcon(d.platform), null) },
        title = { Text(d.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tx("dev_tools"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                SheetAction(Icons.Rounded.NotificationsActive, tx("dev_ring"), busy == "ring") { run("ring") { DeviceLink.ring(d) } }
                SheetAction(Icons.Rounded.Link, tx("dev_send_text"), false) { writing = true }
                Spacer(Modifier.height(8.dp))
                SheetAction(Icons.Rounded.Send, tx("dev_choose"), false) {
                    if (d.secure) { onDismiss(); DeviceLink.offer.value = d } else M3Overlay.toast(tx("dev_unprotected"))
                }
                Spacer(Modifier.height(8.dp))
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
    if (writing) {
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { writing = false },
            icon = { Icon(Icons.Rounded.Link, null) },
            title = { Text(tx("dev_send_text")) },
            text = {
                OutlinedTextField(
                    text, { text = it.take(4000) }, Modifier.fillMaxWidth(),
                    placeholder = { Text(tx("dev_send_text_hint")) }, maxLines = 5,
                )
            },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = com.sanobld.laststats.core.L.commonCancel,
                    onDismiss = { writing = false },
                    confirmLabel = tx("dev_send_btn"),
                    onConfirm = { val s = text; writing = false; run("text") { DeviceLink.sendText(d, s) } },
                    confirmEnabled = text.isNotBlank(),
                )
            },
        )
    }
}

/**
 * "Add a device": shows a 6-digit code and this device's QR code, and lists the devices that opened the same
 * screen on the Wi-Fi. Fast beacons only while it is open.
 */
@Composable
internal fun AddDeviceDialog(onDismiss: () -> Unit, onScan: () -> Unit, onPick: (NearbyDevice) -> Unit) {
    DisposableEffect(Unit) {
        DeviceLink.openAdding()
        onDispose { DeviceLink.closeAdding() }
    }
    val code by DeviceLink.linkCode.collectAsState()
    val paired by DeviceLink.paired.collectAsState()
    val nearby by DeviceLink.nearby.collectAsState()
    val start = remember { paired.map { it.id }.toSet() }
    val asked by DeviceLink.offer.collectAsState()
    LaunchedEffect(asked) { if (asked != null) onDismiss() }
    // The other device typed the code or scanned the QR code: done
    LaunchedEffect(paired) {
        val added = paired.firstOrNull { it.id !in start } ?: return@LaunchedEffect
        M3Overlay.toast(tx("dev_paired_with", mapOf("name" to added.name)))
        onDismiss()
    }
    var payload by remember { mutableStateOf<String?>(null) }
    val token by DeviceLink.qrToken.collectAsState()
    val running by DeviceLink.running.collectAsState()
    LaunchedEffect(token, running) {
        repeat(20) {
            payload = DeviceLink.qrPayload()
            if (payload != null) return@LaunchedEffect
            kotlinx.coroutines.delay(250)
        }
    }
    val scheme = MaterialTheme.colorScheme
    val strangers = nearby.filter { n -> n.adding && paired.none { it.id == n.id } }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Add, null) },
        title = { Text(tx("dev_add")) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(tx("dev_add_code_s"), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                if (code.isNotEmpty()) CodeView(code)
                Spacer(Modifier.height(16.dp))
                Text(tx("dev_add_qr"), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier.size(176.dp).clip(RoundedCornerShape(24.dp)).background(if (payload != null) androidx.compose.ui.graphics.Color.White else scheme.surfaceContainerHighest).padding(14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val p = payload
                    if (p != null) QrCode(p, androidx.compose.ui.graphics.Color.Black, Modifier.size(148.dp)) else M3LoadingIndicator(size = 40.dp, color = scheme.primary)
                }
                Spacer(Modifier.height(16.dp))
                Text(tx("dev_around"), style = MaterialTheme.typography.titleSmall, color = scheme.primary, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                if (strangers.isEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        M3LoadingIndicator(size = 24.dp, color = scheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(tx("dev_add_wait"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
                for (n in strangers) {
                    M3LabelButton(
                        n.name, { onPick(n) }, Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        kind = M3ButtonKind.Tonal, icon = platformIcon(n.platform), height = 44.dp,
                    )
                }
                if (QrCamera.supported) {
                    Spacer(Modifier.height(8.dp))
                    M3LabelButton(
                        tx("dev_scan_qr"), onScan, Modifier.fillMaxWidth(),
                        kind = M3ButtonKind.Tonal, icon = Icons.Rounded.QrCodeScanner, height = 44.dp,
                    )
                }
            }
        },
        confirmButton = { com.sanobld.laststats.ui.components.M3DialogButtons(com.sanobld.laststats.core.L.commonCancel, onDismiss, null, {}) },
    )
}

/** Field for the code of "add a device". */
@Composable
private fun CodeField(value: String, onChange: (String) -> Unit, enabled: Boolean = true) {
    // Ready to type as soon as the dialog opens
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    androidx.compose.runtime.LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    OutlinedTextField(
        value, { onChange(DeviceLink.cleanCode(it)) },
        Modifier.fillMaxWidth().focusRequester(focus), enabled = enabled, singleLine = true,
        placeholder = { Text("ABCD 2345", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, keyboardType = KeyboardType.Ascii, autoCorrectEnabled = false),
        textStyle = MaterialTheme.typography.headlineSmall.copy(textAlign = TextAlign.Center, letterSpacing = 4.sp, fontWeight = FontWeight.Bold),
    )
}

/** Types the code shown by "add a device" on the other device, and pairs both. */
@Composable
internal fun EnterCodeDialog(onDismiss: () -> Unit) {
    val buzz = com.sanobld.laststats.core.rememberHaptics()
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        icon = { Icon(Icons.Rounded.Dialpad, null) },
        title = { Text(tx("dev_enter_code")) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tx("dev_enter_code_s"), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(16.dp))
                CodeField(code, { code = it; error = null }, enabled = !busy)
                if (busy) {
                    Spacer(Modifier.height(12.dp))
                    M3LoadingIndicator(size = 32.dp, color = MaterialTheme.colorScheme.primary)
                }
                error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = com.sanobld.laststats.core.L.commonCancel,
                onDismiss = onDismiss,
                confirmLabel = tx("dev_connect"),
                confirmEnabled = code.length == LINK_CODE_LENGTH && !busy,
                onConfirm = {
                    busy = true
                    scope.launch {
                        val (r, dev) = DeviceLink.pairWithCode(code)
                        busy = false
                        if (r == DeviceLink.Result.Ok && dev != null) {
                            M3Overlay.toast(tx("dev_paired_with", mapOf("name" to dev.name)), com.sanobld.laststats.core.M3Haptic.Success)
                            onDismiss()
                        } else {
                            error = if (r == DeviceLink.Result.Unreachable || r == DeviceLink.Result.Refused) tx("dev_code_wrong") else tx("dev_refused")
                            buzz(M3Haptic.Error)
                        }
                    }
                },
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
        confirmButton = { com.sanobld.laststats.ui.components.M3DialogButtons(com.sanobld.laststats.core.L.commonCancel, onDismiss, null, {}) },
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
    val offer by DeviceLink.offer.collectAsState()
    offer?.let { SendSetupDialog(it) { DeviceLink.offer.value = null } }
    val transfer by DeviceLink.transfer.collectAsState()
    val receiving by DeviceLink.receiving.collectAsState()
    // Ended after its dialog was closed: a failure is said here
    LaunchedEffect(transfer, offer) {
        val t = transfer ?: return@LaunchedEffect
        val result = t.result ?: return@LaunchedEffect
        if (offer != null) return@LaunchedEffect
        if (result != DeviceLink.Result.Ok) M3Overlay.toast(resultText(result, t.device.name))
        DeviceLink.transfer.value = null
    }
    val working = receiving?.let { tx("dev_receiving", mapOf("name" to it)) }
        ?: transfer?.takeIf { it.sending && offer == null }?.let { tx("dev_sending", mapOf("name" to it.device.name)) }
    working?.let { WorkingPill(it) }
    val linking by DeviceLink.linking.collectAsState()
    linking?.let { LinkingDialog(it) }
    val ringFrom by DeviceLink.ringing.collectAsState()
    val got by DeviceLink.received.collectAsState()
    ringFrom?.let { from ->
        // Found with "make it ring": vibrates until the person answers (a minute at most)
        val buzz = com.sanobld.laststats.core.rememberPlatformHaptics()
        LaunchedEffect(from) {
            repeat(60) {
                buzz(com.sanobld.laststats.core.M3Haptic.Heavy)
                kotlinx.coroutines.delay(1_000)
            }
            DeviceLink.ringing.value = null
        }
        AlertDialog(
            onDismissRequest = { DeviceLink.ringing.value = null },
            icon = { Icon(Icons.Rounded.NotificationsActive, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.primary) },
            title = { Text(tx("dev_ringing_t", mapOf("name" to from)), textAlign = TextAlign.Center) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(null, {}, tx("dev_found"), { DeviceLink.ringing.value = null })
            },
        )
        return
    }
    got?.let { (from, text) ->
        val isLink = text.startsWith("http://") || text.startsWith("https://")
        AlertDialog(
            onDismissRequest = { DeviceLink.received.value = null },
            icon = { Icon(if (isLink) Icons.Rounded.Link else Icons.Rounded.Send, null) },
            title = { Text(tx("dev_got_text", mapOf("name" to from))) },
            text = {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(text, style = MaterialTheme.typography.bodyMedium, maxLines = 12)
                }
            },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = tx("dev_copy"),
                    onDismiss = { M3Overlay.copy(text, tx("dev_copied")); DeviceLink.received.value = null },
                    confirmLabel = if (isLink) tx("dev_open_link") else tx("dev_ok"),
                    onConfirm = {
                        if (isLink) M3Overlay.openUrl(text)
                        DeviceLink.received.value = null
                    },
                )
            },
        )
        return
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

/** A scanned QR code being connected, or why it could not be. */
@Composable
private fun LinkingDialog(state: Linking) {
    val failed = state as? Linking.Failed
    fun close() { DeviceLink.linking.value = null }
    AlertDialog(
        onDismissRequest = ::close,
        icon = { Icon(Icons.Rounded.Devices, null) },
        title = { Text(state.target.name, textAlign = TextAlign.Center) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                if (failed == null) {
                    M3LoadingIndicator(size = 40.dp, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.height(12.dp))
                    Text(tx("dev_link_trying"), textAlign = TextAlign.Center)
                } else {
                    Text(
                        tx(if (failed.refused) "dev_link_refused" else if (failed.sameNetwork) "dev_link_blocked" else "dev_link_apart"),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = com.sanobld.laststats.core.L.commonCancel,
                onDismiss = ::close,
                confirmLabel = if (failed != null) tx("dev_link_retry") else null,
                onConfirm = { close(); DeviceLink.connectQr(state.target) },
            )
        },
    )
}

/** A transfer under way, floating above every page and every dialog without taking a touch from them. */
@Composable
private fun WorkingPill(text: String) {
    Popup(alignment = Alignment.BottomCenter, offset = IntOffset(0, -with(LocalDensity.current) { 112.dp.roundToPx() })) {
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer, shadowElevation = 6.dp) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                M3LoadingIndicator(size = 24.dp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
        }
    }
}

/** What the person can send to a new device. The account always goes. */
@Composable
private fun SendSetupDialog(d: PairedDevice, onDismiss: () -> Unit) {
    var keys by remember { mutableStateOf(true) }
    var spotify by remember { mutableStateOf(true) }
    var look by remember { mutableStateOf(true) }
    var layout by remember { mutableStateOf(true) }
    var notifications by remember { mutableStateOf(true) }
    var library by remember { mutableStateOf(true) }
    var history by remember { mutableStateOf(true) }
    val transfer by DeviceLink.transfer.collectAsState()
    val mine = transfer?.takeIf { it.device.id == d.id }
    val busy = transfer?.sending == true
    val failed = mine?.result?.takeIf { it != DeviceLink.Result.Ok }
    // Done: the dialog closes by itself
    LaunchedEffect(mine?.result) {
        if (mine?.result == DeviceLink.Result.Ok) {
            DeviceLink.transfer.value = null
            onDismiss()
        }
    }
    fun close() {
        if (!busy) DeviceLink.transfer.value = null
        onDismiss()
    }

    @Composable
    fun choice(label: String, checked: Boolean, onChange: (Boolean) -> Unit, locked: Boolean = false) {
        val enabled = !busy && !locked
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(checked, null, Modifier.padding(8.dp), enabled = enabled)
            Text(label, style = MaterialTheme.typography.bodyMedium)
        }
    }

    AlertDialog(
        onDismissRequest = { close() },
        icon = { Icon(platformIcon(d.platform), null) },
        title = { Text(tx("dev_send_to", mapOf("name" to d.name)), textAlign = TextAlign.Center) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (d.relay) Text(tx("dev_link_relay"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
                choice(tx("dev_w_account"), true, {}, locked = true)
                choice(tx("dev_w_keys"), keys, { keys = it })
                choice(tx("dev_w_spotify"), spotify, { spotify = it })
                choice(tx("dev_w_look"), look, { look = it })
                choice(tx("dev_w_layout"), layout, { layout = it })
                choice(tx("dev_w_notifs"), notifications, { notifications = it })
                choice(tx("dev_w_library"), library, { library = it })
                choice(tx("dev_w_history"), history, { history = it })
                if (busy) {
                    Spacer(Modifier.height(12.dp))
                    M3LoadingIndicator(size = 32.dp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                failed?.let { Text(resultText(it, d.name), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = if (busy) null else com.sanobld.laststats.core.L.commonCancel,
                onDismiss = { close() },
                confirmLabel = tx(if (busy) "dev_background" else "dev_send_btn"),
                onConfirm = {
                    if (busy) close()
                    else DeviceLink.startSetup(
                        d,
                        BackupOptions(
                            includeSecretKey = keys, includeSpotify = spotify, includeThemes = look, includeDashboard = layout,
                            includeNotifications = notifications, includeProfiles = library, includeFolders = library,
                            includeLibrary = library, includeScrobbles = history,
                        ),
                    )
                },
            )
        },
    )
}

/**
 * First sign-in on a new device: it shows a QR code and a code. A device already signed in scans or types it
 * (Settings > Devices), then picks what to send.
 */
@Composable
fun SetupLinkDialog(onDismiss: () -> Unit, onSignedIn: () -> Unit) {
    val settings = AppContainer.instance.settings
    DisposableEffect(Unit) {
        DeviceLink.openAdding()
        onDispose { DeviceLink.closeAdding() }
    }
    val username by settings.collectAsState(com.sanobld.laststats.data.local.Prefs.username)
    // The account arrives from the other device: signed in as soon as it lands
    LaunchedEffect(username) {
        if (username.isNotEmpty()) onSignedIn()
    }
    val paired by DeviceLink.paired.collectAsState()
    val start = remember { paired.associate { it.id to it.secret } }
    val linked = paired.lastOrNull { start[it.id] != it.secret }
    val code by DeviceLink.linkCode.collectAsState()
    val token by DeviceLink.qrToken.collectAsState()
    val running by DeviceLink.running.collectAsState()
    var payload by remember { mutableStateOf<String?>(null) }
    var offline by remember { mutableStateOf(false) }
    LaunchedEffect(token, running) {
        offline = false
        repeat(20) {
            payload = DeviceLink.qrPayload()
            if (payload != null) return@LaunchedEffect
            kotlinx.coroutines.delay(250)
        }
        offline = true
    }
    val scheme = MaterialTheme.colorScheme
    var scanning by remember { mutableStateOf(false) }
    val joined by DeviceLink.joined.collectAsState()
    if (scanning) {
        ScanDialog(onDismiss = { scanning = false }) { target ->
            scanning = false
            DeviceLink.join(target)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Devices, null) },
        title = { Text(tx("dev_setup_t")) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(tx("dev_setup_how"), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(16.dp))
                Box(
                    Modifier.size(208.dp).clip(RoundedCornerShape(28.dp)).background(if (payload != null) androidx.compose.ui.graphics.Color.White else scheme.surfaceContainerHighest).padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    val p = payload
                    if (p != null) QrCode(p, androidx.compose.ui.graphics.Color.Black, Modifier.size(176.dp))
                    else if (!offline) M3LoadingIndicator(size = 44.dp, color = scheme.primary)
                    else Text(tx("dev_offline"), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(16.dp))
                if (code.isNotEmpty()) CodeView(code)
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    M3LoadingIndicator(size = 24.dp, color = scheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        joined?.let { tx("dev_setup_asked", mapOf("name" to it)) }
                            ?: linked?.let { tx("dev_setup_pick", mapOf("name" to it.name)) }
                            ?: tx("dev_setup_waiting"),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                // The other way round: this device has the camera, the other one (a computer) shows its code
                if (QrCamera.supported && joined == null) {
                    Spacer(Modifier.height(16.dp))
                    M3LabelButton(
                        tx("dev_setup_scan"), { scanning = true }, Modifier.fillMaxWidth(),
                        kind = M3ButtonKind.Tonal, icon = Icons.Rounded.QrCodeScanner, height = 44.dp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(tx("dev_setup_scan_s"), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = { com.sanobld.laststats.ui.components.M3DialogButtons(com.sanobld.laststats.core.L.commonCancel, onDismiss, null, {}) },
    )
}
