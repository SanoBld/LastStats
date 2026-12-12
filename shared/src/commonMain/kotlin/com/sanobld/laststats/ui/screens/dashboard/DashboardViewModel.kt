package com.sanobld.laststats.ui.screens.dashboard

import com.sanobld.laststats.core.nowSeconds
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.NewsItem
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.data.remote.NewsService
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.model.UserProfile
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.FriendEntry
import com.sanobld.laststats.data.repository.FriendsRepository
import com.sanobld.laststats.data.repository.LibraryRepository
import com.sanobld.laststats.domain.PrefetchService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer

/** Best item of one period, shown in the highlight strip. */
data class PeriodTop(val artist: Artist? = null, val album: Album? = null, val track: Track? = null) {
    val isEmpty: Boolean get() = artist == null && album == null && track == null
}

/** Everything the dashboard shows. */
data class DashboardState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    /** Set only when nothing could be shown at all. */
    val error: String? = null,
    /** True when the screen shows saved data because the network failed. */
    val offline: Boolean = false,
    val user: UserProfile? = null,
    val topArtist: Artist? = null,
    val topAlbum: Album? = null,
    val topTrack: Track? = null,
    val recent: List<Track> = emptyList(),
    val nowPlaying: Track? = null,
    val friends: List<FriendEntry> = emptyList(),
    val lovedCount: Int = 0,
    /** The track loved last, shown on the favourites card. */
    val lastLoved: Track? = null,
    val news: List<NewsItem> = emptyList(),
    val unreadNews: Int = 0,
    val week: PeriodTop = PeriodTop(),
    val month: PeriodTop = PeriodTop(),
    val year: PeriodTop = PeriodTop(),
    /** Random number that keeps the greeting stable while the screen lives. */
    val greetSeed: Int = 0,
    /** Plays of the joined Last.fm + ListenBrainz history on the device, 0 when the merge is off. */
    val localCount: Long = 0L,
) {
    val total: Long get() = maxOf(user?.playCount ?: 0L, localCount)

    /** Whole days since the account was created. */
    val days: Int
        get() {
            val reg = user?.registeredAt ?: 0L
            if (reg <= 0) return 0
            return ((nowSeconds() - reg) / 86400L).toInt().coerceAtLeast(0)
        }

    val avgPerDay: Double get() = if (days > 0) total.toDouble() / days else 0.0
    val weekly: Int get() = (avgPerDay * 7).let { kotlin.math.round(it).toInt() }
    val hasStripData: Boolean get() = !week.isEmpty || !month.isEmpty || !year.isEmpty
}

