package com.sanobld.laststats.ui.screens.detail

import kotlinx.datetime.toLocalDateTime
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.LocaleManager
import com.sanobld.laststats.core.PreviewPlayer
import com.sanobld.laststats.core.asItems
import com.sanobld.laststats.core.createPreviewPlayer
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.path
import com.sanobld.laststats.core.text
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.remote.TagError
import com.sanobld.laststats.data.remote.TagException
import com.sanobld.laststats.ui.components.M3Overlay
import com.sanobld.laststats.data.remote.ApiHttp
import com.sanobld.laststats.core.sanitizeName
import com.sanobld.laststats.data.model.Album
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Track
import com.sanobld.laststats.data.remote.ArtistTracksService
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.LyricLine
import com.sanobld.laststats.data.remote.LyricsService
import com.sanobld.laststats.data.remote.PreviewLocator
import com.sanobld.laststats.data.remote.PreviewSong
import com.sanobld.laststats.data.remote.linesInPreview
import com.sanobld.laststats.data.remote.MotionArtworkService
import com.sanobld.laststats.data.remote.MotionPrefs
import com.sanobld.laststats.data.remote.ReleasedTrack
import com.sanobld.laststats.data.remote.TranslationService
import com.sanobld.laststats.data.remote.WikiBioService
import com.sanobld.laststats.data.repository.FavoritesRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.domain.MyTrack
import com.sanobld.laststats.domain.MyTracks
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

private val htmlTag = Regex("<[^>]*>")
private val spaces = Regex("[ \\t]+")

/** Plain text of a Last.fm bio: no links, no tags, no "Read more" tail. */
fun cleanBio(raw: String): String {
    if (raw.isBlank()) return ""
    val cut = raw.substringBefore("<a href")
    return sanitizeName(htmlTag.replace(cut, "")).replace(spaces, " ").trim()
}

