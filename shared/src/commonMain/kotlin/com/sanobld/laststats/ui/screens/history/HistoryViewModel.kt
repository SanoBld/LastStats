package com.sanobld.laststats.ui.screens.history

import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.NetStatus
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.domain.DayTrack
import com.sanobld.laststats.domain.HistoryEngine
import com.sanobld.laststats.domain.HistoryMerge
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.domain.PeriodStats
import com.sanobld.laststats.domain.PeriodStatsEngine
import com.sanobld.laststats.domain.StatScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.toLocalDateTime
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.todayIn

data class HistoryState(
    val date: LocalDate,
    val tracks: List<DayTrack> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    /** -1 went to a previous day, 1 to a later one, 0 no slide. */
    val direction: Int = 0,
)

private const val PAGE = 200

class HistoryViewModel(private val service: LastFmService, private val scope: CoroutineScope) {
    private val tz = TimeZone.currentSystemDefault()
    private val _state = MutableStateFlow(HistoryState(date = Clock.System.todayIn(tz)))
    val state: StateFlow<HistoryState> = _state
    private var job: Job? = null

    fun today(): LocalDate = Clock.System.todayIn(tz)

    fun start() = load()

    fun stop() {
        job?.cancel()
    }

    /** Goes [n] periods further: a day on the lists, the period picked in the statistics otherwise. */
    fun move(scope: StatScope, n: Int) {
        val d = PeriodStatsEngine.shift(scope, _state.value.date, n, today())
        if (d != _state.value.date) go(d, n)
    }

    fun goToday() = go(today(), 1)

    fun pick(d: LocalDate) = go(d, 0)

    private fun go(d: LocalDate, dir: Int) {
        _state.update { it.copy(date = d, direction = dir) }
        load()
    }

    fun load() {
        job?.cancel()
        job = scope.launch { run() }
    }

    /** Pull to refresh: reloads the day and waits until it is there. */
    suspend fun reload() {
        load()
        job?.join()
    }

