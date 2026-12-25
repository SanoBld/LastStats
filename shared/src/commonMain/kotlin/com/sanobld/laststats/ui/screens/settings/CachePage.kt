package com.sanobld.laststats.ui.screens.settings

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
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
import com.sanobld.laststats.data.local.StorageManager
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.local.StorageStats
import com.sanobld.laststats.data.remote.ImageService
import com.sanobld.laststats.data.remote.MotionArtworkService
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3Loader
import com.sanobld.laststats.ui.components.M3LinearProgress
import com.sanobld.laststats.ui.navigation.NavController
import kotlinx.coroutines.launch

private const val MB = 1024L * 1024L
private const val GB = 1024L * MB

private val imageLimits = listOf(
    "100 MB" to 100 * MB, "250 MB" to 250 * MB, "500 MB" to 500 * MB,
    "1 GB" to GB, "2 GB" to 2 * GB, "5 GB" to 5 * GB, "∞" to 0L,
)

// -1 = off, 0 = unlimited
private val videoLimits = listOf(
    "" to -1L, "100 MB" to 100 * MB, "250 MB" to 250 * MB, "500 MB" to 500 * MB,
    "1 GB" to GB, "2 GB" to 2 * GB, "∞" to 0L,
)

private val apiLimits = listOf(
    "10 MB" to 10 * MB, "25 MB" to 25 * MB, "50 MB" to 50 * MB,
    "100 MB" to 100 * MB, "250 MB" to 250 * MB, "∞" to 0L,
)

/** Simple yes / cancel dialog used by the settings pages. */
@Composable
internal fun ConfirmDialog(title: String, body: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = L.commonCancel,
                onDismiss = onDismiss,
                confirmLabel = confirmLabel,
                onConfirm = { onConfirm() },
            )
        },
    )
}

private class PendingClear(val title: String, val body: String, val action: suspend () -> Unit)

/** Storage use, size limits and clean-up buttons for every cache. */
@Composable
fun CachePage(nav: NavController) {
    val scope = rememberCoroutineScope()
    var stats by remember { mutableStateOf<StorageStats?>(null) }
    var clearing by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<PendingClear?>(null) }

    // The limits are read as state: the chosen value shows at once, not only after leaving the page
    val cfg = AppContainer.instance.settings
    val imgMax by cfg.collectAsState(com.sanobld.laststats.data.local.Prefs.maxImageBytes)
    val vidMax by cfg.collectAsState(com.sanobld.laststats.data.local.Prefs.maxVideoBytes)
    val apiMax by cfg.collectAsState(com.sanobld.laststats.data.local.Prefs.maxApiBytes)

    suspend fun reload() {
        stats = StorageManager.getStats()
    }

    LaunchedEffect(Unit) {
        val c = AppContainer.instance
        StorageManager.init(c.settings, c.friendsLibrary)
        reload()
    }

    fun ask(title: String, body: String, action: suspend () -> Unit) {
        pending = PendingClear(title, body, action)
    }

    SettingsPageFrame(nav, L.cacheTitle) {
        val s = stats
        if (s == null) {
            Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) { M3Loader() }
            return@SettingsPageFrame
        }
        UsageCard(s)

        SettingsSection(tx("cache_storage_section")) {
            row {
                SettingChoiceRow(
                    icon = Icons.Rounded.PhotoLibrary,
                    title = tx("cache_img_limit_t"),
                    options = imageLimits.map { ChoiceOption("${it.second}", it.first) },
                    value = "$imgMax",
                    description = tx("cache_img_limit_s"),
                    onChanged = { v ->
                        scope.launch {
                            StorageManager.setMaxBytes(v.toLong())
                            if (v.toLong() > 0) StorageManager.enforceQuota()
                            reload()
                        }
                    },
                )
            }
            row {
                SettingChoiceRow(
                    icon = Icons.Rounded.MovieFilter,
                    title = tx("cache_vid_limit_t"),
                    options = videoLimits.map { ChoiceOption("${it.second}", if (it.second < 0) tx("cache_video_off") else it.first) },
                    value = "$vidMax",
                    description = tx("cache_vid_limit_s"),
                    onChanged = { v -> scope.launch { StorageManager.setVideoMaxBytes(v.toLong()); reload() } },
                )
            }
            row {
                SettingChoiceRow(
                    icon = Icons.Rounded.Api,
                    title = tx("cache_api_limit_t"),
                    options = apiLimits.map { ChoiceOption("${it.second}", it.first) },
                    value = "$apiMax",
                    description = tx("cache_api_limit_s"),
                    onChanged = { v -> scope.launch { StorageManager.setApiMaxBytes(v.toLong()); reload() } },
                )
            }
        }

        SettingsSection(L.cacheClearSection) {
            if (clearing) {
                row { Box(Modifier.fillMaxWidth().padding(vertical = 16.dp), contentAlignment = Alignment.Center) { M3Loader() } }
            } else {
                val confirmBody = { name: String -> tx("cache_confirm_b", mapOf("name" to name)) }
                row {
                    SettingActionRow(
                        icon = Icons.Rounded.Image,
                        title = L.cacheImages,
                        subtitle = "${StorageManager.formatBytes(s.imageBytes)} · ${L.cacheImagesSubtitle}",
                        onClick = { ask(tx("cache_confirm_t"), confirmBody(L.cacheImages)) { StorageManager.clearImages(); ImageService.clearAll() } },
                    )
                }
                row {
                    SettingActionRow(
                        icon = Icons.Rounded.MovieFilter,
                        title = tx("cache_vid_disk_t"),
                        subtitle = tx("cache_vid_disk_s", mapOf("size" to StorageManager.formatBytes(s.videoBytes))),
                        onClick = { ask(tx("cache_confirm_t"), confirmBody(tx("cache_vid_disk_t"))) { StorageManager.clearVideos() } },
                    )
                }
                row {
                    SettingActionRow(
                        icon = Icons.Rounded.MusicNote,
                        title = tx("cache_recap_t"),
                        subtitle = tx("cache_recap_s", mapOf("size" to StorageManager.formatBytes(s.recapBytes))),
                        onClick = { ask(tx("cache_confirm_t"), confirmBody(tx("cache_recap_t"))) { StorageManager.clearRecapAudio() } },
                    )
                }
                row {
                    SettingActionRow(
                        icon = Icons.Rounded.Api,
                        title = L.cacheApiData,
                        subtitle = "${StorageManager.formatBytes(s.apiBytes)} · ${L.cacheApiDataSubtitle}",
                        onClick = { ask(tx("cache_confirm_t"), confirmBody(L.cacheApiData)) { StorageManager.clearApiData() } },
                    )
                }
                row {
                    SettingActionRow(
                        icon = Icons.Rounded.History,
                        title = L.cacheScrobbles,
                        subtitle = "${StorageManager.formatBytes(s.scrobbleBytes)} · ${L.cacheScrobblesSubtitle}",
                        onClick = { ask(L.cacheConfirmScrobblesTitle, L.cacheConfirmScrobblesBody) { StorageManager.clearHistory() } },
                    )
                }
                row {
                    SettingActionRow(
                        icon = Icons.Rounded.DeleteSweep,
                        title = L.cacheClearBtn,
                        danger = true,
                        onClick = {
                            ask(L.cacheConfirmAllTitle, L.cacheConfirmAllBody) {
                                StorageManager.clearAllCaches()
                                ImageService.clearAll()
                                StorageManager.clearHistory()
                                MotionArtworkService.clearMemory()
                            }
                        },
                    )
                }
            }
        }
    }

    val p = pending
    if (p != null) {
        ConfirmDialog(
            title = p.title,
            body = p.body,
            confirmLabel = L.cacheDelete,
            onDismiss = { pending = null },
            onConfirm = {
                pending = null
                scope.launch {
                    clearing = true
                    try {
                        p.action()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        // A locked or missing file must not crash the app: say it and keep going.
                        com.sanobld.laststats.ui.components.M3Overlay.toast(e.message ?: e.toString())
                    } finally {
                        reload()
                        clearing = false
                    }
                }
            },
        )
    }
}

