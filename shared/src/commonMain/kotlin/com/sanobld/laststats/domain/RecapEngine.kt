package com.sanobld.laststats.domain

import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.L
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.model.FriendLibrary
import com.sanobld.laststats.data.model.LibraryItem
import com.sanobld.laststats.data.model.YearFriendLink
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.RankedEntry
import com.sanobld.laststats.data.model.RecapData
import com.sanobld.laststats.data.model.RecapKind
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.model.YearFriendTotal
import com.sanobld.laststats.data.model.YearFriends
import com.sanobld.laststats.data.model.YearCardInfo
import com.sanobld.laststats.data.model.YearRecapData
import com.sanobld.laststats.data.model.yearCardKey
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.repository.LibraryRepository
import com.sanobld.laststats.data.repository.ScrobblesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import kotlin.random.Random

/** Calendar range of a story recap and the range just before it, all in unix seconds. */
data class RecapWindow(
    val startSec: Long,
    /** One minute after now, so a scrobble made right now is included. */
    val endSec: Long,
    val prevStartSec: Long,
    val prevEndSec: Long,
    val startMs: Long,
    val nowMs: Long,
    val startDate: LocalDate,
)

/** Pure rules of the day, week and month recaps and of the year recap. */
object RecapEngine {
    const val TOP_N = 10
    const val DAY_BUCKETS = 8
    private const val MINUTE_MS = 60_000L

    /** How long a saved recap is trusted, in milliseconds. The day recap is never saved. */
    fun cacheTtlMs(kind: RecapKind): Long? = when (kind) {
        RecapKind.Day -> null
        RecapKind.Week -> 20 * MINUTE_MS
        RecapKind.Month -> 120 * MINUTE_MS
    }

    private fun spanDays(kind: RecapKind): Int = when (kind) {
        RecapKind.Day -> 1
        RecapKind.Week -> 7
        RecapKind.Month -> 30
    }

    fun window(kind: RecapKind, nowMs: Long, tz: TimeZone): RecapWindow {
        val today = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(tz).date
        val span = spanDays(kind)
        val startDate = today.minus(span - 1, DateTimeUnit.DAY)
        val prevDate = startDate.minus(span, DateTimeUnit.DAY)
        val start = startDate.atStartOfDayIn(tz)
        val prev = prevDate.atStartOfDayIn(tz)
        return RecapWindow(
            startSec = start.epochSeconds,
            endSec = nowMs / 1000 + 60,
            prevStartSec = prev.epochSeconds,
            prevEndSec = start.epochSeconds,
            startMs = start.toEpochMilliseconds(),
            nowMs = nowMs,
            startDate = startDate,
        )
    }

    /** Start (unix seconds) of each bar bucket: 7 days for the week, 5 blocks of 6 days for the month. */
    fun bucketStartsSec(kind: RecapKind, win: RecapWindow, tz: TimeZone): List<Long> {
        val (n, step) = when (kind) {
            RecapKind.Week -> 7 to 1
            RecapKind.Month -> 5 to 6
            RecapKind.Day -> return emptyList()
        }
        return (0 until n).map { win.startDate.plus(it * step, DateTimeUnit.DAY).atStartOfDayIn(tz).epochSeconds }
    }

    /** Labels under the bars. [weekdaysNarrow] starts on Monday. */
    fun barLabels(kind: RecapKind, win: RecapWindow, weekdaysNarrow: List<String>, weekAbbrev: String): List<String> =
        when (kind) {
            RecapKind.Day -> List(DAY_BUCKETS) { "${it * 3}h" }
            RecapKind.Week -> (0 until 7).map {
                val d = win.startDate.plus(it, DateTimeUnit.DAY)
                weekdaysNarrow.getOrElse(d.dayOfWeek.ordinal) { "" }
            }
            RecapKind.Month -> (1..5).map { "$weekAbbrev$it" }
        }

    /** Bars between 0 and 1 relative to the biggest count. */
    fun barsOf(counts: List<Int>): List<Double> {
        val max = counts.maxOrNull() ?: 0
        return counts.map { if (max == 0) 0.0 else it.toDouble() / max }
    }

    /** Condenses 24 hour counts into 8 blocks of 3 hours. */
    fun dayBuckets(hours: IntArray): List<Int> {
        val b = IntArray(DAY_BUCKETS)
        for (h in 0 until 24) b[h / 3] += hours[h]
        return b.toList()
    }

