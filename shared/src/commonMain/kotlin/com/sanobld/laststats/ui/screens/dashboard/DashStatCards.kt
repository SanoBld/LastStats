package com.sanobld.laststats.ui.screens.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Today
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.core.fmtCompact
import com.sanobld.laststats.core.fmtDayMonthYear
import com.sanobld.laststats.core.fmtFull
import com.sanobld.laststats.core.fmtTrackDateLocal
import com.sanobld.laststats.ui.components.M3PressCard
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** Which screen a tapped card opens. */
sealed interface StatTarget {
    data class Artist(val name: String) : StatTarget
    data class Album(val name: String, val artist: String) : StatTarget
    data class Track(val name: String, val artist: String) : StatTarget
    data object Favorites : StatTarget
}

/** One card of the stat grid. [rawInt] makes the value count up. */
data class StatCardData(
    val id: String,
    val icon: ImageVector,
    val label: String,
    val value: String,
    val sub: String? = null,
    val rawInt: Long? = null,
    val prefix: String = "",
    val suffix: String = "",
    val target: StatTarget? = null,
)

/** Cards of a new user. Favourites stay off until the user turns them on. */
val DefaultStatCards = listOf("top_artist", "top_album", "top_track", "last_track")

/** The defaults before favourites were turned off, kept for users who already had them. */
val LegacyDefaultStatCards = DefaultStatCards + "favorites_count"

private const val DASH = "—"

/** Builds the cards for the ids the user picked. Unknown ids and hidden cards are skipped. */
fun buildStatCards(
    ids: List<String>,
    state: DashboardState,
    favoritesEnabled: Boolean,
    showFavoritesStat: Boolean,
): List<StatCardData> {
    val plays = L.commonPlays
    val user = state.user
    val out = ArrayList<StatCardData>()
    for (id in ids) {
        val card: StatCardData? = when (id) {
            "top_artist" -> {
                val a = state.topArtist
                StatCardData(id, Icons.Rounded.Mic, L.dashArtist1, a?.name ?: DASH,
                    a?.let { "${fmtCompact(it.playCount)} $plays" }, target = a?.let { StatTarget.Artist(it.name) })
            }
            "top_album" -> {
                val a = state.topAlbum
                StatCardData(id, Icons.Rounded.Album, L.dashAlbum1, a?.name ?: DASH,
                    a?.artist?.takeIf { it.isNotEmpty() }, target = a?.let { StatTarget.Album(it.name, it.artist) })
            }
            "top_track" -> {
                val t = state.topTrack
                StatCardData(id, Icons.Rounded.MusicNote, L.dashTrack1, t?.name ?: DASH,
                    t?.let { "${fmtCompact(it.playCount)} $plays" }, target = t?.let { StatTarget.Track(it.name, it.artist) })
            }
            "last_track" -> {
                val t = state.recent.firstOrNull()
                StatCardData(id, Icons.Rounded.History, L.dashLastTrack, t?.name ?: DASH,
                    t?.let { fmtTrackDateLocal(it.playedAt, it.playedAtText) }.takeIf { !it.isNullOrEmpty() },
                    target = t?.let { StatTarget.Track(it.name, it.artist) })
            }
            "total" -> StatCardData(id, Icons.Rounded.GraphicEq, L.dashTotalScrobblesLabel, fmtFull(state.total), rawInt = state.total)
            "avg_day" -> {
                val v = kotlin.math.round(state.avgPerDay).toLong()
                StatCardData(id, Icons.Rounded.Bolt, L.dashScrobblesPerDay, "~" + fmtCompact(v), rawInt = v, prefix = "~")
            }
            "avg_week" -> StatCardData(id, Icons.Rounded.DateRange, L.dashPerWeek, "~" + fmtCompact(state.weekly), rawInt = state.weekly.toLong(), prefix = "~")
            "favorites_count" ->
                if (!favoritesEnabled || !showFavoritesStat) null
                else StatCardData(
                    id, Icons.Rounded.Favorite, L.favSectionTitle, fmtFull(state.lovedCount),
                    // The last loved track, so the card says more than a bare number
                    sub = state.lastLoved?.let { tx("dash_fav_last", mapOf("name" to it.name, "artist" to it.artist)) }
                        ?: tx("dash_fav_tracks"),
                    rawInt = state.lovedCount.toLong(), target = StatTarget.Favorites,
                )
            "days_active" -> StatCardData(id, Icons.Rounded.Today, L.dashDaysActive, "${state.days} d", rawInt = state.days.toLong(), suffix = " d")
            "since" -> {
                val reg = user?.registeredAt ?: 0L
                val text = if (reg > 0) fmtDayMonthYear(Instant.fromEpochSeconds(reg).toLocalDateTime(TimeZone.currentSystemDefault()).date) else DASH
                StatCardData(id, Icons.Rounded.CalendarMonth, L.dashMemberSinceLabel, text)
            }
            "country" -> {
                val c = user?.country.orEmpty()
                StatCardData(id, Icons.Rounded.Public, L.dashCountryLabel, if (c.isNotEmpty() && c != "None") c else DASH)
            }
            "top_artist_week" -> {
                val a = state.week.artist
                StatCardData(id, Icons.Rounded.Mic, L.dashArtistWeekLabel, a?.name ?: DASH,
                    a?.let { "${fmtCompact(it.playCount)} $plays" }, target = a?.let { StatTarget.Artist(it.name) })
            }
            "top_album_week" -> {
                val a = state.week.album
                StatCardData(id, Icons.Rounded.Album, L.dashAlbumWeekLabel, a?.name ?: DASH,
                    a?.artist?.takeIf { it.isNotEmpty() }, target = a?.let { StatTarget.Album(it.name, it.artist) })
            }
            "top_track_week" -> {
                val t = state.week.track
                StatCardData(id, Icons.Rounded.MusicNote, L.dashTrackWeekLabel, t?.name ?: DASH,
                    t?.let { "${fmtCompact(it.playCount)} $plays" }, target = t?.let { StatTarget.Track(it.name, it.artist) })
            }
            else -> null
        }
        if (card != null) out += card
    }
    return out
}

