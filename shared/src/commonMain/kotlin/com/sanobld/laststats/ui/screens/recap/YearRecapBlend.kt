package com.sanobld.laststats.ui.screens.recap

import androidx.compose.animation.AnimatedContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.rounded.Search
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.ui.theme.MaterialShapes
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** One artist both of you play: plays of each. */
internal data class YrBlendShared(val name: String, val mine: Int, val theirs: Int)

/**
 * The comparison with one friend over the whole year, from both full histories
 * (in the spirit of Spotify Blend: a taste match score, the artists you share, the song that
 * brings you together, and who listened more, month by month).
 */
internal data class YrBlend(
    val friend: String,
    val image: String,
    val match: Int,
    val myTotal: Int,
    val theirTotal: Int,
    val myTop: String,
    val theirTop: String,
    val shared: List<YrBlendShared>,
    val sharedCount: Int,
    val song: String,
    val songArtist: String,
    val myMonths: List<Int>,
    val theirMonths: List<Int>,
)

/** State of the comparison slide. Kept outside the slide, so swiping away and back keeps it. */
internal class YrBlendState {
    var friend by mutableStateOf<String?>(null)
    var progress by mutableStateOf<Float?>(null)
    var result by mutableStateOf<YrBlend?>(null)
    var failed by mutableStateOf(false)
    /** The meeting animation already played for this result (swiping back shows the result at once). */
    var introSeen by mutableStateOf(false)
    var job: Job? = null

    fun reset() {
        job?.cancel()
        job = null
        friend = null
        progress = null
        result = null
        failed = false
        introSeen = false
    }

