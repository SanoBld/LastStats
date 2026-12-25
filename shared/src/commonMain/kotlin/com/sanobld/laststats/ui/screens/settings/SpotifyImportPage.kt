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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.MergeType
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.data.local.ImportFilesStore
import com.sanobld.laststats.data.local.ImportedFile
import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.domain.ImportSource
import com.sanobld.laststats.ui.components.BrandIcon
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.coroutines.launch

fun NavController.openSpotifyImport() {
    push("settings_spotify_import") { SpotifyImportPage(it) }
}

private fun fmtDay(ts: Long): String {
    val d = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.currentSystemDefault()).date
    return "${d.dayOfMonth.toString().padStart(2, '0')}/${d.monthNumber.toString().padStart(2, '0')}/${d.year}"
}

@Composable
private fun SourceLogo(source: ImportSource?) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(40.dp).clip(CircleShape).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
        BrandIcon(source?.icon.orEmpty(), Icons.Rounded.Description, size = 22.dp, color = scheme.onPrimaryContainer)
    }
}

/** What a file brought: label on the left, value on the right. */
@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
    }
}

/**
 * The imported history: the files kept on the device with what each one brought, the button to add one, and how
 * to get the data from each platform. Nothing is saved before the list of years is confirmed.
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
    var files by remember { mutableStateOf<List<ImportedFile>>(emptyList()) }
    // Plays of each platform kept on the device, whatever file brought them
    var kept by remember { mutableStateOf<Map<String, List<Int>>>(emptyMap()) }
    var changes by remember { mutableStateOf(0) }
    var askFile by remember { mutableStateOf<ImportedFile?>(null) }
    var askAll by remember { mutableStateOf(false) }

    LaunchedEffect(progress.isLoading, changes) {
        files = ImportFilesStore.list()
        kept = withContext(Dispatchers.Default) {
            val tz = TimeZone.currentSystemDefault()
            ImportedPlaysStore.everything().mapValues { (_, l) -> l.map { Instant.fromEpochSeconds(it.ts).toLocalDateTime(tz).year } }
        }
    }

    fun pick() {
        error = null
        step = null
        busy = true
        scope.launch {
            try {
                // Any type: pickers name .csv and .xlsx files in many ways
                val file = com.sanobld.laststats.system.SystemHost.files.pickFile(listOf("*/*"))
                if (file == null) {
                    busy = false
                    return@launch
                }
                when (val r = SpotifyImport.read(file.name, file.bytes)) {
                    ImportRead.NotSpotify -> error = tx("imp_bad")
                    is ImportRead.Ok -> {
                        val p = SpotifyImport.plan(r.plays)
                        picked.clear()
                        // Every year is kept with the file; the boxes only choose what joins the history
                        for (y in p.years) picked[y.year] = true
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

    fun run(block: suspend () -> Unit) {
        busy = true
        step = null
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                error = tx("spi_error")
            }
            changes++
            busy = false
        }
    }

    SettingsPageFrame(nav, tx("imp_title")) {
        Column(Modifier.fillMaxWidth().animateContentSize().navigationBarsPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Work in progress first, where it is seen: a wavy Material circle with the share done
            androidx.compose.animation.AnimatedVisibility(busy) {
                com.sanobld.laststats.ui.components.M3BusyCard(
                    title = if (step == null) tx("imp_reading") else tx("spi_importing"),
                    progress = step,
                )
            }

            val current = plan
            if (current != null) {
                if (!busy) {
                    ImportResult(current, picked, onCancel = { plan = null }) {
                        step = 0f
                        busy = true
                        scope.launch {
                            try {
                                val done = SpotifyImport.apply(current, picked.filterValues { it }.keys) { step = it }
                                if (done.waiting > 0) {
                                    M3Overlay.toast(tx("spi_done_waiting", mapOf("n" to fmtCompact(done.added), "w" to fmtCompact(done.waiting))), com.sanobld.laststats.core.M3Haptic.Success)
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
                                    M3Overlay.toast(tx("spi_done", mapOf("n" to fmtCompact(done.added))), com.sanobld.laststats.core.M3Haptic.Success)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                error = tx("spi_error")
                            }
                            plan = null
                            changes++
                            busy = false
                        }
                    }
                }
            } else {
                Text(tx("imp_intro"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                error?.let { Text(it, color = scheme.error, style = MaterialTheme.typography.bodyMedium) }
                Button(onClick = { pick() }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Icon(Icons.Rounded.FileOpen, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tx("imp_add"), fontWeight = FontWeight.Bold)
                }

                // Plays kept by an older version of the app, or restored from a backup: no file to show
                val fromFiles = files.groupBy { it.source }.mapValues { (_, l) -> l.sumOf { it.plays } }
                val older = kept.filter { (source, years) -> years.size > (fromFiles[source] ?: 0) }

                if (files.isNotEmpty() || older.isNotEmpty()) {
                    Text(tx("imp_files"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = scheme.primary)
                    for (f in files) {
                        val source = ImportSource.of(f.source)
                        androidx.compose.runtime.key(f.id) {
                            SettingExpandable(
                                icon = Icons.Rounded.Description,
                                title = f.name,
                                boxed = true,
                                leadingWidget = { SourceLogo(source) },
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Fact(tx("imp_source"), source?.label ?: f.source)
                                    Fact(tx("imp_on"), fmtDay(f.importedAt))
                                    Fact(tx("imp_plays"), fmtFull(f.plays))
                                    if (f.plays > 0) Fact(tx("imp_period"), "${fmtDay(f.firstTs)} – ${fmtDay(f.lastTs)}")
                                    if (f.bytes > 0) Fact(tx("imp_size"), "${(f.bytes / 104_857.6).toLong() / 10.0} MB")
                                    if (f.tooShort > 0) Fact(tx("imp_short"), fmtFull(f.tooShort))
                                    if (f.podcasts > 0) Fact(tx("imp_podcasts"), fmtFull(f.podcasts))
                                    if (f.noArtist > 0) Fact(tx("imp_no_artist"), fmtFull(f.noArtist))
                                    Spacer(Modifier.height(8.dp))
                                    Text(tx("merge_years"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                    for ((year, n) in f.years.entries.sortedByDescending { it.key }) Fact("$year", fmtFull(n))
                                    TextButton(onClick = { askFile = f }, enabled = !busy) {
                                        Icon(Icons.Rounded.DeleteOutline, null, Modifier.size(18.dp), tint = scheme.error)
                                        Spacer(Modifier.width(6.dp))
                                        Text(tx("imp_remove_file"), color = scheme.error)
                                    }
                                }
                            }
                        }
                    }
                    for ((id, years) in older) {
                        val source = ImportSource.of(id)
                        SettingExpandable(
                            icon = Icons.Rounded.Description,
                            title = tx("imp_old", mapOf("name" to (source?.label ?: id))),
                            boxed = true,
                            leadingWidget = { SourceLogo(source) },
                        ) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(tx("imp_old_s"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                Spacer(Modifier.height(6.dp))
                                Fact(tx("imp_plays"), fmtFull(years.size))
                                for ((year, l) in years.groupBy { it }.entries.sortedByDescending { it.key }) Fact("$year", fmtFull(l.size))
                            }
                        }
                    }
                    TextButton(onClick = { askAll = true }, enabled = !busy) { Text(tx("spi_remove"), color = scheme.error) }
                }

                Text(tx("imp_how"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = scheme.primary)
                for (source in ImportSource.entries) {
                    SettingExpandable(
                        icon = Icons.Rounded.Description,
                        title = source.label,
                        boxed = true,
                        leadingWidget = { SourceLogo(source) },
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            val text = if (source == ImportSource.Spotify) {
                                "1. ${tx("spi_step1_s")}\n2. ${tx("spi_step2_s")}\n3. ${tx("spi_step3_s")}"
                            } else {
                                tx("imp_how_${source.id}")
                            }
                            Text(text, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                            if (source.url.isNotEmpty()) {
                                TextButton(onClick = {
                                    try {
                                        uri.openUri(source.url)
                                    } catch (_: Exception) {
                                    }
                                }) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(tx("imp_open"))
                                }
                            }
                        }
                    }
                }
                Text(tx("imp_others"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)

                // Which source wins when the same play is in several of them
                SettingsSection(tx("prio_section")) {
                    row {
                        SettingActionRow(
                            icon = Icons.Rounded.MergeType,
                            title = tx("prio_title"),
                            subtitle = tx("spi_priority"),
                            onClick = { nav.push("settings_priority") { PriorityPage(it) } },
                        )
                    }
                }
            }
        }
    }

    val one = askFile
    if (one != null || askAll) {
        AlertDialog(
            onDismissRequest = { askFile = null; askAll = false },
            title = { Text(if (one != null) tx("imp_remove_file") else tx("spi_remove")) },
            text = { Text(if (one != null) tx("imp_remove_file_q") else tx("spi_remove_q")) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel,
                    onDismiss = { askFile = null; askAll = false },
                    confirmLabel = tx("imp_remove"),
                    onConfirm = {
                        askFile = null
                        askAll = false
                        run {
                            if (one != null) SpotifyImport.removeFile(one) else SpotifyImport.removeAll()
                            M3Overlay.toast(tx("spi_removed"))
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
    val source = ImportSource.of(r.source)
    Row(verticalAlignment = Alignment.CenterVertically) {
        SourceLogo(source)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(source?.label ?: r.source, fontWeight = FontWeight.Black)
            Text(r.fileName, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
    Text(
        if (plan.missing == 0) tx("spi_nothing") else tx("spi_found", mapOf("n" to fmtCompact(plan.missing), "t" to fmtCompact(r.plays.size))),
        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
    )
    // What was left out, so the numbers add up for the person
    val notes = buildList {
        if (r.tooShort > 0) add(tx("spi_short", mapOf("n" to fmtCompact(r.tooShort))))
        if (r.podcasts > 0) add(tx("spi_podcasts", mapOf("n" to fmtCompact(r.podcasts))))
        if (r.noArtist > 0) add(tx("imp_unnamed", mapOf("n" to fmtCompact(r.noArtist))))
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
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (y.missing.isNotEmpty()) {
                                    Text(
                                        "+${fmtCompact(y.missing.size)}",
                                        color = scheme.onPrimaryContainer, fontWeight = FontWeight.Black,
                                        modifier = Modifier.clip(RoundedCornerShape(50)).background(scheme.primaryContainer).padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Checkbox(checked = on, onCheckedChange = { picked[y.year] = it })
                            }
                        },
                        onClick = { picked[y.year] = !on },
                    )
                }
            }
        }
    }
    val count = plan.years.filter { picked[it.year] == true }.sumOf { it.missing.size }
    Button(
        onClick = onConfirm,
        // A file that adds nothing new is still kept in the list
        enabled = plan.years.any { picked[it.year] == true && it.keep.isNotEmpty() },
        modifier = Modifier.fillMaxWidth().height(52.dp),
    ) {
        Text(tx("spi_confirm", mapOf("n" to fmtCompact(count))), fontWeight = FontWeight.Bold)
    }
    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().navigationBarsPadding()) { Text(L.commonCancel) }
}
