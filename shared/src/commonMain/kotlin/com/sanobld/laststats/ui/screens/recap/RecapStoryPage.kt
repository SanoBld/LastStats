package com.sanobld.laststats.ui.screens.recap

import androidx.compose.material.icons.rounded.Today
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Headphones
import com.sanobld.laststats.ui.theme.toShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.sanobld.laststats.ui.screens.charts.chartCard
import com.sanobld.laststats.core.tx
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.encodePng
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.RankedEntry
import com.sanobld.laststats.data.model.RecapData
import com.sanobld.laststats.data.model.RecapKind
import com.sanobld.laststats.data.remote.ImageService
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.RecapLoader
import com.sanobld.laststats.system.AppShare
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3Loader
import com.sanobld.laststats.ui.components.M3ShapedBox
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.components.M3TonalButton
import com.sanobld.laststats.ui.components.ShareBlob
import com.sanobld.laststats.ui.components.ShareLabel
import com.sanobld.laststats.ui.components.ShareMark
import com.sanobld.laststats.ui.components.ShareRank
import com.sanobld.laststats.ui.components.ShareTile
import com.sanobld.laststats.ui.components.shareSolidColor
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.screens.detail.FillImage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

private class PeriodState(val data: RecapData?, val loading: Boolean, val failed: Boolean)

private fun typeOf(category: Int) = when (category) {
    0 -> "artists"
    1 -> "tracks"
    else -> "albums"
}

private fun daysOf(period: Int) = when (period) {
    0 -> 1
    1 -> 7
    else -> 30
}

private fun deltaOf(d: RecapData): Int? =
    if (d.prevCount > 0) ((d.count - d.prevCount).toDouble() / d.prevCount * 100).toInt() else null

private fun deltaText(delta: Int) = "${if (delta >= 0) "+" else ""}$delta%"

/** Opens the recap story. 0 = day, 1 = week, 2 = month. */
fun openRecapStory(nav: NavController, period: Int) {
    nav.push("recap_story") { RecapStoryPage(period, it) }
}

/** Story style recap: day, week and month with big numbers, a podium, a top list and a small chart. */
@Composable
fun RecapStoryPage(initialPeriod: Int, nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val me by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val service = remember(me, apiKey, secret, sessionKey) { LastFmService(apiKey, me, secret, sessionKey) }

    var period by remember { mutableStateOf(initialPeriod.coerceIn(0, 2)) }
    var category by remember { mutableStateOf(0) }
    var sharing by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    val states = remember { mutableStateListOf(PeriodState(null, true, false), PeriodState(null, true, false), PeriodState(null, true, false)) }

    LaunchedEffect(period, service, reload) {
        val cur = states[period]
        if (cur.data != null && reload == 0) return@LaunchedEffect
        states[period] = PeriodState(cur.data, true, false)
        try {
            val d = RecapLoader.load(service, RecapKind.fromIndex(period), force = reload > 0)
            states[period] = PeriodState(d, false, false)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            states[period] = PeriodState(null, false, true)
        }
    }

    val labels = listOf(L.recapDay, L.recapWeek, L.recapMonth)
    val st = states[period]
    val d = st.data
    val cat = if (period == 0 && category == 2) 1 else category

    Box(Modifier.fillMaxSize().background(scheme.surface)) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to scheme.primaryContainer.copy(alpha = 0.55f), 0.32f to scheme.surface, 1f to scheme.surface),
            ),
        )
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            // Close and share, then the period as an M3 Expressive button group (the selected one grows)
            // Close and share glued together on the left (Material 3 Expressive group), 16 dp from the edge
            com.sanobld.laststats.ui.components.M3PressRow(
                Modifier.padding(start = 16.dp, top = 8.dp), fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp,
            ) {
                com.sanobld.laststats.ui.components.M3TonalButton(
                    onClick = { nav.pop() }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                    radius = com.sanobld.laststats.ui.components.M3Corners(24.dp, 8.dp, 8.dp, 24.dp),
                    padding = PaddingValues(0.dp), color = scheme.secondaryContainer,
                ) { Icon(Icons.Rounded.Close, null, tint = scheme.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(24.dp)) }
                com.sanobld.laststats.ui.components.M3TonalButton(
                    onClick = { if (d != null && d.count > 0 && !sharing) sharing = true }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                    radius = com.sanobld.laststats.ui.components.M3Corners(8.dp, 24.dp, 24.dp, 8.dp),
                    padding = PaddingValues(0.dp), color = scheme.secondaryContainer,
                ) {
                    if (sharing) M3Spinner(Modifier.align(Alignment.Center).size(20.dp), color = scheme.onSecondaryContainer)
                    else Icon(Icons.Rounded.IosShare, L.commonShare, tint = scheme.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(23.dp))
                }
            }
            com.sanobld.laststats.ui.components.M3TabSwitch(
                labels = labels,
                selectedIndex = period,
                onSelect = { period = it },
                icons = listOf(Icons.Rounded.Today, Icons.Rounded.DateRange, Icons.Rounded.CalendarMonth),
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    st.loading && d == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { M3Loader() }
                    d == null -> Column(
                        Modifier.fillMaxSize().padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(L.commonNoResults, color = scheme.onSurfaceVariant, textAlign = TextAlign.Center)
                        TextButton(onClick = { reload++ }) { Text(L.commonRetry) }
                    }
                    // Only a new period rebuilds the page: switching artists / songs / albums keeps the scroll
                    else -> AnimatedContent(
                        targetState = period,
                        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(160)) },
                        label = "recapBody",
                    ) { p ->
                        val shown = states[p].data ?: d
                        StoryBody(shown, p, if (p == 0 && category == 2) 1 else category, { category = it }, service)
                    }
                }
            }
        }
    }
    if (sharing && d != null) {
        ShareRecap(d, labels[period], me, period) { sharing = false }
    }
}

