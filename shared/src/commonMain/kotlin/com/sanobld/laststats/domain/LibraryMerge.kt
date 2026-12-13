package com.sanobld.laststats.domain

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Artist
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class ItemType { Artists, Albums, Tracks }

/**
 * Optional "clean library" layer. It links the versions of one track, album or artist into a single
 * entry (plays are added up) and splits collaboration credits ("A & B", "A feat. B") into the real artists.
 *
 * Two options, both off by default:
 *  - merge versions: "Song (Remastered 2011)", "Song - Single Version", "Song (feat. X)", "Album (Deluxe Edition)"
 *  - split collaborations: a "Gims & Damso" entry counts for Gims AND Damso
 *
 * Safety rules, so unrelated items are never mixed:
 *  - tracks and albums are linked only when the cleaned title AND the main artist are the same
 *  - suffixes that name a different recording (remix, instrumental, acoustic, live, sped up, part 2...) are kept
 *  - "feat.", "ft." and "featuring" always split. Other separators (&, comma, x, +, and, vs) split only when one
 *    side is an artist the person really has in their library, so "Simon & Garfunkel" stays whole
 */
object LibraryMerge {
    var mergeOn: Boolean = false
        private set
    var splitOn: Boolean = false
        private set

    val active: Boolean get() = mergeOn || splitOn

    private val _changes = MutableStateFlow(0)

    /** Goes up each time an option changes, so cached merged lists know they are old. */
    val changes: StateFlow<Int> = _changes

    fun configure(merge: Boolean, split: Boolean) {
        mergeOn = merge
        splitOn = split
    }

    /** Reads both options from the settings. Called once at start. */
    fun load(settings: SettingsStore) {
        configure(settings.get(Prefs.mergeVersions), settings.get(Prefs.splitCollabs))
    }

    // ── Text normalisation ───────────────────────────────────────────────────

    private const val FROM = "àáâãäåāçćčèéêëēěìíîïīñńòóôõöøōùúûüūýÿžśšß"
    private const val TO = "aaaaaaaccceeeeeeiiiiinnooooooouuuuuyyzsss"
    private val foldMap: Map<Char, Char> = FROM.indices.associate { FROM[it] to TO[it] }

    /** Lower case without accents. */
    fun fold(s: String): String {
        val lower = s.lowercase()
        val sb = StringBuilder(lower.length)
        for (c in lower) sb.append(foldMap[c] ?: c)
        return sb.toString()
    }

    /** Only letters and digits, folded. */
    fun alnum(s: String): String = fold(s).filter { it.isLetterOrDigit() }

    // ── Title cleaning ───────────────────────────────────────────────────────

    private val bracket = Regex("""\s*[(\[{]([^)\]}]*)[)\]}]""")
    private val dashTail = Regex("""\s[-–—]\s([^-–—]+)$""")
    private val featTail = Regex("""\s+(feat\.?|ft\.?|featuring)\s+.+$""", RegexOption.IGNORE_CASE)

    private val trackNoise = Regex(
        """remaster|version|\bedit\b|\bmono\b|stereo|deluxe|bonus|explicit|\bclean\b|""" +
            """\bsingle\b|\balbum\b|radio|\bfeat|\bft\.|featuring|\bwith |\bfrom |""" +
            """\boriginal\b|official|lyric|\bvideo\b|\baudio\b|expanded|anniversary|""" +
            """re-?record|taylor.?s version|soundtrack|\bost\b|\btheme\b|anthem|edition""",
        RegexOption.IGNORE_CASE,
    )

    /** A suffix that names a different recording. It is never removed. */
    private val trackDistinct = Regex(
        """remix|rmx|mix|instrumental|acoustic|cover|demo|karaoke|sped|slowed|""" +
            """reverb|nightcore|vip|flip|bootleg|mashup|cappella|interlude|skit|live|""" +
            """unplugged|session|\bpt\b|part|vol|\bno\.?\s*\d|\bii+\b|""" +
            """\bdub\b|extended|orchestral|piano|stripped|medley""",
        RegexOption.IGNORE_CASE,
    )

