package com.sanobld.laststats.data.repository

import com.sanobld.laststats.data.local.ImportFilesStore
import com.sanobld.laststats.data.local.ImportedFile
import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.domain.HistoryMerge
import com.sanobld.laststats.domain.ServiceOrder
import com.sanobld.laststats.domain.PrefetchService
import com.sanobld.laststats.domain.ImportFormats
import com.sanobld.laststats.domain.SpotifyPlays
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * What a Spotify export adds to one year of the history. [waiting]: the year is not downloaded yet (or only in
 * part), so its plays join the history when it is; [missing] is then an estimate.
 */
class ImportYear(val year: Int, val inFile: Int, val missing: List<Scrobble>, val waiting: Boolean, val keep: List<Scrobble> = missing)

/** What an import did: [added] plays are in the history now, [waiting] join it when their year is downloaded. */
class ImportDone(val added: Int, val waiting: Int)

/** The result of reading an export, before anything is saved. */
class ImportPlan(
    val years: List<ImportYear>,
    val read: SpotifyPlays,
    /** Plays newer than the last sync: left out, the next sync (or a later import) brings them. */
    val tooRecent: Int,
) {
    val missing: Int get() = years.sumOf { it.missing.size }
    val waiting: Boolean get() = years.any { it.waiting && it.missing.isNotEmpty() }
}

sealed interface ImportRead {
    class Ok(val plays: SpotifyPlays) : ImportRead
    /** Nothing in the file looks like a listening history. */
    data object NotSpotify : ImportRead
}

/**
 * Imports the listening history of a data export (Spotify, Deezer and others) into the local history.
 * Only plays missing from the history are added (a play already scrobbled from Spotify is found and skipped),
 * and they are kept apart too, so downloading a year again does not lose them (see [ImportedPlaysStore]).
 * The history does not need to be downloaded first: plays of a year not on the device yet wait in
 * [ImportedPlaysStore] and join the history with the download of their year.
 */
object SpotifyImport {
    /** Page of the Spotify account where the data export is asked for. */
    const val PRIVACY_URL = "https://www.spotify.com/account/privacy/"

