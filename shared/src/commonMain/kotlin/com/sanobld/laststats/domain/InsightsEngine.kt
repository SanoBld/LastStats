package com.sanobld.laststats.domain

import com.sanobld.laststats.core.LocalClock
import com.sanobld.laststats.core.sanitizeName
import com.sanobld.laststats.data.model.Scrobble
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** What the local history says about one artist. [byYear] holds the plays of each year. */
class ArtistStat(val name: String) {
    var plays = 0
        internal set
    var firstTs = Long.MAX_VALUE
        internal set
    var lastTs = 0L
        internal set
    val byYear = HashMap<Int, Int>()

    /** Year of the first play on this device. */
    val firstYear: Int get() = byYear.keys.minOrNull() ?: 0

    fun playsIn(year: Int?): Int = if (year == null) plays else byYear[year] ?: 0
}

/** Every artist of the history with its numbers, built once and read by all the insights. */
class ArtistIndex(val artists: Map<String, ArtistStat>, val yearTotals: Map<Int, Int>) {
    val years: List<Int> get() = yearTotals.filterValues { it > 0 }.keys.sorted()
    val total: Int get() = yearTotals.values.sum()

    fun totalIn(year: Int?): Int = if (year == null) total else yearTotals[year] ?: 0

    /** Artists of a year (or all time) with their plays, most played first. */
    fun top(year: Int?, limit: Int = Int.MAX_VALUE): List<Pair<ArtistStat, Int>> =
        artists.values.asSequence()
            .map { it to it.playsIn(year) }
            .filter { it.second > 0 }
            .sortedWith(compareByDescending<Pair<ArtistStat, Int>> { it.second }.thenBy { it.first.name.lowercase() })
            .take(limit)
            .toList()
}

data class ArtistPlays(val name: String, val plays: Int)

/** An artist moving up or down between two periods. [before] and [after] are the plays of each period. */
data class ArtistMove(val name: String, val before: Int, val after: Int)

/** Two years of the same person side by side ("you against you"). */
data class SelfCompare(
    val yearA: Int,
    val yearB: Int,
    val playsA: Int,
    val playsB: Int,
    val artistsA: Int,
    val artistsB: Int,
    /** Artists heard for the first time that year. */
    val newA: Int,
    val newB: Int,
    /** Share of the plays that went to the top 10 artists, between 0 and 1. */
    val top10ShareA: Double,
    val top10ShareB: Double,
    val topA: List<ArtistPlays>,
    val topB: List<ArtistPlays>,
    /** How close the two years are, from 0 (nothing in common) to 100 (same listening). */
    val similarity: Int,
    /** Artists played much more in [yearB] than in [yearA], volume taken into account. */
    val risers: List<ArtistMove>,
    /** Artists played much less in [yearB] than in [yearA]. */
    val fallers: List<ArtistMove>,
)

/** An artist played a lot, then not at all for a while. [peakYear] is the year it was played the most. */
data class ForgottenArtist(val name: String, val plays: Int, val lastTs: Long, val peakYear: Int, val peakPlays: Int)

/**
 * New artists over time. [buckets] are months 1..12 for one year, or years for all time.
 * [firstYear] is true when the period is the very first year of the history: every artist is new there.
 */
data class Discovery(val buckets: List<Pair<Int, Int>>, val total: Int, val firstYear: Boolean)

/** Variety of a period: plays, distinct artists and the weight of the top 10. */
data class Loyalty(val plays: Int, val artists: Int, val top10Share: Double, val topArtistShare: Double, val topArtist: String?)

/** Share of the main genres, year by year. [shares] has one row per year and one column per tag, each row sums to 1. */
/** Plays of the top artists by country of origin. [code] is ISO 3166-1 ("FR"). [artists]: the most played first. */
data class CountryShare(val code: String, val plays: Int, val artists: List<String>)

/** Where the top artists come from. [known] / [total]: plays whose country is known, out of all the plays looked at. */
data class Origins(val countries: List<CountryShare>, val known: Int, val total: Int) {
    val coverage: Double get() = if (total == 0) 0.0 else known.toDouble() / total
}

