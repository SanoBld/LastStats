package com.sanobld.laststats.ui.screens.achievements

import com.sanobld.laststats.ui.theme.m3Clickable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.encodePng
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.data.model.AchievementProgress
import com.sanobld.laststats.data.model.AchvCategory
import com.sanobld.laststats.data.model.CardTier
import com.sanobld.laststats.data.model.tierGradient
import com.sanobld.laststats.data.model.tierLabel
import com.sanobld.laststats.data.model.tierOnColor
import com.sanobld.laststats.system.AppShare
import com.sanobld.laststats.ui.screens.detail.FillImage
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.components.ShareBlob
import com.sanobld.laststats.ui.components.ShareMark
import com.sanobld.laststats.ui.components.Tilt3DCard
import com.sanobld.laststats.ui.theme.CookieShape
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay

internal fun categoryLabel(c: AchvCategory): String = when (c) {
    AchvCategory.Listening -> L.achvCatListening
    AchvCategory.Artists -> L.achvCatArtists
    AchvCategory.Albums -> L.achvCatAlbums
    AchvCategory.Tracks -> L.achvCatTracks
    AchvCategory.Loyalty -> L.achvCatLoyalty
    AchvCategory.Pace -> L.achvCatPace
    AchvCategory.Streak -> L.achvCatStreak
    AchvCategory.Marathon -> L.achvCatMarathon
    AchvCategory.Social -> L.achvCatSocial
    AchvCategory.Comparisons -> L.achvCatComparisons
}

/** Slow sweep of the metallic sheen. Still when the person asked for less motion. */
@Composable
private fun rememberShimmer(active: Boolean): Float {
    val reduced = LocalReducedMotion.current
    if (!active || reduced) return 0f
    val t = rememberInfiniteTransition(label = "tierShimmer")
    val phase by t.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    return phase
}

private fun Modifier.tierSheen(grad: List<Color>, phase: Float): Modifier = drawBehind {
    val s = kotlin.math.sin(phase * 2f * kotlin.math.PI.toFloat()) * 0.5f
    drawRect(
        Brush.linearGradient(
            colorStops = arrayOf(0f to grad[0], 0.3f to grad[1], 0.5f to grad[2], 0.7f to grad[3], 1f to grad[4]),
            start = Offset(size.width * (-0.5f + s), 0f),
            end = Offset(size.width * (0.5f + s + 0.5f), size.height),
        ),
    )
}

/** Flat surface with the sheen of a tier. Used behind the shared badge picture. */
@Composable
internal fun AchvTierSurface(tier: CardTier, modifier: Modifier = Modifier) {
    val grad = tierGradient(tier)
    val phase = rememberShimmer(grad != null)
    if (grad == null) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest))
    } else {
        Box(modifier.tierSheen(grad, phase))
    }
}

/** Round (cookie) badge in the colours of a tier. Shows an icon or a profile photo. */
@Composable
internal fun AchvTierBadge(
    tier: CardTier,
    size: Dp,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    avatarUrl: String? = null,
    dim: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val grad = tierGradient(tier)
    val phase = rememberShimmer(grad != null)
    val hasAvatar = !avatarUrl.isNullOrEmpty()
    val iconColor = if (grad == null) scheme.onSurfaceVariant else tierOnColor(tier)
    val shape = CookieShape(lobes = 8, amplitude = 0.07f)
    val bg = if (grad == null) Modifier.background(scheme.surfaceContainerHighest, shape)
    else Modifier.clip(shape).tierSheen(grad, phase)
    Box(
        modifier
            .alpha(if (dim) 0.35f else 1f)
            .size(size)
            .then(bg)
            .padding(if (hasAvatar) 3.dp else 0.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (hasAvatar) {
            FillImage(
                avatarUrl!!, 256,
                Modifier.fillMaxSize().clip(shape),
            ) { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Person, null, tint = iconColor) } }
        } else if (icon != null) {
            Icon(icon, null, tint = iconColor, modifier = Modifier.size(size * 0.42f))
        }
    }
}

/** Flat face of the viewer card: the tier colour made darker (dark theme) or lighter (light theme). */
private fun faceColors(tier: CardTier, dark: Boolean, fallback: Color): Pair<Color, Color> {
    val base = tierGradient(tier)?.get(1) ?: fallback
    val bg = if (dark) lerp(base, Color.Black, 0.62f) else lerp(base, Color.White, 0.55f)
    val fg = if (dark) Color(0xFFF3EEE9) else Color(0xFF2B2118)
    return bg to fg
}

