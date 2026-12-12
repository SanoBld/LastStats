package com.sanobld.laststats.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CopyAll
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.ui.navigation.PlatformBackHandler
import com.sanobld.laststats.ui.theme.LocalReducedMotion
import com.sanobld.laststats.ui.theme.M3Motion
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

/** One action of the bubble menu. [asset] is a brand logo name drawn instead of [icon]. */
class M3MenuItem(
    val label: String,
    val icon: ImageVector,
    val asset: String? = null,
    val onTap: (() -> Unit)? = null,
    val selected: Boolean = false,
    val destructive: Boolean = false,
)

/** Remembers where an element is on screen, so a menu can open next to it. */
class M3MenuAnchor {
    var rect: Rect? = null
}

/** Put this on the element a menu belongs to. */
fun Modifier.m3MenuAnchor(anchor: M3MenuAnchor): Modifier =
    onGloballyPositioned { anchor.rect = it.boundsInRoot() }

private class MenuRequest(val anchor: Rect?, val groups: List<List<M3MenuItem>>)

private object MenuBus {
    val request = mutableStateOf<MenuRequest?>(null)
}

/**
 * Opens the bubble menu. [anchor] is the element it is attached to; [at] is a pointer position
 * (right click on a computer) used instead of the element. With neither it opens in the middle.
 */
fun showM3Menu(groups: List<List<M3MenuItem>>, anchor: Rect? = null, at: Offset? = null) {
    val clean = groups.filter { it.isNotEmpty() }
    if (clean.isEmpty()) return
    val rect = if (at != null) Rect(at.x, at.y, at.x + 1f, at.y + 1f) else anchor
    MenuBus.request.value = MenuRequest(rect, clean)
}

private fun closeMenu() {
    MenuBus.request.value = null
}

private val ItemHeight = 48.dp

