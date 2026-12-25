package com.sanobld.laststats.ui.screens.compare

import com.sanobld.laststats.data.repository.ScrobblesRepository
import androidx.compose.material.icons.rounded.Mic
import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Sell
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.ui.components.M3LoadingIndicator
import com.sanobld.laststats.ui.theme.AppTooltip
import com.sanobld.laststats.ui.theme.LocalCapture
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.local.collectAsState
import com.sanobld.laststats.data.model.SharedMatch
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.TasteCompareLoader
import com.sanobld.laststats.domain.TasteCompareResult
import com.sanobld.laststats.domain.TasteCompat
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3EmptyState
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3ShapedBox
import com.sanobld.laststats.ui.components.M3TabSwitch
import com.sanobld.laststats.ui.components.PageScaffold
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.navigation.TasteCompareLauncher
import com.sanobld.laststats.ui.screens.detail.ItemTile
import com.sanobld.laststats.ui.screens.detail.SectionHeader
import kotlinx.coroutines.CancellationException

/** Sets the opener of [TasteCompareLauncher]. */
@Composable
fun InstallTasteCompareOpener(nav: NavController) {
    DisposableEffect(nav) {
        TasteCompareLauncher.opener = { user -> nav.push("compare:$user") { TasteComparePage(user, it) } }
        onDispose { TasteCompareLauncher.opener = null }
    }
}

/** Compatibility between the signed-in person and [target]: score, what brings them together and what they share. */
@Composable
fun TasteComparePage(target: String, nav: NavController) {
    val settings = AppContainer.instance.settings
    val me by settings.collectAsState(Prefs.username)
    val apiKey by settings.collectAsState(Prefs.apiKey)
    val secret by settings.collectAsState(Prefs.secretKey)
    val sessionKey by settings.collectAsState(Prefs.sessionKey)
    val service = remember(me, apiKey, secret, sessionKey) { LastFmService(apiKey, me, secret, sessionKey) }
    var result by remember(target) { mutableStateOf<TasteCompareResult?>(null) }
    var failed by remember(target) { mutableStateOf(false) }
    var attempt by remember(target) { mutableIntStateOf(0) }
    var sharing by remember { mutableStateOf(false) }
    val appScope = AppContainer.instance.appScope
    val haptic = rememberHaptics()

    LaunchedEffect(target, service, attempt) {
        result = null
        failed = false
        try {
            // Reading the years and counting is heavy with a long history: never on the main thread
            val history = withContext(Dispatchers.Default) {
                ScrobblesRepository.localYears().associateWith { ScrobblesRepository.recordsWithImports(it) }
            }
            val r = TasteCompareLoader.load(service, target, AppContainer.instance.friendsLibrary, history, appScope)
            result = r
            if (r.countsAsComparison) settings.put(Prefs.comparisonsCount, settings.get(Prefs.comparisonsCount) + 1)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
            haptic(M3Haptic.Heavy)
        }
    }

    PageScaffold(
        title = tx("ui_music_compatibility"),
        onBack = { nav.pop() },
        actionCount = if (result != null && result?.isSelf == false) 1 else 0,
        actions = {
            val r = result
            if (r != null && !r.isSelf) {
                AppTooltip(tx("cmp_share")) {
                    com.sanobld.laststats.ui.components.M3BarAction(Icons.Rounded.Share, tx("cmp_share"), onClick = { sharing = true })
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            val r = result
            androidx.compose.animation.AnimatedContent(
                targetState = when {
                    failed -> 1
                    r == null -> 0
                    else -> 2
                },
                transitionSpec = {
                    (fadeIn(tween(320)) + scaleIn(tween(380), initialScale = 0.96f)) togetherWith fadeOut(tween(180))
                },
                label = "cmpState",
            ) { state ->
                when (state) {
                    1 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        M3EmptyState(Icons.Rounded.ErrorOutline, tx("ui_could_not_work_out_the"))
                        M3LabelButton(tx("ui_compare_music_taste"), onClick = { haptic(M3Haptic.Light); attempt++ })
                    }
                    0 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        M3LoadingIndicator(size = 64.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            tx("cmp_loading"), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 32.dp),
                        )
                    }
                    else -> result?.let { ResultBody(it, target) }
                }
            }
        }
    }
    val r = result
    if (sharing && r != null) CompareShare(r) { sharing = false }
}