    private val albumNoise = Regex(
        """deluxe|edition|remaster|expanded|anniversary|bonus|explicit|clean|""" +
            """version|extended|special|collector|standard|international|japan|""" +
            """single|re-?issue|re-?release""",
        RegexOption.IGNORE_CASE,
    )

    /** Words that always make a bracket a version tag, so "(2011 Remaster)" goes but "(Remix)" stays. */
    private val alwaysNoise = Regex(
        """remaster|radio edit|single version|album version|\bfeat|\bft\.|featuring""",
        RegexOption.IGNORE_CASE,
    )

    private fun stripTrack(c: String): Boolean = alwaysNoise.containsMatchIn(c) || !trackDistinct.containsMatchIn(c)

    // Only a bracket at the END of a title can be a version tag, so "(I Can't Get No) Satisfaction" stays whole.
    private val trailBracket = Regex("""\s*[(\[{]([^)\]}]*)[)\]}]\s*$""")

    fun cleanTrack(title: String): String {
        var t = title.trim()
        // Version words in a bracket anywhere (feat., remaster...) always go.
        t = bracket.replace(t) { m -> if (alwaysNoise.containsMatchIn(m.groupValues[1])) "" else m.value }
        // Then version tags are peeled off the end, as many as there are: "Song - 2011 Remaster (feat. X)" -> "Song".
        for (i in 0 until 6) {
            var changed = false
            val b = trailBracket.find(t)
            if (b != null && b.range.first > 0 && stripTrack(b.groupValues[1])) {
                t = t.substring(0, b.range.first).trimEnd()
                changed = true
            }
            val d = dashTail.find(t)
            if (d != null) {
                val c = d.groupValues[1]
                if (trackNoise.containsMatchIn(c) && !trackDistinct.containsMatchIn(c)) {
                    t = t.substring(0, d.range.first).trimEnd()
                    changed = true
                }
            }
            val f = featTail.find(t)
            if (f != null && f.range.first > 0) {
                t = t.substring(0, f.range.first).trimEnd()
                changed = true
            }
            if (!changed) break
        }
        t = t.trim()
        return t.ifEmpty { title.trim() }
    }

    fun cleanAlbum(title: String): String {
        var t = title.trim()
        t = bracket.replace(t) { m -> if (albumNoise.containsMatchIn(m.groupValues[1])) "" else m.value }
        val d = dashTail.find(t)
        if (d != null && albumNoise.containsMatchIn(d.groupValues[1])) t = t.substring(0, d.range.first)
        t = t.trim()
        return t.ifEmpty { title.trim() }
    }

    // ── Artist credits ───────────────────────────────────────────────────────

    private val featSplit = Regex("""\s*[(\[]?\s*\b(?:feat\.?|ft\.?|featuring)\b\.?\s*""", RegexOption.IGNORE_CASE)
    private val ambiguousSplit = Regex("""\s*,\s*|\s+&\s+|\s+x\s+|\s+\+\s+|\s+and\s+|\s+vs\.?\s+""", RegexOption.IGNORE_CASE)
    private val closingBrackets = Regex("""[)\]]+\s*$""")

    /**
     * Key used to count an artist: the spellings of one artist ("GIMS", "Gims") meet only when the
     * "merge spellings" setting is on, so the rankings, the history and the year recap all follow it.
     */
    fun groupKey(name: String): String = if (mergeOn) artistKey(name) else name

    /** Key of an artist: same key means same artist. "The Beatles" and "Beatles" match, "The Who" keeps its "the". */
    fun artistKey(name: String): String {
        var k = alnum(name)
        // Names made only of symbols ("!!!", "???") would all share the empty key.
        if (k.isEmpty()) return fold(name.trim())
        if (k.startsWith("the") && k.length > 6) k = k.substring(3)
        return k
    }