/** One album of the history with its plays, as counted by [InsightsEngine.topAlbums]. */
data class AlbumPlays(val album: String, val artist: String, val plays: Int)

/** Plays of the top albums by decade of release. [decade] is the first year (1990 for the 90s). */
data class DecadeShare(val decade: Int, val plays: Int)

/**
 * When the music you play was released. [medianYear]: half the plays go to albums released before it.
 * [known] / [total]: plays whose release year is known, out of all the plays looked at.
 */
data class Decades(val decades: List<DecadeShare>, val medianYear: Int?, val known: Int, val total: Int) {
    val coverage: Double get() = if (total == 0) 0.0 else known.toDouble() / total
}

data class GenreEvolution(val years: List<Int>, val tags: List<String>, val shares: List<List<Double>>)

/** Pure rules of the personal insights: you against you, forgotten artists, habits, discovery and genres. */
object InsightsEngine {
    private const val DAY = 86_400L

    /** Key that groups the spellings of one artist ("Daft Punk", "daft punk"). */
    fun artistKey(name: String): String = sanitizeName(name).trim().lowercase()

    /** Builds the index from the history, year by year (the year of each list is the local year of its plays). */
    fun buildIndex(byYear: Map<Int, List<Scrobble>>): ArtistIndex {
        val artists = HashMap<String, ArtistStat>()
        val totals = HashMap<Int, Int>()
        for ((year, list) in byYear) {
            var count = 0
            for (r in list) {
                val display = sanitizeName(r.artist).trim()
                if (!ChartLabels.isValid(display)) continue
                val key = display.lowercase()
                val a = artists.getOrPut(key) { ArtistStat(display) }
                a.plays++
                if (r.ts < a.firstTs) a.firstTs = r.ts
                if (r.ts > a.lastTs) a.lastTs = r.ts
                a.byYear[year] = (a.byYear[year] ?: 0) + 1
                count++
            }
            totals[year] = (totals[year] ?: 0) + count
        }
        return ArtistIndex(artists, totals)
    }

    // ── Habits ───────────────────────────────────────────────────────────────

    /** Plays by weekday (0 = Monday) and hour: index `day * 24 + hour`. */
    fun hourWeekGrid(records: Iterable<Scrobble>, tz: TimeZone): IntArray {
        val grid = IntArray(7 * 24)
        val clock = LocalClock(tz)
        for (r in records) {
            grid[clock.dayOfWeek(r.ts).ordinal * 24 + clock.hour(r.ts)]++
        }
        return grid
    }

    /**
     * New artists per month of [year], or per year for all time ([year] null). An artist counts once, in the
     * month of its first play on this device. The first year of the history is left out of the all-time view:
     * every artist is new there, so it would only show when the history starts.
     */
    fun discovery(index: ArtistIndex, year: Int?, tz: TimeZone): Discovery {
        val years = index.years
        val first = years.firstOrNull() ?: return Discovery(emptyList(), 0, false)
        if (year == null) {
            val counts = HashMap<Int, Int>()
            for (a in index.artists.values) {
                val y = a.firstYear
                if (y > first) counts[y] = (counts[y] ?: 0) + 1
            }
            val buckets = years.filter { it > first }.map { it to (counts[it] ?: 0) }
            return Discovery(buckets, buckets.sumOf { it.second }, false)
        }
        val months = IntArray(12)
        for (a in index.artists.values) {
            if (a.firstYear != year) continue
            val m = Instant.fromEpochSeconds(a.firstTs).toLocalDateTime(tz).monthNumber
            months[m - 1]++
        }
        return Discovery((1..12).map { it to months[it - 1] }, months.sum(), year == first)
    }

    fun loyalty(index: ArtistIndex, year: Int?): Loyalty {
        val top = index.top(year)
        val total = top.sumOf { it.second }
        if (total == 0) return Loyalty(0, 0, 0.0, 0.0, null)
        val top10 = top.take(10).sumOf { it.second }
        return Loyalty(
            plays = total,
            artists = top.size,
            top10Share = top10.toDouble() / total,
            topArtistShare = top.first().second.toDouble() / total,
            topArtist = top.first().first.name,
        )
    }

