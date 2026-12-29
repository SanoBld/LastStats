package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.asItems
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.long
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.DataCache
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** One picture of an artist. [source] is the service it comes from, [pageUrl] its own page there ("" when it has none). */
@Serializable
data class ArtistPhoto(val url: String, val source: String, val pageUrl: String = "")

/** A single, an EP or an album of an artist. [type] is Deezer's: "album", "single", "ep"… */
@Serializable
data class ArtistRelease(val title: String, val date: String, val image: String, val type: String)

@Serializable
data class SimilarArtist(val name: String, val image: String)

/** Everything the "About" section of an artist shows besides the biography. Numbers are 0 while unknown. */
@Serializable
data class ArtistAbout(
    val photos: List<ArtistPhoto> = emptyList(),
    /** YouTube Music: people reached in a month, subscribers and views of all the videos. */
    val monthlyAudience: Long = 0,
    val subscribers: Long = 0,
    val totalViews: Long = 0,
    /** Deezer */
    val fans: Long = 0,
    val albums: Int = 0,
    val singles: Int = 0,
    val latest: ArtistRelease? = null,
    val similar: List<SimilarArtist> = emptyList(),
    /** TheAudioDB */
    val style: String = "",
    val mood: String = "",
    val label: String = "",
    val website: String = "",
) {
    val sources: List<String>
        get() = buildList {
            if (fans > 0 || latest != null || similar.isNotEmpty()) add("Deezer")
            if (monthlyAudience > 0 || totalViews > 0 || subscribers > 0) add("YouTube Music")
            addAll(photos.map { it.source })
            if (style.isNotEmpty() || label.isNotEmpty()) add("TheAudioDB")
        }.distinct()
}

/**
 * The "About" data of an artist, from four public sources asked at the same time. The page fills up as each one
 * answers, and a source that fails only leaves its own part empty.
 *
 * Pictures: the Last.fm API gives none since 2019 (only a grey star), so, as in Metrolist, they are read from the
 * artist's public photo page on last.fm. When the site refuses the page, nothing is forced: the pictures of
 * TheAudioDB and Deezer are used instead.
 *
 * The Last.fm gallery and the YouTube Music artist header are read as Metrolist does
 * (LastFM.extractGalleryPhotos and YouTubeArtistParser, GPL-3.0, Copyright (C) 2026 Metrolist Project).
 */
object ArtistAboutService {
    private const val TIMEOUT_MS = 8_000L
    private const val MAX_PHOTOS = 20

    private fun cacheKey(artist: String) = "artist_about_v1_" + artist.trim().lowercase()

    /** Calls [onUpdate] with what is known so far, each time a source has answered. */
    suspend fun load(artist: String, onUpdate: (ArtistAbout) -> Unit) {
        if (artist.isBlank()) return
        val key = cacheKey(artist)
        DataCache.getAs(key, ArtistAbout.serializer())?.let {
            onUpdate(it)
            return
        }
        val lock = Mutex()
        var about = ArtistAbout()
        // Pictures are kept by source, then joined in a fixed order whatever answers first
        val photos = HashMap<String, List<ArtistPhoto>>()
        var failed = false

        suspend fun merge(from: String, pictures: List<ArtistPhoto>, change: (ArtistAbout) -> ArtistAbout) = lock.withLock {
            photos[from] = pictures
            about = change(about).copy(
                photos = listOf(LASTFM, AUDIODB, DEEZER).flatMap { photos[it].orEmpty() }.distinctBy { it.url }.take(MAX_PHOTOS),
            )
            onUpdate(about)
        }

        coroutineScope {
            suspend fun source(block: suspend () -> Unit) {
                try {
                    block()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    failed = true
                }
            }
            launch {
                source {
                    val d = deezer(artist)
                    if (d != null) merge(DEEZER, d.photos) {
                        it.copy(fans = d.fans, albums = d.albums, singles = d.singles, latest = d.latest, similar = d.similar)
                    }
                }
            }
            launch {
                source {
                    val yt = youtube(artist)
                    if (yt != null) merge(YOUTUBE, emptyList()) {
                        it.copy(monthlyAudience = yt.monthlyAudience, subscribers = yt.subscribers, totalViews = yt.totalViews)
                    }
                }
            }
            launch {
                source {
                    val db = audioDb(artist)
                    if (db != null) merge(AUDIODB, db.photos) {
                        it.copy(style = db.style, mood = db.mood, label = db.label, website = db.website)
                    }
                }
            }
            // ListenBrainz mode never contacts Last.fm
            if (!DataSource.lb) launch {
                source {
                    val list = lastFmPhotos(artist)
                    if (list.isNotEmpty()) merge(LASTFM, list) { it }
                }
            }
        }
        // Kept only when every source answered: a missing part is asked again the next time
        if (!failed && about != ArtistAbout()) DataCache.setAs(key, ArtistAbout.serializer(), about)
    }

    private const val LASTFM = "Last.fm"
    private const val AUDIODB = "TheAudioDB"
    private const val DEEZER = "Deezer"
    private const val YOUTUBE = "YouTube Music"