    // Title key. Symbol-only titles ("???", "!!!") keep their own text.
    private fun titleKey(cleaned: String, original: String): String {
        val k = alnum(cleaned)
        return k.ifEmpty { fold(original.trim()) }
    }

    /**
     * The individual artists behind a credit. [known] holds the artist keys the person really has in their
     * library. They decide the ambiguous separators.
     */
    fun artistParts(name: String, known: Set<String>, ambiguous: Boolean): List<String> {
        val pieces = name.split(featSplit)
            .map { closingBrackets.replace(it, "").trim() }
            .filter { it.isNotEmpty() }
        val out = ArrayList<String>()
        for (piece in pieces.ifEmpty { listOf(name.trim()) }) {
            if (ambiguous && known.isNotEmpty()) {
                val sub = piece.split(ambiguousSplit).map { it.trim() }.filter { it.length >= 2 }
                if (sub.size > 1 && sub.any { known.contains(artistKey(it)) && artistKey(it) != artistKey(piece) }) {
                    out.addAll(sub)
                    continue
                }
            }
            out.add(piece)
        }
        // Remove duplicates, keeping the order.
        val seen = HashSet<String>()
        return out.filter { seen.add(artistKey(it)) }
    }

    fun primaryArtist(name: String, known: Set<String>): String {
        val p = artistParts(name, known, ambiguous = splitOn)
        return if (p.isEmpty()) name else p.first()
    }

    fun trackKey(title: String, artist: String, known: Set<String>): String =
        titleKey(cleanTrack(title), title) + "|" + artistKey(primaryArtist(artist, known))

    fun albumKey(title: String, artist: String, known: Set<String>): String =
        titleKey(cleanAlbum(title), title) + "|" + artistKey(primaryArtist(artist, known))

    /** True when two items are the same thing under the active options. */
    fun same(type: ItemType, n1: String, a1: String, n2: String, a2: String, known: Set<String>): Boolean = when (type) {
        ItemType.Artists -> artistKey(n1) == artistKey(n2)
        ItemType.Albums -> albumKey(n1, a1, known) == albumKey(n2, a2, known)
        ItemType.Tracks -> trackKey(n1, a1, known) == trackKey(n2, a2, known)
    }

    // ── Search results ───────────────────────────────────────────────────────
    // Last.fm search returns the same artist several times ("GIMS", "Gims", "GIMS (FR)"). Artists that are the same
    // once case, accents and punctuation are ignored are shown once (the most listened wins). With the options on,
    // versions of a track or album are linked too, and collaboration credits are hidden from artist results.

    private val tailBracket = Regex("""\s*[(\[][^)\]]*[)\]]\s*$""")

    private fun <T> dedupe(
        type: ItemType,
        list: List<T>,
        nameOf: (T) -> String,
        artistOf: (T) -> String,
        listenersOf: (T) -> Long,
    ): List<T> {
        val known = if (splitOn) allKnown() else emptySet()
        val order = ArrayList<String>()
        val best = HashMap<String, T>()
        for (e in list) {
            val name = nameOf(e)
            if (name.isEmpty()) continue
            var key: String = when {
                type == ItemType.Artists -> {
                    if (splitOn && artistParts(name, known, ambiguous = true).size > 1) continue
                    artistKey(if (mergeOn) tailBracket.replaceFirst(name, "") else name)
                }
                !mergeOn -> alnum(name) + "|" + artistKey(artistOf(e))
                type == ItemType.Albums -> albumKey(name, artistOf(e), known)
                else -> trackKey(name, artistOf(e), known)
            }
            if (key.isEmpty() || key == "|") key = name
            val cur = best[key]
            if (cur == null) {
                order.add(key)
                best[key] = e
            } else {
                // The plain title ("Song") wins over a tagged one ("Song (Remastered)"), then the most listened.
                fun plain(x: T): Boolean {
                    val n = nameOf(x)
                    return type == ItemType.Artists ||
                        (if (type == ItemType.Albums) cleanAlbum(n) else cleanTrack(n)) == n.trim()
                }
                val pe = plain(e)
                val pc = plain(cur)
                if ((pe && !pc) || (pe == pc && listenersOf(e) > listenersOf(cur))) best[key] = e
            }
        }
        return order.map { best.getValue(it) }
    }

