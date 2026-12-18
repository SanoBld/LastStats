package com.sanobld.laststats.ui.screens.compare

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtPercent
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.domain.ArtistIndex
import com.sanobld.laststats.domain.ArtistMove
import com.sanobld.laststats.domain.ArtistPlays
import com.sanobld.laststats.domain.InsightsEngine
import com.sanobld.laststats.domain.SelfCompare
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.rememberResolvedImage
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.screens.charts.InsightsLoader
import com.sanobld.laststats.ui.screens.charts.chartCard
import com.sanobld.laststats.ui.screens.settings.SettingsPageFrame
import com.sanobld.laststats.ui.theme.LocalCapture
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.m3Clickable

/**
 * "Me against me": two years of the person's own listening side by side, from the local history.
 * How close they are, the figures of each year as duels, the top artists, and who rose or fell in between.
 * The first year picked is in the tertiary colour, the second in the primary colour, everywhere on the page.
 */
@Composable
fun SelfComparePage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    val index by produceState<ArtistIndex?>(null) { value = runCatching { InsightsLoader.index() }.getOrNull() }
    val idx = index
    SettingsPageFrame(nav, tx("vs_title")) {
        Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when {
                idx == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                idx.years.size < 2 -> Text(tx("vs_need_two"), style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
                else -> CompareBody(idx)
            }
        }
    }
}

@Composable
private fun CompareBody(idx: ArtistIndex) {
    val s = MaterialTheme.colorScheme
    val years = idx.years
    // Last year against this one by default
    var a by remember { mutableStateOf(years[years.size - 2]) }
    var b by remember { mutableStateOf(years.last()) }
    var cmp by remember { mutableStateOf<SelfCompare?>(null) }
    LaunchedEffect(a, b) { cmp = if (a == b) null else InsightsEngine.selfCompare(idx, a, b) }
    val c = cmp
    if (c != null) Hero(c) else if (a == b) SameYear(a)
    YearPicker(years, a, b, onA = { a = it }, onB = { b = it })
    if (c == null) return
    Duels(c)
    TopSideBySide(c)
    MovesCard(tx("vs_risers", mapOf("b" to "${c.yearB}")), Icons.AutoMirrored.Rounded.TrendingUp, c.risers, rising = true)
    MovesCard(tx("vs_fallers", mapOf("b" to "${c.yearB}")), Icons.AutoMirrored.Rounded.TrendingDown, c.fallers, rising = false)
}

