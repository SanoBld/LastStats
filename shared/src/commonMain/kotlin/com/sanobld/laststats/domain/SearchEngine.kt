package com.sanobld.laststats.domain

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Search tabs. */
object SearchTab {
    const val ALL = -1
    const val PROFILES = 0
    const val ARTISTS = 1
    const val ALBUMS = 2
    const val TRACKS = 3

    fun pageSize(tab: Int): Int = if (tab == PROFILES) 20 else 15
}

/** One search result. [cat] is a [SearchTab] value. */
data class SearchHit(
    val cat: Int,
    val name: String,
    val artist: String = "",
    val image: String = "",
    val listeners: Long = 0,
    val plays: Long = 0,
    /** The user's own plays of this item (0 when never listened). */
    val mine: Long = 0,
) {
    val key: String get() = "$cat|$name|$artist"
}

/** An item opened from the results, kept for the recent carousel. [type] is "artists", "albums" or "tracks". */
@Serializable
data class RecentItem(val type: String, val name: String, val artist: String = "", val image: String = "")

object SearchEngine {
    private val json = Json { ignoreUnknownKeys = true }
    private const val MAX_RECENTS = 10
    private const val MAX_ITEMS = 12

    /** 3 exact, 2 starts with, 1 contains, 0 none. */
    fun nameScore(name: String, q: String): Int {
        val n = name.lowercase()
        val qq = q.lowercase()
        if (n.isEmpty() || qq.isEmpty()) return 0
        if (n == qq) return 3
        if (n.startsWith(qq)) return 2
        if (n.contains(qq)) return 1
        return 0
    }

    /** Categories with results, best match first. Ties go to artists, tracks, albums, profiles. */
    fun sectionOrder(all: Map<Int, List<SearchHit>>, q: String): List<Int> {
        val prior = listOf(SearchTab.ARTISTS to 0.3, SearchTab.TRACKS to 0.2, SearchTab.ALBUMS to 0.1, SearchTab.PROFILES to 0.0)
        val cats = ArrayList<Pair<Int, Double>>()
        for ((c, p) in prior) {
            val items = all[c].orEmpty()
            if (items.isEmpty()) continue
            var best = 0
            var mine = 0.0
            for (it in items) {
                best = maxOf(best, match(it.name, q))
                if (it.mine > 0) mine = 8.0
            }
            cats.add(c to best + mine + p)
        }
        return cats.sortedByDescending { it.second }.map { it.first }
    }

    /** Up to five suggestions: matching recent searches first, then result names. */
    fun suggestions(q: String, recents: List<String>, names: List<String>): List<String> {
        val ql = q.lowercase()
        val out = ArrayList<String>()
        fun add(t: String) {
            if (t.isNotEmpty() && out.none { it.lowercase() == t.lowercase() }) out.add(t)
        }
        for (r in recents) if (r.lowercase().startsWith(ql)) add(r)
        for (n in names) add(n)
        return out.take(5)
    }

    fun addRecent(list: List<String>, q: String): List<String> {
        val out = ArrayList<String>()
        out.add(q)
        for (r in list) if (r.lowercase() != q.lowercase()) out.add(r)
        return out.take(MAX_RECENTS)
    }

    fun addRecentItem(list: List<RecentItem>, item: RecentItem): List<RecentItem> {
        val out = ArrayList<RecentItem>()
        out.add(item)
        for (e in list) if (!(e.type == item.type && e.name == item.name)) out.add(e)
        return out.take(MAX_ITEMS)
    }

    fun encodeItems(l: List<RecentItem>): List<String> = l.map { json.encodeToString(RecentItem.serializer(), it) }

    fun decodeItems(l: List<String>): List<RecentItem> = l.mapNotNull {
        try {
            json.decodeFromString(RecentItem.serializer(), it)
        } catch (_: Exception) {
            null
        }
    }

    /** Appends [more] to [base] and drops repeated keys. */
    fun mergeUnique(base: List<SearchHit>, more: List<SearchHit>): List<SearchHit> {
        val seen = HashSet<String>()
        val out = ArrayList<SearchHit>()
        for (h in base + more) if (seen.add(h.key)) out.add(h)
        return out
    }

    // ── Smarter ranking ──────────────────────────────────────────────────────

    /** Lower case, no accents, no punctuation, single spaces: "Beyoncé!" and "beyonce" match. */
    fun norm(v: String): String {
        val sb = StringBuilder(v.length)
        for (c in v.lowercase()) {
            val m = when (c) {
                'à', 'á', 'â', 'ä', 'ã', 'å', 'ā' -> 'a'; 'ç', 'č' -> 'c'; 'è', 'é', 'ê', 'ë', 'ē' -> 'e'
                'ì', 'í', 'î', 'ï' -> 'i'; 'ñ' -> 'n'; 'ò', 'ó', 'ô', 'ö', 'õ', 'ø' -> 'o'; 'ù', 'ú', 'û', 'ü' -> 'u'
                'ý', 'ÿ' -> 'y'; 'š' -> 's'; 'ž' -> 'z'; '$' -> 's'; '&' -> ' '
                else -> if (c.isLetterOrDigit()) c else ' '
            }
            sb.append(m)
        }
        return sb.toString().split(' ').filter { it.isNotEmpty() }.joinToString(" ")
    }

    /** Edit distance capped at [max]+1 (fast enough for short names). */
    private fun near(a: String, b: String, max: Int): Boolean {
        if (kotlin.math.abs(a.length - b.length) > max) return false
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            var rowMin = cur[0]
            for (j in 1..b.length) {
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1)
                rowMin = minOf(rowMin, cur[j])
            }
            if (rowMin > max) return false
            prev = cur
        }
        return prev[b.length] <= max
    }

    /** How well [text] answers [q], 0..100: exact, starts with, every word found, contains, one typo away. */
    fun match(text: String, q: String): Int {
        val n = norm(text)
        val qq = norm(q)
        if (n.isEmpty() || qq.isEmpty()) return 0
        if (n == qq) return 100
        if (n.startsWith(qq)) return 80
        val words = qq.split(' ')
        val nWords = n.split(' ')
        if (words.all { w -> nWords.any { it.startsWith(w) } }) return 65
        if (n.contains(qq)) return 50
        if (words.all { n.contains(it) }) return 40
        val typo = if (qq.length >= 8) 2 else if (qq.length >= 4) 1 else 0
        if (typo > 0 && (near(n, qq, typo) || nWords.any { near(it, qq, typo) })) return 30
        return 0
    }

    /** Score of a result: the text match, then what the user already listens to, then popularity. */
    fun relevance(h: SearchHit, q: String, favourite: Boolean = false): Double {
        val m = maxOf(match(h.name, q), if (h.artist.isNotEmpty()) (match("${h.artist} ${h.name}", q) - 5) else 0)
        val mine = if (h.mine > 0) 18.0 + kotlin.math.ln(1.0 + h.mine) * 3 else 0.0
        val pop = kotlin.math.ln(1.0 + maxOf(h.listeners, h.plays)) * 1.2
        return m + mine + pop + if (favourite) 25.0 else 0.0
    }

    /** Best first. The order of the service is kept between equal scores. */
    fun rerank(list: List<SearchHit>, q: String, favourites: Set<String> = emptySet()): List<SearchHit> =
        list.withIndex().sortedWith(
            compareByDescending<IndexedValue<SearchHit>> { relevance(it.value, q, it.value.name in favourites) }.thenBy { it.index },
        ).map { it.value }
}