/** Loads and refreshes the dashboard data. Saved data is shown first, then the network. */
class DashboardViewModel(
    val service: LastFmService,
    private val username: String,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(DashboardState(greetSeed = (nowSeconds() % 10_000).toInt()))
    val state: StateFlow<DashboardState> = _state

    private val LOVED_KEY = "dash_loved_count_${username.lowercase()}"

    private var loadJob: Job? = null
    private var pollJob: Job? = null
    private var countJob: Job? = null

    /** Reads what is already saved on this device. Nothing here touches the network. */
    private fun readSaved(): DashboardState {
        val user = DataCache.getStaleAs(DataCache.keyUserInfo(), UserProfile.serializer())
        val artists = DataCache.getStaleAs(DataCache.keyTopArtists(Period.Overall.apiValue), ListSerializer(Artist.serializer()))
        val albums = DataCache.getStaleAs(DataCache.keyTopAlbums(Period.Overall.apiValue), ListSerializer(Album.serializer()))
        val tracks = DataCache.getStaleAs(DataCache.keyTopTracks(Period.Overall.apiValue), ListSerializer(Track.serializer()))
        val recent = DataCache.getStaleAs(DataCache.keyRecentTracks(limit = 10), ListSerializer(Track.serializer())).orEmpty()
        return _state.value.copy(
            user = user,
            topArtist = artists?.firstOrNull(),
            topAlbum = albums?.firstOrNull(),
            topTrack = tracks?.firstOrNull(),
            recent = recent,
            nowPlaying = recent.firstOrNull { it.nowPlaying },
            // Saved count, so the card does not show 0 at start while the network answers.
            lovedCount = DataCache.getStaleAs(LOVED_KEY, kotlinx.serialization.serializer<Int>()) ?: _state.value.lovedCount,
        )
    }

    /** First load. Shows saved data at once when there is some. */
    fun start() {
        val saved = readSaved()
        if (saved.user != null) _state.value = saved.copy(loading = false)
        load(initial = true)
        startPolling()
        // The total follows the saved history, so a sync that adds the plays of the other service shows at once
        countJob?.cancel()
        countJob = scope.launch {
            ScrobblesStore.revision.collect {
                val n = ScrobblesRepository.mergedLocalCount()
                _state.update { s -> if (s.localCount == n) s else s.copy(localCount = n) }
            }
        }
    }

    /** Pull to refresh and the retry button. */
    /** Returns the loading job, so pull to refresh can spin until the data is there. */
    fun refresh(): Job = load(initial = false)

    private fun load(initial: Boolean): Job {
        loadJob?.cancel()
        return scope.launch {
            val hadData = _state.value.user != null
            _state.update { it.copy(loading = !hadData, refreshing = hadData && !initial, error = null) }
            var failed = false
            var failure = ""
            try {
                coroutineScope {
                    val user = async { runCatching { service.getUserInfo() }.onFailure { failed = true; failure = it.message.orEmpty() }.getOrNull() }
                    val recent = async { runCatching { service.getRecentTracks(limit = 10).tracks }.onFailure { failed = true }.getOrNull() }
                    val artists = async { runCatching { LibraryRepository.topArtists(service, Period.Overall, 50) }.getOrNull() }
                    val albums = async { runCatching { LibraryRepository.topAlbums(service, Period.Overall, 50) }.getOrNull() }
                    val tracks = async { runCatching { LibraryRepository.topTracks(service, Period.Overall, 50) }.getOrNull() }
                    val u = user.await()
                    if (u != null) DataCache.setAs(DataCache.keyUserInfo(), UserProfile.serializer(), u)
                    val r = recent.await()
                    if (!r.isNullOrEmpty()) DataCache.setAs(DataCache.keyRecentTracks(limit = 10), ListSerializer(Track.serializer()), r)
                    val a = artists.await()
                    val b = albums.await()
                    val t = tracks.await()
                    if (!a.isNullOrEmpty()) DataCache.setAs(DataCache.keyTopArtists(Period.Overall.apiValue), ListSerializer(Artist.serializer()), a)
                    if (!b.isNullOrEmpty()) DataCache.setAs(DataCache.keyTopAlbums(Period.Overall.apiValue), ListSerializer(Album.serializer()), b)
                    if (!t.isNullOrEmpty()) DataCache.setAs(DataCache.keyTopTracks(Period.Overall.apiValue), ListSerializer(Track.serializer()), t)
                    _state.update {
                        it.copy(
                            user = u ?: it.user,
                            recent = r ?: it.recent,
                            nowPlaying = (r ?: it.recent).firstOrNull { x -> x.nowPlaying },
                            topArtist = a?.firstOrNull() ?: it.topArtist,
                            topAlbum = b?.firstOrNull() ?: it.topAlbum,
                            topTrack = t?.firstOrNull() ?: it.topTrack,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                failed = true
                failure = e.message.orEmpty()
            }
            val now = _state.value
            if (now.user == null) {
                _state.update { it.copy(loading = false, refreshing = false, error = failure.ifEmpty { "error" }) }
                return@launch
            }
            _state.update { it.copy(loading = false, refreshing = false, offline = failed) }
            loadExtras()
        }.also { loadJob = it }
    }

    /** Friends and the week, month and year highlights. Failures leave the old values. */
    private suspend fun loadExtras() {
        coroutineScope {
            val friends = async { runCatching { FriendsRepository.load(service) }.getOrNull() }
            val news = async { runCatching { NewsService.fetch() }.getOrNull() }
            val loved = async { runCatching { service.getLovedTracksCount() }.getOrNull() }
            val lastLoved = async { runCatching { service.getLovedTracks(1).firstOrNull() }.getOrNull() }
            val tops = listOf(Period.Week, Period.Month, Period.Year).map { p ->
                async {
                    val a = runCatching { LibraryRepository.topArtists(service, p, 1) }.getOrNull()?.firstOrNull()
                    val b = runCatching { LibraryRepository.topAlbums(service, p, 1) }.getOrNull()?.firstOrNull()
                    val t = runCatching { LibraryRepository.topTracks(service, p, 1) }.getOrNull()?.firstOrNull()
                    PeriodTop(a, b, t)
                }
            }
            val f = friends.await()
            val lc = loved.await()
            if (lc != null) {
                try {
                    DataCache.setAs(LOVED_KEY, kotlinx.serialization.serializer<Int>(), lc)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Only a start-up shortcut.
                }
            }
            val nw = news.await()
            val seen = AppContainer.instance.settings.get(Prefs.newsSeen).toSet()
            val (w, m, y) = tops.awaitAll()
            _state.update {
                it.copy(
                    friends = f ?: it.friends,
                    lovedCount = lc ?: it.lovedCount,
                    lastLoved = lastLoved.await() ?: it.lastLoved,
                    news = nw?.takeIf { n -> n.isNotEmpty() } ?: it.news,
                    unreadNews = (nw?.takeIf { n -> n.isNotEmpty() } ?: it.news).count { n -> n.id !in seen },
                    week = if (w.isEmpty) it.week else w,
                    month = if (m.isEmpty) it.month else m,
                    year = if (y.isEmpty) it.year else y,
                )
            }
        }
    }

    /** Refreshes the now playing track every 20 seconds while the screen is open (a minute in eco mode). */
    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            while (isActive) {
                delay(if (AppContainer.instance.state.ecoModeActive.value) 60_000 else 20_000)
                // Hidden app: no network call until it is shown again.
                com.sanobld.laststats.core.AppVisibility.awaitVisible()
                val r = runCatching { service.getRecentTracks(limit = 10).tracks }.getOrNull() ?: continue
                if (r.isEmpty()) continue
                _state.update { it.copy(recent = r, nowPlaying = r.firstOrNull { x -> x.nowPlaying }) }
            }
        }
    }

    /** Re-reads the saved data after a background sync wrote new values. */
    fun reloadFromCache() {
        _state.value = readSaved().copy(loading = false)
    }

    /** Marks news as read and updates the bell. */
    fun markNewsSeen(ids: Collection<String>) {
        val settings = AppContainer.instance.settings
        val seen = (settings.get(Prefs.newsSeen) + ids).distinct()
        settings.put(Prefs.newsSeen, seen)
        val set = seen.toSet()
        _state.update { it.copy(unreadNews = it.news.count { n -> n.id !in set }) }
    }

    fun stop() {
        countJob?.cancel()
        pollJob?.cancel()
        loadJob?.cancel()
    }

    /** Warms the cache for the dashboard in the background. */
    fun prefetch() {
        scope.launch { runCatching { PrefetchService.prefetchDashboard(service) } }
    }
}
