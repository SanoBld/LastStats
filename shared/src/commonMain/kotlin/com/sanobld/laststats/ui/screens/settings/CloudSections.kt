package com.sanobld.laststats.ui.screens.settings

// settings-search: backup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToDrive
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState as collectFlowAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.AppVisibility
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.timeAgo
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.system.BackupService
import com.sanobld.laststats.system.sync.CloudSync
import com.sanobld.laststats.system.sync.GoogleAuth
import com.sanobld.laststats.system.sync.SyncCategory
import com.sanobld.laststats.system.sync.SyncError
import com.sanobld.laststats.system.sync.SyncException
import com.sanobld.laststats.system.sync.SyncStatus
import com.sanobld.laststats.ui.components.M3BusyCard
import com.sanobld.laststats.ui.components.M3DialogButtons
import com.sanobld.laststats.ui.components.M3LoadingIndicator
import com.sanobld.laststats.ui.components.M3Overlay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** What the last sync says, in words. */
fun syncStatusText(s: SyncStatus): String = when {
    s.running -> tx("cs_running")
    s.error != null -> syncErrorText(s.error)
    s.lastSync == 0L -> tx("cs_never")
    else -> tx("cs_last", mapOf("when" to timeAgo(s.lastSync / 1000)))
}

fun syncErrorText(e: SyncError): String = tx(
    when (e) {
        SyncError.Network -> "cs_err_network"
        SyncError.Auth -> "cs_err_auth"
        SyncError.Quota -> "cs_err_quota"
        SyncError.Server -> "cs_err_server"
        SyncError.Password -> "cs_err_password"
        SyncError.Config -> "cs_err_config"
    },
)

private fun categoryIcon(c: SyncCategory) = when (c) {
    SyncCategory.Account -> Icons.Rounded.VpnKey
    SyncCategory.Look -> Icons.Rounded.Palette
    SyncCategory.Layout -> Icons.Rounded.DashboardCustomize
    SyncCategory.Notifications -> Icons.Rounded.NotificationsActive
    SyncCategory.Library -> Icons.Rounded.Star
    SyncCategory.General -> Icons.Rounded.Tune
    SyncCategory.History -> Icons.Rounded.History
}