    /**
     * Day recap from the scrobbles of the day (Last.fm has no 1 day period, so everything is ranked here).
     * [tracks] are recent tracks, newest first. There is no album ranking for one day.
     */
    fun dayRecap(
        tracks: List<Track>,
        total: Int,
        prevTotal: Int,
        win: RecapWindow,
        tz: TimeZone,
        known: Set<String>,
    ): RecapData {
        val artistCount = LinkedHashMap<String, Int>()
        val trackCount = LinkedHashMap<String, Int>()
        val trackItem = HashMap<String, Track>()
        val hours = IntArray(24)
        for (t in tracks) {
            if (t.artist.isEmpty()) continue
            val credited = if (LibraryMerge.splitOn) LibraryMerge.artistParts(t.artist, known, ambiguous = true) else listOf(t.artist)
            for (p in credited) artistCount[p] = (artistCount[p] ?: 0) + 1
            val key = if (LibraryMerge.mergeOn) LibraryMerge.trackKey(t.name, t.artist, known) else "${t.artist} — ${t.name}"
            trackCount[key] = (trackCount[key] ?: 0) + 1
            trackItem[key] = t
            if (t.playedAt > 0L) {
                hours[Instant.fromEpochSeconds(t.playedAt).toLocalDateTime(tz).hour]++
            }
        }
        val topArtists = artistCount.entries.sortedByDescending { it.value }.take(TOP_N)
            .map { RankedEntry(name = it.key, count = it.value) }
        val topTracks = trackCount.entries.sortedByDescending { it.value }.take(TOP_N).map {
            val src = trackItem.getValue(it.key)
            RankedEntry(name = src.name, artist = src.artist, count = it.value, image = src.image.best)
        }
        return RecapData(
            count = total,
            prevCount = prevTotal,
            uniqueArtists = artistCount.size,
            uniqueTracks = trackCount.size,
            topArtists = topArtists,
            topTracks = topTracks,
            topAlbums = emptyList(),
            bars = barsOf(dayBuckets(hours)),
            barLabels = barLabels(RecapKind.Day, win, emptyList(), ""),
            periodStart = win.startMs,
            periodEnd = win.nowMs,
        )
    }

    /**
     * Day, week or month recap built from the scrobbles saved on the device.
     * [records] are the scrobbles of the window, oldest first. No network call.
     */
    fun localRecap(
        kind: RecapKind,
        records: List<Scrobble>,
        prevTotal: Int,
        win: RecapWindow,
        tz: TimeZone,
        known: Set<String>,
        weekdaysNarrow: List<String>,
        weekAbbrev: String,
    ): RecapData {
        val artistCount = HashMap<String, Int>()
        val trackCount = HashMap<String, Int>()
        val trackRep = HashMap<String, Scrobble>()
        val albumCount = HashMap<String, Int>()
        val albumRep = HashMap<String, Scrobble>()
        val partsMemo = HashMap<String, List<String>>()
        val hours = IntArray(24)
        val starts = bucketStartsSec(kind, win, tz)
        val buckets = IntArray(starts.size)
        for (r in records) {
            if (kind == RecapKind.Day) {
                hours[Instant.fromEpochSeconds(r.ts).toLocalDateTime(tz).hour]++
            } else {
                var b = starts.size - 1
                while (b > 0 && r.ts < starts[b]) b--
                if (b >= 0) buckets[b]++
            }
            if (r.artist.isEmpty()) continue
            val parts = if (LibraryMerge.splitOn) {
                partsMemo.getOrPut(r.artist) { LibraryMerge.artistParts(r.artist, known, ambiguous = true) }
            } else {
                listOf(r.artist)
            }
            for (a in parts) artistCount[a] = (artistCount[a] ?: 0) + 1
            if (r.track.isNotEmpty()) {
                val tKey = if (LibraryMerge.mergeOn) LibraryMerge.trackKey(r.track, r.artist, known) else "${r.artist} — ${r.track}"
                trackCount[tKey] = (trackCount[tKey] ?: 0) + 1
                trackRep.getOrPut(tKey) { r }
            }
            if (r.album.isNotEmpty()) {
                val aKey = if (LibraryMerge.mergeOn) LibraryMerge.albumKey(r.album, r.artist, known) else "${r.artist} — ${r.album}"
                albumCount[aKey] = (albumCount[aKey] ?: 0) + 1
                albumRep.getOrPut(aKey) { r }
            }
        }
        val topArtists = artistCount.entries.sortedByDescending { it.value }.take(TOP_N)
            .map { RankedEntry(name = it.key, count = it.value) }
        val topTracks = trackCount.entries.sortedByDescending { it.value }.take(TOP_N)
            .map { val r = trackRep.getValue(it.key); RankedEntry(name = r.track, artist = r.artist, count = it.value) }
        val topAlbums = if (kind == RecapKind.Day) emptyList() else albumCount.entries.sortedByDescending { it.value }.take(TOP_N)
            .map { val r = albumRep.getValue(it.key); RankedEntry(name = r.album, artist = r.artist, count = it.value) }
        return RecapData(
            count = records.size,
            prevCount = prevTotal,
            uniqueArtists = artistCount.size,
            uniqueTracks = trackCount.size,
            topArtists = topArtists,
            topTracks = topTracks,
            topAlbums = topAlbums,
            bars = if (kind == RecapKind.Day) barsOf(dayBuckets(hours)) else barsOf(buckets.toList()),
            barLabels = barLabels(kind, win, weekdaysNarrow, weekAbbrev),
            periodStart = win.startMs,
            periodEnd = win.nowMs,
        )
    }

