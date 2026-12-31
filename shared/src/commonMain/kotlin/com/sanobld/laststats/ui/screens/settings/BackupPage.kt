package com.sanobld.laststats.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.BoolPref
import com.sanobld.laststats.data.local.CrashLogStore
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.system.AppShare
import com.sanobld.laststats.system.AutoBackupService
import com.sanobld.laststats.system.BackgroundTasks
import com.sanobld.laststats.system.BackupOptions
import com.sanobld.laststats.system.BackupPreview
import com.sanobld.laststats.system.BackupService
import com.sanobld.laststats.system.ScrobbleConflictMode
import com.sanobld.laststats.system.SystemHost
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

// Export switches are remembered between visits. They start with "bk_opt_", not "ls_", so a backup never holds them.
private val optApiKey = BoolPref("bk_opt_api_key", true)
private val optSecretKey = BoolPref("bk_opt_secret_key", true)
private val optFolders = BoolPref("bk_opt_folders", true)
private val optThemes = BoolPref("bk_opt_themes", true)
private val optLibrary = BoolPref("bk_opt_library", true)
private val optDashboard = BoolPref("bk_opt_dashboard", true)
private val optNotifs = BoolPref("bk_opt_notifs", true)
private val optProfiles = BoolPref("bk_opt_profiles", true)
private val optScrobbles = BoolPref("bk_opt_scrobbles", false)

private class RestoreAsk(val preview: BackupPreview, val answer: CompletableDeferred<RestoreChoice?>)

private class RestoreChoice(val apiKey: Boolean, val secretKey: Boolean, val scrobbles: Boolean)

private fun two(n: Int) = n.toString().padStart(2, '0')

private fun fmtDate(ms: Long): String {
    val d = Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${two(d.dayOfMonth)}/${two(d.monthNumber)}/${d.year}"
}

private fun fmtSize(bytes: Int): String =
    if (bytes < 1024) "$bytes B" else "${(bytes / 102.4).toInt() / 10.0} KB"

