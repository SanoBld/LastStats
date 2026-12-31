package com.sanobld.laststats.data.repository

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.UserProfile
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.data.remote.LbAdapter
import com.sanobld.laststats.data.remote.TealAdapter
import com.sanobld.laststats.domain.HistoryMerge
import com.sanobld.laststats.domain.ServiceOrder
import kotlin.concurrent.Volatile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime

/** Full download of every year, or only what is new since the last sync. */
enum class SyncMode { Full, Incremental }

/** Progress of a history sync, read by the sync screen and the notifications. */
data class SyncProgress(
    val isLoading: Boolean = false,
    val mode: SyncMode = SyncMode.Full,
    val currentYear: Int = 0,
    val yearIndex: Int = 0,
    val totalYears: Int = 0,
    /** Scrobbles read so far (this year, or this sync). */
    val loaded: Int = 0,
    /** Scrobbles to read, 0 when not known (ListenBrainz does not tell). */
    val total: Int = 0,
    /** Scrobbles that were new in an incremental sync. */
    val newCount: Int = 0,
    /** True for the last state of a sync. */
    val finished: Boolean = false,
    /** True when the sync ended with a failed download, so the history is not up to date. */
    val failed: Boolean = false,
) {
    val isIdle: Boolean get() = !isLoading && !finished

    /** 0.0 to 1.0 over all years. */
    val fraction: Double
        get() {
            if (finished) return 1.0
            if (totalYears <= 0) return 0.0
            val inYear = if (total > 0) (loaded.toDouble() / total).coerceIn(0.0, 1.0) else 0.0
            return ((yearIndex + inYear) / totalYears).coerceIn(0.0, 1.0)
        }

    companion object {
        val Idle = SyncProgress()
    }
}

/**
 * The whole listening history on the device. Years are downloaded page by page (200 per page, 200 ms apart),
 * saved in [ScrobblesStore], and later only the new scrobbles are fetched.
 * When both services are linked and the merge is on, the other service fills the holes (see [HistoryMerge]).
 */
object ScrobblesRepository {
    private const val FAR_FUTURE = 4_000_000_000L
    /** What makes two records the same play: the key of the database. */
    private data class PlayId(val ts: Long, val track: String, val artist: String)

    private const val PAGE_DELAY_MS = 200L
    private const val PAGE_SIZE = 200

    /**
     * An incremental sync starts this long before the newest saved scrobble. A scrobbler that was offline
     * sends its plays later with their old times: asking only for "newer than the last one" would lose them.
     * Plays already saved are recognised and kept once.
     */
    internal const val OVERLAP_SECONDS = 3L * 86_400L

    private val _progress = MutableStateFlow(SyncProgress.Idle)

    /** Progress of the running sync. */
    val progress: StateFlow<SyncProgress> = _progress

    @Volatile
    var isRunning: Boolean = false
        private set

    /** One sync at a time: the home screen, charts, background task and onboarding may all ask at once. */
    private val runLock = Mutex()

    private val yearLock = Mutex()
    private val yearsInLoading = HashSet<Int>()

    private val settings get() = AppContainer.instance.settings

    private fun tz(): TimeZone = TimeZone.currentSystemDefault()

    private fun nowSec(): Long = Clock.System.now().epochSeconds

    private fun yearOf(ts: Long): Int = Instant.fromEpochSeconds(ts).toLocalDateTime(tz()).year

    /** True before the first sync ever finished. */
    val isFirstLoad: Boolean get() = ScrobblesStore.getMeta() == null

    /**
     * Year the account was created, from the saved profile. Falls back to three years ago
     * when the profile is not saved yet or its date is not believable.
     */
    fun registrationYear(): Int {
        val nowYear = yearOf(nowSec())
        val info = DataCache.getStaleAs(DataCache.keyUserInfo(), UserProfile.serializer())
        val reg = info?.registeredAt ?: 0L
        if (reg > 0L) {
            val y = yearOf(reg)
            if (y in 1970..nowYear) return y
        }
        return nowYear - 3
    }

