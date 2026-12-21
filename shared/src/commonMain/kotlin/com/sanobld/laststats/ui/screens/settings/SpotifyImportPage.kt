package com.sanobld.laststats.ui.screens.settings

// settings-search: connections (reached from that page: its texts are found by the settings search)

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.ImportPlan
import com.sanobld.laststats.data.repository.ImportRead
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.data.repository.SpotifyImport
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

fun NavController.openSpotifyImport() {
    push("settings_spotify_import") { SpotifyImportPage(it) }
}

/**
 * Imports the listening history of a Spotify data export. The person asks Spotify for the export
 * (Account, Privacy, "Extended streaming history"), then picks the zip here. Nothing is saved before
 * the list of years is confirmed.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpotifyImportPage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val uri = androidx.compose.ui.platform.LocalUriHandler.current
    val progress by ScrobblesRepository.progress.collectAsState()
    var busy by remember { mutableStateOf(false) }
    // Share of the import done (null while the file is read: no known end)
    var step by remember { mutableStateOf<Float?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var plan by remember { mutableStateOf<ImportPlan?>(null) }
    val picked = remember { mutableStateMapOf<Int, Boolean>() }
    var imported by remember { mutableStateOf(0) }
    var askRemove by remember { mutableStateOf(false) }

    LaunchedEffect(progress.isLoading) {
        imported = SpotifyImport.importedCount()
    }

    fun pick() {
        error = null
        step = null
        busy = true
        scope.launch {
            try {
                val file = com.sanobld.laststats.system.SystemHost.files.pickFile(
                    listOf("application/zip", "application/x-zip-compressed", "application/json", "application/octet-stream", "text/plain"),
                )
                if (file == null) {
                    busy = false
                    return@launch
                }
                when (val r = SpotifyImport.read(file.name, file.bytes)) {
                    ImportRead.NotSpotify -> error = tx("spi_not_spotify")
                    ImportRead.ZipUnsupported -> error = tx("spi_zip_unsupported")
                    is ImportRead.Ok -> {
                        val p = SpotifyImport.plan(r.plays)
                        picked.clear()
                        for (y in p.years) picked[y.year] = y.missing.isNotEmpty()
                        plan = p
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Also a very big export on a phone short of memory: a message instead of a crash
                error = tx("spi_error")
            }
            busy = false
        }
    }

    SettingsPageFrame(nav, tx("spi_title")) {
        Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Work in progress first, where it is seen: a wavy Material circle with the share done
            androidx.compose.animation.AnimatedVisibility(busy) {
                com.sanobld.laststats.ui.components.M3BusyCard(
                    title = if (step == null) tx("spi_reading") else tx("spi_importing"),
                    progress = step,
                )
            }
            Text(tx("spi_intro"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)

            SettingsSection(tx("spi_how")) {
                row { SettingTile(title = tx("spi_step1"), icon = Icons.Rounded.History, subtitle = tx("spi_step1_s")) }
                row { SettingTile(title = tx("spi_step2"), icon = Icons.Rounded.CloudDownload, subtitle = tx("spi_step2_s")) }
                row { SettingTile(title = tx("spi_step3"), icon = Icons.Rounded.FileOpen, subtitle = tx("spi_step3_s")) }
                row {
                    SettingTile(
                        title = tx("spi_open_privacy"),
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        onClick = {
                            try {
                                uri.openUri(SpotifyImport.PRIVACY_URL)
                            } catch (_: Exception) {
                            }
                        },
                    )
                }
            }
            // Which service wins when the same play is in several of them
            Text(tx("spi_priority"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)

            val current = plan
            when {
                busy -> {}
                current == null -> {
                    error?.let { Text(it, color = scheme.error, style = MaterialTheme.typography.bodyMedium) }
                    Button(onClick = { pick() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                        Icon(Icons.Rounded.FileOpen, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tx("spi_pick"), fontWeight = FontWeight.Bold)
                    }
                }
                else -> ImportResult(current, picked, onCancel = { plan = null }) {
                    step = 0f
                    busy = true
                    scope.launch {
                        try {
                            val done = SpotifyImport.apply(current, picked.filterValues { it }.keys) { step = it }
                            if (done.waiting > 0) {
                                M3Overlay.toast(tx("spi_done_waiting", mapOf("n" to fmtCompact(done.added), "w" to fmtCompact(done.waiting))))
                                // The years still to download get their plays with the download: start it now
                                if (!progress.isLoading) {
                                    val s = AppContainer.instance.settings
                                    val service = LastFmService(s.get(Prefs.apiKey), s.get(Prefs.username), s.get(Prefs.secretKey), s.get(Prefs.sessionKey))
                                    AppContainer.instance.appScope.launch {
                                        try {
                                            ScrobblesRepository.loadAll(service)
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (_: Exception) {
                                            // The next sync downloads the missing years by itself
                                        }
                                    }
                                }
                            } else {
                                M3Overlay.toast(tx("spi_done", mapOf("n" to fmtCompact(done.added))))
                            }
                            nav.pop()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            error = tx("spi_error")
                            plan = null
                        }
                        busy = false
                    }
                }
            }

            if (imported > 0 && plan == null && !busy) {
                SettingsSection(tx("spi_imported_section")) {
                    row {
                        SettingTile(
                            title = tx("spi_remove"),
                            icon = Icons.Rounded.DeleteOutline,
                            subtitle = tx("spi_imported_n", mapOf("n" to fmtCompact(imported))),
                            danger = true,
                            onClick = { askRemove = true },
                        )
                    }
                }
            }
        }
    }

    if (askRemove) {
        AlertDialog(
            onDismissRequest = { askRemove = false },
            title = { Text(tx("spi_remove")) },
            text = { Text(tx("spi_remove_q")) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel,
                    onDismiss = { askRemove = false },
                    confirmLabel = tx("spi_remove"),
                    onConfirm = {
                        askRemove = false
                        busy = true
                        scope.launch {
                            try {
                                SpotifyImport.removeAll()
                                imported = 0
                                M3Overlay.toast(tx("spi_removed"))
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                error = tx("spi_error")
                            }
                            busy = false
                        }
                    },
                    destructive = true,
                )
            },
        )
    }
}

@Composable
private fun ImportResult(plan: ImportPlan, picked: MutableMap<Int, Boolean>, onCancel: () -> Unit, onConfirm: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val r = plan.read
    Text(
        if (plan.missing == 0) tx("spi_nothing") else tx("spi_found", mapOf("n" to fmtCompact(plan.missing), "t" to fmtCompact(r.plays.size))),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
    )
    // What was left out, so the numbers add up for the person
    val notes = buildList {
        if (r.tooShort > 0) add(tx("spi_short", mapOf("n" to fmtCompact(r.tooShort))))
        if (r.podcasts > 0) add(tx("spi_podcasts", mapOf("n" to fmtCompact(r.podcasts))))
        if (plan.tooRecent > 0) add(tx("spi_recent", mapOf("n" to fmtCompact(plan.tooRecent))))
        if (plan.waiting) add(tx("spi_waiting_note"))
    }
    for (n in notes) Text("• $n", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)

    if (plan.years.isNotEmpty()) {
        SettingsSection(tx("merge_years")) {
            for (y in plan.years.sortedByDescending { it.year }) {
                row {
                    val on = picked[y.year] == true
                    SettingTile(
                        title = "${y.year}",
                        icon = Icons.Rounded.History,
                        subtitle = tx(
                            if (y.waiting) "spi_year_waiting" else "spi_year",
                            mapOf("t" to fmtCompact(y.inFile), "n" to fmtCompact(y.missing.size)),
                        ),
                        enabled = y.missing.isNotEmpty(),
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (y.missing.isNotEmpty()) {
                                    Text(
                                        "+${fmtCompact(y.missing.size)}",
                                        color = scheme.onPrimaryContainer, fontWeight = FontWeight.Black,
                                        modifier = Modifier.clip(RoundedCornerShape(50)).background(scheme.primaryContainer).padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Checkbox(checked = on, onCheckedChange = { picked[y.year] = it }, enabled = y.missing.isNotEmpty())
                            }
                        },
                        onClick = if (y.missing.isEmpty()) null else ({ picked[y.year] = !on }),
                    )
                }
            }
        }
    }
    val count = plan.years.filter { picked[it.year] == true }.sumOf { it.missing.size }
    Button(
        onClick = onConfirm,
        enabled = count > 0,
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Text(tx("spi_confirm", mapOf("n" to fmtCompact(count))), fontWeight = FontWeight.Bold)
    }
    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) { Text(L.commonCancel) }
}
