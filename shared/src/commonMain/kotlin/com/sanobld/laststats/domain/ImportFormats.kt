package com.sanobld.laststats.domain

import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.forEachZipEntry
import com.sanobld.laststats.core.looksLikeZip
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.textOrNull
import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/**
 * A platform whose history file can be imported. [id] is also its place in the order of the sources
 * (see [ServiceOrder]). [icon] is a logo of BrandIcon, "" for none.
 */
enum class ImportSource(val id: String, val label: String, val icon: String, val url: String) {
    Spotify("sp", "Spotify", "spotify", "https://www.spotify.com/account/privacy/"),
    Deezer("dz", "Deezer", "deezer", "https://www.deezer.com/account"),
    AppleMusic("am", "Apple Music", "applemusic", "https://privacy.apple.com"),
    YouTubeMusic("yt", "YouTube Music", "ytmusic", "https://takeout.google.com"),
    AmazonMusic("az", "Amazon Music", "amazonmusic", "https://www.amazon.com/hz/privacy-central/data-requests/preview.html"),
    Csv("csv", "CSV", "", "");

    companion object {
        fun of(id: String): ImportSource? = entries.firstOrNull { it.id == id }
    }
}

/**
 * Reads the listening history files of the music platforms:
 * - Spotify: the JSON files of the data export (see [SpotifyHistory]).
 * - Deezer: the .xlsx of "My personal data", sheet "10_listeningHistory".
 * - Apple Music: "Apple Music Play Activity.csv" and "Apple Music - Play History Daily Tracks.csv".
 * - YouTube Music: the watch history of Google Takeout, in JSON.
 * - Amazon Music: "Listening History.csv" with "Saved Music.csv" (the only one naming the artists).
 * - Any CSV with a title, an artist and a date column.
 * A zip of any of them can be given as it is, zips inside it included.
 */
object ImportFormats {
    private const val MIN_MS = SpotifyHistory.MIN_MS

    /** Reads a picked file. Null when nothing in it is a listening history. [tmpDir] is used to open zips. */
    fun read(name: String, bytes: ByteArray, tmpDir: String): SpotifyPlays? {
        val parts = ArrayList<SpotifyPlays>()
        val apple = AppleFiles()
        val amazon = AmazonFiles()
        fun one(path: String, data: ByteArray, depth: Int) {
            val file = path.substringAfterLast('/').lowercase()
            when {
                file.endsWith(".xlsx") -> parseXlsx(data, tmpDir)?.let { parts.add(it) }
                file.endsWith(".zip") || (depth == 0 && looksLikeZip(data)) -> if (depth < 3) {
                    // An .xlsx renamed or picked without its extension is a zip too
                    val sheet = if (depth == 0 && !file.endsWith(".zip")) parseXlsx(data, tmpDir) else null
                    if (sheet != null) {
                        parts.add(sheet)
                    } else {
                        forEachZipEntry(tmpDir, data, { wantedInZip(it) }) { p, b -> one(p, b, depth + 1) }
                    }
                }
                file.endsWith(".json") -> {
                    // Inside an archive only the history files of Spotify are read as such
                    val text = data.decodeToString()
                    val spotify = if (depth == 0 || SpotifyHistory.isHistoryFile(path)) SpotifyHistory.parse(text) else null
                    (spotify ?: parseYouTube(text))?.let { parts.add(it) }
                }
                file.endsWith(".csv") || file.endsWith(".txt") -> {
                    val rows = parseCsv(data.decodeToString())
                    if (rows.size > 1 && !apple.take(rows) && !amazon.take(file, rows)) parseGeneric(rows)?.let { parts.add(it) }
                }
            }
        }
        one(name, bytes, 0)
        apple.result()?.let { parts.add(it) }
        amazon.result()?.let { parts.add(it) }
        // One platform per file: the one with the most plays
        val best = parts.groupBy { it.source }.values.maxByOrNull { list -> list.sumOf { it.plays.size } } ?: return null
        return SpotifyHistory.combine(best).copy(source = best.first().source)
    }

    private fun wantedInZip(path: String): Boolean {
        val n = path.substringAfterLast('/').lowercase()
        if (n.startsWith(".") || path.startsWith("__MACOSX")) return false
        return n.endsWith(".zip") || n.endsWith(".json") || n.endsWith(".xlsx") || n.endsWith(".csv")
    }

    // ── CSV ──────────────────────────────────────────────────────────────────