/** Cloud sync on the "Backup and sync" page: connect, state, what this device shares. */
@Composable
fun CloudSections() {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val provider by settings.collectAsState(CloudSync.provider)
    val status by CloudSync.status.collectFlowAsState()
    val password by settings.collectAsState(CloudSync.password)
    val fromCloud by settings.collectAsState(CloudSync.historyFromCloud)
    val cloudBackup by settings.collectAsState(CloudSync.cloudBackup)
    val email by settings.collectAsState(GoogleAuth.email)

    var connect by remember { mutableStateOf<String?>(null) }
    var askPassword by remember { mutableStateOf(false) }
    var askWipe by remember { mutableStateOf(false) }
    var askLeave by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    val on = provider.isNotEmpty()

    SettingsStatusCard(
        on = on && status.error == null,
        iconOn = if (status.running) Icons.Rounded.CloudSync else Icons.Rounded.CloudDone,
        iconOff = Icons.Rounded.CloudOff,
        title = if (on) tx("cs_on", mapOf("where" to if (provider == "drive") "Google Drive" else tx("cs_server"))) else tx("cs_off"),
        subtitle = if (on) listOf(syncStatusText(status), if (provider == "drive") email else "").filter { it.isNotEmpty() }.joinToString(" · ")
        else tx("cs_off_s"),
    )

    if (!on) {
        SettingsSection(tx("cs_connect"), footer = tx("cs_how")) {
            if (GoogleAuth.available) {
                row { SettingActionRow(Icons.Rounded.AddToDrive, "Google Drive", subtitle = tx("cs_drive_s"), onClick = { connect = "drive" }) }
            }
            row { SettingActionRow(Icons.Rounded.Dns, tx("cs_server_t"), subtitle = tx("cs_server_s"), onClick = { connect = "dav" }) }
        }
    } else {
        SettingsSection(tx("cs_actions")) {
            row {
                SettingActionRow(
                    Icons.Rounded.CloudSync, tx("cs_now"), subtitle = syncStatusText(status),
                    onClick = if (status.running) null else ({ scope.launch { CloudSync.sync() } }),
                )
            }
            if (status.error == SyncError.Auth && provider == "drive") {
                row { SettingActionRow(Icons.Rounded.AddToDrive, tx("cs_reconnect"), onClick = { connect = "drive" }) }
            } else if (status.error != null && provider == "dav") {
                row { SettingActionRow(Icons.Rounded.Dns, tx("cs_reconnect"), onClick = { connect = "dav" }) }
            }
        }
        SettingsSection(tx("cs_share"), footer = tx("cs_share_note")) {
            for (c in SyncCategory.entries) {
                row {
                    val value by settings.collectAsState(c.pref)
                    SettingSwitchRow(
                        categoryIcon(c), tx("cs_cat_${c.id}"), value,
                        { v -> settings.put(c.pref, v); if (v) scope.launch { CloudSync.sync() } },
                        subtitle = tx("cs_cat_${c.id}_s"),
                    )
                }
            }
        }
        SettingsSection(tx("cs_options")) {
            row {
                SettingActionRow(
                    Icons.Rounded.Lock, tx("cs_password"),
                    subtitle = tx(if (password.isEmpty()) "cs_password_off" else "cs_password_on"),
                    onClick = { askPassword = true },
                )
            }
            row {
                SettingSwitchRow(
                    Icons.Rounded.DataSaverOn, tx("cs_from_cloud"), fromCloud,
                    { settings.put(CloudSync.historyFromCloud, it) }, subtitle = tx("cs_from_cloud_s"),
                )
            }
            row {
                SettingSwitchRow(
                    Icons.Rounded.Cloud, tx("cs_backup"), cloudBackup,
                    { v -> settings.put(CloudSync.cloudBackup, v); if (v) scope.launch { CloudSync.sync() } }, subtitle = tx("cs_backup_s"),
                )
            }
            row {
                SettingActionRow(
                    Icons.Rounded.CloudDownload, tx("cs_restore"), subtitle = tx("cs_restore_s"),
                    onClick = if (restoring) null else ({
                        scope.launch {
                            restoring = true
                            val ok = try {
                                val raw = CloudSync.latestBackup()?.let { BackupService.readBackup(it) }
                                // Brings back what was lost: the history is merged, nothing on the device is removed
                                raw != null && BackupService.applyBackupJson(raw, restoreScrobbles = true).success
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                false
                            }
                            restoring = false
                            M3Overlay.toast(tx(if (ok) "cs_restored" else "cs_no_backup"), if (ok) M3Haptic.Success else M3Haptic.Error)
                        }
                    }),
                )
            }
            row { SettingActionRow(Icons.Rounded.LinkOff, tx("cs_disconnect"), subtitle = tx("cs_disconnect_s"), onClick = { askLeave = true }) }
            row { SettingActionRow(Icons.Rounded.DeleteForever, tx("cs_wipe"), subtitle = tx("cs_wipe_s"), danger = true, onClick = { askWipe = true }) }
        }
        if (restoring) M3BusyCard(tx("bk_busy_import"))
    }

    connect?.let { kind -> CloudConnectDialog(kind, onDismiss = { connect = null }) }
    if (askPassword) PasswordDialog(password) { askPassword = false }
    if (askLeave) ConfirmDialog(tx("cs_disconnect"), tx("cs_disconnect_s"), { askLeave = false }) { scope.launch { CloudSync.disconnect() } }
    if (askWipe) {
        ConfirmDialog(tx("cs_wipe"), tx("cs_wipe_confirm"), { askWipe = false }, destructive = true) {
            scope.launch {
                try {
                    CloudSync.wipe()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    M3Overlay.toast(syncErrorText((e as? SyncException)?.kind ?: SyncError.Network), M3Haptic.Error)
                }
            }
        }
    }
}

