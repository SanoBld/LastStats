package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.parseJsonAsync
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.local.StringPref
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** The town the person picked: no GPS, no location permission. */
data class ConcertCity(val name: String, val lat: Double, val lon: Double, val country: String, val countryName: String = "") {
    val label: String get() = if (country.length != 2) name else "$name ($country)"
}

@Serializable
/** One upcoming concert. [km] is the distance to the picked town, null without a town or a venue position. */
data class Show(
    val id: String,
    /** The artist looked up, empty in a search or a nearby list. */
    val artist: String,
    val name: String,
    val date: LocalDate,
    /** "20:00" at the venue, empty when unknown. */
    val time: String,
    val venue: String,
    val address: String,
    val city: String,
    val summary: String,
    val description: String,
    val price: String,
    val image: String,
    /** Booking link given by the organiser, empty when there is none. */
    val ticketUrl: String,
    val pageUrl: String,
    val lat: Double?,
    val lon: Double?,
    val soldOut: Boolean,
    val cancelled: Boolean,
    val postponed: Boolean,
    val km: Int? = null,
    /** The position is the middle of the town, not the venue. */
    val approx: Boolean = false,
    /** The organiser's description with its formatting, empty when the source gave none. */
    val html: String = "",
    /** ISO code given by OpenAgenda, empty otherwise. */
    val countryCode: String = "",
) {
    /** Country in English as far as the source tells, empty when unknown. */
    val country: String
        get() {
            if (countryCode == "FR") return "France"
            val last = city.substringAfterLast(',', "").trim()
            // "Orchard Park, NY": a two letter state means the United States
            return if (last.length == 2) "United States" else last
        }

    val near: Boolean get() = km != null && km <= ConcertService.NEAR_KM
}

/** Near the town first, then the others; soonest first in both. */
fun List<Show>.nearFirst(): List<Show> = sortedWith(compareBy<Show>({ !it.near }, { it.date }))

/** A page of a search: [next] is where the following page starts, null at the end. */
class ShowPage(val shows: List<Show>, val next: Int?)

/**
 * Concerts without any key or account: an artist's dates worldwide from YouTube ([YouTubeConcerts]), and the
 * public events of OpenAgenda (open data by Opendatasoft, Licence Ouverte, mostly France) for details,
 * searches and "around me". Town positions come from Open-Meteo geocoding.
 */
object ConcertService {
    const val NEAR_KM = 150
    private const val HERE = "@"
    private const val TIMEOUT_MS = 12_000L
    private const val MIN_FANS = 500
    const val AGENDA_BATCH = 20
    private const val AGENDA_PAGES = 3
    private val listSerializer = ListSerializer(Show.serializer())
    private const val PAGE = 100
    private const val HOST = "public.opendatasoft.com"
    private const val PATH = "/api/explore/v2.1/catalog/datasets/evenements-publics-openagenda/records"
    private const val FIELDS = "uid,title_fr,description_fr,longdescription_fr,conditions_fr,keywords_fr,image,originalimage," +
        "timings,status,registration,canonicalurl,location_name,location_address,location_city,location_coordinates,location_countrycode"

    /** Words that make an event a music one, asked to the server. */
    private val MUSIC = listOf("concert", "festival", "tournée", "musique")
        .joinToString(" or ", "(", ")") { "search(title_fr, \"$it\") or search(description_fr, \"$it\") or search(keywords_fr, \"$it\")" }

    /** Words that say there is music on stage. */
    private val sounds = listOf(
        "concert", "concerts", "album", "albums", "chanteur", "chanteuse", "chanson", "chansons",
        "musicien", "musiciens", "orchestre", "symphonique", "symphonic", "symphony", "philharmonique", "recital",
        "chorale", "gospel", "rappeur", "rappeuse", "rap", "rock", "jazz", "metal", "punk", "reggae", "tribute",
    )

    /** Too common alone (a play "with music", a theatre "group"): two of them are needed. */
    private val hints = listOf("musique", "music", "groupe", "live", "chante", "dj", "electro", "ep", "scene", "tour")

