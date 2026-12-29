/*
 * The logo lookup (Apple Music editorial artwork) is adapted from Metrolist
 * (api/artwork/AnimatedArtworkService.kt), Copyright (C) 2026 Metrolist Project, GPL-3.0.
 * https://github.com/MetrolistGroup/Metrolist
 */
package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.IoDispatcher
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.core.nowMillis
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.StorageIo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonObject

/**
 * The logo a name is written with: a transparent picture. Artists: Apple Music first, then
 * Wikidata / Wikimedia Commons. Albums and tracks have none on Apple Music: the few that exist
 * (mostly famous ones) are on Wikidata.
 */
object ArtistLogoService {
    private const val MAX_WIDTH = 1000L

    private val keys = listOf("musicContentColorLogoTrimmed", "musicContentColorLogo", "artistLogo")

    /** [u] is "" for a name without a logo, [t] when it was asked, [s] how many artist sources were asked. */
    @Serializable
    private data class Saved(val u: String, val t: Long, val s: Int = 1)

    private const val ARTIST_SOURCES = 2

    // Kept in a file of its own, not in the short-lived cache: a logo found once shows at once next time.
    private val file by lazy { StorageIo.path(appDataDirectory(), "artist_logos.json") }
    private val mapSerializer = MapSerializer(String.serializer(), Saved.serializer())
    private val saved by lazy {
        MutableStateFlow(
            try {
                StorageIo.readText(file)?.let { AppJson.decodeFromString(mapSerializer, it) } ?: emptyMap()
            } catch (_: Exception) {
                emptyMap()
            },
        )
    }
    private val writing = Mutex()

    private const val FOUND_DAYS = 30
    private const val MISSING_DAYS = 7

    private fun enabled() = AppContainer.instance.settings.get(Prefs.artistLogos)

    /** [type] is "artists", "albums" or "tracks"; [artist] is only read for albums and tracks. */
    private fun keyOf(type: String, name: String, artist: String): String {
        val n = name.trim().lowercase()
        return if (type == "artists") n else "$type|${artist.trim().lowercase()}|$n"
    }

    private fun askable(type: String, name: String, artist: String) =
        name.isNotBlank() && (type == "artists" || artist.isNotBlank()) && enabled()

    /** What is already known, without waiting: the address, "" for no logo, null if never asked. */
    fun known(type: String, name: String, artist: String): String? =
        if (!askable(type, name, artist)) "" else saved.value[keyOf(type, name, artist)]?.u

    /** Address of the logo, or "" when there is none, the setting is off or the lookup failed. */
    suspend fun find(type: String, name: String, artist: String): String {
        if (!askable(type, name, artist)) return ""
        val key = keyOf(type, name, artist)
        val old = saved.value[key]
        // A missing album logo rarely appears later: it is asked again much less often.
        val days = if (!old?.u.isNullOrEmpty() || type != "artists") FOUND_DAYS else MISSING_DAYS
        // "No logo" answered before the second source existed is asked again.
        val incomplete = type == "artists" && old?.u?.isEmpty() == true && old.s < ARTIST_SOURCES
        if (old != null && !incomplete && nowMillis() - old.t < days * 86_400_000L) return old.u
        return try {
            val url = if (type == "artists") {
                lookUpApple(name)?.let { apple -> apple.ifEmpty { lookUpArtistWiki(name) } }
            } else {
                lookUpTitle(type, name, artist)
            }
            if (url == null) return old?.u ?: ""
            save(key, Saved(url, nowMillis(), ARTIST_SOURCES))
            url
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            old?.u ?: ""
        }
    }

    private suspend fun save(key: String, value: Saved) = writing.withLock {
        saved.value = saved.value + (key to value)
        withContext(IoDispatcher) { StorageIo.writeText(file, AppJson.encodeToString(mapSerializer, saved.value)) }
    }

    suspend fun clear() = writing.withLock {
        saved.value = emptyMap()
        withContext(IoDispatcher) { StorageIo.delete(file) }
    }

    /** null = could not ask (try again next time), "" = asked, no logo. */
    private suspend fun lookUpApple(artist: String): String? {
        val token = MotionArtworkService.getToken() ?: return null
        val res = ApiHttp.get(
            ApiHttp.url(
                "amp-api.music.apple.com", "/v1/catalog/us/search",
                mapOf("term" to artist, "types" to "artists", "limit" to "5", "extend[artists]" to "editorialArtwork"),
            ),
            mapOf("Authorization" to "Bearer $token", "Origin" to "https://music.apple.com"),
            timeoutMs = 8_000,
        )
        if (res.status != 200) return null
        val found = parseJsonAsync(res.text).asObject()?.get("results").asObject()?.get("artists").asObject()?.get("data").asArray()
            ?: return ""
        // Only the artist of that exact name (the most popular one comes first): a wrong logo is worse than none.
        val wanted = plain(artist)
        val attributes = found.mapNotNull { it.asObject()?.get("attributes").asObject() }
            .firstOrNull { plain(it["name"].text()) == wanted } ?: return ""
        val artwork = attributes["editorialArtwork"].asObject() ?: return ""
        return keys.firstNotNullOfOrNull { k -> artwork[k].asObject()?.let(::pngOf) } ?: ""
    }