    // ── Year recap ───────────────────────────────────────────────────────────

    private fun pad(n: Int) = n.toString().padStart(2, '0')

    private fun dayKey(d: LocalDateTime) = "${d.year}-${pad(d.monthNumber)}-${pad(d.dayOfMonth)}"

    private fun bucketOf(h: Int): String = if (h < 5 || h >= 22) "night" else if (h < 12) "morning" else if (h < 18) "day" else "evening"

    private fun entry(r: Scrobble, count: Int) = RankedEntry(name = r.track, artist = r.artist, count = count)

    /**
     * Everything of the year recap for [year].
     * [registrationYear] and [prior] (the scrobbles of each earlier year, or null when one is not on the device)
     * decide whether the new artists of the year can be counted.
     */
    fun computeYear(
        records: List<Scrobble>,
        year: Int,
        registrationYear: Int,
        known: Set<String>,
        prior: List<List<Scrobble>>?,
        nowMs: Long,
        tz: TimeZone,
    ): YearRecapData {
        if (records.isEmpty()) return YearRecapData()
        val n = records.size
        val monthly = IntArray(12)
        val hourly = IntArray(24)
        val weekday = IntArray(7)
        val artistCount = LinkedHashMap<String, Int>()
        // plays per artist key and the spellings met for it (see displayOfKey below)
        val artistByKey = LinkedHashMap<String, Int>()
        val artistSpell = HashMap<String, LinkedHashMap<String, Int>>()
        val keyMemo = HashMap<String, String>()
        val artistKeyOf: (String) -> String = { a -> if (LibraryMerge.mergeOn) keyMemo.getOrPut(a) { LibraryMerge.groupKey(a) } else a }
        val trackCount = LinkedHashMap<String, Int>()
        val trackRep = HashMap<String, Scrobble>()
        val albumCount = LinkedHashMap<String, Int>()
        val albumRep = HashMap<String, Scrobble>()

        val dts = ArrayList<LocalDateTime>(n)
        val dayStrs = ArrayList<String>()
        val dayCounts = ArrayList<Int>()
        val dayIdMemo = HashMap<Int, Int>()
        val dayIdOf = IntArray(n)
        val pairIds = HashMap<String, Int>()
        val pairId = IntArray(n) { -1 }
        val partsMemo = HashMap<String, List<String>>()
        val tKeyMemo = HashMap<String, String>()

        for (i in 0 until n) {
            val r = records[i]
            val dt = Instant.fromEpochSeconds(r.ts).toLocalDateTime(tz)
            dts.add(dt)
            monthly[dt.monthNumber - 1]++
            hourly[dt.hour]++
            weekday[dt.dayOfWeek.ordinal]++
            val code = dt.year * 512 + dt.monthNumber * 32 + dt.dayOfMonth
            val di = dayIdMemo.getOrPut(code) {
                dayStrs.add(dayKey(dt))
                dayCounts.add(0)
                dayStrs.size - 1
            }
            dayIdOf[i] = di
            dayCounts[di] = dayCounts[di] + 1

            if (r.artist.isEmpty()) continue
            if (r.track.isNotEmpty()) {
                pairId[i] = pairIds.getOrPut("${r.artist} — ${r.track}") { pairIds.size }
            }
            val parts = if (LibraryMerge.splitOn) {
                partsMemo.getOrPut(r.artist) { LibraryMerge.artistParts(r.artist, known, ambiguous = true) }
            } else {
                listOf(r.artist)
            }
            for (a in parts) {
                if (a.isEmpty()) continue
                val k = artistKeyOf(a)
                artistByKey[k] = (artistByKey[k] ?: 0) + 1
                val sp = artistSpell.getOrPut(k) { LinkedHashMap() }
                sp[a] = (sp[a] ?: 0) + 1
            }
            val tKey = if (LibraryMerge.mergeOn) {
                tKeyMemo.getOrPut(r.artist + "\u0001" + r.track) { LibraryMerge.trackKey(r.track, r.artist, known) }
            } else {
                "${r.artist} — ${r.track}"
            }
            trackCount[tKey] = (trackCount[tKey] ?: 0) + 1
            if (!trackRep.containsKey(tKey)) trackRep[tKey] = r
            if (r.album.isNotEmpty()) {
                val aKey = "${r.artist} — ${r.album}"
                albumCount[aKey] = (albumCount[aKey] ?: 0) + 1
                if (!albumRep.containsKey(aKey)) albumRep[aKey] = r
            }
        }
        // One artist, one line: "GIMS", "Gims" and "Maître Gims" are counted together, under the spelling
        // used most, as on the rankings page (LocalTally). Without it the plays of an artist written
        // several ways were split, and they could fall out of the top of the year.
        val displayOfKey = HashMap<String, String>()
        for ((k, sp) in artistSpell) {
            val name = sp.entries.maxByOrNull { it.value }!!.key
            displayOfKey[k] = name
            artistCount[name] = (artistCount[name] ?: 0) + (artistByKey[k] ?: 0)
        }
        val canonName: (String) -> String = { a -> displayOfKey[artistKeyOf(a)] ?: a }
        // The artist of each month
        val byMonth = List(12) { LinkedHashMap<String, Int>() }
        for (i in 0 until n) {
            val a0 = records[i].artist
            if (a0.isEmpty()) continue
            val counts = byMonth[dts[i].monthNumber - 1]
            for (a in partsMemo[a0] ?: listOf(a0)) {
                if (a.isEmpty()) continue
                val name = canonName(a)
                counts[name] = (counts[name] ?: 0) + 1
            }
        }
        val monthArtists = byMonth.map { m -> m.entries.maxByOrNull { it.value }?.let { RankedEntry(name = it.key, count = it.value) } }

        val calendar = LinkedHashMap<String, Int>()
        for (k in dayStrs.indices) calendar[dayStrs[k]] = dayCounts[k]

        val artistsSorted = artistCount.entries.sortedByDescending { it.value }
        val tracksSorted = trackCount.entries.sortedByDescending { it.value }
        val albumsSorted = albumCount.entries.sortedByDescending { it.value }
        val artists = artistsSorted.take(5).map { RankedEntry(name = it.key, count = it.value) }
        val artistsWide = artistsSorted.take(20).map { RankedEntry(name = it.key, count = it.value) }
        val tracks = tracksSorted.take(5).map { val r = trackRep.getValue(it.key); entry(r, it.value) }
        val tracksAll = tracksSorted.take(300).map { val r = trackRep.getValue(it.key); entry(r, it.value) }
        val albums = albumsSorted.take(5).map {
            val r = albumRep.getValue(it.key)
            RankedEntry(name = r.album, artist = r.artist, count = it.value)
        }

        // Collectible cards: first listen of each top 5 item, plus its favourite track
        // (artists, albums) or its favourite month (tracks).
        val cardInfo = HashMap<String, YearCardInfo>()
        run {
            val topA = artistsSorted.take(5).map { it.key }.toSet()
            val topT = tracksSorted.take(5).map { it.key }.toSet()
            val topAl = albumsSorted.take(5).map { it.key }.toSet()
            val firstA = HashMap<String, String>()
            val firstT = HashMap<String, String>()
            val firstAl = HashMap<String, String>()
            val favA = HashMap<String, HashMap<String, Int>>()
            val favAl = HashMap<String, HashMap<String, Int>>()
            val monthT = HashMap<String, IntArray>()
            for (i in 0 until n) {
                val r = records[i]
                if (r.artist.isEmpty()) continue
                val day = dayStrs[dayIdOf[i]]
                val parts = partsMemo[r.artist] ?: listOf(r.artist)
                for (a0 in parts) {
                    val a = canonName(a0)
                    if (a !in topA) continue
                    firstA.getOrPut(a) { day }
                    if (r.track.isNotEmpty()) favA.getOrPut(a) { HashMap() }.let { it[r.track] = (it[r.track] ?: 0) + 1 }
                }
                val tKey = if (LibraryMerge.mergeOn) tKeyMemo[r.artist + "\u0001" + r.track] ?: "" else "${r.artist} — ${r.track}"
                if (tKey in topT) {
                    firstT.getOrPut(tKey) { day }
                    monthT.getOrPut(tKey) { IntArray(12) }[dts[i].monthNumber - 1]++
                }
                if (r.album.isNotEmpty()) {
                    val aKey = "${r.artist} — ${r.album}"
                    if (aKey in topAl) {
                        firstAl.getOrPut(aKey) { day }
                        if (r.track.isNotEmpty()) favAl.getOrPut(aKey) { HashMap() }.let { it[r.track] = (it[r.track] ?: 0) + 1 }
                    }
                }
            }
            for (a in topA) {
                cardInfo[yearCardKey("artists", "", a)] =
                    YearCardInfo(firstA[a].orEmpty(), favA[a]?.maxByOrNull { it.value }?.key.orEmpty())
            }
            for (k in topT) {
                val r = trackRep.getValue(k)
                val m = monthT[k]
                val best = m?.indices?.maxByOrNull { m[it] } ?: -1
                cardInfo[yearCardKey("tracks", r.artist, r.track)] = YearCardInfo(firstT[k].orEmpty(), if (best >= 0) "$best" else "")
            }
            for (k in topAl) {
                val r = albumRep.getValue(k)
                cardInfo[yearCardKey("albums", r.artist, r.album)] =
                    YearCardInfo(firstAl[k].orEmpty(), favAl[k]?.maxByOrNull { it.value }?.key.orEmpty())
            }
        }

        // Active days, busiest day and longest streak of consecutive calendar days.
        val days = calendar.keys.sorted()
        var streak = 0
        var best = 0
        var prev: LocalDate? = null
        var busiestDay: String? = null
        var busiestCount = 0
        for (k in days) {
            val day = ChartsEngine.parseDay(k) ?: continue
            streak = if (prev != null && prev.plus(1, DateTimeUnit.DAY) == day) streak + 1 else 1
            if (streak > best) best = streak
            prev = day
            val c = calendar.getValue(k)
            if (c > busiestCount) {
                busiestCount = c
                busiestDay = k
            }
        }
        val today = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(tz).date
        // All years: the range starts at the first play ever
        val start = if (year == YEAR_ALL) Instant.fromEpochSeconds(records.minOf { it.ts }).toLocalDateTime(tz).date else LocalDate(year, 1, 1)
        val end = if (year == YEAR_ALL || year == today.year) today else LocalDate(year, 12, 31)
        val daysInRange = start.daysUntil(end) + 1

        // Tracks tied to specific slides.
        val bk = LinkedHashMap<String, Int>()
        for (b in listOf("night", "morning", "day", "evening")) bk[b] = 0
        for (h in 0 until 24) bk[bucketOf(h)] = bk.getValue(bucketOf(h)) + hourly[h]
        var persona = "night"
        var personaCount = -1
        for ((k, v) in bk) if (v > personaCount) { persona = k; personaCount = v }

        val streakDays = HashSet<String>()
        run {
            var st = 0
            var pv: LocalDate? = null
            for (i in days.indices) {
                val dd = ChartsEngine.parseDay(days[i]) ?: continue
                st = if (pv != null && pv.plus(1, DateTimeUnit.DAY) == dd) st + 1 else 1
                pv = dd
                if (st == best && streakDays.isEmpty()) streakDays.addAll(days.subList(i - best + 1, i + 1))
            }
        }

        fun topOf(test: (Int) -> Boolean): RankedEntry? {
            val c = LinkedHashMap<Int, Int>()
            val rp = HashMap<Int, Int>()
            for (i in 0 until n) {
                val id = pairId[i]
                if (id < 0 || !test(i)) continue
                c[id] = (c[id] ?: 0) + 1
                if (!rp.containsKey(id)) rp[id] = i
            }
            if (c.isEmpty()) return null
            var bestId = -1
            var bestCount = -1
            for ((id, v) in c) if (v > bestCount) { bestId = id; bestCount = v }
            return entry(records[rp.getValue(bestId)], bestCount)
        }

        var bestMonth = 0
        for (m in 1 until 12) if (monthly[m] > monthly[bestMonth]) bestMonth = m
        val monthTrack = topOf { dts[it].monthNumber == bestMonth + 1 }
        var artistTrack: RankedEntry? = null
        if (artists.isNotEmpty()) {
            val top = artists.first().name.lowercase()
            artistTrack = topOf { records[it].artist.lowercase().contains(top) }
        }
        val busiestTrack = topOf { dayStrs[dayIdOf[it]] == busiestDay }
        val peakTrack = topOf { bucketOf(dts[it].hour) == persona }
        val streakTrack = topOf { streakDays.contains(dayStrs[dayIdOf[it]]) }

        var dayRecord: RankedEntry? = null
        var dayRecordDate = ""
        run {
            val c = LinkedHashMap<Long, Int>()
            val rp = HashMap<Long, Int>()
            val m = pairIds.size.toLong() + 1L
            for (i in 0 until n) {
                val id = pairId[i]
                if (id < 0) continue
                val k = dayIdOf[i].toLong() * m + id
                c[k] = (c[k] ?: 0) + 1
                if (!rp.containsKey(k)) rp[k] = i
            }
            if (c.isNotEmpty()) {
                var bestKey = -1L
                var bestCount = -1
                for ((k, v) in c) if (v > bestCount) { bestKey = k; bestCount = v }
                dayRecord = entry(records[rp.getValue(bestKey)], bestCount)
                val q = dayStrs[(bestKey / m).toInt()].split('-')
                dayRecordDate = "${q[2]}/${q[1]}/${q[0]}"
            }
        }

        var randomTrack: RankedEntry? = null
        run {
            val withTrack = (0 until n).filter { pairId[it] >= 0 }
            if (withTrack.isNotEmpty()) {
                val r = records[withTrack[Random(year).nextInt(withTrack.size)]]
                randomTrack = entry(r, 1)
            }
        }

        // Discoveries: artists never scrobbled in an earlier year, only when every earlier year is on the device.
        var newArtists: Int? = null
        var discTrack: RankedEntry? = null
        if (prior != null && year > registrationYear) {
            val before = HashSet<String>()
            // compared by artist key, so a new spelling of a known artist is not a discovery
            for (rs in prior) for (r in rs) if (r.artist.isNotEmpty()) before.add(artistKeyOf(r.artist))
            newArtists = artistCount.keys.count { !before.contains(artistKeyOf(it)) }
            discTrack = topOf { !before.contains(artistKeyOf(records[it].artist)) }
        }

        val firstRec = records.firstOrNull { it.track.isNotEmpty() && it.artist.isNotEmpty() }
        return YearRecapData(
            firstTrack = firstRec?.let { RankedEntry(name = it.track, artist = it.artist, count = 1) },
            firstTs = firstRec?.ts ?: 0L,
            cardInfo = cardInfo,
            monthArtists = monthArtists,
            total = n,
            activeDays = calendar.size,
            daysInRange = daysInRange,
            longestStreak = best,
            busiestDay = busiestDay,
            busiestDayCount = busiestCount,
            monthly = monthly.toList(),
            hourly = hourly.toList(),
            weekday = weekday.toList(),
            artists = artists,
            tracks = tracks,
            albums = albums,
            uniqueArtists = artistCount.size,
            uniqueTracks = trackCount.size,
            newArtists = newArtists,
            topArtistNames = artistsSorted.take(50).map { it.key },
            artistsWide = artistsWide,
            calendar = calendar,
            cumulative = ChartsEngine.yearCumulative(records, year, tz),
            tracksAll = tracksAll,
            busiestTrack = busiestTrack,
            peakTrack = peakTrack,
            streakTrack = streakTrack,
            randomTrack = randomTrack,
            dayRecord = dayRecord,
            monthTrack = monthTrack,
            artistTrack = artistTrack,
            discTrack = discTrack,
            dayRecordDate = dayRecordDate,
        )
    }