    // ── Forgotten artists ────────────────────────────────────────────────────

    /**
     * Artists played a lot that have not been played for [idleDays]. The bar grows with the history, so a big
     * history only shows artists that really mattered. Most played first.
     */
    fun forgotten(index: ArtistIndex, nowSec: Long, idleDays: Int = 180, limit: Int = 20): List<ForgottenArtist> {
        val minPlays = maxOf(15, index.total / 2_000)
        val cutoff = nowSec - idleDays * DAY
        return index.artists.values.asSequence()
            .filter { it.plays >= minPlays && it.lastTs in 1 until cutoff }
            .sortedWith(compareByDescending<ArtistStat> { it.plays }.thenBy { it.name.lowercase() })
            .take(limit)
            .map { a ->
                val peak = a.byYear.maxWithOrNull(compareBy<Map.Entry<Int, Int>> { it.value }.thenBy { it.key })
                ForgottenArtist(a.name, a.plays, a.lastTs, peak?.key ?: 0, peak?.value ?: 0)
            }
            .toList()
    }

    // ── You against you ──────────────────────────────────────────────────────

    fun selfCompare(index: ArtistIndex, yearA: Int, yearB: Int, moves: Int = 5): SelfCompare {
        val topA = index.top(yearA)
        val topB = index.top(yearB)
        val playsA = topA.sumOf { it.second }
        val playsB = topB.sumOf { it.second }

        // Cosine of the two play vectors: the same artists in the same proportions give 100
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (a in index.artists.values) {
            val x = a.playsIn(yearA).toDouble()
            val y = a.playsIn(yearB).toDouble()
            dot += x * y
            na += x * x
            nb += y * y
        }
        val similarity = if (na == 0.0 || nb == 0.0) 0 else (dot / (sqrt(na) * sqrt(nb)) * 100).roundToInt().coerceIn(0, 100)

        // Compare shares, not raw plays, so a year with more listening does not make every artist "rise"
        val scale = if (playsA > 0) playsB.toDouble() / playsA else 0.0
        val changes = index.artists.values.mapNotNull { a ->
            val before = a.playsIn(yearA)
            val after = a.playsIn(yearB)
            if (before == 0 && after == 0) null else Triple(a, after - before * scale, ArtistMove(a.name, before, after))
        }
        val risers = changes.filter { it.second > 0 && it.third.after >= 3 }
            .sortedByDescending { it.second }.take(moves).map { it.third }
        val fallers = changes.filter { it.second < 0 && it.third.before >= 3 }
            .sortedBy { it.second }.take(moves).map { it.third }

        fun share(top: List<Pair<ArtistStat, Int>>, total: Int) =
            if (total == 0) 0.0 else top.take(10).sumOf { it.second }.toDouble() / total

        return SelfCompare(
            yearA = yearA,
            yearB = yearB,
            playsA = playsA,
            playsB = playsB,
            artistsA = topA.size,
            artistsB = topB.size,
            newA = index.artists.values.count { it.firstYear == yearA },
            newB = index.artists.values.count { it.firstYear == yearB },
            top10ShareA = share(topA, playsA),
            top10ShareB = share(topB, playsB),
            topA = topA.take(10).map { ArtistPlays(it.first.name, it.second) },
            topB = topB.take(10).map { ArtistPlays(it.first.name, it.second) },
            similarity = similarity,
            risers = risers,
            fallers = fallers,
        )
    }

    // ── Genres over time ─────────────────────────────────────────────────────

