package com.sanobld.laststats.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.min
import com.sanobld.laststats.ui.theme.CookieShape

/** The LastStats logo (three bars and a dot), drawn from the same geometry as the SVG. */
@Composable
fun AppLogo(size: Dp = 24.dp, color: Color = MaterialTheme.colorScheme.onSurface, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val u = this.size.width / 1024f
        fun bar(x: Float, y: Float, w: Float, h: Float) {
            drawRoundRect(color, Offset(x * u, y * u), Size(w * u, h * u), CornerRadius(36f * u, 36f * u))
        }
        bar(349f, 374f, 72f, 290f)
        bar(476f, 299f, 72f, 440f)
        bar(603f, 399f, 72f, 240f)
        drawCircle(color, 48f * u, Offset(512f * u, 843f * u))
    }
}

/** Soft decorative cookie shape for card corners. */
@Composable
fun ShareBlob(size: Dp, color: Color, modifier: Modifier = Modifier, lobes: Int = 8, amplitude: Float = 0.07f) {
    Box(modifier.size(size).background(color, CookieShape(lobes, amplitude)))
}

/** Small corner mark: "LastStats" and the logo. Put it bottom right or top left. */
@Composable
fun ShareMark(color: Color, modifier: Modifier = Modifier, k: Float = 1.15f) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text("LastStats", color = color, fontSize = (11f * k).sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Spacer(Modifier.width((5f * k).dp))
        // The logo has wide empty side margins: keep only 40 % of its width so the gap stays small
        val logoSize = (30f * k).dp
        Box(
            Modifier.layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                val w = (p.width * 0.4f).toInt()
                layout(w, p.height) { p.place(-(p.width - w) / 2, 0) }
            },
        ) { AppLogo(logoSize, color) }
    }
}

/** Rank number inside a cookie shape. */
@Composable
fun ShareRank(n: Int, modifier: Modifier = Modifier, size: Dp = 26.dp) {
    val s = MaterialTheme.colorScheme
    val first = n == 1
    Box(
        modifier.size(size).background(if (first) s.primary else s.primaryContainer, CookieShape(8, 0.07f)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$n",
            fontSize = (size.value * 0.5f).sp,
            fontWeight = FontWeight.Black,
            color = if (first) s.onPrimary else s.onPrimaryContainer,
            maxLines = 1,
        )
    }
}

/** Section label (like "ARTISTS") with a small shape in front. */
@Composable
fun ShareLabel(text: String, modifier: Modifier = Modifier, k: Float = 1f) {
    val s = MaterialTheme.colorScheme
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        ShareBlob((12f * k).dp, s.primary, lobes = 6, amplitude = 0.18f)
        Spacer(Modifier.width((8f * k).dp))
        Text(
            text.uppercase(),
            color = s.primary,
            fontSize = (11f * k).sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.8.sp,
            maxLines = 1,
        )
    }
}

/** Stat tile: big value and a small label. */
@Composable
fun ShareTile(label: String, value: String, modifier: Modifier = Modifier, k: Float = 1f) {
    val s = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape((18f * k).dp))
            .background(s.primaryContainer.copy(alpha = 0.7f))
            .padding(vertical = (6f * k).dp, horizontal = (6f * k).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        // Tight line heights: the number and its label always fit in the tile
        Text(
            value,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = s.onPrimaryContainer,
            fontSize = (18f * k).sp,
            lineHeight = (20f * k).sp,
            fontWeight = FontWeight.Black,
        )
        Spacer(Modifier.height((2f * k).dp))
        // One line only: the label gets smaller to fit the tile
        FitLabel(label, s.onPrimaryContainer.copy(alpha = 0.8f), 10f * k)
    }
}