@Composable
private fun NavButton(icon: androidx.compose.ui.graphics.vector.ImageVector, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    M3TonalButton(
        onClick = if (enabled) onClick else null,
        width = 72.dp,
        height = 52.dp,
        padding = androidx.compose.foundation.layout.PaddingValues(0.dp),
        color = scheme.secondaryContainer,
        radius = M3Corners.all(26.dp),
    ) {
        Icon(icon, null, tint = scheme.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(28.dp))
    }
}

/** Slides up and fades in. [delayMs] staggers a group of items. */
@Composable
private fun FadeInUp(delayMs: Int = 0, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val capture = com.sanobld.laststats.ui.theme.LocalCapture.current
    val p = remember { Animatable(if (capture) 1f else 0f) }
    LaunchedEffect(Unit) { if (!capture) p.animateTo(1f, tween(380, delayMillis = delayMs)) }
    Box(modifier.graphicsLayer { alpha = p.value; translationY = (1f - p.value) * 18f }) { content() }
}

@Composable
private fun StoryBody(d: RecapData, period: Int, category: Int, onCategory: (Int) -> Unit, service: LastFmService) {
    val scheme = MaterialTheme.colorScheme
    if (d.count == 0) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(L.recapNoData, color = scheme.onSurfaceVariant, fontSize = 15.sp)
        }
        return
    }
    val kind = RecapKind.fromIndex(period)
    // Details read from the history on the device (nothing when it is not there yet)
    val moments by produceState<RecapMoments?>(null, period, d.count) {
        value = try {
            RecapDetails.moments(kind)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    // The genres need the artists' tags: loaded after the rest, the card waits with a placeholder
    val stream by produceState<Pair<Boolean, RecapTagStream?>>(false to null, period, d.count, service) {
        value = true to try {
            RecapDetails.tags(kind, service)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
    val mo = moments

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FadeInUp { HeroCard(d) }
        FadeInUp(60) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecapTile(Icons.Rounded.Mic, L.recapArtists, fmtCompact(d.uniqueArtists), Modifier.weight(1f))
                    RecapTile(Icons.Rounded.MusicNote, L.recapTracks, fmtCompact(d.uniqueTracks), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecapTile(Icons.Rounded.Headphones, L.recapAvgDay, oneDecimal(d.count.toDouble() / daysOf(period)), Modifier.weight(1f))
                    if (period == 0) {
                        RecapTile(Icons.Rounded.Schedule, tx("rc_peak_hour"), mo?.let { "${it.peakHour}h" } ?: "–", Modifier.weight(1f))
                    } else {
                        RecapTile(Icons.Rounded.EventAvailable, tx("rc_active_days"), mo?.let { "${it.activeDays}/${it.spanDays}" } ?: "–", Modifier.weight(1f))
                    }
                }
            }
        }
        if (d.bars.isNotEmpty()) FadeInUp(120) { ActivityCard(d, mo, period) }
        val (tagsLoaded, tags) = stream
        when {
            !tagsLoaded -> FadeInUp(160) { TagsPlaceholder() }
            tags != null -> FadeInUp { TagStreamCard(tags) }
        }
        FadeInUp(180) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp)).background(scheme.surfaceContainerLow)
                    .then(com.sanobld.laststats.ui.components.oledEdge(scheme.surfaceContainerHigh, RoundedCornerShape(32.dp)))
                    .padding(horizontal = 12.dp, vertical = 16.dp),
            ) {
                CardTitle(Icons.Rounded.EmojiEvents, tx("rc_ranking"), Modifier.padding(horizontal = 4.dp))
                Spacer(Modifier.height(12.dp))
                com.sanobld.laststats.ui.components.M3TabSwitch(
                    labels = if (period != 0) listOf(L.recapArtists, L.recapTracks, L.recapTopAlbum) else listOf(L.recapArtists, L.recapTracks),
                    selectedIndex = category,
                    onSelect = onCategory,
                    icons = listOf(Icons.Rounded.Mic, Icons.Rounded.MusicNote, Icons.Rounded.Album),
                    padding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                )
                Spacer(Modifier.height(18.dp))
                AnimatedContent(
                    targetState = category,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },
                    label = "recapRanking",
                ) { c ->
                // Each side of the fade shows its own list
                val items = when (c) {
                    0 -> d.topArtists
                    1 -> d.topTracks
                    else -> d.topAlbums
                }
                val type = typeOf(c)
                val podium = items.take(3)
                val rest = if (items.size > 3) items.drop(3) else emptyList()
                Column {
                if (podium.isEmpty()) {
                    Box(Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                        Text(L.recapNoData, color = scheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                } else {
                    Podium(podium, type)
                }
                if (rest.isNotEmpty()) {
                    Spacer(Modifier.height(18.dp))
                    Text(tx("rc_rest"), Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = scheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    val max = items.first().count.coerceAtLeast(1)
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        rest.forEachIndexed { i, e -> FadeInUp(i * 50) { TopRow(i + 4, e, type, max) } }
                    }
                }
                }
                }
            }
        }
        val top = mo?.topArtist
        if (mo != null && top != null && mo.topShare >= 0.05) {
            FadeInUp(220) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(scheme.tertiaryContainer).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Star, null, Modifier.size(20.dp), tint = scheme.onTertiaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        tx("rc_top_share", mapOf("a" to top, "p" to "${(mo.topShare * 100).toInt()}")),
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = scheme.onTertiaryContainer,
                    )
                }
            }
        }
    }
}

