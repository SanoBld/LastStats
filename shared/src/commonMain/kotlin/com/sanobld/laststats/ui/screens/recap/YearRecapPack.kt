package com.sanobld.laststats.ui.screens.recap

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwipeRight
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.RankedEntry
import com.sanobld.laststats.ui.components.AppLogo
import com.sanobld.laststats.ui.theme.ImageShape
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.MaterialShapes
import com.sanobld.laststats.ui.theme.toShape
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// Collectible card pack of the year recap, ported from the original app (_YrPack in year_recap_fx.dart).

/** Packs opened during this visit of the year recap, so going back does not seal them again. */
internal object YrPackMemory {
    val opened = mutableStateMapOf<String, Boolean>()

    /** Index of the item shown big, per pack. */
    val picked = mutableStateMapOf<String, Int>()
}

private val EaseOutCubicP = CubicBezierEasing(0.215f, 0.61f, 0.355f, 1f)
private val EaseInCubicP = CubicBezierEasing(0.55f, 0.055f, 0.675f, 0.19f)
private val EaseInOutP = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private val EaseInOutCubicP = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)
private val EaseOutBackP = CubicBezierEasing(0.175f, 0.885f, 0.32f, 1.275f)

// Timeline of the opening (fractions of 5.6 s)
private const val TEAR_B = 0.10f
private const val DROP_A = 0.05f
private const val DROP_B = 0.22f
private const val CARD_LEN = 0.12f
private const val BIG_A = 0.50f
private const val BIG_B = 0.60f
private const val FLIP_A = 0.86f
private const val FLIP_B = 0.95f
private fun cardA(k: Int) = 0.17f + k * 0.08f

/** Keeps only the band [top]..[bottom] (fractions of the height) of what it clips. */
private class BandShape(val top: Float, val bottom: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density) =
        Outline.Rectangle(Rect(0f, size.height * top, size.width, size.height * bottom))
}

