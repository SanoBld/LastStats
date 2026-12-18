package com.sanobld.laststats.data.repository

import com.sanobld.laststats.core.looksLikeZip
import com.sanobld.laststats.core.readZipTexts
import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.domain.HistoryMerge
import com.sanobld.laststats.domain.PrefetchService
import com.sanobld.laststats.domain.SpotifyHistory
import com.sanobld.laststats.domain.SpotifyPlays
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** What a Spotify export adds to one year of the history. */
class ImportYear(val year: Int, val inFile: Int, val missing: List<Scrobble>)

/** The result of reading an export, before anything is saved. */
class ImportPlan(
    val years: List<ImportYear>,
    val read: SpotifyPlays,
    /** Plays newer than the last sync: left out, the next sync (or a later import) brings them. */
    val tooRecent: Int,
) {
    val missing: Int get() = years.sumOf { it.missing.size }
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
 */
object SpotifyImport {
    /** Page of the Spotify account where the data export is asked for. */
    const val PRIVACY_URL = "https://www.spotify.com/account/privacy/"

    private fun yearOf(ts: Long): Int = Instant.fromEpochSeconds(ts).toLocalDateTime(TimeZone.currentSystemDefault()).year

    /** Reads a picked file: the zip of the export or one of its JSON files. */
    suspend fun read(name: String, bytes: ByteArray): ImportRead = withContext(Dispatchers.Default) {
        val texts: Collection<String> = if (looksLikeZip(bytes) || name.lowercase().endsWith(".zip")) {
            readZipTexts(bytes) { SpotifyHistory.isHistoryFile(it) }?.values ?: return@withContext ImportRead.ZipUnsupported
        } else {
            listOf(bytes.decodeToString())
        }
        val plays = SpotifyHistory.parseAll(texts)
        if (plays.files == 0) ImportRead.NotSpotify else ImportRead.Ok(plays)
    }

    /** Compares the export with the history, year by year. Saves nothing. */
    suspend fun plan(read: SpotifyPlays): ImportPlan {
        val cutoff = ScrobblesStore.lastCachedTimestamp()
        val eligible = read.plays.filter { it.ts <= cutoff }
        val years = ArrayList<ImportYear>()
        for ((year, plays) in eligible.groupBy { yearOf(it.ts) }.entries.sortedBy { it.key }) {
            val base = ScrobblesStore.getRecords(year).orEmpty()
            val missing = withContext(Dispatchers.Default) { HistoryMerge.fill(base, plays) }
            years.add(ImportYear(year, plays.size, missing))
        }
        return ImportPlan(years, read, read.plays.size - eligible.size)
    }

    /** Adds the missing plays of the [picked] years. Returns how many were added. */
    suspend fun apply(plan: ImportPlan, picked: Set<Int>): Int {
        val add = plan.years.filter { it.year in picked }.flatMap { it.missing }
        if (add.isEmpty()) return 0
        ImportedPlaysStore.add(add)
        val added = ScrobblesStore.addNew(add)
        // Saved top lists were counted without these plays
        PrefetchService.clearTopLists()
        return added
    }

    /** Number of imported plays kept on this device. */
    suspend fun importedCount(): Int = ImportedPlaysStore.count()

    /** Takes every imported play out of the history and forgets them. */
    suspend fun removeAll() {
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
