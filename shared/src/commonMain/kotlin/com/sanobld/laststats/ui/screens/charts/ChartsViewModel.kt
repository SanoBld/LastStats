package com.sanobld.laststats.ui.screens.charts

import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.core.sanitizeName
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.data.repository.SyncProgress
import com.sanobld.laststats.domain.ChartLabels
import com.sanobld.laststats.domain.ChartsEngine
import com.sanobld.laststats.domain.ItemType
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.domain.LocalTally
import com.sanobld.laststats.domain.TagWeight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.todayIn

/** A ranked name for the top bars. [artist] is empty for artists. */
data class ChartRow(val name: String, val plays: Int, val artist: String = "")

/** Everything the charts screen shows. Year 0 means all time. */
data class ChartsState(
    val loading: Boolean = true,
    val error: String? = null,
    val topArtists: List<ChartRow> = emptyList(),
    val topAlbums: List<ChartRow> = emptyList(),
    val topArtistsYear: List<ChartRow> = emptyList(),
    val topAlbumsYear: List<ChartRow> = emptyList(),
    val monthly: Map<String, Int>? = null,
    val hourly: Map<Int, Int>? = null,
    val weekday: Map<Int, Int>? = null,
    val hourlyCount: Int = 0,
    val calendar: Map<String, Int>? = null,
    val tags: List<TagWeight> = emptyList(),
    val tagsLoading: Boolean = false,
    val selectedYear: Int = 0,
    val availableYears: List<Int> = emptyList(),
    val hasFullYearData: Boolean = false,
    val yearDataLoading: Boolean = false,
    val hourlyLoading: Boolean = false,
    val calendarLoading: Boolean = false,
    val history: SyncProgress = SyncProgress.Idle,
) {
    val isAllTime: Boolean get() = selectedYear == 0
}

/** The history banner is shown once at least this many scrobbles are being read. */
const val BIG_SYNC = 500

private class YearData(
    val monthly: Map<String, Int>,
    val hourly: Map<Int, Int>,
    val weekday: Map<Int, Int>,
    val count: Int,
    val calendar: Map<String, Int>,
    val artists: List<ChartRow>,
    val albums: List<ChartRow>,
)

/** Loads the charts data. Years that are complete are kept in memory. */
class ChartsViewModel(private val service: LastFmService, private val scope: CoroutineScope) {
    private val tz get() = TimeZone.currentSystemDefault()
    private val thisYear get() = Clock.System.todayIn(tz).year

    // Opens on the latest year: this one, or the last one with plays when this one has none yet
    private val _state = MutableStateFlow(
        ChartsState(selectedYear = ScrobblesRepository.localYears().maxOrNull() ?: Clock.System.todayIn(TimeZone.currentSystemDefault()).year),
    )
    val state: StateFlow<ChartsState> = _state

    private val yearCache = HashMap<Int, YearData>()
    private var yearJob: Job? = null
    private var progressJob: Job? = null
    private var historyJob: Job? = null

    fun start() {
        _state.update { it.copy(availableYears = listOf(thisYear)) }
        progressJob?.cancel()
        progressJob = scope.launch {
            ScrobblesRepository.progress.collect { p -> onProgress(p) }
        }
        // New scrobbles saved on the device (sync in the background): the charts take them in silently,
        // with no loading state, instead of fetching everything again.
        historyJob?.cancel()
        historyJob = scope.launch {
            var last = ScrobblesStore.revision.value
            ScrobblesStore.revision.collect { rev ->
                if (rev == last) return@collect
                last = rev
                kotlinx.coroutines.delay(1_200) // a sync writes in bursts: wait for it to settle
                if (ScrobblesStore.revision.value != rev) return@collect
                refreshYears()
                val year = _state.value.selectedYear
                if (year == 0 || year == thisYear || !ScrobblesStore.isYearComplete(year)) {
                    yearCache.remove(year)
                    if (ScrobblesRepository.hasYear(year) || year == 0) loadYearData(year)
                }
            }
        }
        load()
    }

    fun stop() {
        progressJob?.cancel()
        historyJob?.cancel()
        yearJob?.cancel()
    }