/** The two years as badges, the similarity ring between them and its verdict. */
@Composable
private fun Hero(c: SelfCompare) {
    val s = MaterialTheme.colorScheme
    val verdict = when {
        c.similarity >= 80 -> "vs_sim_3"
        c.similarity >= 60 -> "vs_sim_2"
        c.similarity >= 35 -> "vs_sim_1"
        else -> "vs_sim_0"
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(36.dp))
            .background(Brush.linearGradient(listOf(s.primaryContainer, s.tertiaryContainer)))
            .padding(vertical = 22.dp, horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceEvenly) {
            YearBadge(c.yearA, s.tertiary, s.onTertiary)
            ScoreRing(c.similarity / 100.0, track = s.onPrimaryContainer.copy(alpha = 0.12f), fill = s.primary, text = s.onPrimaryContainer, size = 128.dp)
            YearBadge(c.yearB, s.primary, s.onPrimary)
        }
        Spacer(Modifier.height(14.dp))
        Text(tx(verdict), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = s.onPrimaryContainer, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text(
            tx("vs_sim_sub", mapOf("a" to "${c.yearA}", "b" to "${c.yearB}")),
            style = MaterialTheme.typography.bodySmall, color = s.onPrimaryContainer.copy(alpha = 0.75f), textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun YearBadge(year: Int, color: Color, on: Color) {
    M3CookieBadge(color = color, size = 72.dp, lobes = 9) {
        Text("$year", color = on, fontWeight = FontWeight.Black, fontSize = 17.sp)
    }
}

@Composable
private fun SameYear(year: Int) {
    val s = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$year = $year", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black, color = s.primary)
        Spacer(Modifier.height(6.dp))
        Text(tx("vs_same_year"), style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Two rows of year chips, each in the colour of its year. */
@Composable
private fun YearPicker(years: List<Int>, a: Int, b: Int, onA: (Int) -> Unit, onB: (Int) -> Unit) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().chartCard(s).padding(vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        PickerRow(tx("vs_period_a"), years, a, s.tertiary, s.onTertiary, onA)
        PickerRow(tx("vs_period_b"), years, b, s.primary, s.onPrimary, onB)
    }
}

@Composable
private fun PickerRow(label: String, years: List<Int>, selected: Int, color: Color, on: Color, onPick: (Int) -> Unit) {
    val s = MaterialTheme.colorScheme
    Column {
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).background(color, CircleShape))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        ) {
            items(years.sortedDescending()) { y ->
                val sel = y == selected
                Text(
                    "$y",
                    Modifier.clip(RoundedCornerShape(20.dp)).background(if (sel) color else s.surfaceContainerHighest)
                        .m3Clickable(onClick = { onPick(y) }, shape = RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    color = if (sel) on else s.onSurface, fontWeight = if (sel) FontWeight.Black else FontWeight.SemiBold,
                )
            }
        }
    }
}

/** Each figure as a duel: the first year pulls from the left, the second from the right. */
@Composable
private fun Duels(c: SelfCompare) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${c.yearA}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = s.tertiary)
            Icon(Icons.Rounded.SwapHoriz, null, tint = s.onSurfaceVariant)
            Text("${c.yearB}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Black, color = s.primary, textAlign = TextAlign.End)
        }
        Duel(Icons.Rounded.Headphones, tx("vs_plays"), c.playsA.toDouble(), c.playsB.toDouble()) { fmtCompact(it.toInt()) }
        Duel(Icons.Rounded.Groups, tx("vs_artists"), c.artistsA.toDouble(), c.artistsB.toDouble()) { fmtCompact(it.toInt()) }
        Duel(Icons.Rounded.Explore, tx("vs_new_artists"), c.newA.toDouble(), c.newB.toDouble()) { fmtCompact(it.toInt()) }
        Duel(Icons.Rounded.Star, tx("vs_top10"), c.top10ShareA * 100, c.top10ShareB * 100) { "${fmtPercent(it)} %" }
    }
}

@Composable
private fun Duel(icon: ImageVector, label: String, a: Double, b: Double, fmt: (Double) -> String) {
    val s = MaterialTheme.colorScheme
    val total = a + b
    val target = if (total > 0) (a / total).toFloat() else 0.5f
    val still = LocalReducedMotion.current || LocalCapture.current
    val split = remember { Animatable(if (still) target else 0.5f) }
    LaunchedEffect(target) { if (!still) split.animateTo(target, tween(900, easing = FastOutSlowInEasing)) else split.snapTo(target) }
    val diff = if (a > 0) (b - a) / a * 100 else null
    Column {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(fmt(a), style = MaterialTheme.typography.titleSmall, fontWeight = if (a >= b) FontWeight.Black else FontWeight.SemiBold, color = s.tertiary)
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(16.dp), tint = s.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(fmt(b), style = MaterialTheme.typography.titleSmall, fontWeight = if (b >= a) FontWeight.Black else FontWeight.SemiBold, color = s.primary)
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(10.dp))) {
            val left = split.value.coerceIn(0.03f, 0.97f)
            Box(Modifier.weight(left).height(14.dp).padding(end = 1.5.dp).background(Brush.horizontalGradient(listOf(s.tertiary.copy(alpha = 0.55f), s.tertiary))))
            Box(Modifier.weight(1f - left).height(14.dp).padding(start = 1.5.dp).background(Brush.horizontalGradient(listOf(s.primary, s.primary.copy(alpha = 0.55f)))))
        }
        if (diff != null && kotlin.math.abs(diff) >= 1) {
            Text(
                (if (diff > 0) "+" else "") + "${fmtPercent(diff)} %",
                Modifier.fillMaxWidth().padding(top = 4.dp), textAlign = TextAlign.End,
                fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (diff > 0) s.primary else s.tertiary,
            )
        }
    }
}