    private suspend fun getJson(host: String, path: String, params: Map<String, String> = emptyMap()): JsonElement? {
        val res = ApiHttp.get(ApiHttp.url(host, path, params), timeoutMs = TIMEOUT_MS)
        if (res.status != 200) throw IllegalStateException("$host ${res.status}")
        return parseJsonAsync(res.text)
    }

    // ── Deezer ───────────────────────────────────────────────────────────────

    private suspend fun deezerJson(path: String, params: Map<String, String> = emptyMap()): JsonElement? {
        val j = getJson("api.deezer.com", path, params)
        // Deezer answers 200 with {"error": …} when it is busy
        if (j.path("error", "code") != null) throw IllegalStateException("deezer error")
        return j
    }

    private suspend fun deezer(artist: String): ArtistAbout? {
        // Two artists can share a name: the one with the most fans is the one people mean
        val hit = deezerJson("/search/artist", mapOf("q" to artist, "limit" to "10")).path("data").asItems()
            .filter { ImageService.sameArtist(artist, it.path("name").text()) }
            .maxByOrNull { it.path("nb_fan").long() } ?: return null
        val id = hit.path("id").long()
        if (id <= 0) return null
        val releases = deezerJson("/artist/$id/albums", mapOf("limit" to "300")).path("data").asItems()
        val related = deezerJson("/artist/$id/related", mapOf("limit" to "12")).path("data").asItems()
        val picture = hit.path("picture_xl").text()
        return ArtistAbout(
            photos = if (isDeezerPicture(picture)) listOf(ArtistPhoto(picture, DEEZER, "https://www.deezer.com/artist/$id")) else emptyList(),
            fans = hit.path("nb_fan").long(),
            albums = releases.count { it.path("record_type").text() == "album" },
            singles = releases.count { it.path("record_type").text().let { t -> t == "single" || t == "ep" } },
            latest = latestRelease(releases),
            similar = related.mapNotNull {
                val name = it.path("name").text()
                if (name.isEmpty()) null else SimilarArtist(name, it.path("picture_medium").text().takeIf(::isDeezerPicture).orEmpty())
            },
        )
    }

    /** Deezer's grey silhouette has an empty picture id: "/images/artist//500x500…". */
    private fun isDeezerPicture(url: String): Boolean = url.isNotEmpty() && !url.contains("/artist//")

    internal fun latestRelease(releases: List<JsonElement>): ArtistRelease? = releases
        .filter { it.path("release_date").text().let { d -> d.length == 10 && !d.startsWith("0000") } }
        .maxByOrNull { it.path("release_date").text() }
        ?.let {
            ArtistRelease(
                title = it.path("title").text(),
                date = it.path("release_date").text(),
                image = it.path("cover_big").text(),
                type = it.path("record_type").text(),
            )
        }

    // ── TheAudioDB ───────────────────────────────────────────────────────────

    private suspend fun audioDb(artist: String): ArtistAbout? {
        val hit = getJson("www.theaudiodb.com", "/api/v1/json/123/search.php", mapOf("s" to artist)).path("artists").asItems()
            // Its other names count too: "GIMS" is filed under "Maître Gims"
            .firstOrNull { a ->
                (listOf(a.path("strArtist").text()) + a.path("strArtistAlternate").text().split(',', ';', '/'))
                    .any { ImageService.sameArtist(artist, it) }
            } ?: return null
        val page = hit.path("idArtist").text().let { if (it.isEmpty()) "" else "https://www.theaudiodb.com/artist/$it" }
        val fields = listOf("strArtistThumb", "strArtistFanart", "strArtistFanart2", "strArtistFanart3", "strArtistFanart4", "strArtistWideThumb")
        return ArtistAbout(
            photos = fields.map { hit.path(it).text() }.filter { it.startsWith("https://") }.map { ArtistPhoto(it, AUDIODB, page) },
            style = hit.path("strStyle").text().trim(),
            mood = hit.path("strMood").text().trim(),
            label = hit.path("strLabel").text().trim(),
            website = hit.path("strWebsite").text().trim().let { w ->
                when {
                    w.isEmpty() || w.contains(' ') || !w.contains('.') -> ""
                    w.startsWith("http") -> w
                    else -> "https://$w"
                }
            },
        )
    }

    // ── Last.fm photo page ───────────────────────────────────────────────────

    private val galleryItem = Regex(
        "<li[^>]*class=\"[^\"]*image-list-item[^\"]*\"[^>]*>[\\s\\S]*?<img[^>]*src=\"([^\"]+)\"",
    )
    private val lastFmPicture = Regex("https://lastfm(?:-img)?\\.freetls\\.fastly\\.net/i/u/[a-zA-Z0-9]+/([a-zA-Z0-9]+)(?:\\.[a-z]+)?")
    private val lastFmSize = Regex("/i/u/[a-zA-Z0-9]+/")