    /**
     * The friend whose library (top 150 artists) shares the most artists with [mine] (most played first).
     * [libraries] is keyed by lower case user name. Returns the twin, the first 6 shared artists and how many are shared.
     */
    fun findTwin(mine: List<String>, names: List<String>, libraries: Map<String, FriendLibrary>): Triple<String?, List<String>, Int> {
        var twin: String? = null
        var shared: List<String> = emptyList()
        var best = 0
        var bestRanks = Int.MAX_VALUE
        for (n in names) {
            val lib = libraries[n.lowercase()] ?: continue
            val common = commonArtists(mine, lib)
            // Same count: the friend who shares the artists I play most wins
            val ranks = common.sumOf { c -> mine.indexOf(c) }
            if (common.size > best || (common.size == best && best > 0 && ranks < bestRanks)) {
                best = common.size
                bestRanks = ranks
                twin = n
                shared = common
            }
        }
        return Triple(twin, shared.take(6), best)
    }

    /** Name without case, accents or punctuation: "Beyoncé" and "beyonce" are the same artist. */
    private fun nameKey(s: String): String = LibraryMerge.alnum(s).ifEmpty { s.trim().lowercase() }

    /** Artists of [mine] (most played first) that are also in the [depth] most played of [lib]. */
    fun commonArtists(mine: List<String>, lib: FriendLibrary, depth: Int = 150): List<String> {
        val theirs = lib.artists.take(depth).map { nameKey(it.name) }.toSet()
        return mine.filter { theirs.contains(nameKey(it)) }
    }