    private fun yearOf(ts: Long): Int = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.currentSystemDefault()).year

    /** Reads a picked file of any platform (see [ImportFormats]): the export zip or one of its files. */
    suspend fun read(name: String, bytes: ByteArray): ImportRead = withContext(Dispatchers.Default) {
        val plays = ImportFormats.read(name, bytes, ImportFilesStore.tmpDir())
        if (plays == null || plays.files == 0) ImportRead.NotSpotify
        else ImportRead.Ok(plays.copy(fileName = name, original = bytes))
    }

    /**
     * True when the plays of [year] can go into the history now: the year is on the device and complete, or it
     * is before the account was created (the service has nothing to download there) and the history has
     * synced. Any other year would look downloaded with only its Spotify plays, and never be.
     */
    private fun ready(year: Int): Boolean {
        if (ScrobblesStore.isYearCached(year) && ScrobblesStore.isYearComplete(year)) return true
        val reg = ScrobblesRepository.knownRegistrationYear() ?: return false
        if (year >= reg || ScrobblesStore.getMeta() == null) return false
        val lastTs = ScrobblesStore.lastCachedTimestamp()
        if (lastTs > 0L && yearOf(lastTs) >= reg) return true
        // An account with few or no plays of its own: every year since its creation is downloaded and whole
        val now = yearOf(Clock.System.now().epochSeconds)
        return (reg..now).all { ScrobblesStore.isYearCached(it) && ScrobblesStore.isYearComplete(it) }
    }

    /**
     * Imported plays newer than this stay out: they would push the sync cursor past scrobbles not downloaded
     * yet. Everything before the last sync (less the overlap of the next one) has already been asked for, so
     * the Spotify plays of a time the service holds nothing for are not left out for ever.
     */
    internal fun cutoff(): Long {
        val lastTs = ScrobblesStore.lastCachedTimestamp()
        if (ScrobblesStore.incompleteYears().isNotEmpty()) return lastTs
        val synced = (ScrobblesStore.getMeta()?.lastSyncTs ?: 0L) / 1000L
        return maxOf(lastTs, synced - ScrobblesRepository.OVERLAP_SECONDS)
    }

    /** Unix seconds of January 1st of [year] and of the next year, in the time zone of the device. */
    private fun bounds(year: Int): Pair<Long, Long> {
        val tz = TimeZone.currentSystemDefault()
        return LocalDate(year, 1, 1).atStartOfDayIn(tz).epochSeconds to LocalDate(year + 1, 1, 1).atStartOfDayIn(tz).epochSeconds
    }

    /** Compares the export with the history, year by year. Saves nothing. */
    suspend fun plan(read: SpotifyPlays): ImportPlan {
        val cutoff = cutoff()
        val years = ArrayList<ImportYear>()
        var tooRecent = 0
        for ((year, plays) in read.plays.groupBy { yearOf(it.ts) }.entries.sortedBy { it.key }) {
            val base = ScrobblesStore.getRecords(year).orEmpty()
            if (ready(year)) {
                // Plays newer than the last sync would push the sync cursor past scrobbles not downloaded yet
                val eligible = plays.filter { it.ts <= cutoff }
                tooRecent += plays.size - eligible.size
                val missing = withContext(Dispatchers.Default) { HistoryMerge.fill(base, eligible) }
                years.add(ImportYear(year, plays.size, missing, waiting = false, keep = eligible))
            } else {
                // Not downloaded yet: everything is kept, the download sorts out what Last.fm already has
                val missing = withContext(Dispatchers.Default) { HistoryMerge.fill(base, plays) }
                years.add(ImportYear(year, plays.size, missing, waiting = true, keep = plays))
            }
        }
        return ImportPlan(years, read, tooRecent)
    }

    /**
     * Keeps the plays of the [picked] years, and adds to the history those it lacks when their year is ready.
     * The whole export of these years is kept, not only the missing plays: if Spotify is later put before
     * the main service (see ServiceOrder), its copy of every play is there to win.
     */
    suspend fun apply(plan: ImportPlan, picked: Set<Int>, onProgress: (Float) -> Unit = {}): ImportDone {
        val chosen = plan.years.filter { it.year in picked && it.keep.isNotEmpty() }
        if (chosen.isEmpty()) return ImportDone(0, 0)
        // Saving the plays counts as one step, then one step per year added to the history
        val steps = (chosen.size + 1).toFloat()
        onProgress(0f)
        val done = ImportedPlaysStore.mergeLock.withLock {
            val kept = chosen.flatMap { it.keep }
            val read = plan.read
            // What is already in the history and no earlier file brought came from a service
            val earlier = ImportedPlaysStore.everything().values.flatten().mapTo(HashSet()) { ImportedPlaysStore.key(it) }
            val own = chosen.flatMap { ScrobblesStore.getRecords(it.year).orEmpty() }.filter { ImportedPlaysStore.key(it) !in earlier }
            ImportedPlaysStore.remember(own, own, kept)
            ImportedPlaysStore.add(read.source, kept)
            ImportFilesStore.add(read.fileName, read.source, read.original, kept, read.tooShort, read.podcasts, read.noArtist)
            settled = false
            onProgress(1f / steps)
            var added = 0
            var waiting = 0
            chosen.forEachIndexed { i, y ->
                // A year can have been downloaded since the plan: it is checked again
                if (ready(y.year)) added += addKept(y.year) else waiting += y.missing.size
                onProgress((i + 2) / steps)
            }
            ImportDone(added, waiting)
        }
        // Saved top lists were counted without these plays
        if (done.added > 0) PrefetchService.clearTopLists()
        return done
    }

    /**
     * Adds to the history the kept plays of [year] it lacks (call it with [ImportedPlaysStore.mergeLock] held).
     * Plays newer than the last sync stay out. Returns how many were added.
     */
    private suspend fun addKept(year: Int): Int {
        val (from, to) = bounds(year)
        val cutoff = cutoff()
        val bySource = ImportedPlaysStore.bySource(from, to).mapValues { (_, l) -> l.filter { it.ts <= cutoff } }
        val kept = ImportedPlaysStore.between(from, to).filter { it.ts <= cutoff }
        if (kept.isEmpty()) return 0
        val base = ScrobblesStore.getRecords(year).orEmpty()
        if (ServiceOrder.importBeforeMain(AppContainer.instance.settings, bySource.keys)) {
            // An import comes first: its copy of a play replaces the one already saved
            val rest = ServiceOrder.mainOnly(base, emptyList(), bySource.values.flatten())
            val joined = withContext(Dispatchers.Default) {
                ServiceOrder.combine(bySource + (ServiceOrder.mainId() to rest), ServiceOrder.order(AppContainer.instance.settings))
            }
            if (joined == base) return 0
            // The plays of a service a file replaces are kept aside, to come back if the file goes
            val files = bySource.values.flatten().mapTo(HashSet()) { ImportedPlaysStore.key(it) }
            ImportedPlaysStore.remember(base.filter { ImportedPlaysStore.key(it) !in files }, joined, emptyList())
            ScrobblesStore.setYear(year, joined, !ScrobblesStore.isYearCached(year) || ScrobblesStore.isYearComplete(year))
            return (joined.size - base.size).coerceAtLeast(0)
        }
        val extra = withContext(Dispatchers.Default) { HistoryMerge.fill(base, kept) }
        if (extra.isEmpty()) return 0
        // Written as a whole year, not as new scrobbles: this is not a sync and must not move its date
        val joined = withContext(Dispatchers.Default) { ScrobblesRepository.dedupeSorted(base + extra) }
        ScrobblesStore.setYear(year, joined, !ScrobblesStore.isYearCached(year) || ScrobblesStore.isYearComplete(year))
        return (joined.size - base.size).coerceAtLeast(0)
    }

    /** Set once the kept plays have been put into the history since the app started (or the last import). */
    private var settled = false

    /**
     * Adds to the history every kept play that can go in and is not there yet: years no download will bring
     * (before the account was created), and plays an earlier version of the app held back. Called after each
     * full download ([force]) and once after the first sync of a session.
     */
    suspend fun settle(force: Boolean = false) {
        if (settled && !force) return
        val years = ImportedPlaysStore.years()
        var added = 0
        if (years.isNotEmpty()) {
            ScrobblesStore.init()
            ImportedPlaysStore.mergeLock.withLock {
                for (y in years) if (ready(y)) added += addKept(y)
            }
        }
        settled = true
        if (added > 0) PrefetchService.clearTopLists()
    }

    /** Number of imported plays kept on this device. */
    suspend fun importedCount(): Int = ImportedPlaysStore.count()

    /** Takes every imported play out of the history and forgets the files. */
    suspend fun removeAll() = ImportedPlaysStore.mergeLock.withLock {
        val gone = ImportedPlaysStore.everything().values.flatten()
        takeOut(gone)
        restoreHidden(gone)
        ImportedPlaysStore.clear()
        PrefetchService.clearTopLists()
    }

    /** Takes one imported file out: its plays leave the history, except those another file or a service also has. */
    suspend fun removeFile(file: ImportedFile) = ImportedPlaysStore.mergeLock.withLock {
        val others = ImportFilesStore.list().filter { it.id != file.id && it.source == file.source }
            .flatMapTo(HashSet()) { f -> ImportFilesStore.plays(f.id).map { ImportedPlaysStore.key(it) } }
        val gone = ImportFilesStore.plays(file.id).filter { ImportedPlaysStore.key(it) !in others }
        takeOut(gone)
        ImportedPlaysStore.remove(file.source, gone)
        ImportFilesStore.delete(file.id)
        // A play also in a file that stays, written a little differently, was kept once: keep that one now
        val left = ImportFilesStore.list().filter { it.source == file.source }.flatMap { ImportFilesStore.plays(it.id) }
        if (left.isNotEmpty()) ImportedPlaysStore.add(file.source, left)
        restoreHidden(gone)
        // Another platform may hold the same plays at a slightly different time: its copy takes the place
        for (y in gone.map { yearOf(it.ts) }.distinct()) if (ready(y)) addKept(y)
        PrefetchService.clearTopLists()
    }

    /** Removes these plays from the history, except those a service brought too. */
    private suspend fun takeOut(plays: List<Scrobble>) {
        val service = ImportedPlaysStore.serviceKeys()
        val keys = plays.mapTo(HashSet()) { ImportedPlaysStore.key(it) }.apply { removeAll(service) }
        // A play can sit in the year next to its file (time zone change): look in both
        for (y in plays.map { yearOf(it.ts) }.distinct().sorted()) {
            val records = ScrobblesStore.getRecords(y) ?: continue
            val left = records.filter { ImportedPlaysStore.key(it) !in keys }
            if (left.size != records.size) ScrobblesStore.setYear(y, left, ScrobblesStore.isYearComplete(y))
        }
    }

    /** Puts back the plays of a service that the [gone] files had replaced. */
    private suspend fun restoreHidden(gone: List<Scrobble>) {
        val hidden = ImportedPlaysStore.hidden()
        if (hidden.isEmpty()) return
        for (y in gone.map { yearOf(it.ts) }.distinct()) {
            val records = ScrobblesStore.getRecords(y) ?: continue
            val (from, to) = bounds(y)
            val back = withContext(Dispatchers.Default) { HistoryMerge.fill(records, hidden.filter { it.ts >= from && it.ts < to }) }
            if (back.isEmpty()) continue
            ScrobblesStore.setYear(y, ScrobblesRepository.dedupeSorted(records + back), ScrobblesStore.isYearComplete(y))
        }
    }
}
