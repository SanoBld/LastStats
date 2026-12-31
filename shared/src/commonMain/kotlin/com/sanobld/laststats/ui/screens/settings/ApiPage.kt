package com.sanobld.laststats.ui.screens.settings

import com.sanobld.laststats.core.launchSafely
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicVideo
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Api
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.nowMillis
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.StorageManager
import com.sanobld.laststats.data.model.ApiCategory
import com.sanobld.laststats.data.model.ApiRule
import com.sanobld.laststats.data.model.ApiStat
import com.sanobld.laststats.data.remote.ApiRegistry
import com.sanobld.laststats.data.remote.ApiUsage
import com.sanobld.laststats.data.remote.ImageService
import com.sanobld.laststats.data.remote.InternalKeys
import com.sanobld.laststats.data.remote.MotionPrefs
import com.sanobld.laststats.ui.components.BrandIcon
import com.sanobld.laststats.ui.components.FoldCard
import com.sanobld.laststats.ui.components.M3ButtonKind
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3LinearProgress
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private const val LASTFM_STORAGE_CAP = 100L * 1024 * 1024

private enum class ApiStatus { Idle, Ok, Near, Paused }

private val categoryOrder = listOf(
    ApiCategory.Listening, ApiCategory.Metadata, ApiCategory.Artwork,
    ApiCategory.Lyrics, ApiCategory.Translate, ApiCategory.Updates, ApiCategory.Other,
)

private fun categoryLabel(c: ApiCategory): String = when (c) {
    ApiCategory.Listening -> L.apiCatListening
    ApiCategory.Metadata -> L.apiCatMetadata
    ApiCategory.Artwork -> L.apiCatArtwork
    ApiCategory.Lyrics -> L.apiCatLyrics
    ApiCategory.Translate -> L.apiCatTranslate
    ApiCategory.Updates -> L.apiCatUpdates
    ApiCategory.Other -> L.apiCatOther
}

private fun windowLabel(ms: Long): String {
    val s = ((ms + 500) / 1000).toInt()
    return when (s) {
        1 -> L.apiWinSecond
        60 -> L.apiWinMinute
        3600 -> L.apiWinHour
        else -> L.apiWinSeconds(s)
    }
}

private fun limitLabel(r: ApiRule): String = L.apiLimitPer(r.requests, windowLabel(r.windowMs))

private fun durLabel(ms: Long): String {
    val s = ((ms + 999) / 1000).coerceAtLeast(0)
    if (s < 60) return "${s}s"
    if (s < 3600) return "${(s + 59) / 60}m"
    return "${(s + 3599) / 3600}h"
}

private fun two(n: Int) = n.toString().padStart(2, '0')

private fun whenLabel(ts: Long): String {
    if (ts <= 0) return L.apiNever
    val tz = TimeZone.currentSystemDefault()
    val d = Instant.fromEpochMilliseconds(ts).toLocalDateTime(tz)
    val now = Instant.fromEpochMilliseconds(nowMillis()).toLocalDateTime(tz)
    val time = "${two(d.hour)}:${two(d.minute)}:${two(d.second)}"
    if (d.year == now.year && d.monthNumber == now.monthNumber && d.dayOfMonth == now.dayOfMonth) return time
    return "${two(d.dayOfMonth)}/${two(d.monthNumber)} $time"
}

/** 0..1 usage of the limit that matters most right now, or null. */
private fun fraction(s: ApiStat): Float? {
    val hl = s.headerLimit
    val hr = s.headerRemaining
    if (hl != null && hr != null && hl > 0) return ((hl - hr).toFloat() / hl).coerceIn(0f, 1f)
    val c = s.def.ceiling
    if (c != null && c.requests > 0) return (s.windowUsed.toFloat() / c.requests).coerceIn(0f, 1f)
    return null
}

private fun statusOf(s: ApiStat): ApiStatus {
    if (s.paused()) return ApiStatus.Paused
    if (!s.everUsed) return ApiStatus.Idle
    val f = fraction(s)
    return if (f != null && f >= 0.8f) ApiStatus.Near else ApiStatus.Ok
}

private fun logoAsset(id: String): String? = when (id) {
    "lastfm" -> "assets/icons/lastfm.svg"
    "listenbrainz" -> "assets/icons/listenbrainz.svg"
    "sonosphere" -> "assets/icons/sonosphere.svg"
    "atproto" -> "assets/icons/tealfm.svg"
    "musicbrainz" -> "assets/icons/musicbrainz.svg"
    "deezer" -> "assets/icons/deezer.svg"
    "itunes", "applemusic" -> "assets/icons/applemusic.svg"
    "ytmusic" -> "assets/icons/ytmusic.svg"
    "github", "githubstatic" -> "assets/icons/github.svg"
    else -> null
}