    /** The template ends in "{w}x{h}bb.jpg"; asked as PNG, the logo keeps its transparent background. */
    private fun pngOf(artwork: JsonObject): String? {
        val template = artwork["url"].text()
        val width = artwork["width"].long()
        val height = artwork["height"].long()
        if (!template.startsWith("https://") || width <= 0 || height <= 0) return null
        val w = minOf(width, MAX_WIDTH)
        val h = maxOf(1L, height * w / width)
        val url = template.replace("{w}", "$w").replace("{h}", "$h").replace("{c}", "bb").replace("{f}", "png")
        return url.substringBeforeLast('.') + ".png"
    }

    /** Wikidata's kinds for a song: single, song, musical work. Anything else with a performer is a release. */
    private val songKinds = setOf("Q134556", "Q7366", "Q105543609")

    private val edition = Regex("\\s*[(\\[][^)\\]]*[)\\]]|\\s+-\\s+.*$")
    private val guests = Regex("\\s*,\\s*|\\s+(&|feat\\.?|ft\\.?|x)\\s+", RegexOption.IGNORE_CASE)

    /** Same contract as [lookUpApple]. Only the exact title by that performer counts. */
    private suspend fun lookUpTitle(type: String, name: String, artist: String): String? {
        // "Album (Deluxe)" and "Song - Remastered" are searched as "Album" and "Song".
        val title = edition.replace(name, "").replace("\\", "").replace("\"", "").trim().ifEmpty { return "" }
        val query = """SELECT ?label ?performer ?kind ?logo WHERE {
  SERVICE wikibase:mwapi {
    bd:serviceParam wikibase:endpoint "www.wikidata.org"; wikibase:api "EntitySearch"; wikibase:limit "50";
      mwapi:search "$title"; mwapi:language "en".
    ?item wikibase:apiOutputItem mwapi:item.
  }
  ?item wdt:P154 ?logo; wdt:P175 ?p; wdt:P31 ?kind; rdfs:label ?label. ?p rdfs:label ?performer.
  FILTER(LANG(?label) IN ("en", "mul", "fr") && LANG(?performer) IN ("en", "mul", "fr"))
}"""
        val rows = askWikidata(query) ?: return null
        val titles = setOf(plain(name), plain(title))
        val artists = setOf(plain(artist), plain(artist.split(guests).first()))
        val logo = rows
            .filter { row ->
                plain(row.value("label")) in titles && plain(row.value("performer")) in artists &&
                    (row.value("kind").substringAfterLast('/') in songKinds) == (type == "tracks")
            }
            .map { it.value("logo") }
            .filter(::transparentKind)
            .minOrNull() ?: return ""
        return commons(logo)
    }

    /**
     * Same contract as [lookUpApple]. Only an entry with a MusicBrainz artist number (so a musician or
     * a band) of that exact name counts; among namesakes, the best known one.
     */
    private suspend fun lookUpArtistWiki(artist: String): String? {
        val name = artist.replace("\\", "").replace("\"", "").trim().ifEmpty { return "" }
        val query = """SELECT ?label ?links ?logo WHERE {
  SERVICE wikibase:mwapi {
    bd:serviceParam wikibase:endpoint "www.wikidata.org"; wikibase:api "EntitySearch"; wikibase:limit "50";
      mwapi:search "$name"; mwapi:language "en".
    ?item wikibase:apiOutputItem mwapi:item.
  }
  ?item wdt:P154 ?logo; wdt:P434 ?musicbrainz; wikibase:sitelinks ?links; rdfs:label ?label.
  FILTER(LANG(?label) IN ("en", "mul", "fr"))
}"""
        val rows = askWikidata(query) ?: return null
        val wanted = plain(artist)
        val named = rows.filter { plain(it.value("label")) == wanted && transparentKind(it.value("logo")) }
        val most = named.maxOfOrNull { it.value("links").toIntOrNull() ?: 0 } ?: return ""
        val logo = named.filter { (it.value("links").toIntOrNull() ?: 0) == most }.minOf { it.value("logo") }
        return commons(logo)
    }

    /** The rows of a Wikidata query, null when it could not be asked. */
    private suspend fun askWikidata(query: String): List<JsonObject>? {
        val res = ApiHttp.get(
            ApiHttp.url("query.wikidata.org", "/sparql", mapOf("query" to query, "format" to "json")),
            timeoutMs = 8_000,
        )
        if (res.status != 200) return null
        return parseJsonAsync(res.text).asObject()?.get("results").asObject()?.get("bindings").asArray()
            ?.mapNotNull { it.asObject() }
    }

    private fun JsonObject.value(key: String) = this[key].asObject()?.get("value").text()

    /** A JPEG has no transparent background: it would show as a box. */
    private fun transparentKind(file: String) = !file.endsWith(".jpg", true) && !file.endsWith(".jpeg", true)

    /** 960 is one of the widths Wikimedia serves to everyone. */
    private fun commons(logo: String) = logo.replaceFirst("http://", "https://") + "?width=960"

    private const val FROM = "àáâãäåçèéêëìíîïñòóôõöùúûüýÿ"
    private const val TO = "aaaaaaceeeeiiiinooooouuuuyy"

    /** Lower case, without accents, spaces or punctuation. Other alphabets are kept. */
    private fun plain(s: String): String = buildString {
        for (c in s.lowercase()) {
            val i = FROM.indexOf(c)
            val d = if (i >= 0) TO[i] else c
            if (d.isLetterOrDigit()) append(d)
        }
    }.ifEmpty { s.trim().lowercase() }
}