/** One-line text that shrinks until it fits its width. */
@Composable
private fun FitLabel(text: String, color: Color, sizeSp: Float) {
    var size = sizeSp
    androidx.compose.foundation.layout.BoxWithConstraints {
        // Rough estimate: a glyph is about 0.55 of the font size wide
        val avail = maxWidth.value
        val need = text.length * sizeSp * 0.55f
        if (need > avail && avail > 0f) size = (sizeSp * avail / need).coerceAtLeast(sizeSp * 0.5f)
        Text(
            text,
            maxLines = 1,
            softWrap = false,
            textAlign = TextAlign.Center,
            color = color,
            fontSize = size.sp,
            lineHeight = (size * 1.15f).sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// ── Share cards: one look for every shared picture (same as the year recap cards) ─────────────

/** Size of every share card, in dp. Drawn at density 3, it gives a 1080 x 1920 picture (a story). */
val ShareCardWidth: Dp = 360.dp
val ShareCardHeight: Dp = 640.dp

/** Soft text colour of the share cards: the text colour pulled towards the accent. */
fun shareSoft(s: ColorScheme): Color = lerp(s.onPrimaryContainer, s.primary, 0.55f)

/** Names on the share cards: the text colour pulled towards the accent colour. */
fun shareName(s: ColorScheme): Color = lerp(s.onSurface, s.primary, 0.55f)

/**
 * Frame of a share picture, 360 x 640 dp (9:16). Same family as the year recap cards: flat tinted
 * background, soft Material shapes, the name small and the title big at the top, the logo at the bottom.
 * [cover] puts a picture in a band at the top that fades into the card; the header is then written in white.
 * [content] gets the room left in the middle: it is centred, and made smaller only when it is too tall.
 */
@Composable
fun ShareCardFrame(
    width: Dp = ShareCardWidth,
    title: String,
    footer: String,
    modifier: Modifier = Modifier,
    badge: String? = null,
    accent: Color? = null,
    solid: Boolean = true,
    /** Where the data and pictures come from, written small at the bottom (as in the original app). */
    sources: String = "",
    /** Small line above the title (usually the name of the person). */
    kicker: String = "",
    /** Picture of the top band, or empty for none. */
    cover: String = "",
    /**
     * Charts: the card takes the height of what it shows (at least 4:5) instead of the story format,
     * so a short chart never floats in an empty card.
     */
    flexible: Boolean = false,
    /** The content gets exactly the room left (it can then share it out with weights). */
    fillContent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val s = MaterialTheme.colorScheme
    val tone = accent ?: s.primary
    val onCover = cover.isNotEmpty()
    val band = 150.dp
    val frame = if (flexible) {
        modifier.width(ShareCardWidth).heightIn(min = ShareCardWidth * 1.25f)
    } else {
        modifier.size(ShareCardWidth, ShareCardHeight)
    }
    Box(frame.clip(RoundedCornerShape(28.dp)).background(shareSolidColor(s))) {
        if (onCover) ShareCoverBand(cover, band)
        // Soft shapes, placed like on the recap cards
        if (!onCover) {
            ShareBlob(200.dp, s.primary.copy(alpha = 0.10f), Modifier.align(Alignment.TopEnd).offset(x = 60.dp, y = (-60).dp))
        }
        ShareBlob(170.dp, s.tertiary.copy(alpha = 0.08f), Modifier.align(Alignment.BottomStart).offset(x = (-80).dp, y = (-90).dp), lobes = 12)
        ShareBlob(190.dp, s.secondary.copy(alpha = 0.09f), Modifier.align(Alignment.TopEnd).offset(x = 75.dp, y = 250.dp), lobes = 6, amplitude = 0.14f)
        ShareBlob(240.dp, s.primary.copy(alpha = 0.08f), Modifier.align(Alignment.BottomEnd).offset(x = 55.dp, y = 80.dp), lobes = 10, amplitude = 0.09f)
        val c1 = if (onCover) Color.White.copy(alpha = 0.9f) else shareSoft(s)
        val c2 = if (onCover) Color.White else s.onSurface
        Column(
            (if (flexible) Modifier.fillMaxWidth().heightIn(min = ShareCardWidth * 1.25f) else Modifier.fillMaxSize())
                .padding(start = 14.dp, top = 26.dp, end = 14.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (flexible) Arrangement.SpaceBetween else Arrangement.Top,
        ) {
          Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!badge.isNullOrEmpty()) {
                val badgeBg = if (onCover) Color.White.copy(alpha = 0.22f) else if (accent == null) s.primaryContainer else tone
                val badgeFg = if (onCover) Color.White else if (accent == null) s.onPrimaryContainer else if (tone.luminance() < 0.5f) Color.White else Color.Black
                Box(Modifier.clip(RoundedCornerShape(50)).background(badgeBg).padding(horizontal = 10.dp, vertical = 3.dp)) {
                    Text(badge, color = badgeFg, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, lineHeight = 13.sp)
                }
                Spacer(Modifier.height(6.dp))
            }
            if (kicker.isNotEmpty()) {
                Text(kicker, color = c1, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                Spacer(Modifier.height(2.dp))
            }
            ShareFitLine(title, c2, 24f, FontWeight.Black, Modifier.fillMaxWidth().height(29.dp), center = true)
            if (footer.isNotEmpty()) {
                Text(
                    footer, color = c1, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, lineHeight = 16.sp,
                )
            }
            Spacer(Modifier.height(if (onCover) 22.dp else 12.dp))
          }
            when {
                flexible -> Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) { content() }
                fillContent -> BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val room = maxHeight
                    CompositionLocalProvider(LocalShareRoom provides room) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
                    }
                }
                else -> ShareFit(Modifier.weight(1f).fillMaxWidth(), fill = true) { content() }
            }
          Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(8.dp))
            if (sources.isNotEmpty()) {
                Text(
                    sources, color = shareSoft(s).copy(alpha = 0.75f), fontSize = 9.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 2, textAlign = TextAlign.Center, lineHeight = 11.sp,
                )
                Spacer(Modifier.height(2.dp))
            }
            ShareMark(shareSoft(s).copy(alpha = 0.7f))
          }
        }
    }
}

