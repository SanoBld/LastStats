package com.sanobld.laststats.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.rounded.ChevronRight
import com.sanobld.laststats.ui.components.RichText
import com.sanobld.laststats.ui.components.MapCamera
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.layout.ContentScale
import com.sanobld.laststats.ui.components.NetImageState
import com.sanobld.laststats.ui.components.rememberNetImage
import com.sanobld.laststats.ui.components.TileMap
import com.sanobld.laststats.ui.components.MapPin
import com.sanobld.laststats.ui.components.GluedButtons
import com.sanobld.laststats.ui.components.Glued
import com.sanobld.laststats.system.rememberLocationRequest
import com.sanobld.laststats.system.LocationAnswer
import com.sanobld.laststats.data.remote.ApiHttp
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.LocaleManager
import com.sanobld.laststats.core.nowSeconds
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.remote.ConcertCity
import com.sanobld.laststats.data.remote.ConcertService
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.Show
import com.sanobld.laststats.data.remote.nearFirst
import com.sanobld.laststats.data.repository.LibraryRepository
import com.sanobld.laststats.ui.components.M3DialogButtons
import com.sanobld.laststats.ui.components.M3FilterGroup
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3LinearProgress
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.ui.components.M3TabSwitch
import com.sanobld.laststats.ui.components.PageScaffold
import com.sanobld.laststats.ui.navigation.DetailLauncher
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

internal fun concertsToday(): LocalDate =
    Instant.fromEpochSeconds(nowSeconds()).toLocalDateTime(TimeZone.currentSystemDefault()).date

fun openConcerts(service: LastFmService, nav: NavController) {
    nav.push("detail:concerts") { ConcertsPage(service, it) }
}

internal fun openShow(show: Show, nav: NavController) {
    nav.push("detail:concert:${show.id}") { ShowPageScreen(show, it) }
}

internal fun dateText(d: LocalDate): String = "${d.dayOfMonth} ${L.monthsFull.getOrElse(d.monthNumber) { "" }} ${d.year}"

private fun statusText(show: Show): String? = when {
    show.cancelled -> tx("dt_events_cancelled")
    show.postponed -> tx("dt_show_postponed")
    show.soldOut -> tx("dt_show_soldout")
    else -> null
}