/** Export, import, automatic backup and the crash log. */
@Composable
fun BackupPage(nav: NavController, part: String = "main") {
    val container = AppContainer.instance
    val settings = container.settings
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    val incApi by settings.collectAsState(optApiKey)
    val incSecret by settings.collectAsState(optSecretKey)
    val incFolders by settings.collectAsState(optFolders)
    val incThemes by settings.collectAsState(optThemes)
    val incLibrary by settings.collectAsState(optLibrary)
    val incDash by settings.collectAsState(optDashboard)
    val incNotifs by settings.collectAsState(optNotifs)
    val incProfiles by settings.collectAsState(optProfiles)
    val incScrobbles by settings.collectAsState(optScrobbles)

    val autoOn by settings.collectAsState(Prefs.autoBackupEnabled)
    val autoFreq by settings.collectAsState(Prefs.autoBackupFreq)
    val autoScrobbles by settings.collectAsState(Prefs.autoBackupIncludeScrobbles)
    val autoDir by settings.collectAsState(Prefs.autoBackupDir)
    val nextDue = if (autoOn) AutoBackupService.nextDueDate() else null

    var exporting by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var logBusy by remember { mutableStateOf(false) }
    var dirBusy by remember { mutableStateOf(false) }
    var logSize by remember { mutableStateOf<Int?>(null) }
    var logEntries by remember { mutableStateOf(emptyList<String>()) }
    var restoreAsk by remember { mutableStateOf<RestoreAsk?>(null) }
    var conflictAsk by remember { mutableStateOf<CompletableDeferred<ScrobbleConflictMode>?>(null) }
    var clearLogDialog by remember { mutableStateOf(false) }

    suspend fun refreshLogSize() {
        logSize = if (CrashLogStore.hasEntries()) CrashLogStore.read().encodeToByteArray().size else 0
        // One card per error, the latest first (a very long log stays light to show)
        logEntries = CrashLogStore.read().split("── ").map { it.trim() }.filter { it.isNotEmpty() }
            .takeLast(30).asReversed().map { it.take(3000) }
    }

    LaunchedEffect(Unit) { refreshLogSize() }

    fun export() {
        scope.launch {
            exporting = true
            val ok = try {
                BackupService.exportToFile(
                    BackupOptions(
                        includeApiKey = incApi,
                        includeSecretKey = incSecret,
                        includeFolders = incFolders,
                        includeThemes = incThemes,
                        includeLibrary = incLibrary,
                        includeDashboard = incDash,
                        includeNotifications = incNotifs,
                        includeProfiles = incProfiles,
                        includeScrobbles = incScrobbles,
                    ),
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                false
            }
            exporting = false
            M3Overlay.toast(if (ok) L.backupFileSaved else L.backupFileSaveFailed, if (ok) com.sanobld.laststats.core.M3Haptic.Success else com.sanobld.laststats.core.M3Haptic.Error)
        }
    }

    fun import() {
        scope.launch {
            importing = true
            try {
                val preview = BackupService.pickAndPreviewFile()
                if (preview == null) return@launch // cancelled, or the file cannot be read

                var restoreApi = preview.hasApiKey
                var restoreSecret = preview.hasSecretKey
                var restoreScrobbles = preview.hasScrobbles
                if (preview.hasApiKey || preview.hasSecretKey || preview.hasScrobbles) {
                    val answer = CompletableDeferred<RestoreChoice?>()
                    restoreAsk = RestoreAsk(preview, answer)
                    val choice = answer.await()
                    restoreAsk = null
                    if (choice == null) return@launch
                    restoreApi = choice.apiKey
                    restoreSecret = choice.secretKey
                    restoreScrobbles = choice.scrobbles
                }

                // Check the history first and ask before anything is written.
                var mode = ScrobbleConflictMode.KeepAnyway
                if (restoreScrobbles) {
                    val check = BackupService.checkScrobbles(preview.raw)
                    if (check.hasErrors) {
                        val wait = CompletableDeferred<ScrobbleConflictMode>()
                        conflictAsk = wait
                        mode = wait.await()
                        conflictAsk = null
                    }
                }

                // Once started, the restore goes to the end even if the page is left: never half a restore.
                val result = kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) {
                    BackupService.applyBackupJson(
                        preview.raw,
                        restoreApiKey = restoreApi,
                        restoreSecretKey = restoreSecret,
                        restoreScrobbles = restoreScrobbles,
                        scrobbleMode = mode,
                    )
                }
                M3Overlay.toast(if (result.success) L.importSuccess else L.importInvalidFormat, if (result.success) com.sanobld.laststats.core.M3Haptic.Success else com.sanobld.laststats.core.M3Haptic.Error)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                M3Overlay.toast(L.importInvalidFormat, com.sanobld.laststats.core.M3Haptic.Error)
            } finally {
                importing = false
                restoreAsk = null
                conflictAsk = null
            }
        }
    }

    val title = when (part) {
        "crash" -> L.settingsCrashLog
        "contents" -> tx("cs_contents")
        else -> L.settingsBackup
    }
    SettingsPageFrame(nav, title) {
        // Saving or restoring: a wavy Material circle at the top of the page, where it is seen
        androidx.compose.animation.AnimatedVisibility(part == "main" && (exporting || importing)) {
            com.sanobld.laststats.ui.components.M3BusyCard(if (exporting) tx("bk_busy_export") else tx("bk_busy_import"))
        }
        if (part == "main") {
            CloudSections()
            SettingsSection(tx("cs_nearby")) {
                row {
                    SettingActionRow(
                        Icons.Rounded.Devices, tx("dev_title"), subtitle = tx("cs_nearby_s"),
                        onClick = { nav.push("settings_devices") { n -> DevicesPage(n) } },
                    )
                }
            }
        }

        if (part == "main") SettingsSection(tx("cs_files")) {
            row {
                SettingTile(
                    title = L.settingsExport,
                    leading = {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(16.dp)).background(scheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (exporting) Box(Modifier.size(20.dp)) { M3Spinner(color = scheme.onPrimaryContainer) }
                            else Icon(Icons.Rounded.Upload, null, tint = scheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
                        }
                    },
                    subtitle = L.backupDownloadFile,
                    trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant) },
                    onClick = if (exporting) null else ({ export() }),
                )
            }
            row {
                SettingActionRow(
                    Icons.Rounded.Tune, tx("cs_contents"), subtitle = tx("cs_contents_s"),
                    onClick = { nav.push("settings_backup_contents") { n -> BackupPage(n, "contents") } },
                )
            }
        }

        if (part == "contents") SettingsSection(tx("cs_contents")) {
            row { SettingSwitchRow(Icons.Rounded.VpnKey, L.backupRestoreApiKeyLabel, incApi, { settings.put(optApiKey, it) }, subtitle = L.backupIncludeKeysDesc) }
            row { SettingSwitchRow(Icons.Rounded.Key, L.backupRestoreSecretKeyLabel, incSecret, { settings.put(optSecretKey, it) }) }
            row { SettingSwitchRow(Icons.Rounded.Folder, L.backupIncludeFoldersLabel, incFolders, { settings.put(optFolders, it) }, subtitle = L.backupIncludeFoldersDesc) }
            row { SettingSwitchRow(Icons.Rounded.Palette, L.backupIncludeThemesLabel, incThemes, { settings.put(optThemes, it) }, subtitle = L.backupIncludeThemesDesc) }
            row { SettingSwitchRow(Icons.Rounded.DashboardCustomize, tx("bk_dash_t"), incDash, { settings.put(optDashboard, it) }, subtitle = tx("bk_dash_s")) }
            row { SettingSwitchRow(Icons.Rounded.NotificationsActive, tx("bk_notif_t"), incNotifs, { settings.put(optNotifs, it) }, subtitle = tx("bk_notif_s")) }
            row { SettingSwitchRow(Icons.Rounded.MergeType, tx("bk_lib_t"), incLibrary, { settings.put(optLibrary, it) }, subtitle = tx("bk_lib_s")) }
            row { SettingSwitchRow(Icons.Rounded.Star, tx("bk_prof_t"), incProfiles, { settings.put(optProfiles, it) }, subtitle = tx("bk_prof_s")) }
            row {
                SettingSwitchRow(
                    Icons.Rounded.LibraryMusic,
                    L.backupIncludeScrobblesLabel,
                    incScrobbles,
                    { settings.put(optScrobbles, it) },
                    subtitle = "${L.backupIncludeScrobblesDesc} ${L.backupScrobblesSlowWarning}",
                )
            }
        }

        if (part == "main") SettingsSection(L.settingsImport) {
            row {
                SettingTile(
                    title = L.settingsImport,
                    leading = {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(16.dp)).background(scheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (importing) Box(Modifier.size(20.dp)) { M3Spinner(color = scheme.onSecondaryContainer) }
                            else Icon(Icons.Rounded.FolderOpen, null, tint = scheme.onSecondaryContainer, modifier = Modifier.size(22.dp))
                        }
                    },
                    subtitle = L.backupChooseFile,
                    trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant) },
                    onClick = if (importing) null else ({ import() }),
                )
            }
        }

        if (part == "main") SettingsSection(L.backupAutoTitle) {
            row {
                SettingSwitchRow(
                    Icons.Rounded.Schedule,
                    L.backupAutoEnableLabel,
                    autoOn,
                    { v ->
                        settings.put(Prefs.autoBackupEnabled, v)
                        BackgroundTasks.scheduleAll()
                    },
                    subtitle = L.backupAutoEnableDesc,
                )
            }
            if (autoOn) {
                row {
                    SettingChoiceRow(
                        icon = Icons.Rounded.EventRepeat,
                        title = L.backupAutoFreqLabel,
                        options = listOf(
                            ChoiceOption("daily", L.backupAutoFreqDaily),
                            ChoiceOption("weekly", L.backupAutoFreqWeekly),
                            ChoiceOption("monthly", L.backupAutoFreqMonthly),
                            ChoiceOption("yearly", L.backupAutoFreqYearly),
                        ),
                        value = autoFreq,
                        onChanged = { settings.put(Prefs.autoBackupFreq, it) },
                    )
                }
                row {
                    SettingSwitchRow(
                        Icons.Rounded.LibraryMusic,
                        L.backupIncludeScrobblesLabel,
                        autoScrobbles,
                        { settings.put(Prefs.autoBackupIncludeScrobbles, it) },
                        subtitle = L.backupScrobblesSlowWarning,
                    )
                }
                row {
                    SettingTile(
                        title = L.backupAutoFolderLabel,
                        icon = Icons.Rounded.FolderOpen,
                        subtitleContent = {
                            Text(
                                if (autoDir.isNotEmpty()) autoDir else L.backupAutoFolderDefault,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        trailing = {
                            if (dirBusy) Box(Modifier.size(16.dp)) { M3Spinner() }
                            else Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant)
                        },
                        onClick = if (dirBusy || !SystemHost.files.canPickFolder) null else ({
                            scope.launch {
                                dirBusy = true
                                try {
                                    val path = SystemHost.files.pickFolder()
                                    if (path != null) settings.put(Prefs.autoBackupDir, path)
                                } finally {
                                    dirBusy = false
                                }
                            }
                        }),
                    )
                }
                if (nextDue != null) {
                    row {
                        Text(
                            L.backupAutoNextLabel(fmtDate(nextDue)),
                            modifier = Modifier.padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 14.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (part == "main") {
            // The crash log is for bug reports: on its own page
            SettingsSection(tx("ap_sub_title")) {
                row {
                    SettingActionRow(
                        Icons.Rounded.BugReport, L.settingsCrashLog,
                        subtitle = tx("sub_crash_s"),
                        onClick = { nav.push("settings_backup_crash") { n -> BackupPage(n, "crash") } },
                    )
                }
            }
        }

        if (part == "crash") SettingsSection(L.settingsCrashLog) {
            row {
                SettingTile(
                    title = L.settingsCrashLog,
                    leading = {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(16.dp)).background(scheme.tertiaryContainer),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Description, null, tint = scheme.onTertiaryContainer, modifier = Modifier.size(22.dp)) }
                    },
                    subtitle = when (val n = logSize) {
                        null -> L.backupCrashLogDesc
                        0 -> L.backupCrashLogEmpty
                        else -> fmtSize(n)
                    },
                )
            }
            row {
                Box(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 14.dp)) {
                    SettingActionGroup(
                        listOf(
                            ActionGroupItem(
                                label = L.backupCrashLogShare,
                                icon = if (logBusy) null else Icons.Rounded.IosShare,
                                onClick = if (logBusy || (logSize ?: 0) == 0) null else ({
                                    scope.launch {
                                        logBusy = true
                                        try {
                                            if (!CrashLogStore.hasEntries()) {
                                                M3Overlay.toast(L.backupCrashLogEmpty)
                                            } else {
                                                AppShare.shareFile(CrashLogStore.path(), "LastStats — crash_log.txt", "text/plain")
                                            }
                                        } finally {
                                            logBusy = false
                                        }
                                    }
                                }),
                            ),
                            ActionGroupItem(
                                label = tx("crash_copy"),
                                icon = Icons.Rounded.ContentCopy,
                                onClick = if (logEntries.isEmpty()) null else ({
                                    scope.launch { M3Overlay.copy(CrashLogStore.read(), tx("crash_copy") + " ✓") }
                                }),
                            ),
                            ActionGroupItem(
                                label = L.backupCrashLogClear,
                                icon = Icons.Rounded.DeleteOutline,
                                danger = true,
                                onClick = if ((logSize ?: 0) == 0) null else ({ clearLogDialog = true }),
                            ),
                        ),
                    )
                }
            }
        }

        // The log itself, newest first, readable and selectable without sending it anywhere
        if (part == "crash" && logEntries.isNotEmpty()) SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (entry in logEntries) {
                    Text(
                        entry,
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(scheme.surfaceContainerLow).padding(14.dp),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(scheme.errorContainer.copy(alpha = 0.3f))
                .border(1.dp, scheme.error.copy(alpha = 0.25f), RoundedCornerShape(28.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.WarningAmber, null, tint = scheme.error, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(10.dp))
            Text(L.backupOverwriteWarning, style = MaterialTheme.typography.bodySmall, color = scheme.error)
        }
    }

    val ask = restoreAsk
    if (ask != null) {
        val p = ask.preview
        var api by remember(ask) { mutableStateOf(p.hasApiKey) }
        var secret by remember(ask) { mutableStateOf(p.hasSecretKey) }
        var scr by remember(ask) { mutableStateOf(p.hasScrobbles) }
        AlertDialog(
            onDismissRequest = { ask.answer.complete(null) },
            title = { Text(L.backupRestoreKeysTitle) },
            text = {
                Column {
                    Text(if (p.service != com.sanobld.laststats.core.Service.LFM) com.sanobld.laststats.core.txFor(p.service, "bk_keys_desc_lb") else L.backupRestoreKeysDesc)
                    val at = p.exportedAt
                    if (at != null) {
                        Spacer(Modifier.height(6.dp))
                        Text(L.backupExportedOn(fmtDate(at)), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    if (p.hasApiKey) CheckRow(L.backupRestoreApiKeyLabel, api) { api = it }
                    if (p.hasSecretKey) CheckRow(L.backupRestoreSecretKeyLabel, secret) { secret = it }
                    if (p.hasScrobbles) CheckRow(L.backupIncludeScrobblesLabel, scr) { scr = it }
                }
            },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel,
                    onDismiss = { ask.answer.complete(null) },
                    confirmLabel = L.commonApply,
                    onConfirm = { ask.answer.complete(RestoreChoice(api, secret, scr)) },
                )
            },
        )
    }

    val conflict = conflictAsk
    if (conflict != null) {
        AlertDialog(
            onDismissRequest = { conflict.complete(ScrobbleConflictMode.CancelScrobbles) },
            title = { Text(L.backupScrobblesErrorTitle) },
            text = { Text(L.backupScrobblesErrorDesc) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.backupScrobblesCancel, onDismiss = { conflict.complete(ScrobbleConflictMode.CancelScrobbles) },
                    middleLabel = L.backupScrobblesSkipRefetch, onMiddle = { conflict.complete(ScrobbleConflictMode.SkipAndRefetch) },
                    confirmLabel = L.backupScrobblesKeepAnyway, onConfirm = { conflict.complete(ScrobbleConflictMode.KeepAnyway) },
                )
            },
        )
    }

    if (clearLogDialog) {
        AlertDialog(
            onDismissRequest = { clearLogDialog = false },
            title = { Text(L.backupCrashLogClearConfirm) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel,
                    onDismiss = { clearLogDialog = false },
                    confirmLabel = L.backupCrashLogClear,
                    onConfirm = {
                        clearLogDialog = false
                        scope.launch {
                            CrashLogStore.clear()
                            logSize = 0
                            logEntries = emptyList()
                            M3Overlay.toast(L.backupCrashLogCleared)
                        }
                    },
                    destructive = true,
                )
            },
        )
    }
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
