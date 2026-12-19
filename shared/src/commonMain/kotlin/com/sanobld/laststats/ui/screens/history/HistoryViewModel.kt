package com.sanobld.laststats.ui.screens.history

import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.NetStatus
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.domain.DayTrack
import com.sanobld.laststats.domain.HistoryEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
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
    val isToday: Boolean get() = _state.value.date == today()

    fun start() = load()

    fun stop() {
        job?.cancel()
    }

    fun prev() = go(_state.value.date.minus(1, DateTimeUnit.DAY), -1)

    fun next() {
        if (!isToday) go(_state.value.date.plus(1, DateTimeUnit.DAY), 1)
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
        // Only the plays of that day (binary search), not the whole year scanned at each tap
        if (!ScrobblesStore.isYearCached(d.year)) return@withContext emptyList()
        val from = d.atStartOfDayIn(tz).epochSeconds
        val to = d.plus(1, kotlinx.datetime.DateTimeUnit.DAY).atStartOfDayIn(tz).epochSeconds
        HistoryEngine.localDay(ScrobblesStore.recordsBetween(from, to), d, tz)
    }

    private suspend fun run() {
        val d = _state.value.date
        var bg = false
        if (!ScrobblesRepository.isFirstLoad) {
            val loc = localDay(d)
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
            if (bg) {
                if (HistoryEngine.daySig(all) != HistoryEngine.daySig(_state.value.tracks)) _state.update { it.copy(tracks = all) }
            } else {
                _state.update { it.copy(tracks = all, loading = false, direction = 0) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message ?: e.toString()
            if (bg) NetStatus.report(msg) else _state.update { it.copy(error = msg, loading = false, direction = 0) }
        }
    }
}