    fun dedupeArtists(list: List<Artist>): List<Artist> =
        dedupe(ItemType.Artists, list, { it.name }, { "" }, { it.listeners })

    fun dedupeAlbums(list: List<Album>): List<Album> =
        dedupe(ItemType.Albums, list, { it.name }, { it.artist }, { it.listeners })

    fun dedupeTracks(list: List<Track>): List<Track> =
        dedupe(ItemType.Tracks, list, { it.name }, { it.artist }, { it.listeners })

    // ── Comparison keys (taste compare) ──────────────────────────────────────
    // Plain lower-case keys when both options are off, normalised keys when one is on, so "my" side (local
    // scrobbles) and "their" side (API lists) always use the same form.

    fun ckArtist(name: String): String =
        if (!active) name.lowercase() else artistKey(primaryArtist(name, allKnown()))

    fun ckTitle(title: String, album: Boolean = false): String =
        if (!mergeOn) title.lowercase() else titleKey(if (album) cleanAlbum(title) else cleanTrack(title), title)

    // ── Known artists (per user) ─────────────────────────────────────────────

    private var known: Map<String, Set<String>> = emptyMap()

    fun knownSync(user: String): Set<String> = known[user.lowercase()] ?: emptySet()

    /** Remembers the artists of [user] (keys). Filled from the user's top 500 artists. */
    fun rememberKnown(user: String, artistNames: Collection<String>): Set<String> {
        val keys = artistNames.map { artistKey(it) }.filter { it.isNotEmpty() }.toSet()
        known = known + (user.lowercase() to keys)
        return keys
    }

    fun hasKnown(user: String): Boolean = known.containsKey(user.lowercase())

    private fun allKnown(): Set<String> {
        val all = HashSet<String>()
        for (s in known.values) all.addAll(s)
        return all
    }

    // ── Merging an API list ──────────────────────────────────────────────────

    private class Entry<T>(val item: T, val synthetic: Boolean)

    private fun <T> collapse(
        groups: LinkedHashMap<String, MutableList<Entry<T>>>,
        plays: (T) -> Long,
        withPlays: (T, Long) -> T,
        withRank: (T, Int) -> T,
    ): List<T> {
        val merged = ArrayList<T>()
        for (g in groups.values) {
            // A real library entry (with image and url) is preferred over a part made from a credit.
            val real = g.filter { !it.synthetic }
            val pool = if (real.isNotEmpty()) real else g
            var base = pool.first()
            for (x in pool) if (plays(x.item) > plays(base.item)) base = x
            merged.add(withPlays(base.item, g.sumOf { plays(it.item) }))
        }
        val sorted = merged.sortedByDescending(plays)
        return sorted.mapIndexed { i, item -> withRank(item, i + 1) }
    }

    private fun <T> put(groups: LinkedHashMap<String, MutableList<Entry<T>>>, key: String, entry: Entry<T>) {
        groups.getOrPut(key) { ArrayList() }.add(entry)
    }

    fun processArtists(raw: List<Artist>, known: Set<String>): List<Artist> {
        val groups = LinkedHashMap<String, MutableList<Entry<Artist>>>()
        for (a in raw) {
            val parts = if (splitOn) artistParts(a.name, known, ambiguous = true) else listOf(a.name)
            if (parts.size <= 1) {
                put(groups, groupKey(a.name), Entry(a, false))
            } else {
                for (part in parts) {
                    put(groups, groupKey(part), Entry(Artist(name = part, playCount = a.playCount), true))
                }
            }
        }
        return collapse(groups, { it.playCount }, { a, p -> a.copy(playCount = p) }, { a, r -> a.copy(rank = r) })
    }