private fun nameOf(r: TasteCompareResult, mine: Boolean, fallback: String) =
    (if (mine) r.myName else r.theirName).ifEmpty { fallback }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultBody(r: TasteCompareResult, target: String) {
    val s = MaterialTheme.colorScheme
    val a = r.analysis
    val haptic = rememberHaptics()
    val meUser = AppContainer.instance.settings.get(Prefs.username)
    val myName = nameOf(r, true, meUser)
    val theirName = nameOf(r, false, target)
    var tab by remember { mutableIntStateOf(0) }

    val tabs = remember(a) {
        buildList {
            if (a.sharedArtists.isNotEmpty()) add(Triple(tx("ui_shared_artists"), Icons.Rounded.Mic, a.sharedArtists))
            if (a.sharedTracks.isNotEmpty()) add(Triple(tx("ui_shared_tracks"), Icons.Rounded.MusicNote, a.sharedTracks))
            if (a.sharedAlbums.isNotEmpty()) add(Triple(tx("ui_shared_albums"), Icons.Rounded.Album, a.sharedAlbums))
        }
    }
    val shown = tab.coerceAtMost((tabs.size - 1).coerceAtLeast(0))

    // A lazy list: a big library gives hundreds of shared items, drawn only when they come on screen
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 40.dp)) {
        item(key = "hero") { ScoreHero(r, myName, theirName) }
        if (!r.isSelf && a.breakdown.isNotEmpty()) {
            item(key = "breakdown") {
                SectionHeader(tx("cmp_breakdown"), Modifier.fillMaxWidth())
                Column(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(28.dp))
                        .background(s.surfaceContainerHigh).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    for ((key, label, icon) in breakdownRows()) {
                        val v = a.breakdown[key] ?: continue
                        BreakdownBar(label, icon, v)
                    }
                }
            }
        }
        if (a.sharedGenres.isNotEmpty()) {
            item(key = "genres") {
                SectionHeader(tx("ui_your_musical_genres"), Modifier.fillMaxWidth())
                FlowRow(
                    Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (g in a.sharedGenres) M3Chip(label = g, selected = false, onSelected = null, compact = true)
                }
            }
        }
        val top = a.topMatch
        if (top != null && !r.isSelf) {
            item(key = "top") {
                SectionHeader(tx("ui_shared_top_artist"), Modifier.fillMaxWidth())
                TopMatchCard(top, me = myName, them = theirName)
            }
        }
        if (tabs.isEmpty()) {
            if (!r.isSelf) item(key = "none") { M3EmptyState(Icons.Rounded.ErrorOutline, tx("ui_no_shared_artists_foun")) }
        } else {
            item(key = "tabs") {
                Spacer(Modifier.height(14.dp))
                if (tabs.size > 1) {
                    M3TabSwitch(tabs.map { it.first }, shown, { if (it != tab) haptic(M3Haptic.Selection); tab = it }, icons = tabs.map { it.second })
                } else {
                    SectionHeader(tabs[0].first, Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))
            }
            val list = tabs[shown].third
            items(list.size, key = { "m$shown-$it" }) { i ->
                Box(Modifier.padding(horizontal = 16.dp).animateItem()) {
                    MatchRow(i, list[i], showBoth = !r.isSelf, them = theirName)
                }
            }
        }
    }
}

private fun breakdownRows() = listOf(
    Triple("artists", tx("cmp_by_artists"), Icons.Rounded.Mic),
    Triple("genres", tx("cmp_by_genres"), Icons.Rounded.Sell),
    Triple("tracks", tx("cmp_by_tracks"), Icons.Rounded.MusicNote),
    Triple("albums", tx("cmp_by_albums"), Icons.Rounded.Album),
)

