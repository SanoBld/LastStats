package com.sanobld.laststats.ui.screens.detail

import androidx.compose.foundation.background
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

/** How many of the most played artists the "My artists" tab looks up. */
private const val TOP_ARTISTS = 20
/** Artists looked up at the same time. */
private const val PARALLEL = 4

internal fun concertsToday(): LocalDate =
    Instant.fromEpochSeconds(nowSeconds()).toLocalDateTime(TimeZone.currentSystemDefault()).date

fun openConcerts(service: LastFmService, nav: NavController) {
    nav.push("detail:concerts") { ConcertsPage(service, it) }
}

internal fun openShow(show: Show, nav: NavController) {
    nav.push("detail:concert:${show.id}") { ShowPageScreen(show, it) }
}

private fun dateText(d: LocalDate): String = "${d.dayOfMonth} ${L.months.getOrElse(d.monthNumber) { "" }} ${d.year}"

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

/** Everything known about one concert, with booking and map. */
@Composable
private fun ShowPageScreen(first: Show, nav: NavController) {
    val s = MaterialTheme.colorScheme
    var show by remember { mutableStateOf(first) }
    LaunchedEffect(first.id) { show = ConcertService.placed(first) }
    PageScaffold(title = tx("dt_show_t"), onBack = { nav.pop() }, compact = true) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp)) {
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
                if (show.km != null) {
                    Text(tx("dt_far", mapOf("n" to "${show.km}")), style = MaterialTheme.typography.bodyMedium, color = s.onSurfaceVariant)
                }
                if (show.price.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(show.price, style = MaterialTheme.typography.bodyMedium, color = s.onSurface)
                }
                val lat = show.lat
                val lon = show.lon
                if (lat != null && lon != null) {
                    Spacer(Modifier.height(16.dp))
                    TileMap(lat, lon, if (show.approx) 9.5f else 10.5f, listOf(MapPin(show.id, lat, lon)), Modifier.fillMaxWidth().height(260.dp))
                    if (show.approx) {
                        Text(tx("dt_map_town"), Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.height(16.dp))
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
                        show.artist.takeIf { it.isNotEmpty() }?.let { name ->
                            Glued(name, Icons.Rounded.Mic) { DetailLauncher.open("artists", name, name) }
                        },
                        show.pageUrl.takeIf { it.isNotEmpty() }?.let { url ->
                            Glued(tx("dt_show_page"), Icons.Rounded.OpenInNew) { M3Overlay.openUrl(url) }
                        },
                    ),
                )
                val text = show.description.ifEmpty { show.summary }
                if (text.isNotEmpty()) {
                    Spacer(Modifier.height(16.dp))
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = s.onSurface)
                }
                Spacer(Modifier.height(16.dp))
                Text(tx("dt_concerts_src"), style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
                Spacer(Modifier.height(32.dp))
            }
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

