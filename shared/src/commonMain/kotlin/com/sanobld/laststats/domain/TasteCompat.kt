package com.sanobld.laststats.domain

import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.LibraryItem
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.SharedMatch
import com.sanobld.laststats.data.model.Tag
import com.sanobld.laststats.data.model.TasteAnalysis
import com.sanobld.laststats.data.model.Track
import kotlin.math.pow
import kotlin.math.sqrt

/** Play counts of the person's own history, keyed by the comparison keys. */
class TasteCounts(
    val artists: Map<String, Int>,
    val tracks: Map<String, Int>,
    val albums: Map<String, Int>,
    /** Artist key to the name to show. */
    val artistNames: Map<String, String>,
) {
    companion object {
        val Empty = TasteCounts(emptyMap(), emptyMap(), emptyMap(), emptyMap())
    }
}

/**
 * Music compatibility between two listeners (pure maths, no network).
 *
 * Each listener is a vector: one entry per artist, track, album and genre, sized by sqrt(plays), so a favourite stays
 * important without one huge artist drowning the rest. Two vectors are compared with cosine similarity, then a gentle
 * curve lifts small values (strangers rarely reach a raw cosine above 0.3).
 * Score = artists 40%, genres 25%, tracks 20%, albums 15%. A category with no data is left out and the others are
 * rescaled, so it never drags the score down.
 */
object TasteCompat {
    private const val W_ARTISTS = 0.40
    private const val W_GENRES = 0.25
    private const val W_TRACKS = 0.20
    private const val W_ALBUMS = 0.15

    // ── Keys ─────────────────────────────────────────────────────────────────

    fun keyOfArtist(a: LibraryItem): String = LibraryMerge.ckArtist(a.name)

    fun keyOfTrack(t: LibraryItem): String = "${LibraryMerge.ckArtist(t.artist)}::${LibraryMerge.ckTitle(t.name)}"

    fun keyOfAlbum(a: LibraryItem): String =
        "${LibraryMerge.ckArtist(a.artist)}::${LibraryMerge.ckTitle(a.name, album = true)}"

    // ── API lists to library items ───────────────────────────────────────────

    fun itemsOfArtists(list: List<Artist>): List<LibraryItem> =
        list.map { LibraryItem(name = it.name, playCount = it.playCount, image = it.image.real) }

    fun itemsOfTracks(list: List<Track>): List<LibraryItem> =
        list.map { LibraryItem(name = it.name, artist = it.artist, playCount = it.playCount, image = it.image.real) }

    fun itemsOfAlbums(list: List<Album>): List<LibraryItem> =
        list.map { LibraryItem(name = it.name, artist = it.artist, playCount = it.playCount, image = it.image.real) }

    // ── Own history ──────────────────────────────────────────────────────────

    /**
     * Counts the full local history. With the "split collaborations" option on, a credit like "A feat. B" counts for
     * both artists. [known] is the set of artist keys of the person (see [LibraryMerge.knownSync]).
     */
    fun countsFromHistory(years: Map<Int, List<Scrobble>>, known: Set<String>): TasteCounts {
        val artists = HashMap<String, Int>()
        val tracks = HashMap<String, Int>()
        val albums = HashMap<String, Int>()
        val names = HashMap<String, String>()
        val artistMemo = HashMap<String, String>()
        val partsMemo = HashMap<String, List<String>>()
        val trackMemo = HashMap<String, String>()
        val albumMemo = HashMap<String, String>()

        for (year in years.keys.sorted()) {
            for (r in years[year].orEmpty()) {
                if (r.artist.isEmpty()) continue
                val ak = artistMemo.getOrPut(r.artist) { LibraryMerge.ckArtist(r.artist) }
                val credited = partsMemo.getOrPut(r.artist) {
                    if (LibraryMerge.splitOn) LibraryMerge.artistParts(r.artist, known, ambiguous = true) else listOf(r.artist)
                }
                for (part in credited) {
                    val pk = if (part == r.artist) ak else LibraryMerge.ckArtist(part)
                    artists[pk] = (artists[pk] ?: 0) + 1
                    names.getOrPut(pk) { part }
                }
                if (r.track.isNotEmpty()) {
                    val tk = "$ak::${trackMemo.getOrPut(r.track) { LibraryMerge.ckTitle(r.track) }}"
                    tracks[tk] = (tracks[tk] ?: 0) + 1
                }
                if (r.album.isNotEmpty()) {
                    val abk = "$ak::${albumMemo.getOrPut(r.album) { LibraryMerge.ckTitle(r.album, album = true) }}"
                    albums[abk] = (albums[abk] ?: 0) + 1
                }
            }
        }
        return TasteCounts(artists, tracks, albums, names)
    }