    // A year can hold tens of thousands of scrobbles: filter them off the UI thread.
    private suspend fun localDay(d: LocalDate): List<DayTrack> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        val (from, to) = HistoryEngine.dayBounds(d, tz)
        // Only the plays of that day (binary search), not the whole year scanned at each tap
        val saved = ScrobblesStore.recordsBetween(from, to)
        // Imported Spotify plays of a year not downloaded yet are shown too
        val imported = ImportedPlaysStore.between(from, to)
        val all = if (imported.isEmpty()) saved else saved + HistoryMerge.fill(saved, imported)
        HistoryEngine.localDay(all, d, tz)
    }

    /** The plays of the service, completed by those only the device has (Spotify import, other service). */
    private suspend fun completed(remote: List<DayTrack>, local: List<DayTrack>): List<DayTrack> {
        if (local.isEmpty() || !ScrobblesRepository.localIsRicher()) return remote
        return kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            val extra = HistoryMerge.fill(remote.map { Scrobble(it.ts, it.name, it.artist, it.album) }, local.map { Scrobble(it.ts, it.name, it.artist, it.album) })
            (remote + extra.map { DayTrack(it.track, it.artist, it.album, it.ts) }).sortedByDescending { it.ts }
        }
    }

    /** Days of [month] that hold at least one play on this device: the dots of the calendar. */
    suspend fun daysWithPlays(year: Int, month: Int): Set<Int> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        val first = LocalDate(year, month, 1)
        val from = first.atStartOfDayIn(tz).epochSeconds
        val to = first.plus(1, DateTimeUnit.MONTH).atStartOfDayIn(tz).epochSeconds
        val out = HashSet<Int>()
        for (r in ScrobblesStore.recordsBetween(from, to)) out.add(Instant.fromEpochSeconds(r.ts).toLocalDateTime(tz).dayOfMonth)
        for (r in ImportedPlaysStore.between(from, to)) out.add(Instant.fromEpochSeconds(r.ts).toLocalDateTime(tz).dayOfMonth)
        out
    }

    /** The history on the device goes back to the first plays: only then can a play be called the first one. */
    private fun wholeHistory(): Boolean {
        val years = ScrobblesStore.getCachedYears()
        if (years.isEmpty() || ScrobblesStore.incompleteYears().isNotEmpty()) return false
        return years.first() <= (ScrobblesRepository.knownRegistrationYear() ?: years.first())
    }

    /** Keys ([PeriodStatsEngine.trackKey]) of the tracks played for the first time ever on [date]. */
    suspend fun firstPlays(date: LocalDate, tracks: List<DayTrack>): Set<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        if (tracks.isEmpty() || !wholeHistory()) return@withContext emptySet()
        val earlier = ScrobblesRepository.playsBetween(1L, HistoryEngine.dayBounds(date, tz).first)
        if (earlier.isEmpty()) emptySet() else PeriodStatsEngine.firstPlays(tracks.map { Scrobble(it.ts, it.name, it.artist, it.album) }, earlier)
    }

    /**
     * Statistics of the period around [date]. A day is counted from [tracks], the list on screen; a longer period
     * from the history on the device. Null when that history does not hold the period.
     */
    suspend fun stats(scope: StatScope, date: LocalDate, tracks: List<DayTrack>): PeriodStats? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
        val (from, to) = PeriodStatsEngine.range(scope, date)
        if (scope != StatScope.Day && !ScrobblesRepository.hasYear(from.year) && !ScrobblesRepository.hasYear(to.year)) return@withContext null
        val end = to.plus(1, DateTimeUnit.DAY).atStartOfDayIn(tz).epochSeconds
        val bounds = from.atStartOfDayIn(tz).epochSeconds until end
        val stats = PeriodStatsEngine.compute(
            scope, date, ScrobblesRepository.playsBetween(1L, end), Clock.System.now().epochSeconds, LibraryMerge.knownSync(service.username), tz,
            // Right after a move the list can still be the one of another day
            current = if (scope == StatScope.Day) tracks.filter { it.ts in bounds }.map { Scrobble(it.ts, it.name, it.artist, it.album) } else null,
        )
        if (wholeHistory()) stats else stats.copy(newArtists = null, newTracks = null)
    }

    /** Downloads the history, for the periods that need it. */
    fun downloadHistory() {
        com.sanobld.laststats.AppContainer.instance.appScope.launch {
            try {
                ScrobblesRepository.loadAll(service)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                NetStatus.report(e.message ?: e.toString())
            }
        }
    }

    private suspend fun run() {
        val d = _state.value.date
        var bg = false
        val loc = localDay(d)
        if (!ScrobblesRepository.isFirstLoad) {
            if (loc.isNotEmpty()) {
                bg = true
                _state.update { it.copy(tracks = loc, loading = false, error = null) }
            }
        }
        if (!bg) _state.update { it.copy(loading = true, error = null, tracks = emptyList()) }
        try {
            val (from, to) = HistoryEngine.dayBounds(d, tz)
            val all = ArrayList<DayTrack>()
            var page = 1
            while (true) {
                val data = service.getRecentTracks(limit = PAGE, page = page, from = from, to = to)
                for (t in data.tracks) {
                    if (t.nowPlaying) continue
                    all.add(DayTrack(t.name, t.artist, t.album, t.playedAt, t.image.real))
                }
                if (page >= data.totalPages) break
                page++
            }
            val day = completed(all, loc)
            if (bg) {
                if (HistoryEngine.daySig(day) != HistoryEngine.daySig(_state.value.tracks)) _state.update { it.copy(tracks = day) }
            } else {
                _state.update { it.copy(tracks = day, loading = false, direction = 0) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message ?: e.toString()
            // Offline, a day known only from the device (imported plays) is still shown
            if (!bg && loc.isNotEmpty()) {
                _state.update { it.copy(tracks = loc, loading = false, direction = 0) }
                NetStatus.report(msg)
            } else if (bg) NetStatus.report(msg) else _state.update { it.copy(error = msg, loading = false, direction = 0) }
        }
    }
}
