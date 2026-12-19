package com.sanobld.laststats.domain

/** One line of a world chart, whatever the service it comes from. [artist] is empty for artist charts. */
data class TrendRow(val name: String, val artist: String, val image: String, val count: Long)

/**
 * Mixes several world charts into one. The ListenBrainz sitewide stats are led by a few very active
 * fan groups (the same K-pop acts every time), so they are only one voice among the Last.fm ones:
 * a row scores by its rank in each list (weighted), rows that no Last.fm list knows are held back,
 * and one artist fills at most [perArtist] places.
 */
object GlobalTrends {
    /** [lastfm]: a mainstream chart (Last.fm, Deezer, Apple Music), trusted more than the ListenBrainz stats. */
    class Source(val rows: List<TrendRow>, val weight: Double, val lastfm: Boolean)

    private const val K = 8.0
    private const val LB_ONLY = 0.55

    private fun key(r: TrendRow): String =
        r.name.lowercase().trim() + "|" + r.artist.lowercase().trim()

    fun fuse(sources: List<Source>, limit: Int, perArtist: Int = 1): List<TrendRow> {
        val live = sources.filter { it.rows.isNotEmpty() }
        if (live.isEmpty()) return emptyList()
        val hasLastfm = live.any { it.lastfm }
        val score = HashMap<String, Double>()
        val seenLastfm = HashSet<String>()
        val best = LinkedHashMap<String, TrendRow>()
        for (src in live) {
            for ((rank, r) in src.rows.withIndex()) {
                val k = key(r)
                score[k] = (score[k] ?: 0.0) + src.weight / (K + rank)
                if (src.lastfm) seenLastfm.add(k)
                val cur = best[k]
                best[k] = when {
                    cur == null -> r
                    else -> cur.copy(
                        image = cur.image.ifEmpty { r.image },
                        count = maxOf(cur.count, r.count),
                    )
                }
            }
        }
        val ranked = best.keys.sortedByDescending { k ->
            val s = score[k] ?: 0.0
            if (hasLastfm && k !in seenLastfm) s * LB_ONLY else s
        }
        val perCount = HashMap<String, Int>()
        val out = ArrayList<TrendRow>()
        for (k in ranked) {
            val r = best.getValue(k)
            val owner = r.artist.ifEmpty { r.name }.lowercase().trim()
            val c = perCount[owner] ?: 0
            if (c >= perArtist) continue
            perCount[owner] = c + 1
            out.add(r)
            if (out.size >= limit) break
        }
        return out
    }
}