    /** Downloads every scrobble of [name] for [year], then compares them with [mine]. */
    fun start(scope: CoroutineScope, service: LastFmService, year: Int, name: String, image: String, mine: List<Scrobble>) {
        job?.cancel()
        friend = name
        result = null
        failed = false
        introSeen = false
        progress = 0f
        job = scope.launch {
            try {
                val theirs = fetchYear(service, name, year) { progress = it }
                result = withContext(Dispatchers.Default) { compare(name, image, mine, theirs) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                progress = null
            }
        }
    }
}

/** Every scrobble of [user] in [year], pages fetched four at a time. */
private suspend fun fetchYear(service: LastFmService, user: String, year: Int, onProgress: (Float) -> Unit): List<Scrobble> {
    val (from, to) = ScrobblesRepository.yearRange(year)
    val first = service.getRecentTracks(limit = 200, page = 1, from = from, to = to, user = user)
    val out = ArrayList<Scrobble>()
    fun add(p: com.sanobld.laststats.data.remote.RecentTracksPage) {
        for (t in p.tracks) if (!t.nowPlaying && t.playedAt > 0) out.add(Scrobble(t.playedAt, t.name, t.artist, t.album))
    }
    add(first)
    val pages = first.totalPages.coerceIn(1, 500)
    onProgress(1f / pages)
    var done = 1
    for (chunk in (2..pages).chunked(4)) {
        val got = coroutineScope {
            chunk.map { p -> async { pageWithRetry(service, user, p, from, to) } }.awaitAll()
        }
        got.forEach { add(it) }
        done += chunk.size
        onProgress(done.toFloat() / pages)
    }
    return out
}

private suspend fun pageWithRetry(service: LastFmService, user: String, page: Int, from: Long, to: Long): com.sanobld.laststats.data.remote.RecentTracksPage {
    var tries = 0
    while (true) {
        try {
            return service.getRecentTracks(limit = 200, page = page, from = from, to = to, user = user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (++tries >= 3) throw e
            kotlinx.coroutines.delay(600L * tries)
        }
    }
}

private fun key(s: String) = s.trim().lowercase()

/** Taste match, shared artists, the song that brings you together and both years month by month. */
internal fun compare(friend: String, image: String, mine: List<Scrobble>, theirs: List<Scrobble>): YrBlend {
    val tz = TimeZone.currentSystemDefault()
    fun artists(l: List<Scrobble>): Pair<Map<String, Int>, Map<String, String>> {
        val c = HashMap<String, Int>()
        val names = HashMap<String, String>()
        for (s in l) {
            val k = key(s.artist)
            if (k.isEmpty()) continue
            c[k] = (c[k] ?: 0) + 1
            names.getOrPut(k) { s.artist.trim() }
        }
        return c to names
    }
    fun tracks(l: List<Scrobble>): Map<String, Int> {
        val c = HashMap<String, Int>()
        for (s in l) {
            val k = key(s.artist) + "\u0001" + key(s.track)
            if (s.track.isBlank()) continue
            c[k] = (c[k] ?: 0) + 1
        }
        return c
    }
    fun months(l: List<Scrobble>): List<Int> {
        val m = IntArray(12)
        for (s in l) m[Instant.fromEpochSeconds(s.ts).toLocalDateTime(tz).monthNumber - 1]++
        return m.toList()
    }
    val (a, an) = artists(mine)
    val (b, bn) = artists(theirs)
    // Cosine of the two artist profiles, on log plays (a few huge artists do not decide alone),
    // then stretched a little: two people who share their main artists land in the 70-95 % range.
    var dot = 0.0
    var na = 0.0
    var nb = 0.0
    for ((k, v) in a) {
        val x = ln(1.0 + v)
        na += x * x
        b[k]?.let { dot += x * ln(1.0 + it) }
    }
    for (v in b.values) {
        val y = ln(1.0 + v)
        nb += y * y
    }
    val cos = if (na > 0 && nb > 0) dot / (sqrt(na) * sqrt(nb)) else 0.0
    val match = (sqrt(cos.coerceIn(0.0, 1.0)) * 100).roundToInt().coerceIn(0, 100)

    val common = a.keys.intersect(b.keys)
    val shared = common.map { YrBlendShared(an[it] ?: bn[it] ?: it, a[it] ?: 0, b[it] ?: 0) }
        .sortedByDescending { minOf(it.mine, it.theirs) }
    val ta = tracks(mine)
    val tb = tracks(theirs)
    val bestTrack = ta.keys.intersect(tb.keys).maxByOrNull { minOf(ta[it] ?: 0, tb[it] ?: 0) }
    var song = ""
    var songArtist = ""
    if (bestTrack != null) {
        val hit = mine.firstOrNull { key(it.artist) + "\u0001" + key(it.track) == bestTrack }
        song = hit?.track.orEmpty()
        songArtist = hit?.artist.orEmpty()
    }
    return YrBlend(
        friend = friend, image = image, match = match,
        myTotal = mine.size, theirTotal = theirs.size,
        myTop = a.maxByOrNull { it.value }?.key?.let { an[it] }.orEmpty(),
        theirTop = b.maxByOrNull { it.value }?.key?.let { bn[it] }.orEmpty(),
        shared = shared.take(5), sharedCount = common.size,
        song = song, songArtist = songArtist,
        myMonths = months(mine), theirMonths = months(theirs),
    )
}

/**
 * The slide just before the summary: "Compare yourself with a friend". Pick a friend (or type a name),
 * their whole year is downloaded, then the comparison shows up.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun YrBlendSlide(
    @Suppress("UNUSED_PARAMETER") appScheme: ColorScheme,
    state: YrBlendState,
    year: Int,
    myImage: String,
    candidates: List<Pair<String, String>>,
    service: LastFmService,
    mine: () -> List<Scrobble>,
) {
    // The slide's own poster colours (not the app's): the texts keep their contrast on every poster
    val s = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val skipIntro = LocalYrInstant.current || com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    val phase = when {
        state.result != null && !state.introSeen && !skipIntro -> 3
        state.result != null -> 2
        state.friend != null && !state.failed -> 1
        else -> 0
    }
    AnimatedContent(phase, transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(160)) }, label = "blend") { ph ->
        if (ph == 0) {
            // Own full-height layout: as many friends as the screen holds, search pinned at the bottom,
            // nothing scrolls (a scroll here fought with the gesture navigation).
            BlendPicker(s, year, candidates, state.failed) { name, img ->
                state.start(scope, service, year, name, img, mine())
            }
        } else {
            YrSlide {
                when (ph) {
                    1 -> BlendLoading(s, state.friend.orEmpty(), state.progress) { state.reset() }
                    3 -> state.result?.let { BlendIntro(s, it, myImage) { state.introSeen = true } }
                    else -> state.result?.let { BlendResult(s, it, myImage, countUp = skipIntro) { state.reset() } }
                }
            }
        }
    }
}

/** Letters only, no accents, lower case: "Éloïse" finds "eloise". */
private fun blendKey(v: String): String = buildString {
    for (c in v.lowercase()) append(
        when (c) {
            'à', 'á', 'â', 'ä', 'ã', 'å' -> 'a'; 'ç' -> 'c'; 'è', 'é', 'ê', 'ë' -> 'e'
            'ì', 'í', 'î', 'ï' -> 'i'; 'ñ' -> 'n'; 'ò', 'ó', 'ô', 'ö', 'õ' -> 'o'; 'ù', 'ú', 'û', 'ü' -> 'u'
            '_', '-', '.', ' ' -> ' '
            else -> c
        },
    )
}.replace(" ", "")

/**
 * Friends as Material-shaped bubbles that gently float; tap one to compare. The search sits at the
 * bottom: typing keeps only the matching friends (the others fade and shrink away, the rest slide
 * into place) and offers the typed name as a new bubble.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BlendPicker(s: ColorScheme, year: Int, candidates: List<Pair<String, String>>, failed: Boolean, onPick: (String, String) -> Unit) {
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    var typed by remember { mutableStateOf("") }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val q = blendKey(typed.trim())
    val matches = remember(q, candidates) {
        if (q.isEmpty()) candidates
        else candidates.filter { blendKey(it.first).contains(q) }
            .sortedBy { if (blendKey(it.first).startsWith(q)) 0 else 1 }
    }
    val exact = matches.any { blendKey(it.first) == q }
    val pick: (String, String) -> Unit = { n, i ->
        haptic(com.sanobld.laststats.core.M3Haptic.Medium)
        focus.clearFocus()
        onPick(n, i)
    }
    Column(
        Modifier.fillMaxSize().imePadding().padding(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PulseBlob(72.dp, s.primaryContainer, MaterialShapes.Clover4) {
            Icon(Icons.Rounded.PeopleAlt, null, Modifier.size(32.dp), tint = s.onPrimaryContainer)
        }
        Spacer(Modifier.height(12.dp))
        YrBlurTitle(
            tx("yr_blend_h"),
            TextStyle(color = s.primary, fontSize = 26.sp, fontWeight = FontWeight.Black, lineHeight = 30.sp, textAlign = TextAlign.Center),
        )
        Spacer(Modifier.height(4.dp))
        Text(tx("yr_blend_s", mapOf("year" to "$year")), textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        androidx.compose.animation.AnimatedVisibility(failed) {
            Text(
                tx("yr_blend_fail"), Modifier.padding(top = 8.dp), textAlign = TextAlign.Center,
                color = s.error, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(14.dp))
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val cellW = 100.dp
            val cellH = 118.dp
            val cols = (maxWidth / cellW).toInt().coerceIn(2, 5)
            val rows = (maxHeight / cellH).toInt().coerceAtLeast(1)
            val newBubble = q.isNotEmpty() && !exact
            val room = (cols * rows - if (newBubble) 1 else 0).coerceAtLeast(0)
            val shown = matches.take(room)
            val loop = com.sanobld.laststats.ui.theme.rememberLoop(4200)
            // Rows of Material 3 Expressive button groups: the friend under the finger widens, the others give way
            val cells = buildList<@Composable () -> Unit> {
                if (newBubble) {
                    add {
                        BlendBubble(s, typed.trim(), "", shapeIndex = 7, phase = 0, loop = { loop.value }, fresh = true) { pick(typed.trim(), "") }
                    }
                }
                shown.forEachIndexed { i, (name, img) ->
                    add { BlendBubble(s, name, img, shapeIndex = i, phase = i, loop = { loop.value }) { pick(name, img) } }
                }
            }
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
                cells.chunked(cols).forEach { row ->
                    com.sanobld.laststats.ui.components.M3PressRow(
                        Modifier.fillMaxWidth(), spacing = 4.dp, expandedRatio = 0.35f, minGrowth = 24.dp, maxShrink = 0.2f,
                    ) {
                        row.forEach { cell -> Box(Modifier.weight(1f)) { cell() } }
                        // Short last row: empty slots keep the bubbles in their columns
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = typed,
            onValueChange = { typed = it },
            singleLine = true,
            placeholder = { Text(tx("yr_blend_type")) },
            leadingIcon = { Icon(Icons.Rounded.Search, null) },
            shape = RoundedCornerShape(28.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = {
                val first = matches.firstOrNull()
                when {
                    exact && first != null -> pick(first.first, first.second)
                    typed.isNotBlank() -> pick(typed.trim(), "")
                }
            }),
            trailingIcon = {
                androidx.compose.animation.AnimatedVisibility(
                    typed.isNotEmpty(),
                    enter = fadeIn() + androidx.compose.animation.scaleIn(),
                    exit = fadeOut() + androidx.compose.animation.scaleOut(),
                ) {
                    IconButton(onClick = { haptic(com.sanobld.laststats.core.M3Haptic.Light); typed = "" }) {
                        Icon(Icons.Rounded.Close, null)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** One friend: picture in a Material shape that floats a little, name under it. */
@Composable
private fun BlendBubble(
    s: ColorScheme,
    name: String,
    image: String,
    shapeIndex: Int,
    phase: Int,
    loop: () -> Float,
    modifier: Modifier = Modifier,
    fresh: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val size = 72.dp
        androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            // Width at rest of this slot: the picture follows the slot when the row makes room for it
            val restBox = remember { arrayOf(maxWidth) }
            if (maxWidth > restBox[0] + 40.dp || maxWidth < restBox[0] - 40.dp) restBox[0] = maxWidth
            val w = (size + (maxWidth - restBox[0])).coerceIn(52.dp, maxWidth)
            // Stretched, the picture becomes a pill (a Material shape can't widen without looking squashed)
            val wide = w > size + 4.dp
            Box(
                Modifier
                    .graphicsLayer {
                        val a = (loop() + phase * 0.17f) * 2f * kotlin.math.PI.toFloat()
                        translationY = kotlin.math.sin(a) * 3.dp.toPx()
                        rotationZ = if (wide) 0f else kotlin.math.sin(a + 1f) * 2f
                    }
                    .size(w, size)
                    .m3Clickable(onClick = onClick, shape = RoundedCornerShape(36.dp), bounce = false),
                contentAlignment = Alignment.Center,
            ) {
                val pic: @Composable () -> Unit = {
                    if (fresh) {
                        Box(Modifier.fillMaxSize().background(s.tertiaryContainer), contentAlignment = Alignment.Center) {
                            Text(
                                name.take(1).uppercase().ifEmpty { "?" },
                                color = s.onTertiaryContainer, fontSize = 30.sp, fontWeight = FontWeight.Black,
                            )
                        }
                    } else {
                        com.sanobld.laststats.ui.screens.detail.FillImage(image, 216, Modifier.fillMaxSize()) {
                            Box(Modifier.fillMaxSize().background(s.primaryContainer), contentAlignment = Alignment.Center) {
                                Text(
                                    name.take(1).uppercase().ifEmpty { "?" },
                                    color = s.onPrimaryContainer, fontSize = 30.sp, fontWeight = FontWeight.Black,
                                )
                            }
                        }
                    }
                }
                if (wide) {
                    Box(Modifier.fillMaxSize().clip(RoundedCornerShape(36.dp))) { pic() }
                } else {
                    com.sanobld.laststats.ui.components.M3ShapedBox(Modifier.fillMaxSize(), shapeIndex = shapeIndex) { pic() }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            name, color = if (fresh) s.tertiary else s.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 4.dp),
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColumnScope.BlendLoading(s: ColorScheme, friend: String, progress: Float?, onCancel: () -> Unit) {
    PulseBlob(120.dp, s.primaryContainer, MaterialShapes.Cookie9) {
        com.sanobld.laststats.ui.components.MonoMark(64.dp, com.sanobld.laststats.ui.components.monoMarkColor(s.primaryContainer))
    }
    Spacer(Modifier.height(24.dp))
    Text(tx("yr_blend_loading", mapOf("name" to friend)), textAlign = TextAlign.Center, color = s.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Black)
    Spacer(Modifier.height(8.dp))
    Text(tx("yr_blend_loading_s"), textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(20.dp))
    val p = progress
    if (p == null || p <= 0f) {
        LinearWavyProgressIndicator(Modifier.width(200.dp))
    } else {
        LinearWavyProgressIndicator(progress = { p }, modifier = Modifier.width(200.dp))
        Spacer(Modifier.height(6.dp))
        Text("${(p * 100).toInt()} %", color = yrSoft(s), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(18.dp))
    FilledTonalButton(onClick = onCancel) {
        Icon(Icons.Rounded.Close, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(tx("yr_blend_cancel"), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ColumnScope.BlendResult(s: ColorScheme, b: YrBlend, myImage: String, countUp: Boolean = true, onAgain: () -> Unit) {
    // In the shared picture: no button, shared artists as a row of pictures, so it all fits the card
    val instant = LocalYrInstant.current
    // The two pictures overlapping, the score in a Material shape between them
    Box(Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            YrAvatar(myImage, ytx("yr_you"), 84.dp)
            Spacer(Modifier.width(60.dp))
            YrAvatar(b.image, b.friend, 84.dp)
        }
        PulseBlob(88.dp, s.primary, MaterialShapes.Cookie12) {
            // After the meeting animation the score is already known: no second count-up
            val shown = remember(b) { Animatable(if (instant || !countUp) b.match.toFloat() else 0f) }
            LaunchedEffect(b) { shown.animateTo(b.match.toFloat(), tween(1400)) }
            Text("${shown.value.toInt()}%", color = s.onPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
        }
    }
    Spacer(Modifier.height(10.dp))
    YrBlurTitle(
        tx(
            when {
                b.match >= 80 -> "yr_blend_m_hi"
                b.match >= 55 -> "yr_blend_m_mid"
                else -> "yr_blend_m_lo"
            },
            mapOf("name" to b.friend),
        ),
        TextStyle(color = s.primary, fontSize = 24.sp, fontWeight = FontWeight.Black, lineHeight = 28.sp, textAlign = TextAlign.Center),
        delayMs = 300,
    )
    Spacer(Modifier.height(16.dp))
    // Who listened more
    YrReveal(500, modifier = Modifier.fillMaxWidth()) {
        val max = maxOf(b.myTotal, b.theirTotal, 1)
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DuelBar(s, ytx("yr_you"), b.myTotal, b.myTotal.toFloat() / max, s.primary)
            DuelBar(s, b.friend, b.theirTotal, b.theirTotal.toFloat() / max, s.tertiary)
        }
    }
    Spacer(Modifier.height(14.dp))
    // Their number one and yours
    YrReveal(700, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TopTile(s, tx("yr_blend_your_top"), b.myTop, s.primaryContainer, s.onPrimaryContainer, Modifier.weight(1f))
            TopTile(s, tx("yr_blend_their_top", mapOf("name" to b.friend)), b.theirTop, s.tertiaryContainer, s.onTertiaryContainer, Modifier.weight(1f))
        }
    }
    if (b.song.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        YrReveal(900, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(s.secondaryContainer).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(tx("yr_blend_song"), color = s.onSecondaryContainer.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(b.song, color = s.onSecondaryContainer, fontSize = 17.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Text(b.songArtist, color = s.onSecondaryContainer.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    if (b.shared.isNotEmpty() && instant) {
        Spacer(Modifier.height(12.dp))
        Text(tx("yr_blend_shared", mapOf("n" to "${b.sharedCount}")), color = yrSoft(s), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            b.shared.take(4).forEachIndexed { i, a ->
                Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    YrImg(a.name, "", "artists", 48.dp, shapeIndex = i + 1)
                    Text(a.name, color = s.onSurface, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
        }
    }
    if (b.shared.isNotEmpty() && !instant) {
        Spacer(Modifier.height(14.dp))
        YrReveal(1100, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    tx("yr_blend_shared", mapOf("n" to "${b.sharedCount}")),
                    color = yrSoft(s), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.height(6.dp))
                for (a in b.shared) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        YrImg(a.name, "", "artists", 32.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(a.name, Modifier.weight(1f), color = s.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${yrFmt(a.mine)} · ${yrFmt(a.theirs)}", color = yrSoft(s), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    // Month by month: two thin bars per month (left out of the shared picture to keep it big enough)
    if (!instant) Spacer(Modifier.height(14.dp))
    if (!instant) YrReveal(1300, modifier = Modifier.fillMaxWidth()) {
        val max = (b.myMonths + b.theirMonths).maxOrNull()?.coerceAtLeast(1) ?: 1
        Row(Modifier.fillMaxWidth().height(70.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            for (m in 0 until 12) {
                Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(1.dp), verticalAlignment = Alignment.Bottom) {
                    Box(Modifier.weight(1f).fillMaxHeight((b.myMonths[m].toFloat() / max).coerceAtLeast(0.03f)).clip(RoundedCornerShape(3.dp)).background(s.primary))
                    Box(Modifier.weight(1f).fillMaxHeight((b.theirMonths[m].toFloat() / max).coerceAtLeast(0.03f)).clip(RoundedCornerShape(3.dp)).background(s.tertiary))
                }
            }
        }
    }
    if (!instant) Spacer(Modifier.height(16.dp))
    if (!instant) FilledTonalButton(onClick = onAgain) {
        Icon(Icons.Rounded.Refresh, null, Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(tx("yr_blend_again"), fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DuelBar(s: ColorScheme, who: String, total: Int, fraction: Float, color: Color) {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth()) {
            Text(who, Modifier.weight(1f), color = s.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(yrFmt(total), color = color, fontSize = 13.sp, fontWeight = FontWeight.Black)
        }
        Spacer(Modifier.height(3.dp))
        val instant = LocalYrInstant.current
        val p = remember(fraction) { Animatable(if (instant) fraction.coerceIn(0.02f, 1f) else 0f) }
        LaunchedEffect(fraction) { p.animateTo(fraction.coerceIn(0.02f, 1f), tween(1100)) }
        Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(color.copy(alpha = 0.18f))) {
            Box(Modifier.fillMaxWidth(p.value).fillMaxHeight().clip(CircleShape).background(color))
        }
    }
}

@Composable
private fun TopTile(s: ColorScheme, label: String, name: String, bg: Color, fg: Color, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(24.dp)).background(bg).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (name.isNotEmpty()) YrImg(name, "", "artists", 52.dp)
        Spacer(Modifier.height(6.dp))
        Text(label, color = fg.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
        Text(name.ifEmpty { "—" }, color = fg, fontSize = 15.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/**
 * Before the comparison shows up: the two pictures fly in from the sides and meet, a ring bursts
 * where they touch, then the score spins like a slot machine and lands (confetti on a good match).
 * Ends where the result starts (same pictures, same place), so the switch looks like one motion.
 */
@Composable
private fun ColumnScope.BlendIntro(s: ColorScheme, b: YrBlend, myImage: String, onDone: () -> Unit) {
    val meet = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    val roll = remember { Animatable(0f) }
    var landed by remember { mutableStateOf(false) }
    LaunchedEffect(b) {
        meet.animateTo(1f, tween(1100, easing = androidx.compose.animation.core.CubicBezierEasing(0.34f, 1.4f, 0.64f, 1f)))
        launch { ring.animateTo(1f, tween(900)) }
        roll.animateTo(1f, tween(1500, easing = androidx.compose.animation.core.LinearEasing))
        landed = true
        if (b.match >= 55) com.sanobld.laststats.ui.components.showM3Confetti()
        kotlinx.coroutines.delay(900)
        onDone()
    }
    Box(Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
        // ring bursting where the two pictures touch
        if (ring.value > 0f && ring.value < 1f) {
            androidx.compose.foundation.Canvas(Modifier.size(220.dp)) {
                drawCircle(
                    color = s.primary.copy(alpha = (1f - ring.value) * 0.6f),
                    radius = size.minDimension / 2f * (0.25f + 0.75f * ring.value),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = (10f * (1f - ring.value) + 2f) * density),
                )
            }
        }
        val far = 170f
        val near = 72f
        val x = far + (near - far) * meet.value
        val a = meet.value.coerceIn(0f, 1f)
        Box(Modifier.graphicsLayer { translationX = -x * density; alpha = a; rotationZ = -12f * (1f - a) }) {
            YrAvatar(myImage, ytx("yr_you"), 84.dp)
        }
        Box(Modifier.graphicsLayer { translationX = x * density; alpha = a; rotationZ = 12f * (1f - a) }) {
            YrAvatar(b.image, b.friend, 84.dp)
        }
        // score: grows out of the meeting point, digits rolling until it lands
        val k = if (meet.value >= 1f) 1f else 0f
        val pop = remember { Animatable(0f) }
        LaunchedEffect(k) { if (k > 0f) pop.animateTo(1f, tween(420, easing = androidx.compose.animation.core.CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f))) }
        Box(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f) }) {
            PulseBlob(88.dp, s.primary, MaterialShapes.Cookie12) {
                val label = if (landed) "${b.match}%" else yrScramble(maxOf(b.match, 10), roll.value).take(3) + "%"
                Text(label, color = s.onPrimary, fontSize = 22.sp, fontWeight = FontWeight.Black)
            }
        }
    }
    Spacer(Modifier.height(18.dp))
    YrReveal(200) {
        Text(tx("cmp_loading"), textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
