/*
 * The menu of the profile picture. LastStats' layout (a centred card: the profile, then a grid of shortcut
 * tiles) drawn with Metrolist's AccountMenu style (AccountMenu.kt, AccountMenuContainer.kt, PopupMotion.kt):
 * a 28 dp card on surfaceContainerLow over a 32 % scrim with its popup motion, the picture in a 9-sided cookie
 * that turns into place, connected tiles with primary icons that rise in one after the other, the version below.
 * Metrolist Project (C) 2026, GPL-3.0. Adapted for LastStats: its own shortcuts, level and scrobbles.
 */
@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.sanobld.laststats.ui.screens.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.remote.UpdateService
import com.sanobld.laststats.domain.AchievementsEngine
import com.sanobld.laststats.ui.components.M3LinearProgress
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.segmentedGroupShape
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private object FullWindow : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) = IntOffset.Zero
}

/** One shortcut of the menu. */
private data class MenuRow(val id: String, val icon: ImageVector, val label: String, val danger: Boolean = false, val badge: Int = 0)

/** Menu opened from the avatar: the profile, then the shortcuts. [onPick] gets the id of the chosen shortcut. */
@Composable
internal fun ProfileMenu(state: DashboardState, username: String, unread: Int, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val settings = AppContainer.instance.settings
    val achievements = settings.get(Prefs.achievementsEnabled)
    val showBadge = settings.get(Prefs.showNewsBadge)
    val reduced = LocalReducedMotion.current
    val scope = rememberCoroutineScope()
    // Metrolist's popup motion: fades in and grows from 95 %, the reverse on the way out, then the action runs
    val alpha = remember { Animatable(if (reduced) 1f else 0f) }
    val scale = remember { Animatable(if (reduced) 1f else 0.95f) }
    val effects = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val spatial = MaterialTheme.motionScheme.fastSpatialSpec<Float>()
    var closing by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, effects) }
        launch { scale.animateTo(1f, spatial) }
    }
    fun close(then: () -> Unit) {
        if (closing) return
        closing = true
        scope.launch {
            if (!reduced) {
                launch { scale.animateTo(0.95f, spatial) }
                alpha.animateTo(0f, effects)
            }
            then()
        }
    }

    val tiles = buildList {
        add(MenuRow("news", Icons.Rounded.Notifications, L.newsWhatsNew, badge = if (showBadge) unread else 0))
        add(MenuRow("recap", Icons.Rounded.AutoStories, L.dashRecap))
        add(MenuRow("year_recap", Icons.Rounded.Celebration, tx("yr_title")))
        if (achievements) add(MenuRow("achievements", Icons.Outlined.EmojiEvents, L.achvTitle))
        add(MenuRow("qrscan", Icons.Rounded.QrCodeScanner, tx("ui_scan_a_profile")))
        add(MenuRow("connections", Icons.Rounded.Link, tx("conn_btn_t")))
        add(MenuRow("refresh", Icons.Rounded.Refresh, L.dashRefresh))
        // Your profile card with its QR code, to share it or let a friend scan it
        add(MenuRow("share_profile", Icons.Rounded.QrCode2, tx("menu_share_profile")))
        // Without achievements, your devices fill the ninth place: the grid stays full (3 x 3)
        if (!achievements) add(MenuRow("devices", Icons.Rounded.Devices, tx("dev_title")))
        add(MenuRow("reset", Icons.Outlined.DeleteSweep, L.dashResetCache, danger = true))
    }
    val rows = tiles.chunked(3)

    Popup(popupPositionProvider = FullWindow, onDismissRequest = { close(onDismiss) }, properties = PopupProperties(focusable = true)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Scrim, 32 % like Metrolist's AccountMenuScrim
            val scrim = MaterialTheme.colorScheme.scrim
            Box(
                Modifier.fillMaxSize()
                    .drawBehind { drawRect(scrim.copy(alpha = 0.32f * alpha.value)) }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { close(onDismiss) },
            )
            val menuWidth = (maxWidth - 40.dp).coerceAtMost(380.dp)
            val shape = RoundedCornerShape(28.dp)
            Box(
                Modifier
                    .align(Alignment.Center)
                    .width(menuWidth)
                    .heightIn(max = (maxHeight - 64.dp).coerceIn(240.dp, 780.dp))
                    .graphicsLayer {
                        this.alpha = alpha.value.coerceIn(0f, 1f)
                        scaleX = scale.value
                        scaleY = scale.value
                        transformOrigin = TransformOrigin.Center
                    }
                    .shadow(6.dp, shape)
                    .background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MenuGroup(Modifier.entrance(0)) {
                        ProfileHero(state, username, achievements, onClick = { close { onPick("my_profile") } }, onMore = { close { onPick("profile") } })
                    }
                    // Shortcuts three by three, connected like Metrolist's groups (round outer corners, tight inner ones)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        rows.forEachIndexed { r, row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                row.forEachIndexed { c, t ->
                                    MenuTileView(
                                        t,
                                        Modifier.weight(1f).entrance(2 + r * 3 + c),
                                        top = r == 0, bottom = r == rows.lastIndex || rows[r + 1].size <= c, start = c == 0, end = c == row.lastIndex,
                                    ) { close { onPick(t.id) } }
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                    MenuGroup(Modifier.entrance(3 + tiles.size)) {
                        MenuNavRow(MenuRow("settings", Icons.Rounded.Settings, L.navSettings), first = true, last = true) { close { onPick("settings") } }
                    }
                    Column(
                        Modifier.fillMaxWidth().entrance(4 + tiles.size).padding(bottom = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text("LastStats ${UpdateService.currentVersion}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    }
                }
            }
        }
    }
}

