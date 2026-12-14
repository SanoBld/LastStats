package com.sanobld.laststats.ui.screens.dashboard

import androidx.compose.ui.draw.drawBehind

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.widthIn
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.fmtDateDmy
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.decodeImageBitmap
import com.sanobld.laststats.core.int
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.HeaderImageStore
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.remote.ImageService
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.MotionArtworkService
import com.sanobld.laststats.domain.AchievementsEngine
import com.sanobld.laststats.system.WidgetService
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3LinearProgress
import com.sanobld.laststats.ui.components.MotionArtworkVideo
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.SkeletonBlock
import com.sanobld.laststats.ui.screens.charts.GhCalendar
import com.sanobld.laststats.ui.screens.charts.TrendChart
import com.sanobld.laststats.ui.screens.detail.FillImage
import com.sanobld.laststats.ui.screens.detail.SectionHeader
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import androidx.compose.runtime.collectAsState as collectFlowAsState

// ── Header image chosen in the settings ──────────────────────────────────────

private fun periodOf(v: String): Period = Period.entries.firstOrNull { it.apiValue == v } ?: Period.Overall

private suspend fun resolveTop(kind: String, period: String, state: DashboardState, service: LastFmService): String {
    val p = periodOf(period)
    return when (kind) {
        "top_track" -> {
            val t = if (p == Period.Overall) state.topTrack else service.getTopTracks(p, 1).firstOrNull()
            if (t == null) "" else ImageService.resolveTrack(t.name, t.artist, t.image.real.ifEmpty { null })
        }
        "top_album" -> {
            val a = if (p == Period.Overall) state.topAlbum else service.getTopAlbums(p, 1).firstOrNull()
            if (a == null) "" else ImageService.resolveAlbum(a.name, a.artist, a.image.real.ifEmpty { null })
        }
        "top_artist" -> {
            val a = if (p == Period.Overall) state.topArtist else service.getTopArtists(p, 1).firstOrNull()
            if (a == null) "" else ImageService.resolveArtist(a.name, a.image.real.ifEmpty { null })
        }
        else -> ""
    }
}

