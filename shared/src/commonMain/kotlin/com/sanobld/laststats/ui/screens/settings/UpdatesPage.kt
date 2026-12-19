package com.sanobld.laststats.ui.screens.settings

import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallDesktop
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.nowMillis
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.DownloadKind
import com.sanobld.laststats.data.model.UpdateChannel
import com.sanobld.laststats.data.model.UpdateInfo
import com.sanobld.laststats.data.remote.UpdateService
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.components.MarkdownLite
import com.sanobld.laststats.ui.components.UpdateSheets
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.screens.home.HomeUpdate
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** "5 Mar 2026" from epoch milliseconds. */
internal fun fmtReleaseDate(ms: Long): String {
    val d = Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.currentSystemDefault()).date
    return SettingsLogic.longDate(d.year, d.monthNumber, d.dayOfMonth, L.months)
}

internal fun downloadIcon(k: DownloadKind): ImageVector = when (k) {
    DownloadKind.Apk -> Icons.Rounded.Download
    DownloadKind.Installer -> Icons.Rounded.InstallDesktop
    DownloadKind.Zip -> Icons.Rounded.FolderZip
    DownloadKind.None -> Icons.Rounded.OpenInNew
}

/** Update check, update channel and the link to the version history. */
@Composable
fun UpdatesPage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val auto by settings.collectAsState(Prefs.autoUpdateCheck)
    val beta by settings.collectAsState(Prefs.betaChannel)
    var info by remember { mutableStateOf<UpdateInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var expanded by remember { mutableStateOf(false) }

    suspend fun check() {
        checking = true
        error = null
        try {
            val r = UpdateService.checkForUpdate(if (settings.get(Prefs.betaChannel)) UpdateChannel.Beta else UpdateChannel.Stable)
            settings.put(Prefs.lastUpdateCheck, nowMillis())
            info = r
            HomeUpdate.set(r)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            error = L.settingsCheckFailed
        }
        checking = false
    }

    LaunchedEffect(Unit) {
        if (!settings.get(Prefs.autoUpdateCheck)) return@LaunchedEffect
        if (nowMillis() - settings.get(Prefs.lastUpdateCheck) < 24L * 60 * 60 * 1000) {
            info = HomeUpdate.info.value
            return@LaunchedEffect
        }
        check()
    }

    val lastCheck by settings.collectAsState(Prefs.lastUpdateCheck)

    SettingsPageFrame(nav, L.settingsUpdates) {
        VersionHero(
            beta = beta,
            checking = checking,
            error = error,
            available = info?.version,
            lastCheck = lastCheck,
            onCheck = { scope.launch { check() } },
        )
        val u = info
        if (u != null) {
            // The banner pops in with a bounce; its badge turns slowly
            com.sanobld.laststats.ui.theme.M3PopIn(key = u.version) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(scheme.tertiaryContainer)
                    .padding(16.dp)
                    .animateContentSize(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val spin = com.sanobld.laststats.ui.theme.rememberLoop(12000)
                    M3CookieBadge(color = scheme.tertiary, size = 48.dp, modifier = Modifier.graphicsLayer { rotationZ = spin.value * 360f }) {
                        Icon(
                            Icons.Rounded.SystemUpdate, null, tint = scheme.onTertiary,
                            modifier = Modifier.graphicsLayer { rotationZ = -spin.value * 360f },
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                L.settingsUpdateBanner(u.version),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = scheme.onTertiaryContainer,
                                modifier = Modifier.weight(1f),
                            )
                            if (u.isBeta) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "BETA",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = scheme.onTertiaryContainer,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(scheme.onTertiaryContainer.copy(alpha = 0.15f))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        val at = u.publishedAt
                        if (at != null) {
                            Text(
                                L.updatesPublishedOn(fmtReleaseDate(at)),
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onTertiaryContainer.copy(alpha = 0.7f),
                            )
                        }
                    }
                }
                if (u.notes.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    val short = remember(u.notes) { com.sanobld.laststats.ui.components.MarkdownParser.preview(u.notes, 360) }
                    val long = short.length < u.notes.trim().length
                    MarkdownLite(
                        text = if (long && !expanded) short else u.notes,
                        style = MaterialTheme.typography.bodySmall.copy(color = scheme.onTertiaryContainer.copy(alpha = 0.85f)),
                        linkColor = scheme.onTertiaryContainer,
                    )
                    if (long) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .m3Clickable(onClick = { expanded = !expanded }, shape = RoundedCornerShape(12.dp)),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                if (expanded) L.commonSeeLess else L.commonSeeMore,
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.onTertiaryContainer,
                                fontWeight = FontWeight.Bold,
                            )
                            Icon(
                                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                null, tint = scheme.onTertiaryContainer, modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                SettingActionGroup(
                    buildList {
                        add(
                            ActionGroupItem(
                                label = if (u.hasDownload) L.settingsDownload else L.settingsViewRelease,
                                icon = downloadIcon(u.downloadKind),
                                primary = true,
                                onClick = { UpdateSheets.installOrOpen(u) },
                            ),
                        )
                        if (u.hasDownload) {
                            add(
                                ActionGroupItem(
                                    label = L.settingsViewRelease,
                                    icon = Icons.Rounded.OpenInNew,
                                    onClick = { M3Overlay.openUrl(u.releaseUrl) },
                                ),
                            )
                        }
                    },
                )
            }
            }
        }

        SettingsSection(L.settingsUpdates) {
            row {
                SettingSwitchRow(
                    icon = Icons.Rounded.NotificationsNone,
                    title = L.settingsAutoUpdate,
                    subtitle = L.settingsAutoUpdateSub,
                    value = auto,
                    onChanged = { settings.put(Prefs.autoUpdateCheck, it) },
                )
            }
            row {
                SettingSwitchRow(
                    icon = Icons.Rounded.Science,
                    title = L.updatesBetaTitle,
                    subtitle = L.updatesBetaSub,
                    value = beta,
                    onChanged = { v ->
                        settings.put(Prefs.betaChannel, v)
                        info = null
                        error = null
                        scope.launch { check() }
                    },
                )
            }
            row {
                SettingTile(
                    title = tx("ui_version_history"),
                    subtitle = tx("ui_all_past_releases_chan"),
                    icon = Icons.Rounded.History,
                    trailing = { Icon(Icons.Rounded.ChevronRight, null, tint = scheme.onSurfaceVariant) },
                    onClick = { nav.push("settings_update_history") { UpdateHistoryPage(it) } },
                )
            }
        }
    }
}

