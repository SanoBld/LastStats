package com.sanobld.laststats.data.repository

import com.sanobld.laststats.core.looksLikeZip
import com.sanobld.laststats.core.forEachZipText
import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.domain.HistoryMerge
import com.sanobld.laststats.domain.ServiceOrder
import com.sanobld.laststats.domain.PrefetchService
import com.sanobld.laststats.domain.SpotifyHistory
import com.sanobld.laststats.domain.SpotifyPlays
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.LocalDate
import kotlinx.datetime.atStartOfDayIn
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
    /** The file is a zip but this device cannot open zip files: pick the JSON files inside instead. */
    data object ZipUnsupported : ImportRead
    /** Nothing in the file looks like a Spotify listening history. */
    data object NotSpotify : ImportRead
}

/**
 * Imports the listening history of a Spotify data export into the local history.
 * Only plays missing from the history are added (a play already scrobbled from Spotify is found and skipped),
 * and they are kept apart too, so downloading a year again does not lose them (see [ImportedPlaysStore]).
 * The history does not need to be downloaded first: plays of a year not on the device yet wait in
 * [ImportedPlaysStore] and join the history with the download of their year.
 */
object SpotifyImport {
    /** Page of the Spotify account where the data export is asked for. */
    const val PRIVACY_URL = "https://www.spotify.com/account/privacy/"

    private fun yearOf(ts: Long): Int = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.currentSystemDefault()).year

    /** Reads a picked file: the zip of the export or one of its JSON files. */
    suspend fun read(name: String, bytes: ByteArray): ImportRead = withContext(Dispatchers.Default) {
        val parts = ArrayList<SpotifyPlays>()
        if (looksLikeZip(bytes) || name.lowercase().endsWith(".zip")) {
            // One file of the archive at a time: only its plays are kept, not its text
            val ok = forEachZipText(bytes, { SpotifyHistory.isHistoryFile(it) }) { _, text -> SpotifyHistory.parse(text)?.let { parts.add(it) } }
            if (!ok) return@withContext ImportRead.ZipUnsupported
        } else {
            SpotifyHistory.parse(bytes.decodeToString())?.let { parts.add(it) }
        }
        val plays = SpotifyHistory.combine(parts)
        if (plays.files == 0) ImportRead.NotSpotify else ImportRead.Ok(plays)
    }

    /**
     * True when the plays of [year] can go into the history now: the year is on the device and complete, or it
     * is before the account was created (the service has nothing to download there) and the history has
     * started to sync. Any other year would look downloaded with only its Spotify plays, and never be.
     */
    private fun ready(year: Int): Boolean {
        if (ScrobblesStore.isYearCached(year) && ScrobblesStore.isYearComplete(year)) return true
        val reg = ScrobblesRepository.knownRegistrationYear() ?: return false
        val lastTs = ScrobblesStore.lastCachedTimestamp()
        return year < reg && lastTs > 0L && yearOf(lastTs) >= reg
    }

    /** Unix seconds of January 1st of [year] and of the next year, in the time zone of the device. */
    private fun bounds(year: Int): Pair<Long, Long> {
        val tz = TimeZone.currentSystemDefault()
        return LocalDate(year, 1, 1).atStartOfDayIn(tz).epochSeconds to LocalDate(year + 1, 1, 1).atStartOfDayIn(tz).epochSeconds
    }

    /** Compares the export with the history, year by year. Saves nothing. */
    suspend fun plan(read: SpotifyPlays): ImportPlan {
        val cutoff = ScrobblesStore.lastCachedTimestamp()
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
            ImportedPlaysStore.add(chosen.flatMap { it.keep })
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
        val cutoff = ScrobblesStore.lastCachedTimestamp()
        val kept = ImportedPlaysStore.between(from, to).filter { it.ts <= cutoff }
        if (kept.isEmpty()) return 0
        val base = ScrobblesStore.getRecords(year).orEmpty()
        if (ServiceOrder.spotifyBeforeMain(AppContainer.instance.settings)) {
            // Spotify comes first: its copy of a play replaces the one already saved
            val rest = ServiceOrder.mainOnly(base, emptyList(), kept)
            val joined = withContext(Dispatchers.Default) { HistoryMerge.combine(kept.sortedBy { it.ts }, rest) }
            if (joined == base) return 0
            ScrobblesStore.setYear(year, joined, !ScrobblesStore.isYearCached(year) || ScrobblesStore.isYearComplete(year))
            return (joined.size - base.size).coerceAtLeast(0)
        }
        val extra = withContext(Dispatchers.Default) { HistoryMerge.fill(base, kept) }
        return if (extra.isEmpty()) 0 else ScrobblesStore.addNew(extra)
    }

    /**
     * Adds the kept plays of the years no download will bring (before the account was created), once the
     * history has synced. Called after each full download.
     */
    suspend fun settle() {
        val years = ImportedPlaysStore.byYear().keys.filter { !ScrobblesStore.isYearCached(it) }
        if (years.isEmpty()) return
        var added = 0
        ImportedPlaysStore.mergeLock.withLock {
            for (y in years) if (ready(y)) added += addKept(y)
        }
        if (added > 0) PrefetchService.clearTopLists()
    }

    /** Number of imported plays kept on this device. */
    suspend fun importedCount(): Int = ImportedPlaysStore.count()

    /** Takes every imported play out of the history and forgets them. */
    suspend fun removeAll() = ImportedPlaysStore.mergeLock.withLock {
        val kept = ImportedPlaysStore.byYear()
        for ((_, plays) in kept) {
            val keys = plays.mapTo(HashSet()) { "${it.ts}\u0001${it.track}\u0001${it.artist}" }
            // A play can sit in the year next to its file (time zone change): look in both
            val years = plays.map { yearOf(it.ts) }.distinct().sorted()
            for (y in years) {
                val records = ScrobblesStore.getRecords(y) ?: continue
                val left = records.filter { "${it.ts}\u0001${it.track}\u0001${it.artist}" !in keys }
                if (left.size != records.size) ScrobblesStore.setYear(y, left, ScrobblesStore.isYearComplete(y))
            }
        }
        ImportedPlaysStore.clear()
        PrefetchService.clearTopLists()
    }
}
