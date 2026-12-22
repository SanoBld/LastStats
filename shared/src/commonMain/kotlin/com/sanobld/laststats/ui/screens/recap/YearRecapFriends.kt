/*
 * The friend and genre slides of the year story, laid out as Metrolist's Wrapped chapters (WrappedScreen.kt):
 * a stage with an animated pattern, turning shapes, a tilted sticker, a huge headline and thick-ruled rankings.
 * Metrolist Project (C) 2026, GPL-3.0. Adapted: the data (friends, links, genres) only exists in LastStats.
 */
package com.sanobld.laststats.ui.screens.recap

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.RankedEntry
import com.sanobld.laststats.data.model.YearFriendLink
import com.sanobld.laststats.data.model.YearFriendTotal
import com.sanobld.laststats.ui.screens.charts.ShareDonut
import com.sanobld.laststats.ui.screens.charts.paintText
import com.sanobld.laststats.ui.theme.MaterialShapes
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** A stage of [share] of the usual height: the slides with a long list under it keep room for the list. */
@Composable
internal fun YrShortStage(share: Float, min: Dp = 180.dp, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalYrStage provides (LocalYrStage.current * share).coerceAtLeast(min), content = content)
}

/** You against your friends: the first three on stage, then everyone with a bar ([rows] is the whole board, sorted). */
@Composable
internal fun YrMetroFriends(rows: List<YearFriendTotal>, shown: List<YearFriendTotal>, headline: String) {
    val you = ytx("yr_you")
    fun nameOf(r: YearFriendTotal) = r.name.ifEmpty { you }
    YrShortStage(0.68f) {
        YrStage(YrPattern.RAYS, bottomBleed = 40.dp) { side ->
            BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                val unit = minOf(maxWidth, side * 1.35f)
                // As a podium: 2 - 1 - 3, the first one larger and higher
                Row(horizontalArrangement = Arrangement.spacedBy(unit * 0.02f), verticalAlignment = Alignment.CenterVertically) {
                    for (i in listOf(1, 0, 2)) {
                        val r = rows.getOrNull(i) ?: continue
                        val size = unit * when (i) { 0 -> 0.42f; 1 -> 0.29f; else -> 0.25f }
                        val shape = when (i) { 0 -> MaterialShapes.Sunny; 1 -> MaterialShapes.Clover4; else -> MaterialShapes.Cookie6 }
                        Box(Modifier.offset(y = if (i == 0) -(side * 0.04f) else side * 0.12f)) {
                            YrShapedAvatar(r.image, nameOf(r), shape, Modifier.size(size), delayMillis = i * 110L, turnMillis = 20_000 + i * 4_000)
                            YrRankBadge("${i + 1}", Modifier.size(size * 0.36f).align(Alignment.BottomEnd), fontSize = (size.value * 0.16f).sp)
                        }
                    }
                }
            }
        }
    }
    YrSticker(ytx("yr_friends_h"))
    YrHeadline(headline, Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 60.sp)
    val palette = yrPoster()
    val max = rows.first().total.coerceAtLeast(1)
    Column {
        shown.forEachIndexed { i, r ->
            val me = r.name.isEmpty()
            Row(
                Modifier.fillMaxWidth().yrEntrance(i + 3).padding(vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${rows.indexOf(r) + 1}", Modifier.width(30.dp), style = yrNumberStyle().copy(fontSize = 26.sp, lineHeight = 30.sp), color = palette.ink, maxLines = 1)
                YrShapedAvatar(r.image, nameOf(r), YrMixShapes[i % YrMixShapes.size], Modifier.size(46.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        val style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold)
                        // Your own line stands out: your name on a sticker
                        Box(Modifier.weight(1f)) {
                            Text(
                                nameOf(r),
                                if (me) Modifier.background(palette.sticker, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 1.dp) else Modifier,
                                style = style, maxLines = 1, overflow = TextOverflow.Ellipsis, color = if (me) palette.onSticker else palette.ink,
                            )
                        }
                        Text(yrFmt(r.total), style = yrNumberStyle(), color = palette.ink, maxLines = 1)
                    }
                    YrInkBar(r.total.toFloat() / max, if (me) palette.sticker else palette.ink, 400L + i * 90L)
                }
            }
            if (i < shown.lastIndex) HorizontalDivider(thickness = 2.dp, color = palette.ink.copy(alpha = 0.18f))
        }
    }
}