    /** A song that links two people. [both] is false when it only comes from an artist they share. */
    class LinkPick(val entry: RankedEntry, val both: Boolean)

    /**
     * The song that links me to a friend. First choice: a song both of us play, the one I played most
     * (my plays are capped by theirs, so a song they barely know loses). Else a song of mine by an artist we share,
     * else a song of theirs by an artist we share. Null when nothing is shared.
     * [mine] are my tracks of the year, [theirs] the saved library of the friend.
     */
    fun pickLinkTrack(mine: List<RankedEntry>, theirs: List<LibraryItem>, shared: List<String>): LinkPick? {
        fun key(title: String, artist: String) = nameKey(title) + "\u0001" + nameKey(artist)
        val theirCount = HashMap<String, Long>()
        for (t in theirs) theirCount.getOrPut(key(t.name, t.artist)) { t.playCount }
        var best: RankedEntry? = null
        var bestScore = -1L
        for (m in mine) {
            val c = theirCount[key(m.name, m.artist)] ?: continue
            val score = minOf(m.count.toLong(), c)
            if (score > bestScore) {
                best = m
                bestScore = score
            }
        }
        if (best != null) return LinkPick(best, true)
        val keys = shared.map { nameKey(it) }.toSet()
        if (keys.isEmpty()) return null
        mine.firstOrNull { nameKey(it.artist) in keys }?.let { return LinkPick(it, false) }
        theirs.firstOrNull { nameKey(it.artist) in keys }?.let {
            return LinkPick(RankedEntry(name = it.name, artist = it.artist, count = 1), false)
        }
        return null
    }

