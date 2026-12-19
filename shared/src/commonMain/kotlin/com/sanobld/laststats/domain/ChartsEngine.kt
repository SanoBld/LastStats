package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toLocalDateTime
import com.sanobld.laststats.core.LocalClock

/** Hours, weekdays and total of a set of scrobbles. */
data class Habits(
    /** 0..23 to count. */
    val hours: Map<Int, Int>,
    /** 1 (Monday) to 7 (Sunday) to count. */
    val weekdays: Map<Int, Int>,
    val total: Int,
)

/** Current and best run of days with at least one scrobble. */
data class Streaks(val current: Int, val best: Int, val bestStart: String)

/** Four parts of the day. */
data class DayParts(val night: Int, val morning: Int, val day: Int, val evening: Int)

/** Weekdays against the weekend. */
data class WeekendSplit(val weekday: Int, val weekend: Int) {
    val weekendShare: Double
        get() = if (weekday + weekend == 0) 0.0 else weekend.toDouble() / (weekday + weekend)
}

/** A tag with the plays that lead to it. */
data class TagWeight(val name: String, val count: Long)

/** Pure number crunching behind the charts screen. All dates use [tz], the time zone of the person. */
object ChartsEngine {

    private fun pad(n: Int): String = n.toString().padStart(2, '0')


    /** Hour distribution, 0..23 to count. */
    fun hourly(records: List<Scrobble>, tz: TimeZone = TimeZone.currentSystemDefault()): Map<Int, Int> {
        val clock = LocalClock(tz)
        val counts = IntArray(24)
        for (r in records) counts[clock.hour(r.ts)]++
        val h = LinkedHashMap<Int, Int>()
        for (i in 0..23) h[i] = counts[i]
        return h
    }

    /** Weekday distribution, 1 (Monday) to 7 (Sunday). */
    fun weekday(records: List<Scrobble>, tz: TimeZone = TimeZone.currentSystemDefault()): Map<Int, Int> {
        val clock = LocalClock(tz)
        val counts = IntArray(8)
        for (r in records) counts[clock.dayOfWeek(r.ts).ordinal + 1]++
        val d = LinkedHashMap<Int, Int>()
        for (i in 1..7) d[i] = counts[i]
        return d
    }

    /** Plays per local day (days since 1970), in the order the days first appear. */
    private fun perDay(records: List<Scrobble>, clock: LocalClock): LinkedHashMap<Long, Int> {
        val out = LinkedHashMap<Long, Int>()
        var lastDay = Long.MIN_VALUE
        var run = 0
        // Plays are sorted by time: count a run of the same day, then add it once
        for (r in records) {
            val day = clock.epochDay(r.ts)
            if (day != lastDay) {
                if (run > 0) out[lastDay] = (out[lastDay] ?: 0) + run
                lastDay = day
                run = 0
            }
            run++
        }
        if (run > 0) out[lastDay] = (out[lastDay] ?: 0) + run
        return out
    }

    /** Daily calendar, YYYY-MM-DD to count. */
    fun calendar(records: List<Scrobble>, tz: TimeZone = TimeZone.currentSystemDefault()): Map<String, Int> {
        val clock = LocalClock(tz)
        val out = LinkedHashMap<String, Int>()
        for ((day, n) in perDay(records, clock)) {
            val dt = clock.dateOfDay(day)
            out["${dt.year}-${pad(dt.monthNumber)}-${pad(dt.dayOfMonth)}"] = n
        }
        return out
    }

    /** Monthly scrobbles, YYYY-MM to count. */
    fun monthly(records: List<Scrobble>, tz: TimeZone = TimeZone.currentSystemDefault()): Map<String, Int> {
        val clock = LocalClock(tz)
        val out = LinkedHashMap<String, Int>()
        for ((day, n) in perDay(records, clock)) {
            val dt = clock.dateOfDay(day)
            val key = "${dt.year}-${pad(dt.monthNumber)}"
            out[key] = (out[key] ?: 0) + n
        }
        return out
    }

    /** Running total month by month for one year. All 12 months are present. */
    fun yearCumulative(records: List<Scrobble>, year: Int, tz: TimeZone = TimeZone.currentSystemDefault()): Map<String, Int> {
        val m = monthly(records, tz)
        var cum = 0
        val out = LinkedHashMap<String, Int>()
        for (month in 1..12) {
            val key = "$year-${pad(month)}"
            cum += m[key] ?: 0
            out[key] = cum
        }
        return out
    }

    /** Hours and weekdays summed over several lists (for example several years). */
    fun habits(lists: List<List<Scrobble>>, tz: TimeZone = TimeZone.currentSystemDefault()): Habits {
        val hours = LinkedHashMap<Int, Int>()
        for (i in 0..23) hours[i] = 0
        val weekdays = LinkedHashMap<Int, Int>()
        for (i in 1..7) weekdays[i] = 0
        var count = 0
        for (records in lists) {
            for ((k, v) in hourly(records, tz)) hours[k] = (hours[k] ?: 0) + v
            for ((k, v) in weekday(records, tz)) weekdays[k] = (weekdays[k] ?: 0) + v
            count += records.size
        }
        return Habits(hours, weekdays, count)
    }