/** A thick round bar that fills up once. */
@Composable
internal fun YrInkBar(fraction: Float, color: Color, delayMillis: Long = 0, height: Dp = 8.dp) {
    val grow = rememberYrReveal(yrMotion(), delayMillis, Spring.StiffnessVeryLow, 0.9f)
    val track = yrPoster().ink.copy(alpha = 0.14f)
    Box(Modifier.fillMaxWidth().height(height).clip(CircleShape).background(track)) {
        Box(Modifier.fillMaxHeight().fillMaxWidth((fraction.coerceIn(0.02f, 1f) * grow.value).coerceIn(0f, 1f)).clip(CircleShape).background(color))
    }
}

/** You and your music twin side by side over rings, two artists you share in the corners. */
@Composable
internal fun YrMetroTwin(myImage: String, twinImage: String, twin: String, shared: List<String>, sharedCount: Int, song: RankedEntry?) {
    val palette = yrPoster()
    val pulse = LocalYrPulse.current
    YrStage(YrPattern.RINGS) { side ->
        val beat = Modifier.graphicsLayer {
            val k = 1f + 0.03f * pulse.beat
            scaleX = k
            scaleY = k
        }
        Box(Modifier.size(side * 0.96f)) {
            YrShapedAvatar(myImage, ytx("yr_you"), MaterialShapes.Cookie9, beat.align(Alignment.CenterStart).size(side * 0.5f), turnMillis = 20_000, tilt = -4f)
            YrShapedAvatar(twinImage, twin, MaterialShapes.Sunny, beat.align(Alignment.CenterEnd).size(side * 0.5f), delayMillis = 140, turnMillis = 24_000, tilt = 4f)
            YrReveal(500, pop = true, modifier = Modifier.align(Alignment.Center)) { StatusHeart(MaterialTheme.colorScheme, side * 0.18f) }
            shared.getOrNull(0)?.let {
                YrShapedArtwork("artists", it, "", MaterialShapes.Clover4, Modifier.align(Alignment.TopEnd).size(side * 0.26f), delayMillis = 700, turnMillis = 18_000, tilt = 8f)
            }
            shared.getOrNull(1)?.let {
                YrShapedArtwork("artists", it, "", MaterialShapes.Cookie6, Modifier.align(Alignment.BottomStart).size(side * 0.26f), delayMillis = 820, turnMillis = 16_000, tilt = -8f)
            }
        }
    }
    YrSticker(ytx("yr_link_h"))
    YrHeadline(twin, Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 72.sp)
    val sentence = if (shared.size >= 2) {
        ytx("yr_link_s", mapOf("a" to shared[0], "b" to shared[1], "n" to "$sharedCount"))
    } else {
        ytx("yr_link_s1", mapOf("a" to (shared.firstOrNull() ?: twin), "n" to "$sharedCount"))
    }
    Text(boldMarks(sentence, palette.fill), Modifier.yrEntrance(3), color = palette.ink, fontSize = 18.sp, lineHeight = 25.sp)
    if (song != null) {
        Row(Modifier.fillMaxWidth().yrEntrance(5), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            YrShapedArtwork("tracks", song.name, song.artist, MaterialShapes.Cookie12, Modifier.size(56.dp))
            Text(
                boldMarks(ytx("yr_link_t", mapOf("t" to song.name, "a" to song.artist)), palette.fill), Modifier.weight(1f),
                color = palette.ink, style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/**
 * The friend tree on its outlined card: you in the middle, a branch to each friend. Thick branch: a song you both
 * play; dashed: an artist you share; dotted: nothing yet. The list under it says it in words.
 */
@Composable
internal fun YrMetroTree(myImage: String, nodes: List<YearFriendLink>) {
    val palette = yrPoster()
    val pulse = LocalYrPulse.current
    val grow = rememberYrReveal(yrMotion(), 450, Spring.StiffnessVeryLow, 1f)
    val n = nodes.size
    // The first friend on top; with an even count, the first pair sits left and right of the top
    val angles = List(n) { i ->
        val start = if (n % 2 == 0) -90.0 + 180.0 / n else -90.0
        (start + 360.0 * i / n) * PI / 180.0
    }
    // Each branch starts a little after the one before
    fun branchGrow(i: Int): Float {
        val step = if (n > 1) 0.5f / (n - 1) else 0f
        return ((grow.value - i * step) / 0.5f).coerceIn(0f, 1f)
    }
    YrShortStage(0.9f, 230.dp) {
        YrStage(YrPattern.WAVES, bottomBleed = 24.dp) { side ->
            val card = side * 0.94f
            Box(Modifier.size(card).yrCard(palette, RoundedCornerShape(36.dp))) {
                fun at(r: Float, a: Double) = Offset(0.5f + r * cos(a).toFloat(), 0.5f + r * sin(a).toFloat())
                val radius = 0.355f
                val me = 0.27f
                val friend = 0.2f
                val cover = 0.105f
                Canvas(Modifier.fillMaxSize()) {
                    val glow = if (grow.value >= 1f) pulse.beat else 0f
                    nodes.forEachIndexed { i, node ->
                        val g = branchGrow(i)
                        if (g <= 0f) return@forEachIndexed
                        val from = at(me / 2f - 0.02f, angles[i])
                        val to = at(radius - friend / 2f + 0.02f, angles[i])
                        val a = Offset(from.x * size.width, from.y * size.height)
                        val b = Offset((from.x + (to.x - from.x) * g) * size.width, (from.y + (to.y - from.y) * g) * size.height)
                        val linked = node.track.isNotEmpty() || node.artist.isNotEmpty()
                        when {
                            node.both -> {
                                drawLine(palette.ink.copy(alpha = 0.2f + 0.3f * glow), a, b, (12 + 7 * glow).dp.toPx(), StrokeCap.Round)
                                drawLine(palette.ink, a, b, 6.dp.toPx(), StrokeCap.Round)
                            }
                            linked -> drawLine(palette.ink, a, b, 4.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(9.dp.toPx(), 9.dp.toPx())))
                            else -> drawLine(palette.ink.copy(alpha = 0.45f), a, b, 4.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(1.dp.toPx(), 9.dp.toPx())))
                        }
                    }
                }
                fun Modifier.placed(c: Offset, s: Float) = offset(card * (c.x - s / 2f), card * (c.y - s / 2f)).size(card * s)
                YrShapedAvatar(
                    myImage, ytx("yr_you"), MaterialShapes.Cookie9,
                    Modifier.placed(Offset(0.5f, 0.5f), me).graphicsLayer {
                        val k = 1f + 0.04f * pulse.beat
                        scaleX = k
                        scaleY = k
                    },
                    turnMillis = 22_000,
                )
                nodes.forEachIndexed { i, node ->
                    YrShapedAvatar(node.image, node.name, treeShape(i), Modifier.placed(at(radius, angles[i]), friend), delayMillis = 500 + i * 140L, turnMillis = 18_000 + i * 2_000)
                    // What links you, sitting on the branch
                    val spot = Modifier.placed(at((me / 2f + radius - friend / 2f) / 2f, angles[i]), cover)
                    if (node.both) {
                        YrShapedArtwork("tracks", node.track, node.artist, MaterialShapes.Circle, spot, delayMillis = 1_100 + i * 140L)
                    } else if (node.artist.isNotEmpty()) {
                        YrShapedArtwork("artists", node.artist, "", MaterialShapes.Circle, spot, delayMillis = 1_100 + i * 140L)
                    }
                }
            }
        }
    }
    YrSticker(ytx("yr_tree_h"))
    YrHeadline(ytx("yr_tree_s"), Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 34.sp, minFontSize = 20.sp, maxLines = 3)
    Column {
        nodes.forEachIndexed { i, node ->
            Row(
                Modifier.fillMaxWidth().yrEntrance(i + 4).padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                YrShapedAvatar(node.image, node.name, treeShape(i), Modifier.size(46.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            node.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text(tx("yr_plays", mapOf("n" to yrFmt(node.total))), style = MaterialTheme.typography.bodySmall, color = palette.ink.copy(alpha = 0.78f), maxLines = 1)
                    }
                    Text(
                        when {
                            node.both -> tx("yr_tree_both", mapOf("t" to node.track, "a" to node.artist))
                            node.artist.isNotEmpty() -> tx("yr_tree_artist", mapOf("a" to node.artist))
                            else -> tx("yr_tree_none")
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = if (node.both) FontWeight.Bold else FontWeight.Normal),
                        color = palette.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (i < nodes.lastIndex) HorizontalDivider(thickness = 2.dp, color = palette.ink.copy(alpha = 0.18f))
        }
    }
}

/** Shape of the picture on branch [i]: the same on the tree and in the list. */
private fun treeShape(i: Int) = YrMixShapes[(i * 3 + 1) % YrMixShapes.size]

/**
 * Genres of the year as a stream (the "Your tags" chart, instead of a radar): a band per genre, as thick as it was
 * played that month. Touching a band or its pill follows it. Without months to draw, the shares as a ring.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun YrMetroGenres(g: YrGenres, sticker: String, headline: String, line: String) {
    val palette = yrPoster()
    val stream = g.stream
    if (stream == null) {
        val all = g.tags.sumOf { it.count }.coerceAtLeast(1L)
        YrMetroChart(YrPattern.STRIPES, sticker, headline, g.tags.take(6).map { "${it.name} · ${(it.count * 100.0 / all).roundToInt()} %" }) {
            Box(Modifier.widthIn(max = 300.dp).fillMaxWidth()) { ShareDonut(g.tags, { it.name }, { it.count }) }
        }
        Text(line, Modifier.yrEntrance(5), color = palette.ink, style = MaterialTheme.typography.bodyLarge)
        return
    }
    val colors = streamColors()
    val k = stream.tags.size
    var sel by remember(stream) { mutableStateOf<Int?>(null) }
    val alphas = (0 until k).map { j -> animateFloatAsState(if (sel == null || sel == j) 1f else 0.2f, tween(240), label = "band").value }
    val grow = rememberYrReveal(yrMotion(), 200, Spring.StiffnessVeryLow, 0.8f)
    val m = rememberTextMeasurer()
    YrShortStage(0.9f, 220.dp) {
        YrStage(YrPattern.STRIPES, bottomBleed = 32.dp) { side ->
            Canvas(
                Modifier.fillMaxWidth().height(side * 0.84f).yrCard(palette, RoundedCornerShape(28.dp)).clip(RoundedCornerShape(28.dp))
                    .pointerInput(stream) {
                        detectTapGestures { pos ->
                            val geo = streamGeometry(stream, size.width.toFloat(), 14.dp.toPx(), size.height - 34.dp.toPx(), 26.dp.toPx(), 1f)
                            val i = geo.xs.indices.minByOrNull { abs(geo.xs[it] - pos.x) } ?: return@detectTapGestures
                            val hit = (0 until k).firstOrNull { j -> pos.y in geo.top[i][j]..geo.bottom[i][j] && geo.bottom[i][j] - geo.top[i][j] > 0.5f }
                            sel = if (hit == sel) null else hit
                        }
                    },
            ) {
                val bottom = size.height - 34.dp.toPx()
                val geo = streamGeometry(stream, size.width, 14.dp.toPx(), bottom, 26.dp.toPx(), grow.value.coerceAtLeast(0f))
                for (j in 0 until k) {
                    val path = bandPath(geo, j)
                    drawPath(path, colors[j % colors.size].copy(alpha = alphas[j]))
                    drawPath(path, palette.background, style = Stroke(1.5.dp.toPx()))
                }
                val peak = sel?.let { stream.peak(it) }
                val step = if (geo.xs.size > 8) 2 else 1
                for ((i, x) in geo.xs.withIndex()) {
                    val on = peak == i
                    // Next to the month picked, its neighbour gives it the room
                    if (!on && (i % step != 0 || (peak != null && abs(peak - i) < step))) continue
                    paintText(m, stream.labels[i], Offset(x, size.height - 18.dp.toPx()), palette.ink, if (on) 12f else 11f, if (on) FontWeight.Black else FontWeight.Bold)
                }
            }
        }
    }
    YrSticker(sticker)
    YrHeadline(headline, Modifier.fillMaxWidth().yrEntrance(1), maxFontSize = 80.sp)
    val pick = sel
    Text(
        if (pick == null) line else tx(
            "rc_tag_info",
            mapOf("t" to stream.tags[pick], "p" to "${(stream.share(pick) * 100).roundToInt()}", "d" to stream.fullLabels.getOrElse(stream.peak(pick)) { "" }),
        ),
        Modifier.yrEntrance(3), color = palette.ink, style = MaterialTheme.typography.bodyLarge,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stream.tags.forEachIndexed { j, tag ->
            val on = sel == j
            Row(
                Modifier.yrEntrance(j + 4).m3Clickable(onClick = { sel = if (on) null else j }, shape = CircleShape)
                    .background(if (on) palette.sticker else palette.pill, CircleShape).padding(horizontal = 14.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(14.dp).background(palette.background, CircleShape).padding(2.dp).background(colors[j % colors.size], CircleShape))
                Text("$tag · ${(stream.share(j) * 100).roundToInt()} %", style = yrNumberStyle(), color = if (on) palette.onSticker else palette.onPill, maxLines = 1)
            }
        }
    }
}