/** Metrolist's expressiveEntrance: rises 24 dp, fades and grows from 96 %, 40 ms after the one before. */
@Composable
private fun Modifier.entrance(index: Int): Modifier {
    val reduced = LocalReducedMotion.current
    val progress = remember { Animatable(if (reduced) 1f else 0f) }
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) {
        delay(index * 40L)
        progress.animateTo(1f, spatial)
    }
    val rise = with(LocalDensity.current) { 24.dp.toPx() }
    return graphicsLayer {
        val v = progress.value
        alpha = v.coerceIn(0f, 1f)
        translationY = (1f - v) * rise
        val k = 0.96f + 0.04f * v
        scaleX = k
        scaleY = k
    }
}

@Composable
private fun MenuGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp), content = content)
}

/** Metrolist's AccountMenuHero: the picture in a cookie that turns into place, the name in bold, the numbers. */
@Composable
private fun ProfileHero(state: DashboardState, username: String, achievements: Boolean, onClick: () -> Unit, onMore: () -> Unit) {
    val sc = MaterialTheme.colorScheme
    val settings = AppContainer.instance.settings
    val nick = settings.get(Prefs.displayName).trim()
    val user = state.user
    val name = user?.name?.ifEmpty { username } ?: username
    val total = state.total
    val avatar = user?.image?.real.orEmpty()
    val heroShape = segmentedGroupShape(isFirst = true, isLast = true, pressed = false)
    val reduced = LocalReducedMotion.current
    val reveal = remember { Animatable(if (reduced) 1f else 0f) }
    val spatial = MaterialTheme.motionScheme.slowSpatialSpec<Float>()
    LaunchedEffect(Unit) { reveal.animateTo(1f, spatial) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.94f else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "heroPress")
    val cookie = com.sanobld.laststats.ui.theme.CookieShape(9, 0.12f)
    Column(
        Modifier.fillMaxWidth().clip(heroShape).background(sc.surfaceContainer)
            .clickable(interactionSource = interaction, indication = ripple(), onClick = onClick),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(72.dp).graphicsLayer {
                    val v = reveal.value
                    val k = (0.6f + 0.4f * v) * pressScale
                    scaleX = k
                    scaleY = k
                    rotationZ = (1f - v) * -45f
                }.clip(cookie).background(sc.primary),
                contentAlignment = Alignment.Center,
            ) {
                if (avatar.isNotEmpty()) {
                    Box(Modifier.size(64.dp).clip(cookie)) { M3NetImage(url = avatar, size = 64.dp, seed = name) }
                } else {
                    Icon(Icons.Rounded.Person, null, tint = sc.onPrimary, modifier = Modifier.size(32.dp))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(nick.ifEmpty { name }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = sc.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val realName = user?.realName.orEmpty()
                val sub = when {
                    nick.isNotEmpty() && nick != name -> "@$name"
                    realName.isNotEmpty() && realName != nick.ifEmpty { name } -> realName
                    else -> ""
                }
                if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodyMedium, color = sc.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val country = user?.country.orEmpty().takeIf { it.isNotEmpty() && it != "None" }
                Text(
                    listOfNotNull("${fmtFull(total)} scrobbles", country).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = sc.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                val reg = user?.registeredAt ?: 0L
                if (reg > 0) Text(
                    L.memberSince(com.sanobld.laststats.core.fmtDateDmy(reg * 1000)),
                    style = MaterialTheme.typography.bodySmall, color = sc.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier.size(48.dp).clip(androidx.compose.foundation.shape.CircleShape)
                    .clickable(role = Role.Button, onClick = onMore),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.ChevronRight, null, tint = sc.onSurfaceVariant)
            }
        }
        if (achievements) {
            val level = AchievementsEngine.accountLevel(total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            val from = AchievementsEngine.levelThreshold(level)
            val to = AchievementsEngine.levelThreshold(level + 1)
            val ratio = if (to > from) ((total - from).toFloat() / (to - from)).coerceIn(0f, 1f) else 0f
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 20.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(tx("ui_lvl", mapOf("level" to "$level")), color = sc.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f).clip(RoundedCornerShape(3.dp))) {
                    M3LinearProgress(Modifier.fillMaxWidth(), value = ratio, minHeight = 5.dp, backgroundColor = sc.primary.copy(alpha = 0.15f))
                }
            }
        }
    }
}

