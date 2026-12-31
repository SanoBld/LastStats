package com.sanobld.laststats.ui.screens.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.NearMe
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SocialDistance
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.remote.ConcertCity
import com.sanobld.laststats.data.remote.ConcertService
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.Show
import com.sanobld.laststats.data.remote.nearFirst
import com.sanobld.laststats.data.repository.LibraryRepository
import com.sanobld.laststats.system.LocationAnswer
import com.sanobld.laststats.system.rememberLocationRequest
import com.sanobld.laststats.ui.components.M3LabelButton
import com.sanobld.laststats.ui.components.M3LinearProgress
import com.sanobld.laststats.ui.components.M3TabSwitch
import com.sanobld.laststats.ui.components.MapCamera
import com.sanobld.laststats.ui.components.MapPin
import com.sanobld.laststats.ui.components.PageScaffold
import com.sanobld.laststats.ui.components.TileMap
import com.sanobld.laststats.ui.navigation.NavController
import com.sanobld.laststats.ui.theme.m3Clickable
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime

/** How many artists of the library are read, and how many get their worldwide dates at each step. */
private const val LIBRARY = 1000
private const val WORLD_STEP = 20
/** Lookups running at the same time. */
private const val PARALLEL = 4

/** A small rounded button of the top of the page. */
@Composable
private fun Chip(label: String, icon: ImageVector, on: Boolean = false, name: String = label, onClick: () -> Unit) {
    val s = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    val content = if (on) s.onPrimary else s.onSecondaryContainer
    Row(
        Modifier.m3Clickable(onClick = onClick, shape = shape).clip(shape)
            .background(if (on) s.primary else s.secondaryContainer).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, if (label.isEmpty()) name else null, Modifier.size(18.dp), tint = content)
        if (label.isNotEmpty()) Spacer(Modifier.width(6.dp))
        if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun short(d: LocalDate): String = "${d.dayOfMonth} ${L.months.getOrElse(d.monthNumber) { "" }}"

/** Pick the first and the last day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatesDialog(from: LocalDate?, to: LocalDate?, onDismiss: () -> Unit, onPick: (LocalDate?, LocalDate?) -> Unit) {
    fun millis(d: LocalDate?) = d?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds()
    fun day(ms: Long?) = ms?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date }
    val state = rememberDateRangePickerState(initialSelectedStartDateMillis = millis(from), initialSelectedEndDateMillis = millis(to))
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = { day(state.selectedStartDateMillis).let { a -> onPick(a, day(state.selectedEndDateMillis) ?: a) } },
                enabled = state.selectedStartDateMillis != null,
            ) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(L.commonCancel) } },
    ) {
        DateRangePicker(state = state, modifier = Modifier.weight(1f), showModeToggle = true)
    }
}

/**
 * Concerts: around a town or anywhere, a search, the dates of every artist of the library, as a list or on a
 * map. The top stays small: one switch, one line of buttons and one field.
 */
@Composable
fun ConcertsPage(service: LastFmService, nav: NavController) {
    val settings = AppContainer.instance.settings
    val scope = rememberCoroutineScope()
    val today = concertsToday()
    var city by remember { mutableStateOf(ConcertService.city(settings)) }
    var askCity by remember { mutableStateOf(false) }
    var askDates by remember { mutableStateOf(false) }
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
    // Asked once, on this page only: the answer is kept, the "My location" choice reads it again
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!asked && locate != null && city == null) ask()
        asked = true
    }
    var tab by rememberSaveable { mutableStateOf(0) }
    var text by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var km by rememberSaveable { mutableStateOf(50) }
    var byPlace by rememberSaveable { mutableStateOf(false) }
    // Days as "2027-01-31", empty for no limit
    var fromText by rememberSaveable { mutableStateOf("") }
    var toText by rememberSaveable { mutableStateOf("") }
    val from = fromText.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
    val to = toText.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it) }
    fun inDates(show: Show) = (from == null || show.date >= from) && (to == null || show.date <= to)

    // The part of the map asked for with "Search here"
    var area by remember { mutableStateOf<ConcertCity?>(null) }
    var areaKm by remember { mutableStateOf(0) }
    val camera = remember { MapCamera(city?.lat ?: 46.6, city?.lon ?: 2.4, if (city == null) 4.5f else 8f) }

    // Around me and search
    var found by remember { mutableStateOf<List<Show>>(emptyList()) }
    var next by remember { mutableStateOf<Int?>(null) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var retry by remember { mutableStateOf(0) }

    suspend fun page(offset: Int) {
        loading = true
        failed = false
        val here = area
        val answer = ConcertService.search(query, here ?: city, if (here != null) areaKm else km, today, offset, from, to)
        if (answer != null) {
            found = ConcertService.locate(settings, (if (offset == 0) answer.shows else found + answer.shows).distinctBy { it.id })
            next = answer.next
        }
        // A searched artist: the dates worldwide too, whatever the distance
        val world = if (offset == 0 && query.isNotEmpty() && here == null) ConcertService.artist(settings, query, today) else null
        if (world != null) {
            val days = world.mapTo(HashSet()) { it.date to it.city.lowercase() }
            found = (world + found.filter { (it.date to it.city.lowercase()) !in days }).distinctBy { it.id }.nearFirst()
        }
        failed = answer == null && world == null
        loading = false
    }

    LaunchedEffect(query, city, km, retry, area, areaKm, fromText, toText) {
        found = emptyList()
        next = null
        // Without a town there is nothing "around": only a search runs
        if (query.isNotEmpty() || city != null || area != null) page(0)
    }

    // My artists: the French agendas for the whole library, then the world by steps
    var names by remember { mutableStateOf<List<String>?>(null) }
    var open by remember { mutableStateOf<List<Show>>(emptyList()) }
    var world by remember { mutableStateOf<List<Show>>(emptyList()) }
    var agendaDone by remember { mutableStateOf(0) }
    var worldDone by remember { mutableStateOf(0) }
    var worldAsked by rememberSaveable { mutableStateOf(WORLD_STEP) }
    var mineFailed by remember { mutableStateOf(false) }
    // A source stopped answering (no network, or too many requests): no endless progress bar
    var agendaStopped by remember { mutableStateOf(false) }
    var worldStopped by remember { mutableStateOf(false) }
    var mineRetry by remember { mutableStateOf(0) }
    var mine by remember { mutableStateOf<List<Show>>(emptyList()) }

    LaunchedEffect(tab == 1, mineRetry) {
        if (tab != 1 || names != null) return@LaunchedEffect
        mineFailed = false
        try {
            names = LibraryRepository.topArtists(service, Period.Overall, LIBRARY).map { it.name }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            mineFailed = true
        }
    }
    LaunchedEffect(tab == 1, names, mineRetry) {
        val all = names ?: return@LaunchedEffect
        if (tab != 1) return@LaunchedEffect
        val batches = all.chunked(ConcertService.AGENDA_BATCH)
        var i = agendaDone / ConcertService.AGENDA_BATCH
        while (i < batches.size) {
            val answers = coroutineScope {
                batches.subList(i, minOf(i + PARALLEL, batches.size)).map { async { ConcertService.agenda(it, today) } }.awaitAll()
            }
            // No network: no point in asking for the rest
            if (answers.all { it == null }) {
                agendaStopped = true
                break
            }
            open = (open + answers.filterNotNull().flatten()).distinctBy { it.id to it.artist }
            i += answers.size
            agendaDone = minOf(i * ConcertService.AGENDA_BATCH, all.size)
        }
    }
    LaunchedEffect(tab == 1, names, worldAsked, mineRetry) {
        val all = names ?: return@LaunchedEffect
        if (tab != 1) return@LaunchedEffect
        val wanted = all.take(worldAsked)
        while (worldDone < wanted.size) {
            val group = wanted.subList(worldDone, minOf(worldDone + PARALLEL, wanted.size))
            val answers = coroutineScope { group.map { async { ConcertService.world(it, today, quick = true) } }.awaitAll() }
            if (answers.all { it == null }) {
                worldStopped = true
                break
            }
            world = (world + answers.filterNotNull().flatten()).distinctBy { it.id to it.artist }
            worldDone += group.size
        }
    }
    LaunchedEffect(open, world, city) {
        mine = ConcertService.locate(settings, ConcertService.combine(open, world)).sortedBy { it.date }
    }

    val words = text.trim().lowercase()
    val mineShown = remember(mine, words, fromText, toText, tab) {
        mine.filter { s -> inDates(s) && (tab != 1 || words.isEmpty() || listOf(s.artist, s.name, s.city, s.venue, s.country).any { words in it.lowercase() }) }
    }
    val foundShown = remember(found, fromText, toText) { found.filter { inDates(it) } }
    val shows = if (tab == 0) foundShown else mineShown

    // The map follows the results, as long as the person did not move it
    val placed = shows.count { it.lat != null }
    LaunchedEffect(onMap, tab, query, city, km, placed, fromText, toText) {
        if (!onMap || camera.moved || area != null) return@LaunchedEffect
        val town = city
        val points = shows.mapNotNull { s -> if (s.lat != null && s.lon != null) s.lat to s.lon else null }
        val near = shows.mapNotNull { s -> if (s.near && s.lat != null && s.lon != null) s.lat to s.lon else null }
        when {
            tab == 0 && query.isEmpty() && town != null -> camera.goTo(
                town.lat, town.lon,
                when (km) { 25 -> 9f; 50 -> 8f; 150 -> 6.5f; else -> 4f },
            )
            tab == 1 && near.size > 1 -> camera.fit(near + listOfNotNull(town?.let { it.lat to it.lon }))
            else -> camera.fit(points)
        }
    }

    fun recenter() {
        area = null
        camera.moved = false
        val town = city
        if (town != null) camera.goTo(town.lat, town.lon, 8f) else camera.fit(shows.mapNotNull { s -> if (s.lat != null && s.lon != null) s.lat to s.lon else null })
    }

    val header: @Composable () -> Unit = {
        val s = MaterialTheme.colorScheme
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            M3TabSwitch(
                labels = listOf(tx("dt_concerts_around"), tx("dt_concerts_mine")),
                selectedIndex = tab, onSelect = { tab = it; picked = null; camera.moved = false },
                icons = listOf(Icons.Rounded.NearMe, Icons.Rounded.Mic),
            )
            Row(
                Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // The icon alone on a phone, so that the four buttons fit on one line
                Chip(
                    "", if (onMap) Icons.Rounded.ViewList else Icons.Rounded.Map, on = true,
                    name = tx(if (onMap) "dt_view_list" else "dt_show_map"),
                ) { onMap = !onMap }
                Box {
                    var menu by remember { mutableStateOf(false) }
                    val town = city
                    val label = when {
                        town == null -> tx("dt_city_t")
                        ConcertService.isHere(town) -> tx("dt_here")
                        else -> town.label
                    }
                    Chip(label, if (ConcertService.isHere(town)) Icons.Rounded.MyLocation else Icons.Rounded.Place) {
                        if (locate == null) askCity = true else menu = true
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(
                            text = { Text(tx("dt_here")) }, leadingIcon = { Icon(Icons.Rounded.MyLocation, null) },
                            onClick = { menu = false; area = null; camera.moved = false; ask() },
                        )
                        DropdownMenuItem(
                            text = { Text(tx("dt_city_t")) }, leadingIcon = { Icon(Icons.Rounded.Place, null) },
                            onClick = { menu = false; askCity = true },
                        )
                    }
                }
                Box {
                    var menu by remember { mutableStateOf(false) }
                    val label = when {
                        from == null -> tx("dt_when")
                        to == null || to == from -> short(from)
                        else -> "${short(from)} – ${short(to)}"
                    }
                    Chip(label, Icons.Rounded.DateRange) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        fun set(days: Int?) {
                            menu = false
                            fromText = if (days == null) "" else "$today"
                            toText = if (days == null) "" else "${today.plus(DatePeriod(days = days))}"
                        }
                        DropdownMenuItem(text = { Text(tx("dt_when_all")) }, onClick = { set(null) })
                        DropdownMenuItem(text = { Text(tx("dt_when_week")) }, onClick = { set(7) })
                        DropdownMenuItem(text = { Text(tx("dt_when_month")) }, onClick = { set(30) })
                        DropdownMenuItem(text = { Text(tx("dt_when_quarter")) }, onClick = { set(91) })
                        DropdownMenuItem(text = { Text(tx("dt_when_pick")) }, onClick = { menu = false; askDates = true })
                    }
                }
                if (tab == 0 && city != null) Box {
                    var menu by remember { mutableStateOf(false) }
                    fun name(v: Int) = if (v == 0) tx("dt_concerts_everywhere") else "$v km"
                    Chip(if (area != null) "$areaKm km" else name(km), Icons.Rounded.SocialDistance) { menu = true }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        for (v in listOf(25, 50, 150, 0)) {
                            DropdownMenuItem(text = { Text(name(v)) }, onClick = { menu = false; km = v; area = null; camera.moved = false })
                        }
                    }
                }
                if (tab == 1 && !onMap) {
                    Chip(tx(if (byPlace) "dt_by_place" else "dt_by_artist"), if (byPlace) Icons.Rounded.Place else Icons.Rounded.Person) { byPlace = !byPlace }
                }
            }
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(80) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                placeholder = { Text(tx(if (tab == 0) "dt_concerts_search" else "dt_filter_mine"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                leadingIcon = { Icon(Icons.Rounded.Search, null, tint = s.primary) },
                trailingIcon = if (text.isEmpty()) null else {
                    { IconButton(onClick = { text = ""; query = ""; camera.moved = false }) { Icon(Icons.Rounded.Close, null) } }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = {
                    if (tab == 0) {
                        query = text.trim()
                        area = null
                        retry++
                    }
                    camera.moved = false
                }),
            )
            if (locating) Text(tx("dt_locating"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
            if (denied) Text(tx("dt_here_denied"), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
        }
    }

    /** What is going on: progress, errors, nothing found. */
    val status: @Composable () -> Unit = {
        val s = MaterialTheme.colorScheme
        val note = MaterialTheme.typography.bodyMedium
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (tab == 0) {
                if (city == null && query.isEmpty() && area == null) Text(tx("dt_concerts_nocity"), style = note, color = s.onSurfaceVariant)
                if (loading) M3LinearProgress(modifier = Modifier.fillMaxWidth())
                if (failed) {
                    Text(tx("dt_concerts_error"), style = note, color = s.onSurfaceVariant)
                    M3LabelButton(L.commonRetry, onClick = { if (found.isEmpty()) retry++ else next?.let { scope.launch { page(it) } } })
                }
                if (!loading && !failed && foundShown.isEmpty() && (query.isNotEmpty() || city != null || area != null)) {
                    Text(tx("dt_concerts_none"), style = note, color = s.onSurfaceVariant)
                }
            } else {
                val all = names
                val total = all?.size ?: 0
                val working = all == null || (agendaDone < total && !agendaStopped) || (worldDone < minOf(worldAsked, total) && !worldStopped)
                if (mineFailed || (!working && (agendaStopped || worldStopped))) {
                    Text(tx("dt_concerts_error"), style = note, color = s.onSurfaceVariant)
                    M3LabelButton(L.commonRetry, onClick = { mineFailed = false; agendaStopped = false; worldStopped = false; mineRetry++ })
                } else if (working) {
                    val done = agendaDone + worldDone
                    val steps = total + minOf(worldAsked, total)
                    Text(tx("dt_concerts_loading", mapOf("n" to "$done", "t" to "$steps")), style = MaterialTheme.typography.bodySmall, color = s.onSurfaceVariant)
                    M3LinearProgress(value = if (steps > 0) done.toFloat() / steps else 0f, modifier = Modifier.fillMaxWidth())
                } else if (mineShown.isEmpty()) {
                    Text(tx("dt_concerts_none_mine"), style = note, color = s.onSurfaceVariant)
                }
            }
        }
    }

    PageScaffold(title = tx("dt_concerts_t"), onBack = { nav.pop() }, compact = true) { pad ->
        val s = MaterialTheme.colorScheme
        BoxWithConstraints(Modifier.fillMaxSize().padding(pad), contentAlignment = Alignment.TopCenter) {
            val wide = maxWidth >= 760.dp
            val columns = if (wide) 2 else 1
            val max = if (wide) 960.dp else 640.dp
            val more: @Composable () -> Unit = {
                val total = names?.size ?: 0
                if (tab == 0) {
                    val after = next
                    if (after != null && !loading && !failed) M3LabelButton(tx("dt_events_more"), onClick = { scope.launch { page(after) } })
                } else if (worldDone >= worldAsked && total > worldAsked) {
                    M3LabelButton(
                        tx("dt_world_more", mapOf("n" to "${minOf(WORLD_STEP, total - worldAsked)}")),
                        onClick = { worldAsked += WORLD_STEP },
                    )
                }
            }
            val notes: @Composable () -> Unit = {
                Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val small = MaterialTheme.typography.labelSmall
                    val total = names?.size ?: 0
                    if (tab == 1 && total > 0) Text(tx("dt_world_count", mapOf("n" to "$worldDone", "t" to "$total")), style = small, color = s.onSurfaceVariant)
                    if (tab == 0 && city != null && query.isEmpty()) Text(tx("dt_concerts_around_note"), style = small, color = s.onSurfaceVariant)
                    Text(tx("dt_concerts_src"), style = small, color = s.onSurfaceVariant)
                }
            }
            if (onMap) {
                // The map takes all the room left: no page scroll fights with the finger on it
                Column(Modifier.widthIn(max = 1280.dp).fillMaxSize().padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.widthIn(max = max).align(Alignment.CenterHorizontally)) { header() }
                    status()
                    ShowsMap(
                        shows, camera, picked, wide, nav,
                        onPick = { picked = it },
                        onHome = { recenter() },
                        onSearchHere = if (tab != 0) null else {
                            {
                                areaKm = camera.radiusKm()
                                area = ConcertCity("", camera.latitude, camera.longitude, "")
                                camera.moved = false
                            }
                        },
                        modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = 8.dp),
                    )
                }
            } else {
                LazyColumn(Modifier.widthIn(max = max).fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "header") { header() }
                    item(key = "status") { status() }
                    if (tab == 0) showList("f_", foundShown, columns, nav)
                    else mineList(mineShown, names.orEmpty(), byPlace, city, columns, nav)
                    item(key = "more") { more() }
                    item(key = "notes") { notes() }
                }
            }
        }
    }

    if (askCity) CityDialog(onDismiss = { askCity = false }) { c ->
        ConcertService.setCity(settings, c)
        city = c
        area = null
        camera.moved = false
        askCity = false
    }
    if (askDates) DatesDialog(from, to, onDismiss = { askDates = false }) { a, b ->
        fromText = a?.toString().orEmpty()
        toText = b?.toString().orEmpty()
        camera.moved = false
        askDates = false
    }
}

