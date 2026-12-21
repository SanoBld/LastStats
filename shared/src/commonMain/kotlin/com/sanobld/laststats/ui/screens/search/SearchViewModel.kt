package com.sanobld.laststats.ui.screens.search

import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.LibraryRepository
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.domain.RecentItem
import com.sanobld.laststats.domain.SearchEngine
import com.sanobld.laststats.domain.SearchHit
import com.sanobld.laststats.domain.SearchTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchState(
    val query: String = "",
    val tab: Int = SearchTab.ALL,
    val submitted: Boolean = false,
    val results: List<SearchHit> = emptyList(),
    val all: Map<Int, List<SearchHit>> = emptyMap(),
    val searching: Boolean = false,
    val error: String? = null,
    val hasMore: Boolean = false,
    val loadingMore: Boolean = false,
    val favProfiles: Set<String> = emptySet(),
    val recents: List<String> = emptyList(),
    val recentItems: List<RecentItem> = emptyList(),
    /** Matches found at once in the user's own library (no network), best first. */
    val local: List<SearchHit> = emptyList(),
)

class SearchViewModel(
    private val service: LastFmService,
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(
        SearchState(
            favProfiles = settings.get(Prefs.favProfiles).toSet(),
            recents = settings.get(Prefs.recentSearches),
            recentItems = SearchEngine.decodeItems(settings.get(Prefs.recentItems)),
        ),
    )
    val state: StateFlow<SearchState> = _state

    // The user's own library, loaded once: answers instantly and lifts what they already listen to.
    private class Lib(val artists: Map<String, Long>, val albums: Map<String, Long>, val tracks: Map<String, Long>, val hits: List<SearchHit>)
    private var lib: Lib? = null
    private val libJob: Job = scope.launch {
        lib = try {
            val p = com.sanobld.laststats.data.model.Period.Overall
            val ar = LibraryRepository.topArtists(service, p, 500)
            val al = LibraryRepository.topAlbums(service, p, 500)
            val tr = LibraryRepository.topTracks(service, p, 1000)
            Lib(
                ar.associate { SearchEngine.norm(it.name) to it.playCount },
                al.associate { SearchEngine.norm(it.artist) + "|" + SearchEngine.norm(it.name) to it.playCount },
                tr.associate { SearchEngine.norm(it.artist) + "|" + SearchEngine.norm(it.name) to it.playCount },
                ar.map { SearchHit(SearchTab.ARTISTS, it.name, "", it.image.real, mine = it.playCount) } +
                    al.map { SearchHit(SearchTab.ALBUMS, it.name, it.artist, it.image.real, mine = it.playCount) } +
                    tr.map { SearchHit(SearchTab.TRACKS, it.name, it.artist, it.image.real, mine = it.playCount) },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val q = _state.value.query.trim()
        if (q.isNotEmpty()) _state.update { it.copy(local = localHits(q)) }
    }

    private fun mineOf(h: SearchHit): Long {
        val l = lib ?: return 0
        return when (h.cat) {
            SearchTab.ARTISTS -> l.artists[SearchEngine.norm(h.name)]
            SearchTab.ALBUMS -> l.albums[SearchEngine.norm(h.artist) + "|" + SearchEngine.norm(h.name)]
            SearchTab.TRACKS -> l.tracks[SearchEngine.norm(h.artist) + "|" + SearchEngine.norm(h.name)]
            else -> null
        } ?: 0
    }

    /** Plays of the user added, then the best answers first. */
    private fun smart(list: List<SearchHit>, q: String): List<SearchHit> =
        SearchEngine.rerank(list.map { h -> mineOf(h).let { if (it > 0) h.copy(mine = it) else h } }, q, _state.value.favProfiles)

    private fun localHits(q: String): List<SearchHit> {
        val l = lib ?: return emptyList()
        if (q.length < 2) return emptyList()
        val tab = _state.value.tab
        return l.hits.asSequence()
            .filter { tab == SearchTab.ALL || it.cat == tab }
            .filter { SearchEngine.match(it.name, q) >= 50 || (it.artist.isNotEmpty() && SearchEngine.match("${it.artist} ${it.name}", q) >= 50) }
            .sortedByDescending { SearchEngine.relevance(it, q) }
            // Merged sources (Last.fm, ListenBrainz, Spotify import) can list the same item twice: one key per row
            .distinctBy { it.key }
            .take(5).toList()
    }

    private var debounce: Job? = null
    private var searchJob: Job? = null
    private var page = 1

    private fun saveRecents() {
        val s = _state.value
        settings.put(Prefs.recentSearches, s.recents)
        settings.put(Prefs.recentItems, SearchEngine.encodeItems(s.recentItems))
    }

    fun onChanged(q: String) {
        debounce?.cancel()
        if (q.trim().isEmpty()) {
            searchJob?.cancel()
            _state.update { it.copy(query = q, results = emptyList(), all = emptyMap(), error = null, searching = false, submitted = false, local = emptyList()) }
            return
        }
        _state.update { it.copy(query = q, searching = true, error = null, submitted = false, local = localHits(q.trim())) }
        debounce = scope.launch {
            delay(400)
            search(q.trim())
        }
    }

    fun submit(text: String) {
        val q = text.trim()
        if (q.isEmpty()) return
        debounce?.cancel()
        _state.update { it.copy(query = q, submitted = true, recents = SearchEngine.addRecent(it.recents, q)) }
        saveRecents()
        search(q)
    }

    fun setSubmitted(v: Boolean) = _state.update { it.copy(submitted = v) }

    fun clear() {
        debounce?.cancel()
        searchJob?.cancel()
        _state.update { it.copy(query = "", results = emptyList(), all = emptyMap(), error = null, searching = false, submitted = false, local = emptyList()) }
    }

    fun clearRecents() {
        _state.update { it.copy(recents = emptyList()) }
        saveRecents()
    }

    fun clearRecentItems() {
        _state.update { it.copy(recentItems = emptyList()) }
        saveRecents()
    }

    fun remember(item: RecentItem) {
        _state.update { it.copy(recentItems = SearchEngine.addRecentItem(it.recentItems, item)) }
        saveRecents()
    }

    fun toggleFav(username: String) {
        val now = _state.value.favProfiles.toMutableSet()
        if (!now.add(username)) now.remove(username)
        settings.put(Prefs.favProfiles, now.toList())
        _state.update { it.copy(favProfiles = now) }
    }

    fun switchTab(tab: Int) {
        if (_state.value.tab == tab) return
        searchJob?.cancel()
        _state.update { it.copy(tab = tab, results = emptyList(), all = emptyMap(), error = null, hasMore = false, loadingMore = false) }
        val q = _state.value.query.trim()
        _state.update { it.copy(local = localHits(q)) }
        if (q.isNotEmpty()) search(q)
    }

    fun retry() {
        val q = _state.value.query.trim()
        if (q.isNotEmpty()) search(q)
    }

    private suspend fun ensureKnown() {
        if (LibraryMerge.splitOn) LibraryRepository.ensureKnown(service, null)
    }

    private class Fetched(val hits: List<SearchHit>, val raw: Int)

    private suspend fun fetch(tab: Int, q: String, limit: Int, p: Int): Fetched = fetchRaw(tab, q, limit, p).let { f ->
        // Last.fm often sends the same item twice: a list must never hold two equal keys.
        Fetched(smart(f.hits.distinctBy { it.key }, q), f.raw)
    }

    private suspend fun fetchRaw(tab: Int, q: String, limit: Int, p: Int): Fetched = when (tab) {
        SearchTab.PROFILES -> service.searchUsers(q, limit, p).let { l -> Fetched(l.map { SearchHit(tab, it.name, "", it.image.real, plays = it.playCount) }, l.size) }
        SearchTab.ARTISTS -> service.searchArtists(q, limit, p).let { l -> Fetched(LibraryMerge.dedupeArtists(l).map { SearchHit(tab, it.name, "", it.image.real, listeners = it.listeners) }, l.size) }
        SearchTab.ALBUMS -> service.searchAlbums(q, limit, p).let { l -> Fetched(LibraryMerge.dedupeAlbums(l).map { SearchHit(tab, it.name, it.artist, it.image.real) }, l.size) }
        else -> service.searchTracks(q, limit, p).let { l -> Fetched(LibraryMerge.dedupeTracks(l).map { SearchHit(tab, it.name, it.artist, it.image.real, listeners = it.listeners) }, l.size) }
    }

    private fun search(q: String) {
        if (q.isEmpty()) return
        searchJob?.cancel()
        searchJob = scope.launch {
            _state.update { it.copy(searching = true, error = null, loadingMore = false) }
            val tab = _state.value.tab
            try {
                ensureKnown()
                if (tab == SearchTab.ALL) {
                    val cats = listOf(SearchTab.PROFILES to 6, SearchTab.ARTISTS to 10, SearchTab.ALBUMS to 10, SearchTab.TRACKS to 10)
                    // Each category on its own: one failing source must not hide the others.
                    var firstError: Exception? = null
                    val res = cats.map { (c, n) ->
                        async {
                            try {
                                fetch(c, q, n, 1)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                if (firstError == null) firstError = e
                                Fetched(emptyList(), 0)
                            }
                        }
                    }.awaitAll()
                    val err = firstError
                    if (err != null && res.all { it.hits.isEmpty() }) throw err
                    _state.update {
                        it.copy(all = cats.map { c -> c.first }.zip(res.map { f -> f.hits }).toMap(), results = emptyList(), searching = false)
                    }
                } else {
                    val size = SearchTab.pageSize(tab)
                    val f = fetch(tab, q, size, 1)
                    page = 1
                    _state.update { it.copy(results = f.hits, all = emptyMap(), searching = false, loadingMore = false, hasMore = f.raw >= size) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(error = e.message ?: e.toString(), searching = false) }
            }
        }
    }

    fun loadMore() {
        val s = _state.value
        if (s.loadingMore || !s.hasMore || s.searching || s.tab == SearchTab.ALL || searchJob?.isActive == true) return
        val q = s.query.trim()
        if (q.isEmpty()) return
        val tab = s.tab
        val next = page + 1
        val size = SearchTab.pageSize(tab)
        _state.update { it.copy(loadingMore = true) }
        searchJob = scope.launch {
            try {
                ensureKnown()
                val res = fetch(tab, q, size, next)
                val cur = _state.value
                if (cur.tab != tab || cur.query.trim() != q) return@launch
                val combined = SearchEngine.mergeUnique(cur.results, res.hits)
                val grew = combined.size > cur.results.size
                page = next
                _state.update { it.copy(results = combined, hasMore = grew && res.raw >= size) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _state.update { it.copy(hasMore = false) }
            } finally {
                // Also when the query changed or the job was cancelled: never stay stuck on "loading".
                _state.update { it.copy(loadingMore = false) }
            }
        }
    }
}