/** Metrolist's SettingsNavigationRow as the account menu uses it: 28 dp primary icon, title, no chevron. */
@Composable
private fun MenuNavRow(row: MenuRow, first: Boolean, last: Boolean, onClick: () -> Unit) {
    val sc = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = segmentedGroupShape(first, last, pressed)
    val container by animateColorAsState(if (pressed) sc.surfaceContainerHighest else sc.surfaceContainer, label = "menuRow")
    val tint = if (row.danger) sc.error else sc.primary
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(shape).background(container)
            .clickable(interactionSource = interaction, indication = ripple(), onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
            Icon(row.icon, null, tint = tint, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.width(16.dp))
        Text(row.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = if (row.danger) sc.error else sc.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (row.badge > 0) {
            Text(
                if (row.badge > 9) "9+" else "${row.badge}",
                Modifier.clip(RoundedCornerShape(12.dp)).background(sc.primary).padding(horizontal = 8.dp, vertical = 2.dp),
                color = sc.onPrimary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** A shortcut tile of the grid: a connected Metrolist tile, its primary icon over the label, rounder while pressed. */
@Composable
private fun MenuTileView(t: MenuRow, modifier: Modifier, top: Boolean, bottom: Boolean, start: Boolean, end: Boolean, onClick: () -> Unit) {
    val sc = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val big = 24.dp
    val small = 6.dp
    val spec = MaterialTheme.motionScheme.fastSpatialSpec<androidx.compose.ui.unit.Dp>()
    fun corner(outer: Boolean) = if (pressed || outer) big else small
    val ts by androidx.compose.animation.core.animateDpAsState(corner(top && start), spec, label = "ts")
    val te by androidx.compose.animation.core.animateDpAsState(corner(top && end), spec, label = "te")
    val bs by androidx.compose.animation.core.animateDpAsState(corner(bottom && start), spec, label = "bs")
    val be by androidx.compose.animation.core.animateDpAsState(corner(bottom && end), spec, label = "be")
    val shape = RoundedCornerShape(topStart = ts, topEnd = te, bottomStart = bs, bottomEnd = be)
    val container by animateColorAsState(if (pressed) sc.surfaceContainerHighest else sc.surfaceContainer, label = "tile")
    val tint = if (t.danger) sc.error else sc.primary
    Box(
        modifier.heightIn(min = 92.dp).clip(shape).background(container)
            .clickable(interactionSource = interaction, indication = ripple(), onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box {
                Icon(t.icon, null, tint = tint, modifier = Modifier.size(28.dp))
                if (t.badge > 0) {
                    Text(
                        if (t.badge > 9) "9+" else "${t.badge}",
                        Modifier.align(Alignment.TopEnd).padding(start = 24.dp).clip(RoundedCornerShape(12.dp)).background(sc.primary).padding(horizontal = 5.dp),
                        color = sc.onPrimary, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                t.label, maxLines = 2, textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelMedium, color = if (t.danger) sc.error else sc.onSurface,
            )
        }
    }
}