/** A listening service shows when it is the main one, connected, or was really used. */
private fun shown(s: ApiStat): Boolean {
    val service = when (s.def.id) {
        "lastfm" -> Service.LFM
        "listenbrainz" -> Service.LB
        "sonosphere" -> Service.SONO
        "atproto" -> Service.TEAL
        else -> return true
    }
    val settings = AppContainer.instance.settings
    // Without its own Last.fm account, Last.fm is only called for public facts
    return DataSource.main == service || s.total > 0 || DataSource.account(settings, service) != null
}

/** Settings > API: where images and videos come from, and every service with its limits and live use. */
@Composable
fun ApiPage(nav: NavController) {
    val container = AppContainer.instance
    val settings = container.settings
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme

    var tab by remember { mutableStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var stats by remember { mutableStateOf<List<ApiStat>>(emptyList()) }
    var userKey by remember { mutableStateOf("") }
    var backupOn by remember { mutableStateOf(false) }
    var lastfmStored by remember { mutableStateOf(0L) }
    var limiter by remember { mutableStateOf(ApiUsage.limiterEnabled) }
    var merge by remember { mutableStateOf(DataSource.merge) }
    var resetDialog by remember { mutableStateOf(false) }
    val canMerge = remember { DataSource.canMerge(settings) }

    var imgOn by remember { mutableStateOf(readImageOrder(settings.get(Prefs.imgOrder))) }
    var vidOn by remember { mutableStateOf(MotionPrefs.readOrder()) }

    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            val list = (ApiRegistry.all + ApiRegistry.cdn).map { ApiUsage.stat(it) }.filter(::shown)
            userKey = settings.get(Prefs.apiKey)
            backupOn = InternalKeys.fallbackOn(settings)
            // The disk scan is heavier: first time, then about every 15 s.
            if (tick % 5 == 0) {
                try {
                    val st = StorageManager.getStats()
                    lastfmStored = st.scrobbleBytes + st.apiBytes
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    // keep the last value
                }
            }
            tick++
            stats = list
            loading = false
            delay(3000)
        }
    }

    com.sanobld.laststats.ui.components.PageScaffold(title = L.apiTitle, onBack = { nav.pop() }, compact = true) { pad ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(pad)) { com.sanobld.laststats.ui.components.SkeletonList() }
            return@PageScaffold
        }
        Column(Modifier.fillMaxSize().padding(pad)) {
            // Connected M3 Expressive button group instead of the old underlined tabs
            com.sanobld.laststats.ui.components.M3TabSwitch(
                labels = listOf(tx("api_tab_sources"), tx("api_tab_apis")),
                selectedIndex = tab, onSelect = { tab = it },
                icons = listOf(Icons.Rounded.Layers, Icons.Rounded.Api),
                padding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 4.dp, end = 16.dp, bottom = 4.dp),
            )
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, top = 20.dp, end = 20.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (tab == 0) {
                    SourcesTab(
                        imgOn = imgOn,
                        onImg = { l ->
                            imgOn = l
                            ImageService.setOrder(l)
                        },
                        vidOn = vidOn,
                        onVid = { l ->
                            vidOn = l
                            MotionPrefs.saveOrder(l)
                        },
                        canMerge = canMerge,
                        merge = merge,
                        onMerge = { v ->
                            DataSource.setMerge(settings, v)
                            merge = v
                            if (v && DataSource.mergeActive(settings)) MergeJob.start(autoAdd = true)
                            else if (!v) MergeJob.reset()
                        },
                        onAnalyze = { nav.push("settings_merge") { MergePage(it) } },
                        onClearImages = {
                            scope.launchSafely {
                                StorageManager.clearImages()
                                ImageService.clearAll()
                                M3Overlay.toast(tx("api_img_cleared"))
                            }
                        },
                    )
                } else {
                    ApisTab(
                        stats = stats,
                        userKey = userKey,
                        backupOn = backupOn,
                        lastfmStored = lastfmStored,
                        limiter = limiter,
                        onLimiter = { v ->
                            ApiUsage.setLimiter(v)
                            limiter = v
                        },
                        onReset = { resetDialog = true },
                    )
                }
            }
        }
    }

    if (resetDialog) {
        AlertDialog(
            onDismissRequest = { resetDialog = false },
            title = { Text(L.apiReset) },
            text = { Text(L.apiResetBody) },
            confirmButton = {
                com.sanobld.laststats.ui.components.M3DialogButtons(
                    dismissLabel = L.commonCancel,
                    onDismiss = { resetDialog = false },
                    confirmLabel = L.apiReset,
                    onConfirm = {
                        resetDialog = false
                        scope.launch {
                            ApiUsage.reset()
                            stats = (ApiRegistry.all + ApiRegistry.cdn).map { ApiUsage.stat(it) }.filter(::shown)
                            M3Overlay.toast(L.apiResetDone)
                        }
                    },
                )
            },
        )
    }
}