    /** Rows of a CSV text: quoted fields, doubled quotes, "," ";" or tab. */
    internal fun parseCsv(text: String): List<List<String>> {
        val src = text.removePrefix("\uFEFF")
        val first = src.substringBefore('\n')
        val sep = listOf(',', ';', '\t').maxByOrNull { c -> first.count { it == c } } ?: ','
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val field = StringBuilder()
        var quoted = false
        var i = 0
        fun endRow() {
            row.add(field.toString())
            field.clear()
            if (row.any { it.isNotEmpty() }) rows.add(row)
            row = ArrayList()
        }
        while (i < src.length) {
            val c = src[i]
            if (quoted) {
                if (c != '"') {
                    field.append(c)
                } else if (i + 1 < src.length && src[i + 1] == '"') {
                    field.append('"')
                    i++
                } else {
                    quoted = false
                }
            } else if (c == '"' && field.isEmpty()) {
                quoted = true
            } else if (c == sep) {
                row.add(field.toString())
                field.clear()
            } else if (c == '\n') {
                endRow()
            } else if (c != '\r') {
                field.append(c)
            }
            i++
        }
        endRow()
        return rows
    }

    private class Table(val rows: List<List<String>>) {
        private val header = rows.first().map { it.trim().lowercase() }
        fun col(vararg names: String): Int = names.firstNotNullOfOrNull { n -> header.indexOf(n).takeIf { it >= 0 } } ?: -1
        val body: List<List<String>> get() = rows.subList(1, rows.size)
    }

    private fun List<String>.at(i: Int): String {
        val v = if (i < 0) "" else getOrNull(i)?.trim().orEmpty()
        // How Deezer and Amazon write "nothing"
        return if (v == "None" || v == "Not Available") "" else v
    }

    /** Unix seconds of the dates these files write. Without a time zone, the time is UTC. */
    internal fun parseDate(s: String): Long? {
        if (s.isBlank()) return null
        val t = s.trim()
        t.toLongOrNull()?.let { n ->
            return when {
                n > 100_000_000_000L -> n / 1000
                n > 100_000_000L && t.length >= 9 && t.length <= 10 -> n
                else -> null
            }
        }
        return try {
            Instant.parse(t.replace(' ', 'T')).epochSeconds
        } catch (_: Exception) {
            parseLocal(t)
        }
    }

    private val ISO = Regex("^(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})(?:[ T](\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?")
    private val DMY = Regex("^(\\d{1,2})[/.](\\d{1,2})[/.](\\d{4}),?(?: (\\d{1,2}):(\\d{2})(?::(\\d{2}))?)?")
    private val NAMED = Regex("^(\\d{1,2}) ([A-Za-z]{3})[a-z]* (\\d{4}),? (\\d{1,2}):(\\d{2})")
    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

    private fun parseLocal(t: String): Long? = try {
        fun at(y: String, mo: Int, d: String, h: String, mi: String, sec: String): Long =
            if (h.isEmpty()) {
                HistoryMerge.dayOnlyTime(LocalDateTime(y.toInt(), mo, d.toInt(), 0, 0, 0).toInstant(TimeZone.UTC).epochSeconds, 12, 0)
            } else {
                LocalDateTime(y.toInt(), mo, d.toInt(), h.toInt(), mi.toIntOrNull() ?: 0, sec.toIntOrNull() ?: 0)
                    .toInstant(TimeZone.UTC).epochSeconds
            }
        ISO.find(t)?.destructured?.let { (y, mo, d, h, mi, s) -> at(y, mo.toInt(), d, h, mi, s) }
            ?: DMY.find(t)?.destructured?.let { (d, mo, y, h, mi, s) -> at(y, mo.toInt(), d, h, mi, s) }
            ?: NAMED.find(t)?.destructured?.let { (d, mo, y, h, mi) -> at(y, MONTHS.indexOf(mo.lowercase()) + 1, d, h, mi, "") }
    } catch (_: Exception) {
        null
    }

    private fun result(source: ImportSource, plays: ArrayList<Scrobble>, short: Int, unnamed: Int): SpotifyPlays {
        plays.sortBy { it.ts }
        return SpotifyPlays(plays, short, 0, 1, source = source.id, noArtist = unnamed)
    }

