package com.sanobld.laststats.ui.screens.charts

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3LabelButton
import kotlinx.coroutines.delay

/** Set once the first reveal has played, so later visits show the cards at once. */
object ChartsEntrance {
    var played = false
}

/** "2026-03" becomes "03/26". Other text is returned as it is. */
fun monthShort(key: String): String {
    val m = Regex("^(\\d{4})-(\\d{1,2})").find(key) ?: return key
    return m.groupValues[2].padStart(2, '0') + "/" + m.groupValues[1].substring(2)
}

/** Background of a chart card. */
fun chartCardBg(s: ColorScheme, tint: Color? = null): Color =
    if (tint == null) s.surfaceContainerLow else tint.copy(alpha = 0.32f).compositeOver(s.surfaceContainerLow)

/** Soft diagonal wash and a hairline edge, as in the original. */
fun Modifier.chartCard(s: ColorScheme, tint: Color? = null): Modifier = this.then(Modifier.composed {
    // In a share picture the chart sits straight on the card: no frame inside the frame
    if (com.sanobld.laststats.ui.theme.LocalCapture.current) Modifier else Modifier.chartCardPlain(s, tint)
})

private fun Modifier.chartCardPlain(s: ColorScheme, tint: Color?): Modifier {
    val base = chartCardBg(s, tint)
    val top = s.primaryContainer.copy(alpha = 0.38f).compositeOver(base)
    val shape = RoundedCornerShape(32.dp)
    return this
        .clip(shape)
        .background(com.sanobld.laststats.ui.theme.decoBrush(base) { Brush.linearGradient(listOf(top, base)) })
        .border(1.dp, s.outlineVariant.copy(alpha = 0.35f), shape)
}

/** Five shades of the accent, then the outline colour. Light and dark themes use different lightness. */
// Tones of the accent in HCT: same hue at every step, and a grey theme stays grey (the old HSL
// version forced some saturation, which turned a black and white theme red)
@Suppress("UNUSED_PARAMETER")
fun themePalette(s: ColorScheme, dark: Boolean): List<Color> = com.sanobld.laststats.ui.theme.accentTones(s)

/** Black or white, whichever reads better on [c]. */
fun onColor(c: Color): Color {
    val lum = 0.299f * c.red + 0.587f * c.green + 0.114f * c.blue
    return if (lum < 0.5f) Color.White else Color.Black
}

fun rgbToHsl(c: Color): Triple<Float, Float, Float> {
    val r = c.red
    val g = c.green
    val b = c.blue
    val mx = maxOf(r, g, b)
    val mn = minOf(r, g, b)
    val l = (mx + mn) / 2f
    val d = mx - mn
    if (d == 0f) return Triple(0f, 0f, l)
    val s = if (l > 0.5f) d / (2f - mx - mn) else d / (mx + mn)
    val h = when (mx) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
        g -> ((b - r) / d + 2f) * 60f
        else -> ((r - g) / d + 4f) * 60f
    }
    return Triple(h, s, l)
}

fun hslToColor(h: Float, s: Float, l: Float): Color {
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val hp = (h % 360f) / 60f
    val x = c * (1f - kotlin.math.abs(hp % 2f - 1f))
    val (r1, g1, b1) = when {
        hp < 1f -> Triple(c, x, 0f)
        hp < 2f -> Triple(x, c, 0f)
        hp < 3f -> Triple(0f, c, x)
        hp < 4f -> Triple(0f, x, c)
        hp < 5f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    val m = l - c / 2f
    return Color(r1 + m, g1 + m, b1 + m)
}

/** Draws [text] around [o]: align 0 starts at o, 1 centres on o, 2 ends at o. Vertically centred. */
fun DrawScope.paintText(
    m: TextMeasurer, text: String, o: Offset, color: Color,
    size: Float = 10f, weight: FontWeight = FontWeight.SemiBold, align: Int = 1,
) {
    val r = m.measure(text, TextStyle(color = color, fontSize = size.sp, fontWeight = weight, fontFamily = com.sanobld.laststats.ui.theme.CanvasFont.family))
    val dx = when (align) {
        0 -> 0f
        1 -> -r.size.width / 2f
        else -> -r.size.width.toFloat()
    }
    drawText(r, topLeft = Offset(o.x + dx, o.y - r.size.height / 2f))
}

/** Fade and slide up, delayed by [index]. Plays once per app run. */
@Composable
fun ChartReveal(index: Int, content: @Composable () -> Unit) {
    val capture = com.sanobld.laststats.ui.theme.LocalCapture.current
    val progress = remember { Animatable(if (ChartsEntrance.played || capture) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (ChartsEntrance.played || capture) return@LaunchedEffect
        delay(55L * index.coerceIn(0, 12))
        if (index >= 7) {
            progress.animateTo(1f, tween(650))
            ChartsEntrance.played = true
        } else {
            progress.animateTo(1f, tween(650))
        }
    }
    Column(
        Modifier.graphicsLayer {
            alpha = progress.value
            translationY = (1f - progress.value) * 24.dp.toPx()
        },
    ) { content() }
}

/** Round icon and title of a chart. */
@Composable
fun ChartHead(title: String, icon: ImageVector) {
    val s = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        M3CookieBadge(color = s.primaryContainer, size = 40.dp) {
            Icon(icon, null, tint = s.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = s.primary)
    }
}

/** Title, optional subtitle and a chart, revealed in turn. */
@Composable
fun ChartSec(index: Int, title: String, icon: ImageVector, sub: String? = null, content: @Composable () -> Unit) {
    val s = MaterialTheme.colorScheme
    ChartReveal(index) {
        Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
            ChartHead(title, icon)
            if (sub != null) {
                Text(sub, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
            }
            Spacer(Modifier.size(12.dp))
            content()
        }
    }
}

/** Small pill with a label and a value. */
@Composable
fun ChipStat(label: String, value: String, bg: Color? = null, fg: Color? = null) {
    val s = MaterialTheme.colorScheme
    val f = fg ?: s.onSecondaryContainer
    Row(
        Modifier.clip(RoundedCornerShape(28.dp)).background(bg ?: s.secondaryContainer).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = f.copy(alpha = 0.75f), fontSize = 11.sp)
        Spacer(Modifier.width(6.dp))
        Text(value, style = MaterialTheme.typography.labelSmall, color = f, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
    }
}

/** Small coloured text pill. */
@Composable
fun PeakChip(label: String, color: Color, on: Color) {
    Text(
        label, Modifier.clip(RoundedCornerShape(28.dp)).background(color).padding(horizontal = 12.dp, vertical = 5.dp),
        style = MaterialTheme.typography.labelSmall, color = on, fontWeight = FontWeight.Bold,
    )
}

/** Shown when a period has no data. */
@Composable
fun EmptyYearCard() {
    val s = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().chartCard(s).padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.BarChart, null, tint = s.onSurfaceVariant.copy(alpha = 0.45f), modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(tx("ui_no_data_for_this_perio"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant.copy(alpha = 0.65f))
    }
}

/** Offers to download the history. */
@Composable
fun NoDataCard(year: Int, onLoad: () -> Unit, label: String? = null) {
    val s = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().chartCard(s).padding(horizontal = 20.dp, vertical = 24.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.CloudDownload, null, tint = s.primary, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(tx("ui_load_history_to_displa", mapOf("what" to (label ?: year.toString()))), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        M3LabelButton(label = tx("ui_load"), onClick = onLoad)
    }
}

/** Number text used by the charts: 12.3K style below a million. */
fun chartNum(n: Int): String = fmtCompact(n)