private fun readImageOrder(raw: String): List<String> {
    val l = if (raw.isEmpty()) emptyList() else raw.split(',').filter { ImageService.defaultOrder.contains(it) }
    return l.ifEmpty { ImageService.defaultOrder }
}

@Composable
private fun SourcesTab(
    imgOn: List<String>,
    onImg: (List<String>) -> Unit,
    vidOn: List<String>,
    onVid: (List<String>) -> Unit,
    canMerge: Boolean,
    merge: Boolean,
    onMerge: (Boolean) -> Unit,
    onAnalyze: () -> Unit = {},
    onAddOther: () -> Unit = {},
    onClearImages: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val lb = DataSource.lb
    FoldCard(title = tx("api_img_sec"), subtitle = tx("api_img_sub"), icon = Icons.Rounded.Image) {
        Column {
            SourceRanker(
                embedded = true,
                title = tx("api_img_sec"),
                subtitle = tx("api_img_sub"),
                items = buildList {
                    add(RankItem("apple", "Apple Music", Icons.Rounded.MusicNote, "assets/icons/applemusic.svg"))
                    add(RankItem("ytmusic", "YouTube Music", Icons.Rounded.MusicVideo, "assets/icons/ytmusic.svg"))
                    add(RankItem("deezer", "Deezer", Icons.Rounded.GraphicEq, "assets/icons/deezer.svg"))
                    add(RankItem("audiodb", "TheAudioDB", Icons.Rounded.Album, "assets/icons/audiodb.svg"))
                    add(RankItem("musicbrainz", "MusicBrainz", Icons.Rounded.LibraryMusic, "assets/icons/musicbrainz.svg"))
                    add(RankItem("wikipedia", "Wikipedia", Icons.Rounded.Public, "assets/icons/wikipedia.svg"))
                    if (!lb) add(RankItem("lastfm", "Last.fm", Icons.Rounded.BarChart, "assets/icons/lastfm.svg"))
                },
                enabled = imgOn,
                onChanged = onImg,
            )
            M3LabelButton(
                label = tx("api_img_clear"),
                onClick = onClearImages,
                kind = M3ButtonKind.Text,
                icon = Icons.Rounded.Refresh,
                height = 44.dp,
            )
        }
    }
    FoldCard(title = tx("api_vid_sec"), subtitle = tx("api_img_sub"), icon = Icons.Rounded.Movie) {
        SourceRanker(
            embedded = true,
            title = tx("api_vid_sec"),
            subtitle = tx("api_img_sub"),
            items = listOf(
                RankItem("apple", "Apple Music", Icons.Rounded.MusicNote, "assets/icons/applemusic.svg"),
                RankItem("spotify", "Spotify", Icons.Rounded.GraphicEq, "assets/icons/spotify.svg"),
                RankItem("youtube", "YouTube Music", Icons.Rounded.MusicVideo, "assets/icons/ytmusic.svg"),
            ),
            enabled = vidOn,
            onChanged = onVid,
        )
    }
    if (!lb) {
        FoldCard(title = tx("api_meta_sec"), subtitle = tx("api_meta_lfm_note"), icon = Icons.Rounded.Info) {
            Text(
                tx("api_meta_lfm_note"),
                modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ApisTab(
    stats: List<ApiStat>,
    userKey: String,
    backupOn: Boolean,
    lastfmStored: Long,
    limiter: Boolean,
    onLimiter: (Boolean) -> Unit,
    onReset: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val today = stats.sumOf { it.today }
    val errors = stats.sumOf { it.errors }
    val limited = stats.sumOf { it.throttled }

    // Three tiles glued together, like the stat cards elsewhere: the first one stands out
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        SummaryCell(L.apiSumToday, today, scheme.primaryContainer, scheme.onPrimaryContainer, com.sanobld.laststats.ui.components.m3GroupShape(0, 3, inner = 8.dp), Modifier.weight(1.3f))
        SummaryCell(L.apiSumErrors, errors, if (errors > 0) scheme.errorContainer else scheme.surfaceContainerHigh, if (errors > 0) scheme.onErrorContainer else scheme.onSurface, com.sanobld.laststats.ui.components.m3GroupShape(1, 3, inner = 8.dp), Modifier.weight(1f))
        SummaryCell(L.apiSumLimited, limited, if (limited > 0) scheme.errorContainer else scheme.surfaceContainerHigh, if (limited > 0) scheme.onErrorContainer else scheme.onSurface, com.sanobld.laststats.ui.components.m3GroupShape(2, 3, inner = 8.dp), Modifier.weight(1f))
    }

    SettingsSection(L.apiTitle) {
        row {
            SettingSwitchRow(
                icon = Icons.Rounded.Speed,
                title = L.apiLimiter,
                subtitle = L.apiLimiterSub,
                value = limiter,
                onChanged = onLimiter,
            )
        }
    }
    Text(L.apiIntro, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)

    for (cat in categoryOrder) {
        val inCat = stats.filter { it.def.category == cat }
        if (inCat.isEmpty()) continue
        Spacer(Modifier.height(8.dp))
        Text(
            categoryLabel(cat),
            modifier = Modifier.padding(start = 16.dp, bottom = 2.dp),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = scheme.primary,
        )
        // One connected group per category, like the settings sections
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            inCat.forEachIndexed { i, s -> ApiTile(s, userKey, backupOn, lastfmStored, i, inCat.size) }
        }
    }

    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.Top) {
        Icon(Icons.Rounded.Info, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(tx("api_help"), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
    }
    Spacer(Modifier.height(8.dp))
    com.sanobld.laststats.ui.components.M3LabelButton(
        L.apiReset, onReset, Modifier.fillMaxWidth(),
        kind = com.sanobld.laststats.ui.components.M3ButtonKind.Tonal, icon = Icons.Rounded.RestartAlt, height = 52.dp,
    )
}

@Composable
private fun SummaryCell(label: String, value: Int, container: Color, content: Color, shape: androidx.compose.ui.graphics.Shape, modifier: Modifier) {
    Column(modifier.clip(shape).background(container).padding(horizontal = 16.dp, vertical = 18.dp)) {
        Text("$value", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = content)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = 0.8f), maxLines = 2)
    }
}

@Composable
private fun DetailRow(k: String, v: String, color: Color? = null) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Text(k, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(
            v,
            modifier = Modifier.weight(1f, fill = false),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = color ?: scheme.onSurface,
        )
    }
}