    /**
     * The friend tree: the [limit] friends with the most scrobbles this year, each with the song that links them to me.
     * A friend whose library is not saved yet stays in the tree without a song.
     */
    fun friendTree(
        board: List<YearFriendTotal>,
        mine: List<String>,
        mineTracks: List<RankedEntry>,
        libraries: Map<String, FriendLibrary>,
        limit: Int = 5,
    ): List<YearFriendLink> =
        board.sortedByDescending { it.total }.take(limit).map { b ->
            val lib = libraries[b.name.lowercase()]
            // Any artist of their whole library counts here: one link is enough for a branch
            val shared = if (lib != null) commonArtists(mine, lib, Int.MAX_VALUE) else emptyList()
            val pick = if (lib != null) pickLinkTrack(mineTracks, lib.tracks, shared) else null
            YearFriendLink(
                name = b.name, total = b.total, image = b.image,
                track = pick?.entry?.name.orEmpty(), artist = pick?.entry?.artist.orEmpty(), both = pick?.both == true,
            )
        }

    /** Unix second range of a year: from January 1st to now (current year) or to the next January 1st. */
    fun yearRangeSec(year: Int, nowMs: Long, tz: TimeZone): Pair<Long, Long> {
        if (year == YEAR_ALL) return 1L to nowMs / 1000 + 60
        val from = LocalDate(year, 1, 1).atStartOfDayIn(tz).epochSeconds
        val today = Instant.fromEpochMilliseconds(nowMs).toLocalDateTime(tz).date
        val to = if (year == today.year) nowMs / 1000 + 60 else LocalDate(year + 1, 1, 1).atStartOfDayIn(tz).epochSeconds
        return from to to
    }
}