/** Concerts: around the town, a search, and those of the most played artists (imported history counted). */
@Composable
fun ConcertsPage(service: LastFmService, nav: NavController) {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    var city by remember { mutableStateOf(ConcertService.city(settings)) }
    var askCity by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var denied by remember { mutableStateOf(false) }
    var onMap by rememberSaveable { mutableStateOf(false) }
    var picked by remember { mutableStateOf<String?>(null) }
    val locate = rememberLocationRequest { answer ->
        locating = false
        when (answer) {
            is LocationAnswer.Found -> {
                denied = false
                city = ConcertService.setHere(settings, tx("dt_here"), answer.lat, answer.lon)
            }
            else -> denied = true
        }
    }
    fun ask() {
        locating = true
        locate?.invoke()
    }
    // Asked once, on this page only: the answer is kept, the "My location" button reads it again
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!asked && locate != null && city == null) ask()
        asked = true
    }
    var tab by rememberSaveable { mutableStateOf(0) }
    var text by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var km by rememberSaveable { mutableStateOf(50) }

    // Around me and search
    var found by remember { mutableStateOf<List<Show>>(emptyList()) }
    var next by remember { mutableStateOf<Int?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }

    // My artists
    var mine by remember { mutableStateOf<List<Show>>(emptyList()) }
    var done by remember { mutableStateOf(0) }
    var total by remember { mutableStateOf(0) }
    var mineReady by remember { mutableStateOf(false) }
    var mineFailed by remember { mutableStateOf(false) }

    suspend fun page(offset: Int) {
        loading = true
        failed = false
        // A search with no town, or "everywhere", is not limited by distance
        val answer = ConcertService.search(query, city, km, concertsToday(), offset)
        if (answer != null) {
            found = ConcertService.locate(settings, (if (offset == 0) answer.shows else found + answer.shows).distinctBy { it.id })
            next = answer.next
        }
        // A searched artist: the dates worldwide too, whatever the distance
        val world = if (offset == 0 && query.isNotEmpty()) ConcertService.artist(settings, query, concertsToday()) else null
        if (world != null) {
            val days = world.mapTo(HashSet()) { it.date to it.city.lowercase() }
            found = (world + found.filter { (it.date to it.city.lowercase()) !in days }).distinctBy { it.id }.nearFirst()
        }
        failed = answer == null && world == null
        loading = false
    }

    LaunchedEffect(query, city, km, retry) {
        found = emptyList()
        next = null
        // Without a town there is nothing "around": only a search runs
        if (query.isNotEmpty() || city != null) page(0)
    }

    LaunchedEffect(tab == 1, city) {
        if (tab != 1) return@LaunchedEffect
        if (mineReady) {
            mine = ConcertService.locate(settings, mine).nearFirst()
            return@LaunchedEffect
        }
        mine = emptyList()
        done = 0
        mineFailed = false
        try {
            val names = LibraryRepository.topArtists(service, Period.Overall, TOP_ARTISTS).map { it.name }
            total = names.size
            var errors = 0
            for (group in names.chunked(PARALLEL)) {
                val answers = coroutineScope {
                    group.map { name -> async { ConcertService.artist(settings, name, concertsToday()) } }.awaitAll()
                }
                errors += answers.count { it == null }
                mine = (mine + answers.filterNotNull().flatten()).distinctBy { it.id }.nearFirst()
                done += group.size
                // No network: no point in asking for every artist
                if (errors >= PARALLEL && errors == done) break
            }
            mineFailed = errors > 0 && mine.isEmpty()
            mineReady = !mineFailed
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mineFailed = true
        }
    }

    fun submit() {
        query = text.trim()
        retry++
    }

    PageScaffold(title = tx("dt_concerts_t"), onBack = { nav.pop() }, compact = true) { pad ->
        val s = MaterialTheme.colorScheme
        val note = MaterialTheme.typography.bodyMedium
        BoxWithConstraints(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            val columns = if (maxWidth >= 760.dp) 2 else 1
            LazyColumn(Modifier.widthIn(max = if (columns == 2) 960.dp else 640.dp).fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    M3TabSwitch(
                        labels = listOf(tx("dt_concerts_around"), tx("dt_concerts_mine")),
                        selectedIndex = tab, onSelect = { tab = it },
                        icons = listOf(Icons.Rounded.NearMe, Icons.Rounded.Mic),
                    )
                }
                item {
                    val town = city
                    // Where on the first row, how to see it on the second: one connected group
                    GluedButtons(
                        listOfNotNull(
                            locate?.let { Glued(tx("dt_here"), Icons.Rounded.MyLocation, main = ConcertService.isHere(town)) { ask() } },
                            Glued(
                                town?.takeUnless { ConcertService.isHere(it) }?.label ?: tx("dt_city_t"),
                                Icons.Rounded.Place, main = town != null && !ConcertService.isHere(town),
                            ) { askCity = true },
                            Glued(
                                tx(if (onMap) "dt_view_list" else "dt_show_map"),
                                if (onMap) Icons.Rounded.ViewList else Icons.Rounded.Map,
                            ) { onMap = !onMap },
                        ),
                    )
                }
                if (locating) item { Text(tx("dt_locating"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant) }
                if (denied) item { Text(tx("dt_here_denied"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant) }
                if (tab == 0) {
                    item {
                        OutlinedTextField(
                            value = text,
                            onValueChange = { text = it.take(80) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            shape = RoundedCornerShape(28.dp),
                            placeholder = { Text(tx("dt_concerts_search")) },
                            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = s.primary) },
                            trailingIcon = if (text.isEmpty()) null else {
                                {
                                    IconButton(onClick = { text = ""; query = "" }) { Icon(Icons.Rounded.Close, null) }
                                }
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submit() }),
                        )
                    }
                    if (city != null) item {
                        val choices = listOf(25, 50, 150, 0)
                        M3FilterGroup(
                            options = choices,
                            selected = km,
                            onSelected = { km = it },
                            label = { if (it == 0) tx("dt_concerts_everywhere") else "$it km" },
                        )
                    }
                    if (city == null && query.isEmpty()) item { Text(tx("dt_concerts_nocity"), style = note, color = s.onSurfaceVariant) }
                    if (onMap) item { ShowsMap(found, city, km, picked, nav) { picked = it } }
                    else showList("f_", found, columns, nav)
                    if (loading) item { M3LinearProgress(modifier = Modifier.fillMaxWidth()) }
                    if (failed) item {
                        Column {
                            Text(tx("dt_concerts_error"), style = note, color = s.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            M3LabelButton(L.commonRetry, onClick = { if (found.isEmpty()) retry++ else next?.let { scope.launch { page(it) } } })
                        }
                    }
                    if (!loading && !failed && found.isEmpty() && (query.isNotEmpty() || city != null)) item {
                        Text(tx("dt_concerts_none"), style = note, color = s.onSurfaceVariant)
                    }
                    val more = next
                    if (more != null && !loading && !failed) item {
                        M3LabelButton(tx("dt_events_more"), onClick = { scope.launch { page(more) } })
                    }
                } else {
                    if (!mineReady && !mineFailed) item {
                        Column {
                            Text(tx("dt_concerts_loading", mapOf("n" to "$done", "t" to "$total")), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                            Spacer(Modifier.height(6.dp))
                            M3LinearProgress(value = if (total > 0) done.toFloat() / total else 0f, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    if (mineFailed) item { Text(tx("dt_concerts_error"), style = note, color = s.onSurfaceVariant) }
                    if (mineReady && mine.isEmpty()) item { Text(tx("dt_concerts_none_mine"), style = note, color = s.onSurfaceVariant) }
                    if (onMap) item { ShowsMap(mine, city, 0, picked, nav) { picked = it } }
                    else showList("m_", mine, columns, nav)
                }
                if (tab == 0 && city != null && query.isEmpty()) item {
                    Text(tx("dt_concerts_around_note"), Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
                }
                item {
                    Text(tx("dt_concerts_src"), Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.labelSmall, color = s.onSurfaceVariant)
                }
            }
        }
    }

    if (askCity) CityDialog(onDismiss = { askCity = false }) { c ->
        ConcertService.setCity(settings, c)
        city = c
        askCity = false
    }
}

/** The listed concerts on the map; a tap on a marker shows its concert underneath. */
@Composable
private fun ShowsMap(shows: List<Show>, town: ConcertCity?, km: Int, picked: String?, nav: NavController, onPick: (String) -> Unit) {
    // Shows at the same venue share one marker
    val pins = remember(shows) {
        shows.filter { it.lat != null && it.lon != null }.distinctBy { it.lat to it.lon }.map { MapPin(it.id, it.lat!!, it.lon!!) }
    }
    val lat = town?.lat ?: pins.firstOrNull()?.lat ?: 46.6
    val lon = town?.lon ?: pins.firstOrNull()?.lon ?: 2.4
    val zoom = when {
        town == null -> 3f
        km == 25 -> 9f
        km == 50 -> 8f
        km == 150 -> 6.5f
        else -> 4f
    }
    val chosen = shows.firstOrNull { it.id == picked }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TileMap(lat, lon, zoom, pins, Modifier.fillMaxWidth().height(440.dp), selected = picked, onPin = onPick)
        if (chosen != null) {
            for (show in shows.filter { it.lat == chosen.lat && it.lon == chosen.lon }.take(5)) ShowCard(show, nav)
        }
    }
}

/** The artist's picture when we know who plays, empty while it loads or when unknown. */
@Composable
private fun rememberArtistPhoto(show: Show): String {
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
private fun ShowCard(show: Show, nav: NavController, modifier: Modifier = Modifier) {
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
private fun LazyListScope.showList(prefix: String, shows: List<Show>, columns: Int, nav: NavController) {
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
                "${L.months.getOrElse(first.date.monthNumber) { "" }} ${first.date.year}",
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