/** The state of one detail page (artist, album or track). Every field is read by Compose. */
class DetailModel(
    val type: String,
    val startName: String,
    val startArtist: String,
    val service: LastFmService,
    private val scope: CoroutineScope,
) {
    val name: String get() = startName
    val artist: String get() = if (type == "artists") startName else startArtist

    var loadingInfo by mutableStateOf(true)
    var infoImage by mutableStateOf("")
    var bio by mutableStateOf("")
    var bioFromWiki by mutableStateOf(false)
    var wikiUrl by mutableStateOf("")
    var tags by mutableStateOf<List<String>>(emptyList())
    /** The tags this account put itself, as saved on Last.fm (the only ones that can be edited or removed). */
    var myTags by mutableStateOf<List<String>>(emptyList())
    var globalPlays by mutableStateOf(0L)
    var globalListeners by mutableStateOf(0L)
    var album by mutableStateOf("")
    var released by mutableStateOf("")
    var durationSeconds by mutableStateOf(0L)

    var period by mutableStateOf(Period.Overall)
    var loadingUser by mutableStateOf(true)
    var userPlays by mutableStateOf(0)
    var userRank by mutableStateOf(-1)
    /** Another period is being counted: the previous numbers stay on screen meanwhile. */
    var refreshingUser by mutableStateOf(false)
    /** A rank was shown once: its cell stays, so the card does not change shape from a period to another. */
    var hasRank by mutableStateOf(false)
    private var infoUserPlays = 0

    var topTracks by mutableStateOf<List<Track>>(emptyList())
    var recentSongs by mutableStateOf<List<ReleasedTrack>>(emptyList())
    var topAlbums by mutableStateOf<List<Album>>(emptyList())
    var tracklist by mutableStateOf<List<Track>>(emptyList())

    var lyrics by mutableStateOf("")
    var loadingLyrics by mutableStateOf(false)
    var lyricsLoaded by mutableStateOf(false)

    var translated by mutableStateOf("")
    var showTranslated by mutableStateOf(false)
    var translating by mutableStateOf(false)
    var translatedLang by mutableStateOf("")

    var motionUrl by mutableStateOf<String?>(null)
    var motionChecked by mutableStateOf(false)
    var showMotion by mutableStateOf(true)

    var loveBusy by mutableStateOf(false)

    /** True while a tag change is being sent to Last.fm (changes are done one at a time). */
    var tagBusy by mutableStateOf(false)

    /** The person's plays of this item week by week, from the history saved on the device. */
    var trend by mutableStateOf<ItemTrend?>(null)
    /** The songs the person played of this artist or album, over the period chosen on the page. */
    var myTracks by mutableStateOf<List<MyTrack>>(emptyList())
        private set
    private var mineJob: Job? = null
    /** Concerts and festivals of the artist (artist pages only). */
    var events by mutableStateOf<com.sanobld.laststats.data.remote.ArtistEvents?>(null)
    /** Where and when the artist started, from MusicBrainz (artist pages only). */
    /** Upcoming concerts from OpenAgenda, those near the picked town first (null: not loaded). */
    var shows by mutableStateOf<List<com.sanobld.laststats.data.remote.Show>?>(null)
    var concertsReady by mutableStateOf(false)
    var origin by mutableStateOf<com.sanobld.laststats.data.remote.ArtistOrigin?>(null)
    /** Release date, label and genres from Deezer (album and track pages only). */
    var release by mutableStateOf<com.sanobld.laststats.data.remote.ReleaseInfo?>(null)

    /** Photos, audience, latest release and similar artists (artist pages only). */
    var about by mutableStateOf(com.sanobld.laststats.data.remote.ArtistAbout())
    /** Popularity, guests, writers, producers and samples (track pages only). */
    var credits by mutableStateOf(com.sanobld.laststats.data.remote.TrackCredits())

    /** The biography as it is read now: translated or in its own language. */
    val shownBio: String get() = if (showTranslated && translated.isNotEmpty()) translated else bio

    var previewUrl by mutableStateOf<String?>(null)
    var previewLoading by mutableStateOf(false)
    var previewPlaying by mutableStateOf(false)
    var previewFraction by mutableStateOf(0f)
    var previewBuffering by mutableStateOf(false)

    /** The preview was started and has not reached its end (it may be paused). */
    var previewOpen by mutableStateOf(false)
        private set

    /** Tempo of the track in BPM (Deezer's, else read from the preview once played), 0 while unknown. */
    var bpm by mutableStateOf(0)
        private set

    /** Beats of the preview (read from its MP3), so the play button and the vibrations follow the music. */
    internal var previewPulse by mutableStateOf<com.sanobld.laststats.ui.screens.recap.PulseTrack?>(null)
        private set
    private var previewDeezerId = ""
    private var previewSong: PreviewSong? = null

    /** Lyrics heard during the preview, timed from its start. Empty while unknown or not certain. */
    var previewLyrics by mutableStateOf<List<LyricLine>>(emptyList())
        private set
    private var lyricsJob: Job? = null
    private var catalogBpm: Double? = null
    private var pulseJob: Job? = null

    /** The MP3 of the preview, downloaded once for its beats and its lyrics. */
    private var previewBytes: ByteArray? = null
    private val bytesLock = kotlinx.coroutines.sync.Mutex()

    /** Play position of the preview in seconds, -1 when it does not play. */
    val previewPositionSec: Double
        get() {
            val p = player ?: return -1.0
            if (!started || userPaused || p.ended || !p.isPlaying) return -1.0
            return try {
                p.positionMs / 1000.0
            } catch (_: Exception) {
                -1.0
            }
        }

    /** True while the full screen card is open over the page: it keeps playing the preview. */
    var viewerOpen by mutableStateOf(false)
    /** Picture shown by the page, so the card opened before it arrived still gets it. */
    var shownImage by mutableStateOf("")
    private var player: PreviewPlayer? = null
    private var started = false
    private var userPaused = false

    private var userJob: Job? = null

    /** Done once the album of a track is known (or will not be). */
    private val albumKnown = kotlinx.coroutines.CompletableDeferred<Unit>()

    fun start() {
        scope.launch { loadInfo() }
        scope.launch { loadUser() }
        scope.launch { loadMotion() }
        loadTrend()
        loadMine()
        if (type == "artists") {
            scope.launch {
                val today = kotlinx.datetime.Instant.fromEpochSeconds(com.sanobld.laststats.core.nowSeconds())
                    .toLocalDateTime(kotlinx.datetime.TimeZone.currentSystemDefault()).date
                events = com.sanobld.laststats.data.remote.ArtistEventsService.find(name, today = today)
                origin = com.sanobld.laststats.data.remote.ArtistEventsService.originOf(name)
                concertsReady = true
            }
            loadShows()
            scope.launch { loadAbout() }
            scope.launch { topTracks = service.getArtistTopTracks(name, 10) }
            scope.launch { topAlbums = service.getArtistTopAlbums(name, 12) }
            scope.launch { recentSongs = ArtistTracksService.recent(name, 10) }
        }
        if (type == "albums") {
            scope.launch { release = com.sanobld.laststats.data.remote.ReleaseInfoService.album(name, startArtist) }
        }
        if (type == "tracks") {
            scope.launch { release = com.sanobld.laststats.data.remote.ReleaseInfoService.track(name, startArtist) }
            scope.launch { com.sanobld.laststats.data.remote.TrackCreditsService.load(name, startArtist) { credits = it } }
            previewLoading = true
            scope.launch { loadLyrics() }
            scope.launch { fetchPreview() }
        }
    }

    private suspend fun loadAbout() {
        com.sanobld.laststats.data.remote.ArtistAboutService.load(name) { about = it }
        if (about.similar.isNotEmpty()) return
        // Deezer does not know the artist: the similar artists of Last.fm (without pictures, looked up on screen)
        val similar = try {
            service.getSimilarArtists(name, 12)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
        about = about.copy(similar = similar.map { com.sanobld.laststats.data.remote.SimilarArtist(it.name, "") })
    }

    private suspend fun loadInfo() {
        try {
            when (type) {
                "artists" -> {
                    val a = service.getArtistInfo(name)
                    if (a != null) {
                        bio = cleanBio(a.bio)
                        tags = a.tags
                        globalPlays = a.playCount
                        globalListeners = a.listeners
                        infoImage = a.image.real
                        infoUserPlays = a.userPlayCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    }
                    if (tags.isEmpty()) tags = service.getArtistTopTags(name).take(6).map { it.name }
                }
                "albums" -> {
                    val a = service.getAlbumInfo(name, startArtist)
                    if (a != null) {
                        bio = cleanBio(a.bio)
                        tags = a.tags
                        globalPlays = a.playCount
                        globalListeners = a.listeners
                        infoImage = a.image.real
                        tracklist = a.tracks
                        loadMine()
                        released = a.published.substringBefore(',').trim()
                        infoUserPlays = a.userPlayCount.toInt()
                        durationSeconds = a.tracks.sumOf { it.durationSeconds }
                    }
                }
                else -> {
                    val t = service.getTrackInfo(name, startArtist)
                    if (t != null) {
                        bio = cleanBio(t.bio)
                        tags = t.tags
                        globalPlays = t.playCount
                        globalListeners = t.listeners
                        infoImage = t.image.real
                        album = t.album
                        released = t.published.substringBefore(',').trim()
                        durationSeconds = t.durationSeconds
                        infoUserPlays = t.userPlayCount.toInt()
                        if (t.loved) AppContainer.instance.state.addLoved(startArtist, name)
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Missing details stay empty; the page shows what it has.
        }
        albumKnown.complete(Unit)
        try {
            myTags = service.getUserTags(type, name, startArtist)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // No personal tags shown: the popular ones still are.
        }
        // Wikipedia first for artists and albums (Last.fm only when there is no wiki text).
        // Tracks keep Last.fm first and use the wiki only when it has nothing.
        var bioLang = "en"
        if (bio.isEmpty() || type == "artists" || type == "albums") {
            try {
                val w = WikiBioService.find(type, name, startArtist, LocaleManager.code.value)
                if (w != null && w.text.isNotBlank()) {
                    bio = w.text
                    wikiUrl = w.url
                    bioFromWiki = true
                    bioLang = w.lang
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No wiki text: the bio card stays hidden.
            }
        }
        loadingInfo = false
        // Bios are translated on their own into the app language (no tap needed)
        val appLang = LocaleManager.code.value
        if (bio.isNotEmpty() && appLang.isNotEmpty() && !appLang.equals(bioLang, ignoreCase = true)) translateTo(appLang)
        if (!loadingUser && userPlays == 0 && infoUserPlays > 0 && period == Period.Overall) userPlays = infoUserPlays
    }

    private suspend fun loadUser() {
        // Only the first load shows a loader; later ones keep the old numbers until the new ones are there
        refreshingUser = !loadingUser
        val p = period
        // Imported files and the other service add plays the main one does not know. Counted on the device,
        // so shown at once: the service can take many seconds to answer
        val own = try {
            com.sanobld.laststats.data.repository.LibraryRepository.ownItemStats(service, type, name, startArtist, p)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        // Nothing on the device for a new period: keep the old numbers until the service answers, not "—" in between
        if (own != null && (loadingUser || own.plays > 0)) {
            userPlays = maxOf(own.plays, if (p == Period.Overall) infoUserPlays else 0)
            userRank = own.rank
            if (userRank in 1..200) hasRank = true
            loadingUser = false
            refreshingUser = false
        }
        // Capped: for "All time" this can page through a whole library; past 15 s the play count
        // from the item info is shown instead of a loader that never ends.
        var stats = try {
            kotlinx.coroutines.withTimeoutOrNull(15_000) { service.getUserItemStats(type, name, startArtist, p) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (own != null && own.plays >= (stats?.plays ?: 0)) {
            stats = own
        } else if (stats != null && stats.plays == 0 && p == Period.Overall && infoUserPlays > 0) {
            stats = com.sanobld.laststats.data.remote.ItemStats(stats.rank, infoUserPlays)
        }
        userPlays = maxOf(stats?.plays ?: 0, if (p == Period.Overall) infoUserPlays else 0)
        if (userPlays == 0 && type != "artists" && com.sanobld.laststats.core.DataSource.lb) {
            userPlays = try {
                com.sanobld.laststats.data.repository.LibraryRepository.devicePlays(type, name, startArtist, p) ?: 0
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                0
            }
        }
        userRank = stats?.rank ?: -1
        if (userRank in 1..200) hasRank = true
        loadingUser = false
        refreshingUser = false
    }

    fun changePeriod(p: Period) {
        if (p == period) return
        period = p
        userJob?.cancel()
        userJob = scope.launch { loadUser() }
        // The chart under the plays follows the same period
        loadTrend()
        loadMine()
    }

    private fun loadMine() {
        if (type == "tracks") return
        mineJob?.cancel()
        val p = period
        mineJob = scope.launch {
            try {
                val now = com.sanobld.laststats.core.nowSeconds()
                val from = p.days?.let { now - it * 86_400L } ?: 0L
                val records = ScrobblesRepository.playsBetween(from, now + 1)
                val album = name.takeIf { type == "albums" }
                val listed = tracklist.map { it.name }
                val local = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    MyTracks.of(records, artist, album, listed)
                }
                myTracks = local
                if (ScrobblesRepository.historyComplete()) return@launch
                // Years still to download: the service knows the most played songs of the whole account
                val wanted = listed.mapTo(HashSet()) { it.trim().lowercase() }
                val others = service.getTopTracks(p, 1000)
                    .filter { it.artist.equals(artist, ignoreCase = true) && (album == null || it.name.trim().lowercase() in wanted) }
                    .map { it.name to it.playCount.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }
                myTracks = MyTracks.merged(local, others)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // The section stays with what is on the device
            }
        }
    }

    /** Also called again when the town changes. */
    fun loadShows() {
        scope.launch {
            shows = com.sanobld.laststats.data.remote.ConcertService.artist(
                com.sanobld.laststats.AppContainer.instance.settings, name, concertsToday(),
            )
        }
    }

    private var trendJob: Job? = null

    /** Builds the trend chart for the period chosen on the page. A newer choice cancels the older one. */
    private fun loadTrend() {
        trendJob?.cancel()
        val p = period
        trendJob = scope.launch {
            trend = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { ItemTrend.of(type, name, startArtist, p) }
        }
    }

    private suspend fun loadMotion() {
        try {
            val prefs = MotionPrefs.load()
            val master = AppContainer.instance.settings.get(com.sanobld.laststats.data.local.Prefs.motionArtwork) &&
                !com.sanobld.laststats.core.LiteMode.isActive()
            val allowed = master && when (type) {
                "artists" -> prefs.artists
                "albums" -> prefs.albums
                else -> prefs.tracks
            }
            if (allowed) {
                if (type == "tracks") kotlinx.coroutines.withTimeoutOrNull(5_000) { albumKnown.await() }
                motionUrl = when (type) {
                    "artists" -> MotionArtworkService.findArtist(name)
                    "albums" -> MotionArtworkService.find(startArtist, album = name)
                    else -> MotionArtworkService.find(startArtist, album = album, track = name)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            motionUrl = null
        }
        motionChecked = true
    }

    suspend fun loadLyrics() {
        loadingLyrics = true
        lyrics = try {
            LyricsService.getLyrics(startArtist, name)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ""
        }
        loadingLyrics = false
        lyricsLoaded = true
    }

    fun toggleTranslate() {
        if (showTranslated) {
            showTranslated = false
            return
        }
        translateTo(LocaleManager.code.value)
    }

    fun translateTo(lang: String) {
        if (bio.isEmpty() || translating) return
        if (translatedLang == lang && translated.isNotEmpty()) {
            showTranslated = true
            return
        }
        scope.launch {
            translating = true
            val r = TranslationService.translate(bio, lang)
            if (r.isNotEmpty()) {
                translated = r
                translatedLang = lang
                showTranslated = true
            }
            translating = false
        }
    }

    /** Loves or unloves the track. Returns false when Last.fm refused it. */
    fun toggleLove(currentlyLoved: Boolean, done: (Boolean) -> Unit) {
        if (loveBusy) return
        loveBusy = true
        scope.launch {
            val ok = FavoritesRepository.setLoved(service, startArtist, name, !currentlyLoved)
            loveBusy = false
            done(ok)
        }
    }

    // ── Tags: add, edit and remove through the Last.fm API ───────────────────

    /** Adds one tag to this track, album or artist. */
    fun addTag(raw: String) = changeTag(oldTag = null, rawNew = raw)

    /** Removes [tag] from this track, album or artist. */
    fun removeTag(tag: String) = changeTag(oldTag = tag, rawNew = null)

    /** Renames [oldTag]: the old tag is removed, then the new one is added. */
    fun editTag(oldTag: String, rawNew: String) = changeTag(oldTag = oldTag, rawNew = rawNew)

    private fun tagErrorText(e: Exception): String = when ((e as? TagException)?.reason) {
        TagError.NoSession -> tx("tag_err_session")
        TagError.NoSecret -> tx("tag_err_secret")
        TagError.Unsupported -> tx("tag_err_unsupported")
        null -> tx("tag_err_generic", mapOf("msg" to (e.message ?: "")))
    }

    /**
     * Shared by add, edit and remove. The list on screen changes at once; if Last.fm refuses
     * (no session, missing secret, network...) it goes back to what it was and an error toast is shown.
     */
    private fun changeTag(oldTag: String?, rawNew: String?) {
        if (tagBusy) return
        val oldClean = oldTag?.let { service.cleanTag(it) }
        val newClean = rawNew?.let { service.cleanTag(it) }
        if (rawNew != null && newClean.isNullOrEmpty()) return
        // Edit without any change: nothing to send
        if (oldClean != null && newClean != null && oldClean == newClean) return
        if (newClean != null && myTags.any { it.equals(newClean, ignoreCase = true) && !it.equals(oldClean, ignoreCase = true) }) {
            M3Overlay.toast(tx("tag_exists"))
            return
        }
        // Checked before touching the screen: the person gets the reason, not a flicker.
        service.tagBlocker()?.let {
            M3Overlay.toast(tagErrorText(TagException(it)))
            return
        }
        val before = myTags
        myTags = when {
            oldClean != null && newClean != null -> before.map { if (it.equals(oldClean, ignoreCase = true)) newClean else it }
            oldClean != null -> before.filterNot { it.equals(oldClean, ignoreCase = true) }
            else -> before + newClean!!
        }
        tagBusy = true
        scope.launch {
            try {
                if (oldClean != null) service.removeTag(type, name, startArtist, oldClean)
                if (newClean != null) {
                    try {
                        service.addTags(type, name, startArtist, listOf(newClean))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Edit: the old tag is already gone on Last.fm, so put it back (best effort).
                        if (oldClean != null) runCatching { service.addTags(type, name, startArtist, listOf(oldClean)) }
                        throw e
                    }
                }
                confirmTags(oldClean, newClean)
                M3Overlay.toast(
                    tx(
                        when {
                            oldClean != null && newClean != null -> "tag_edited"
                            oldClean != null -> "tag_removed"
                            else -> "tag_added"
                        },
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                myTags = before
                M3Overlay.toast(tagErrorText(e))
            } finally {
                tagBusy = false
            }
        }
    }

    /**
     * Reads the tags back from Last.fm after a change, so the page shows what is really saved there. Last.fm can
     * take a moment to show a change: when its list does not have it yet, it is asked once more, and if it still
     * lags, the list on screen (already changed) is kept.
     */
    private suspend fun confirmTags(oldClean: String?, newClean: String?) {
        repeat(2) { attempt ->
            if (attempt > 0) kotlinx.coroutines.delay(1_500)
            val server = try {
                service.getUserTags(type, name, startArtist)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                return
            }
            val hasNew = newClean == null || server.any { it.equals(newClean, ignoreCase = true) }
            val oldGone = oldClean == null || oldClean.equals(newClean, ignoreCase = true) ||
                server.none { it.equals(oldClean, ignoreCase = true) }
            if (hasNew && oldGone) {
                myTags = server
                return
            }
        }
    }

    /** Looks for a 30 second preview on Deezer. */
    private suspend fun fetchPreview() {
        try {
            // Strict search first (artist and title fields), then a plain one. Only a result whose artist
            // and title match is played: never a different song that merely has a preview.
            val queries = listOf("artist:\"$startArtist\" track:\"$name\"", "$name $startArtist")
            for (q in queries) {
                val url = ApiHttp.url("api.deezer.com", "/search", mapOf("q" to q, "limit" to "10"))
                val res = ApiHttp.get(url, timeoutMs = 6_000)
                if (res.status != 200) continue
                val hit = parseJson(res.text).path("data").asItems().firstOrNull { t ->
                    t.path("preview").text().isNotEmpty() &&
                        previewMatches(t.path("artist", "name").text(), startArtist) &&
                        previewMatches(t.path("title").text(), name)
                }
                val link = hit?.path("preview").text()
                if (!link.isNullOrEmpty()) {
                    previewUrl = link
                    previewDeezerId = hit?.path("id").text().orEmpty()
                    previewSong = PreviewSong(link, hit?.path("isrc").text(), hit?.path("duration").text().toIntOrNull() ?: 0)
                    // The tempo is shown with the facts of the track (one small call, kept 90 days)
                    scope.launch {
                        catalogBpm = com.sanobld.laststats.data.remote.TrackTempo.bpm(previewDeezerId)
                        catalogBpm?.let { b -> if (bpm == 0) bpm = kotlin.math.round(b).toInt() }
                    }
                    break
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // No preview: the play button stays hidden.
        }
        previewLoading = false
    }

    private fun previewKey(s: String): String =
        s.lowercase().substringBefore(" (").substringBefore(" - ").substringBefore(" feat").filter { it.isLetterOrDigit() }

    /** Loose match: case, accents of punctuation, "(Remastered)" or "feat." tails do not matter. */
    private fun previewMatches(found: String, wanted: String): Boolean {
        val a = previewKey(found)
        val b = previewKey(wanted)
        if (a.isEmpty() || b.isEmpty()) return false
        return a == b || a.contains(b) || b.contains(a)
    }

    fun togglePreview() {
        val url = previewUrl ?: return
        val p = player ?: createPreviewPlayer().also { player = it }
        if (started && !p.ended && !userPaused) {
            p.pause()
            userPaused = true
        } else if (started && !p.ended) {
            p.resume()
            userPaused = false
        } else {
            p.load(url)
            started = true
            userPaused = false
            loadPulse(url)
            loadPreviewLyrics()
        }
        previewPlaying = !userPaused
        previewOpen = true
    }

    private suspend fun previewMp3(url: String): ByteArray? = bytesLock.withLock {
        previewBytes ?: ApiHttp.get(url, timeoutMs = 10_000).takeIf { it.status == 200 && it.bytes.size > 4096 }
            ?.bytes?.also { previewBytes = it }
    }

    /** Finds which part of the song the preview plays, then keeps the lyrics of that part. */
    private fun loadPreviewLyrics() {
        val song = previewSong ?: return
        if (!AppContainer.instance.settings.get(com.sanobld.laststats.data.local.Prefs.previewLyrics)) return
        if (previewLyrics.isNotEmpty() || lyricsJob?.isActive == true) return
        lyricsJob = scope.launch {
            try {
                // Lyrics first: without them there is no need to look for the position
                val lines = LyricsService.getSynced(startArtist, name, song.durationSec)
                if (lines.isEmpty()) return@launch
                val start = PreviewLocator.startOf(song, previewMp3(song.url)) ?: return@launch
                previewLyrics = linesInPreview(lines, start)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No synced lyrics: the page keeps its plain lyrics card.
            }
        }
    }

    /** Reads the beats of the preview once (a second, small download of the same 30 s MP3). */
    private fun loadPulse(url: String) {
        if (previewPulse != null || pulseJob?.isActive == true) return
        // Battery saver: no second download, so no beat (the preview still plays)
        if (com.sanobld.laststats.AppContainer.instance.state.ecoModeActive.value) return
        pulseJob = scope.launch {
            try {
                val mp3 = previewMp3(url) ?: return@launch
                val track = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    com.sanobld.laststats.ui.screens.recap.analyzeMp3Pulse(mp3)
                } ?: return@launch
                val catalog = catalogBpm ?: com.sanobld.laststats.data.remote.TrackTempo.bpm(previewDeezerId)
                val refined = if (catalog != null) track.withCatalogTempo(catalog) else track
                // The button booms right away, the vibrations join once the sound is analysed
                previewPulse = refined
                if (bpm == 0 && refined.shownBpm > 0) bpm = refined.shownBpm
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { refined.withHaptics(mp3) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No beats: the button keeps its plain animation.
            }
        }
    }

    /** Called about five times a second while the page is open: copies the player state into the UI state. */
    fun pollPreview() {
        val p = player ?: return
        val d = p.durationMs
        previewFraction = if (d > 0) (p.positionMs.toFloat() / d).coerceIn(0f, 1f) else 0f
        previewBuffering = started && !userPaused && !p.isPlaying && !p.ended
        previewPlaying = started && !userPaused && !p.ended
        previewOpen = started && !p.ended
        if (p.ended) previewFraction = 0f
        if (p.failed) {
            p.release()
            player = null
            started = false
            previewUrl = null
            previewPlaying = false
            previewBuffering = false
            previewOpen = false
        }
    }

    fun releasePreview() {
        player?.release()
        player = null
        started = false
        previewPlaying = false
        previewBuffering = false
        previewOpen = false
    }
}