    // ── Weights ──────────────────────────────────────────────────────────────

    /** Scales a map so the biggest value is 1. Empty when there is no positive value. */
    fun normalizeWeights(raw: Map<String, Double>): Map<String, Double> {
        if (raw.isEmpty()) return emptyMap()
        val max = raw.values.max()
        if (max <= 0.0) return emptyMap()
        return raw.mapValues { it.value / max }
    }

    /** Counts to weights in 0..1: sqrt of the plays, most played = 1. */
    fun dampedWeights(counts: Map<String, Int>): Map<String, Double> {
        if (counts.isEmpty()) return emptyMap()
        return normalizeWeights(counts.mapValues { sqrt(it.value.toDouble()) })
    }

    /** Position based weights: first = 1, then falling in equal steps to just above 0. */
    fun rankWeights(keys: List<String>): Map<String, Double> {
        val n = keys.size
        if (n == 0) return emptyMap()
        val out = HashMap<String, Double>()
        for (i in 0 until n) out[keys[i]] = 1.0 - i.toDouble() / n
        return out
    }

    /** Damped weights of [counts]. Falls back to the position in [orderedKeys] when no play count is known. */
    fun weightsFromCounts(counts: Map<String, Int>, orderedKeys: List<String>): Map<String, Double> {
        val damped = dampedWeights(counts)
        return if (damped.isEmpty() && orderedKeys.isNotEmpty()) rankWeights(orderedKeys) else damped
    }

    /** Weights of the other person's ranked list. Real play counts first, the position when they are missing. */
    fun itemWeights(items: List<LibraryItem>, key: (LibraryItem) -> String): Map<String, Double> {
        val counts = HashMap<String, Int>()
        val order = ArrayList<String>()
        for (item in items) {
            val k = key(item)
            if (k.isEmpty()) continue
            order.add(k)
            counts[k] = (counts[k] ?: 0) + item.playCount.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
        }
        if (counts.values.all { it == 0 }) return rankWeights(order)
        return dampedWeights(counts)
    }

    /** Keeps the [n] heaviest entries, so both sides are compared on equal terms. */
    fun topWeights(w: Map<String, Double>, n: Int): Map<String, Double> {
        if (w.size <= n) return w
        val out = LinkedHashMap<String, Double>()
        for (e in sortedEntries(w).take(n)) out[e.key] = e.value
        return out
    }

    /** The [n] keys with the biggest weight. */
    fun topKeys(w: Map<String, Double>, n: Int): List<String> = sortedEntries(w).take(n).map { it.key }

    private fun sortedEntries(w: Map<String, Double>): List<Map.Entry<String, Double>> =
        w.entries.sortedWith(compareByDescending<Map.Entry<String, Double>> { it.value }.thenBy { it.key })

    fun cosine(a: Map<String, Double>, b: Map<String, Double>): Double {
        var na = 0.0
        var nb = 0.0
        for (v in a.values) na += v * v
        for (v in b.values) nb += v * v
        if (na == 0.0 || nb == 0.0) return 0.0
        val small = if (a.size <= b.size) a else b
        val big = if (a.size <= b.size) b else a
        var dot = 0.0
        for ((k, v) in small) {
            val o = big[k]
            if (o != null) dot += v * o
        }
        return (dot / (sqrt(na) * sqrt(nb))).coerceIn(0.0, 1.0)
    }

