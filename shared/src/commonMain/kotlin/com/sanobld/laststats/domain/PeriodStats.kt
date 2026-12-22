package com.sanobld.laststats.domain

import com.sanobld.laststats.core.LocalClock
import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/** The calendar period the statistics of the history cover. */
enum class StatScope { Day, Week, Month, Year }

/** A run of plays without a long silence. [start] and [end] are in Unix seconds, [end] after the last track. */
data class ListeningSession(val start: Long, val end: Long, val plays: Int) {
    val minutes: Int get() = ((end - start) / 60).toInt()
}

/** The same date in an earlier year. */
data class SameDay(val date: LocalDate, val plays: Int, val topTrack: TallyRow?)

/** Everything the statistics tab of the history shows for one period. */
data class PeriodStats(
    val scope: StatScope,
    val from: LocalDate,
    /** Last day of the period, included. */
    val to: LocalDate,
    val plays: Int,
    /** Plays of the period before, cut at the same point while this one is still running. */
    val before: Int,
    /** Usual plays of this day of the week (the eight weeks before), only for a finished day. */
    val usual: Int? = null,
    val artists: Int = 0,
    val albums: Int = 0,
    val tracks: Int = 0,
    val firstTs: Long = 0,
    val lastTs: Long = 0,
    val session: ListeningSession? = null,
    /** The track played the most times in a row, when it was at least twice. */
    val loop: TallyRow? = null,
    val hours: Map<Int, Int> = emptyMap(),
    /** Plays of each day of the period, days without a play included. */
    val days: List<Pair<LocalDate, Int>> = emptyList(),
    /** Days of the period so far. */
    val elapsedDays: Int = 1,
    /** Artists never played before the period, null when there is nothing before to tell. */
    val newArtists: List<TallyRow>? = null,
    /** Tracks never played before the period (keys of [PeriodStatsEngine.trackKey]), null as above. */
    val newTracks: Int? = null,
    val topArtists: List<TallyRow> = emptyList(),
    val topAlbums: List<TallyRow> = emptyList(),
    val topTracks: List<TallyRow> = emptyList(),
    val sameDays: List<SameDay> = emptyList(),
) {
    val activeDays: Int get() = days.count { it.second > 0 }
    val bestDay: Pair<LocalDate, Int>? get() = days.maxByOrNull { it.second }?.takeIf { it.second > 0 }
    val peakHour: Int? get() = hours.maxByOrNull { it.value }?.takeIf { it.value > 0 }?.key
}

/** Pure number crunching of the statistics tab of the history. */
object PeriodStatsEngine {
    /** A silence longer than this ends a listening session. */
    private const val SESSION_GAP = 30L * 60

    /** The services do not say how long a play lasted: the same average as the Wrapped. */
    const val AVG_TRACK_SECONDS = 210L

    private const val USUAL_WEEKS = 8
    private const val TOP = 10