/** The installed version, its channel and where the check stands, with the check button. */
@Composable
private fun VersionHero(
    beta: Boolean,
    checking: Boolean,
    error: String?,
    available: String?,
    lastCheck: Long,
    onCheck: () -> Unit,
) {
    val s = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(s.primaryContainer).padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            com.sanobld.laststats.ui.components.AppMark(56.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("LastStats", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black, color = s.onPrimaryContainer)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        UpdateService.displayVersion ?: "dev",
                        style = MaterialTheme.typography.labelLarge, fontFamily = FontFamily.Monospace,
                        color = s.onPrimaryContainer,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (beta) "BETA" else "STABLE",
                        style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                        color = if (beta) s.onTertiary else s.onPrimary,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (beta) s.tertiary else s.primary)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        // Where the check stands: never claims "up to date" without a check
        val (icon, line, tint) = when {
            checking -> Triple(Icons.Rounded.Refresh, L.settingsCheckingUpdates, s.onPrimaryContainer)
            error != null -> Triple(Icons.Rounded.ErrorOutline, error, s.error)
            available != null -> Triple(Icons.Rounded.SystemUpdate, L.settingsUpdateAvailable(available), s.tertiary)
            lastCheck > 0 -> Triple(Icons.Rounded.CheckCircle, L.settingsUpToDate, s.primary)
            else -> Triple(Icons.Rounded.Info, tx("upd_never_checked"), s.onPrimaryContainer)
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(s.surface.copy(alpha = 0.6f)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (checking) M3Spinner(Modifier.size(20.dp)) else Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(line, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = if (error != null) s.error else s.onSurface)
                if (lastCheck > 0) {
                    Text(
                        tx("upd_last_check", mapOf("d" to fmtReleaseDate(lastCheck))),
                        style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        androidx.compose.material3.Button(
            onClick = onCheck, enabled = !checking,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(L.settingsCheckNow, style = MaterialTheme.typography.titleSmall)
        }
    }
}