/** The menu layer. It is drawn by [M3OverlayHost]. */
@Composable
internal fun M3MenuLayer() {
    val request = MenuBus.request.value
    var shown by remember { mutableStateOf<MenuRequest?>(null) }
    val visible = remember { MutableTransitionState(false) }
    val buzz = rememberHaptics()
    LaunchedEffect(request) {
        if (request != null) {
            shown = request
            visible.targetState = true
            buzz(M3Haptic.Medium)
        } else {
            visible.targetState = false
        }
    }
    LaunchedEffect(visible.isIdle, visible.currentState) {
        if (visible.isIdle && !visible.currentState && MenuBus.request.value == null) shown = null
    }
    val current = shown ?: return
    PlatformBackHandler(enabled = request != null) { closeMenu() }

    val density = LocalDensity.current
    val reduced = LocalReducedMotion.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val topInset = WindowInsets.systemBars.getTop(density).toFloat()
    val bottomInset = WindowInsets.systemBars.getBottom(density).toFloat()
    val scrim by animateFloatAsState(if (visible.targetState) 0.12f else 0f, tween(220), label = "scrim")

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val winW = constraints.maxWidth.toFloat()
        val winH = constraints.maxHeight.toFloat()
        val d = density.density
        val anchor = current.anchor ?: Rect(winW / 2f, winH / 2f, winW / 2f + 1f, winH / 2f + 1f)
        val width = (winW - 24f * d).coerceIn(180f * d, 260f * d)
        val groups = current.groups
        val count = groups.sumOf { it.size }
        val maxH = max(0f, winH - topInset - bottomInset - 48f * d)
        val wanted = (count * ItemHeight.value + (count - groups.size) * 2f + (groups.size - 1) * 8f + 12f) * d
        val height = wanted.coerceIn(0f, maxH)

        val rightHalf = anchor.center.x > winW / 2f
        var left = if (rightHalf) anchor.right - width else anchor.left
        left = left.coerceIn(12f * d, max(12f * d, winW - width - 12f * d))
        val maxBottom = winH - bottomInset - 12f * d
        var below = true
        var top = anchor.bottom + 6f * d
        if (top + height > maxBottom) {
            below = false
            top = anchor.top - height - 6f * d
        }
        val lowest = topInset + 12f * d
        top = top.coerceIn(lowest, max(lowest, maxBottom - height))

        // Dim layer: a tap anywhere outside closes the menu.
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrim))
                .pointerInput(Unit) { detectTapGestures { closeMenu() } },
        )
        val origin = TransformOrigin(if (rightHalf) 1f else 0f, if (below) 0f else 1f)
        AnimatedVisibility(
            visibleState = visible,
            enter = fadeIn(tween(220, easing = M3Motion.EaseOutCubic)) +
                if (reduced) fadeIn(tween(1)) else scaleIn(tween(220, easing = M3Motion.EaseOutCubic), 0.88f, origin),
            exit = fadeOut(tween(150, easing = M3Motion.EaseIn)) +
                if (reduced) fadeOut(tween(1)) else scaleOut(tween(150, easing = M3Motion.EaseIn), 0.88f, origin),
            modifier = Modifier.offset { IntOffset(left.roundToInt(), top.roundToInt()) },
        ) {
            Surface(
                modifier = Modifier
                    .width((width / d).dp)
                    .heightIn(max = (height / d).dp)
                    .pointerInput(Unit) { detectTapGestures { } },
                shape = RoundedCornerShape(26.dp),
                color = scheme.surfaceContainerLow,
                shadowElevation = 6.dp,
            ) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(6.dp),
                ) {
                    for (g in groups.indices) {
                        if (g > 0) Spacer(Modifier.height(8.dp))
                        val items = groups[g]
                        for (i in items.indices) {
                            if (i > 0) Spacer(Modifier.height(2.dp))
                            MenuRow(items[i], i, items.size) { cb ->
                                closeMenu()
                                scope.launch {
                                    androidx.compose.runtime.withFrameNanos { }
                                    cb()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuRow(item: M3MenuItem, index: Int, count: Int, onPick: (() -> Unit) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val fg = when {
        item.destructive -> scheme.error
        item.selected -> scheme.onPrimaryContainer
        else -> scheme.onSurface
    }
    val bg = if (item.selected) scheme.primaryContainer else scheme.surfaceContainerHigh
    val tap = item.onTap
    val corners = m3SegmentCorners(index, count, 20.dp, 5.dp)
    M3MorphSurface(
        rest = corners,
        pressed = corners,
        color = bg,
        modifier = Modifier.fillMaxWidth(),
        pressedScale = 0.98f,
        height = ItemHeight,
        padding = PaddingValues(horizontal = 14.dp),
        contentAlignment = Alignment.CenterStart,
        onClick = if (tap == null) null else ({ onPick(tap) }),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (item.asset != null) {
                BrandIcon(item.asset, item.icon, size = 20.dp, color = fg)
            } else {
                Icon(item.icon, null, tint = fg, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                item.label,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = fg,
                fontWeight = FontWeight.SemiBold,
            )
            if (item.selected) Icon(Icons.Rounded.Check, null, tint = fg, modifier = Modifier.size(18.dp))
        }
    }
}

/** Percent-encodes text for a web address (same letters kept as the usual component encoder). */
private fun urlEncode(value: String): String {
    val keep = "-_.!~*'()"
    val sb = StringBuilder()
    for (b in value.encodeToByteArray()) {
        val c = (b.toInt() and 0xFF)
        val ch = c.toChar()
        if ((ch in 'a'..'z') || (ch in 'A'..'Z') || (ch in '0'..'9') || keep.indexOf(ch) >= 0) {
            sb.append(ch)
        } else {
            sb.append('%')
            sb.append("0123456789ABCDEF"[c shr 4])
            sb.append("0123456789ABCDEF"[c and 0xF])
        }
    }
    return sb.toString()
}

/** Ready-made menu for a track, an album or an artist. [type] is "tracks", "albums" or "artists". */
fun showTrackMenu(
    name: String,
    artist: String,
    anchor: Rect? = null,
    at: Offset? = null,
    onAddToFolder: (() -> Unit)? = null,
    onSelect: (() -> Unit)? = null,
    type: String = "tracks",
) {
    val isArtist = type == "artists"
    val q = urlEncode((if (isArtist) name else "$artist $name").trim())
    val copied = tx("menu_copied")

    val actions = mutableListOf<M3MenuItem>()
    if (onSelect != null) actions.add(M3MenuItem(tx("menu_select"), Icons.Rounded.Checklist, onTap = onSelect))
    if (onAddToFolder != null) actions.add(M3MenuItem(tx("menu_add_folder"), Icons.Rounded.CreateNewFolder, onTap = onAddToFolder))

    // Short and useful: go to the artist, play it on the platform the user picked, copy.
    // (No more list of every streaming service.)
    val go = mutableListOf<M3MenuItem>()
    if (!isArtist && artist.isNotEmpty()) {
        go.add(M3MenuItem(tx("menu_view_artist"), Icons.Rounded.Person, onTap = {
            com.sanobld.laststats.ui.navigation.DetailLauncher.open("artists", artist, "")
        }))
    }
    val (pName, pAsset, pUrl) = preferredPlatform(q)
    go.add(M3MenuItem(tx("menu_listen_on", mapOf("p" to pName)), Icons.Rounded.PlayArrow, pAsset, { M3Overlay.openUrl(pUrl) }))

    val copies = mutableListOf<M3MenuItem>()
    if (artist.isNotEmpty() && !isArtist) {
        copies.add(M3MenuItem(tx("menu_copy_both"), Icons.Rounded.CopyAll, onTap = { M3Overlay.copy("$artist – $name", copied) }))
    }
    copies.add(M3MenuItem(tx("menu_copy_title"), Icons.Rounded.ContentCopy, onTap = { M3Overlay.copy(name, copied) }))
    showM3Menu(listOf(actions, go, copies).filter { it.isNotEmpty() }, anchor, at)
}

/** The streaming service picked in the settings (first one), YouTube Music or Spotify by default. */
private fun preferredPlatform(q: String): Triple<String, String, String> {
    val picked = runCatching {
        com.sanobld.laststats.AppContainer.instance.settings.get(com.sanobld.laststats.data.local.Prefs.musicPlatform)
    }.getOrDefault("").split(',')
    return if (picked.firstOrNull() == "ytmusic") Triple("YouTube Music", "ytmusic", "https://music.youtube.com/search?q=$q")
    else Triple("Spotify", "spotify", "https://open.spotify.com/search/$q")
}