    /**
     * Main genres year by year. [perYear] gives, for each year, its top artists as (plays, tags).
     * The [limit] tags with the biggest share over all the years are kept, and each year is split between them.
     */
    fun genreEvolution(perYear: Map<Int, List<Pair<Long, List<String>>>>, limit: Int = 6): GenreEvolution {
        val yearShares = LinkedHashMap<Int, Map<String, Double>>()
        for (year in perYear.keys.sorted()) {
            val tags = ChartsEngine.aggregateTags(perYear[year].orEmpty(), 40)
            val sum = tags.sumOf { it.count }.toDouble()
            if (sum <= 0.0) continue
            // Tags are grouped case-insensitively ("Rock" and "rock")
            val m = LinkedHashMap<String, Double>()
            for (t in tags) {
                val k = t.name.trim().lowercase()
                m[k] = (m[k] ?: 0.0) + t.count / sum
            }
            yearShares[year] = m
        }
        if (yearShares.isEmpty()) return GenreEvolution(emptyList(), emptyList(), emptyList())
        val overall = HashMap<String, Double>()
        for (m in yearShares.values) for ((k, v) in m) overall[k] = (overall[k] ?: 0.0) + v
        val keep = overall.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })
            .take(limit).map { it.key }
        val years = yearShares.keys.toList()
        val rows = years.map { y ->
            val m = yearShares.getValue(y)
            val vals = keep.map { m[it] ?: 0.0 }
            val s = vals.sum()
            if (s > 0.0) vals.map { it / s } else vals
        }
        return GenreEvolution(years, keep.map { titleCase(it) }, rows)
    }

    private fun titleCase(tag: String): String =
        tag.split(' ').joinToString(" ") { w -> w.replaceFirstChar { c -> c.uppercaseChar() } }

    // ── Origins and decades ──────────────────────────────────────────────────

    /**
     * Plays of [top] (artist, plays) grouped by the country of each artist. [countryOf] is keyed by the lower-case
     * artist name and holds an ISO code, or "" when the country is not known (those plays only count in [Origins.total]).
     */
    fun origins(top: List<Pair<String, Int>>, countryOf: Map<String, String>, limit: Int = 8): Origins {
        val byCountry = LinkedHashMap<String, MutableList<Pair<String, Int>>>()
        var known = 0
        var total = 0
        for ((name, plays) in top) {
            if (plays <= 0) continue
            total += plays
            val c = countryOf[name.lowercase()].orEmpty()
            if (c.length != 2) continue
            known += plays
            byCountry.getOrPut(c.uppercase()) { ArrayList() } += name to plays
        }
        val list = byCountry.map { (c, a) ->
            CountryShare(c, a.sumOf { it.second }, a.sortedByDescending { it.second }.map { it.first })
        }.sortedWith(compareByDescending<CountryShare> { it.plays }.thenBy { it.code }).take(limit)
        return Origins(list, known, total)
    }

    /** The most played albums of [records] (an empty album name is skipped), most played first. */
    fun topAlbums(records: Iterable<Scrobble>, limit: Int): List<AlbumPlays> {
        val counts = HashMap<String, IntArray>()
        val names = HashMap<String, Pair<String, String>>()
        for (r in records) {
            val album = r.album.trim()
            if (album.isEmpty()) continue
            val k = album.lowercase() + "\u0000" + r.artist.trim().lowercase()
            counts.getOrPut(k) { IntArray(1) }[0]++
            if (k !in names) names[k] = album to r.artist.trim()
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, IntArray>> { it.value[0] }.thenBy { it.key })
            .take(limit)
            .map { (k, v) -> val (a, b) = names.getValue(k); AlbumPlays(a, b, v[0]) }
    }

    /**
     * Plays of [albums] (release year or null, plays) by decade, oldest decade first. Years before 1900 or after
     * [maxYear] are taken as unknown (a wrong date in the catalogue).
     */
    fun decades(albums: List<Pair<Int?, Int>>, maxYear: Int = 2100): Decades {
        val byDecade = HashMap<Int, Int>()
        val years = ArrayList<Pair<Int, Int>>()
        var known = 0
        var total = 0
        for ((year, plays) in albums) {
            if (plays <= 0) continue
            total += plays
            if (year == null || year < 1900 || year > maxYear) continue
            known += plays
            val d = year / 10 * 10
            byDecade[d] = (byDecade[d] ?: 0) + plays
            years += year to plays
        }
        var median: Int? = null
        if (known > 0) {
            var acc = 0
            for ((y, p) in years.sortedBy { it.first }) {
                acc += p
                if (acc * 2 >= known) { median = y; break }
            }
        }
        return Decades(byDecade.entries.sortedBy { it.key }.map { DecadeShare(it.key, it.value) }, median, known, total)
    }
}
