package com.sanobld.laststats.ui.screens.rankings

import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.NetStatus
import com.sanobld.laststats.data.repository.LibraryRepository
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.domain.ItemType
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.domain.RankingsEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RankItem(val name: String, val artist: String, val plays: Long, val image: String)

data class RankListState(
    val items: List<RankItem> = emptyList(),
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val exhausted: Boolean = false,
    val error: String? = null,
)

private const val PAGE = 50

/** One ranking list (artists, albums or tracks). [type] is "artists", "albums" or "tracks". */
class RankList(private val type: String, private val service: LastFmService, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow(RankListState())
    val state: StateFlow<RankListState> = _state

    private var year: Int? = null
    private var month: Int = 0
    private var page = 1
    private var job: Job? = null

    private val itemType: ItemType
        get() = when (type) {
            "artists" -> ItemType.Artists
            "albums" -> ItemType.Albums
            else -> ItemType.Tracks
        }

    private suspend fun localTop(y: Int?): List<RankItem> = withContext(Dispatchers.Default) {
        val records = ArrayList<Scrobble>()
        if (y != null) {
            records.addAll(ScrobblesStore.getRecords(y).orEmpty())
        } else {
            for (cy in ScrobblesStore.getCachedYears()) records.addAll(ScrobblesStore.getRecords(cy).orEmpty())
        }
        val filtered = RankingsEngine.filterMonth(records, month)
        if (filtered.isEmpty()) return@withContext emptyList()
        if (LibraryMerge.active) LibraryRepository.ensureKnown(service, null)
        RankingsEngine.top(filtered, itemType, LibraryMerge.knownSync(service.username))
            .map { RankItem(it.name, if (type == "artists") "" else it.artist, it.plays.toLong(), "") }
    }

    private suspend fun fetchTop(p: Int): List<RankItem> = when (type) {
        "artists" -> LibraryRepository.topArtists(service, Period.Overall, PAGE, p).map { a: Artist -> RankItem(a.name, "", a.playCount, a.image.real) }
        "albums" -> LibraryRepository.topAlbums(service, Period.Overall, PAGE, p).map { a: Album -> RankItem(a.name, a.artist, a.playCount, a.image.real) }
        else -> LibraryRepository.topTracks(service, Period.Overall, PAGE, p).map { t: Track -> RankItem(t.name, t.artist, t.playCount, t.image.real) }
    }

    private fun sig(l: List<RankItem>) = l.joinToString(";") { it.name + "|" + it.plays }

    /** Loads the first page for the given filter. [y] null means all years. [m] 0 means the whole year. */
    fun load(y: Int?, m: Int) {
        year = y
        month = m
        reload()
    }

    fun reload() {
        job?.cancel()
        job = scope.launch { run(true) }
    }

    fun loadMore() {
        val s = _state.value
        if (s.loading || s.loadingMore || s.exhausted || s.error != null || job?.isActive == true) return
        job = scope.launch { run(false) }
    }

    private suspend fun run(reset: Boolean) {
        val y = year
        var bg = false
        if (reset && y == null && !ScrobblesRepository.isFirstLoad) {
            val loc = localTop(null)
            if (loc.isNotEmpty()) {
                bg = true
                page = 1
                _state.value = RankListState(items = loc, loading = false, exhausted = true)
            }
        }
        if (!bg) {
            if (reset) {
                page = 1
                _state.value = RankListState(loading = true)
            } else {
                _state.update { it.copy(loadingMore = true) }
                page++
            }
        }
        try {
            val fresh: List<RankItem>
            var exhausted = true
            if (y != null) {
                fresh = localTop(y)
            } else {
                fresh = fetchTop(page)
                exhausted = fresh.size < PAGE
            }
            if (bg) {
                if (sig(fresh) != sig(_state.value.items)) _state.update { it.copy(items = fresh) }
                _state.update { it.copy(exhausted = exhausted) }
            } else {
                _state.update {
                    it.copy(items = if (reset) fresh else it.items + fresh, loading = false, loadingMore = false, exhausted = exhausted)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.message ?: e.toString()
            if (bg) {
                NetStatus.report(msg)
                return
            }
            if (!reset) page--
            if (y == null && reset) {
                val local = localTop(null)
                if (local.isNotEmpty()) {
                    NetStatus.report(msg)
                    _state.value = RankListState(items = local, loading = false, exhausted = true)
                    return
                }
            }
            _state.update { it.copy(error = msg, loading = false, loadingMore = false) }
        }
    }
}