    private fun onProgress(p: SyncProgress) {
        _state.update { it.copy(history = p) }
        refreshYears()
        val s = _state.value
        if (!s.isAllTime && !s.hasFullYearData && ScrobblesRepository.hasYear(s.selectedYear)) {
            _state.update { it.copy(hasFullYearData = true) }
            yearCache.remove(s.selectedYear)
            loadYearData(s.selectedYear)
        }
        if (!p.isLoading && (_state.value.yearDataLoading || _state.value.calendarLoading) && !ScrobblesRepository.hasYear(s.selectedYear) && s.selectedYear != 0) {
            _state.update { it.copy(yearDataLoading = false, calendarLoading = false) }
        }
    }

    private fun refreshYears() {
        val years = ScrobblesStore.getCachedYears().filter { (ScrobblesStore.yearSize(it) ?: 0) > 0 }.toMutableSet()
        years.addAll(ImportedPlaysStore.years())
        years.add(thisYear)
        _state.update { it.copy(availableYears = years.sorted()) }
    }

    private suspend fun localTop(type: ItemType, all: List<Scrobble>? = null): List<ChartRow> = withContext(Dispatchers.Default) {
        val records = all ?: ScrobblesRepository.allPlays()
        if (records.isEmpty()) return@withContext emptyList()
        val rows = ChartsEngine.localTop(records, type, LibraryMerge.knownSync(service.username), 10)
        rows.map { ChartRow(it.name, it.plays, if (type == ItemType.Artists) "" else it.artist) }
    }

    private fun sig(l: List<ChartRow>) = l.joinToString(";") { it.name + "|" + it.plays }