/**
 * The listed concerts on the map. On a phone their cards slide under the map, on a wide window they stand
 * beside it; a tap on a marker brings its concert into view.
 */
@Composable
private fun ShowsMap(
    shows: List<Show>,
    camera: MapCamera,
    picked: String?,
    wide: Boolean,
    nav: NavController,
    onPick: (String) -> Unit,
    onHome: () -> Unit,
    onSearchHere: (() -> Unit)?,
    modifier: Modifier,
) {
    val located = remember(shows) { shows.filter { it.lat != null && it.lon != null } }
    // Shows at the same venue share one marker
    val pins = remember(located) { located.distinctBy { it.lat to it.lon }.map { MapPin(it.id, it.lat!!, it.lon!!) } }
    val list = rememberLazyListState()
    val spot = located.firstOrNull { it.id == picked }
    val selected = spot?.let { c -> pins.firstOrNull { it.lat == c.lat && it.lon == c.lon }?.id }
    LaunchedEffect(picked) {
        val at = located.indexOfFirst { it.id == picked }
        if (at >= 0) list.animateScrollToItem(at)
    }

    @Composable
    fun map(modifier: Modifier) {
        Box(modifier) {
            TileMap(camera, pins, Modifier.fillMaxSize(), selected = selected, onPin = onPick, onHome = onHome)
            if (onSearchHere != null && camera.moved) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 10.dp)) { Chip(tx("dt_search_area"), Icons.Rounded.Search, on = true, onClick = onSearchHere) }
            }
        }
    }

    if (wide) {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LazyColumn(Modifier.width(380.dp).fillMaxHeight(), state = list, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(located, key = { _, s -> "${s.id}|${s.artist}" }) { _, show -> ShowCard(show, nav) }
            }
            map(Modifier.weight(1f).fillMaxHeight())
        }
    } else {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            map(Modifier.weight(1f).fillMaxWidth())
            if (located.isNotEmpty()) {
                LazyRow(Modifier.fillMaxWidth().height(132.dp), state = list, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(located, key = { _, s -> "${s.id}|${s.artist}" }) { _, show -> ShowCard(show, nav, Modifier.width(310.dp)) }
                }
            }
        }
    }
}
