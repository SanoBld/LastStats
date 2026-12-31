package com.sanobld.laststats.ui.screens.detail

import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.animation.Crossfade
import com.sanobld.laststats.ui.components.mouseDragScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.key
import androidx.compose.ui.text.input.ImeAction
import com.sanobld.laststats.core.M3Haptic
import com.sanobld.laststats.core.rememberHaptics
import com.sanobld.laststats.ui.components.M3MenuAnchor
import com.sanobld.laststats.ui.components.M3MenuItem
import com.sanobld.laststats.ui.components.m3MenuAnchor
import com.sanobld.laststats.ui.components.showM3Menu
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Leaderboard
import androidx.compose.material.icons.rounded.MusicVideo
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.SpatialAudioOff
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.ui.components.BrandIcon
import com.sanobld.laststats.ui.components.M3Chip
import com.sanobld.laststats.ui.components.M3Corners
import com.sanobld.laststats.ui.components.M3NetImage
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.M3Spinner
import com.sanobld.laststats.ui.components.M3TonalButton
import com.sanobld.laststats.ui.theme.m3Clickable

private const val HEX = "0123456789ABCDEF"

/** Percent-encodes a text for a url (UTF-8). */
fun encodeUrl(value: String): String {
    val sb = StringBuilder()
    for (b in value.encodeToByteArray()) {
        val c = b.toInt() and 0xFF
        val ch = c.toChar()
        if (ch.isLetterOrDigit() && c < 128 || ch == '-' || ch == '_' || ch == '.' || ch == '~') {
            sb.append(ch)
        } else {
            sb.append('%').append(HEX[c shr 4]).append(HEX[c and 15])
        }
    }
    return sb.toString()
}

/** The Last.fm page of an item. */
fun lastFmUrl(type: String, name: String, artist: String): String {
    val n = encodeUrl(name)
    val a = encodeUrl(artist)
    return when (type) {
        "artists" -> "https://www.last.fm/music/$n"
        "albums" -> "https://www.last.fm/music/$a/$n"
        else -> "https://www.last.fm/music/$a/_/$n"
    }
}

/** The Last.fm shoutbox page of an item. Last.fm has no API for it, so the page opens in the browser. */
fun shoutboxUrl(type: String, name: String, artist: String): String = lastFmUrl(type, name, artist) + "/+shoutbox"