    fun load() {
        yearCache.clear()
        scope.launch {
            var bg = false
            if (!ScrobblesRepository.isFirstLoad) {
                // The whole history is gathered once for both tops
                val all = ScrobblesRepository.allPlays()
                val a = localTop(ItemType.Artists, all)
                val b = localTop(ItemType.Albums, all)
                if (a.isNotEmpty()) {
                    bg = true
                    _state.update { it.copy(topArtists = a, topAlbums = b, loading = false, error = null) }
                }
            }
            if (!bg) _state.update { it.copy(loading = true, error = null) }
            // The service only counts its own plays: the tops of the device are the right ones here
            if (bg && ScrobblesRepository.localIsRicher()) {
                afterTops()
                return@launch
            }
            try {
                if (bg) launch { afterTops() }
                val (a, b) = coroutineScope {
                    val x = async { service.getTopArtists(Period.Overall, 10).map { ChartRow(it.name, it.playCount.toInt()) } }
                    val y = async { service.getTopAlbums(Period.Overall, 10).map { ChartRow(it.name, it.playCount.toInt(), it.artist) } }
                    x.await() to y.await()
                }
                if (bg) {
                    if (sig(a) != sig(_state.value.topArtists) || sig(b) != sig(_state.value.topAlbums)) {
                        _state.update { it.copy(topArtists = a, topAlbums = b) }
                    }
                } else {
                    _state.update { it.copy(topArtists = a, topAlbums = b, loading = false) }
                    afterTops()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (!bg) _state.update { it.copy(error = e.message.orEmpty().ifEmpty { "error" }, loading = false) }
            }
        }
    }

    private suspend fun afterTops() {
        refreshYears()
        loadTags()
        val year = _state.value.selectedYear
        _state.update { it.copy(hasFullYearData = if (year == 0) ScrobblesRepository.localYears().isNotEmpty() else ScrobblesRepository.hasYear(year)) }
        loadYearDataNow(year)
        if (!ScrobblesRepository.progress.value.isLoading) {
            runCatching { ScrobblesRepository.loadAll(service) }
        }
    }

    /** Called by the year chips. 0 is all time. */
    fun selectYear(year: Int) {
        if (year == _state.value.selectedYear) return
        // A year already on the device is drawn at once: no loading state, so no flash
        val local = year == 0 || yearCache.containsKey(year) || ScrobblesRepository.hasYear(year)
        _state.update {
            it.copy(
                selectedYear = year, yearDataLoading = !local, hourlyLoading = !local, calendarLoading = !local && year != 0,
                hasFullYearData = if (year == 0) ScrobblesRepository.localYears().isNotEmpty() else ScrobblesRepository.hasYear(year),
            )
        }
        loadYearData(year)
        if (!ScrobblesRepository.progress.value.isLoading && year != 0 && !ScrobblesRepository.hasYear(year)) {
            scope.launch { runCatching { ScrobblesRepository.loadAll(service) } }
        }
    }

    private fun loadYearData(year: Int) {
        yearJob?.cancel()
        yearJob = scope.launch { loadYearDataNow(year) }
    }

    private fun rank(t: LocalTally): List<ChartRow> = t.sorted().take(10).map { ChartRow(it.name, it.plays) }

    private suspend fun loadYearDataNow(year: Int) {
        if (year == 0) {
            loadAllTime()
            return
        }
        val cached = yearCache[year]
        if (cached != null && ScrobblesRepository.hasYear(year)) {
            apply(cached)
            return
        }
        val records = if (ScrobblesRepository.hasYear(year)) ScrobblesRepository.recordsWithImports(year) else null
        if (records != null) {
            val data = withContext(Dispatchers.Default) {
                val known = LibraryMerge.knownSync(service.username)
                val artistTally = LocalTally(known)
                val albumTally = LocalTally(known)
                for (r in records) {
                    val a = sanitizeName(r.artist)
                    val b = sanitizeName(r.album)
                    if (ChartLabels.isValid(a)) artistTally.addScrobble(ItemType.Artists, a, "")
                    if (ChartLabels.isValid(b)) albumTally.addScrobble(ItemType.Albums, b, a)
                }
                YearData(
                    monthly = ChartsEngine.monthly(records, tz),
                    hourly = ChartsEngine.hourly(records, tz),
                    weekday = ChartsEngine.weekday(records, tz),
                    count = records.size,
                    calendar = ChartsEngine.calendar(records, tz),
                    artists = rank(artistTally),
                    albums = albumTally.sorted().take(10).map { ChartRow(it.name, it.plays, it.artist) },
                )
            }
            if (_state.value.selectedYear != year) return
            if (ScrobblesStore.isYearComplete(year)) yearCache[year] = data
            apply(data)
            return
        }
        // No history on the device for this year (yet): the recent plays from the network fill in, and the
        // page never waits for the full download to finish.
        _state.update { it.copy(topArtistsYear = emptyList(), topAlbumsYear = emptyList(), yearDataLoading = false) }
        coroutineScope {
            listOf(
                async { loadMonthlyFallback(year) },
                async { loadHourlyFallback() },
                async { loadCalendarFallback(year) },
            ).awaitAll()
        }
    }

    private fun apply(d: YearData) {
        _state.update {
            it.copy(
                monthly = d.monthly, hourly = d.hourly, weekday = d.weekday, hourlyCount = d.count, calendar = d.calendar,
                hourlyLoading = false, calendarLoading = false, yearDataLoading = false,
                topArtistsYear = d.artists, topAlbumsYear = d.albums,
            )
        }
    }

    private suspend fun loadAllTime() {
        _state.update { it.copy(hourlyLoading = true, yearDataLoading = false, topArtistsYear = emptyList(), topAlbumsYear = emptyList(), calendarLoading = false) }
        val years = ScrobblesRepository.localYears()
        val result = withContext(Dispatchers.Default) {
            val lists = years.map { ScrobblesRepository.recordsWithImports(it) }
            val habits = ChartsEngine.habits(lists, tz)
            var monthly: Map<String, Int> = emptyMap()
            var calendar: Map<String, Int> = emptyMap()
            for (l in lists) {
                monthly = ChartsEngine.mergeCounts(monthly, ChartsEngine.monthly(l, tz))
                calendar = ChartsEngine.mergeCounts(calendar, ChartsEngine.calendar(l, tz))
            }
            Triple(habits, monthly, calendar)
        }
        val (habits, monthly, calendar) = result
        if (_state.value.selectedYear != 0) return
        if (habits.total == 0) {
            loadHourlyFallback()
            return
        }
        _state.update {
            it.copy(
                hourly = habits.hours, weekday = habits.weekdays, hourlyCount = habits.total, hourlyLoading = false,
                monthly = monthly.ifEmpty { it.monthly }, calendar = calendar.ifEmpty { it.calendar },
            )
        }
    }

    private suspend fun loadMonthlyFallback(year: Int) {
        try {
            val data = service.getMonthlyScrobbles(24)
            val filtered = data.filterKeys { it.startsWith(year.toString()) }
            _state.update { it.copy(monthly = filtered.ifEmpty { data }) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            _state.update { it.copy(monthly = emptyMap()) }
        }
    }

    private suspend fun loadHourlyFallback() {
        _state.update { it.copy(hourlyLoading = true, hourlyCount = 0) }
        try {
            val pages = coroutineScope { (1..4).map { i -> async { service.getRecentTracks(limit = 50, page = i) } }.awaitAll() }
            val hours = LinkedHashMap<Int, Int>().also { m -> for (i in 0..23) m[i] = 0 }
            val weekdays = LinkedHashMap<Int, Int>().also { m -> for (i in 1..7) m[i] = 0 }
            var count = 0
            for (page in pages) {
                for (t in page.tracks) {
                    if (t.nowPlaying || t.playedAt <= 0) continue
                    val dt = Instant.fromEpochSeconds(t.playedAt).toLocalDateTime(tz)
                    hours[dt.hour] = (hours[dt.hour] ?: 0) + 1
                    val wd = dt.dayOfWeek.ordinal + 1
                    weekdays[wd] = (weekdays[wd] ?: 0) + 1
                    count++
                }
            }
            _state.update { it.copy(hourly = hours, weekday = weekdays, hourlyCount = count, hourlyLoading = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            _state.update { it.copy(hourlyLoading = false) }
        }
    }

    private suspend fun loadCalendarFallback(year: Int) {
        if (year != thisYear) {
            _state.update { it.copy(calendarLoading = false) }
            return
        }
        // Last result kept on the device: shown at once, then refreshed behind
        val cacheKey = "charts_cal_fallback_${service.username.lowercase()}"
        val cached = com.sanobld.laststats.data.local.DataCache.getSync(cacheKey)
            ?.let { el -> (el as? kotlinx.serialization.json.JsonObject)?.mapValues { (it.value as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: 0 } }
        if (!cached.isNullOrEmpty()) {
            _state.update { if (it.calendar.isNullOrEmpty()) it.copy(calendar = cached, calendarLoading = false) else it.copy(calendarLoading = false) }
        } else {
            _state.update { it.copy(calendarLoading = true) }
        }
        try {
            val today = Clock.System.todayIn(tz)
            val pages = coroutineScope {
                (0..11).map { i ->
                    async {
                        val first = LocalDate(today.year, today.monthNumber, 1)
                        val month = first.minus(11 - i, DateTimeUnit.MONTH)
                        val next = month.plus(1, DateTimeUnit.MONTH)
                        runCatching {
                            service.getRecentTracks(
                                limit = 200, page = 1,
                                from = month.atStartOfDayIn(tz).epochSeconds, to = next.atStartOfDayIn(tz).epochSeconds,
                            ).tracks
                        }.getOrDefault(emptyList())
                    }
                }.awaitAll()
            }
            val data = LinkedHashMap<String, Int>()
            for (tracks in pages) {
                for (t in tracks) {
                    if (t.nowPlaying || t.playedAt <= 0) continue
                    val d = Instant.fromEpochSeconds(t.playedAt).toLocalDateTime(tz).date
                    val key = "${d.year}-${d.monthNumber.toString().padStart(2, '0')}-${d.dayOfMonth.toString().padStart(2, '0')}"
                    data[key] = (data[key] ?: 0) + 1
                }
            }
            if (ScrobblesStore.getRecords(thisYear) == null) _state.update { it.copy(calendar = data, calendarLoading = false) }
            if (data.isNotEmpty()) {
                com.sanobld.laststats.data.local.DataCache.set(
                    cacheKey,
                    kotlinx.serialization.json.buildJsonObject { for ((k, v) in data) put(k, kotlinx.serialization.json.JsonPrimitive(v)) },
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            _state.update { it.copy(calendarLoading = false) }
        }
    }

    private suspend fun loadTags() {
        val top = _state.value.topArtists.take(10)
        if (top.isEmpty() || _state.value.tagsLoading) return
        _state.update { it.copy(tagsLoading = true, tags = emptyList()) }
        try {
            val lists = coroutineScope {
                top.map { a -> async { runCatching { service.getArtistTopTags(a.name).map { it.name } }.getOrDefault(emptyList()) } }.awaitAll()
            }
            val tags = ChartsEngine.aggregateTags(top.indices.map { i -> top[i].plays.toLong() to lists[i] }, 8)
            _state.update { it.copy(tags = tags, tagsLoading = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            _state.update { it.copy(tagsLoading = false) }
        }
    }
}
