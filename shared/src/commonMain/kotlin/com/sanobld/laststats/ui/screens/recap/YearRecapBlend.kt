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
            YrMetroSlide {
                when (ph) {
                    1 -> BlendLoading(state.friend.orEmpty(), state.progress) { state.reset() }
                    3 -> state.result?.let { BlendIntro(it, myImage) { state.introSeen = true } }
                    else -> state.result?.let { BlendResult(it, myImage, countUp = skipIntro) { state.reset() } }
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
        // Metrolist's chapter head: sticker and headline from the start edge
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            YrSticker("$year", delayMillis = 80)
            YrHeadline(tx("yr_blend_h"), Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 52.sp)
            Text(tx("yr_blend_s", mapOf("year" to "$year")), Modifier.yrEntrance(2), color = yrPoster().ink, style = MaterialTheme.typography.bodyMedium)
        }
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
            // The pattern of the other slides, very light: the names stay readable on it
            val faint = yrPoster().let { it.copy(pattern = it.pattern.copy(alpha = 0.1f)) }
            Box(Modifier.fillMaxSize().yrPattern(YrPattern.RINGS, faint, yrMotion(), LocalYrSpin.current, bottomBleed = 24.dp))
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

/** You and the friend over rings, coming in from the sides as [meet] goes to 1, with [badge] where they touch. */
@Composable
private fun BlendStage(b: YrBlend, myImage: String, meet: () -> Float = { 1f }, badge: @Composable (size: androidx.compose.ui.unit.Dp) -> Unit) {
    YrShortStage(0.62f) {
        YrStage(YrPattern.RINGS, bottomBleed = 24.dp) { side ->
            val art = side * 0.62f
            val near = side * 0.4f
            Box(Modifier.graphicsLayer { translationX = -(near + near * (1f - meet())).toPx(); rotationZ = -12f * (1f - meet()) }) {
                YrShapedAvatar(myImage, ytx("yr_you"), MaterialShapes.Cookie9, Modifier.size(art), turnMillis = 20_000)
            }
            Box(Modifier.graphicsLayer { translationX = (near + near * (1f - meet())).toPx(); rotationZ = 12f * (1f - meet()) }) {
                YrShapedAvatar(b.image, b.friend, MaterialShapes.Sunny, Modifier.size(art), turnMillis = 24_000)
            }
            badge(side * 0.44f)
        }
    }
}

/** The score in its Material shape. */
@Composable
private fun BlendScore(label: String, size: androidx.compose.ui.unit.Dp) {
    val palette = yrPoster()
    PulseBlob(size, palette.sticker, MaterialShapes.Cookie12) {
        Text(label, color = palette.onSticker, fontSize = (size.value * 0.27f).sp, fontWeight = FontWeight.Black, maxLines = 1)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColumnScope.BlendLoading(friend: String, progress: Float?, onCancel: () -> Unit) {
    val palette = yrPoster()
    YrShortStage(0.8f) {
        YrStage(YrPattern.DIAL, bottomBleed = 0.dp) { side ->
            PulseBlob(side * 0.5f, palette.sticker, MaterialShapes.Cookie9) {
                com.sanobld.laststats.ui.components.MonoMark(side * 0.26f, palette.onSticker)
            }
        }
    }
    YrHeadline(tx("yr_blend_loading", mapOf("name" to friend)), Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 44.sp, minFontSize = 24.sp, maxLines = 3)
    Text(tx("yr_blend_loading_s"), Modifier.yrEntrance(2), color = palette.ink, style = MaterialTheme.typography.bodyLarge)
    val p = progress
    val track = palette.ink.copy(alpha = 0.2f)
    if (p == null || p <= 0f) {
        LinearWavyProgressIndicator(Modifier.fillMaxWidth(), color = palette.ink, trackColor = track)
    } else {
        LinearWavyProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth(), color = palette.ink, trackColor = track)
        Text("${(p * 100).toInt()} %", color = palette.ink, style = yrNumberStyle())
    }
    BlendButton(Icons.Rounded.Close, tx("yr_blend_cancel"), onCancel)
}

/** The full-width button of a poster, as "Share" on the last slide. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BlendButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val palette = yrPoster()
    com.sanobld.laststats.ui.components.M3PressRow(Modifier.fillMaxWidth()) {
        androidx.compose.material3.Button(
            onClick = onClick, modifier = Modifier.weight(1f).height(56.dp), shapes = androidx.compose.material3.ButtonDefaults.shapes(),
            colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = palette.ink, contentColor = palette.background),
        ) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
            Text(label, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ColumnScope.BlendResult(b: YrBlend, myImage: String, countUp: Boolean = true, onAgain: () -> Unit) {
    // In the shared picture: no button and no months, so it all fits the card
    val instant = LocalYrInstant.current
    val palette = yrPoster()
    val mineColor = palette.ink
    // Light posters have the same ink for both: the friend then takes a lighter one
    val theirColor = if (yrContrast(palette.sticker, palette.ink) >= 1.5f) palette.sticker else palette.ink.copy(alpha = 0.5f)
    BlendStage(b, myImage) { size ->
        // After the meeting animation the score is already known: no second count-up
        val shown = remember(b) { Animatable(if (instant || !countUp) b.match.toFloat() else 0f) }
        LaunchedEffect(b) { shown.animateTo(b.match.toFloat(), tween(1400)) }
        BlendScore("${shown.value.toInt()}%", size)
    }
    YrSticker(tx("yr_blend_shared", mapOf("n" to "${b.sharedCount}")))
    YrHeadline(
        tx(
            when {
                b.match >= 80 -> "yr_blend_m_hi"
                b.match >= 55 -> "yr_blend_m_mid"
                else -> "yr_blend_m_lo"
            },
            mapOf("name" to b.friend),
        ),
        Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 40.sp, minFontSize = 24.sp,
    )
    // Who listened more
    val most = maxOf(b.myTotal, b.theirTotal, 1)
    Column(Modifier.fillMaxWidth().yrEntrance(2), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DuelBar(ytx("yr_you"), b.myTotal, b.myTotal.toFloat() / most, mineColor)
        DuelBar(b.friend, b.theirTotal, b.theirTotal.toFloat() / most, theirColor)
    }
    // Their number one and yours
    YrPills(
        listOfNotNull(
            b.myTop.ifEmpty { null }?.let { "${tx("yr_blend_your_top")} · $it" },
            b.theirTop.ifEmpty { null }?.let { "${tx("yr_blend_their_top", mapOf("name" to b.friend))} · $it" },
        ),
    )
    if (b.song.isNotEmpty()) {
        Row(Modifier.fillMaxWidth().yrEntrance(4), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            YrShapedArtwork("tracks", b.song, b.songArtist, MaterialShapes.Cookie12, Modifier.size(60.dp))
            Column(Modifier.weight(1f)) {
                Text(tx("yr_blend_song"), color = palette.ink.copy(alpha = 0.78f), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(b.song, color = palette.ink, style = yrLabelStyle(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(b.songArtist, color = palette.ink, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    // The artists you share, with the plays of each
    if (b.shared.isNotEmpty()) Column {
        val rows = b.shared.take(3)
        rows.forEachIndexed { i, a ->
            Row(
                Modifier.fillMaxWidth().yrEntrance(i + 5).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                YrShapedArtwork("artists", a.name, "", YrMixShapes[i % YrMixShapes.size], Modifier.size(42.dp))
                Text(a.name, Modifier.weight(1f), color = palette.ink, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${yrFmt(a.mine)} · ${yrFmt(a.theirs)}", color = palette.ink, style = yrNumberStyle(), maxLines = 1)
            }
            if (i < rows.lastIndex) androidx.compose.material3.HorizontalDivider(thickness = 2.dp, color = palette.ink.copy(alpha = 0.18f))
        }
    }
    // Month by month: two bars per month, in the colours of the two totals above
    if (!instant) {
        val max = (b.myMonths + b.theirMonths).maxOrNull()?.coerceAtLeast(1) ?: 1
        Row(Modifier.fillMaxWidth().yrEntrance(8).height(56.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            for (m in 0 until 12) {
                Row(Modifier.weight(1f).fillMaxHeight(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                    Box(Modifier.weight(1f).fillMaxHeight((b.myMonths[m].toFloat() / max).coerceAtLeast(0.05f)).clip(CircleShape).background(mineColor))
                    Box(Modifier.weight(1f).fillMaxHeight((b.theirMonths[m].toFloat() / max).coerceAtLeast(0.05f)).clip(CircleShape).background(theirColor))
                }
            }
        }
        BlendButton(Icons.Rounded.Refresh, tx("yr_blend_again"), onAgain)
    }
}

@Composable
private fun DuelBar(who: String, total: Int, fraction: Float, color: Color) {
    val ink = yrPoster().ink
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(who, Modifier.weight(1f), color = ink, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(yrFmt(total), color = ink, style = yrNumberStyle())
        }
        YrInkBar(fraction, color, 350, 12.dp)
    }
}

/**
 * Before the comparison shows up: the two pictures come in from the sides and meet, a ring bursts where they
 * touch, then the score spins like a slot machine and lands (confetti on a good match). It ends where the result
 * starts (same stage), so the switch looks like one motion.
 */
@Composable
private fun ColumnScope.BlendIntro(b: YrBlend, myImage: String, onDone: () -> Unit) {
    val meet = remember { Animatable(0f) }
    val ring = remember { Animatable(0f) }
    val roll = remember { Animatable(0f) }
    val pop = remember { Animatable(0f) }
    var landed by remember { mutableStateOf(false) }
    val bounce = androidx.compose.animation.core.CubicBezierEasing(0.34f, 1.4f, 0.64f, 1f)
    LaunchedEffect(b) {
        meet.animateTo(1f, tween(1100, easing = bounce))
        launch { ring.animateTo(1f, tween(900)) }
        launch { pop.animateTo(1f, tween(420, easing = bounce)) }
        roll.animateTo(1f, tween(1500, easing = androidx.compose.animation.core.LinearEasing))
        landed = true
        if (b.match >= 55) com.sanobld.laststats.ui.components.showM3Confetti()
        kotlinx.coroutines.delay(900)
        onDone()
    }
    val palette = yrPoster()
    BlendStage(b, myImage, { meet.value }) { size ->
        androidx.compose.foundation.Canvas(Modifier.size(size * 2.4f)) {
            val v = ring.value
            if (v > 0f && v < 1f) {
                drawCircle(
                    palette.sticker.copy(alpha = (1f - v) * 0.7f), this.size.minDimension / 2f * (0.25f + 0.75f * v),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = (12f * (1f - v) + 2f) * density),
                )
            }
        }
        Box(Modifier.graphicsLayer { scaleX = pop.value; scaleY = pop.value; alpha = pop.value.coerceIn(0f, 1f) }) {
            BlendScore(if (landed) "${b.match}%" else yrScramble(maxOf(b.match, 10), roll.value).take(3) + "%", size)
        }
    }
    YrHeadline(tx("cmp_loading"), Modifier.fillMaxWidth(), maxFontSize = 40.sp, minFontSize = 24.sp)
}