/** Both people, the score ring and its verdict, on a card in the theme colour. */
@Composable
private fun ScoreHero(r: TasteCompareResult, myName: String, theirName: String) {
    val s = MaterialTheme.colorScheme
    val a = r.analysis
    Column(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(36.dp)).background(s.primaryContainer)
            .padding(vertical = 22.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (r.isSelf) {
            Person(r.myAvatar, myName, s.onPrimaryContainer)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Person(r.myAvatar, myName, s.onPrimaryContainer)
                Box(
                    Modifier.padding(horizontal = 10.dp).size(34.dp).clip(CircleShape).background(s.primary),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Favorite, null, tint = s.onPrimary, modifier = Modifier.size(18.dp)) }
                Person(r.theirAvatar, theirName, s.onPrimaryContainer)
            }
        }
        Spacer(Modifier.height(18.dp))
        ScoreRing(a.score, track = s.onPrimaryContainer.copy(alpha = 0.12f), fill = s.primary, text = s.onPrimaryContainer)
        Spacer(Modifier.height(12.dp))
        Text(
            if (r.isSelf) tx("ui_this_is_your_own_profi") else tx(TasteCompat.tierKey(a.score)),
            fontWeight = FontWeight.Black, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
            color = s.onPrimaryContainer,
        )
        if (a.dataLabel.isNotEmpty() && !r.isSelf) {
            Text(
                a.dataLabel, color = s.onPrimaryContainer.copy(alpha = 0.7f), fontSize = 12.sp, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (!r.isSelf) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CountPill(Icons.Rounded.Mic, a.totalSharedArtists.coerceAtLeast(a.sharedArtists.size))
                CountPill(Icons.Rounded.MusicNote, a.totalSharedTracks.coerceAtLeast(a.sharedTracks.size))
                CountPill(Icons.Rounded.Album, a.totalSharedAlbums.coerceAtLeast(a.sharedAlbums.size))
            }
        }
    }
}

@Composable
private fun CountPill(icon: androidx.compose.ui.graphics.vector.ImageVector, n: Int) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.clip(CircleShape).background(s.onPrimaryContainer.copy(alpha = 0.1f)).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = s.onPrimaryContainer, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(fmtCompact(n), fontWeight = FontWeight.ExtraBold, color = s.onPrimaryContainer, fontSize = 13.sp)
    }
}

@Composable
private fun Person(avatar: String, name: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        M3ShapedBox(Modifier.size(84.dp), seed = name) { M3NetImage(avatar, 84.dp, seed = name) }
        Spacer(Modifier.height(6.dp))
        Text(name, fontWeight = FontWeight.Bold, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(104.dp), textAlign = TextAlign.Center)
    }
}

/** The score fills its ring and counts up; a light tick every 10 % and a firmer one at the end. */
@Composable
internal fun ScoreRing(score: Double, track: androidx.compose.ui.graphics.Color, fill: androidx.compose.ui.graphics.Color, text: androidx.compose.ui.graphics.Color, size: androidx.compose.ui.unit.Dp = 156.dp, animate: Boolean = true) {
    val target = score.toFloat().coerceIn(0f, 1f)
    val still = LocalReducedMotion.current || LocalCapture.current || !animate
    val progress = remember { Animatable(if (still) target else 0f) }
    val haptic = rememberHaptics()
    LaunchedEffect(target, still) {
        if (still) { progress.snapTo(target); return@LaunchedEffect }
        var step = 0
        progress.animateTo(target, tween(1200, easing = FastOutSlowInEasing)) {
            val now = (value * 10).toInt()
            if (now > step) { step = now; haptic(M3Haptic.Selection) }
        }
        haptic(if (target >= 0.8f) M3Haptic.Heavy else M3Haptic.Medium)
    }
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.toPx() * 0.09f
            val inset = stroke / 2
            val sz = Size(this.size.width - stroke, this.size.height - stroke)
            drawArc(track, -90f, 360f, false, Offset(inset, inset), sz, style = Stroke(stroke, cap = StrokeCap.Round))
            drawArc(fill, -90f, 360f * progress.value, false, Offset(inset, inset), sz, style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text("${(progress.value * 100).toInt()}%", fontWeight = FontWeight.Black, fontSize = (size.value * 0.23f).sp, color = text)
    }
}

@Composable
private fun BreakdownBar(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, value: Double) {
    val s = MaterialTheme.colorScheme
    val target = value.toFloat().coerceIn(0f, 1f)
    val still = LocalReducedMotion.current || LocalCapture.current
    val v = remember { Animatable(if (still) target else 0f) }
    LaunchedEffect(target) { if (!still) v.animateTo(target, tween(900, delayMillis = 200, easing = FastOutSlowInEasing)) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(s.secondaryContainer), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = s.onSecondaryContainer, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(Modifier.fillMaxWidth()) {
                Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = s.onSurface)
                Text("${(v.value * 100).toInt()}%", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, color = s.primary)
            }
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(10.dp).clip(CircleShape).background(s.primary.copy(alpha = 0.14f))) {
                Box(Modifier.fillMaxWidth(v.value.coerceAtLeast(0.02f)).height(10.dp).clip(CircleShape).background(s.primary))
            }
        }
    }
}

