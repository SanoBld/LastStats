package com.sanobld.laststats.ui.screens.charts

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.LocaleManager
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtPercent
import com.sanobld.laststats.core.platformCountryName
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.RootsService
import com.sanobld.laststats.domain.Decades
import com.sanobld.laststats.domain.Origins
import com.sanobld.laststats.ui.theme.isDarkColor
import com.sanobld.laststats.ui.theme.m3Clickable

/** Name of a country in the app language, the ISO code when the system does not know it. */
internal fun countryLabel(code: String): String =
    runCatching { platformCountryName(code, LocaleManager.code.value) }.getOrNull() ?: code

// ── Where your artists come from ────────────────────────────────────────────

/**
 * Countries of the top artists (MusicBrainz): one bar per country, the share of the plays. Tap a country to see
 * its artists. [share] is the picture for the share sheet: no tap, the first country is shown.
 */
@Composable
internal fun OriginsCard(o: Origins, share: Boolean = false) {
    val s = MaterialTheme.colorScheme
    val pal = themePalette(s, isDarkColor(s.surface))
    val p = rememberReveal(900, o)
    val known = o.known.coerceAtLeast(1)
    var sel by remember(o) { mutableStateOf(0) }
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(18.dp)) {
        // The headline: how many countries, and the first one
        val first = o.countries.first()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(s.primary), contentAlignment = Alignment.Center) {
                Text(RootsService.flag(first.code).ifEmpty { first.code }, fontSize = 26.sp, color = s.onPrimary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    countryLabel(first.code), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black, color = s.primary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    tx("ins_origins_headline", mapOf("p" to fmtPercent(first.plays * 100.0 / known))),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2,
                )
            }
            Text(
                tx("ins_origins_count", mapOf("n" to "${o.countries.size}")),
                Modifier.clip(RoundedCornerShape(14.dp)).background(s.surfaceContainerHighest).padding(horizontal = 10.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant, maxLines = 1,
            )
        }
        Spacer(Modifier.height(16.dp))
        // One row per country: flag, name, bar, share
        for ((i, c) in o.countries.withIndex()) {
            val ratio = c.plays.toFloat() / known
            val isCur = !share && i == sel
            val color = pal.getOrElse(i % pal.size.coerceAtLeast(1)) { s.primary }
            val bar by animateColorAsState(if (isCur) s.tertiary else color, tween(220), label = "originBar")
            val row = Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(14.dp))
            Row(
                (if (share) row else row.m3Clickable(onClick = { sel = i }, bounce = false))
                    .background(if (isCur) s.surface.copy(alpha = 0.55f) else s.surface.copy(alpha = 0f))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(RootsService.flag(c.code).ifEmpty { c.code }, Modifier.width(28.dp), fontSize = 18.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.width(8.dp))
                Text(
                    countryLabel(c.code), Modifier.width(96.dp), style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isCur) FontWeight.Black else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(s.surfaceContainerHighest)) {
                    Box(
                        Modifier.fillMaxHeight().fillMaxWidth((0.03f + 0.97f * ratio * p).coerceIn(0.03f, 1f))
                            .clip(RoundedCornerShape(6.dp)).background(Brush.horizontalGradient(listOf(bar.copy(alpha = 0.75f), bar))),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    "${fmtPercent(ratio * 100.0)} %", Modifier.width(48.dp), style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold, color = s.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1,
                )
            }
        }
        // The artists of the country picked
        val cur = o.countries.getOrNull(if (share) 0 else sel)
        if (cur != null) {
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                InfoPill(tx("ins_origins_cell", mapOf("c" to countryLabel(cur.code), "a" to cur.artists.take(3).joinToString(", "))))
            }
        }
        RootsNote(o.coverage, "ins_origins_src")
    }
}

// ── When your music came out ────────────────────────────────────────────────

/**
 * Plays of the top albums by decade of release (Deezer's catalogue), the oldest on the left. Tap a decade to read
 * it. [share] is the picture for the share sheet: no tap, the biggest decade is shown.
 */