    /** Words of the other shows that agendas file next to concerts: comedy, plays, magic, children's tales. */
    private val otherShows = listOf(
        "humoriste", "humour", "one man show", "one woman show", "seul en scene", "stand up", "standup", "comedy", "comedie",
        "piece de theatre", "genre theatre", "theatre comedie", "magie", "magicien", "hypnose", "mentaliste", "marionnette",
        "marionnettes", "conte", "contes", "don du sang", "conference", "exposition", "cirque", "sketch", "sketches",
    )

    /** False for a comedy, a play or anything else without music. */
    fun isConcert(title: String, summary: String, keywords: String, description: String): Boolean {
        val head = " ${words(title)} "
        val text = " ${words("$title $summary $keywords ${description.take(2000)}")} ".replace(" comedie musicale ", " musique ")
        if (sounds.none { " $it " in text } && hints.count { " $it " in text } < 2) return false
        return " concert " in head || otherShows.none { " $it " in text }
    }

    private val tour = Regex("\\s*([-–—,:]\\s*|\\(\\s*)(en )?tourn[ée]e\\s*\\)?\\s*$", RegexOption.IGNORE_CASE)

    /** "Zazie - Tournée" is the concert of Zazie. */
    internal fun cleanName(title: String): String = title.replace(tour, "").replace(Regex("\\s*\\(\\s*tourn[ée]e\\s*\\)\\s*", RegexOption.IGNORE_CASE), " ").trim().ifEmpty { title }

    private val cityPref = StringPref("ls_concert_city") // name|lat|lon|country

    fun city(settings: SettingsStore): ConcertCity? {
        val p = settings.get(cityPref).split('|')
        if (p.size != 4) return null
        return ConcertCity(p[0], p[1].toDoubleOrNull() ?: return null, p[2].toDoubleOrNull() ?: return null, p[3])
    }

    fun setCity(settings: SettingsStore, c: ConcertCity) =
        settings.put(cityPref, listOf(c.name.replace("|", " "), c.lat, c.lon, c.country).joinToString("|"))

    private val artists = HashMap<String, List<Show>>()
    private val known = HashMap<String, Show>()

    /** A show already listed, for its own page. */
    fun byId(id: String): Show? = known[id]

    private fun quoted(s: String): String = s.replace("\\", " ").replace("\"", " ").trim()