/** Share picture of the comparison, in the style of the other share cards. */
@Composable
private fun CompareShare(r: TasteCompareResult, onDone: () -> Unit) {
    val a = r.analysis
    val myName = nameOf(r, true, "")
    val theirName = nameOf(r, false, "")
    val top = a.topMatch
    com.sanobld.laststats.ui.components.ShareCaptureDialog("laststats_compat.png", onDone) {
        val s = MaterialTheme.colorScheme
        com.sanobld.laststats.ui.components.ShareCardFrame(
            title = tx("ui_music_compatibility"),
            kicker = "$myName × $theirName",
            footer = "",
            cover = top?.imageUrl.orEmpty(),
            fillContent = true,
        ) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                // Both people and the score: the block grows with the room left
                Column(
                    Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(30.dp)).background(s.primaryContainer).padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Person(r.myAvatar, myName, s.onPrimaryContainer)
                        Box(
                            Modifier.padding(horizontal = 8.dp).size(30.dp).clip(CircleShape).background(s.primary),
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Favorite, null, tint = s.onPrimary, modifier = Modifier.size(16.dp)) }
                        Person(r.theirAvatar, theirName, s.onPrimaryContainer)
                    }
                    ScoreRing(a.score, s.onPrimaryContainer.copy(alpha = 0.12f), s.primary, s.onPrimaryContainer, size = 132.dp, animate = false)
                    Text(
                        tx(TasteCompat.tierKey(a.score)), fontWeight = FontWeight.Black, fontSize = 20.sp,
                        color = s.onPrimaryContainer, textAlign = TextAlign.Center, maxLines = 2, lineHeight = 23.sp,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((key, label, _) in breakdownRows()) {
                        val v = a.breakdown[key] ?: continue
                        com.sanobld.laststats.ui.components.ShareStat(label, "${(v * 100).toInt()}%", Modifier.weight(1f), small = true)
                    }
                }
                if (top != null) {
                    Spacer(Modifier.height(6.dp))
                    com.sanobld.laststats.ui.components.ShareRow(
                        0, top.name, tx("ui_shared_top_artist"), "${fmtCompact(top.myPlays)} · ${fmtCompact(top.theirPlays)}",
                    ) { M3ShapedBox(Modifier.size(40.dp), seed = top.name) { M3NetImage(top.imageUrl, 40.dp, seed = top.name) } }
                }
                val artists = a.sharedArtists.filter { it.name != top?.name }.map { it.name }
                val tracks = a.sharedTracks.map { it.name }
                if (artists.isNotEmpty() || tracks.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (artists.isNotEmpty()) com.sanobld.laststats.ui.components.ShareTopTile(tx("ui_shared_artists"), artists.take(3), Modifier.weight(1f))
                        if (tracks.isNotEmpty()) com.sanobld.laststats.ui.components.ShareTopTile(tx("ui_shared_tracks"), tracks.take(3), Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchRow(index: Int, m: SharedMatch, showBoth: Boolean, them: String = "") {
    val trailing = if (showBoth && (m.myPlays > 0 || m.theirPlays > 0)) "${fmtCompact(m.myPlays)} · ${fmtCompact(m.theirPlays)}"
    else if (m.myPlays > 0) fmtCompact(m.myPlays) else ""
    val typeKey = when (m.type) {
        "track" -> "tracks"
        "album" -> "albums"
        else -> "artists"
    }
    var open by remember { mutableStateOf(false) }
    ItemTile(index, m.name, m.artist, trailing, m.imageUrl, null, type = typeKey, artist = m.artist) {
        // With both play counts the item first shows the side by side comparison (as in the original app).
        if (showBoth) open = true else DetailLauncher.open(typeKey, m.name, m.artist)
    }
    if (open) SharedItemSheet(m, typeKey, them) { open = false }
}

/** One shared item: both play counts as bars, a short takeaway and a way to its page. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun SharedItemSheet(m: SharedMatch, typeKey: String, them: String, onDismiss: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val settings = com.sanobld.laststats.AppContainer.instance.settings
    val me = settings.get(com.sanobld.laststats.data.local.Prefs.username)
    val maxPlays = maxOf(m.myPlays, m.theirPlays, 1)
    val insight = when {
        m.myPlays == 0 || m.theirPlays == 0 -> tx("ui_play_count_unavailable")
        m.myPlays.toDouble() / m.theirPlays > 1.3 ->
            tx("ui_you_listen_to_this_x_m", mapOf("x" to oneDecimal(m.myPlays.toDouble() / m.theirPlays), "theirUsern" to them))
        m.theirPlays.toDouble() / m.myPlays > 1.3 ->
            tx("ui_listens_to_this_x_more", mapOf("theirUsern" to them, "x" to oneDecimal(m.theirPlays.toDouble() / m.myPlays)))
        else -> tx("ui_you_both_listen_to_thi")
    }
    androidx.compose.material3.ModalBottomSheet(onDismissRequest = onDismiss, containerColor = s.surfaceContainerLow) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val pic by com.sanobld.laststats.ui.components.rememberResolvedImage(typeKey, m.name, m.artist, m.imageUrl)
            M3ShapedBox(Modifier.size(112.dp), seed = m.name) { M3NetImage(pic, 112.dp, seed = m.name) }
            Spacer(Modifier.height(14.dp))
            if (m.myPlays > 0 && m.theirPlays > 0) {
                Text(tx("ui_you_both_love"), style = MaterialTheme.typography.labelMedium, color = s.primary, fontWeight = FontWeight.Black)
                Spacer(Modifier.height(4.dp))
            }
            Text(
                m.name, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (m.artist.isNotEmpty() && typeKey != "artists") {
                Text(m.artist, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(20.dp))
            CompareBar(me, m.myPlays, maxPlays, s.primary)
            Spacer(Modifier.height(12.dp))
            CompareBar(them, m.theirPlays, maxPlays, s.tertiary)
            Spacer(Modifier.height(16.dp))
            Text(insight, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            androidx.compose.material3.Button(
                onClick = { onDismiss(); DetailLauncher.open(typeKey, m.name, m.artist) },
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text(L.commonSeeMore, style = MaterialTheme.typography.titleSmall)
            }
        }
    }
}

@Composable
private fun CompareBar(label: String, plays: Int, maxPlays: Int, color: androidx.compose.ui.graphics.Color) {
    val s = MaterialTheme.colorScheme
    val target = if (maxPlays > 0) (plays.toFloat() / maxPlays).coerceIn(0f, 1f) else 0f
    val v = remember { Animatable(0f) }
    LaunchedEffect(target) { v.animateTo(target, tween(700, easing = FastOutSlowInEasing)) }
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(tx("ui_plays", mapOf("plays" to "$plays")), style = MaterialTheme.typography.labelLarge, color = s.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).background(s.surfaceContainerHighest)) {
            Box(Modifier.fillMaxWidth(v.value.coerceAtLeast(0.02f)).height(12.dp).clip(RoundedCornerShape(6.dp)).background(color))
        }
    }
}

private fun oneDecimal(v: Double): String {
    val r = kotlin.math.round(v * 10) / 10.0
    return if (r == kotlin.math.floor(r)) "${r.toLong()}.0" else r.toString()
}

/** The favourite shared artist, big: a large picture, who listens to it how much, one tap for the comparison. */
@Composable
private fun TopMatchCard(m: SharedMatch, me: String, them: String) {
    val s = MaterialTheme.colorScheme
    val typeKey = when (m.type) { "track" -> "tracks"; "album" -> "albums"; else -> "artists" }
    val pic by com.sanobld.laststats.ui.components.rememberResolvedImage(typeKey, m.name, m.artist, m.imageUrl)
    var open by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(28.dp)
    Row(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().m3Clickable(onClick = { open = true }).clip(shape).background(s.primaryContainer).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        M3ShapedBox(Modifier.size(96.dp), seed = m.name) { M3NetImage(pic, 96.dp, seed = m.name) }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(m.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = s.onPrimaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (m.artist.isNotEmpty() && typeKey != "artists") {
                Text(m.artist, style = MaterialTheme.typography.bodyMedium, color = s.onPrimaryContainer.copy(alpha = 0.75f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaysPill(me, m.myPlays)
                PlaysPill(them, m.theirPlays)
            }
        }
    }
    if (open) SharedItemSheet(m, typeKey, them) { open = false }
}

@Composable
private fun PlaysPill(label: String, plays: Int) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.clip(RoundedCornerShape(50)).background(s.onPrimaryContainer.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = s.onPrimaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 70.dp))
        Spacer(Modifier.width(6.dp))
        Text(fmtCompact(plays), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = s.onPrimaryContainer)
    }
}