@Composable
internal fun DecadesCard(d: Decades, share: Boolean = false) {
    val s = MaterialTheme.colorScheme
    val pal = themePalette(s, isDarkColor(s.surface))
    val p = rememberReveal(900, d)
    val buckets = d.decades
    val known = d.known.coerceAtLeast(1)
    var sel by remember(d) { mutableStateOf<Int?>(null) }
    val best = buckets.indices.maxByOrNull { buckets[it].plays } ?: 0
    val cur = sel ?: best
    fun name(decade: Int) = tx("ins_decade", mapOf("d" to (if (decade >= 2000) "$decade" else "${decade % 100}".padStart(2, '0'))))
    Column(Modifier.fillMaxWidth().chartCard(s, s.secondaryContainer).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(RoundedCornerShape(18.dp)).background(s.primary), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.History, null, Modifier.size(28.dp), tint = s.onPrimary)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name(buckets[best].decade), style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black, color = s.primary, maxLines = 1,
                )
                Text(
                    tx("ins_decades_headline", mapOf("p" to fmtPercent(buckets[best].plays * 100.0 / known))),
                    style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2,
                )
            }
            val median = d.medianYear
            if (median != null) {
                Text(
                    tx("ins_decades_median", mapOf("y" to "$median")),
                    Modifier.clip(RoundedCornerShape(14.dp)).background(s.surfaceContainerHighest).padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = s.onSurfaceVariant, maxLines = 1,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        val maxV = buckets.maxOf { it.plays }.coerceAtLeast(1)
        Row(Modifier.fillMaxWidth().height(120.dp), verticalAlignment = Alignment.Bottom) {
            for ((i, b) in buckets.withIndex()) {
                val ratio = b.plays.toFloat() / maxV
                val isCur = i == cur
                val tone = pal.getOrElse(i % pal.size.coerceAtLeast(1)) { s.primary }
                val col = Modifier.weight(1f).fillMaxHeight().selPop(!share && sel == i, 1.06f, androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f))
                Column(
                    if (share) col else col.m3Clickable(onClick = { sel = if (sel == i) null else i }, bounce = false),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom,
                ) {
                    val top by animateColorAsState(if (isCur) s.tertiary else tone.copy(alpha = 0.5f + 0.5f * ratio), tween(220), label = "decTop")
                    val bottom by animateColorAsState(if (isCur) s.tertiary.copy(alpha = 0.7f) else tone.copy(alpha = 0.25f + 0.3f * ratio), tween(220), label = "decBottom")
                    Box(
                        Modifier.padding(horizontal = 4.dp).fillMaxWidth()
                            .fillMaxHeight((0.05f + 0.95f * ratio * p).coerceIn(0.05f, 1f))
                            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp, bottomStart = 4.dp, bottomEnd = 4.dp))
                            .background(Brush.verticalGradient(listOf(top, bottom))),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            for ((i, b) in buckets.withIndex()) {
                val isCur = i == cur
                Text(
                    name(b.decade), Modifier.weight(1f), fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center,
                    color = if (isCur) s.tertiary else s.onSurfaceVariant, fontWeight = if (isCur) FontWeight.Black else FontWeight.SemiBold,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            InfoPill(tx("ins_decades_cell", mapOf("d" to name(buckets[cur].decade), "p" to fmtPercent(buckets[cur].plays * 100.0 / known), "n" to fmtCompact(buckets[cur].plays))))
        }
        RootsNote(d.coverage, "ins_decades_src")
    }
}

/** Where the figures come from, and how much of the listening they cover. */
@Composable
private fun RootsNote(coverage: Double, srcKey: String) {
    val s = MaterialTheme.colorScheme
    Spacer(Modifier.height(12.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.Info, null, Modifier.size(14.dp), tint = s.onSurfaceVariant)
        Spacer(Modifier.width(6.dp))
        Text(
            tx(srcKey, mapOf("p" to fmtPercent(coverage * 100.0))),
            style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, fontSize = 11.sp,
        )
    }
}