/** Picture band at the top of a share card, fading into the card colour, darker at the top for the header. */
@Composable
private fun BoxScope.ShareCoverBand(url: String, height: Dp) {
    val state = rememberNetImage(url, 1200)
    if (state !is NetImageState.Ready) return
    Box(Modifier.align(Alignment.TopStart).fillMaxWidth().height(height)) {
        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(listOf(Color(0xE6000000), Color.Transparent)), blendMode = BlendMode.DstIn)
                }
                .clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
            Image(state.bitmap, null, Modifier.requiredSize(ShareCardWidth, ShareCardWidth), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x80000000), Color.Transparent))))
    }
}

/** Height of the room a share card gives its content, or null outside a share card. Big drawings fit it. */
val LocalShareRoom = androidx.compose.runtime.staticCompositionLocalOf<Dp?> { null }

/**
 * Lays [content] out at the full width, centred in the room ([fill]: at least as tall as the room).
 * When it is too tall, it is not shrunk as one block (that left empty bands on the sides): it is laid out
 * again with everything a little smaller, so it still fills the width. Only what still does not fit is scaled.
 */
@Composable
fun ShareFit(modifier: Modifier = Modifier, fill: Boolean = false, content: @Composable () -> Unit) {
    val dens = LocalDensity.current
    // Chosen once, at the first layout: 1 = as is, below 1 = laid out again smaller
    val chosen = remember { floatArrayOf(-1f) }
    SubcomposeLayout(modifier) { c ->
        val w = c.maxWidth
        val bounded = c.hasBoundedHeight
        val h = if (bounded) c.maxHeight else Constraints.Infinity
        fun measureAt(key: String, k: Float): androidx.compose.ui.layout.Placeable {
            val d = Density(dens.density * k, dens.fontScale)
            val roomDp = if (bounded) (h / d.density).dp else null
            val m = subcompose(key) {
                CompositionLocalProvider(LocalDensity provides d, LocalShareRoom provides roomDp) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { content() }
                }
            }
            val minH = if (fill && bounded) h else 0
            return m.first().measure(Constraints(minWidth = w, maxWidth = w, minHeight = minH, maxHeight = Constraints.Infinity))
        }
        var k = chosen[0]
        val p = if (k < 0f) {
            val probe = measureAt("fit1", 1f)
            k = if (bounded && probe.height > h) (h.toFloat() / probe.height).coerceIn(0.6f, 1f) else 1f
            chosen[0] = k
            if (k >= 1f) probe else measureAt("fit2", k)
        } else {
            measureAt(if (k >= 1f) "fit1" else "fit2", k)
        }
        val outH = if (bounded) h else p.height
        val scale = if (p.height > outH && p.height > 0) outH.toFloat() / p.height else 1f
        layout(w, outH) {
            p.placeWithLayer((w - p.width) / 2, (outH - p.height) / 2) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin.Center
            }
        }
    }
}

/** One line of text that gets smaller until it fits its width. */
@Composable
fun ShareFitLine(text: String, color: Color, maxSize: Float, weight: FontWeight, modifier: Modifier = Modifier, center: Boolean = false) {
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current
    BoxWithConstraints(modifier, contentAlignment = if (center) Alignment.Center else Alignment.CenterStart) {
        val maxPx = constraints.maxWidth
        val size = remember(text, maxPx, base) {
            var sz = maxSize
            while (sz > 8f) {
                val w = measurer.measure(AnnotatedString(text), base.copy(fontSize = sz.sp, fontWeight = weight), maxLines = 1, softWrap = false).size.width
                if (w <= maxPx) break
                sz -= 0.5f
            }
            sz
        }
        Text(text, color = color, fontSize = size.sp, fontWeight = weight, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, lineHeight = (size * 1.1f).sp)
    }
}