@Composable
private fun ConfirmDialog(title: String, body: String, onDismiss: () -> Unit, destructive: Boolean = false, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            M3DialogButtons(
                dismissLabel = L.commonCancel, onDismiss = onDismiss, confirmLabel = tx("cs_ok"),
                onConfirm = { onDismiss(); onConfirm() }, destructive = destructive,
            )
        },
    )
}

@Composable
private fun PasswordDialog(current: String, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf(current) }
    var busy by remember { mutableStateOf(false) }
    var wrong by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(tx("cs_password")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tx("cs_password_help"), style = MaterialTheme.typography.bodySmall)
                Field(text, { text = it; wrong = false }, tx("cs_password"), secret = true)
                if (wrong) Text(tx("cs_err_password"), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            M3DialogButtons(
                dismissLabel = L.commonCancel, onDismiss = onDismiss, confirmLabel = tx("cs_ok"), confirmEnabled = !busy,
                onConfirm = {
                    busy = true
                    scope.launch {
                        val ok = try {
                            CloudSync.changePassword(text)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                        busy = false
                        if (ok) onDismiss() else wrong = true
                    }
                },
            )
        },
    )
}

@Composable
private fun Field(value: String, onChange: (String) -> Unit, label: String, secret: Boolean = false, url: Boolean = false) {
    OutlinedTextField(
        value, onChange, Modifier.fillMaxWidth(), label = { Text(label) }, singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (secret) KeyboardType.Password else if (url) KeyboardType.Uri else KeyboardType.Text),
    )
}

/**
 * Connects Google Drive ([kind] "drive") or a WebDAV server ("dav"), asks which side wins when both already hold
 * something, then syncs. [onDone] runs after a successful first sync.
 */