@Composable
private fun ApiTile(s: ApiStat, userKey: String, backupOn: Boolean, lastfmStored: Long, index: Int = 0, count: Int = 1) {
    val scheme = MaterialTheme.colorScheme
    val isLastfm = s.def.id == "lastfm"
    val isLb = s.def.id == "listenbrainz"
    val lbMode = DataSource.lb
    val isMain = s.def.id == when (DataSource.main) {
        Service.LFM -> "lastfm"
        Service.LB -> "listenbrainz"
        Service.SONO -> "sonosphere"
        Service.TEAL -> "atproto"
    }
    var open by remember(s.def.id) { mutableStateOf(isLastfm || isMain) }
    val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 180f else 0f, label = "turn")
    val st = statusOf(s)
    val (label, color) = when (st) {
        ApiStatus.Idle -> L.apiStatusIdle to scheme.onSurfaceVariant
        ApiStatus.Ok -> L.apiStatusOk to scheme.primary
        ApiStatus.Near -> L.apiStatusNear to scheme.tertiary
        ApiStatus.Paused -> L.apiStatusPaused to scheme.error
    }
    val frac = fraction(s)
    val big = 24.dp
    val small = 6.dp
    val shape = RoundedCornerShape(
        topStart = if (index == 0) big else small, topEnd = if (index == 0) big else small,
        bottomStart = if (index == count - 1) big else small, bottomEnd = if (index == count - 1) big else small,
    )
    val now = nowMillis()

    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(scheme.surfaceContainer)
            .animateContentSize(),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .m3Clickable(onClick = { open = !open }, shape = shape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val asset = logoAsset(s.def.id)
            Box(Modifier.size(40.dp).clip(androidx.compose.foundation.shape.CircleShape).background(scheme.secondaryContainer), contentAlignment = Alignment.Center) {
                if (asset == null) {
                    Icon(Icons.Rounded.CloudQueue, null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                } else {
                    BrandIcon(asset, Icons.Rounded.CloudQueue, size = 22.dp, color = scheme.primary)
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(s.def.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${L.apiToday}: ${s.today}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.width(8.dp))
                    // Status as a small pill in its colour
                    Text(
                        label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = color,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                if (frac != null) {
                    Spacer(Modifier.height(6.dp))
                    M3LinearProgress(
                        modifier = Modifier.fillMaxWidth(),
                        value = frac,
                        minHeight = 5.dp,
                        color = if (frac >= 0.8f) scheme.tertiary else scheme.primary,
                        backgroundColor = scheme.surfaceContainerHighest,
                    )
                }
            }
            Icon(Icons.Rounded.ExpandMore, null, tint = scheme.onSurfaceVariant, modifier = Modifier.rotate(turn))
        }
        if (open) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                val official = s.def.official
                DetailRow(L.apiProviderLimit, if (official != null) limitLabel(official) else L.apiNoLimit)
                val ceiling = s.def.ceiling
                if (ceiling != null) DetailRow(L.apiAppCeiling, limitLabel(ceiling))
                val hl = s.headerLimit
                val hr = s.headerRemaining
                if (hl != null && hr != null) {
                    DetailRow(L.apiRemaining, "$hr / $hl")
                    if (s.resetAtMs > 0) DetailRow(L.apiResetsIn(durLabel(s.resetAtMs - now)), "")
                } else if (ceiling != null) {
                    DetailRow(L.apiWindowUsage, "${s.windowUsed} / ${ceiling.requests}")
                }
                if (s.paused(now)) {
                    Text(
                        L.apiPausedFor(durLabel(s.cooldownUntilMs - now)),
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.error,
                    )
                }
                HorizontalDivider(Modifier.padding(vertical = 10.dp), color = scheme.outlineVariant.copy(alpha = 0.5f))
                DetailRow(L.apiToday, "${s.today}")
                DetailRow(L.apiLastHour, "${s.lastHour}")
                DetailRow(L.apiTotal, "${s.total}")
                DetailRow(L.apiSumErrors, "${s.errors}", if (s.errors > 0) scheme.error else null)
                DetailRow(L.apiRateLimited, "${s.throttled}", if (s.throttled > 0) scheme.error else null)
                DetailRow(L.apiSkipped, "${s.skipped}")
                DetailRow(L.apiLastCall, if (s.lastTs > 0) "${whenLabel(s.lastTs)} · ${s.lastStatus}" else L.apiNever)
                Spacer(Modifier.height(6.dp))
                val note = MaterialTheme.typography.bodySmall
                if (isLastfm && lbMode) {
                    Text(tx("lfm_merge_s"), style = note, color = scheme.onSurfaceVariant)
                } else if (isLastfm) {
                    LastfmExtras(userKey, backupOn, lastfmStored)
                } else if (isLb && lbMode) {
                    Text(tx("lbl_api_lb"), style = note, color = scheme.onSurfaceVariant)
                } else {
                    Text(if (s.def.sharedKey) L.apiSharedKey else L.apiNoKey, style = note, color = scheme.onSurfaceVariant)
                }
                if (s.def.unofficial) {
                    Text(L.apiUnofficial, modifier = Modifier.padding(top = 6.dp), style = note, color = scheme.tertiary)
                }
            }
        }
    }
}

