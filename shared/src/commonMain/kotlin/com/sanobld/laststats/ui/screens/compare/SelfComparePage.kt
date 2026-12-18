package com.sanobld.laststats.ui.screens.compare

import androidx.compose.animation.animateContentSize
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
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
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
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.screens.charts.InsightsLoader
import com.sanobld.laststats.ui.screens.settings.SettingsPageFrame
import com.sanobld.laststats.ui.theme.m3Clickable

/**
 * "You against you": two years of the person's own listening side by side, from the local history.
 * How close they are, the numbers of each year, the top artists, and who rose or fell in between.
 */
@Composable
fun SelfComparePage(nav: NavController) {
    val scheme = MaterialTheme.colorScheme
    val index by produceState<ArtistIndex?>(null) { value = runCatching { InsightsLoader.index() }.getOrNull() }
    val idx = index
    SettingsPageFrame(nav, tx("vs_title")) {
        Column(Modifier.fillMaxWidth().animateContentSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(tx("vs_intro"), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            when {
                idx == null -> Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                idx.years.size < 2 -> Text(tx("vs_need_two"), style = MaterialTheme.typography.bodyLarge)
                else -> CompareBody(idx)
            }
        }
    }
}

@Composable
private fun CompareBody(idx: ArtistIndex) {
    val years = idx.years
    // Last year against this one by default
    var a by remember { mutableStateOf(years[years.size - 2]) }
    var b by remember { mutableStateOf(years.last()) }
    YearPicker(tx("vs_period_a"), years, a) { a = it }
    YearPicker(tx("vs_period_b"), years, b) { b = it }
    if (a == b) {
        Text(tx("vs_same_year"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    var cmp by remember { mutableStateOf<SelfCompare?>(null) }
    LaunchedEffect(a, b) { cmp = InsightsEngine.selfCompare(idx, a, b) }
    val c = cmp ?: return
    SimilarityCard(c)
    StatsCard(c)
    TopSideBySide(c)
    MovesCard(tx("vs_risers", mapOf("b" to "${c.yearB}")), c.risers, rising = true)
    MovesCard(tx("vs_fallers", mapOf("b" to "${c.yearB}")), c.fallers, rising = false)
}

@Composable
private fun YearPicker(label: String, years: List<Int>, selected: Int, onPick: (Int) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(years.sortedDescending()) { y -> M3Chip(label = "$y", selected = y == selected, onSelected = { onPick(y) }) }
        }
    }
}

@Composable
private fun SimilarityCard(c: SelfCompare) {
    val s = MaterialTheme.colorScheme
    val verdict = when {
        c.similarity >= 80 -> "vs_sim_3"
        c.similarity >= 60 -> "vs_sim_2"
        c.similarity >= 35 -> "vs_sim_1"
        else -> "vs_sim_0"
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(s.primaryContainer).padding(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(s.primary), contentAlignment = Alignment.Center) {
            Text("${c.similarity}%", color = s.onPrimary, fontWeight = FontWeight.Black, fontSize = 24.sp)
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(tx(verdict), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = s.onPrimaryContainer)
            Spacer(Modifier.height(4.dp))
            Text(
                tx("vs_sim_sub", mapOf("a" to "${c.yearA}", "b" to "${c.yearB}")),
                style = MaterialTheme.typography.bodySmall, color = s.onPrimaryContainer.copy(alpha = 0.8f),
            )
        }
    }
}

@Composable
private fun StatsCard(c: SelfCompare) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(s.surfaceContainerLow).padding(16.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
            Spacer(Modifier.weight(1.4f))
            Text("${c.yearA}", Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelLarge, color = s.onSurfaceVariant)
            Text("${c.yearB}", Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = s.primary)
        }
        StatRow(tx("vs_plays"), c.playsA.toDouble(), c.playsB.toDouble()) { fmtCompact(it.toInt()) }
        StatRow(tx("vs_artists"), c.artistsA.toDouble(), c.artistsB.toDouble()) { fmtCompact(it.toInt()) }
        StatRow(tx("vs_new_artists"), c.newA.toDouble(), c.newB.toDouble()) { fmtCompact(it.toInt()) }
        StatRow(tx("vs_top10"), c.top10ShareA * 100, c.top10ShareB * 100) { "${fmtPercent(it)} %" }
    }
}

@Composable
private fun StatRow(label: String, a: Double, b: Double, fmt: (Double) -> String) {
    val s = MaterialTheme.colorScheme
    val up = b > a
    val same = a == b
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1.4f), style = MaterialTheme.typography.bodyMedium)
        Text(fmt(a), Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
        Text(
            fmt(b) + if (same) "" else if (up) " ↑" else " ↓",
            Modifier.weight(1f), textAlign = TextAlign.End, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold,
            color = if (same) s.onSurface else if (up) s.primary else s.tertiary,
        )
    }
}

@Composable
private fun TopSideBySide(c: SelfCompare) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(s.surfaceContainerLow).padding(16.dp)) {
        Text(tx("vs_top"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TopColumn("${c.yearA}", c.topA.take(5), c.topB, Modifier.weight(1f), s.onSurfaceVariant)
            TopColumn("${c.yearB}", c.topB.take(5), c.topA, Modifier.weight(1f), s.primary)
        }
    }
}

@Composable
private fun TopColumn(title: String, list: List<ArtistPlays>, other: List<ArtistPlays>, modifier: Modifier, accent: Color) {
    val s = MaterialTheme.colorScheme
    val otherNames = other.take(10).map { it.name.lowercase() }.toSet()
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = accent)
        Spacer(Modifier.height(6.dp))
        for ((i, a) in list.withIndex()) {
            // A name also in the other year's top 10 is marked: what stayed
            val kept = a.name.lowercase() in otherNames
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .m3Clickable(onClick = { DetailLauncher.open("artists", a.name, "") }, shape = RoundedCornerShape(12.dp))
                    .padding(vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${i + 1}", Modifier.width(18.dp), style = MaterialTheme.typography.labelMedium, color = s.onSurfaceVariant)
                Text(
                    a.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.bodyMedium, fontWeight = if (kept) FontWeight.Bold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
private fun MovesCard(title: String, moves: List<ArtistMove>, rising: Boolean) {
    val s = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(s.surfaceContainerLow).padding(16.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(bottom = 8.dp))
        if (moves.isEmpty()) {
            Text(tx("vs_no_moves"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
            return@Column
        }
        for (m in moves) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .m3Clickable(onClick = { DetailLauncher.open("artists", m.name, "") }, shape = RoundedCornerShape(12.dp))
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(m.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                if (rising && m.before == 0) {
                    Text(
                        tx("vs_new_badge"), color = s.onTertiaryContainer, fontWeight = FontWeight.Bold, fontSize = 11.sp,
                        modifier = Modifier.padding(end = 8.dp).clip(RoundedCornerShape(50)).background(s.tertiaryContainer).padding(horizontal = 8.dp, vertical = 2.dp),
                    )
                }
                Text(
                    "${fmtCompact(m.before)} → ${fmtCompact(m.after)}",
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    color = if (rising) s.primary else s.tertiary,
                )
            }
        }
    }
}