private fun oneDecimal(v: Double): String {
    val r = (v * 10).toInt()
    return "${r / 10}.${r % 10}"
}

/** The big number of the period, its dates and how it compares with the period before. */
@Composable
private fun HeroCard(d: RecapData) {
    val scheme = MaterialTheme.colorScheme
    val delta = deltaOf(d)
    val range = dateRange(d)
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(32.dp))
            .background(Brush.linearGradient(listOf(scheme.primaryContainer, scheme.tertiaryContainer)))
            .padding(20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                if (range.isNotEmpty()) {
                    Text(range, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = scheme.onPrimaryContainer.copy(alpha = 0.75f))
                }
                val shown by androidx.compose.animation.core.animateIntAsState(d.count, tween(900, easing = com.sanobld.laststats.ui.theme.M3Motion.EmphasizedDecelerate), label = "count")
                Text(fmtCompact(shown), color = scheme.onPrimaryContainer, fontSize = 60.sp, fontWeight = FontWeight.Black, lineHeight = 62.sp, maxLines = 1)
                Text(L.recapScrobbles, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = scheme.onPrimaryContainer.copy(alpha = 0.8f))
            }
            val cookie = remember { com.sanobld.laststats.ui.theme.MaterialShapes.Cookie9.toShape() }
            val spin = com.sanobld.laststats.ui.theme.rememberLoop(24000)
            Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxSize().graphicsLayer { rotationZ = spin.value * 360f }.clip(cookie).background(scheme.primary))
                Icon(Icons.Rounded.Headphones, null, tint = scheme.onPrimary, modifier = Modifier.size(30.dp))
            }
        }
        if (delta != null) {
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(scheme.surface.copy(alpha = 0.6f)).padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (delta >= 0) Icons.Rounded.TrendingUp else Icons.Rounded.TrendingDown, null, Modifier.size(16.dp),
                        tint = if (delta >= 0) scheme.primary else scheme.error,
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(deltaText(delta), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface)
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    tx("rc_vs_prev", mapOf("n" to fmtCompact(d.prevCount))),
                    style = MaterialTheme.typography.bodySmall, color = scheme.onPrimaryContainer.copy(alpha = 0.8f), maxLines = 2,
                )
            }
        }
    }
}

