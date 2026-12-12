package com.sanobld.laststats.domain

import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.model.UserProfile
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.repository.LibraryRepository
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.datetime.Clock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer

/** Progress of a full prefetch. [fraction] goes from 0.0 to 1.0. */
data class PrefetchState(
    val currentStep: String = "",
    val fraction: Double = 0.0,
    val completedSteps: List<String> = emptyList(),
    val isComplete: Boolean = false,
)

/**
 * Loads the main data into [DataCache] ahead of time. A call only goes to the network when its entry is
 * missing or expired (or when [force] is set). A failing call is skipped. Calls are 250 ms apart to stay
 * under the Last.fm rate limit (about 5 requests per second).
 */
object PrefetchService {
    const val STEP_DELAY_MS = 250L
    private const val TOP_LIMIT = 50

    private val allPeriods = listOf(Period.Overall, Period.Week, Period.Month, Period.Quarter, Period.HalfYear, Period.Year)
    private val dashPeriods = listOf(Period.Overall, Period.Week)

    private val _progress = MutableStateFlow(PrefetchState())

    /** Progress read by the first load screen. */
    val progress: StateFlow<PrefetchState> = _progress

    @Volatile
    var isRunning: Boolean = false
        private set

    @Volatile
    private var dashRunning = false

    /** Unix milliseconds of the last full prefetch, 0 before the first one. */
    @Volatile
    var lastPrefetchAt: Long = 0L
        private set

    private class Step(val label: String, val work: suspend () -> Unit)

    private fun topSteps(s: LastFmService, period: Period, force: Boolean): suspend () -> Unit = {
        topList(s, "artists", period, force)
        topList(s, "albums", period, force)
        topList(s, "tracks", period, force)
    }

    private fun fullSteps(s: LastFmService, force: Boolean): List<Step> = listOf(
        Step(tx("pf_1")) { userInfo(s, force) },
        Step(tx("pf_2")) { topList(s, "artists", Period.Overall, force) },
        Step(tx("pf_3")) { topList(s, "albums", Period.Overall, force) },
        Step(tx("pf_4")) { topList(s, "tracks", Period.Overall, force) },
        Step(tx("pf_5")) { recent(s, force = force) },
        Step(tx("pf_6"), topSteps(s, Period.Week, force)),
        Step(tx("pf_7"), topSteps(s, Period.Month, force)),
        Step(tx("pf_8"), topSteps(s, Period.Quarter, force)),
        Step(tx("pf_9"), topSteps(s, Period.HalfYear, force)),
        Step(tx("pf_10"), topSteps(s, Period.Year, force)),
        Step(tx("pf_11")) { monthly(s, force) },
        Step(tx("pf_12")) { loved(s, force) },
    )

    private fun dashboardSteps(s: LastFmService, force: Boolean): List<Step> = listOf(
        Step(tx("pf_1")) { userInfo(s, force) },
        Step(tx("pf_2")) { topList(s, "artists", Period.Overall, force) },
        Step(tx("pf_3")) { topList(s, "albums", Period.Overall, force) },
        Step(tx("pf_4")) { topList(s, "tracks", Period.Overall, force) },
        Step(tx("pf_5")) { recent(s, force = force) },
        Step(tx("pf_13")) { topList(s, "artists", Period.Week, force) },
        Step(tx("pf_14")) {
            topList(s, "albums", Period.Week, force)
            topList(s, "tracks", Period.Week, force)
        },
    )

    private suspend fun runWithProgress(steps: List<Step>) {
        _progress.value = PrefetchState()
        val done = ArrayList<String>()
        try {
            for ((i, step) in steps.withIndex()) {
                _progress.value = PrefetchState(step.label, i.toDouble() / steps.size, done.toList(), false)
                guarded(step.work)
                done.add(step.label)
            }
        } finally {
            // Always finish, so a loading screen never stays blocked.
            _progress.value = PrefetchState("", 1.0, done.toList(), true)
        }
    }

    /** Full import in 12 steps with progress, for the first sign in. Does nothing when one is already running. */
    suspend fun prefetchAllWithProgress(service: LastFmService, force: Boolean = false) {
        if (isRunning) return
        isRunning = true
        try {
            runWithProgress(fullSteps(service, force))
            lastPrefetchAt = Clock.System.now().toEpochMilliseconds()
        } finally {
            isRunning = false
        }
    }