/** Fetches the story recaps (day, week, month) and keeps week and month for a while. */
object RecapLoader {

    private fun cacheKey(service: LastFmService, kind: RecapKind): String =
        "recap_${if (DataSource.lb) "lb:" else ""}${service.username}_${kind.ordinal}"

    private fun nowMs(): Long = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()

    /** Saved recap that is still fresh, or null. */
    fun cached(service: LastFmService, kind: RecapKind, nowMs: Long = nowMs()): RecapData? {
        val ttl = RecapEngine.cacheTtlMs(kind) ?: return null
        val key = cacheKey(service, kind)
        val saved = DataCache.savedAt(key)
        if (saved == 0L || nowMs - saved > ttl) return null
        return DataCache.getStaleAs(key, RecapData.serializer())
    }

    /** Loads a recap. Uses the saved copy unless [force] is set. Throws when the network fails. */
    suspend fun load(
        service: LastFmService,
        kind: RecapKind,
        force: Boolean = false,
        nowMs: Long = nowMs(),
        tz: TimeZone = TimeZone.currentSystemDefault(),
    ): RecapData {
        if (!force) cached(service, kind, nowMs)?.let { return it }
        // The local history answers at once and does not depend on the API (ListenBrainz included).
        fromLocal(service, kind, nowMs, tz)?.let { return it }
        val fresh = fetch(service, kind, nowMs, tz)
        if (RecapEngine.cacheTtlMs(kind) != null) {
            try {
                DataCache.setAs(cacheKey(service, kind), RecapData.serializer(), fresh)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Not critical: the recap is fetched again next time.
            }
        }
        return fresh
    }

    /** True when the saved history covers [fromSec] and onward. */
    private fun localCovers(fromSec: Long, tz: TimeZone): Boolean {
        if (ScrobblesStore.getMeta() == null) return false
        if (ScrobblesStore.lastCachedTimestamp() == 0L) return false
        val y = Instant.fromEpochSeconds(fromSec).toLocalDateTime(tz).year
        val years = ScrobblesStore.getCachedYears()
        if (years.isEmpty()) return false
        return years.first() <= y && ScrobblesStore.isYearCached(y)
    }