/** One figure of the period: an icon in a circle, the value, and what it is. */
@Composable
private fun RecapTile(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainerHigh)
            .then(com.sanobld.laststats.ui.components.oledEdge(scheme.surfaceContainerHighest, RoundedCornerShape(24.dp)))
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(scheme.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(19.dp), tint = scheme.onSecondaryContainer)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun CardTitle(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(scheme.primaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(20.dp), tint = scheme.onPrimaryContainer)
        }
        Spacer(Modifier.width(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface)
    }
}

/** The bars of the period, then its busiest moment and its peak hour. */
@Composable
private fun ActivityCard(d: RecapData, moments: RecapMoments?, period: Int) {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().chartCard(scheme, scheme.tertiaryContainer).padding(16.dp)) {
        CardTitle(Icons.Rounded.BarChart, tx("rc_activity"))
        Spacer(Modifier.height(16.dp))
        BarChart(d)
        if (moments != null) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniStat(
                    if (period == 0) tx("rc_peak_block") else tx("rc_peak_day"), moments.peakLabel,
                    "${fmtCompact(moments.peakCount)} ${L.commonPlays}", Modifier.weight(1f),
                )
                MiniStat(tx("rc_peak_hour"), "${moments.peakHour}h – ${(moments.peakHour + 1) % 24}h", null, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun MiniStat(label: String, value: String, sub: String?, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier.clip(RoundedCornerShape(20.dp)).background(scheme.surface.copy(alpha = 0.6f)).padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold, color = scheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (sub != null) Text(sub, style = MaterialTheme.typography.labelSmall, color = scheme.primary, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Where the genres card will be, while the artists' tags arrive. */
@Composable
private fun TagsPlaceholder() {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().chartCard(scheme, scheme.secondaryContainer).padding(16.dp)) {
        CardTitle(Icons.Rounded.Sell, tx("rc_tags"))
        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) { M3Spinner(Modifier.size(28.dp)) }
    }
}

@Composable
private fun BarChart(d: RecapData) {
    val scheme = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().height(120.dp), verticalAlignment = Alignment.Bottom) {
        for (i in d.bars.indices) {
            val v = d.bars[i].toFloat()
            var grown by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { grown = true }
            val h by animateDpAsState(
                if (grown) (8f + v * 86f).dp else 8.dp,
                androidx.compose.animation.core.spring(dampingRatio = 0.6f, stiffness = 260f), label = "bar",
            )
            val best = v >= 0.999f
            Column(Modifier.weight(1f).padding(horizontal = 3.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Box(
                    Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(50))
                        .background(
                            if (best) Brush.verticalGradient(listOf(scheme.tertiary, scheme.tertiary.copy(alpha = 0.7f)))
                            else Brush.verticalGradient(listOf(scheme.primary.copy(alpha = 0.4f + v * 0.6f), scheme.primary.copy(alpha = 0.2f + v * 0.3f))),
                        ),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    d.barLabels.getOrElse(i) { "" }, color = if (best) scheme.tertiary else scheme.onSurfaceVariant, fontSize = 10.sp,
                    fontWeight = if (best) FontWeight.Black else FontWeight.Medium, maxLines = 1,
                )
            }
        }
    }
}

/** Cover of one entry. The best picture is looked up while the Last.fm one is shown. */
@Composable
private fun ItemImg(e: RankedEntry, type: String, size: Dp, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val url by produceState(e.image, e.name, e.artist, type) {
        val raw = e.image.ifEmpty { null }
        value = try {
            when (type) {
                "artists" -> ImageService.resolveArtist(e.name, raw)
                "albums" -> ImageService.resolveAlbum(e.name, e.artist, raw)
                else -> ImageService.resolveTrack(e.name, e.artist, raw)
            }.ifEmpty { e.image }
        } catch (c: CancellationException) {
            throw c
        } catch (_: Exception) {
            e.image
        }
    }
    FillImage(url, (size.value * 3).toInt().coerceAtLeast(96), modifier.size(size)) {
        Box(Modifier.size(size).background(scheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Icon(
                when (type) {
                    "artists" -> Icons.Rounded.Person
                    "albums" -> Icons.Rounded.Album
                    else -> Icons.Rounded.MusicNote
                },
                null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

private fun open(type: String, e: RankedEntry) = DetailLauncher.open(type, e.name, if (type == "artists") "" else e.artist)

/** Rank 1 in the middle and tallest, 2 on the left, 3 on the right. Under three items it is a plain list. */
@Composable
private fun Podium(items: List<RankedEntry>, type: String) {
    val scheme = MaterialTheme.colorScheme
    if (items.size < 3) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEachIndexed { i, e -> FadeInUp(i * 80) { PodiumRow(e, type) } }
        }
        return
    }
    val order = listOf(1, 0, 2)
    val heights = listOf(96.dp, 128.dp, 78.dp)
    val avatars = listOf(56.dp, 68.dp, 48.dp)
    // slot order is #2, #1, #3
    val ladder = com.sanobld.laststats.ui.theme.podiumColors(scheme)
    val colors = listOf(ladder[1].first, ladder[0].first, ladder[2].first)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        for (slot in 0 until 3) {
            val rank = order[slot]
            val e = items[rank]
            val sub = if (type == "artists") "" else e.artist
            FadeInUp(slot * 90, Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { open(type, e) }.padding(horizontal = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        M3ShapedBox(shapeIndex = if (slot == 0) 0 else if (slot == 1) 2 else 7, size = avatars[slot]) {
                            ItemImg(e, type, avatars[slot])
                        }
                        Box(
                            Modifier.align(Alignment.BottomEnd).offset(x = 2.dp, y = 2.dp).size(22.dp)
                                .clip(CircleShape).background(scheme.primary).border(2.dp, scheme.surface, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) { com.sanobld.laststats.ui.components.BadgeNumber("${rank + 1}", scheme.onPrimary) }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(e.name, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    if (sub.isNotEmpty()) Text(sub, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurfaceVariant, fontSize = 10.sp)
                    Text("${fmtCompact(e.count)} ${L.commonPlays}", color = scheme.onSurfaceVariant, fontSize = 10.sp)
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier.fillMaxWidth().height(heights[slot])
                            .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp)).background(colors[slot]),
                    )
                }
            }
        }
    }
}

@Composable
private fun PodiumRow(e: RankedEntry, type: String) {
    val scheme = MaterialTheme.colorScheme
    val sub = if (type == "artists") "" else e.artist
    Row(
        Modifier.fillMaxWidth().m3Clickable(onClick = { open(type, e) }).clip(RoundedCornerShape(24.dp)).background(scheme.surfaceContainerHigh).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        M3ShapedBox(seed = e.name, size = 44.dp) { ItemImg(e, type, 44.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (sub.isNotEmpty()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurfaceVariant, fontSize = 11.sp)
        }
        Text("${fmtCompact(e.count)} ${L.commonPlays}", color = scheme.onSurfaceVariant, fontSize = 12.sp)
    }
}

/** Ranks 4 to 10: rank, cover, name, a bar against the number one, and the plays. */
@Composable
private fun TopRow(rank: Int, e: RankedEntry, type: String, max: Int) {
    val scheme = MaterialTheme.colorScheme
    val sub = if (type == "artists") "" else e.artist
    val frac = (e.count.toFloat() / max).coerceIn(0.04f, 1f)
    val grow by androidx.compose.animation.core.animateFloatAsState(frac, tween(700), label = "rankBar")
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).m3Clickable(onClick = { open(type, e) }).padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$rank", Modifier.width(28.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Black, color = scheme.onSurfaceVariant)
        M3ShapedBox(seed = e.name, size = 46.dp) { ItemImg(e, type, 46.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(e.name, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurface, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            if (sub.isNotEmpty()) Text(sub, maxLines = 1, overflow = TextOverflow.Ellipsis, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Spacer(Modifier.height(5.dp))
            Box(Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)).background(scheme.surfaceContainerHighest)) {
                Box(Modifier.fillMaxWidth(grow).height(5.dp).clip(RoundedCornerShape(3.dp)).background(scheme.primary))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(fmtCompact(e.count), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = scheme.primary)
    }
}

// ── Share ────────────────────────────────────────────────────────────────────

/** Draws the clean share card once (1080 x 1920), then sends it as a PNG. */
@Composable
private fun ShareRecap(d: RecapData, periodLabel: String, username: String, period: Int, onDone: () -> Unit) {
    com.sanobld.laststats.ui.components.ShareCaptureDialog("laststats_recap_${username}_$period.png", onDone) {
        ShareCard(d, periodLabel, username, period)
    }
}

private fun shortDate(ms: Long): String {
    val dt = Instant.fromEpochMilliseconds(ms).toLocalDateTime(TimeZone.currentSystemDefault()).date
    return L.dayMonth(dt)
}

private fun dateRange(d: RecapData): String {
    val s = d.periodStart ?: return ""
    val e = d.periodEnd ?: return ""
    val a = shortDate(s)
    val b = shortDate(e)
    return if (a == b) b else "$a – $b"
}

/** Story card for sharing (9:16, same look as the year recap cards): the numbers, the days, and the tops. */
@Composable
private fun ShareCard(d: RecapData, periodLabel: String, username: String, period: Int) {
    val scheme = MaterialTheme.colorScheme
    val delta = deltaOf(d)
    val range = dateRange(d)
    val top = d.topArtists.firstOrNull()
    com.sanobld.laststats.ui.components.ShareCardFrame(title = periodLabel, kicker = username, footer = range) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (top != null) {
                M3ShapedBox(seed = top.name, size = 132.dp) { ItemImg(top, "artists", 132.dp) }
                Spacer(Modifier.height(10.dp))
            }
            Text("${d.count}", color = scheme.primary, fontSize = 56.sp, fontWeight = FontWeight.Black, lineHeight = 58.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(L.recapScrobbles, color = com.sanobld.laststats.ui.components.shareSoft(scheme), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (delta != null) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        deltaText(delta), color = scheme.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(scheme.primary).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
            }
            if (d.bars.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.Bottom) {
                    for (v in d.bars) {
                        Box(
                            Modifier.weight(1f).padding(horizontal = 2.dp).height((4f + v.toFloat() * 38f).dp)
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                                .background(scheme.primary.copy(alpha = 0.35f + v.toFloat() * 0.55f)),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                com.sanobld.laststats.ui.components.ShareStat(L.recapArtists, "${d.uniqueArtists}", Modifier.weight(1f))
                com.sanobld.laststats.ui.components.ShareStat(L.recapTracks, "${d.uniqueTracks}", Modifier.weight(1f))
                com.sanobld.laststats.ui.components.ShareStat(L.recapAvgDay, oneDecimal(d.count.toDouble() / daysOf(period)), Modifier.weight(1f))
            }
            if (d.topArtists.isNotEmpty() || d.topTracks.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (d.topArtists.isNotEmpty()) {
                        com.sanobld.laststats.ui.components.ShareTopTile(L.recapArtists, d.topArtists.take(3).map { it.name }, Modifier.weight(1f))
                    }
                    if (d.topTracks.isNotEmpty()) {
                        com.sanobld.laststats.ui.components.ShareTopTile(L.recapTracks, d.topTracks.take(3).map { it.name }, Modifier.weight(1f))
                    }
                }
            }
            d.topAlbums.firstOrNull()?.let { al ->
                Spacer(Modifier.height(5.dp))
                com.sanobld.laststats.ui.components.ShareRow(
                    0, al.name, L.recapTopAlbum, "${fmtCompact(al.count)} ${L.commonPlays}",
                    picture = { M3ShapedBox(seed = al.name, size = 38.dp) { ItemImg(al, "albums", 38.dp) } },
                )
            }
        }
    }
}