    /** Year the account was created, or null when the profile is not saved yet (no guess, unlike [registrationYear]). */
    fun knownRegistrationYear(): Int? {
        val reg = DataCache.getStaleAs(DataCache.keyUserInfo(), UserProfile.serializer())?.registeredAt ?: 0L
        if (reg <= 0L) return null
        return yearOf(reg).takeIf { it in 1970..yearOf(nowSec()) }
    }

    /** Unix seconds of January 1st of [year] and the end of its range (now for the current year). */
    fun yearRange(year: Int, nowSec: Long = nowSec(), tz: TimeZone = tz()): Pair<Long, Long> {
        val from = LocalDate(year, 1, 1).atStartOfDayIn(tz).epochSeconds
        val currentYear = Instant.fromEpochSeconds(nowSec).toLocalDateTime(tz).year
        val to = if (year == currentYear) nowSec else LocalDate(year + 1, 1, 1).atStartOfDayIn(tz).epochSeconds
        return from to to
    }

    /**
     * One record per play (same time, track and artist: the key of the database), oldest first.
     * Two different tracks at the same second are both kept.
     */
    fun dedupeSorted(records: List<Scrobble>): List<Scrobble> {
        val seen = HashSet<PlayId>(records.size * 2)
        val out = ArrayList<Scrobble>(records.size)
        for (r in records) if (seen.add(PlayId(r.ts, r.track, r.artist))) out.add(r)
        out.sortBy { it.ts }
        return out
    }

    private class Fetched(val records: List<Scrobble>, val ok: Boolean)