@Composable
private fun UsageCard(stats: StorageStats) {
    val scheme = MaterialTheme.colorScheme
    val total = stats.totalBytes
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(scheme.primaryContainer)
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            M3CookieBadge(color = scheme.primary, size = 52.dp) {
                Icon(Icons.Rounded.Storage, null, tint = scheme.onPrimary, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(L.cacheTotalUsed, style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer.copy(alpha = 0.8f))
                Text(
                    StorageManager.formatBytes(total),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = scheme.onPrimaryContainer,
                )
            }
        }
        Spacer(Modifier.height(18.dp))
        UsageBar(L.cacheImages, stats.imageBytes, total, stats.maxBytes, scheme.primary)
        Spacer(Modifier.height(8.dp))
        UsageBar(tx("cache_video_short"), stats.videoBytes, total, stats.videoMaxBytes, scheme.error)
        Spacer(Modifier.height(8.dp))
        UsageBar(tx("cache_recap_t"), stats.recapBytes, total, 0L, scheme.inversePrimary)
        Spacer(Modifier.height(8.dp))
        UsageBar(L.cacheApiData, stats.apiBytes, total, stats.apiMaxBytes, scheme.secondary)
        Spacer(Modifier.height(8.dp))
        UsageBar(L.cacheScrobblesShort, stats.scrobbleBytes, total, 0L, scheme.tertiary)
    }
}

@Composable
private fun UsageBar(label: String, bytes: Long, total: Long, limit: Long, color: androidx.compose.ui.graphics.Color) {
    val fg = MaterialTheme.colorScheme.onPrimaryContainer
    val frac = if (limit > 0) (bytes.toDouble() / limit).coerceIn(0.0, 1.0)
    else if (total > 0) bytes.toDouble() / total else 0.0
    val pct = frac * 100
    val pctStr = (if (pct < 1 && bytes > 0) "<1" else "${pct.toInt().let { if (pct - it >= 0.5) it + 1 else it }}") + "%"
    val value = if (limit > 0) {
        "${StorageManager.formatBytes(bytes)} / ${StorageManager.formatBytes(limit)} · $pctStr"
    } else {
        "${StorageManager.formatBytes(bytes)} · $pctStr"
    }
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
            Spacer(Modifier.width(8.dp))
            Text(
                label,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = fg,
            )
            Spacer(Modifier.width(8.dp))
            Text(value, maxLines = 1, softWrap = false, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = fg)
        }
        Spacer(Modifier.height(4.dp))
        M3LinearProgress(
            modifier = Modifier.fillMaxWidth(),
            value = frac.toFloat(),
            minHeight = 4.dp,
            color = color,
            backgroundColor = fg.copy(alpha = 0.15f),
        )
    }
}