    /** Rows with a title, an artist and a date, whatever wrote them. Deezer's sheet comes here too. */
    internal fun parseGeneric(rows: List<List<String>>, deezer: Boolean = false): SpotifyPlays? {
        val t = Table(rows)
        val title = t.col("song title", "track", "track name", "track_name", "title", "song", "song name", "titre", "titre de la chanson", "titre du morceau", "trackname")
        val artist = t.col("artist", "artist name", "artist_name", "artists", "artiste", "artistname", "nom de l'artiste")
        val date = t.col("uts", "date", "timestamp", "utc_time", "played at", "played_at", "listened_at", "time", "datetime", "date d'écoute", "endtime", "ts")
        if (title < 0 || artist < 0 || date < 0) return null
        val album = t.col("album title", "album", "album name", "album_name", "titre de l'album")
        // Seconds in Deezer's sheet; "ms" columns elsewhere
        val seconds = t.col("listening time", "temps d'écoute", "durée d'écoute", "seconds played")
        val millis = t.col("ms_played", "ms played", "msplayed", "play duration milliseconds")
        val out = ArrayList<Scrobble>(rows.size)
        // Plays of the same song on a day written without times: how many so far
        val sameDay = HashMap<Scrobble, Int>()
        var short = 0
        for (r in t.body) {
            val name = r.at(title)
            val by = r.at(artist)
            if (name.isEmpty() || by.isEmpty()) continue
            val sec = r.at(seconds).toDoubleOrNull()
            val ms = r.at(millis).toLongOrNull()
            // -1 means "not written down", not "not listened to"
            if ((sec != null && sec >= 0 && sec * 1000 < MIN_MS) || (ms != null && ms >= 0 && ms < MIN_MS)) {
                short++
                continue
            }
            var ts = parseDate(r.at(date)) ?: continue
            if (HistoryMerge.isDayOnly(ts) && ':' !in r.at(date)) {
                val play = Scrobble(ts, name, by, "")
                val n = sameDay[play] ?: 0
                sameDay[play] = n + 1
                ts = HistoryMerge.dayOnlyTime(ts - ts.mod(86_400L), 12, n)
            }
            out.add(Scrobble(ts, name, by, r.at(album)))
        }
        if (out.isEmpty() && short == 0) return null
        return result(if (deezer || (seconds >= 0 && t.col("isrc") >= 0)) ImportSource.Deezer else ImportSource.Csv, out, short, 0)
    }

    // ── Apple Music ──────────────────────────────────────────────────────────

    /**
     * Apple's two logs tell the same plays. "Play Activity" has one row per event with its time; recent ones
     * often lack the artist, which "Daily Tracks" writes ("Artist - Title", one row per day). The one that names
     * the most plays is kept.
     */
    private class AppleFiles {
        private var activity: SpotifyPlays? = null
        private var daily: SpotifyPlays? = null

        fun take(rows: List<List<String>>): Boolean {
            val t = Table(rows)
            val description = t.col("track description")
            val song = t.col("song name")
            val start = t.col("event start timestamp")
            val end = t.col("event end timestamp")
            val played = t.col("play duration milliseconds")
            if (description >= 0 && t.col("date played") >= 0) {
                val date = t.col("date played")
                val count = t.col("play count")
                val hours = t.col("hours")
                val out = ArrayList<Scrobble>()
                var short = 0
                for (r in t.body) {
                    val text = r.at(description)
                    val cut = text.indexOf(" - ")
                    val day = r.at(date)
                    if (cut < 0 || day.length < 8) continue
                    val n = r.at(count).toIntOrNull() ?: 1
                    val ms = r.at(played).toLongOrNull() ?: 0L
                    if (n <= 0 || ms < MIN_MS) {
                        short++
                        continue
                    }
                    val iso = if (day.all { it.isDigit() }) "${day.take(4)}-${day.substring(4, 6)}-${day.substring(6, 8)}" else day.take(10)
                    val hour = r.at(hours).substringBefore(',').trim().toIntOrNull()?.coerceIn(0, 23) ?: 12
                    val at = parseDate("$iso 00:00") ?: continue
                    // The plays of a day share one row: one time each so they all count
                    for (i in 0 until n.coerceAtMost(200)) {
                        out.add(Scrobble(HistoryMerge.dayOnlyTime(at, hour, i), text.substring(cut + 3).trim(), text.substring(0, cut).trim(), ""))
                    }
                }
                daily = result(ImportSource.AppleMusic, out, short, 0)
                return true
            }
            if (song < 0 || (start < 0 && end < 0) || played < 0) return false
            val artist = t.col("artist name")
            val container = t.col("container artist name")
            val album = t.col("album name", "container album name")
            val event = t.col("event type")
            val out = ArrayList<Scrobble>()
            var short = 0
            var unnamed = 0
            for (r in t.body) {
                val type = r.at(event)
                if (type.isNotEmpty() && type != "PLAY_END") continue
                val name = r.at(song)
                if (name.isEmpty()) continue
                val ms = r.at(played).toLongOrNull() ?: 0L
                if (ms < MIN_MS) {
                    short++
                    continue
                }
                val by = r.at(artist).ifEmpty { r.at(container) }
                if (by.isEmpty()) {
                    unnamed++
                    continue
                }
                val at = parseDate(r.at(start)) ?: parseDate(r.at(end))?.minus(ms / 1000) ?: continue
                out.add(Scrobble(at, name, by, r.at(album)))
            }
            activity = result(ImportSource.AppleMusic, out, short, unnamed)
            return true
        }

