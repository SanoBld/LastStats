package com.sanobld.laststats.ui.screens.setup

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.NewsItem
import com.sanobld.laststats.ui.components.BrandIcon
import com.sanobld.laststats.ui.components.M3CookieBadge
import com.sanobld.laststats.ui.components.M3PressCard
import com.sanobld.laststats.ui.theme.ImageShape
import com.sanobld.laststats.ui.theme.m3Clickable
import com.sanobld.laststats.ui.theme.toShape

/**
 * What the sign-in screen shows when nobody is signed in (and not when an account is added
 * from the settings): the project news and the restore of a backup.
 */
class SetupHome(
    val news: List<NewsItem>,
    val unread: Int,
    val onOpenNews: () -> Unit,
)

/** Slim banner above the title: the latest news; a tap opens the news page. */
@Composable
internal fun NewsBanner(home: SetupHome, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    val latest = home.news.firstOrNull()
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(CircleShape)
            .background(s.surfaceContainerHigh)
            .m3Clickable(onClick = home.onOpenNews, shape = CircleShape, role = Role.Button)
            .padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.clip(CircleShape).background(if (home.unread > 0) s.primary else s.secondaryContainer)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Campaign, null, Modifier.size(16.dp),
                    tint = if (home.unread > 0) s.onPrimary else s.onSecondaryContainer,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (home.unread > 0) tx("su_news_new") else tx("su_news"),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    color = if (home.unread > 0) s.onPrimary else s.onSecondaryContainer,
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            latest?.let { (if (it.emoji.isNotEmpty()) it.emoji + " " else "") + it.title } ?: tx("su_news_all"),
            Modifier.weight(1f, fill = false),
            style = MaterialTheme.typography.labelLarge, color = s.onSurface,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.width(4.dp))
        Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint = s.onSurfaceVariant)
    }
}

/** Big title and one line on what the app does. */
@Composable
internal fun SetupHero(big: Boolean) {
    val s = MaterialTheme.colorScheme
    Text(
        tx("su_hero_t"),
        style = if (big) MaterialTheme.typography.displayMedium else MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.ExtraBold,
        color = s.onSurface,
        lineHeight = if (big) 52.sp else 42.sp,
    )
    Spacer(Modifier.height(10.dp))
    Text(tx("su_hero_s"), style = MaterialTheme.typography.bodyLarge, color = s.onSurfaceVariant)
}

/**
 * The visual of the sign-in screen, tied to what really happens here: the real logo in a Material
 * cookie that turns slowly, and the two services one can connect (ListenBrainz and Last.fm) floating
 * beside it, linked to it by a dotted line. No made-up numbers.
 */