/** Address of the header picture for the chosen source (now playing, top item, custom picture), "" for none. */
@Composable
internal fun rememberHeaderImageUrl(state: DashboardState, service: LastFmService): String {
    val settings = AppContainer.instance.settings
    val source by settings.collectAsState(Prefs.headerSource)
    val period by settings.collectAsState(Prefs.headerPeriod)
    val fallbackType by settings.collectAsState(Prefs.headerFallbackType)
    val fallbackPeriod by settings.collectAsState(Prefs.headerFallbackPeriod)
    val customUrl by settings.collectAsState(Prefs.headerCustomUrl)
    val fallbackUrl by settings.collectAsState(Prefs.headerFallbackUrl)
    LaunchedEffect(Unit) { HeaderImageStore.load(settings) }
    val localBytes by HeaderImageStore.bytes.collectFlowAsState()
    val np = state.nowPlaying
    val url by produceState(
        "", source, period, fallbackType, fallbackPeriod, customUrl, fallbackUrl, localBytes?.size, np?.name, np?.artist,
        state.topTrack?.name, state.topAlbum?.name, state.topArtist?.name,
    ) {
        value = try {
            when (source) {
                "custom" -> if (HeaderImageStore.has) HeaderImageStore.MARKER else customUrl
                "nowplaying" -> {
                    var u = ""
                    if (np != null) u = ImageService.resolveTrack(np.name, np.artist, np.image.real.ifEmpty { null })
                    if (u.isEmpty() && fallbackType != "none") {
                        u = if (fallbackType == "custom_url") fallbackUrl else resolveTop(fallbackType, fallbackPeriod, state, service)
                    }
                    u
                }
                "top_track", "top_album", "top_artist" -> resolveTop(source, period, state, service)
                else -> ""
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
    }
    return url
}

/** Picture of the header: the local file when [url] is the marker, the web picture otherwise. */
@Composable
private fun HeaderPicture(url: String, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    if (url == HeaderImageStore.MARKER) {
        val bytes by HeaderImageStore.bytes.collectFlowAsState()
        val bmp by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, bytes) {
            val b = bytes
            value = if (b == null) null else withContext(Dispatchers.Default) { decodeImageBitmap(b, 1600) }
        }
        val b = bmp
        if (b != null) Image(b, null, modifier, contentScale = ContentScale.Crop)
        else Box(modifier.background(gradientOf(scheme)))
    } else {
        FillImage(url, 1200, modifier) { Box(modifier.background(gradientOf(scheme))) }
    }
}

private fun gradientOf(s: androidx.compose.material3.ColorScheme) =
    com.sanobld.laststats.ui.theme.decoBrush(s.surfaceContainerHigh) { Brush.linearGradient(listOf(s.primary, s.secondary, s.tertiary)) }

/** Slowly moving blurred copies of the cover, for the "music animation" setting. */
@Composable
private fun AmbientHeader(url: String) {
    val scheme = MaterialTheme.colorScheme
    val eco by AppContainer.instance.state.ecoModeActive.collectFlowAsState()
    val still = eco || LocalReducedMotion.current
    // Read inside graphicsLayer only: the loop redraws the layers without recomposing the header.
    val loop = com.sanobld.laststats.ui.theme.rememberLoop(36_000, enabled = !still)
    Box(Modifier.fillMaxSize().clipToBounds()) {
        Box(Modifier.fillMaxSize().blur(26.dp)) {
            data class Layer(val k: Float, val scale: Float, val dx: Float, val dy: Float, val rot: Float, val phase: Float, val opacity: Float)
            val layers = listOf(
                Layer(1f, 1.30f, 26f, 16f, 0.05f, 0f, 1f),
                Layer(2f, 1.55f, 40f, 22f, 0.12f, 0.33f, 0.55f),
                Layer(3f, 1.80f, 54f, 30f, 0.20f, 0.66f, 0.40f),
            )
            for (l in layers) {
                HeaderPicture(
                    url,
                    Modifier.fillMaxSize().graphicsLayer {
                        val time = loop.value
                        val a = (2.0 * kotlin.math.PI * (time * l.k + l.phase)).toFloat()
                        translationX = kotlin.math.sin(a) * l.dx
                        translationY = kotlin.math.cos(a * 0.8f) * l.dy
                        val sc = l.scale + 0.06f * kotlin.math.sin(a * 2f)
                        scaleX = sc
                        scaleY = sc
                        rotationZ = kotlin.math.sin(a * 0.5f) * l.rot * 180f / kotlin.math.PI.toFloat()
                        alpha = l.opacity
                    },
                )
            }
        }
        // Slow colour wash from the theme
        val wash = scheme.primary.copy(alpha = 0.22f)
        Box(
            Modifier.fillMaxSize().drawBehind {
                val time = loop.value
                drawRect(
                    com.sanobld.laststats.ui.theme.decoBrush(Color.Transparent) { Brush.radialGradient(
                        listOf(wash, Color.Transparent),
                        center = androidx.compose.ui.geometry.Offset(
                            400f + kotlin.math.cos(time * 4f * kotlin.math.PI.toFloat()) * 300f,
                            200f + kotlin.math.sin(time * 4f * kotlin.math.PI.toFloat()) * 120f,
                        ),
                        radius = 700f,
                    ) },
                )
            },
        )
    }
}

/**
 * Background of the dashboard header: the chosen picture with the chosen change animation, blur and music animation,
 * the animated cover of the song now playing, and the gradient when there is no picture.
 */
@Composable
internal fun HeaderBackground(url: String, nowPlaying: Track?) {
    val settings = AppContainer.instance.settings
    val animation by settings.collectAsState(Prefs.headerAnimation)
    val blur by settings.collectAsState(Prefs.headerBlur)
    val musicAnim by settings.collectAsState(Prefs.headerMusicAnim)
    val dashMotion by settings.collectAsState(Prefs.dashMotion)
    val motionPref by settings.collectAsState(Prefs.motionArtwork)
    val motionArtwork = motionPref && !com.sanobld.laststats.core.rememberLiteMode()
    val eco by AppContainer.instance.state.ecoModeActive.collectFlowAsState()
    val scheme = MaterialTheme.colorScheme

    // Nothing: a still, sharp picture (no moving blurred layers, no blur)
    val nothing = com.sanobld.laststats.ui.theme.LocalNothingUi.current
    val key = (if (musicAnim && nowPlaying != null && !nothing) "ambient:" else "still:") + url
    AnimatedContent(
        targetState = key,
        transitionSpec = {
            val d = if (animation == "none") 0 else 700
            val t: ContentTransform = when (animation) {
                "slide" -> (fadeIn(tween(d)) + slideInHorizontally(tween(d)) { (it * 0.06f).toInt() }) togetherWith fadeOut(tween(d))
                "zoom" -> (fadeIn(tween(d)) + scaleIn(tween(d), initialScale = 1.1f)) togetherWith fadeOut(tween(d))
                else -> fadeIn(tween(d)) togetherWith fadeOut(tween(d))
            }
            t
        },
        modifier = Modifier.fillMaxSize(),
        label = "headerBg",
    ) { k ->
        when {
            url.isEmpty() -> Box(Modifier.fillMaxSize().background(gradientOf(scheme)))
            k.startsWith("ambient:") -> AmbientHeader(url)
            else -> Box(Modifier.fillMaxSize().clipToBounds()) {
                HeaderPicture(url, Modifier.fillMaxSize().then(if (blur > 0.5 && !nothing) Modifier.blur(blur.toFloat().dp) else Modifier))
            }
        }
    }

    // Animated cover of the song now playing
    val wanted = nowPlaying != null && motionArtwork && dashMotion && !eco && MotionArtworkService.supported
    val video by produceState<String?>(null, wanted, nowPlaying?.name, nowPlaying?.artist, nowPlaying?.album) {
        value = null
        val np = nowPlaying
        if (!wanted || np == null || np.artist.isEmpty()) return@produceState
        value = try {
            MotionArtworkService.find(artist = np.artist, album = np.album, track = np.name, dashboard = true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    var failed by remember(video) { mutableStateOf(false) }
    val v = video
    if (wanted && v != null && !failed) {
        MotionArtworkVideo(v, Modifier.fillMaxSize(), onFailed = { failed = true })
    }
}

// ── Chart section (calendar or monthly) ──────────────────────────────────────

private fun dayKeyOf(sec: Long, tz: TimeZone): Pair<String, String> {
    val dt = Instant.fromEpochSeconds(sec).toLocalDateTime(tz)
    val m = dt.monthNumber.toString().padStart(2, '0')
    return "${dt.year}-$m-${dt.dayOfMonth.toString().padStart(2, '0')}" to "${dt.year}-$m"
}

private fun toJson(calendar: Map<String, Int>, monthly: Map<String, Int>): JsonElement = buildJsonObject {
    put("calendar", buildJsonObject { for ((k, v) in calendar) put(k, v) })
    put("monthly", buildJsonObject { for ((k, v) in monthly) put(k, v) })
}

private fun readMap(el: JsonElement?): Map<String, Int> =
    el.asObject()?.mapValues { it.value.int() } ?: emptyMap()

/** Last chart shown, for the life of the app: coming back to the dashboard never shows the skeleton again. */
private object DashChartMemory {
    var user: String = ""
    var calendar: Map<String, Int>? = null
    var monthly: Map<String, Int>? = null

    fun forUser(name: String) {
        if (name != user) {
            user = name
            calendar = null
            monthly = null
        }
    }
}

/**
 * Daily and monthly counts of the last [days] from the history on the device, or null when that history
 * does not cover the range yet (first download still running, years missing).
 */
private suspend fun localChart(days: Int, tz: TimeZone): Pair<Map<String, Int>, Map<String, Int>>? =
    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        val store = com.sanobld.laststats.data.local.ScrobblesStore
        if (store.getMeta() == null) return@withContext null
        val nowSec = Clock.System.now().epochSeconds
        val since = nowSec - (days - 1) * 86_400L
        val fromYear = Instant.fromEpochSeconds(since).toLocalDateTime(tz).year
        val toYear = Instant.fromEpochSeconds(nowSec).toLocalDateTime(tz).year
        val reg = com.sanobld.laststats.data.repository.ScrobblesRepository.registrationYear()
        for (y in maxOf(fromYear, reg)..toYear) if (!store.isYearCached(y)) return@withContext null
        val cal = HashMap<String, Int>()
        val mon = HashMap<String, Int>()
        for (r in store.recordsBetween(since, nowSec + 1)) {
            val (d, m) = dayKeyOf(r.ts, tz)
            cal[d] = (cal[d] ?: 0) + 1
            mon[m] = (mon[m] ?: 0) + 1
        }
        cal to mon
    }

/** The chart chosen in the settings: the last weeks as a calendar, or the months as a line. */
@Composable
internal fun DashChartSection(service: LastFmService) {
    val settings = AppContainer.instance.settings
    val chart by settings.collectAsState(Prefs.dashboardChart)
    val tz = remember { TimeZone.currentSystemDefault() }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Enough weeks to fill the card: 10 px cells with 3 px gaps
        val weeks = ((maxWidth.value - 32f - 28f - 30f) / 13f).toInt().coerceIn(20, 53)
        val days = weeks * 7
        // Kept across width changes: a new number of weeks redraws the same data, no skeleton
        DashChartMemory.forUser(service.username)
        var calendar by remember { mutableStateOf<Map<String, Int>?>(DashChartMemory.calendar) }
        var monthly by remember { mutableStateOf<Map<String, Int>?>(DashChartMemory.monthly) }
        var loading by remember { mutableStateOf(DashChartMemory.calendar == null) }
        val revision by com.sanobld.laststats.data.local.ScrobblesStore.revision.collectFlowAsState()

        LaunchedEffect(days, service.username, revision) {
            val cacheKey = "dashchart_${days}d"
            if (calendar == null) {
                val cached = DataCache.getSync(cacheKey) ?: DataCache.getSync("dashchart_last")
                if (cached != null) {
                    calendar = readMap(cached.path("calendar"))
                    monthly = readMap(cached.path("monthly"))
                    WidgetService.pushHeatmap(calendar.orEmpty())
                }
            }
            // The history saved on the device covers the whole range: count from it (instant, no network).
            // New scrobbles arrive by the background sync, which bumps the revision and redraws this.
            val local = localChart(days, tz)
            if (local != null) {
                calendar = local.first
                monthly = local.second
                DashChartMemory.calendar = local.first
                DashChartMemory.monthly = local.second
                loading = false
                WidgetService.pushHeatmap(local.first)
                return@LaunchedEffect
            }
            loading = calendar == null
            try {
                val nowSec = Clock.System.now().epochSeconds
                val since = nowSec - (days - 1) * 86_400L
                val cal = HashMap<String, Int>()
                val mon = HashMap<String, Int>()
                fun ingest(tracks: List<Track>) {
                    for (t in tracks) {
                        if (t.nowPlaying || t.playedAt <= 0) continue
                        val (d, m) = dayKeyOf(t.playedAt, tz)
                        cal[d] = (cal[d] ?: 0) + 1
                        mon[m] = (mon[m] ?: 0) + 1
                    }
                }
                val first = service.getRecentTracks(limit = 200, page = 1, from = since, to = nowSec)
                ingest(first.tracks)
                if (first.totalPages > 1) {
                    val rest = coroutineScope {
                        (2..first.totalPages).map { p ->
                            async {
                                try {
                                    service.getRecentTracks(limit = 200, page = p, from = since, to = nowSec).tracks
                                } catch (e: CancellationException) {
                                    throw e
                                } catch (_: Exception) {
                                    emptyList()
                                }
                            }
                        }.awaitAll()
                    }
                    rest.forEach { ingest(it) }
                }
                calendar = cal
                monthly = mon
                DashChartMemory.calendar = cal
                DashChartMemory.monthly = mon
                WidgetService.pushHeatmap(cal)
                DataCache.set(cacheKey, toJson(cal, mon))
                DataCache.set("dashchart_last", toJson(cal, mon))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The cached chart stays.
            }
            loading = false
        }

        Column(Modifier.fillMaxWidth()) {
            SectionHeader(if (chart == "monthly") L.dashChartMonthlyLabel else L.dashChartCalendarLabel)
            val cal = calendar
            val mon = monthly
            when {
                cal == null && loading -> Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    SkeletonBlock(Modifier.fillMaxWidth(), height = 160.dp)
                }
                chart == "monthly" -> Box(Modifier.padding(horizontal = 16.dp)) { TrendChart(mon.orEmpty()) }
                else -> {
                    val today = Clock.System.now().toLocalDateTime(tz).date
                    Box(Modifier.padding(horizontal = 16.dp)) {
                        GhCalendar(cal.orEmpty(), today.minus(days - 1, DateTimeUnit.DAY), today)
                    }
                }
            }
        }
    }
}

// ── Profile menu ─────────────────────────────────────────────────────────────

private data class MenuTile(val id: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val label: String, val danger: Boolean = false, val badge: Int = 0)

/** Dialog opened from the avatar: the profile summary and shortcuts. [onPick] gets the id of the chosen shortcut. */
@Composable
internal fun ProfileMenu(state: DashboardState, username: String, unread: Int, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val sc = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val nick = settings.get(Prefs.displayName).trim()
    val achievements = settings.get(Prefs.achievementsEnabled)
    val showBadge = settings.get(Prefs.showNewsBadge)
    val user = state.user
    val name = user?.name?.ifEmpty { username } ?: username
    val realName = user?.realName.orEmpty()
    val country = user?.country.orEmpty()
    val total = state.total
    val level = AchievementsEngine.accountLevel(total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
    val from = AchievementsEngine.levelThreshold(level)
    val to = AchievementsEngine.levelThreshold(level + 1)
    val ratio = if (to > from) ((total - from).toFloat() / (to - from)).coerceIn(0f, 1f) else 0f
    val bigName = nick.ifEmpty { name }
    val reg = user?.registeredAt ?: 0L
    val regStr = if (reg > 0) fmtDateDmy(reg * 1000) else ""
    val avatar = user?.image?.real.orEmpty()

    val tiles = buildList {
        add(MenuTile("news", Icons.Rounded.Notifications, L.newsWhatsNew, badge = if (showBadge) unread else 0))
        add(MenuTile("recap", Icons.Rounded.AutoStories, L.dashRecap))
        add(MenuTile("year_recap", Icons.Rounded.Celebration, tx("yr_title")))
        if (achievements) add(MenuTile("achievements", Icons.Outlined.EmojiEvents, L.achvTitle))
        add(MenuTile("qrscan", Icons.Rounded.QrCodeScanner, tx("ui_scan_a_profile")))
        add(MenuTile("connections", Icons.Rounded.Link, tx("conn_btn_t")))
        add(MenuTile("refresh", Icons.Rounded.Refresh, L.dashRefresh))
        add(MenuTile("reset", Icons.Outlined.DeleteSweep, L.dashResetCache, danger = true))
        add(MenuTile("settings", Icons.Rounded.Settings, L.navSettings))
    }

    Dialog(onDismissRequest = onDismiss, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        // Grows in with a spatial spring (Material 3 Expressive dialog motion), like the original app.
        val reduced = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
        val enter = androidx.compose.runtime.remember { androidx.compose.animation.core.Animatable(if (reduced) 1f else 0f) }
        androidx.compose.runtime.LaunchedEffect(Unit) { enter.animateTo(1f, com.sanobld.laststats.ui.theme.M3Motion.spatialDefault()) }
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 24.dp).widthIn(max = 380.dp).fillMaxWidth()
                .graphicsLayer {
                    val v = enter.value
                    val sc0 = 0.86f + 0.14f * v
                    scaleX = sc0
                    scaleY = sc0
                    alpha = v.coerceIn(0f, 1f)
                }
                .clip(RoundedCornerShape(32.dp)).background(sc.surfaceContainerHigh)
                .verticalScroll(rememberScrollState()).padding(18.dp),
        ) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).m3Clickable(onClick = { onPick("my_profile") }).padding(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Picture in its Material You shape only (no circle, no ring)
                if (avatar.isNotEmpty()) {
                    M3NetImage(url = avatar, size = 72.dp, seed = name)
                } else {
                    Box(Modifier.size(72.dp).clip(com.sanobld.laststats.ui.theme.ImageShape(com.sanobld.laststats.ui.theme.shapeIndexFor(name))).background(sc.primaryContainer), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Person, null, tint = sc.onPrimaryContainer, modifier = Modifier.size(34.dp))
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(bigName, maxLines = 1, overflow = TextOverflow.Ellipsis, color = sc.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    if (nick.isNotEmpty() && nick != name) Text("@$name", maxLines = 1, overflow = TextOverflow.Ellipsis, color = sc.onSurfaceVariant, fontSize = 13.sp)
                    else if (realName.isNotEmpty() && realName != bigName) Text(realName, maxLines = 1, overflow = TextOverflow.Ellipsis, color = sc.onSurfaceVariant, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MusicNote, null, Modifier.size(13.dp), tint = sc.onSurfaceVariant)
                        Spacer(Modifier.width(2.dp))
                        Text(fmtFull(total), color = sc.onSurfaceVariant, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        if (country.isNotEmpty() && country != "None") {
                            Spacer(Modifier.width(10.dp))
                            Icon(Icons.Outlined.LocationOn, null, Modifier.size(13.dp), tint = sc.onSurfaceVariant)
                            Spacer(Modifier.width(2.dp))
                            Text(country, color = sc.onSurfaceVariant, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (regStr.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.CalendarToday, null, Modifier.size(12.dp), tint = sc.onSurfaceVariant)
                            Spacer(Modifier.width(2.dp))
                            Text(L.memberSince(regStr), color = sc.onSurfaceVariant, fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (achievements) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(tx("ui_lvl", mapOf("level" to "$level")), color = sc.primary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.width(8.dp))
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(3.dp))) {
                                M3LinearProgress(Modifier.fillMaxWidth(), value = ratio, minHeight = 5.dp, backgroundColor = sc.primary.copy(alpha = 0.15f))
                            }
                        }
                    }
                }
                Box(Modifier.clip(CircleShape).m3Clickable(onClick = { onPick("profile") }).padding(8.dp)) {
                    Icon(Icons.Rounded.ChevronRight, null, tint = sc.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(10.dp))
            for ((r, row) in tiles.chunked(3).withIndex()) {
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((c, t) in row.withIndex()) {
                        // Tiles arrive one after the other.
                        com.sanobld.laststats.ui.theme.M3Reveal(Modifier.weight(1f), delayMs = 40 + (r * 3 + c) * 30) {
                            MenuTileView(t, Modifier.fillMaxWidth()) { onPick(t.id) }
                        }
                    }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun MenuTileView(t: MenuTile, modifier: Modifier, onClick: () -> Unit) {
    val sc = MaterialTheme.colorScheme
    val fg = if (t.danger) sc.error else sc.onSecondaryContainer
    Box(
        modifier.height(88.dp).clip(RoundedCornerShape(24.dp)).background(sc.secondaryContainer)
            .then(Modifier.border18(sc.outline.copy(alpha = 0.4f)))
            .m3Clickable(onClick, shape = RoundedCornerShape(24.dp)).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box {
                Icon(t.icon, null, Modifier.size(24.dp), tint = fg)
                if (t.badge > 0) {
                    Text(
                        if (t.badge > 9) "9+" else "${t.badge}",
                        Modifier.align(Alignment.TopEnd).padding(start = 22.dp).clip(RoundedCornerShape(12.dp)).background(sc.primary).padding(horizontal = 4.dp),
                        color = sc.onPrimary, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(t.label, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis, color = fg, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, lineHeight = 13.sp)
        }
    }
}

private fun Modifier.border18(color: Color): Modifier =
    this.then(Modifier.border(BorderStroke(1.2.dp, color), RoundedCornerShape(24.dp)))

/** Asks before the caches are emptied. */
@Composable
internal fun ResetCacheDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(L.dashResetCache) },
        text = { Text(L.dashResetCacheConfirm) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(L.commonApply) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.commonCancel) } },
    )
}

/** Year recap shortcut: shown in the first fifteen days of January. */
internal fun yearRecapSeason(): Boolean {
    val n = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())
    return n.monthNumber == 1 && n.dayOfMonth <= 15
}