    /**
     * Reads the main service from [from] to [to] (unix seconds). A failing page stops the read and
     * [Fetched.ok] is false, so a half year is never saved as done.
     */
    private suspend fun fetchMain(
        service: LastFmService,
        from: Long,
        to: Long?,
        onProgress: (loaded: Int, total: Int) -> Unit,
    ): Fetched {
        val out = ArrayList<Scrobble>()
        if (DataSource.lb) {
            return try {
                val progress = { n: Int -> onProgress(n, 0) }
                val rows = if (DataSource.main == Service.TEAL) {
                    TealAdapter.fetchRange(service.username, from, to, progress)
                } else {
                    LbAdapter.of(DataSource.main).fetchRange(service.username, from, to, progress)
                }
                for (r in rows) out.add(Scrobble(r.ts, r.track, r.artist, r.album))
                Fetched(out, true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                Fetched(out, false)
            }
        }
        var page = 1
        var totalPages = 1
        var ok = true
        do {
            try {
                val res = pageWithRetry(service, page, from, to)
                totalPages = res.totalPages
                onProgress(out.size, res.total.toInt())
                for (t in res.tracks) {
                    if (t.nowPlaying || t.playedAt <= 0L) continue
                    out.add(Scrobble(t.playedAt, t.name, t.artist, t.album))
                }
                page++
                if (page <= totalPages) delay(PAGE_DELAY_MS)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ok = false
                break
            }
        } while (page <= totalPages)
        return Fetched(out, ok)
    }

    /**
     * One page, tried up to three times (1 s, then 3 s apart): a short network drop in the middle of a
     * long download no longer throws the whole year away.
     */
    private suspend fun pageWithRetry(service: LastFmService, page: Int, from: Long, to: Long?) =
        run {
            var last: Exception? = null
            for (attempt in 0 until 3) {
                try {
                    return@run service.getRecentTracks(limit = PAGE_SIZE, page = page, from = from, to = to)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    last = e
                    if (attempt < 2) delay(if (attempt == 0) 1_000L else 3_000L)
                }
            }
            throw last ?: IllegalStateException("page $page")
        }

    /**
     * Downloads (or reloads) a whole year and saves it. A year that is already saved complete is returned
     * as is unless [force] is set. Returns an empty list when the same year is already being loaded.
     */
    suspend fun loadYear(
        year: Int,
        service: LastFmService,
        force: Boolean = false,
        onProgress: ((loaded: Int, total: Int) -> Unit)? = null,
    ): List<Scrobble> {
        if (!force && ScrobblesStore.isYearCached(year) && ScrobblesStore.isYearComplete(year)) {
            return ScrobblesStore.getRecords(year).orEmpty()
        }
        val started = yearLock.withLock { yearsInLoading.add(year) }
        if (!started) return emptyList()
        try {
            val (from, to) = yearRange(year)
            val fetched = fetchMain(service, from, to) { l, t -> onProgress?.invoke(l, t) }
            var ok = fetched.ok
            val own = withContext(Dispatchers.Default) { dedupeSorted(fetched.records) }
            var others: Map<String, List<Scrobble>> = emptyMap()
            if (DataSource.mergeActive(settings)) {
                try {
                    others = HistoryMerge.fetchOthers(settings, from, to)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    ok = false
                }
            }
            // Plays imported from a file (Spotify export) are not on the service: merge them in again, or
            // downloading the year again would lose them. The sources are joined in the order the person chose
            // (see ServiceOrder): the first keeps all its plays, the next ones fill the holes.
            var records: List<Scrobble>
            ImportedPlaysStore.mergeLock.withLock {
                val imported = ImportedPlaysStore.bySource(from, to)
                val order = ServiceOrder.order(settings)
                records = withContext(Dispatchers.Default) {
                    ServiceOrder.combine(
                        mapOf(ServiceOrder.mainId() to own) + others + imported,
                        order,
                    )
                }
                // The imported plays all stay kept, even those the services have too: the order can change
                // later and put Spotify first, its copy must then still be there.
                ImportedPlaysStore.remember(own + others.values.flatten(), records, imported.values.flatten())
                ScrobblesStore.setYear(year, records, complete = ok)
            }
            // An older year says nothing about the newest scrobbles: it does not move the date of the last sync
            if ((ok && year == yearOf(nowSec())) || (ScrobblesStore.getMeta()?.lastSyncTs ?: 0L) == 0L) ScrobblesStore.setLastSync()
            return records
        } finally {
            yearLock.withLock { yearsInLoading.remove(year) }
        }
    }

    /**
     * Full import, year by year, from the registration year to now. Years already saved complete are skipped
     * (the current one too: its new scrobbles come from [syncNew] right after), so a restored backup is cheap.
     */
    suspend fun loadAll(service: LastFmService, force: Boolean = false) {
        if (!runLock.tryLock()) return
        isRunning = true
        val regYear = registrationYear()
        val currentYear = yearOf(nowSec())
        val years = (regYear..currentYear).toList()
        try {
            for ((i, year) in years.withIndex()) {
                if (!force && ScrobblesStore.isYearCached(year) && ScrobblesStore.isYearComplete(year)) continue
                _progress.value = SyncProgress(true, SyncMode.Full, year, i, years.size)
                loadYear(year, service, force) { loaded, total ->
                    _progress.value = SyncProgress(true, SyncMode.Full, year, i, years.size, loaded, total)
                }
            }
            // Imported plays of years the service has nothing to download for (before the account was created)
            try {
                SpotifyImport.settle(force = true)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        } finally {
            isRunning = false
            runLock.unlock()
            // A year that broke early is saved as not complete: the next sync downloads it again
            _progress.value = SyncProgress(
                isLoading = false, mode = SyncMode.Full, totalYears = years.size, finished = true,
                failed = ScrobblesStore.incompleteYears().isNotEmpty(),
            )
        }
        if (!force && ScrobblesStore.lastCachedTimestamp() > 0L) syncNew(service, fromLoadAll = true)
    }

    /**
     * Fetches only the scrobbles newer than the last saved one and adds them. Returns how many were new.
     * With no history yet it starts a full import. With a half-loaded year it reloads everything.
     */
    suspend fun syncNew(service: LastFmService, fromLoadAll: Boolean = false): Int {
        if (isRunning) return 0
        val lastTs = ScrobblesStore.lastCachedTimestamp()
        if (lastTs == 0L) {
            if (!fromLoadAll) loadAll(service)
            return 0
        }
        // A year never downloaded (a history restored from a file that starts later, for one) is a hole: the
        // full load fills it and skips the years already whole.
        val missing = (registrationYear()..yearOf(lastTs)).any { !ScrobblesStore.isYearCached(it) }
        if ((ScrobblesStore.incompleteYears().isNotEmpty() || missing) && !fromLoadAll) {
            loadAll(service)
            return 0
        }
        if (!runLock.tryLock()) return 0
        isRunning = true
        _progress.value = SyncProgress(true, SyncMode.Incremental, totalYears = 1)
        var added = 0
        var failed = false
        try {
            val now = nowSec()
            // From the last sync when it is older than the newest play (an imported one can be newer)
            val synced = (ScrobblesStore.getMeta()?.lastSyncTs ?: 0L) / 1000L
            val since = if (synced > 0L) minOf(lastTs + 1, synced) else lastTs + 1
            val fetchFrom = (since - OVERLAP_SECONDS).coerceAtLeast(1L)
            val fetched = fetchMain(service, fetchFrom, if (DataSource.lb) null else now) { l, t ->
                _progress.value = SyncProgress(true, SyncMode.Incremental, totalYears = 1, loaded = l, total = t)
            }
            // Pages come newest first: a partial result would push the last time forward and leave a hole for good.
            val newRecords = ArrayList<Scrobble>()
            val syncOk = fetched.ok
            if (syncOk) newRecords.addAll(fetched.records)

            if (syncOk && DataSource.mergeActive(settings)) {
                val pending = settings.get(Prefs.mergePending).toLong()
                val from = if (pending > 0L && pending < fetchFrom) pending else fetchFrom
                try {
                    val others = HistoryMerge.fetchOthers(settings, from = from)
                    if (others.values.any { it.isNotEmpty() }) {
                        val base = ArrayList<Scrobble>()
                        for (y in yearOf(from)..yearOf(now)) {
                            base.addAll(ScrobblesStore.getRecords(y).orEmpty().filter { it.ts >= from - HistoryMerge.TOLERANCE })
                        }
                        // The new plays of every service, joined in the chosen order on top of what is saved
                        val mainNew = ArrayList(newRecords)
                        newRecords.clear()
                        newRecords.addAll(
                            withContext(Dispatchers.Default) {
                                ServiceOrder.addOn(
                                    base,
                                    mapOf(ServiceOrder.mainId() to mainNew) + others,
                                    ServiceOrder.order(settings),
                                )
                            },
                        )
                    }
                    settings.put(Prefs.mergePending, 0)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The other service is retried from the start of this gap at the next sync.
                    if (pending == 0L) settings.put(Prefs.mergePending, (lastTs + 1).toInt())
                }
            }
            if (syncOk) {
                // With nothing new this still saves the time of the sync.
                added = ScrobblesStore.addNew(newRecords)
                // A scrobble that a file already had word for word is the service's too
                if (newRecords.isNotEmpty() && ImportedPlaysStore.years().isNotEmpty()) {
                    val files = ImportedPlaysStore.between(newRecords.minOf { it.ts }, newRecords.maxOf { it.ts } + 1)
                    ImportedPlaysStore.remember(newRecords, newRecords, files)
                }
                try {
                    SpotifyImport.settle()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                }
            } else {
                failed = true
            }
        } finally {
            isRunning = false
            runLock.unlock()
            _progress.value = SyncProgress(
                isLoading = false, mode = SyncMode.Incremental, totalYears = 1, newCount = added,
                finished = true, failed = failed,
            )
        }
        return added
    }

    /**
     * Scrobbles of the whole history on the device when both services are joined, else 0.
     * The counter of the profile comes from one service only: it does not know the plays of the other one.
     */
    fun mergedLocalCount(): Long =
        if (localIsRicher()) ScrobblesStore.getTotalScrobbleCount().toLong() else 0L

    /**
     * True when the history on the device holds more than the main service knows: the other service joined in,
     * or plays imported from Spotify. Counts and tops of the account then come from the device.
     */
    fun localIsRicher(): Boolean = DataSource.mergeActive(settings) || ImportedPlaysStore.years().isNotEmpty()

    /** First year with something to show: the account's, or an earlier one brought by an import. */
    fun firstYear(): Int {
        val local = ScrobblesStore.getCachedYears().firstOrNull { (ScrobblesStore.yearSize(it) ?: 0) > 0 }
        return listOfNotNull(registrationYear(), local, ImportedPlaysStore.years().firstOrNull()).min()
    }

    /** True when the whole history of the account is on the device. */
    fun historyComplete(): Boolean =
        ScrobblesStore.getMeta() != null && ScrobblesStore.getTotalScrobbleCount() > 0 && ScrobblesStore.incompleteYears().isEmpty()

    /** A year joined with its imported plays, and what it was joined from. */
    private class Joined(
        val before: List<Scrobble>?, val year: List<Scrobble>?, val after: List<Scrobble>?,
        val imports: Long, val order: List<String>, val plays: List<Scrobble>,
    )

    private val joinedLock = Mutex()
    private val joinedYears = HashMap<Int, Joined>()

    /**
     * The saved plays of [year] with the imported plays they lack. Joining them is the slow part for a long
     * history, and most screens ask for it: it is done again only when the year, the imports or the order of
     * the sources change.
     */
    private suspend fun joinedYear(year: Int): List<Scrobble> = joinedLock.withLock {
        val tz = TimeZone.currentSystemDefault()
        val from = LocalDate(year, 1, 1).atStartOfDayIn(tz).epochSeconds
        val to = LocalDate(year + 1, 1, 1).atStartOfDayIn(tz).epochSeconds
        // Read before the data: a change made meanwhile is then seen at the next call
        val imports = ImportedPlaysStore.revision
        val order = ServiceOrder.order(settings)
        val before = ScrobblesStore.getRecords(year - 1)
        val own = ScrobblesStore.getRecords(year)
        val after = ScrobblesStore.getRecords(year + 1)
        joinedYears[year]?.let {
            if (it.before === before && it.year === own && it.after === after && it.imports == imports && it.order == order) {
                return@withLock it.plays
            }
        }
        val saved = ScrobblesStore.recordsBetween(from, to)
        val imported = ImportedPlaysStore.between(from, to)
        val plays = if (imported.isEmpty()) saved else withContext(Dispatchers.Default) {
            // A play saved just across midnight of the new year is the same play
            val around = ScrobblesStore.recordsBetween(from - HistoryMerge.TOLERANCE, to + HistoryMerge.TOLERANCE)
            dedupeSorted(saved + HistoryMerge.fill(around, imported))
        }
        joinedYears[year] = Joined(before, own, after, imports, order, plays)
        plays
    }

    /**
     * The saved scrobbles between two Unix times (end excluded) with the imported plays they lack, even those
     * not joined in yet (they wait for the history to be downloaded).
     */
    suspend fun playsBetween(from: Long, to: Long): List<Scrobble> = withContext(Dispatchers.Default) {
        if (to <= from) return@withContext emptyList()
        val imported = ImportedPlaysStore.years()
        if (imported.isEmpty()) return@withContext ScrobblesStore.recordsBetween(from, to)
        val tz = TimeZone.currentSystemDefault()
        fun yearOf(ts: Long) = Instant.fromEpochSeconds(ts).toLocalDateTime(tz).year
        val years = imported + ScrobblesStore.getCachedYears()
        // One year of margin: a change of time zone can move a few plays to the next year
        val first = maxOf(yearOf(from), years.min() - 1)
        val last = minOf(yearOf(to - 1), years.max() + 1)
        val parts = ArrayList<List<Scrobble>>()
        for (y in first..last) {
            val plays = joinedYear(y)
            val start = lowerBound(plays, from)
            val end = lowerBound(plays, to)
            if (start < end) parts.add(if (start == 0 && end == plays.size) plays else plays.subList(start, end))
        }
        if (parts.size <= 1) return@withContext parts.firstOrNull().orEmpty()
        val out = ArrayList<Scrobble>(parts.sumOf { it.size })
        for (part in parts) out.addAll(part)
        out
    }

    private fun lowerBound(list: List<Scrobble>, ts: Long): Int {
        var lo = 0
        var hi = list.size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (list[mid].ts < ts) lo = mid + 1 else hi = mid
        }
        return lo
    }

    /** Every play on this device, oldest first: the saved history and the imported files. */
    suspend fun allPlays(): List<Scrobble> = playsBetween(0L, FAR_FUTURE)

    /** Years with something on this device, downloaded or imported, oldest first. */
    fun localYears(): List<Int> = (ScrobblesStore.getCachedYears() + ImportedPlaysStore.years()).distinct().sorted()

    fun hasYear(year: Int): Boolean = ScrobblesStore.isYearCached(year) || year in ImportedPlaysStore.years()

    /** Changes with the saved history and with the imports: for what is computed from both. */
    fun dataRevision(): Long = ScrobblesStore.revision.value * 1_000_003L + ImportedPlaysStore.revision

    /** The saved scrobbles of [year] with the imported plays they lack, even those not joined in yet. */
    suspend fun recordsWithImports(year: Int): List<Scrobble> = joinedYear(year)

    /** Number of plays to show for the account itself: the larger of the service counter and the joined history. */
    fun displayTotal(remote: Long): Long = maxOf(remote, mergedLocalCount())

    /**
     * Joins the saved history again in the order of the sources the person just chose (see [ServiceOrder]).
     * Only what is not on the device is downloaded: the other service, year by year, when both are joined.
     * The main service's plays are already saved and the Spotify ones are kept apart, so nothing else is
     * fetched. Waits for a running sync. Returns how many years changed; throws when a download fails (the
     * years done so far stay done, the rest keep the old order until it is run again).
     */
    suspend fun applyOrder(
        previous: List<String>,
        service: LastFmService?,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Int {
        runLock.lock()
        isRunning = true
        try {
            val years = ScrobblesStore.getCachedYears().sorted()
            val merged = DataSource.mergeActive(settings)
            val order = ServiceOrder.order(settings)
            val cutoff = SpotifyImport.cutoff()
            // The main service's own copy of a play is on the device only where it came first. Moved before a
            // source that used to beat it, its copies are downloaded again: every year is rebuilt from scratch.
            val full = ServiceOrder.needsMainAgain(previous, order)
            var changed = 0
            for ((i, y) in years.withIndex()) {
                onProgress(i, years.size)
                if (full && service != null) {
                    val before = ScrobblesStore.getRecords(y).orEmpty()
                    val after = loadYear(y, service, force = true)
                    if (after != before) changed++
                    continue
                }
                val (from, to) = yearRange(y)
                val others = if (merged) HistoryMerge.fetchOthers(settings, from, to) else emptyMap()
                val other = others.values.flatten()
                ImportedPlaysStore.mergeLock.withLock {
                    val bySource = ImportedPlaysStore.bySource(from, to).mapValues { (_, l) -> l.filter { it.ts <= cutoff } }
                    val imported = bySource.values.flatten()
                    if (other.isEmpty() && imported.isEmpty()) return@withLock
                    val local = ScrobblesStore.getRecords(y).orEmpty()
                    val joined = withContext(Dispatchers.Default) {
                        val main = ServiceOrder.mainOnly(local, other, imported)
                        ServiceOrder.combine(
                            mapOf(ServiceOrder.mainId() to main) + others + bySource,
                            order,
                        )
                    }
                    if (joined != local) {
                        val files = imported.toHashSet()
                        ImportedPlaysStore.remember(local.filter { it !in files }, joined, emptyList())
                        ScrobblesStore.setYear(y, joined, ScrobblesStore.isYearComplete(y))
                        changed++
                    }
                }
            }
            onProgress(years.size, years.size)
            return changed
        } finally {
            isRunning = false
            runLock.unlock()
        }
    }

    /** Throws the saved history away and downloads everything again. */
    suspend fun forceReload(service: LastFmService) {
        // teal.fm keeps its own copy of the plays: it goes too, or deleted plays would stay
        TealAdapter.reset()
        loadAll(service, force = true)
    }

    /** Back to the idle state (after the sync screen showed the result). */
    fun resetProgress() {
        if (!isRunning) _progress.value = SyncProgress.Idle
    }
}