private fun lerpOff(a: Offset, b: Offset, t: Float) = Offset(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
private fun lerpRect(a: Rect, b: Rect, t: Float) = Rect(
    a.left + (b.left - a.left) * t, a.top + (b.top - a.top) * t,
    a.right + (b.right - a.right) * t, a.bottom + (b.bottom - a.bottom) * t,
)

/**
 * Collectible cards: a sealed pack holding the top 5. Slide a finger along its top (or tap it)
 * to tear it open; cards #5 to #2 are dealt face down and turn as they land, then #1 arrives,
 * trembles and flips. Tap a small card to bring it forward. [stats] gives the four lines of a card.
 */
@Composable
internal fun YrPack(
    key: String,
    year: Int,
    type: String,
    title: String,
    label: String,
    items: List<RankedEntry>,
    stats: (RankedEntry) -> List<Pair<String, String>>,
    onReveal: () -> Unit = {},
    onPick: (RankedEntry) -> Unit = {},
) {
    val s = MaterialTheme.colorScheme
    val pulse = LocalYrPulse.current
    val instant = LocalYrInstant.current
    val reduced = LocalReducedMotion.current
    // App vibrations (the phone vibrator), like everywhere else
    val buzz = com.sanobld.laststats.core.rememberHaptics()
    val hapticsOn = LocalYrHaptics.current
    val haptic: (com.sanobld.laststats.core.M3Haptic) -> Unit = { if (hapticsOn) buzz(it) }
    val scope = rememberCoroutineScope()
    val dens = LocalDensity.current
    val n = min(5, items.size)
    val small = max(0, n - 1)
    val startOpen = instant || YrPackMemory.opened[key] == true

    val t = remember(key) { Animatable(if (startOpen) 1f else 0f) }
    val swap = remember(key) { Animatable(1f) }
    val startSel = (YrPackMemory.picked[key] ?: 0).coerceIn(0, max(0, n - 1))
    var sel by remember(key) { mutableIntStateOf(startSel) }
    var prevSel by remember(key) { mutableIntStateOf(startSel) }
    var order by remember(key) { mutableStateOf((0 until n).filter { it != startSel }) }
    var prevOrder by remember(key) { mutableStateOf(order) }
    var cutA by remember(key) { mutableFloatStateOf(-1f) }
    var cutB by remember(key) { mutableFloatStateOf(-1f) }
    var cutStep by remember(key) { mutableIntStateOf(0) }

    // A light buzz each time a card lands, a strong one when #1 turns
    LaunchedEffect(key) {
        if (startOpen) return@LaunchedEffect
        var dealt = 0
        var revealed = false
        snapshotFlow { t.value }.collect { v ->
            while (dealt < small && v >= cardA(dealt) + CARD_LEN * 0.6f) {
                dealt++
                haptic(com.sanobld.laststats.core.M3Haptic.Selection)
            }
            if (!revealed && v >= (FLIP_A + FLIP_B) / 2) {
                revealed = true
                haptic(com.sanobld.laststats.core.M3Haptic.Heavy)
                // #1 turned: its song starts and confetti falls (as in the original app)
                com.sanobld.laststats.ui.components.showM3Confetti()
                onReveal()
            }
            if (v >= 1f) YrPackMemory.opened[key] = true
        }
    }

    fun openPack() {
        if (t.isRunning || t.value > 0f) return
        // Little tear and pop sound as the pack opens
        YrSound.packOpen()
        haptic(com.sanobld.laststats.core.M3Haptic.Heavy)
        scope.launch {
            if (reduced) t.snapTo(1f) else t.animateTo(1f, tween(5600, easing = LinearEasing))
        }
    }

    fun pick(slot: Int) {
        if (t.value < 1f || swap.isRunning || slot >= order.size) return
        val j = order[slot]
        prevSel = sel
        prevOrder = order
        order = order.toMutableList().also { it[slot] = sel }
        sel = j
        YrPackMemory.picked[key] = j
        haptic(com.sanobld.laststats.core.M3Haptic.Selection)
        onPick(items[j])
        scope.launch {
            if (reduced) swap.snapTo(1f) else {
                swap.snapTo(0f)
                swap.animateTo(1f, tween(620, easing = LinearEasing))
            }
        }
    }

    // In the share picture the slide has no fixed height (it is measured freely): give it one,
    // or the cards are laid out in an endless box and nothing shows
    BoxWithConstraints(if (instant) Modifier.fillMaxWidth().height(452.dp) else Modifier.fillMaxSize()) {
        val cw = maxWidth.value
        val ch = maxHeight.value
        val avail = max(200f, ch - if (instant) 0f else 12f)
        val w = min(cw - 40f, 360f)

        // Final layout: label, big card, then the row of the other four
        var gap = 12f
        var sw = (w - gap * 3) / 4
        var sh = sw * 1.42f
        var bw = w * 0.66f
        var bh = bw * 1.42f
        val labelH = 40f
        val rowGap = 22f
        val hintH = if (small > 0) 30f else 0f
        val need = labelH + bh + if (small > 0) rowGap + sh + hintH else 0f
        val k = min(1f, avail / need)
        bw *= k; bh *= k; sw *= k; sh *= k; gap *= k
        val top0 = (avail - need * k) / 2
        val big = Rect(Offset((cw - bw) / 2, top0 + labelH * k), Size(bw, bh))
        val rowW = small * sw + max(0, small - 1) * gap
        fun slot(i: Int) = Rect(Offset((cw - rowW) / 2 + i * (sw + gap), big.bottom + rowGap * k), Size(sw, sh))

        // Sealed pack
        val pw = min(w * 0.8f, avail * 0.66f / 1.42f)
        val ph = pw * 1.42f
        val pc = Offset(cw / 2, avail * 0.45f)
        val packRect = Rect(pc - Offset(pw / 2, ph / 2), Size(pw, ph))

        val v = t.value
        val sealed = v == 0f
        val tm = if (instant || reduced) 0f else pulse.time
        val cutP = if (cutA < 0f) 0f else ((cutB - cutA) / (pw * 0.82f)).coerceIn(0f, 1f)
        fun px(x: Float) = (x / dens.density - packRect.left).coerceIn(0f, pw)

        Box(
            Modifier.fillMaxSize()
                .pointerInput(key, sealed) {
                    if (!sealed) return@pointerInput
                    detectTapGestures { openPack() }
                }
                .pointerInput(key, sealed) {
                    if (!sealed) return@pointerInput
                    // Like a booster: slide a finger along the top of the pack to cut it open
                    detectHorizontalDragGestures(
                        onDragStart = { o ->
                            cutA = px(o.x)
                            cutB = cutA
                            cutStep = 0
                        },
                        onDragEnd = {
                            if (t.value == 0f) {
                                cutA = -1f
                                cutB = -1f
                                cutStep = 0
                            }
                        },
                        onDragCancel = {
                            cutA = -1f
                            cutB = -1f
                        },
                    ) { change, _ ->
                        if (cutA < 0f || t.value > 0f) return@detectHorizontalDragGestures
                        val x = px(change.position.x)
                        cutA = min(cutA, x)
                        cutB = max(cutB, x)
                        val p = ((cutB - cutA) / (pw * 0.82f)).coerceIn(0f, 1f)
                        val st = (p * 10).toInt()
                        if (st > cutStep) {
                            cutStep = st
                            haptic(com.sanobld.laststats.core.M3Haptic.Selection)
                        }
                        if (p >= 1f) openPack()
                    }
                },
        ) {
            // Slow lean of the big card, plus a kick on the beat
            val still = instant || reduced
            val tiltX = if (still) 0.35f else sin(tm * 0.7f) * 0.55f + pulse.beat * 0.15f
            val tiltY = if (still) -0.2f else cos(tm * 0.53f) * 0.4f
            val revealed = v >= (FLIP_A + FLIP_B) / 2

            // Label above the cards
            val la = yrIv(v, 0.15f, 0.3f)
            if (la > 0f) {
                Box(
                    Modifier.offset(0.dp, top0.dp).fillMaxWidth().height((labelH * k).dp).graphicsLayer { alpha = la },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label.uppercase(), color = yrSoft(s), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.2.sp)
                }
            }

            // Glow behind the big card, dancing once revealed
            val ga = yrIv(v, BIG_A, BIG_B)
            if (ga > 0f) {
                val gs = bw * 1.5f
                Box(
                    Modifier.offset((big.center.x - gs / 2).dp, (big.center.y - gs / 2).dp)
                        .graphicsLayer { alpha = ga * (0.5f + 0.5f * yrIv(v, BIG_B, FLIP_B)) },
                ) {
                    PulseBlob(gs.dp, s.primary.copy(alpha = 0.22f), MaterialShapes.SoftBurst)
                }
            }

            // The pack, until it has dropped away
            if (v < DROP_B) {
                val tear = EaseInCubicP.transform(yrIv(v, 0f, TEAR_B))
                val drop = EaseInCubicP.transform(yrIv(v, DROP_A, DROP_B))
                val idle = sealed && !instant
                val cp = if (v > 0f) 1f else cutP
                val cut = 0.12f
                // Body (below the tear line)
                Box(
                    Modifier.offset(packRect.left.dp, packRect.top.dp).size(pw.dp, ph.dp)
                        .graphicsLayer {
                            val bob = if (idle) sin(pulse.time * 1.6f) * 5f else 0f
                            translationY = (bob + drop * ch * 0.7f).dp.toPx()
                            alpha = 1f - drop
                            val sc = if (idle) 1f + 0.018f * pulse.beat else 1f
                            scaleX = sc
                            scaleY = sc
                            clip = true
                            shape = BandShape(cut, 1f)
                        },
                ) { PackFace(s, year, title, n, pw, ph) }
                // Top strip: moves and beats with the body (same centre), follows the finger, then tears off
                Box(
                    Modifier.offset(packRect.left.dp, packRect.top.dp).size(pw.dp, ph.dp)
                        .graphicsLayer {
                            val bob = if (idle) sin(pulse.time * 1.6f) * 5f else 0f
                            translationY = bob.dp.toPx()
                            val sc = if (idle) 1f + 0.018f * pulse.beat else 1f
                            scaleX = sc
                            scaleY = sc
                        },
                ) {
                    Box(
                        Modifier.fillMaxSize().graphicsLayer {
                            translationX = (tear * pw * 0.25f).dp.toPx()
                            translationY = (-tear * ch * 0.3f - cp * 5f).dp.toPx()
                            rotationZ = (-0.4f * tear - 0.05f * cp) * 180f / PI.toFloat()
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                            alpha = 1f - tear
                            clip = true
                            shape = BandShape(0f, cut)
                        },
                    ) { PackFace(s, year, title, n, pw, ph) }
                }
            }

            // Glowing cut following the finger along the tear line
            if (sealed && cutA >= 0f && cutB > cutA) {
                Box(
                    Modifier.offset((packRect.left + cutA).dp, (packRect.top + ph * 0.12f - 1.5f).dp)
                        .graphicsLayer { translationY = sin(pulse.time * 1.6f) * 5.dp.toPx() }
                        .size((cutB - cutA).dp, 3.dp)
                        .shadow(8.dp, RoundedCornerShape(2.dp), ambientColor = s.primary, spotColor = s.primary)
                        .background(Color.White, RoundedCornerShape(2.dp)),
                )
            }

            // Hint under the sealed pack
            if (sealed && !instant) {
                Column(
                    Modifier.offset(0.dp, (packRect.bottom + 18f).dp).fillMaxWidth().padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Rounded.SwipeRight, null, tint = s.primary,
                        modifier = Modifier.size(28.dp).graphicsLayer { translationX = sin(pulse.time * 2.6f) * 14.dp.toPx() },
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(tx("yr_pack_hint"), textAlign = TextAlign.Center, color = s.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (v < 1f) {
                // Cards #5 -> #2, dealt face down and turned face up as they land
                for (kx in 0 until small) {
                    val p = yrIv(v, cardA(kx), cardA(kx) + CARD_LEN)
                    if (p <= 0f) continue
                    val idx = small - kx
                    val dst = slot(idx - 1)
                    val ctr = lerpOff(pc, dst.center, EaseOutBackP.transform(p))
                    val scl = 0.6f + 0.4f * EaseOutCubicP.transform(p)
                    val ang = 180f * (1f - EaseInOutP.transform(yrIv(p, 0.35f, 1f)))
                    val rot = (1f - p) * 0.5f * (if (kx % 2 == 0) 1f else -1f) * 180f / PI.toFloat()
                    Box(
                        Modifier.offset((ctr.x - sw / 2).dp, (ctr.y - sh / 2).dp).size(sw.dp, sh.dp)
                            .graphicsLayer {
                                rotationZ = rot
                                scaleX = scl
                                scaleY = scl
                            },
                    ) {
                        FlipCard(ang, { SmallFace(s, type, items[idx], idx, sw, sh) }, { CardBack(s, sw, sh) })
                    }
                }
                // #1: arrives face down, trembles, flips
                if (ga > 0f && items.isNotEmpty()) {
                    val e = EaseOutCubicP.transform(ga)
                    val ctr = lerpOff(pc, big.center, e)
                    val sus = yrIv(v, BIG_B, FLIP_A)
                    val fl = yrIv(v, FLIP_A, FLIP_B)
                    val settle = yrIv(v, FLIP_B, 1f)
                    val shake = sin(sus * PI.toFloat() * 18f) * 0.045f * sus * (1f - fl) * 180f / PI.toFloat()
                    val scl = (0.45f + 0.55f * e) * (1f + 0.06f * sin(sus * PI.toFloat() * 5f) * (1f - fl)) *
                        (1f + 0.08f * sin(settle * PI.toFloat()))
                    val ang = 180f * (1f - EaseInOutCubicP.transform(fl))
                    Box(
                        Modifier.offset((ctr.x - bw / 2).dp, (ctr.y - bh / 2).dp).size(bw.dp, bh.dp)
                            .graphicsLayer {
                                rotationZ = shake
                                scaleX = scl
                                scaleY = scl
                            },
                    ) {
                        FlipCard(ang, { BigFace(s, type, items[0], 0, bw, bh, stats(items[0]), tiltX, tiltY) }, { CardBack(s, bw, bh) })
                    }
                }
            } else {
                // Collection laid out: big card + small ones, tap to swap
                val sv = swap.value
                val e = if (reduced) 1f else EaseInOutCubicP.transform(sv)
                val half = sv >= 0.5f
                fun posOf(j: Int, sl: Int, ord: List<Int>) = if (j == sl) big else slot(ord.indexOf(j).coerceAtLeast(0))
                val ids = (0 until n).filter { it != sel } + sel
                for (j in ids) {
                    val from = posOf(j, prevSel, prevOrder)
                    val to = posOf(j, sel, order)
                    val moving = from != to
                    val rect = lerpRect(from, to, e)
                    val isBig = if (moving) (if (half) j == sel else j == prevSel) else j == sel
                    // Edge-on half way: hides the switch between the big and the small layout
                    val turn = if (moving) sin(sv * PI.toFloat()) * 90f * 0.96f else 0f
                    val fw = if (isBig) bw else sw
                    val fh = if (isBig) bh else sh
                    val front = j == sel && !moving
                    Box(
                        Modifier.offset((rect.center.x - fw / 2).dp, (rect.center.y - fh / 2).dp).size(fw.dp, fh.dp)
                            .graphicsLayer {
                                cameraDistance = 14f * density
                                scaleX = rect.width / fw * (if (front && revealed && !still) 1f + 0.02f * pulse.beat else 1f)
                                scaleY = rect.height / fh * (if (front && revealed && !still) 1f + 0.02f * pulse.beat else 1f)
                                rotationY = turn + if (front) tiltX * 8f else 0f
                                rotationX = if (front) -tiltY * 6f else 0f
                            }
                            .then(
                                if (j == sel) Modifier
                                else Modifier.pointerInput(j, sel) { detectTapGestures { pick(order.indexOf(j)) } },
                            ),
                    ) {
                        if (isBig) BigFace(s, type, items[j], j, bw, bh, stats(items[j]), tiltX, tiltY)
                        else SmallFace(s, type, items[j], j, sw, sh)
                    }
                }
                if (small > 0 && !instant) {
                    Text(
                        tx("yr_card_tap"),
                        Modifier.offset(0.dp, (slot(0).bottom + 10f * k).dp).fillMaxWidth(),
                        textAlign = TextAlign.Center, color = yrSoft(s), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

/** dp value of a size computed from the card width, as a font size that renders at that height. */
@Composable
private fun Float.fsp(): TextUnit = (this / LocalDensity.current.fontScale).sp

/** 3D flip: 0 = face up, 180 = face down. The face stays built (hidden) so its picture is loaded before it turns. */
@Composable
private fun FlipCard(angle: Float, front: @Composable () -> Unit, back: @Composable () -> Unit) {
    val showBack = angle > 90f
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                cameraDistance = 14f * density
                rotationY = angle
                alpha = if (showBack) 0f else 1f
            },
        ) { front() }
        if (showBack) {
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    cameraDistance = 14f * density
                    rotationY = angle - 180f
                },
            ) { back() }
        }
    }
}

/** Rank in a small cookie (same badge on the big and the small cards). */
@Composable
private fun RankBadge(rank: Int, size: Float, s: ColorScheme, strong: Boolean = true) {
    val shape = remember { MaterialShapes.Cookie9.toShape() }
    Box(
        Modifier.size(size.dp).clip(shape).background(if (strong) s.primary else s.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "$rank", color = if (strong) s.onPrimary else s.onSecondaryContainer,
            fontSize = (size * 0.5f).fsp(), fontWeight = FontWeight.Black, lineHeight = (size * 0.5f).fsp(),
        )
    }
}

/** Picture in its Material shape, with a ring of the accent colour. */
@Composable
private fun Ringed(r: RankedEntry, type: String, shapeIdx: Int, size: Float, ring: Color, gap: Color) {
    Box(Modifier.size(size.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.fillMaxSize().clip(ImageShape(shapeIdx)).background(ring))
        Box(Modifier.size((size * 0.93f).dp).clip(ImageShape(shapeIdx)).background(gap))
        Box(Modifier.size((size * 0.86f).dp).clip(ImageShape(shapeIdx))) {
            YrImg(r.name, if (type == "artists") "" else r.artist, type, (size * 0.86f).dp, shapeIndex = shapeIdx)
        }
    }
}

private fun rarity(rank: Int) = tx(if (rank == 1) "yr_rar_1" else if (rank <= 3) "yr_rar_2" else "yr_rar_3")

private fun shapeOf(idx: Int) = if (idx == 0) 2 else (idx * 3 + 1) % 7

/** Big card: rank and rarity, picture with its ring, name, then the stats on an inner tonal panel. */
@Composable
private fun BigFace(s: ColorScheme, type: String, r: RankedEntry, idx: Int, w: Float, h: Float, st: List<Pair<String, String>>, tiltX: Float, tiltY: Float) {
    val rank = idx + 1
    val rad = w * 0.12f
    val pad = w * 0.065f
    val shape = RoundedCornerShape(rad.dp)
    val fg = s.onSurface
    val soft = s.onSurfaceVariant
    @Composable
    fun Stat(label: String, value: String, mod: Modifier) {
        Column(mod) {
            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis, color = soft, fontSize = (w * 0.04f).fsp(), fontWeight = FontWeight.Bold)
            Text(value, maxLines = 1, overflow = TextOverflow.Ellipsis, color = fg, fontSize = (w * 0.058f).fsp(), fontWeight = FontWeight.Black)
        }
    }
    Box(
        Modifier.size(w.dp, h.dp)
            .shadow(16.dp, shape, ambientColor = s.primary, spotColor = Color.Black)
            .clip(shape)
            .background(com.sanobld.laststats.ui.theme.decoBrush(s.primaryContainer) { Brush.verticalGradient(listOf(s.primaryContainer, lerp(s.primaryContainer, s.surfaceContainerHigh, 0.7f))) })
            .border(1.5.dp, s.primary.copy(alpha = if (rank == 1) 0.7f else 0.35f), shape)
            // Foil catching the light, leaning with the card
            .drawWithContent {
                drawContent()
                val cx = size.width * (0.5f + tiltX * 0.6f)
                val cy = size.height * (0.5f + tiltY * 0.6f)
                drawRect(
                    com.sanobld.laststats.ui.theme.decoBrush(Color.Transparent) { Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = if (rank == 1) 0.22f else 0.14f), Color.Transparent),
                        start = Offset(cx - size.width * 0.5f, cy - size.height * 0.5f),
                        end = Offset(cx + size.width * 0.5f, cy + size.height * 0.5f),
                    ) },
                )
            },
    ) {
        Column(Modifier.fillMaxSize().padding(pad.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                RankBadge(rank, w * 0.13f, s)
                Spacer(Modifier.weight(1f))
                Text(
                    rarity(rank),
                    Modifier.clip(CircleShape).background(s.secondaryContainer).padding(horizontal = (w * 0.04f).dp, vertical = (w * 0.015f).dp),
                    color = s.onSecondaryContainer, fontSize = (w * 0.042f).fsp(), fontWeight = FontWeight.ExtraBold,
                )
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val sz = max(10f, min(maxHeight.value * 0.92f, w * 0.58f))
                Ringed(r, type, shapeOf(idx), sz, s.primary, s.primaryContainer)
            }
            Text(
                r.name, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                color = fg, fontSize = (w * if (r.name.length > 16) 0.075f else 0.1f).fsp(), fontWeight = FontWeight.Black,
            )
            if (r.artist.isNotEmpty() && type != "artists") {
                Text(r.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = soft, fontSize = (w * 0.055f).fsp(), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height((w * 0.04f).dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape((w * 0.06f).dp))
                    .background(s.surfaceContainerLowest.copy(alpha = 0.55f))
                    .padding(horizontal = (w * 0.045f).dp, vertical = (w * 0.035f).dp),
            ) {
                for (row in 0 until 2) {
                    if (row * 2 >= st.size) break
                    if (row > 0) Spacer(Modifier.height((w * 0.03f).dp))
                    Row(Modifier.fillMaxWidth()) {
                        Stat(st[row * 2].first, st[row * 2].second, Modifier.weight(1f))
                        Spacer(Modifier.width((w * 0.04f).dp))
                        if (row * 2 + 1 < st.size) Stat(st[row * 2 + 1].first, st[row * 2 + 1].second, Modifier.weight(1f))
                        else Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Small card: same family as the big one (tonal surface, rank badge, picture in its shape, name). */
@Composable
private fun SmallFace(s: ColorScheme, type: String, r: RankedEntry, idx: Int, w: Float, h: Float) {
    val rank = idx + 1
    val shape = RoundedCornerShape((w * 0.2f).dp)
    Column(
        Modifier.size(w.dp, h.dp)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(s.surfaceContainerHigh)
            .border(1.dp, s.outlineVariant.copy(alpha = 0.6f), shape)
            .padding(start = (w * 0.08f).dp, top = (w * 0.08f).dp, end = (w * 0.08f).dp, bottom = (w * 0.1f).dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth()) { RankBadge(rank, w * 0.26f, s, strong = rank == 1) }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            val sz = max(8f, min(maxHeight.value, w * 0.74f))
            Ringed(r, type, shapeOf(idx), sz, if (rank == 1) s.primary else s.secondaryContainer, s.surfaceContainerHigh)
        }
        Spacer(Modifier.height((w * 0.04f).dp))
        Text(
            r.name, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            color = s.onSurface, fontSize = (w * 0.13f).fsp(), fontWeight = FontWeight.Black, modifier = Modifier.fillMaxWidth(),
        )
        Text(rarity(rank), maxLines = 1, overflow = TextOverflow.Ellipsis, color = s.onSurfaceVariant, fontSize = (w * 0.095f).fsp(), fontWeight = FontWeight.Bold)
    }
}

/** Back of a card: accent gradient, the logo in a cookie. */
@Composable
private fun CardBack(s: ColorScheme, w: Float, h: Float) {
    val shape = RoundedCornerShape((w * 0.11f).dp)
    val cookie = remember { MaterialShapes.Cookie9.toShape() }
    Box(
        Modifier.size(w.dp, h.dp)
            .shadow(8.dp, shape)
            .clip(shape)
            .background(com.sanobld.laststats.ui.theme.decoBrush(s.primary) { Brush.linearGradient(listOf(s.primary, s.tertiary)) })
            .border(max(1.5f, w * 0.02f).dp, s.onPrimary.copy(alpha = 0.5f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size((w * 0.62f).dp).clip(cookie).background(s.onPrimary.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            AppLogo(size = (w * 0.5f).dp, color = s.onPrimary)
        }
    }
}

/** Front of the sealed pack: shiny tonal gradient, sealed ends, tear line, title, "LASTSTATS year" on the side. */
@Composable
private fun PackFace(s: ColorScheme, year: Int, title: String, n: Int, w: Float, h: Float) {
    val pulse = LocalYrPulse.current
    val still = LocalYrInstant.current || LocalReducedMotion.current
    val ink = s.onPrimaryContainer
    val words = title.split(" ")
    val longest = words.maxOfOrNull { it.length } ?: 1
    val titleSize = min(w * 0.2f, w * 0.66f / (longest * 0.6f))
    val shape = RoundedCornerShape((w * 0.05f).dp)
    val cookie = remember { MaterialShapes.Cookie9.toShape() }
    Box(
        Modifier.size(w.dp, h.dp)
            .shadow(20.dp, shape)
            .clip(shape)
            .drawWithContent {
                // Gradient sliding slowly, like light moving on foil
                val t = if (still) 0.3f else (pulse.time / 3.6f) % 1f
                // The colours swing back and forth (smooth, no jump when the loop starts again)
                val sw = if (still) 0.3f else 0.5f - 0.5f * kotlin.math.cos(pulse.time * 2f * PI.toFloat() / 9f)
                drawRect(
                    com.sanobld.laststats.ui.theme.decoBrush(s.primaryContainer) { Brush.linearGradient(
                        listOf(s.primaryContainer, s.tertiaryContainer, s.secondaryContainer, s.primaryContainer),
                        start = Offset(size.width * (-0.5f + sw), 0f),
                        end = Offset(size.width * (0.5f + sw), size.height),
                        tileMode = TileMode.Mirror,
                    ) },
                )
                // Glint sweeping across
                val gx = size.width * (-0.6f + 2.2f * t)
                drawRect(
                    com.sanobld.laststats.ui.theme.decoBrush(Color.Transparent) { Brush.linearGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = 0.28f + 0.12f * pulse.beat), Color.Transparent),
                        start = Offset(gx - size.width * 0.25f, 0f),
                        end = Offset(gx + size.width * 0.25f, size.height * 0.5f),
                    ) },
                )
                drawContent()
            },
    ) {
        // Heat-sealed ends + tear line
        Canvas(Modifier.fillMaxSize()) {
            val teeth = 18
            val th = size.height * 0.045f
            val tw = size.width / teeth
            val c = ink.copy(alpha = 0.2f)
            for (end in 0..1) {
                val p = Path()
                val y0 = if (end == 0) 0f else size.height
                val dir = if (end == 0) 1f else -1f
                p.moveTo(0f, y0)
                for (i in 0 until teeth) {
                    p.lineTo(i * tw + tw / 2, y0 + dir * th)
                    p.lineTo((i + 1) * tw, y0)
                }
                p.close()
                drawPath(p, c)
            }
            val y = size.height * 0.12f
            val dash = 8.dp.toPx()
            var x = size.width * 0.05f
            while (x < size.width * 0.95f) {
                drawLine(ink.copy(alpha = 0.35f), Offset(x, y), Offset(min(x + dash, size.width * 0.95f), y), strokeWidth = 2.dp.toPx())
                x += dash * 1.8f
            }
        }
        Text(
            words.joinToString("\n"),
            Modifier.offset((w * 0.07f).dp, (h * 0.18f).dp).width((w * 0.69f).dp),
            color = ink, fontSize = titleSize.fsp(), fontWeight = FontWeight.Black, lineHeight = (titleSize * 0.95f).fsp(),
            maxLines = 4, overflow = TextOverflow.Clip,
        )
        // Side: logo, then "LASTSTATS 2025" going down
        Column(
            Modifier.offset((w - w * 0.035f - w * 0.15f).dp, (h * 0.16f).dp).size((w * 0.15f).dp, (h * 0.76f).dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size((w * 0.13f).dp).clip(cookie).background(ink), contentAlignment = Alignment.Center) {
                AppLogo(size = (w * 0.11f).dp, color = s.primaryContainer)
            }
            Spacer(Modifier.height((w * 0.02f).dp))
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val len = maxHeight.value
                val label = "LASTSTATS $year"
                val fs = min(w * 0.12f, len / (label.length * 0.62f))
                Text(
                    label,
                    Modifier.requiredWidth(len.dp).graphicsLayer { rotationZ = 90f },
                    color = ink, fontSize = fs.fsp(), fontWeight = FontWeight.Black, maxLines = 1, softWrap = false,
                )
            }
        }
        Text(
            tx("yr_pack_cards").uppercase(),
            Modifier.align(Alignment.BottomStart).padding(start = (w * 0.07f).dp, bottom = (h * 0.08f).dp).width((w * 0.5f).dp),
            color = ink, fontSize = (w * 0.048f).fsp(), fontWeight = FontWeight.Black, lineHeight = (w * 0.052f).fsp(), letterSpacing = 0.4.sp,
        )
        Text(
            "N°1–$n",
            Modifier.align(Alignment.BottomEnd).padding(end = (w * 0.21f).dp, bottom = (h * 0.08f).dp),
            color = ink, fontSize = (w * 0.055f).fsp(), fontWeight = FontWeight.ExtraBold,
        )
    }
}