    /** Top rows of the whole local history, under the current merge and split options. */
    fun localTop(records: List<Scrobble>, type: ItemType, known: Set<String>, limit: Int = 10): List<TallyRow> {
        val tally = LocalTally(known)
        for (r in records) {
            when (type) {
                ItemType.Artists -> if (r.artist.isNotEmpty()) tally.addScrobble(ItemType.Artists, r.artist, "")
                ItemType.Albums -> if (r.album.isNotEmpty()) tally.addScrobble(ItemType.Albums, r.album, r.artist)
                ItemType.Tracks -> if (r.track.isNotEmpty()) tally.addScrobble(ItemType.Tracks, r.track, r.artist)
            }
        }
        return tally.sorted().take(limit)
    }

    /**
     * Current and best streaks from a calendar (YYYY-MM-DD to count).
     * The current streak counts back from [today] over at most 365 days.
     */
    fun streaks(data: Map<String, Int>, today: LocalDate): Streaks {
        var current = 0
        for (i in 0 until 365) {
            val d = today.minus(i, DateTimeUnit.DAY)
            val key = "${d.year}-${pad(d.monthNumber)}-${pad(d.dayOfMonth)}"
            if ((data[key] ?: 0) > 0) current++ else break
        }
        val active = data.filter { it.value > 0 }.keys.sorted()
        var best = 0
        var run = 0
        var bestStart = ""
        var runStart = ""
        var prev: LocalDate? = null
        for (k in active) {
            val d = parseDay(k) ?: continue
            if (prev != null && prev.nextDay() == d) {
                run++
            } else {
                run = 1
                runStart = k
            }
            if (run > best) {
                best = run
                bestStart = runStart
            }
            prev = d
        }
        return Streaks(current, best, bestStart)
    }

    private fun LocalDate.nextDay(): LocalDate = this.plus(1, DateTimeUnit.DAY)

    /** Parses YYYY-MM-DD, null when it is not a valid date. */
    fun parseDay(key: String): LocalDate? {
        val p = key.split('-')
        if (p.size != 3) return null
        val y = p[0].toIntOrNull() ?: return null
        val m = p[1].toIntOrNull() ?: return null
        val d = p[2].toIntOrNull() ?: return null
        return try {
            LocalDate(y, m, d)
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** Night 22-5, morning 5-12, day 12-18, evening 18-22 (hours 0..23). */
    fun dayParts(hours: Map<Int, Int>): DayParts {
        var night = 0
        var morning = 0
        var day = 0
        var evening = 0
        for ((h, c) in hours) {
            when {
                h < 5 || h >= 22 -> night += c
                h < 12 -> morning += c
                h < 18 -> day += c
                else -> evening += c
            }
        }
        return DayParts(night, morning, day, evening)
    }

    /** Saturday and Sunday against the five other days (weekdays 1..7). */
    fun weekendSplit(weekdays: Map<Int, Int>): WeekendSplit {
        var week = 0
        var end = 0
        for ((d, c) in weekdays) if (d >= 6) end += c else week += c
        return WeekendSplit(week, end)
    }

    /** Busiest day of a calendar, null when empty. Ties keep the earliest date. */
    fun busiestDay(calendar: Map<String, Int>): Pair<String, Int>? {
        var bestKey: String? = null
        var best = 0
        for (k in calendar.keys.sorted()) {
            val c = calendar.getValue(k)
            if (c > best) {
                best = c
                bestKey = k
            }
        }
        return bestKey?.let { it to best }
    }

    /** Average scrobbles per active day, 0 when there is none. */
    fun averagePerActiveDay(calendar: Map<String, Int>): Double {
        val active = calendar.values.count { it > 0 }
        if (active == 0) return 0.0
        return calendar.values.sum().toDouble() / active
    }

    /** True for a tag name worth showing: not empty and at most 20 characters. */
    fun isValidTag(name: String): Boolean {
        val t = name.trim()
        return t.isNotEmpty() && t.length <= 20
    }

    /**
     * Weights the tags of the top artists by the plays of each artist.
     * [artists] is a list of (plays, tags). Only the first five tags of an artist count.
     */
    fun aggregateTags(artists: List<Pair<Long, List<String>>>, limit: Int = 8): List<TagWeight> {
        val agg = LinkedHashMap<String, Long>()
        for ((plays, tags) in artists) {
            val weight = if (plays <= 0L) 1L else plays
            for (t in tags.take(5)) {
                val name = t.trim()
                if (!isValidTag(name)) continue
                agg[name] = (agg[name] ?: 0L) + weight
            }
        }
        return agg.entries.sortedByDescending { it.value }.take(limit).map { TagWeight(it.key, it.value) }
    }

    /** Merges the years of two sources (same keys add up) into one all-time calendar. */
    fun mergeCounts(a: Map<String, Int>, b: Map<String, Int>): Map<String, Int> {
        val out = LinkedHashMap<String, Int>(a)
        for ((k, v) in b) out[k] = (out[k] ?: 0) + v
        return out
    }
}