@Composable
internal fun SetupArt(modifier: Modifier = Modifier, height: androidx.compose.ui.unit.Dp = 220.dp) {
    val s = MaterialTheme.colorScheme
    val loop = com.sanobld.laststats.ui.theme.rememberLoop(24_000)
    val bob = com.sanobld.laststats.ui.theme.rememberLoop(4_200)
    val cookie = androidx.compose.runtime.remember { com.sanobld.laststats.ui.theme.MaterialShapes.Cookie12.toShape() }
    val burst = androidx.compose.runtime.remember { com.sanobld.laststats.ui.theme.MaterialShapes.SoftBurst.toShape() }
    val small = androidx.compose.runtime.remember {
        listOf(
            com.sanobld.laststats.ui.theme.MaterialShapes.Clover4.toShape(),
            com.sanobld.laststats.ui.theme.MaterialShapes.Sunny.toShape(),
            com.sanobld.laststats.ui.theme.MaterialShapes.Pentagon.toShape(),
        )
    }
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(36.dp)).background(s.surfaceContainerLow),
        contentAlignment = Alignment.Center,
    ) {
        val w = maxWidth
        val logoBox = minOf(height * 0.78f, w * 0.46f)
        val side = (w - logoBox) / 2f
        val wave = kotlin.math.sin(bob.value * 2f * kotlin.math.PI.toFloat())
        // Soft burst far behind, turning the other way
        Box(
            Modifier.size(logoBox * 1.55f)
                .graphicsLayer { rotationZ = -loop.value * 360f }
                .clip(burst)
                .background(s.primary.copy(alpha = 0.07f)),
        )
        // Dotted links between the four services and the logo
        val line = s.outline.copy(alpha = 0.55f)
        val lift = minOf(50.dp, height * 0.23f)
        Canvas(Modifier.fillMaxSize()) {
            val dash = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 6.dp.toPx()))
            val inner = logoBox.toPx() * 0.46f
            val outer = side.toPx() * 0.5f + 24.dp.toPx()
            val bobPx = wave * 4.dp.toPx()
            for (left in listOf(true, false)) {
                for (up in listOf(-1f, 1f)) {
                    val x1 = if (left) outer else size.width - outer
                    val x2 = size.width / 2f + if (left) -inner else inner
                    drawLine(
                        line, Offset(x1, size.height / 2f + up * lift.toPx() + bobPx * up),
                        Offset(x2, size.height / 2f + up * lift.toPx() * 0.4f),
                        strokeWidth = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round, pathEffect = dash,
                    )
                }
            }
        }
        // The logo in its cookie
        Box(Modifier.size(logoBox), contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { rotationZ = loop.value * 360f }
                    .clip(cookie)
                    .background(s.primaryContainer),
            )
            com.sanobld.laststats.ui.components.AppMark(logoBox * 0.62f)
            // Three small shapes around it
            val colors = listOf(s.tertiary, s.secondary, s.primary)
            for (i in 0 until 3) {
                val a = (loop.value * 360f * 2f + i * 120f) * (kotlin.math.PI.toFloat() / 180f)
                Box(
                    Modifier.size(if (i == 0) 16.dp else 12.dp)
                        .graphicsLayer {
                            val r = logoBox.toPx() * 0.56f
                            translationX = kotlin.math.cos(a) * r
                            translationY = kotlin.math.sin(a) * r
                            rotationZ = loop.value * 720f
                        }
                        .clip(small[i])
                        .background(colors[i]),
                )
            }
        }
        // The four services, two on each side
        val edge = (side * 0.5f - 23.dp).coerceAtLeast(8.dp)
        for ((i, service) in com.sanobld.laststats.core.Service.entries.withIndex()) {
            val left = i % 2 == 1
            val up = if (i < 2) -1f else 1f
            Box(
                Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(start = if (left) edge else 0.dp, end = if (left) 0.dp else edge)
                    .graphicsLayer { translationY = up * (lift.toPx() + wave * 4.dp.toPx()) },
            ) {
                val (back, front) = when (i) {
                    0, 3 -> s.tertiaryContainer to s.onTertiaryContainer
                    else -> s.secondaryContainer to s.onSecondaryContainer
                }
                M3CookieBadge(color = back, size = 46.dp) {
                    BrandIcon(service.icon, Icons.Rounded.GraphicEq, size = 22.dp, color = front)
                }
            }
        }
    }
}

/** Small pills under the visual: what the app does. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FeaturePills(modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    val items: List<Pair<ImageVector, String>> = listOf(
        Icons.Rounded.AutoAwesome to tx("su_feat_recaps"),
        Icons.Rounded.EmojiEvents to tx("su_feat_ranks"),
        Icons.Rounded.Widgets to tx("su_feat_widgets"),
        Icons.Rounded.MergeType to tx("su_feat_merge"),
        Icons.Rounded.CloudOff to tx("su_feat_offline"),
    )
    FlowRow(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((icon, label) in items) {
            Row(
                Modifier.clip(CircleShape).border(1.dp, s.outlineVariant, CircleShape).padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(icon, null, Modifier.size(16.dp), tint = s.primary)
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelLarge, color = s.onSurface)
            }
        }
    }
}

/**
 * One service to sign in with. [main] is the recommended one: filled with the main colour.
 * [warn] marks the badge as a warning (Last.fm API is paid).
 */
@Composable
internal fun ServiceCard(
    asset: String,
    fallback: ImageVector,
    title: String,
    badge: String,
    subtitle: String,
    main: Boolean,
    warn: Boolean,
    onClick: () -> Unit,
) {
    val s = MaterialTheme.colorScheme
    val bg = if (main) s.primaryContainer else s.surfaceContainerHigh
    val fg = if (main) s.onPrimaryContainer else s.onSurface
    val sub = if (main) s.onPrimaryContainer.copy(alpha = 0.8f) else s.onSurfaceVariant
    M3PressCard(color = bg, padding = 16.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            M3CookieBadge(color = if (main) s.primary else s.secondaryContainer, size = 52.dp) {
                BrandIcon(asset, fallback, size = 26.dp, color = if (main) s.onPrimary else s.onSecondaryContainer)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = fg)
                if (badge.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.clip(CircleShape)
                            .background(
                                when {
                                    warn -> s.errorContainer
                                    main -> s.primary
                                    else -> s.secondaryContainer
                                },
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            badge, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                            color = when {
                                warn -> s.onErrorContainer
                                main -> s.onPrimary
                                else -> s.onSecondaryContainer
                            },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = sub)
            }
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.ChevronRight, null, tint = sub)
        }
    }
}

/** The real app logo used in the top bar. */
@Composable
internal fun SetupMark(size: androidx.compose.ui.unit.Dp = 36.dp) {
    com.sanobld.laststats.ui.components.AppMark(size)
}