/** The top 5 of each year with their pictures. A link marks an artist in the top 10 of both years. */
@Composable
private fun TopSideBySide(c: SelfCompare) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().chartCard(s, s.primaryContainer).padding(16.dp)) {
        Text(tx("vs_top"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = s.primary, modifier = Modifier.padding(bottom = 12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TopColumn("${c.yearA}", c.topA.take(5), c.topB, Modifier.weight(1f), s.tertiary, s.onTertiary)
            TopColumn("${c.yearB}", c.topB.take(5), c.topA, Modifier.weight(1f), s.primary, s.onPrimary)
        }
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Link, null, Modifier.size(14.dp), tint = s.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
            Text(tx("vs_kept_hint"), fontSize = 11.sp, color = s.onSurfaceVariant)
        }
    }
}

@Composable
private fun TopColumn(title: String, list: List<ArtistPlays>, other: List<ArtistPlays>, modifier: Modifier, accent: Color, on: Color) {
    val s = MaterialTheme.colorScheme
    val otherNames = other.take(10).map { it.name.lowercase() }.toSet()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title, Modifier.clip(RoundedCornerShape(20.dp)).background(accent).padding(horizontal = 12.dp, vertical = 4.dp),
            color = on, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge,
        )
        for ((i, a) in list.withIndex()) {
            val kept = a.name.lowercase() in otherNames
            val pic by rememberResolvedImage("artists", a.name, "")
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(if (i == 0) accent.copy(alpha = 0.16f) else Color.Transparent)
                    .m3Clickable(onClick = { DetailLauncher.open("artists", a.name, "") }, shape = RoundedCornerShape(18.dp))
                    .padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box {
                    M3NetImage(pic, 40.dp, seed = a.name)
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(18.dp).background(accent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { Text("${i + 1}", color = on, fontSize = 10.sp, fontWeight = FontWeight.Black) }
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    Text(fmtCompact(a.plays), fontSize = 11.sp, color = s.onSurfaceVariant)
                }
                if (kept) Icon(Icons.Rounded.Link, null, Modifier.size(14.dp), tint = accent)
            }
        }
    }
}

/** Who rose (or fell) the most between the two years, with a bar from before to after. */
@Composable
private fun MovesCard(title: String, icon: ImageVector, moves: List<ArtistMove>, rising: Boolean) {
    val s = MaterialTheme.colorScheme
    val accent = if (rising) s.primary else s.tertiary
    Column(Modifier.fillMaxWidth().chartCard(s, if (rising) s.primaryContainer else s.tertiaryContainer).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            M3CookieBadge(color = accent, size = 36.dp) { Icon(icon, null, Modifier.size(18.dp), tint = if (rising) s.onPrimary else s.onTertiary) }
            Spacer(Modifier.width(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent)
        }
        Spacer(Modifier.height(10.dp))
        if (moves.isEmpty()) {
            Text(tx("vs_no_moves"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
            return@Column
        }
        val maxV = moves.maxOf { maxOf(it.before, it.after) }.coerceAtLeast(1)
        for (m in moves) {
            val pic by rememberResolvedImage("artists", m.name, "")
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .m3Clickable(onClick = { DetailLauncher.open("artists", m.name, "") }, shape = RoundedCornerShape(18.dp))
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                M3NetImage(pic, 42.dp, seed = m.name)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(m.name, Modifier.weight(1f, fill = false), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        if (rising && m.before == 0) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                tx("vs_new_badge"), color = s.onTertiaryContainer, fontWeight = FontWeight.Bold, fontSize = 10.sp,
                                modifier = Modifier.clip(RoundedCornerShape(50)).background(s.tertiaryContainer).padding(horizontal = 7.dp, vertical = 1.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(5.dp))
                    // The faint bar is the first year, the strong one the second
                    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(s.surfaceContainerHighest)) {
                        Box(Modifier.fillMaxWidth((m.before.toFloat() / maxV).coerceAtLeast(0.02f)).height(8.dp).clip(CircleShape).background(accent.copy(alpha = 0.3f)))
                        Box(Modifier.fillMaxWidth((m.after.toFloat() / maxV).coerceAtLeast(0.02f)).height(8.dp).clip(CircleShape).background(if (rising) accent else accent.copy(alpha = 0.75f)))
                    }
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    "${fmtCompact(m.before)} → ${fmtCompact(m.after)}",
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Black, color = accent,
                )
            }
        }
    }
}