        fun result(): SpotifyPlays? {
            val a = activity
            val d = daily
            if (a == null || d == null) return a ?: d
            return if (a.plays.size >= d.plays.size * 4 / 5) a else d
        }
    }

    // ── Amazon Music ─────────────────────────────────────────────────────────

    /** Amazon's history names the artist by an id only: "Saved Music" says who it is. */
    private class AmazonFiles {
        private var history: Table? = null
        private val artistById = HashMap<String, String>()
        private val byTrackId = HashMap<String, Pair<String, String>>()

        fun take(file: String, rows: List<List<String>>): Boolean {
            val t = Table(rows)
            if (t.col("product name") >= 0 && t.col("listen duration in milliseconds") >= 0) {
                history = t
                return true
            }
            val artistId = t.col("artist asin")
            val artist = t.col("artist name")
            if (artistId >= 0 && artist >= 0) {
                val id = t.col("asin")
                val album = t.col("album name")
                for (r in t.body) {
                    val by = r.at(artist)
                    if (by.isEmpty()) continue
                    if (r.at(artistId).isNotEmpty()) artistById[r.at(artistId)] = by
                    if (r.at(id).isNotEmpty()) byTrackId[r.at(id)] = by to r.at(album)
                }
                return true
            }
            // The other files of the archive are not histories
            return file == "playlists.csv" || file == "playlist metadata.csv"
        }

        fun result(): SpotifyPlays? {
            val t = history ?: return null
            val id = t.col("asin")
            val artistId = t.col("artist asin")
            val title = t.col("product name")
            val date = t.col("date")
            val listened = t.col("listen duration in milliseconds")
            val out = ArrayList<Scrobble>()
            var short = 0
            var unnamed = 0
            for (r in t.body) {
                val name = r.at(title)
                if (name.isEmpty()) continue
                val ms = r.at(listened).toLongOrNull() ?: 0L
                if (ms < MIN_MS) {
                    short++
                    continue
                }
                val known = byTrackId[r.at(id)]
                val by = known?.first ?: artistById[r.at(artistId)]
                if (by == null) {
                    unnamed++
                    continue
                }
                val at = parseDate(r.at(date)) ?: continue
                out.add(Scrobble(at, name, by, known?.second.orEmpty()))
            }
            return result(ImportSource.AmazonMusic, out, short, unnamed)
        }
    }

    // ── YouTube Music ────────────────────────────────────────────────────────

    /** "Watched X" in the languages Takeout writes it in, and the French "X consulté". */
    private val WATCHED = listOf(
        "Watched ", "Listened to ", "Vous avez regardé ", "Vous avez écouté ", "A regardé ", "Regardé : ", "Has visto ", "Viste ",
        "Angesehen: ", "Hai guardato ", "Assistiu a ", "Assistiu ", "Bekeken: ", "Obejrzano: ", "Вы посмотрели ", "Просмотрено: ",
    )

    internal fun parseYouTube(text: String): SpotifyPlays? {
        if (!text.contains("\"titleUrl\"")) return null
        val items = parseJson(text.removePrefix("\uFEFF")).asArray() ?: return null
        val out = ArrayList<Scrobble>()
        var unnamed = 0
        for (el in items) {
            val o = el.asObject() ?: continue
            val url = o["titleUrl"].textOrNull() ?: continue
            if (o["header"].textOrNull() != "YouTube Music" && !url.startsWith("https://music.youtube.com/")) continue
            var title = o["title"].textOrNull() ?: continue
            title = WATCHED.firstOrNull { title.startsWith(it) }?.let { title.removePrefix(it) } ?: title.removeSuffix(" consulté(s)")
            val channel = o["subtitles"].asArray()?.firstOrNull().asObject()?.get("name").textOrNull().orEmpty()
            val artist = channel.removeSuffix(" - Topic").removeSuffix("VEVO").trim()
            // A video that was taken down only shows its address
            if (artist.isEmpty() || title.startsWith("https://")) {
                unnamed++
                continue
            }
            val at = parseDate(o["time"].textOrNull().orEmpty()) ?: continue
            out.add(Scrobble(at, title, artist, ""))
        }
        if (out.isEmpty()) return null
        return result(ImportSource.YouTubeMusic, out, 0, unnamed)
    }