    private suspend fun lastFmPhotos(artist: String): List<ArtistPhoto> {
        val page = "https://www.last.fm/music/" + ApiHttp.encode(artist.trim()) + "/+images"
        val res = ApiHttp.get(page, timeoutMs = TIMEOUT_MS)
        // Refused or no such artist: the other sources are used, the page is not asked another way
        if (res.status != 200) return emptyList()
        return parseLastFmGallery(res.text, page)
    }

    /** The pictures of a last.fm "+images" page, in full size. */
    internal fun parseLastFmGallery(html: String, page: String): List<ArtistPhoto> = galleryItem.findAll(html)
        .mapNotNull { lastFmPicture.matchEntire(it.groupValues[1]) }
        .filterNot { it.value.contains(PLACEHOLDER) }
        .map { ArtistPhoto(lastFmSize.replace(it.value, "/i/u/ar0/"), LASTFM, page + "/" + it.groupValues[1]) }
        .distinctBy { it.url }
        .take(MAX_PHOTOS)
        .toList()

    /** The grey star Last.fm shows for "no picture". */
    private const val PLACEHOLDER = "2a96cbd8b46e442fc41c2b86b821562f"

    // ── YouTube Music ────────────────────────────────────────────────────────

    private const val YTM_VERSION = "1.20240101.01.00"
    private const val ARTISTS_ONLY = "EgWKAQIgAWoKEAMQBBAJEAoQBQ%3D%3D"

    private suspend fun ytm(endpoint: String, field: String, value: String, params: String = ""): JsonElement? {
        val body = buildJsonObject {
            put("context", buildJsonObject {
                put("client", buildJsonObject {
                    put("clientName", "WEB_REMIX"); put("clientVersion", YTM_VERSION); put("hl", "en"); put("gl", "US")
                })
            })
            put(field, value)
            if (params.isNotEmpty()) put("params", params)
        }
        val res = ApiHttp.postJson(
            ApiHttp.url("music.youtube.com", "/youtubei/v1/$endpoint"),
            body.toString(),
            headers = mapOf("Origin" to "https://music.youtube.com", "Referer" to "https://music.youtube.com/"),
            timeoutMs = TIMEOUT_MS,
        )
        if (res.status != 200) throw IllegalStateException("ytmusic ${res.status}")
        return parseJsonAsync(res.text)
    }

    private suspend fun youtube(artist: String): ArtistAbout? {
        val id = channelOf(ytm("search", "query", artist, ARTISTS_ONLY), artist)
        return if (id.isEmpty()) null else parseYtArtist(ytm("browse", "browseId", id))
    }

    /** Channel id of the first result that has the artist's name. */
    internal fun channelOf(search: JsonElement?, artist: String): String {
        val sections = search.path("contents", "tabbedSearchResultsRenderer", "tabs").asItems().firstOrNull()
            .path("tabRenderer", "content", "sectionListRenderer", "contents").asItems()
        for (section in sections) {
            for (row in section.path("musicShelfRenderer", "contents").asItems().take(5)) {
                val item = row.path("musicResponsiveListItemRenderer")
                val name = runText(
                    item.path("flexColumns").asItems().firstOrNull().path("musicResponsiveListItemFlexColumnRenderer", "text"),
                )
                val id = item.path("navigationEndpoint", "browseEndpoint", "browseId").text()
                if (id.startsWith("UC") && ImageService.sameArtist(artist, name)) return id
            }
        }
        return ""
    }

    private fun runText(el: JsonElement?): String = el.path("runs").asItems().joinToString("") { it.path("text").text() }

    /** The numbers of an artist page of YouTube Music. */
    internal fun parseYtArtist(page: JsonElement?): ArtistAbout {
        val header = page.path("header").asObject()?.values?.firstOrNull()
        val button = header.path("subscriptionButton", "subscribeButtonRenderer")
        val views = page.path("contents", "singleColumnBrowseResultsRenderer", "tabs").asItems().firstOrNull()
            .path("tabRenderer", "content", "sectionListRenderer", "contents").asItems()
            .firstNotNullOfOrNull { s -> runText(s.path("musicDescriptionShelfRenderer", "subheader")).takeIf { it.isNotEmpty() } }
        return ArtistAbout(
            monthlyAudience = audienceCount(runText(header.path("monthlyListenerCount"))),
            subscribers = audienceCount(
                runText(button.path("subscriberCountText")).ifEmpty { runText(button.path("longSubscriberCountText")) },
            ),
            totalViews = audienceCount(views.orEmpty()),
        )
    }

    private val audienceNumber = Regex("(\\d[\\d,]*(?:\\.\\d+)?)\\s*([KMB])?\\b")

    /** "7.46M subscribers" gives 7460000 and "5,432,100 views" 5432100. 0 when there is no number. */
    internal fun audienceCount(text: String): Long {
        val m = audienceNumber.find(text) ?: return 0
        val n = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return 0
        val unit = when (m.groupValues[2]) { "K" -> 1e3; "M" -> 1e6; "B" -> 1e9; else -> 1.0 }
        return kotlin.math.round(n * unit).toLong()
    }
}