@Composable
private fun LastfmExtras(userKey: String, backupOn: Boolean, stored: Long) {
    val scheme = MaterialTheme.colorScheme
    val pool = InternalKeys.pool
    val idx = pool.indexOf(userKey)
    val keyText = if (idx >= 0) L.apiBuiltinKey(idx + 1, pool.size) else L.apiOwnKey
    val labels = listOf("user") + (1..pool.size).map { "builtin$it" }
    var perKey by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    LaunchedEffect(userKey, pool.size) {
        while (true) {
            val out = ArrayList<Pair<String, String>>()
            for (l in labels) {
                val (total, today) = ApiUsage.keyUsage(l)
                if (total == 0) continue
                val name = if (l == "user") L.apiOwnKey else L.apiBuiltinKey(l.substring(7).toInt(), pool.size)
                out.add(name to "$today / $total")
            }
            perKey = out
            delay(3000)
        }
    }
    val over = stored > LASTFM_STORAGE_CAP
    DetailRow(L.apiKeyInUse, keyText)
    DetailRow(if (backupOn) L.apiBackupOn else L.apiBackupOff, "")
    if (perKey.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        Text(L.apiPerKey, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = scheme.onSurfaceVariant)
        perKey.forEach { DetailRow(it.first, it.second) }
    }
    Spacer(Modifier.height(10.dp))
    DetailRow(
        L.apiStorageTitle,
        L.apiStorageValue(StorageManager.formatBytes(stored), StorageManager.formatBytes(LASTFM_STORAGE_CAP)),
        if (over) scheme.error else null,
    )
    if (over) Text(L.apiStorageOver, modifier = Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = scheme.error)
    Spacer(Modifier.height(10.dp))
    Text(L.apiLastfmNote, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
}