/** Number that counts up to [target] once, then follows changes. */
@Composable
fun RollingNumber(
    target: Long, prefix: String, suffix: String, modifier: Modifier = Modifier,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.titleLarge,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
    var start by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { start = true }
    val v by animateFloatAsState(
        targetValue = if (start) target.toFloat() else 0f,
        animationSpec = tween(900, easing = FastOutSlowInEasing),
        label = "roll",
    )
    Text(
        text = prefix + fmtFull(v.toLong()) + suffix,
        modifier = modifier,
        style = style,
        color = color,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

/** One stat card. */
@Composable
fun DashStatCard(data: StatCardData, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val scheme = MaterialTheme.colorScheme
    // Same height for every card, so the grid lines up whatever the text
    M3PressCard(modifier = modifier.fillMaxWidth().height(122.dp), color = scheme.surfaceContainer, radius = 24.dp, padding = 14.dp, onClick = onClick) {
        Column(Modifier.fillMaxSize()) {
            Row {
                Icon(data.icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(data.label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.size(8.dp))
            if (data.rawInt != null) {
                RollingNumber(data.rawInt, data.prefix, data.suffix)
            } else {
                Text(data.value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.weight(1f))
            if (!data.sub.isNullOrEmpty()) {
                Text(data.sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * One stat card in the colours of the theme: each card takes the next accent (primary, secondary,
 * tertiary) as a soft wash, its icon sits in a tinted square, numbers are big and coloured, and the
 * cards about an artist, album or track show its picture.
 */
@Composable
fun DashStatCardColorful(data: StatCardData, index: Int, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val s = MaterialTheme.colorScheme
    val accent = when (index % 3) {
        0 -> s.primary
        1 -> s.secondary
        else -> s.tertiary
    }
    val bg = accent.copy(alpha = 0.12f).compositeOver(s.surfaceContainer)
    val picture: Triple<String, String, String>? = when (val tg = data.target) {
        is StatTarget.Artist -> Triple("artists", tg.name, "")
        is StatTarget.Album -> Triple("albums", tg.name, tg.artist)
        is StatTarget.Track -> Triple("tracks", tg.name, tg.artist)
        else -> null
    }
    M3PressCard(modifier = modifier.fillMaxWidth().height(132.dp), color = bg, radius = 26.dp, padding = 14.dp, onClick = onClick) {
        Column(Modifier.fillMaxSize()) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                if (picture != null) {
                    val art by com.sanobld.laststats.ui.components.rememberResolvedImage(picture.first, picture.second, picture.third)
                    com.sanobld.laststats.ui.components.M3NetImage(
                        url = art, size = 40.dp, seed = picture.second + picture.third, label = picture.second,
                        fallback = { IconSquare(data.icon, accent) },
                    )
                } else {
                    IconSquare(data.icon, accent)
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    data.label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
                    color = s.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.weight(1f))
            if (data.rawInt != null) {
                RollingNumber(data.rawInt, data.prefix, data.suffix, style = MaterialTheme.typography.headlineSmall, color = accent)
            } else {
                Text(data.value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (!data.sub.isNullOrEmpty()) {
                Text(data.sub, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun IconSquare(icon: ImageVector, accent: androidx.compose.ui.graphics.Color) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(40.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(14.dp)).background(accent.copy(alpha = 0.18f)),
        contentAlignment = androidx.compose.ui.Alignment.Center,
    ) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp))
    }
}