/** One concert: date block, name, venue, town and distance. A tap opens its page. */
@Composable
internal fun ShowRow(show: Show, nav: NavController) {
    val s = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .m3Clickable({ openShow(show, nav) }, shape = RoundedCornerShape(16.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.widthIn(min = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                L.months.getOrElse(show.date.monthNumber) { "" }.uppercase(),
                style = MaterialTheme.typography.labelMedium, color = s.primary, fontWeight = FontWeight.Bold,
            )
            Text("${show.date.dayOfMonth}", fontSize = 24.sp, fontWeight = FontWeight.Medium, color = s.onSurface)
            Text("${show.date.year}", style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(
                show.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                textDecoration = if (show.cancelled) TextDecoration.LineThrough else null,
            )
            val where = listOf(show.venue, show.city).filter { it.isNotEmpty() }.distinct().joinToString(", ")
            if (where.isNotEmpty()) {
                Text(where, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (show.km != null) {
                Text(
                    tx(if (show.near) "dt_near" else "dt_far", mapOf("n" to "${show.km}")),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    color = if (show.near) s.primary else s.onSurfaceVariant,
                )
            }
            statusText(show)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = s.error) }
        }
    }
}

/** Everything known about one concert: the artist, the place on the map, booking and the organiser's text. */
@Composable
private fun ShowPageScreen(first: Show, nav: NavController) {
    var show by remember { mutableStateOf(first) }
    LaunchedEffect(first.id) { show = ConcertService.placed(first) }
    PageScaffold(title = tx("dt_show_t"), onBack = { nav.pop() }, compact = true) { pad ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            val wide = maxWidth >= 840.dp
            Column(
                Modifier.widthIn(max = if (wide) 1080.dp else 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            ) {
                if (wide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        Column(Modifier.weight(1f)) { ShowFacts(show) }
                        Column(Modifier.weight(1f)) { ShowMore(show) }
                    }
                } else {
                    ShowFacts(show)
                    Spacer(Modifier.height(16.dp))
                    ShowMore(show)
                }
                Spacer(Modifier.height(16.dp))
                Text(tx("dt_concerts_src"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

/** Picture, name, date, venue and the buttons. */
@Composable
private fun ShowFacts(show: Show) {
    val s = MaterialTheme.colorScheme
    ShowHeader(show)
    Text(show.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, color = s.onSurface)
    Spacer(Modifier.height(8.dp))
    Text(
        listOf(dateText(show.date), show.time).filter { it.isNotEmpty() }.joinToString(" · "),
        style = MaterialTheme.typography.titleMedium, color = s.primary, fontWeight = FontWeight.Bold,
    )
    statusText(show)?.let { Text(it, style = MaterialTheme.typography.titleSmall, color = s.error) }
    Spacer(Modifier.height(8.dp))
    if (show.venue.isNotEmpty()) Text(show.venue, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = s.onSurface)
    val address = show.address.ifEmpty { show.city }
    if (address.isNotEmpty()) Text(address, style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
    show.km?.let { Text(tx("dt_far", mapOf("n" to "$it")), style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant) }
    if (show.price.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        RichText(show.price)
    }
    Spacer(Modifier.height(16.dp))
    val lat = show.lat
    val lon = show.lon
    GluedButtons(
        listOfNotNull(
            show.ticketUrl.takeIf { it.isNotEmpty() }?.let { url ->
                Glued(tx("dt_show_tickets"), Icons.Rounded.ConfirmationNumber, main = true) { M3Overlay.openUrl(url) }
            },
            if (lat != null && lon != null) Glued(tx("dt_show_route"), Icons.Rounded.Directions) {
                // The venue by its name when only the town is known
                val to = if (show.approx) "query=" + ApiHttp.encode("${show.venue} ${show.city}") else "query=$lat%2C$lon"
                M3Overlay.openUrl("https://www.google.com/maps/search/?api=1&$to")
            } else null,
            show.pageUrl.takeIf { it.isNotEmpty() }?.let { url ->
                Glued(tx("dt_show_page"), Icons.Rounded.OpenInNew) { M3Overlay.openUrl(url) }
            },
        ),
    )
}

/** The artist's page, the map and the description. */
@Composable
private fun ShowMore(show: Show) {
    val s = MaterialTheme.colorScheme
    val name = ConcertService.headliner(show)
    val photo = rememberArtistPhoto(show)
    // Offered when the name is an artist for sure: asked from their page, or known to Deezer
    if (show.artist.isNotEmpty() || photo.isNotEmpty()) {
        ArtistLink(name, photo)
        Spacer(Modifier.height(16.dp))
    }
    val lat = show.lat
    val lon = show.lon
    if (lat != null && lon != null) {
        val zoom = if (show.approx) 9.5f else 10.5f
        val camera = remember(lat, lon) { MapCamera(lat, lon, zoom) }
        TileMap(
            camera, listOf(MapPin(show.id, lat, lon)), Modifier.fillMaxWidth().height(260.dp),
            onHome = { camera.goTo(lat, lon, zoom) }, inScroll = true,
        )
        if (show.approx) {
            Text(tx("dt_map_town"), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
    }
    val text = show.html.ifEmpty { show.description.ifEmpty { show.summary } }
    if (text.isNotEmpty()) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(s.surfaceContainer).padding(18.dp)) {
            Text(tx("dt_about"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = s.primary)
            Spacer(Modifier.height(10.dp))
            RichText(text)
        }
    }
}

/** The artist, one tap from their page in the app. */
@Composable
internal fun ArtistLink(name: String, photo: String) {
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth().m3Clickable({ DetailLauncher.open("artists", name, name) }, shape = shape)
            .clip(shape).background(s.secondaryContainer).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtistDot(photo, 56)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = s.onSecondaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(tx("dt_see_artist"), style = MaterialTheme.typography.bodySmall, color = s.onSecondaryContainer)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = s.onSecondaryContainer)
    }
}

@Composable
internal fun ArtistDot(photo: String, size: Int) {
    val s = MaterialTheme.colorScheme
    val round = Modifier.size(size.dp).clip(CircleShape)
    if (photo.isNotEmpty()) {
        Photo(photo, 300, round)
    } else {
        Box(round.background(s.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Mic, null, tint = s.onSurfaceVariant)
        }
    }
}

/** Type a town, pick it in the list. */
@Composable
internal fun CityDialog(onDismiss: () -> Unit, onPick: (ConcertCity) -> Unit) {
    var text by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<ConcertCity>?>(null) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }
    val settings = AppContainer.instance.settings
    // "Where I am" instead of typing: saved like a picked town
    val locate = rememberLocationRequest { answer ->
        locating = false
        when (answer) {
            is LocationAnswer.Found -> onPick(ConcertService.setHere(settings, tx("dt_here"), answer.lat, answer.lon))
            else -> message = tx("dt_here_denied")
        }
    }
    fun search() {
        if (text.isBlank()) return
        scope.launch {
            val found = ConcertService.searchCity(text, LocaleManager.code.value)
            results = found
            message = when {
                found == null -> tx("dt_city_error")
                found.isEmpty() -> tx("dt_city_none")
                else -> ""
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tx("dt_city_t")) },
        text = {
            Column {
                if (locate != null) {
                    GluedButtons(
                        listOf(Glued(tx(if (locating) "dt_locating" else "dt_use_here"), Icons.Rounded.MyLocation, main = true) {
                            locating = true
                            message = ""
                            locate()
                        }),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = text, onValueChange = { text = it.take(60) }, singleLine = true,
                    label = { Text(tx("dt_city_label")) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { search() }),
                )
                if (message.isNotEmpty()) Text(message, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
                for (c in results.orEmpty()) {
                    Text(
                        c.label,
                        Modifier.fillMaxWidth().m3Clickable({ onPick(c) }, shape = RoundedCornerShape(12.dp)).padding(12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
                Text(tx("dt_city_note"), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            M3DialogButtons(
                dismissLabel = L.commonCancel, onDismiss = onDismiss,
                confirmLabel = tx("dt_city_search"), onConfirm = { search() },
                confirmEnabled = text.isNotBlank(),
            )
        },
    )
}

/** The artist's picture when we know who plays, empty while it loads or when unknown. */
@Composable
internal fun rememberArtistPhoto(show: Show): String {
    val name = ConcertService.headliner(show)
    var url by remember(name) { mutableStateOf("") }
    LaunchedEffect(name) { url = ConcertService.photo(name) }
    return url
}

/**
 * Top of a concert's page. Agencies' posters are tiny (about 220 px): the artist's large photo is shown when
 * there is one, else the whole poster at a size where it stays sharp.
 */
@Composable
private fun ShowHeader(show: Show) {
    val photo = rememberArtistPhoto(show)
    val shape = RoundedCornerShape(28.dp)
    if (photo.isNotEmpty()) {
        Photo(photo, 1200, Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(shape), BiasAlignment(0f, -0.4f))
        Spacer(Modifier.height(16.dp))
    } else if (show.image.isNotEmpty()) {
        Box(
            Modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val state = rememberNetImage(show.image, 1200)
            val box = Modifier.widthIn(max = 240.dp).fillMaxWidth()
            if (state is NetImageState.Ready) {
                val ratio = state.bitmap.width.toFloat() / state.bitmap.height.coerceAtLeast(1)
                Image(state.bitmap, null, box.aspectRatio(ratio).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Fit)
            } else {
                Box(box.aspectRatio(1f))
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** The day on a small tile, laid over a picture. */
@Composable
private fun DateBadge(date: LocalDate, modifier: Modifier) {
    val s = MaterialTheme.colorScheme
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(s.surface.copy(alpha = 0.92f)).padding(horizontal = 8.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("${date.dayOfMonth}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = s.onSurface)
        Text(
            L.months.getOrElse(date.monthNumber) { "" }.uppercase(),
            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = s.primary,
        )
    }
}

/** A picture, then what, where and how far. */
@Composable
internal fun ShowCard(show: Show, nav: NavController, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    val photo = rememberArtistPhoto(show)
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier.fillMaxWidth()
            .m3Clickable({ openShow(show, nav) }, shape = shape)
            .clip(shape).background(s.surfaceContainer).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val tile = Modifier.size(104.dp).clip(RoundedCornerShape(18.dp))
        Box {
            val url = photo.ifEmpty { show.image }
            if (url.isNotEmpty()) {
                Photo(url, 400, tile)
            } else {
                Box(tile.background(s.secondaryContainer), contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Mic, null, Modifier.size(36.dp), tint = s.onSecondaryContainer)
                }
            }
            DateBadge(show.date, Modifier.align(Alignment.BottomStart).padding(6.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                show.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, color = s.onSurface,
                maxLines = 2, overflow = TextOverflow.Ellipsis,
                textDecoration = if (show.cancelled) TextDecoration.LineThrough else null,
            )
            val where = listOf(show.venue, show.city).filter { it.isNotEmpty() }.distinct().joinToString(", ")
            if (where.isNotEmpty()) {
                Text(where, style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val km = show.km
            if (km != null) {
                Text(
                    tx(if (show.near) "dt_near" else "dt_far", mapOf("n" to "$km")),
                    Modifier.padding(top = 4.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (show.near) s.primaryContainer else s.surfaceContainerHighest)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                    color = if (show.near) s.onPrimaryContainer else s.onSurfaceVariant,
                )
            }
            statusText(show)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = s.error) }
        }
    }
}

/** The cards month by month (or in the given order), two side by side on a wide window. */
internal fun LazyListScope.showList(prefix: String, shows: List<Show>, columns: Int, nav: NavController) {
    // nearFirst() lists can go back in time: a month then gets one header in each group
    val groups = ArrayList<MutableList<Show>>()
    for (show in shows) {
        val last = groups.lastOrNull()?.first()
        if (last != null && last.date.year == show.date.year && last.date.monthNumber == show.date.monthNumber && last.near == show.near) {
            groups.last().add(show)
        } else {
            groups.add(mutableListOf(show))
        }
    }
    for (group in groups) {
        val first = group.first()
        item(key = "${prefix}h_${first.id}") {
            Text(
                "${L.cap(L.monthsFull.getOrElse(first.date.monthNumber) { "" })} ${first.date.year}",
                Modifier.padding(start = 4.dp, top = 8.dp),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        items(group.chunked(columns), key = { "$prefix${it.first().id}" }) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (show in row) ShowCard(show, nav, Modifier.weight(1f))
                if (row.size < columns) Spacer(Modifier.weight((columns - row.size).toFloat()))
            }
        }
    }
}