    /** Cosine on the top [n] of each side, then the [curve] power. Null when one side has no data. */
    fun similarity(a: Map<String, Double>, b: Map<String, Double>, n: Int, curve: Double): Double? {
        if (a.isEmpty() || b.isEmpty()) return null
        return cosine(topWeights(a, n), topWeights(b, n)).pow(curve).coerceIn(0.0, 1.0)
    }

    /**
     * Genre weights of a list of artists: each artist spreads its own weight over its 5 top tags, so two people who
     * share no artist can still match on a style. [tagsByArtist] is keyed like [artistWeight].
     */
    fun buildGenreWeights(
        artistKeys: List<String>,
        artistWeight: Map<String, Double>,
        tagsByArtist: Map<String, List<Tag>>,
    ): Map<String, Double> {
        val raw = HashMap<String, Double>()
        for (key in artistKeys) {
            val tags = tagsByArtist[key]
            if (tags.isNullOrEmpty()) continue
            val aw = artistWeight[key] ?: 0.3
            for (t in tags.take(5)) {
                val tag = t.name.lowercase()
                if (tag.isEmpty()) continue
                raw[tag] = (raw[tag] ?: 0.0) + aw
            }
        }
        return normalizeWeights(raw)
    }

    // ── Analysis ─────────────────────────────────────────────────────────────

    private fun Long.toIntSafe(): Int = coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()