/** A number (or a name) with its label, in a rounded tile, as on the recap cards. */
@Composable
fun ShareStat(label: String, value: String, modifier: Modifier = Modifier, small: Boolean = false) {
    val s = MaterialTheme.colorScheme
    Column(
        modifier.height(62.dp).clip(RoundedCornerShape(18.dp)).background(s.primaryContainer.copy(alpha = 0.55f)).padding(horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            value, color = s.primary, fontSize = if (small) 15.sp else 21.sp, fontWeight = FontWeight.Black,
            maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = if (small) 18.sp else 23.sp,
        )
        Text(label, color = shareSoft(s), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

/** Ranked line of a share card: rank, picture, name, second line, number. All rows the same height. */
@Composable
fun ShareRow(rank: Int, name: String, sub: String, value: String, modifier: Modifier = Modifier, picture: (@Composable () -> Unit)? = null) {
    val s = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth().padding(vertical = 3.dp).height(52.dp).clip(RoundedCornerShape(18.dp))
            .background(s.primaryContainer.copy(alpha = 0.55f)).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (rank > 0) {
            Text("$rank", color = s.primary, fontSize = 18.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(24.dp), textAlign = TextAlign.Center)
            Spacer(Modifier.width(6.dp))
        }
        if (picture != null) {
            picture()
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(name, color = shareName(s), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
            if (sub.isNotEmpty()) {
                Text(sub, color = shareSoft(s), fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
            }
        }
        if (value.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Text(value, color = s.primary, fontSize = 13.sp, fontWeight = FontWeight.Black, maxLines = 1)
        }
    }
}

/** Short list in a rounded tile: a small label, then the rank and the name of each line. */
@Composable
fun ShareTopTile(label: String, names: List<String>, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(s.primaryContainer.copy(alpha = 0.55f)).padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(label, color = shareSoft(s), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Spacer(Modifier.height(3.dp))
        names.take(5).forEachIndexed { i, n ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}", color = s.primary, fontSize = 13.sp, fontWeight = FontWeight.Black, modifier = Modifier.width(14.dp), lineHeight = 17.sp)
                Text(n, color = shareName(s), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
            }
        }
    }
}

/**
 * Draws a share card at 1080 x 1920 pixels (360 x 640 dp at density 3), waits for its pictures,
 * turns it into a PNG and opens the share menu. The card is shown small on screen while this runs.
 */
@Composable
fun ShareCaptureDialog(fileName: String, onDone: () -> Unit, text: String? = null, content: @Composable () -> Unit) {
    val wait = remember { ShareWait() }
    val layer = rememberGraphicsLayer()
    LaunchedEffect(Unit) {
        wait.awaitReady(10_000)
        try {
            if (wait.missing > 0) throw IllegalStateException("share card incomplete")
            val bmp = layer.toImageBitmap()
            val sent = com.sanobld.laststats.system.AppShare.shareBytes(fileName, com.sanobld.laststats.core.encodePng(bmp), text = text, mime = "image/png")
            // On a computer the picture goes to Downloads and the text to the clipboard: say so
            if (sent && !text.isNullOrEmpty() && com.sanobld.laststats.core.PlatformCaps.name == "desktop") {
                M3Overlay.toast(com.sanobld.laststats.core.tx("share_link_copied"))
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            M3Overlay.toast(com.sanobld.laststats.core.tx("yr_share_err"))
        }
        onDone()
    }
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, dismissOnBackPress = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CompositionLocalProvider(LocalDensity provides Density(3f, 1f)) {
                // The card is drawn at its real size (1080 px wide, as tall as it is) and shown smaller
                Box(
                    Modifier
                        .layout { m, c ->
                            val p = m.measure(Constraints(minWidth = 0, maxWidth = ShareCardWidth.roundToPx(), minHeight = 0, maxHeight = Constraints.Infinity))
                            val fit = min(c.maxWidth.toFloat() / p.width.coerceAtLeast(1), c.maxHeight.toFloat() / p.height.coerceAtLeast(1)) * 0.9f
                            layout(c.maxWidth, c.maxHeight) {
                                p.placeWithLayer((c.maxWidth - p.width) / 2, (c.maxHeight - p.height) / 2) {
                                    scaleX = fit
                                    scaleY = fit
                                    transformOrigin = TransformOrigin.Center
                                }
                            }
                        }
                        .drawWithContent {
                            layer.record { this@drawWithContent.drawContent() }
                            drawLayer(layer)
                        },
                ) {
                    ShareContent(wait) { content() }
                }
            }
        }
    }
}

/** Flat background colour of the poster style. */
fun shareSolidColor(s: ColorScheme): Color = s.primaryContainer.copy(alpha = 0.45f).compositeOver(s.surface)