@Composable
fun DetailStatChip(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, label: String, modifier: Modifier = Modifier, highlight: Boolean = false) {
    val s = MaterialTheme.colorScheme
    Column(modifier.padding(vertical = 6.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        androidx.compose.material3.Icon(icon, null, tint = if (highlight) s.primary else s.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(2.dp))
        // A new number slides in over the old one instead of replacing it at once
        val still = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
        AnimatedContent(
            value,
            transitionSpec = {
                if (still) EnterTransition.None togetherWith ExitTransition.None
                else (fadeIn(tween(240, delayMillis = 60)) + slideInVertically(tween(300)) { it / 2 }) togetherWith
                    (fadeOut(tween(120)) + slideOutVertically(tween(300)) { -it / 2 }) using SizeTransform(clip = false)
            },
            contentAlignment = Alignment.Center,
        ) { shown ->
            Text(
                shown, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, maxLines = 1,
                color = if (highlight) s.primary else s.onSurface,
            )
        }
        Text(
            label, fontSize = 11.sp, color = s.onSurfaceVariant, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Period filters: the person's own plays for this item change with the period. */
@Composable
fun PeriodRow(selected: Period, onSelect: (Period) -> Unit) {
    com.sanobld.laststats.ui.components.M3FilterGroup(
        options = Period.entries,
        selected = selected,
        onSelected = onSelect,
        label = { it.label },
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    )
}

@Composable
fun StatsRow(model: DetailModel) {
    val s = MaterialTheme.colorScheme
    val cells = ArrayList<@Composable (Modifier) -> Unit>()
    // Old numbers dim only when the new ones take a moment, so a quick change does not flicker
    val fresh by animateFloatAsState(
        if (model.refreshingUser) 0.4f else 1f,
        tween(200, delayMillis = if (model.refreshingUser) 250 else 0),
    )
    // Listeners and scrobbles of everyone, for artists, albums and tracks alike
    if (model.globalListeners > 0) {
        cells.add { m -> com.sanobld.laststats.ui.theme.M3FadeIn(m) { DetailStatChip(Icons.Rounded.People, fmtCompact(model.globalListeners), L.detailGlobalListeners, Modifier.fillMaxWidth()) } }
    }
    if (model.globalPlays > 0) {
        cells.add { m -> com.sanobld.laststats.ui.theme.M3FadeIn(m) { DetailStatChip(Icons.Rounded.PlayCircle, fmtCompact(model.globalPlays), L.detailGlobalPlays, Modifier.fillMaxWidth()) } }
    }
    cells.add { m ->
        // Loader to number with a blurred cross-fade (as in the original app).
        com.sanobld.laststats.ui.theme.M3BlurSwap(model.loadingUser, m) { loading ->
            // One height for both, so nothing under the card moves when the number arrives
            Box(Modifier.fillMaxWidth().heightIn(min = 72.dp), contentAlignment = Alignment.Center) {
                if (loading) {
                    M3Spinner(Modifier.size(20.dp), color = s.primary)
                } else {
                    DetailStatChip(
                        Icons.Rounded.Headphones,
                        if (model.userPlays > 0) fmtCompact(model.userPlays.toLong()) else "—",
                        L.detailUserPlays, Modifier.fillMaxWidth().graphicsLayer { alpha = fresh }, highlight = true,
                    )
                }
            }
        }
    }
    if (!model.loadingUser && model.hasRank) {
        cells.add { m ->
            com.sanobld.laststats.ui.theme.M3FadeIn(m) {
                DetailStatChip(
                    Icons.Rounded.Leaderboard, if (model.userRank in 1..200) "#${model.userRank}" else "—",
                    L.detailUserRank, Modifier.fillMaxWidth().graphicsLayer { alpha = fresh }, highlight = true,
                )
            }
        }
    }
    Box(
        Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 14.dp, bottomEnd = 32.dp, bottomStart = 14.dp))
            .background(accentCardColor(s.primaryContainer, s.onPrimaryContainer, s.surface)),
    ) {
        Row(Modifier.padding(vertical = 6.dp).height(IntrinsicSize.Min)) {
            for ((i, c) in cells.withIndex()) {
                c(Modifier.weight(1f))
                if (i < cells.lastIndex) {
                    Box(Modifier.width(1.dp).fillMaxHeight().background(s.outlineVariant.copy(alpha = 0.5f)))
                }
            }
        }
    }
}

private class LinkDef(val label: String, val asset: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val url: String)

/** Links to Last.fm (or MusicBrainz), Spotify, YouTube Music and a web search. [leading] sits before them. */
@Composable
fun LinksRow(model: DetailModel, leading: (@Composable () -> Unit)? = null) {
    val state = AppContainer.instance.state
    val lb = com.sanobld.laststats.core.DataSource.lb
    val q = if (model.type == "artists") model.name else "${model.name} ${model.artist}"
    val enc = encodeUrl(q)
    val mbType = when (model.type) {
        "artists" -> "artist"
        "albums" -> "release_group"
        else -> "recording"
    }
    val defs = ArrayList<LinkDef>()
    val lbType = when (model.type) {
        "artists" -> "artist"
        "albums" -> "album"
        else -> "track"
    }
    val lbLink = LinkDef("ListenBrainz", "listenbrainz", Icons.Rounded.Album, "https://listenbrainz.org/search/?search_term=$enc&search_type=$lbType")
    val lfmLink = LinkDef("Last.fm", "lastfm", Icons.Rounded.BarChart, lastFmUrl(model.type, model.name, model.artist))
    // The main service first, then the other one when it is picked in the settings
    if (lb) {
        defs.add(LinkDef("MusicBrainz", "musicbrainz", Icons.Rounded.Album, "https://musicbrainz.org/search?type=$mbType&query=$enc"))
        if (state.platformLinkEnabled("listenbrainz")) defs.add(lbLink)
        if (state.platformLinkEnabled("lastfm")) defs.add(lfmLink)
    } else {
        defs.add(lfmLink)
        if (state.platformLinkEnabled("listenbrainz")) defs.add(lbLink)
    }
    if (com.sanobld.laststats.core.DataSource.main == com.sanobld.laststats.core.Service.SONO ||
        state.platformLinkEnabled("sonosphere")
    ) {
        defs.add(LinkDef("Sonosphere", "sonosphere", Icons.Rounded.Public, "https://sonosphere.fm/search?q=$enc"))
    }
    if (state.platformLinkEnabled("spotify")) defs.add(LinkDef("Spotify", "spotify", Icons.Rounded.SpatialAudioOff, "https://open.spotify.com/search/$enc"))
    if (state.platformLinkEnabled("ytmusic")) defs.add(LinkDef("YT Music", "ytmusic", Icons.Rounded.MusicVideo, "https://music.youtube.com/search?q=$enc"))
    defs.add(LinkDef("Web", "web", Icons.Rounded.Language, "https://www.google.com/search?q=${encodeUrl("$q music")}"))
    // Smaller link buttons, so the player under them stays on screen
    // The pressed link widens, the others give way (Material 3 Expressive button group)
    com.sanobld.laststats.ui.components.M3PressRow(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
        spacing = 10.dp,
    ) {
        if (leading != null) {
            androidx.compose.foundation.layout.Box(Modifier.ownWidth(), propagateMinConstraints = true) { leading() }
        }
        for ((i, d) in defs.withIndex()) {
            val corners = when (i % 3) {
                0 -> M3Corners.all(22.dp)
                1 -> M3Corners(30.dp, 10.dp, 30.dp, 10.dp)
                else -> M3Corners.all(30.dp)
            }
            M3TonalButton(
                onClick = { M3Overlay.openUrl(d.url) },
                modifier = Modifier.weight(1f),
                radius = corners,
                height = 46.dp,
                padding = androidx.compose.foundation.layout.PaddingValues(0.dp),
            ) {
                BrandIcon(d.asset, d.icon, Modifier.align(Alignment.Center), size = 22.dp, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

/**
 * The tags of a track, album or artist. Yours come first, highlighted: they are the ones saved on your Last.fm
 * account, and a long press edits or removes them. Then the most used tags of everybody, which only Last.fm
 * changes: a long press adds one of them to yours. A tap on any tag opens its Last.fm page.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsRow(model: DetailModel) {
    // Which dialog is open: null = none, otherwise the action and the tag it started from (null for "add")
    var dialog by remember { mutableStateOf<TagDialog?>(null) }
    val mine = model.myTags
    val popular = model.tags.filterNot { p -> mine.any { it.equals(p, ignoreCase = true) } }
    val openTag = { t: String -> M3Overlay.openUrl("https://www.last.fm/tag/" + encodeUrl(t.lowercase())) }
    // One line, slid from side to side (dragged with the mouse on a computer)
    val scroll = rememberScrollState()
    Row(
        Modifier.fillMaxWidth().mouseDragScroll(scroll).horizontalScroll(scroll).padding(horizontal = 16.dp, vertical = 10.dp).animateContentSize(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (t in mine) {
            key("mine", t) {
                TagChip(
                    tag = t, mine = true,
                    onOpen = { openTag(t) },
                    onMenu = { rect ->
                        showM3Menu(
                            listOf(
                                listOf(
                                    M3MenuItem(tx("tag_menu_edit"), Icons.Rounded.Edit, onTap = { dialog = TagDialog.Edit(t) }),
                                    M3MenuItem(tx("tag_menu_remove"), Icons.Rounded.Delete, destructive = true, onTap = { model.removeTag(t) }),
                                    M3MenuItem(tx("tag_menu_add"), Icons.Rounded.Add, onTap = { dialog = TagDialog.Add }),
                                ),
                            ),
                            anchor = rect,
                        )
                    },
                )
            }
        }
        // Always there, between your tags and the popular ones (a long press on a tag edits or removes it)
        M3Chip(
            label = tx("tag_menu_add"), selected = false, compact = true, icon = Icons.Rounded.Add,
            onSelected = { dialog = TagDialog.Add },
        )
        for (t in popular) {
            key("top", t) {
                TagChip(
                    tag = t, mine = false,
                    onOpen = { openTag(t) },
                    onMenu = { rect ->
                        showM3Menu(
                            listOf(
                                listOf(
                                    M3MenuItem(tx("tag_menu_add_mine"), Icons.Rounded.Add, onTap = { model.addTag(t) }),
                                    M3MenuItem(tx("tag_menu_add"), Icons.Rounded.Edit, onTap = { dialog = TagDialog.Add }),
                                ),
                            ),
                            anchor = rect,
                        )
                    },
                )
            }
        }
    }
    when (val d = dialog) {
        null -> Unit
        is TagDialog.Add -> TagNameDialog(
            title = tx("tag_dialog_add_title"),
            confirm = tx("tag_dialog_add_confirm"),
            initial = "",
            onDismiss = { dialog = null },
            onConfirm = { model.addTag(it); dialog = null },
        )
        is TagDialog.Edit -> TagNameDialog(
            title = tx("tag_dialog_edit_title"),
            confirm = tx("tag_dialog_edit_confirm"),
            initial = d.tag,
            onDismiss = { dialog = null },
            onConfirm = { model.editTag(d.tag, it); dialog = null },
        )
    }
}

private sealed interface TagDialog {
    data object Add : TagDialog
    class Edit(val tag: String) : TagDialog
}

/**
 * One tag bubble. The chip itself is only drawn; a transparent layer on top reads the tap
 * (open the tag page) and the long press (open the actions menu next to the bubble).
 */
@Composable
private fun TagChip(tag: String, mine: Boolean, onOpen: () -> Unit, onMenu: (androidx.compose.ui.geometry.Rect?) -> Unit) {
    val haptic = rememberHaptics()
    val anchor = remember { M3MenuAnchor() }
    Box(Modifier.m3MenuAnchor(anchor)) {
        // Yours are drawn selected, with a person mark; the popular ones stay plain
        M3Chip(label = tag, selected = mine, compact = true, onSelected = null, icon = if (mine) Icons.Rounded.Person else null)
        Box(
            Modifier.matchParentSize().clip(RoundedCornerShape(10.dp)).combinedClickable(
                onClick = onOpen,
                onLongClick = {
                    haptic(M3Haptic.Medium)
                    onMenu(anchor.rect)
                },
            ),
        )
    }
}

/** Text field dialog used to add a tag or to rename one. One tag at a time. */
@Composable
private fun TagNameDialog(title: String, confirm: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val valid = text.isNotBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                // Commas are the separator of the Last.fm API, so they cannot be typed
                onValueChange = { text = it.replace(",", "").take(MAX_TAG_LENGTH) },
                singleLine = true,
                label = { Text(tx("tag_dialog_label")) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (valid) onConfirm(text) }),
            )
        },
        confirmButton = {
            com.sanobld.laststats.ui.components.M3DialogButtons(
                dismissLabel = tx("tag_dialog_cancel"),
                onDismiss = onDismiss,
                confirmLabel = confirm,
                onConfirm = { onConfirm(text) },
                confirmEnabled = valid,
            )
        },
    )
}

private const val MAX_TAG_LENGTH = 100

/**
 * Card colour: the soft see-through look, but never so faint that the text colour (onPrimaryContainer)
 * becomes hard to read. The container gets more solid until the contrast is at least 4.5:1.
 */
private fun accentCardColor(container: androidx.compose.ui.graphics.Color, text: androidx.compose.ui.graphics.Color, base: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color {
    fun ratio(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Float {
        val l1 = a.luminance() + 0.05f
        val l2 = b.luminance() + 0.05f
        return if (l1 > l2) l1 / l2 else l2 / l1
    }
    var alpha = 0.55f
    while (alpha < 1f) {
        val bg = container.copy(alpha = alpha).compositeOver(base)
        if (ratio(text, bg) >= 4.5f) return container.copy(alpha = alpha)
        alpha += 0.05f
    }
    return container
}

/** A rounded card in the tone of the page, used by the bio, the lyrics and the shoutbox. */
@Composable
fun AccentCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val s = MaterialTheme.colorScheme
    Column(
        modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp).fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 14.dp, bottomEnd = 32.dp, bottomStart = 14.dp))
            .background(s.primaryContainer.copy(alpha = 0.55f))
            .padding(18.dp),
    ) { content() }
}

@Composable
fun SmallPill(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val haptic = com.sanobld.laststats.core.rememberHaptics()
    // Same press as every button of the app: the pill squares up under the finger,
    // and a new label slides in (Lire la suite ⇄ Réduire) instead of swapping at once.
    com.sanobld.laststats.ui.components.M3TonalButton(
        onClick = { haptic(com.sanobld.laststats.core.M3Haptic.Light); onClick() },
        color = s.primary, height = 36.dp,
        radius = M3Corners.all(18.dp), pressedRadius = M3Corners.all(8.dp),
        padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp),
    ) {
        androidx.compose.animation.AnimatedContent(
            targetState = label to icon,
            modifier = Modifier.align(Alignment.Center),
            transitionSpec = {
                (androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(220)) +
                    androidx.compose.animation.slideInVertically { it / 2 }) togetherWith
                    (androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(150)) +
                        androidx.compose.animation.slideOutVertically { -it / 2 }) using
                    androidx.compose.animation.SizeTransform(clip = false)
            },
            label = "pill",
        ) { (l, ic) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(ic, null, tint = s.onPrimary, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(l, color = s.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Lines shown before "read more" (Metrolist's ExpandableText clamps by lines, not by characters). */
private const val BIO_PREVIEW_LINES = 6

@Composable
fun BioCard(model: DetailModel) {
    val s = MaterialTheme.colorScheme
    var expanded by remember(model.name) { mutableStateOf(false) }
    val text = if (model.showTranslated && model.translated.isNotEmpty()) model.translated else model.bio
    val url = if (model.bioFromWiki) model.wikiUrl else lastFmUrl(model.type, model.name, model.artist)
    AccentCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                L.detailBiography, Modifier.weight(1f), fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleMedium, color = s.onPrimaryContainer,
            )
            com.sanobld.laststats.ui.components.M3PressRow(fill = false, spacing = 3.dp, expandedRatio = 0.3f, minGrowth = 14.dp, maxShrink = 0f) {
                M3TonalButton(
                    onClick = { M3Overlay.openUrl(url) }, color = s.secondaryContainer, width = 48.dp, height = 40.dp,
                    modifier = Modifier.ownWidth(), radius = M3Corners(20.dp, 8.dp, 8.dp, 20.dp),
                    padding = androidx.compose.foundation.layout.PaddingValues(0.dp),
                ) {
                    androidx.compose.material3.Icon(Icons.Rounded.OpenInNew, null, tint = s.onSecondaryContainer, modifier = Modifier.size(20.dp).align(Alignment.Center))
                }
                M3TonalButton(
                    onClick = { if (!model.translating) model.toggleTranslate() }, color = if (model.showTranslated) s.primary else s.secondaryContainer, height = 40.dp,
                    modifier = Modifier.ownWidth(), radius = M3Corners(8.dp, 20.dp, 20.dp, 8.dp),
                    padding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp),
                ) {
                    val ink = if (model.showTranslated) s.onPrimary else s.onSecondaryContainer
                    Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                        if (model.translating) {
                            M3Spinner(Modifier.size(20.dp), color = ink)
                        } else {
                            androidx.compose.material3.Icon(
                                if (model.showTranslated) Icons.Rounded.Undo else Icons.Rounded.Translate,
                                null, tint = ink, modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (model.showTranslated) L.detailShowOriginal else L.detailTranslate,
                            color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // From Metrolist's ExpandableText: the text is cut at a line, with the system ellipsis, and the
        // "read more" pill only shows when lines are really hidden. The whole text can be tapped too.
        var overflows by remember(text) { mutableStateOf(false) }
        val unroll = rememberUnroll(expanded, model.name)
        // The second animation is for a translation of another length, never while sliding
        FadingText(text, if (unroll.sliding) Modifier else Modifier.animateContentSize()) { shown ->
        Text(
            shown,
            Modifier.fillMaxWidth()
                .then(unroll.modifier)
                .then(
                    if (overflows) {
                        Modifier.clickable(
                            onClickLabel = if (expanded) L.detailBioReadLess else L.detailBioReadMore,
                        ) { expanded = !expanded }
                    } else Modifier,
                ),
            style = MaterialTheme.typography.bodyMedium, color = s.onPrimaryContainer, lineHeight = 22.sp,
            maxLines = if (unroll.showAll) Int.MAX_VALUE else BIO_PREVIEW_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layout ->
                if (!expanded && shown == text) overflows = layout.hasVisualOverflow || layout.lineCount > BIO_PREVIEW_LINES
            },
        )
        }
        Spacer(Modifier.height(10.dp))
        if (overflows) {
            SmallPill(
                if (expanded) L.detailBioReadLess else L.detailBioReadMore,
                if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            ) { expanded = !expanded }
            Spacer(Modifier.height(6.dp))
        }
        val source = if (model.bioFromWiki) {
            if (model.showTranslated) tx("bio_src_wiki_orig") else tx("bio_src_wiki")
        } else {
            if (model.showTranslated) tx("ui_original_text_last_fm_") else tx("ui_source_last_fm")
        }
        Text(source, fontSize = 11.sp, color = s.onPrimaryContainer.copy(alpha = 0.7f))
    }
}

/** One row of a list in the detail page: number, picture, two lines and a value on the right. */
@Composable
fun ItemTile(
    index: Int,
    title: String,
    subtitle: String,
    trailing: String,
    imageUrl: String,
    fraction: Float?,
    type: String = "",
    /** Artist used to find the picture when [subtitle] is not the artist (an album name, say). */
    artist: String? = null,
    onClick: () -> Unit,
) {
    val s = MaterialTheme.colorScheme
    // Missing pictures (Last.fm gives none for artists) are looked up like everywhere else
    val shown = if (type.isNotEmpty()) {
        com.sanobld.laststats.ui.components.rememberResolvedImage(type, title, artist ?: subtitle, imageUrl).value
    } else {
        imageUrl
    }
    // Solid tonal row (the see-through one let the page picture show behind the text)
    Row(
        Modifier.padding(bottom = 8.dp).fillMaxWidth()
            .m3Clickable(onClick, shape = RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp)).background(s.surfaceContainer)
            .then(com.sanobld.laststats.ui.components.oledEdge(s.surfaceContainer, RoundedCornerShape(24.dp)))
            .padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${index + 1}", Modifier.width(22.dp), textAlign = TextAlign.Center, color = s.primary, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        Spacer(Modifier.width(8.dp))
        M3NetImage(shown, 48.dp, seed = title)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
            if (subtitle.isNotEmpty()) {
                Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis, color = s.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            if (fraction != null) {
                Spacer(Modifier.height(5.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(s.primary.copy(alpha = 0.15f))) {
                    Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).height(4.dp).clip(RoundedCornerShape(2.dp)).background(s.primary))
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(trailing, color = s.primary, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier.padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
        fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleMedium,
    )
}

/** What a text that opens and closes needs: see [rememberUnroll]. */
internal class Unroll(
    /** Lay out every line: open, or still sliding. */
    val showAll: Boolean,
    val sliding: Boolean,
    val modifier: Modifier,
)

/**
 * One single motion opens and closes a long text: every line stays laid out while the card slides
 * over them, and the closed text (with its "…") only comes back once the slide is over.
 */
@Composable
internal fun rememberUnroll(expanded: Boolean, key: Any): Unroll {
    val still = com.sanobld.laststats.ui.theme.LocalReducedMotion.current
    val open by androidx.compose.animation.core.animateFloatAsState(
        if (expanded) 1f else 0f,
        if (still) androidx.compose.animation.core.snap()
        else androidx.compose.animation.core.tween(350, easing = androidx.compose.animation.core.FastOutSlowInEasing),
    )
    val closedHeight = remember(key) { intArrayOf(0) }
    val modifier = Modifier.clipToBounds().layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        if (!expanded && open == 0f) closedHeight[0] = placeable.height
        val from = closedHeight[0].coerceAtMost(placeable.height)
        val height = if (from == 0 || open == 1f) placeable.height
        else from + ((placeable.height - from) * open).toInt()
        layout(placeable.width, height) { placeable.place(0, 0) }
    }
    return Unroll(expanded || open > 0f, if (expanded) open < 1f else open > 0f, modifier)
}

/** A text that is replaced (the translation arriving, or going back) melts into the new one. */
@Composable
internal fun FadingText(text: String, modifier: Modifier = Modifier, content: @Composable (String) -> Unit) {
    if (com.sanobld.laststats.ui.theme.LocalReducedMotion.current) {
        content(text)
        return
    }
    Crossfade(text, modifier, androidx.compose.animation.core.tween(450)) { content(it) }
}