    private suspend fun fetch(where: String, today: LocalDate, offset: Int, limit: Int, artist: String): Pair<Int, List<Show>>? = try {
        val url = ApiHttp.url(
            HOST, PATH,
            mapOf("where" to where, "order_by" to "firstdate_begin", "limit" to "$limit", "offset" to "$offset", "select" to FIELDS),
        )
        val res = ApiHttp.get(url, timeoutMs = TIMEOUT_MS)
        if (res.status != 200) null else parseJsonAsync(res.text).asObject()?.let { read(it, today, artist) }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Total count on the server and the shows of this answer. */
    internal fun read(root: JsonObject, today: LocalDate, artist: String): Pair<Int, List<Show>> {
        val total = root["total_count"].text().toIntOrNull() ?: 0
        val shows = root["results"].asArray()?.mapNotNull { show(it.asObject() ?: return@mapNotNull null, today, artist) }.orEmpty()
        shows.forEach { known[it.id] = it }
        return total to shows
    }

    /** Some fields come as JSON written inside a string. */
    private fun unwrap(e: JsonElement?): JsonElement? {
        val t = e.text()
        return if (t.startsWith("[") || t.startsWith("{")) parseJson(t) else e
    }

    private val tags = Regex("<[^>]*>")

    private fun plain(html: String): String = html
        .replace("</p>", "\n").replace("<br>", "\n").replace("<br />", "\n")
        .replace(tags, "")
        .replace("&nbsp;", " ").replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
        .replace(Regex("\n\\s*\n+"), "\n\n").trim()

    private fun show(o: JsonObject, today: LocalDate, artist: String): Show? {
        // A tour sheet can hold several dates: the next one counts
        val next = unwrap(o["timings"]).asArray()?.mapNotNull { it.asObject()?.get("begin").text().takeIf { b -> b.length >= 16 } }
            ?.sorted()?.firstOrNull { (runCatching { LocalDate.parse(it.take(10)) }.getOrNull() ?: return@firstOrNull false) >= today }
            ?: return null
        val title = o["title_fr"].text()
        // An artist's own dates are already checked by isBy
        if (artist.isEmpty() && !isConcert(title, o["description_fr"].text(), o["keywords_fr"].text(), plain(o["longdescription_fr"].text()))) return null
        val status = unwrap(o["status"]).asObject()?.get("id").text()
        val links = unwrap(o["registration"]).asArray()?.mapNotNull { it.asObject() }.orEmpty()
        val pos = unwrap(o["location_coordinates"]).asObject()
        return Show(
            id = o["uid"].text(),
            artist = artist,
            name = cleanName(title),
            date = LocalDate.parse(next.take(10)),
            time = next.substring(11, 16),
            venue = o["location_name"].text(),
            address = o["location_address"].text(),
            city = o["location_city"].text(),
            summary = o["description_fr"].text(),
            description = plain(o["longdescription_fr"].text()),
            price = o["conditions_fr"].text(),
            image = o["originalimage"].text().takeIf { it.startsWith("http") } ?: o["image"].text(),
            ticketUrl = links.firstOrNull { it["type"].text() == "link" }?.get("value").text().takeIf { it.startsWith("http") }.orEmpty(),
            pageUrl = o["canonicalurl"].text(),
            lat = pos?.get("lat").text().toDoubleOrNull(),
            lon = pos?.get("lon").text().toDoubleOrNull(),
            soldOut = status == "5",
            postponed = status == "4",
            cancelled = status == "6",
            html = o["longdescription_fr"].text(),
            countryCode = o["location_countrycode"].text(),
        )
    }

    /** Adds the distance to the picked town. */
    fun withDistance(settings: SettingsStore, list: List<Show>): List<Show> {
        val town = city(settings)
        return list.map { s ->
            s.copy(km = if (town != null && s.lat != null && s.lon != null) distanceKm(town.lat, town.lon, s.lat, s.lon) else null)
        }
    }

    /** The same concert is often listed by several agendas: one is kept, the one with a booking link. */
    private fun unique(list: List<Show>, key: (Show) -> String): List<Show> =
        list.groupBy(key).values.map { same -> same.firstOrNull { it.ticketUrl.isNotEmpty() } ?: same.first() }

    /** "JULIEN CLERC" and "Julien Clerc - Une Vie" at the same time in the same town: one concert. */
    private fun sameConcert(list: List<Show>): List<Show> {
        val kept = ArrayList<Show>()
        for (show in list) {
            val k = key(show.name)
            val double = kept.any {
                it.date == show.date && it.time == show.time && key(it.city) == key(show.city) &&
                    (key(it.name).startsWith(k) || k.startsWith(key(it.name)))
            }
            if (!double) kept.add(show)
        }
        return kept
    }

    /**
     * Concerts matching [query] (artist, venue, festival; empty: all) within [km] of [town]
     * (null town or 0: anywhere). Soonest first. Null on network trouble.
     */
    suspend fun search(query: String, town: ConcertCity?, km: Int, today: LocalDate, offset: Int, from: LocalDate? = null, to: LocalDate? = null): ShowPage? {
        val q = quoted(query)
        val where = buildList {
            add(MUSIC)
            val first = if (from != null && from > today) from else today
            if (to != null) add("firstdate_begin < date'${to.plus(DatePeriod(days = 1))}'")
            if (q.isNotEmpty()) {
                add("search(\"$q\")")
                add("lastdate_begin >= date'$first'")
            } else {
                add("firstdate_begin >= date'$first'")
            }
            if (town != null && km > 0) add("within_distance(location_coordinates, geom'POINT(${town.lon} ${town.lat})', ${km}km)")
        }.joinToString(" and ")
        val (total, shows) = fetch(where, if (from != null && from > today) from else today, offset, PAGE, "") ?: return null
        val list = sameConcert(unique(shows.sortedBy { s -> s.name.none { it.isLowerCase() } }) { key(it.name) + it.date + key(it.city) })
            .sortedWith(compareBy({ it.date }, { it.time }))
        return ShowPage(list, (offset + PAGE).takeIf { it < total && it < 9_900 })
    }

    /** Upcoming concerts of one artist worldwide, those near the town first. Null on network trouble. */
    suspend fun artist(settings: SettingsStore, artist: String, today: LocalDate): List<Show>? {
        val k = key(artist)
        val q = quoted(artist)
        if (k.isEmpty() || q.isEmpty()) return emptyList()
        val all = artists[k] ?: run {
            val open = fetch("search(title_fr, \"$q\") and lastdate_begin >= date'$today'", today, 0, 100, artist)
                ?.second?.filter { isBy(it, artist) }
            val world = world(artist, today, quick = false)
            if (open == null && world == null) return null
            val merged = merge(unique(open.orEmpty()) { it.date.toString() }, world.orEmpty())
            merged.forEach { known[it.id] = it }
            // YouTube sometimes leaves the list out: only a full answer is kept, else the next visit asks again
            if (open != null && !world.isNullOrEmpty()) artists[k] = merged
            merged
        }
        return locate(settings, all.filter { it.date >= today }).nearFirst()
    }

    private val agendas = HashMap<String, List<Show>>()

    /**
     * The French agendas asked about many artists at once: one request for [AGENDA_BATCH] names, so that the
     * whole library can be looked up for little data. Null on network trouble.
     */
    suspend fun agenda(names: List<String>, today: LocalDate): List<Show>? {
        val asked = names.filter { key(it).length > 1 && quoted(it).isNotEmpty() }
        if (asked.isEmpty()) return emptyList()
        val cacheKey = "concerts_agenda:$today:" + asked.joinToString("|")
        agendas[cacheKey]?.let { return it }
        DataCache.getAs(cacheKey, listSerializer)?.let { kept -> kept.forEach { known[it.id] = it }; return kept }
        val where = asked.joinToString(" or ", "(", ")") { "search(title_fr, \"${quoted(it)}\")" } +
            " and " + MUSIC + " and lastdate_begin >= date'$today'"
        val events = ArrayList<Show>()
        var offset = 0
        while (offset < AGENDA_PAGES * 100) {
            // The artist is not known yet: isBy sorts the answers below
            val (total, shows) = fetch(where, today, offset, 100, asked.first()) ?: return null
            events.addAll(shows)
            offset += 100
            if (offset >= total) break
        }
        val titles = events.map { it to " ${words(it.name)} " }
        val out = asked.flatMap { name ->
            val want = " ${words(name)} "
            // One artist plays in one place a day: sheets of several ticket sellers are one concert
            val own = titles.filter { want in it.second && isBy(it.first, name) }.map { it.first.copy(artist = name) }
            unique(own.sortedBy { s -> s.name.none { it.isLowerCase() } }) { it.date.toString() }
        }
        out.forEach { known[it.id] = it }
        agendas[cacheKey] = out
        DataCache.setAs(cacheKey, listSerializer, out)
        return out
    }

    private val nothing = HashSet<String>()

    /**
     * The dates of one artist anywhere in the world, kept for a day. [quick] asks YouTube fewer times, for
     * long lists; an empty quick answer is not trusted by the artist's own page. Null on network trouble.
     */
    suspend fun world(artist: String, today: LocalDate, quick: Boolean): List<Show>? {
        val cacheKey = "concerts_world:" + key(artist)
        if (quick && cacheKey in nothing) return emptyList()
        DataCache.getAs(cacheKey, listSerializer)
            ?.takeIf { quick || it.isNotEmpty() }
            ?.let { kept -> return kept.filter { it.date >= today }.onEach { known[it.id] = it } }
        val found = try {
            YouTubeConcerts.find(artist, today, quick)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return null
        }
        found.forEach { known[it.id] = it }
        // YouTube sometimes leaves the list out: "nothing" is only remembered until the app closes
        if (found.isEmpty()) nothing.add(cacheKey) else DataCache.setAs(cacheKey, listSerializer, found)
        return found
    }

    /** French agendas and worldwide dates of the same artists, one concert per artist and day. */
    fun combine(open: List<Show>, world: List<Show>): List<Show> =
        open.groupBy { it.artist }.let { byArtist ->
            val other = world.groupBy { it.artist }
            (byArtist.keys + other.keys).flatMap { merge(byArtist[it].orEmpty(), other[it].orEmpty()) }
        }

    /** Same day, one concert: the OpenAgenda sheet says more, the YouTube one may have the booking link. */
    private fun merge(open: List<Show>, world: List<Show>): List<Show> {
        val byDay = open.associateBy { it.date }
        val extra = world.associateBy { it.date }
        return open.map { s -> if (s.ticketUrl.isEmpty()) s.copy(ticketUrl = extra[s.date]?.ticketUrl.orEmpty()) else s } +
            world.filter { it.date !in byDay }
    }

    private val towns = HashMap<String, Pair<Double, Double>?>()

    /** Position of "Lyon" or "Lisboa, Portugal", null when unknown. */
    private suspend fun position(town: String): Pair<Double, Double>? {
        if (town in towns) return towns[town]
        val kept = "concerts_town:$town"
        DataCache.getAs(kept, ListSerializer(Double.serializer()))?.takeIf { it.size == 2 }?.let { return (it[0] to it[1]).also { p -> towns[town] = p } }
        val name = town.substringBefore(',').trim()
        var country = town.substringAfterLast(',', "").trim()
        // "Orchard Park, NY": a two letter state means the United States
        if (country.length == 2) country = "United States"
        val found = searchCity(name, "en", 20) ?: return null
        // A town of another country is worse than no distance
        val hit = if (country.isEmpty()) found.firstOrNull() else found.firstOrNull { it.countryName.equals(country, ignoreCase = true) }
        return hit?.let { it.lat to it.lon }.also { p ->
            towns[town] = p
            if (p != null) DataCache.setAs(kept, ListSerializer(Double.serializer()), listOf(p.first, p.second))
        }
    }

    /** True when the saved town is the device's own position: it is asked again on the next visit. */
    fun isHere(town: ConcertCity?): Boolean = town?.country == HERE

    /** Saves the device position, rounded to about a kilometre before it is kept or sent anywhere. */
    fun setHere(settings: SettingsStore, name: String, lat: Double, lon: Double): ConcertCity {
        val town = ConcertCity(name, (lat * 100).roundToInt() / 100.0, (lon * 100).roundToInt() / 100.0, HERE)
        setCity(settings, town)
        return town
    }

    /** A show with a position, from its town when the source gave none. */
    suspend fun placed(show: Show): Show =
        if (show.lat != null || show.city.isEmpty()) show
        else position(show.city)?.let { show.copy(lat = it.first, lon = it.second, approx = true) } ?: show

    /** Distances to the picked town, looking up the venue town when the source gave no position. */
    suspend fun locate(settings: SettingsStore, list: List<Show>): List<Show> {
        if (city(settings) == null) return list.map { it.copy(km = null) }
        coroutineScope {
            for (group in list.filter { it.lat == null && it.city.isNotEmpty() && it.city !in towns }.map { it.city }.distinct().chunked(4)) {
                group.map { async { position(it) } }.awaitAll()
            }
        }
        val placed = list.map { s ->
            if (s.lat != null || s.city.isEmpty()) s else towns[s.city]?.let { s.copy(lat = it.first, lon = it.second, approx = true) } ?: s
        }
        return withDistance(settings, placed).onEach { known[it.id] = it }
    }

    /** Who plays: the searched artist, or the first part of the event's name. */
    fun headliner(show: Show): String = show.artist.ifEmpty { show.name.split(separators).first().trim() }

    private val photos = HashMap<String, String>()

    /** A large picture of [name] from Deezer, empty when no well known artist has exactly that name. */
    suspend fun photo(name: String): String {
        val k = key(name)
        if (k.length < 2) return ""
        photos[k]?.let { return it }
        val found = try {
            val res = ApiHttp.get(ApiHttp.url("api.deezer.com", "/search/artist", mapOf("q" to name, "limit" to "10")), timeoutMs = TIMEOUT_MS)
            if (res.status != 200) return ""
            val list = parseJsonAsync(res.text).asObject()?.get("data").asArray() ?: return ""
            list.mapNotNull { it.asObject() }
                .filter { key(it["name"].text()) == k && (it["nb_fan"].text().toIntOrNull() ?: 0) >= MIN_FANS }
                .maxByOrNull { it["nb_fan"].text().toIntOrNull() ?: 0 }
                ?.let { it["picture_xl"].text().ifEmpty { it["picture_big"].text() } }
                // Deezer's grey silhouette
                ?.takeUnless { "/artist//" in it }.orEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return ""
        }
        photos[k] = found
        return found
    }

    /** Lower case, no accents, words separated by one space. */
    private fun words(s: String): String = buildString {
        for (c in s.lowercase()) {
            val plain = when (c) {
                'à', 'â', 'ä', 'á' -> 'a'
                'é', 'è', 'ê', 'ë' -> 'e'
                'î', 'ï', 'í' -> 'i'
                'ô', 'ö', 'ó' -> 'o'
                'ù', 'û', 'ü', 'ú' -> 'u'
                'ç' -> 'c'
                else -> c
            }
            if (plain.isLetterOrDigit()) append(plain) else if (isNotEmpty() && last() != ' ') append(' ')
        }
    }.trim()

    private fun key(s: String): String = words(s).replace(" ", "")

    private val separators = Regex("\\s[-–—]\\s|\\s?[:|/+•,(]\\s?|\\)")
    private val filler = setOf("en", "concert", "tour", "tournee", "live", "le", "la", "arena", "stadium", "nouveau", "nouvel", "album")
    private val tribute = listOf("tribute", "hommage", "immersif", "cover", "reprises", "chante ", "musee", "exposition")
    /** Words beside an artist's name that give away a show about them. */
    private val homage = listOf(
        "show", "experience", "music of", "story", "legacy", "legend", "legends", "australian", "best of", "years of",
        "symphonic", "symphonique", "plays", "performed by",
    )
    private val musical = listOf("concert", "musique", "tournee", "tour", "festival", "live", "rap", "pop", "rock", "chanson", "scene")

    /**
     * True when the event is a concert of [artist]. A title search also finds museums ("Muse") and
     * tribute bands, so the name has to stand on its own in one part of the title.
     */
    fun isBy(show: Show, artist: String): Boolean {
        val want = words(artist)
        if (want.isEmpty()) return false
        val title = words(show.name)
        if (tribute.any { it in "$title " && it.trim() !in want }) return false
        val alone = show.name.split(separators).any { part ->
            val w = words(part)
            w == want || w.split(' ').filter { it !in filler && !(it.length == 4 && it.toIntOrNull() != null) }.joinToString(" ") == want
        }
        if (!alone) {
            // A longer name found inside a sentence: "The Australian Pink Floyd Show" is not Pink Floyd
            if (' ' !in want || !" $title ".contains(" $want ")) return false
            val around = " $title ".replace(" $want ", " ")
            if (homage.any { " $it " in around }) return false
            val about = " ${words(show.summary + " " + show.description.take(1500))} "
            if (listOf("tribute", "hommage", "cover band").any { " $it " in about }) return false
        }
        val text = words(show.name + " " + show.summary + " " + show.description.take(600))
        return musical.any { " $text ".contains(" $it ") } || show.ticketUrl.isNotEmpty()
    }

    /** Towns matching [query], null on network trouble. */
    suspend fun searchCity(query: String, lang: String, count: Int = 5): List<ConcertCity>? = try {
        val url = ApiHttp.url("geocoding-api.open-meteo.com", "/v1/search", mapOf("name" to query.trim(), "count" to "$count", "language" to lang))
        val res = ApiHttp.get(url, timeoutMs = TIMEOUT_MS)
        if (res.status != 200) null else parseJsonAsync(res.text).asObject()?.let { root ->
            root["results"].asArray()?.mapNotNull { item ->
                val o = item.asObject() ?: return@mapNotNull null
                ConcertCity(
                    name = o["name"].text(),
                    lat = o["latitude"].text().toDoubleOrNull() ?: return@mapNotNull null,
                    lon = o["longitude"].text().toDoubleOrNull() ?: return@mapNotNull null,
                    country = o["country_code"].text(),
                    countryName = o["country"].text(),
                )
            }.orEmpty()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Great circle distance (haversine). */
    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Int {
        fun rad(d: Double) = d * PI / 180.0
        val a = sin(rad(lat2 - lat1) / 2).pow(2) + cos(rad(lat1)) * cos(rad(lat2)) * sin(rad(lon2 - lon1) / 2).pow(2)
        return (2 * 6371.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))).roundToInt()
    }
}