/** Full screen viewer of one badge: a tilting card, front and back, with share and close buttons. */
@Composable
internal fun AchvCardViewer(a: AchievementProgress, icon: ImageVector, onClose: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var sharing by remember { mutableStateOf(false) }
    val dark = scheme.surface.luminanceBelowHalf()
    val (faceBg, faceFg) = faceColors(a.def.tier, dark, scheme.surfaceContainerHighest)

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(scheme.scrim.copy(alpha = 0.82f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
        ) {
            val cardW = 300.dp
            Box(Modifier.align(Alignment.Center).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}) {
                Tilt3DCard(
                    width = cardW,
                    height = cardW * 1.35f,
                    showTierChip = false,
                    tier = CardTier.None,
                    front = {
                        Box(Modifier.fillMaxSize().background(faceBg), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(icon, null, tint = faceFg, modifier = Modifier.size(60.dp))
                                Spacer(Modifier.height(14.dp))
                                Text(categoryLabel(a.def.category), color = faceFg, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
                                Spacer(Modifier.height(2.dp))
                                Text(tierLabel(a.def.tier), color = faceFg.copy(alpha = 0.7f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    },
                    back = {
                        Column(
                            Modifier.fillMaxSize().background(scheme.surfaceContainerHigh).padding(22.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(categoryLabel(a.def.category), color = scheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(tierLabel(a.def.tier), color = scheme.onSurfaceVariant, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.height(10.dp))
                            Text("${a.current} / ${a.def.threshold}", color = scheme.onSurfaceVariant, fontSize = 15.sp)
                            Spacer(Modifier.height(10.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    if (a.unlocked) Icons.Rounded.CheckCircle else Icons.Rounded.Lock, null,
                                    tint = if (a.unlocked) scheme.primary else scheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    if (a.unlocked) L.achvUnlockedBadge else L.achvLockedBadge,
                                    color = scheme.onSurfaceVariant, fontSize = 13.sp,
                                )
                            }
                        }
                    },
                )
            }
            // Close then share, on the left like every page, in one group that widens on press
            com.sanobld.laststats.ui.components.M3PressRow(
                Modifier.align(Alignment.TopStart).statusBarsPadding().padding(top = 8.dp, start = 16.dp),
                fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp,
            ) {
                com.sanobld.laststats.ui.components.M3TonalButton(
                    onClick = onClose, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                    radius = com.sanobld.laststats.ui.components.M3Corners(24.dp, 8.dp, 8.dp, 24.dp),
                    padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = scheme.secondaryContainer,
                ) { Icon(Icons.Rounded.Close, null, tint = scheme.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(24.dp)) }
                com.sanobld.laststats.ui.components.M3TonalButton(
                    onClick = { if (!sharing) sharing = true }, width = 52.dp, height = 48.dp, modifier = Modifier.ownWidth(),
                    radius = com.sanobld.laststats.ui.components.M3Corners(8.dp, 24.dp, 24.dp, 8.dp),
                    padding = androidx.compose.foundation.layout.PaddingValues(0.dp), color = scheme.secondaryContainer,
                ) {
                    if (sharing) M3Spinner(Modifier.align(Alignment.Center).size(20.dp), color = scheme.onSecondaryContainer)
                    else Icon(Icons.Rounded.IosShare, null, tint = scheme.onSecondaryContainer, modifier = Modifier.align(Alignment.Center).size(22.dp))
                }
            }
        }
    }
    if (sharing) ShareBadge(a, icon) { sharing = false }
}

private fun Color.luminanceBelowHalf(): Boolean =
    (0.2126f * red + 0.7152f * green + 0.0722f * blue) < 0.5f

/** Draws the flat badge picture off the card and sends it to the share sheet. */
@Composable
private fun ShareBadge(a: AchievementProgress, icon: ImageVector, onDone: () -> Unit) {
    val shareWait = remember { com.sanobld.laststats.ui.components.ShareWait() }
    val layer = rememberGraphicsLayer()
    val buzz = rememberHaptics()
    LaunchedEffect(Unit) {
        // Wait for the picture to be drawn once.
        shareWait.awaitReady()
        try {
            val bmp = layer.toImageBitmap()
            buzz(M3Haptic.Light)
            AppShare.shareBytes("laststats_badge_${a.def.id}.png", encodePng(bmp))
        } catch (_: Exception) {
            // The picture could not be made: nothing to share.
        }
        onDone()
    }
    Dialog(onDismissRequest = onDone, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        // Unbounded height: a card taller than the screen is still drawn (and shared) whole
        Box(
            Modifier.wrapContentSize(androidx.compose.ui.Alignment.TopCenter, unbounded = true).drawWithContent {
                layer.record { this@drawWithContent.drawContent() }
                drawLayer(layer)
            },
        ) {
 com.sanobld.laststats.ui.components.ShareContent(shareWait) { ShareBadgeArt(a, icon) }
}
    }
}

/** The badge as a flat picture: tier surface, big icon, names and the app mark. */
@Composable
private fun ShareBadgeArt(a: AchievementProgress, icon: ImageVector) {
    Box(Modifier.size(width = 320.dp, height = 400.dp).clip(RoundedCornerShape(28.dp))) {
        AchvTierSurface(a.def.tier, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.5f to Color.Black.copy(alpha = 0.05f),
                    1f to Color.Black.copy(alpha = 0.6f),
                ),
            ),
        )
        ShareBlob(190.dp, Color.White.copy(alpha = 0.10f), Modifier.align(Alignment.TopEnd).offset(x = 50.dp, y = (-50).dp))
        Box(
            Modifier
                .align(Alignment.Center)
                .padding(bottom = 80.dp)
                .size(168.dp)
                .background(Color.White.copy(alpha = 0.18f), CookieShape(lobes = 8, amplitude = 0.07f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = tierOnColor(a.def.tier), modifier = Modifier.size(80.dp))
        }
        // Whose badge it is, on top
        val user = AchvOwner.username
        if (user.isNotEmpty()) {
            Row(
                Modifier.align(Alignment.TopStart).padding(18.dp)
                    .clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.28f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val shown = AchvOwner.displayName.ifEmpty { user }
                Text(shown, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                if (shown != user) {
                    Spacer(Modifier.width(6.dp))
                    Text("@$user", color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, end = 24.dp, bottom = 22.dp)) {
            Text(categoryLabel(a.def.category), color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(2.dp))
            Text(tierLabel(a.def.tier), color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text("${a.current} / ${a.def.threshold}", color = Color.White.copy(alpha = 0.7f), fontSize = 15.sp)
            Spacer(Modifier.height(12.dp))
            Box(Modifier.align(Alignment.End)) { ShareMark(Color.White.copy(alpha = 0.6f)) }
        }
    }
}