    fun processAlbums(raw: List<Album>, known: Set<String>): List<Album> {
        val groups = LinkedHashMap<String, MutableList<Entry<Album>>>()
        for (a in raw) {
            val key = if (mergeOn) albumKey(a.name, a.artist, known) else a.name + "|" + a.artist
            put(groups, key, Entry(a, false))
        }
        return collapse(groups, { it.playCount }, { a, p -> a.copy(playCount = p) }, { a, r -> a.copy(rank = r) })
    }

    fun processTracks(raw: List<Track>, known: Set<String>): List<Track> {
        val groups = LinkedHashMap<String, MutableList<Entry<Track>>>()
        for (t in raw) {
            val key = if (mergeOn) trackKey(t.name, t.artist, known) else t.name + "|" + t.artist
            put(groups, key, Entry(t, false))
        }
        return collapse(groups, { it.playCount }, { t, p -> t.copy(playCount = p) }, { t, r -> t.copy(rank = r) })
    }

    // ── Option changes ───────────────────────────────────────────────────────

    suspend fun setMerge(value: Boolean) {
        AppContainer.instance.settings.put(Prefs.mergeVersions, value)
        mergeOn = value
        onChanged()
    }

    suspend fun setSplit(value: Boolean) {
        AppContainer.instance.settings.put(Prefs.splitCollabs, value)
        splitOn = value
        onChanged()
    }

    private suspend fun onChanged() {
        _changes.value = _changes.value + 1
        // Friend libraries and cached top lists were built with the previous setting.
        AppContainer.instance.friendsLibrary.clearAll()
        for (p in Period.entries) {
            DataCache.invalidate(DataCache.keyTopArtists(p.apiValue))
            DataCache.invalidate(DataCache.keyTopAlbums(p.apiValue))
            DataCache.invalidate(DataCache.keyTopTracks(p.apiValue))
        }
    }
}

/** One line of a [LocalTally]. */
data class TallyRow(val name: String, val artist: String, val plays: Int)

/** Counts local scrobbles under the active merge and split options. */
class LocalTally(private val known: Set<String>) {
    private val count = LinkedHashMap<String, Int>()
    private val names = HashMap<String, LinkedHashMap<String, Int>>()
    private val artists = HashMap<String, LinkedHashMap<String, Int>>()

    private fun add(key: String, name: String, artist: String) {
        count[key] = (count[key] ?: 0) + 1
        val n = names.getOrPut(key) { LinkedHashMap() }
        n[name] = (n[name] ?: 0) + 1
        if (artist.isNotEmpty()) {
            val a = artists.getOrPut(key) { LinkedHashMap() }
            a[artist] = (a[artist] ?: 0) + 1
        }
    }

    fun addScrobble(type: ItemType, name: String, artist: String) {
        if (type == ItemType.Artists) {
            val parts = if (LibraryMerge.splitOn) LibraryMerge.artistParts(name, known, ambiguous = true) else listOf(name)
            for (p in parts) {
                if (p.isEmpty()) continue
                val key = LibraryMerge.groupKey(p)
                add(key, p, "")
            }
            return
        }
        if (name.isEmpty()) return
        val key = when {
            !LibraryMerge.mergeOn -> "$name|||$artist"
            type == ItemType.Albums -> LibraryMerge.albumKey(name, artist, known)
            else -> LibraryMerge.trackKey(name, artist, known)
        }
        add(key, name, artist)
    }

    private fun best(m: Map<String, Int>?): String {
        if (m == null || m.isEmpty()) return ""
        var top: Map.Entry<String, Int>? = null
        for (e in m.entries) if (top == null || e.value > top.value) top = e
        return top!!.key
    }

    /** Rows from the most played to the least. */
    fun sorted(): List<TallyRow> =
        count.entries
            .map { TallyRow(best(names[it.key]), best(artists[it.key]), it.value) }
            .sortedByDescending { it.plays }
}