    // ── Excel ────────────────────────────────────────────────────────────────

    private val ROW = Regex("<(?:x:)?row[ >].*?</(?:x:)?row>", RegexOption.DOT_MATCHES_ALL)
    private val CELL = Regex("<(?:x:)?c ([^>]*?)(?:/>|>(.*?)</(?:x:)?c>)", RegexOption.DOT_MATCHES_ALL)
    private val REF = Regex("r=\"([A-Z]+)")
    private val VALUE = Regex("<(?:x:)?v>(.*?)</(?:x:)?v>", RegexOption.DOT_MATCHES_ALL)
    private val TEXT = Regex("<(?:x:)?t(?: [^>]*)?>(.*?)</(?:x:)?t>", RegexOption.DOT_MATCHES_ALL)
    private val SHARED = Regex("<(?:x:)?si>(.*?)</(?:x:)?si>", RegexOption.DOT_MATCHES_ALL)

    private fun unescape(s: String): String = if ('&' !in s) s else s
        .replace(Regex("&#x([0-9A-Fa-f]+);")) { it.groupValues[1].toInt(16).toChar().toString() }
        .replace(Regex("&#(\\d+);")) { it.groupValues[1].toInt().toChar().toString() }
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")

    /** Excel date number (days since 1899-12-30) written as text. */
    private fun excelDate(v: String): String {
        val d = v.toDoubleOrNull() ?: return v
        if (d < 30_000 || d > 80_000) return v
        return Instant.fromEpochSeconds(((d - 25_569.0) * 86_400.0).toLong()).toString()
    }

    /** The first sheet of an .xlsx that reads as a listening history (Deezer's "10_listeningHistory"). */
    private fun parseXlsx(bytes: ByteArray, tmpDir: String): SpotifyPlays? {
        var shared = emptyList<String>()
        val sheets = ArrayList<String>()
        var workbook = ""
        forEachZipEntry(tmpDir, bytes, { it.startsWith("xl/") && it.endsWith(".xml") }) { path, data ->
            when {
                path == "xl/sharedStrings.xml" -> shared = SHARED.findAll(data.decodeToString())
                    .map { si -> TEXT.findAll(si.groupValues[1]).joinToString("") { unescape(it.groupValues[1]) } }.toList()
                path.startsWith("xl/worksheets/") -> sheets.add(data.decodeToString())
                path == "xl/workbook.xml" -> workbook = data.decodeToString()
            }
        }
        for (xml in sheets) {
            val rows = ArrayList<List<String>>()
            for (row in ROW.findAll(xml)) {
                val cells = ArrayList<String>()
                for (cell in CELL.findAll(row.value)) {
                    val attrs = cell.groupValues[1]
                    val inner = cell.groupValues[2]
                    var column = 0
                    for (ch in REF.find(attrs)?.groupValues?.get(1).orEmpty()) column = column * 26 + (ch - 'A' + 1)
                    while (cells.size < column - 1) cells.add("")
                    val v = VALUE.find(inner)?.groupValues?.get(1)
                    cells.add(
                        when {
                            attrs.contains("t=\"s\"") -> shared.getOrNull(v?.toIntOrNull() ?: -1).orEmpty()
                            attrs.contains("t=\"inlineStr\"") -> TEXT.findAll(inner).joinToString("") { unescape(it.groupValues[1]) }
                            else -> unescape(v.orEmpty())
                        },
                    )
                }
                rows.add(cells)
            }
            if (rows.size < 2) continue
            val header = rows.first().map { it.trim().lowercase() }
            val date = header.indexOfFirst { it == "date" || it == "date d'écoute" }
            if (date < 0) continue
            val dated = listOf(rows.first()) + rows.drop(1).map { r -> r.mapIndexed { i, v -> if (i == date) excelDate(v) else v } }
            parseGeneric(dated, deezer = workbook.contains("listeningHistory"))?.let { return it }
        }
        return null
    }
}