    /** Recap from the saved history after a quick sync of the newest scrobbles. Null when the history is not there. */
    private suspend fun fromLocal(service: LastFmService, kind: RecapKind, nowMs: Long, tz: TimeZone): RecapData? {
        val win = RecapEngine.window(kind, nowMs, tz)
        if (!localCovers(win.prevStartSec, tz)) return null
        try {
            withTimeoutOrNull(8_000) { ScrobblesRepository.syncNew(service) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Offline: the saved history is shown as it is.
        }
        val known = if (LibraryMerge.active) {
            try {
                LibraryRepository.ensureKnown(service)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                emptySet()
            }
        } else {
            emptySet()
        }
        return withContext(Dispatchers.Default) {
            val records = ScrobblesRepository.playsBetween(win.startSec, win.endSec)
            val prev = ScrobblesRepository.playsBetween(win.prevStartSec, win.prevEndSec).size
            RecapEngine.localRecap(kind, records, prev, win, tz, known, L.weekdaysNarrow, L.weekAbbrev)
        }
    }

    private suspend fun fetch(service: LastFmService, kind: RecapKind, nowMs: Long, tz: TimeZone): RecapData {
        val win = RecapEngine.window(kind, nowMs, tz)
        val (total, prev) = coroutineScope {
            val a = async { service.getRecentTracks(limit = 1, from = win.startSec, to = win.endSec).total.toInt() }
            val b = async { service.getRecentTracks(limit = 1, from = win.prevStartSec, to = win.prevEndSec).total.toInt() }
            a.await() to b.await()
        }
        if (kind == RecapKind.Day) {
            val known = LibraryRepository.ensureKnown(service).takeIf { LibraryMerge.active } ?: emptySet()
            val tracks = ArrayList<Track>()
            var page = 1
            while (page <= 10) {
                val res = service.getRecentTracks(limit = 200, page = page, from = win.startSec, to = win.endSec)
                tracks.addAll(res.tracks)
                if (page >= res.totalPages) break
                page++
            }
            return RecapEngine.dayRecap(tracks, total, prev, win, tz, known)
        }

        val period = if (kind == RecapKind.Week) Period.Week else Period.Month
        val starts = RecapEngine.bucketStartsSec(kind, win, tz)
        return coroutineScope {
            val artists = async { LibraryRepository.topArtists(service, period, RecapEngine.TOP_N) }
            val tracks = async { LibraryRepository.topTracks(service, period, RecapEngine.TOP_N) }
            val albums = async { LibraryRepository.topAlbums(service, period, RecapEngine.TOP_N) }
            val wideArtists = async { LibraryRepository.topArtists(service, period, 200) }
            val wideTracks = async { LibraryRepository.topTracks(service, period, 200) }
            val buckets = starts.indices.map { i ->
                val from = starts[i]
                val to = if (i + 1 < starts.size) starts[i + 1] else win.endSec
                async { service.getRecentTracks(limit = 1, from = from, to = to).total.toInt() }
            }.awaitAll()
            RecapData(
                count = total,
                prevCount = prev,
                uniqueArtists = wideArtists.await().size,
                uniqueTracks = wideTracks.await().size,
                topArtists = artists.await().map { RankedEntry(name = it.name, count = it.playCount.toInt(), image = it.image.best) },
                topTracks = tracks.await().map { RankedEntry(name = it.name, artist = it.artist, count = it.playCount.toInt(), image = it.image.best) },
                topAlbums = albums.await().map { RankedEntry(name = it.name, artist = it.artist, count = it.playCount.toInt(), image = it.image.best) },
                bars = RecapEngine.barsOf(buckets),
                barLabels = RecapEngine.barLabels(kind, win, L.weekdaysNarrow, L.weekAbbrev),
                periodStart = win.startMs,
                periodEnd = win.nowMs,
            )
        }
    }
}

/** Friends part of the year recap: yearly totals and the taste twin. A bonus, so failures return null. */
object YearFriendsLoader {

    /**
     * Twin, the song that links you to them, and the friend tree, from [libraries].
     * Called again once the libraries that were missing are downloaded: the totals of [fr] stay as they are.
     * [fr].images holds every friend, in the order of the friends list.
     */
    fun relink(fr: YearFriends, mine: List<String>, mineTracks: List<RankedEntry>, libraries: Map<String, FriendLibrary>): YearFriends {
        val (twin, shared, count) = RecapEngine.findTwin(mine, fr.images.keys.toList(), libraries)
        // The song that links me to the twin, from what both of us really play
        val twinLib = twin?.let { libraries[it.lowercase()] }
        val pick = if (twinLib != null) {
            RecapEngine.pickLinkTrack(mineTracks, twinLib.tracks, RecapEngine.commonArtists(mine, twinLib))
        } else {
            null
        }
        return fr.copy(
            twin = twin, shared = shared, sharedCount = count,
            linkTrack = pick?.entry, linkBoth = pick?.both == true,
            tree = RecapEngine.friendTree(fr.board, mine, mineTracks, libraries),
        )
    }

    /** Friends the recap needs a library for: the tree (most active this year) first, then the others. */
    fun wanted(fr: YearFriends): List<String> =
        (fr.board.sortedByDescending { it.total }.map { it.name } + fr.images.keys).distinctBy { it.lowercase() }

    suspend fun load(
        service: LastFmService,
        year: Int,
        mine: List<String>,
        libraries: Map<String, FriendLibrary>,
        nowMs: Long = kotlinx.datetime.Clock.System.now().toEpochMilliseconds(),
        tz: TimeZone = TimeZone.currentSystemDefault(),
        mineTracks: List<RankedEntry> = emptyList(),
    ): YearFriends? {
        return try {
            val friends = service.getFriends(limit = 30, withRecentTrack = false)
            val images = LinkedHashMap<String, String>()
            val names = ArrayList<String>()
            for (f in friends) {
                if (f.name.isEmpty()) continue
                names.add(f.name)
                images[f.name] = f.image.best
            }
            while (names.size > 20) names.removeAt(names.size - 1)
            if (names.isEmpty()) return null
            val myImage = try {
                service.getUserInfo()?.image?.best ?: ""
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                ""
            }
            val (from, to) = RecapEngine.yearRangeSec(year, nowMs, tz)
            val board = ArrayList<YearFriendTotal>()
            for (batch in names.chunked(5)) {
                val res = coroutineScope {
                    batch.map { n ->
                        async {
                            val total = try {
                                service.getRecentTracks(limit = 1, from = from, to = to, user = n).total.toInt()
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                0
                            }
                            YearFriendTotal(n, total, images[n] ?: "")
                        }
                    }.awaitAll()
                }
                board.addAll(res.filter { it.total > 0 })
            }
            relink(YearFriends(images = images, myImage = myImage, board = board), mine, mineTracks, libraries)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }
}