    /** First and last day of the period around [date]. Weeks begin on Monday. */
    fun range(scope: StatScope, date: LocalDate): Pair<LocalDate, LocalDate> = when (scope) {
        StatScope.Day -> date to date
        StatScope.Week -> date.minus(date.dayOfWeek.ordinal, DateTimeUnit.DAY).let { it to it.plus(6, DateTimeUnit.DAY) }
        StatScope.Month -> LocalDate(date.year, date.monthNumber, 1).let { it to it.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY) }
        StatScope.Year -> LocalDate(date.year, 1, 1) to LocalDate(date.year, 12, 31)
    }

    /** [date] moved by [n] periods, never after [today]. */
    fun shift(scope: StatScope, date: LocalDate, n: Int, today: LocalDate): LocalDate {
        val unit = when (scope) {
            StatScope.Day -> DateTimeUnit.DAY
            StatScope.Week -> DateTimeUnit.WEEK
            StatScope.Month -> DateTimeUnit.MONTH
            StatScope.Year -> DateTimeUnit.YEAR
        }
        return minOf(date.plus(n, unit), today)
    }

    /** Identity of a track, whatever the case it was written in. */
    fun trackKey(track: String, artist: String): String = track.trim().lowercase() + "\u0001" + artist.trim().lowercase()

    /** The keys of the tracks of [rows] that [earlier] never holds. */
    fun firstPlays(rows: List<Scrobble>, earlier: List<Scrobble>): Set<String> {
        val left = rows.mapTo(HashSet()) { trackKey(it.track, it.artist) }
        // Most plays of a long history are other titles: a cheap check first, the full key only when it can match
        val titles = rows.mapTo(HashSet()) { it.track.trim().lowercase() }
        val seenTitles = HashMap<String, Boolean>()
        for (r in earlier) {
            if (left.isEmpty()) break
            if (seenTitles.getOrPut(r.track) { r.track.trim().lowercase() in titles }) left.remove(trackKey(r.track, r.artist))
        }
        return left
    }

    /** The longest run of plays of [rows] (oldest first), null when no session has at least two plays. */
    fun longestSession(rows: List<Scrobble>): ListeningSession? {
        var best: ListeningSession? = null
        var start = 0
        for (i in 1..rows.size) {
            if (i < rows.size && rows[i].ts - rows[i - 1].ts <= SESSION_GAP) continue
            val s = ListeningSession(rows[start].ts, rows[i - 1].ts + AVG_TRACK_SECONDS, i - start)
            if (s.plays > 1 && (best == null || s.end - s.start > best.end - best.start)) best = s
            start = i
        }
        return best
    }

    /** The track played the most times in a row, from two. */
    fun longestLoop(rows: List<Scrobble>): TallyRow? {
        var best: TallyRow? = null
        var start = 0
        for (i in 1..rows.size) {
            if (i < rows.size && trackKey(rows[i].track, rows[i].artist) == trackKey(rows[start].track, rows[start].artist)) continue
            val n = i - start
            if (n > 1 && n > (best?.plays ?: 0)) best = TallyRow(rows[start].track, rows[start].artist, n)
            start = i
        }
        return best
    }

    /**
     * Statistics of the period around [date].
     *
     * [all] is the history on the device, oldest first, up to the end of the period at least. [current] replaces
     * its plays inside the period when given (the day just read from the service is fresher than the history).
     * [now] is in Unix seconds.
     */
    fun compute(
        scope: StatScope,
        date: LocalDate,
        all: List<Scrobble>,
        now: Long,
        known: Set<String> = emptySet(),
        tz: TimeZone = TimeZone.currentSystemDefault(),
        current: List<Scrobble>? = null,
    ): PeriodStats {
        val (from, to) = range(scope, date)
        val start = from.atStartOfDayIn(tz).epochSeconds
        val end = to.plus(1, DateTimeUnit.DAY).atStartOfDayIn(tz).epochSeconds
        val rows = current?.sortedBy { it.ts } ?: all.between(start, end)
        val earlier = all.subList(0, all.lowerBound(start))

        val prevFrom = range(scope, from.minus(1, DateTimeUnit.DAY)).first
        val prevStart = prevFrom.atStartOfDayIn(tz).epochSeconds
        // While the period runs, the one before stops at the same point: a Tuesday noon against a whole Monday says nothing
        val running = now in start until end
        val prevEnd = if (running) minOf(prevStart + (now - start), start) else start
        val before = earlier.countBetween(prevStart, prevEnd)

        val clock = LocalClock(tz)
        val perDay = HashMap<LocalDate, Int>()
        for (r in rows) clock.date(r.ts).let { perDay[it] = (perDay[it] ?: 0) + 1 }
        val lastDay = if (running) clock.date(now) else to
        val days = (0..from.daysUntil(to)).map { from.plus(it, DateTimeUnit.DAY).let { d -> d to (perDay[d] ?: 0) } }

        val artists = ChartsEngine.localTop(rows, ItemType.Artists, known, Int.MAX_VALUE)
        val albums = ChartsEngine.localTop(rows, ItemType.Albums, known, Int.MAX_VALUE)
        val tracks = ChartsEngine.localTop(rows, ItemType.Tracks, known, Int.MAX_VALUE)

        return PeriodStats(
            scope = scope, from = from, to = to, plays = rows.size, before = before,
            usual = if (scope == StatScope.Day && !running) usualDay(earlier, date, tz) else null,
            artists = artists.size, albums = albums.size, tracks = tracks.size,
            firstTs = rows.firstOrNull()?.ts ?: 0L, lastTs = rows.lastOrNull()?.ts ?: 0L,
            session = longestSession(rows), loop = longestLoop(rows),
            hours = ChartsEngine.hourly(rows, tz), days = days, elapsedDays = from.daysUntil(lastDay) + 1,
            newArtists = if (earlier.isEmpty()) null else newArtists(artists, earlier, known),
            newTracks = if (earlier.isEmpty()) null else firstPlays(rows, earlier).size,
            topArtists = artists.take(TOP), topAlbums = albums.take(TOP), topTracks = tracks.take(TOP),
            sameDays = if (scope == StatScope.Day) sameDays(earlier, date, known, tz) else emptyList(),
        )
    }

    private fun newArtists(artists: List<TallyRow>, earlier: List<Scrobble>, known: Set<String>): List<TallyRow> {
        val left = artists.associateByTo(LinkedHashMap()) { LibraryMerge.groupKey(it.name) }
        // The same few thousand names come back all along the history: each is split and folded once
        val seen = HashSet<String>()
        for (r in earlier) {
            if (left.isEmpty()) break
            if (r.artist.isEmpty() || !seen.add(r.artist)) continue
            val parts = if (LibraryMerge.splitOn) LibraryMerge.artistParts(r.artist, known, ambiguous = true) else listOf(r.artist)
            for (p in parts) left.remove(LibraryMerge.groupKey(p))
        }
        return left.values.toList()
    }

    /** Average plays of the same weekday over the weeks before, null with less than half of them in the history. */
    private fun usualDay(earlier: List<Scrobble>, date: LocalDate, tz: TimeZone): Int? {
        val first = earlier.firstOrNull()?.ts ?: return null
        var sum = 0
        var n = 0
        for (w in 1..USUAL_WEEKS) {
            val (a, b) = HistoryEngine.dayBounds(date.minus(w, DateTimeUnit.WEEK), tz)
            if (b <= first) break
            sum += earlier.countBetween(a, b)
            n++
        }
        return if (n < USUAL_WEEKS / 2) null else (sum + n / 2) / n
    }

    /** The same date in the years before, latest first, years without a play left out. */
    private fun sameDays(earlier: List<Scrobble>, date: LocalDate, known: Set<String>, tz: TimeZone): List<SameDay> {
        val first = earlier.firstOrNull()?.ts ?: return emptyList()
        val firstYear = LocalClock(tz).date(first).year
        return (date.year - 1 downTo firstYear).mapNotNull { y ->
            // 29 February only exists in leap years
            val d = try {
                LocalDate(y, date.monthNumber, date.dayOfMonth)
            } catch (_: IllegalArgumentException) {
                return@mapNotNull null
            }
            val (a, b) = HistoryEngine.dayBounds(d, tz)
            val rows = earlier.between(a, b)
            if (rows.isEmpty()) null else SameDay(d, rows.size, ChartsEngine.localTop(rows, ItemType.Tracks, known, 1).firstOrNull())
        }
    }

    /** First index whose time is at least [ts], in a list sorted by time. */
    private fun List<Scrobble>.lowerBound(ts: Long): Int {
        var lo = 0
        var hi = size
        while (lo < hi) {
            val mid = (lo + hi) ushr 1
            if (this[mid].ts < ts) lo = mid + 1 else hi = mid
        }
        return lo
    }

    private fun List<Scrobble>.countBetween(from: Long, to: Long): Int = (lowerBound(to) - lowerBound(from)).coerceAtLeast(0)

    private fun List<Scrobble>.between(from: Long, to: Long): List<Scrobble> {
        val a = lowerBound(from)
        return subList(a, lowerBound(to).coerceAtLeast(a))
    }
}
