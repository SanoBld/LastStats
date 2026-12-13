package com.sanobld.laststats.ui.screens.settings

import com.sanobld.laststats.core.launchSafely
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.SyncDisabled
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.timeAgo
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.system.BackgroundTasks
import com.sanobld.laststats.ui.components.M3LinearProgress
import com.sanobld.laststats.ui.components.M3Loader
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private val frequencyOptions = listOf(1, 3, 6, 12, 24)
private val friendsIntervalOptions = listOf(12, 24, 48)

private fun two(n: Int) = n.toString().padStart(2, '0')

private fun fmtStamp(sec: Long): String {
    val d = Instant.fromEpochSeconds(sec).toLocalDateTime(TimeZone.currentSystemDefault())
    return "${d.year}-${two(d.monthNumber)}-${two(d.dayOfMonth)} ${two(d.hour)}:${two(d.minute)}:${two(d.second)}"
}

/** Background scrobble sync, manual sync with live progress, and the friends library sync. */
@Composable
fun SyncPage(nav: NavController, part: String = "main") {
    val container = AppContainer.instance
    val settings = container.settings
    val friendsStore = container.friendsLibrary
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    val enabled by settings.collectAsState(Prefs.scrobbleSyncEnabled)
    val freqH by settings.collectAsState(Prefs.scrobbleSyncFreqHours)
    val intervalH by settings.collectAsState(Prefs.friendsSyncIntervalHours)
    val favFriends by settings.collectAsState(Prefs.favFriends)
    val favProfiles by settings.collectAsState(Prefs.favProfiles)
    val progress by ScrobblesRepository.progress.collectFlowAsState()
    val libraries by friendsStore.libraries.collectFlowAsState()
    val syncingSet by friendsStore.syncing.collectFlowAsState()
    val failedSet by friendsStore.failed.collectFlowAsState()

    var lastFmFriends by remember { mutableStateOf<List<String>>(emptyList()) }
    var avatars by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var resyncingAll by remember { mutableStateOf(false) }
    var resyncDone by remember { mutableStateOf(0) }
    var resyncTotal by remember { mutableStateOf(0) }

    fun service(): LastFmService? {
        val user = settings.get(Prefs.username)
        val key = settings.get(Prefs.apiKey)
        if (user.isEmpty() || key.isEmpty()) return null
        return LastFmService(apiKey = key, username = user)
    }

    LaunchedEffect(Unit) {
        val svc = service() ?: return@LaunchedEffect
        try {
            val list = svc.getFriends(limit = 200, withRecentTrack = false).filter { it.name.isNotEmpty() }
            lastFmFriends = list.map { it.name }
            avatars = list.associate { it.name.lowercase() to it.image.best }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            // offline: keep the favourites list
        }
    }

    val friendNames: List<String> = run {
        val merged = LinkedHashMap<String, String>()
        for (n in favFriends + favProfiles + lastFmFriends) {
            if (n.isNotEmpty() && !merged.containsKey(n.lowercase())) merged[n.lowercase()] = n
        }
        merged.values.sortedBy { it.lowercase() }
    }

    val syncing = progress.isLoading
    val lastTs = ScrobblesStore.lastCachedTimestamp()
    val lastSyncStr = if (lastTs > 0) fmtStamp(lastTs) else L.syncNeverLabel
    val totalCached = ScrobblesStore.getTotalScrobbleCount()

    SettingsPageFrame(nav, if (part == "friends") tx("ui_friends_sync") else L.syncPageTitle) {
        if (part == "main") SettingsStatusCard(
            on = enabled,
            iconOn = Icons.Rounded.Sync,
            iconOff = Icons.Rounded.SyncDisabled,
            title = tx(if (enabled) "st_sync_on" else "st_sync_off"),
            subtitle = tx(if (enabled) "st_sync_on_s" else "st_sync_off_s"),
        )

        if (part == "main") {
            // Friends have their own page, so the main one stays short
            SettingsSection(tx("ap_sub_title")) {
                row {
                    SettingActionRow(
                        Icons.Rounded.People, tx("ui_friends_sync"),
                        subtitle = tx("sub_sync_friends_s"),
                        onClick = { nav.push("settings_sync_friends") { n -> SyncPage(n, "friends") } },
                    )
                }
            }
        }

        if (part == "main") SettingsSection(L.syncAutoTitle) {
            row {
                SettingSwitchRow(
                    icon = Icons.Rounded.Sync,
                    title = L.syncAutoTitle,
                    subtitle = L.syncAutoSubtitle,
                    value = enabled,
                    onChanged = { v ->
                        settings.put(Prefs.scrobbleSyncEnabled, v)
                        BackgroundTasks.scheduleAll()
                    },
                )
            }
            if (enabled) {
                row {
                    SettingChoiceRow(
                        icon = Icons.Rounded.Update,
                        title = L.syncFrequencyLabel,
                        options = frequencyOptions.map {
                            ChoiceOption("$it", if (it == 24) L.syncFrequencyDaily else L.syncFrequencyHours(it))
                        },
                        value = "$freqH",
                        onChanged = { v ->
                            settings.put(Prefs.scrobbleSyncFreqHours, v.toInt())
                            BackgroundTasks.scheduleAll()
                        },
                    )
                }
            }
        }

        if (part == "main") SettingsSection(L.syncManualTitle) {
            row {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(L.syncLastSyncLabel, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Text(lastSyncStr, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Text(L.syncTotalScrobblesLabel, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Text("$totalCached", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(16.dp))
                    AnimatedContent(syncing, modifier = Modifier.fillMaxWidth().animateContentSize(), label = "sync") { running ->
                        Column(Modifier.fillMaxWidth()) {
                            if (running) {
                                M3LinearProgress(
                                    modifier = Modifier.fillMaxWidth(),
                                    value = if (progress.totalYears > 0) progress.fraction.toFloat() else 0.06f,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "${L.syncInProgress} ${progressLabel(progress.mode.name, progress.currentYear, progress.yearIndex, progress.totalYears, progress.loaded, progress.total)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                )
                            } else {
                                SettingActionGroup(
                                    listOf(
                                        ActionGroupItem(
                                            label = L.syncNowButton,
                                            icon = Icons.Rounded.Sync,
                                            primary = true,
                                            onClick = {
                                                val svc = service()
                                                if (svc != null && !ScrobblesRepository.isRunning) {
                                                    scope.launchSafely {
                                                        if (ScrobblesRepository.isFirstLoad) ScrobblesRepository.loadAll(svc)
                                                        else ScrobblesRepository.syncNew(svc)
                                                    }
                                                }
                                            },
                                        ),
                                    ),
                                )
                                if (progress.finished) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        when {
                                            progress.failed -> com.sanobld.laststats.core.tx("ui_error")
                                            progress.newCount > 0 -> L.syncNewScrobblesFound(progress.newCount)
                                            else -> L.syncUpToDateMsg
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (progress.failed) scheme.error else scheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (part == "friends") SettingsSection(tx("ui_friends_sync")) {
            val total = friendNames.size
            val synced = friendNames.count { libraries.containsKey(it.lowercase()) && it.lowercase() !in failedSet }
            val failedCount = friendNames.count { it.lowercase() in failedSet }
            val missing = friendNames.filter { !libraries.containsKey(it.lowercase()) || it.lowercase() in failedSet }
            val busyCount = friendNames.count { it.lowercase() in syncingSet }
            // Where things stand: how many friends have their library, how many failed, what runs now
            row {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val allOk = total > 0 && synced == total
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(if (failedCount > 0) scheme.errorContainer else if (allOk) scheme.primary else scheme.surfaceContainerHighest),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                when {
                                    busyCount > 0 -> Icons.Rounded.Sync
                                    failedCount > 0 -> Icons.Rounded.ErrorOutline
                                    allOk -> Icons.Rounded.CheckCircle
                                    else -> Icons.Rounded.CloudDownload
                                },
                                null,
                                tint = if (failedCount > 0) scheme.onErrorContainer else if (allOk) scheme.onPrimary else scheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                tx("fs_summary", mapOf("n" to "$synced", "total" to "$total")),
                                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                            )
                            Text(
                                when {
                                    busyCount > 0 -> tx("fs_running", mapOf("n" to "$busyCount"))
                                    failedCount > 0 -> tx("fs_failed_count", mapOf("n" to "$failedCount"))
                                    total > 0 && synced == total -> tx("fs_all_ok")
                                    else -> tx("fs_missing", mapOf("n" to "${missing.size}"))
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (failedCount > 0 && busyCount == 0) scheme.error else scheme.onSurfaceVariant,
                            )
                        }
                    }
                    if (total > 0) {
                        Spacer(Modifier.height(12.dp))
                        M3LinearProgress(modifier = Modifier.fillMaxWidth(), value = synced.toFloat() / total)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        tx("fs_auto", mapOf("h" to if (intervalH == 24) tx("ui_daily") else "${intervalH}h")),
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                    )
                }
            }
            row {
                SettingChoiceRow(
                    icon = Icons.Rounded.Update,
                    title = tx("ui_sync_frequency"),
                    options = friendsIntervalOptions.map { ChoiceOption("$it", if (it == 24) tx("ui_daily") else "${it}h") },
                    value = "$intervalH",
                    onChanged = { v -> friendsStore.syncIntervalHours = v.toInt() },
                )
            }
            row {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    if (resyncingAll) {
                        M3LinearProgress(
                            modifier = Modifier.fillMaxWidth(),
                            value = if (resyncTotal > 0) resyncDone.toFloat() / resyncTotal else 0f,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${L.syncInProgress} $resyncDone / $resyncTotal",
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant,
                        )
                    } else {
                        fun runAll(list: List<String>) {
                            val svc = service() ?: return
                            if (list.isEmpty()) return
                            scope.launch {
                                resyncingAll = true
                                resyncDone = 0
                                resyncTotal = list.size
                                try {
                                    for (u in list) {
                                        friendsStore.syncFriend(u, svc)
                                        resyncDone++
                                    }
                                } finally {
                                    resyncingAll = false
                                }
                            }
                        }
                        SettingActionGroup(
                            buildList {
                                if (missing.isNotEmpty()) {
                                    add(
                                        ActionGroupItem(
                                            label = tx("fs_missing_btn", mapOf("n" to "${missing.size}")),
                                            icon = Icons.Rounded.Download,
                                            primary = true,
                                            onClick = { runAll(missing.toList()) },
                                        ),
                                    )
                                }
                                add(
                                    ActionGroupItem(
                                        label = tx("ui_resync_everyone"),
                                        icon = Icons.Rounded.Sync,
                                        primary = missing.isEmpty(),
                                        onClick = { runAll(friendNames.toList()) },
                                    ),
                                )
                            },
                        )
                    }
                    if (friendNames.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.5f))
                        Spacer(Modifier.height(4.dp))
                        // Not synced and failed friends first: they are the ones that need something
                        val sorted = friendNames.sortedBy { u ->
                            val k = u.lowercase()
                            when {
                                k in failedSet -> 0
                                !libraries.containsKey(k) -> 1
                                else -> 2
                            }
                        }
                        sorted.forEach { u ->
                            val key = u.lowercase()
                            FriendSyncRow(
                                name = u,
                                avatar = avatars[key].orEmpty(),
                                lib = libraries[key],
                                busy = key in syncingSet,
                                failed = key in failedSet,
                                stale = libraries.containsKey(key) && friendsStore.needsSync(u),
                                onSync = {
                                    val svc = service()
                                    if (svc != null) scope.launch { friendsStore.syncFriend(u, svc) }
                                },
                            )
                        }
                    }
                }
            }
        }

        if (part == "main") Text(L.syncNotifNote, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
}

/** Short text under the progress bar, e.g. "2021 · 3/9". */
private fun progressLabel(mode: String, year: Int, yearIndex: Int, totalYears: Int, loaded: Int, total: Int): String {
    val count = if (total > 0) "$loaded / $total" else if (loaded > 0) "$loaded" else ""
    return if (mode == "Full" && totalYears > 0) {
        val head = "$year · ${yearIndex + 1}/$totalYears"
        if (count.isEmpty()) head else "$head · $count"
    } else {
        count
    }
}

/** One friend of the sync list: picture, name, what is saved (or why not), and a button to sync again. */
@Composable
private fun FriendSyncRow(
    name: String,
    avatar: String,
    lib: com.sanobld.laststats.data.model.FriendLibrary?,
    busy: Boolean,
    failed: Boolean,
    stale: Boolean,
    onSync: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        M3NetImage(
            url = avatar, size = 40.dp, seed = name,
            fallback = {
                Box(Modifier.fillMaxSize().background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Text(name.take(1).uppercase(), color = scheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                }
            },
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val (line, color) = when {
                busy -> tx("fs_syncing") to scheme.primary
                failed -> tx("fs_failed") to scheme.error
                lib == null -> tx("fs_never") to scheme.onSurfaceVariant
                else -> {
                    val ago = timeAgo(lib.lastSync).ifEmpty { "0min" }
                    val base = tx(
                        "fs_ok",
                        mapOf("ago" to ago, "a" to fmtCompact(lib.artists.size.toLong()), "t" to fmtCompact(lib.tracks.size.toLong())),
                    )
                    (if (stale) base + " · " + tx("fs_stale") else base) to scheme.onSurfaceVariant
                }
            }
            Text(line, style = MaterialTheme.typography.bodySmall, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (busy) {
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Box(Modifier.size(20.dp)) { M3Spinner() } }
        } else {
            IconButton(onClick = onSync) {
                Icon(
                    when {
                        failed -> Icons.Rounded.Refresh
                        lib == null -> Icons.Rounded.Download
                        else -> Icons.Rounded.Refresh
                    },
                    null,
                    tint = if (failed) scheme.error else if (lib == null) scheme.primary else scheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