    /** Silent full prefetch (dashboard data first, then the other periods, history and loved tracks). */
    suspend fun prefetchAll(service: LastFmService, force: Boolean = false) {
        if (isRunning) return
        isRunning = true
        try {
            guarded { userInfo(service, force) }
            for (t in listOf("artists", "albums", "tracks")) guarded { topList(service, t, Period.Overall, force) }
            guarded { recent(service, force = force) }
            for (t in listOf("artists", "albums", "tracks")) guarded { topList(service, t, Period.Week, force) }
            for (p in allPeriods) {
                if (p in dashPeriods) continue
                for (t in listOf("artists", "albums", "tracks")) guarded { topList(service, t, p, force) }
            }
            guarded { monthly(service, force) }
            guarded { loved(service, force) }
            lastPrefetchAt = Clock.System.now().toEpochMilliseconds()
        } finally {
            isRunning = false
        }
    }

    /** Dashboard only, with progress (7 steps). */
    suspend fun prefetchDashboardWithProgress(service: LastFmService, force: Boolean = false) {
        if (dashRunning) return
        dashRunning = true
        try {
            runWithProgress(dashboardSteps(service, force))
        } finally {
            dashRunning = false
        }
    }

    /** Dashboard only, no progress. */
    suspend fun prefetchDashboard(service: LastFmService, force: Boolean = false) {
        for (step in dashboardSteps(service, force)) guarded(step.work)
    }

    /** Forgets the saved top lists (after the merge or split options changed). */
    suspend fun clearTopLists() {
        for (p in allPeriods) {
            DataCache.invalidate(DataCache.keyTopArtists(p.apiValue))
            DataCache.invalidate(DataCache.keyTopAlbums(p.apiValue))
            DataCache.invalidate(DataCache.keyTopTracks(p.apiValue))
        }
        LibraryRepository.clearCache()
    }

    // ── Workers ──────────────────────────────────────────────────────────────

    private suspend fun userInfo(s: LastFmService, force: Boolean) {
        val key = DataCache.keyUserInfo()
        if (!force && DataCache.getSync(key) != null) return
        val data = s.getUserInfo() ?: return
        DataCache.setAs(key, UserProfile.serializer(), data)
    }

    private suspend fun topList(s: LastFmService, type: String, period: Period, force: Boolean) {
        val key = when (type) {
            "artists" -> DataCache.keyTopArtists(period.apiValue)
            "albums" -> DataCache.keyTopAlbums(period.apiValue)
            else -> DataCache.keyTopTracks(period.apiValue)
        }
        if (!force && DataCache.getSync(key) != null) return
        when (type) {
            "artists" -> {
                val data = LibraryRepository.topArtists(s, period, TOP_LIMIT)
                if (data.isNotEmpty()) DataCache.setAs(key, ListSerializer(Artist.serializer()), data)
            }
            "albums" -> {
                val data = LibraryRepository.topAlbums(s, period, TOP_LIMIT)
                if (data.isNotEmpty()) DataCache.setAs(key, ListSerializer(Album.serializer()), data)
            }
            else -> {
                val data = LibraryRepository.topTracks(s, period, TOP_LIMIT)
                if (data.isNotEmpty()) DataCache.setAs(key, ListSerializer(Track.serializer()), data)
            }
        }
    }

    private suspend fun recent(s: LastFmService, limit: Int = 10, force: Boolean) {
        val key = DataCache.keyRecentTracks(limit = limit)
        if (!force && DataCache.getSync(key) != null) return
        val data = s.getRecentTracks(limit = limit).tracks
        if (data.isNotEmpty()) DataCache.setAs(key, ListSerializer(Track.serializer()), data)
    }

    private suspend fun monthly(s: LastFmService, force: Boolean) {
        val key = DataCache.keyMonthlyScrobbles()
        if (!force && DataCache.getSync(key) != null) return
        val data = s.getMonthlyScrobbles(months = 12)
        if (data.isNotEmpty()) DataCache.setAs(key, MapSerializer(String.serializer(), Int.serializer()), data)
    }

    private suspend fun loved(s: LastFmService, force: Boolean) {
        val key = DataCache.keyLovedTracks()
        if (!force && DataCache.getSync(key) != null) return
        val data = s.getLovedTracks(limit = 50)
        if (data.isNotEmpty()) DataCache.setAs(key, ListSerializer(Track.serializer()), data)
    }

    /** Runs one worker, ignores its failure (not its cancellation), then waits [STEP_DELAY_MS]. */
    private suspend fun guarded(fn: suspend () -> Unit) {
        try {
            fn()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A failed call is skipped: the screen asks again when it needs the data.
        }
        delay(STEP_DELAY_MS)
    }
}