    fun analyze(
        myArtistW: Map<String, Double>,
        myTrackW: Map<String, Double>,
        myAlbumW: Map<String, Double>,
        myArtistCounts: Map<String, Int>,
        myTrackCounts: Map<String, Int>,
        myAlbumCounts: Map<String, Int>,
        theirArtists: List<LibraryItem>,
        theirTracks: List<LibraryItem>,
        theirAlbums: List<LibraryItem>,
        myGenreW: Map<String, Double>,
        theirGenreW: Map<String, Double>,
        dataLabel: String,
    ): TasteAnalysis {
        val theirArtistW = itemWeights(theirArtists) { keyOfArtist(it) }
        val theirTrackW = itemWeights(theirTracks) { keyOfTrack(it) }
        val theirAlbumW = itemWeights(theirAlbums) { keyOfAlbum(it) }

        val parts = listOf(
            Triple("artists", similarity(myArtistW, theirArtistW, 300, 0.60), W_ARTISTS),
            Triple("genres", similarity(myGenreW, theirGenreW, 60, 0.80), W_GENRES),
            Triple("tracks", similarity(myTrackW, theirTrackW, 300, 0.50), W_TRACKS),
            Triple("albums", similarity(myAlbumW, theirAlbumW, 200, 0.50), W_ALBUMS),
        )
        var sum = 0.0
        var weight = 0.0
        val breakdown = LinkedHashMap<String, Double>()
        for ((name, s, w) in parts) {
            if (s == null) continue
            breakdown[name] = s
            sum += s * w
            weight += w
        }
        val score = if (weight == 0.0) 0.0 else (sum / weight).coerceIn(0.0, 1.0)

        // Top shared genres, by the smaller of the two weights.
        val overlap = ArrayList<Pair<Double, String>>()
        for ((g, mine) in myGenreW) {
            val theirs = theirGenreW[g] ?: continue
            overlap.add(minOf(mine, theirs) to g)
        }
        val sharedGenres = overlap
            .sortedWith(compareByDescending<Pair<Double, String>> { it.first }.thenBy { it.second })
            .take(6)
            .map { e -> e.second.replaceFirstChar { it.uppercase() } }

        fun trackMatch(t: LibraryItem, k: String) = SharedMatch(
            type = "track", name = t.name, artist = t.artist, imageUrl = t.image,
            myPlays = myTrackCounts[k] ?: 0, theirPlays = t.playCount.toIntSafe(),
        )

        fun artistMatch(a: LibraryItem, k: String) = SharedMatch(
            type = "artist", name = a.name, artist = "", imageUrl = a.image,
            myPlays = myArtistCounts[k] ?: 0, theirPlays = a.playCount.toIntSafe(),
        )

        fun albumMatch(a: LibraryItem, k: String) = SharedMatch(
            type = "album", name = a.name, artist = a.artist, imageUrl = a.image,
            myPlays = myAlbumCounts[k] ?: 0, theirPlays = a.playCount.toIntSafe(),
        )

        // Top match: a shared track first (most specific), an artist when no track is shared.
        var topMatch: SharedMatch? = null
        var bestW = -1.0
        var topTrackKey: String? = null
        var topArtistKey: String? = null

        for (t in theirTracks) {
            val k = keyOfTrack(t)
            val my = myTrackW[k] ?: 0.0
            if (my == 0.0) continue
            val w = my * (theirTrackW[k] ?: 0.0)
            if (w > bestW) {
                bestW = w
                topTrackKey = k
                topMatch = trackMatch(t, k)
            }
        }
        if (topMatch == null) {
            for (a in theirArtists) {
                val k = keyOfArtist(a)
                val my = myArtistW[k] ?: 0.0
                if (my == 0.0) continue
                val w = my * (theirArtistW[k] ?: 0.0)
                if (w > bestW) {
                    bestW = w
                    topArtistKey = k
                    topMatch = artistMatch(a, k)
                }
            }
        }

        val rawTracks = ArrayList<Pair<Double, LibraryItem>>()
        for (t in theirTracks) {
            val k = keyOfTrack(t)
            if (k == topTrackKey) continue
            val my = myTrackW[k] ?: 0.0
            if (my == 0.0) continue
            rawTracks.add(my * (theirTrackW[k] ?: 0.0) to t)
        }
        val sortedTracks = rawTracks.sortedByDescending { it.first }
        val totalSharedTracks = sortedTracks.size + (if (topTrackKey != null) 1 else 0)
        val sharedTracks = sortedTracks.take(12).map { trackMatch(it.second, keyOfTrack(it.second)) }

        val rawArtists = ArrayList<Pair<Double, LibraryItem>>()
        for (a in theirArtists) {
            val k = keyOfArtist(a)
            if (k == topArtistKey) continue
            val my = myArtistW[k] ?: 0.0
            if (my == 0.0) continue
            rawArtists.add(my * (theirArtistW[k] ?: 0.0) to a)
        }
        val sortedArtists = rawArtists.sortedByDescending { it.first }
        val totalSharedArtists = sortedArtists.size + (if (topArtistKey != null) 1 else 0)
        val sharedArtists = sortedArtists.take(20).map { artistMatch(it.second, keyOfArtist(it.second)) }

        val rawAlbums = ArrayList<Pair<Double, LibraryItem>>()
        for (a in theirAlbums) {
            val k = keyOfAlbum(a)
            val my = myAlbumW[k] ?: 0.0
            if (my == 0.0) continue
            rawAlbums.add(my * (theirAlbumW[k] ?: 0.0) to a)
        }
        val sortedAlbums = rawAlbums.sortedByDescending { it.first }
        val sharedAlbums = sortedAlbums.take(12).map { albumMatch(it.second, keyOfAlbum(it.second)) }

        return TasteAnalysis(
            score = score,
            topMatch = topMatch,
            sharedArtists = sharedArtists,
            sharedTracks = sharedTracks,
            sharedAlbums = sharedAlbums,
            dataLabel = dataLabel,
            totalSharedArtists = totalSharedArtists,
            totalSharedTracks = totalSharedTracks,
            totalSharedAlbums = sortedAlbums.size,
            sharedGenres = sharedGenres,
            breakdown = breakdown,
        )
    }

    /** String key (for `tx`) of the verdict that goes with a score. */
    fun tierKey(score: Double): String {
        val pct = score * 100
        return when {
            pct >= 80 -> "ui_musical_soulmates"
            pct >= 60 -> "ui_great_compatibility"
            pct >= 40 -> "ui_some_common_ground"
            pct >= 20 -> "ui_fairly_different_taste"
            else -> "ui_worlds_apart_musically"
        }
    }
}