@Composable
fun CloudConnectDialog(kind: String, onDismiss: () -> Unit, askSide: Boolean = true, onDone: () -> Unit = {}) {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(settings.get(CloudSync.davUrl)) }
    var user by remember { mutableStateOf(settings.get(CloudSync.davUser)) }
    var pass by remember { mutableStateOf("") }
    var secretPass by remember { mutableStateOf("") }
    var code by remember { mutableStateOf<GoogleAuth.Code?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var side by remember { mutableStateOf(false) }
    var waiting by remember { mutableStateOf<GoogleAuth.Waiting?>(null) }
    var checked by remember { mutableStateOf(false) }
    var attempt by remember { mutableStateOf(0) }
    val appVisible by AppVisibility.visible.collectFlowAsState()

    fun fail(e: Exception) {
        busy = false
        val kind_ = (e as? SyncException)?.kind ?: SyncError.Network
        // The exact answer under the short sentence, so a problem can be told apart from another
        error = if (e.message == GoogleAuth.NO_DRIVE_SCOPE) tx("cs_google_scope")
        else listOfNotNull(syncErrorText(kind_), e.message?.takeIf { it != kind_.name }).joinToString("\n")
    }

    suspend fun finish(deviceWins: Boolean) {
        busy = true
        val ok = CloudSync.sync(deviceWins = deviceWins)
        busy = false
        if (ok) {
            M3Overlay.toast(tx("cs_done"), M3Haptic.Success)
            onDone()
        } else {
            CloudSync.status.value.error?.let { M3Overlay.toast(syncErrorText(it), M3Haptic.Error) }
        }
        onDismiss()
    }

    /** The provider is set only once the cloud answers. */
    suspend fun open() {
        val before = settings.get(CloudSync.provider)
        if (before.isEmpty()) CloudSync.forgetMemory()
        settings.put(CloudSync.provider, kind)
        if (secretPass.isNotEmpty()) settings.put(CloudSync.password, secretPass)
        try {
            val has = CloudSync.cloudHasData()
            // A device that is already set up chooses; a fresh one simply takes what the cloud holds
            if (has && askSide && before.isEmpty() && settings.get(com.sanobld.laststats.data.local.Prefs.username).isNotEmpty()) {
                busy = false
                side = true
            } else {
                finish(false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            settings.put(CloudSync.provider, before)
            // A sign-in Google no longer accepts is dropped, so the next try asks for a new code
            if (kind == "drive" && (e as? SyncException)?.kind == SyncError.Auth) GoogleAuth.forget()
            fail(e)
        }
    }

    if (kind == "drive") {
        // Back from the browser: ask Google at once
        LaunchedEffect(appVisible) { if (appVisible) GoogleAuth.checkNow() }
        LaunchedEffect(attempt) {
            try {
                error = null
                if (!(GoogleAuth.signedIn && settings.get(CloudSync.provider).isEmpty())) {
                    val c = GoogleAuth.start()
                    code = c
                    GoogleAuth.await(c) { waiting = it }
                    code = null
                }
                busy = true
                open()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                code = null
                fail(e)
            }
        }
    }

    if (side) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(tx("cs_side_t")) },
            text = { Text(tx("cs_side_s")) },
            confirmButton = {
                M3DialogButtons(
                    dismissLabel = tx("cs_side_device"), onDismiss = { side = false; scope.launch { finish(true) } },
                    confirmLabel = tx("cs_side_cloud"), onConfirm = { side = false; scope.launch { finish(false) } },
                )
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (kind == "drive") "Google Drive" else tx("cs_server_t")) },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (kind == "drive") {
                    val c = code
                    if (c != null) {
                        Text(tx("cs_code_s", mapOf("url" to c.url.removePrefix("https://"))), textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        Text(c.user, fontSize = 30.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                        FilledTonalButton(onClick = { checked = true; GoogleAuth.checkNow() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text(tx("cs_google_check"))
                        }
                        val state = when {
                            waiting == GoogleAuth.Waiting.Network -> "cs_google_offline"
                            checked && waiting == GoogleAuth.Waiting.Google -> "cs_google_notyet"
                            else -> "cs_google_waiting"
                        }
                        Text(tx(state), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    Text(tx("cs_server_help"), style = MaterialTheme.typography.bodySmall)
                    Field(url, { url = it; error = null }, tx("cs_url"), url = true)
                    Field(user, { user = it; error = null }, tx("cs_user"))
                    Field(pass, { pass = it; error = null }, tx("cs_app_password"), secret = true)
                }
                Field(secretPass, { secretPass = it }, tx("cs_password_optional"), secret = true)
                if (busy || (kind == "drive" && code == null && error == null)) {
                    Spacer(Modifier.height(4.dp))
                    M3LoadingIndicator(size = 32.dp, color = MaterialTheme.colorScheme.primary, modifier = Modifier.align(Alignment.CenterHorizontally))
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                if (kind == "drive" && error != null && !busy) {
                    FilledTonalButton(onClick = { error = null; checked = false; waiting = null; attempt++ }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(tx("cs_google_retry"))
                    }
                }
            }
        },
        confirmButton = {
            val c = code
            M3DialogButtons(
                dismissLabel = L.commonCancel,
                onDismiss = onDismiss,
                confirmLabel = if (kind == "drive") tx("cs_open_google") else tx("cs_connect_btn"),
                confirmEnabled = !busy && (if (kind == "drive") c != null else url.isNotBlank() && user.isNotBlank() && pass.isNotBlank()),
                onConfirm = {
                    if (kind == "drive") {
                        if (c != null) {
                            M3Overlay.copy(c.user, tx("cs_code_copied"))
                            M3Overlay.openUrl(c.url)
                        }
                    } else if (!url.trim().startsWith("https://")) {
                        error = tx("cs_https")
                    } else {
                        busy = true
                        settings.put(CloudSync.davUrl, url.trim())
                        settings.put(CloudSync.davUser, user.trim())
                        settings.put(CloudSync.davPassword, pass)
                        scope.launch { open() }
                    }
                },
            )
        },
    )
}
