package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.asItems
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.text
import com.sanobld.laststats.domain.TrendRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * World and country charts that need no key, so the trends stay real and varied whatever the account:
 *  - Deezer's public "Top Worldwide" playlist (the 100 most played songs on Deezer, updated daily);
 *  - Apple Music's most played songs and albums of a country (updated daily).
 * Artist charts are read from the song charts (an artist ranks where its best song ranks).
 * Answers are kept 30 minutes in memory. A failed source gives an empty list, never an error.
 */
object PublicCharts {
    private const val DEEZER_WORLD = "3155776842"
    private const val TTL_MS = 30 * 60_000L
    private val lock = Mutex()
    private val cache = HashMap<String, Pair<Long, List<TrendRow>>>()

    private fun now() = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()

    private suspend fun cached(key: String, load: suspend () -> List<TrendRow>): List<TrendRow> {
        lock.withLock { cache[key]?.let { (at, rows) -> if (now() - at < TTL_MS) return rows } }
        val rows = try {
            load()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        if (rows.isNotEmpty()) lock.withLock { cache[key] = now() to rows }
        return rows
    }

    /** One row per artist, at the rank of its best song. */
    private fun artistsOf(songs: List<TrendRow>, pictures: Map<String, String> = emptyMap()): List<TrendRow> {
        val seen = LinkedHashMap<String, TrendRow>()
        for (s in songs) {
            val k = s.artist.lowercase().trim()
            if (k.isEmpty() || seen.containsKey(k)) continue
            seen[k] = TrendRow(s.artist, "", pictures[k].orEmpty(), 0L)
        }
        return seen.values.toList()
    }

    /** Albums in the order of their best song. */
    private fun albumsOf(rows: List<Pair<TrendRow, String>>): List<TrendRow> {
        val seen = LinkedHashMap<String, TrendRow>()
        for ((song, album) in rows) {
            if (album.isEmpty()) continue
            val k = album.lowercase().trim() + "|" + song.artist.lowercase().trim()
            if (!seen.containsKey(k)) seen[k] = TrendRow(album, song.artist, song.image, 0L)
        }
        return seen.values.toList()
    }

    private suspend fun deezerWorldRaw(): List<Triple<TrendRow, String, String>> {
        val url = ApiHttp.url("api.deezer.com", "/playlist/$DEEZER_WORLD/tracks", mapOf("limit" to "100"))
        val res = ApiHttp.get(url, timeoutMs = 8_000)
        if (res.status != 200) return emptyList()
        return parseJson(res.text).path("data").asItems().mapNotNull { t ->
            val title = t.path("title_short").text().ifEmpty { t.path("title").text() }
            val artist = t.path("artist", "name").text()
            if (title.isEmpty() || artist.isEmpty()) return@mapNotNull null
            val cover = t.path("album", "cover_xl").text().ifEmpty { t.path("album", "cover_big").text() }
            Triple(TrendRow(title, artist, cover, t.path("rank").long()), t.path("album", "title").text(), t.path("artist", "picture_xl").text())
        }
    }

    /** The world chart of Deezer: "tracks", "artists" or "albums". */
    suspend fun deezerWorld(type: String): List<TrendRow> = cached("dz|$type") {
        val raw = deezerWorldRaw()
        when (type) {
            "tracks" -> raw.map { it.first }
            "artists" -> artistsOf(raw.map { it.first }, raw.associate { it.first.artist.lowercase().trim() to it.third })
            else -> albumsOf(raw.map { it.first to it.second })
        }
    }

    private suspend fun appleRaw(cc: String, kind: String): List<TrendRow> {
        val url = ApiHttp.url("rss.applemarketingtools.com", "/api/v2/$cc/music/most-played/100/$kind.json")
        val res = ApiHttp.get(url, api = "applecharts", timeoutMs = 8_000)
        if (res.status != 200) return emptyList()
        return parseJson(res.text).path("feed", "results").asItems().mapNotNull { r ->
            val name = r.path("name").text()
            val artist = r.path("artistName").text()
            if (name.isEmpty() || artist.isEmpty()) return@mapNotNull null
            // 100x100 by default: the same picture in a bigger size
            TrendRow(name, artist, r.path("artworkUrl100").text().replace("100x100bb", "600x600bb"), 0L)
        }
    }

    /** The chart of a country on Apple Music ([country] as Last.fm writes it, "France"): empty when unknown. */
    suspend fun appleCountry(country: String, type: String): List<TrendRow> {
        val cc = CountryCodes.of(country) ?: return emptyList()
        return cached("ap|$cc|$type") {
            when (type) {
                "tracks" -> appleRaw(cc, "songs")
                "artists" -> artistsOf(appleRaw(cc, "songs"))
                else -> appleRaw(cc, "albums")
            }
        }
    }
}

/** Country names as Last.fm profiles write them, to the two-letter codes of the Apple Music stores. */
internal object CountryCodes {
    private val map = mapOf(
        "united states" to "us", "united kingdom" to "gb", "france" to "fr", "germany" to "de", "spain" to "es",
        "italy" to "it", "portugal" to "pt", "brazil" to "br", "canada" to "ca", "mexico" to "mx", "argentina" to "ar",
        "chile" to "cl", "colombia" to "co", "peru" to "pe", "belgium" to "be", "netherlands" to "nl",
        "switzerland" to "ch", "austria" to "at", "ireland" to "ie", "sweden" to "se", "norway" to "no",
        "denmark" to "dk", "finland" to "fi", "poland" to "pl", "czech republic" to "cz", "czechia" to "cz",
        "hungary" to "hu", "romania" to "ro", "greece" to "gr", "turkey" to "tr", "türkiye" to "tr", "russia" to "ru",
        "russian federation" to "ru", "ukraine" to "ua", "japan" to "jp", "china" to "cn", "south korea" to "kr",
        "korea, republic of" to "kr", "taiwan" to "tw", "hong kong" to "hk", "india" to "in", "indonesia" to "id",
        "philippines" to "ph", "thailand" to "th", "vietnam" to "vn", "viet nam" to "vn", "malaysia" to "my",
        "singapore" to "sg", "australia" to "au", "new zealand" to "nz", "south africa" to "za", "nigeria" to "ng",
        "egypt" to "eg", "morocco" to "ma", "algeria" to "dz", "tunisia" to "tn", "saudi arabia" to "sa",
        "united arab emirates" to "ae", "israel" to "il", "luxembourg" to "lu", "slovakia" to "sk", "slovenia" to "si",
        "croatia" to "hr", "bulgaria" to "bg", "serbia" to "rs", "lithuania" to "lt", "latvia" to "lv", "estonia" to "ee",
        "iceland" to "is", "venezuela" to "ve", "ecuador" to "ec", "uruguay" to "uy", "paraguay" to "py",
        "bolivia" to "bo", "costa rica" to "cr", "dominican republic" to "do", "guatemala" to "gt", "kazakhstan" to "kz",
        "pakistan" to "pk", "kenya" to "ke", "ghana" to "gh", "lebanon" to "lb", "jordan" to "jo", "qatar" to "qa",
        "kuwait" to "kw", "cyprus" to "cy", "malta" to "mt",
    )

    fun of(country: String): String? {
        val c = country.trim().lowercase()
        if (c.isEmpty() || c == "none") return null
        if (c.length == 2) return c
        return map[c]
    }
}
