package com.sanobld.laststats.domain

import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.FriendsLibraryStore
import com.sanobld.laststats.data.model.LibraryItem
import com.sanobld.laststats.data.model.Period
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.model.SharedMatch
import com.sanobld.laststats.data.model.Tag
import com.sanobld.laststats.data.model.TasteAnalysis
import com.sanobld.laststats.data.model.UserProfile
import com.sanobld.laststats.data.remote.LastFmService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the compatibility screen shows. */
data class TasteCompareResult(
    val isSelf: Boolean,
    val myAvatar: String,
    val theirAvatar: String,
    val analysis: TasteAnalysis,
    /** True for a real comparison between two people (counts for the "comparisons" achievement). */
    val countsAsComparison: Boolean,
    /** Names the people chose on their profile (the user name when they have none). */
    val myName: String = "",
    val theirName: String = "",
)

/**
 * Gathers the data for the compatibility screen and runs [TasteCompat].
 *
 * My side comes from the full local history when it is there, from my top 200 lists when it is not.
 * Their side comes from the synced friend library when there is one, from their top 200 lists when there is not.
 * A background sync of the friend library is started so the next comparison can use the full library.
 * Network errors on the main lists are thrown (the screen shows its error state); the avatars and the genre signal
 * are optional and never make the comparison fail.
 */
object TasteCompareLoader {
    private const val TOP = 200
    private const val SELF_ARTISTS = 16
    private const val GENRE_ARTISTS = 12

    private suspend fun profileOf(block: suspend () -> UserProfile?): UserProfile? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /**
     * [history] is the local history by year (empty when not synced yet).
     * [backgroundScope] runs the friend library sync and must outlive the screen.
     */
    suspend fun load(
        service: LastFmService,
        targetUser: String,
        friends: FriendsLibraryStore,
        history: Map<Int, List<Scrobble>>,
        backgroundScope: CoroutineScope,
    ): TasteCompareResult = withContext(Dispatchers.Default) { loadOffMain(service, targetUser, friends, history, backgroundScope) }

    // Everything runs off the main thread: a full history weighs tens of thousands of entries.
    private suspend fun loadOffMain(
        service: LastFmService,
        targetUser: String,
        friends: FriendsLibraryStore,
        history: Map<Int, List<Scrobble>>,
        backgroundScope: CoroutineScope,
    ): TasteCompareResult = coroutineScope {
        val me = service.username
        val isSelf = targetUser.equals(me, ignoreCase = true)

        val counts = if (history.isEmpty()) TasteCounts.Empty else TasteCompat.countsFromHistory(history, LibraryMerge.knownSync(me))
        val artistCounts = HashMap(counts.artists)
        val trackCounts = HashMap(counts.tracks)
        val albumCounts = HashMap(counts.albums)
        var myArtistW = TasteCompat.dampedWeights(artistCounts)
        var myTrackW = TasteCompat.dampedWeights(trackCounts)
        var myAlbumW = TasteCompat.dampedWeights(albumCounts)

        // History without artist names (old file format) has no weights: use the API lists instead.
        val hasMeaningful = myArtistW.isNotEmpty()

        val theirLib = if (isSelf) null else friends.get(targetUser)
        if (!isSelf) {
            backgroundScope.launch {
                try {
                    friends.syncFriendIfStale(targetUser, service)
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // The sync is a bonus: a failure changes nothing here.
                }
            }
        }

        val myInfo = async { profileOf { service.getUserInfo(me) } }
        val theirInfo = async { if (isSelf) null else profileOf { service.getUserInfo(targetUser) } }

        val needTheirLists = !isSelf && theirLib == null
        val theirArtistsJob = async {
            if (needTheirLists) TasteCompat.itemsOfArtists(service.getTopArtists(Period.Overall, TOP, user = targetUser)) else null
        }
        val theirTracksJob = async {
            if (needTheirLists) TasteCompat.itemsOfTracks(service.getTopTracks(Period.Overall, TOP, user = targetUser)) else null
        }
        val theirAlbumsJob = async {
            if (needTheirLists) TasteCompat.itemsOfAlbums(service.getTopAlbums(Period.Overall, TOP, user = targetUser)) else null
        }

        val needMyLists = !hasMeaningful && !isSelf
        val myArtistsJob = async {
            if (needMyLists) TasteCompat.itemsOfArtists(com.sanobld.laststats.data.repository.LibraryRepository.topArtists(service, Period.Overall, TOP)) else null
        }
        val myTracksJob = async {
            if (needMyLists) TasteCompat.itemsOfTracks(com.sanobld.laststats.data.repository.LibraryRepository.topTracks(service, Period.Overall, TOP)) else null
        }
        val myAlbumsJob = async {
            if (needMyLists) TasteCompat.itemsOfAlbums(com.sanobld.laststats.data.repository.LibraryRepository.topAlbums(service, Period.Overall, TOP)) else null
        }

        val needSelfLists = isSelf && !hasMeaningful
        val selfArtistsJob = async {
            if (needSelfLists) com.sanobld.laststats.data.repository.LibraryRepository.topArtists(service, Period.Overall, SELF_ARTISTS) else null
        }
        val selfTracksJob = async {
            if (needSelfLists) service.getTopTracks(Period.Overall, 1) else null
        }

        val myProfile = myInfo.await()
        val theirProfile = if (isSelf) myProfile else theirInfo.await()
        val myAvatar = myProfile?.image?.real.orEmpty()
        val theirAvatar = theirProfile?.image?.real.orEmpty()
        val myName = myProfile?.realName?.trim().orEmpty().ifEmpty { me }
        val theirName = theirProfile?.realName?.trim().orEmpty().ifEmpty { targetUser }

        // ── Own profile ──────────────────────────────────────────────────────
        if (isSelf) {
            val selfMatches: List<SharedMatch>
            var selfTrack: SharedMatch? = null
            if (hasMeaningful) {
                selfMatches = counts.artists.entries
                    .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                    .take(SELF_ARTISTS)
                    .map { SharedMatch(type = "artist", name = counts.artistNames[it.key] ?: it.key, myPlays = it.value) }
            } else {
                selfMatches = selfArtistsJob.await().orEmpty()
                    .map { SharedMatch(type = "artist", name = it.name, imageUrl = it.image.real, myPlays = it.playCount.toInt()) }
                selfTrack = selfTracksJob.await().orEmpty().firstOrNull()?.let {
                    SharedMatch(type = "track", name = it.name, artist = it.artist, imageUrl = it.image.real)
                }
            }
            return@coroutineScope TasteCompareResult(
                isSelf = true,
                myAvatar = myAvatar,
                theirAvatar = theirAvatar,
                analysis = TasteAnalysis(
                    score = 1.0,
                    topMatch = selfTrack,
                    sharedArtists = selfMatches,
                    dataLabel = tx("ui_this_is_your_own_profi"),
                ),
                countsAsComparison = false,
                myName = myName,
                theirName = theirName,
            )
        }

        // ── Their side ───────────────────────────────────────────────────────
        val theirArtists: List<LibraryItem> = theirLib?.artists ?: theirArtistsJob.await().orEmpty()
        val theirTracks: List<LibraryItem> = theirLib?.tracks ?: theirTracksJob.await().orEmpty()
        val theirAlbums: List<LibraryItem> = theirLib?.albums ?: theirAlbumsJob.await().orEmpty()

        // ── My side from the API when there is no usable history ────────────
        val myNames = HashMap(counts.artistNames)
        if (needMyLists) {
            val fa = myArtistsJob.await().orEmpty()
            val ft = myTracksJob.await().orEmpty()
            val fl = myAlbumsJob.await().orEmpty()
            for (a in fa) {
                val k = TasteCompat.keyOfArtist(a)
                artistCounts[k] = (artistCounts[k] ?: 0) + a.playCount.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
                myNames.getOrPut(k) { a.name }
            }
            for (t in ft) {
                val k = TasteCompat.keyOfTrack(t)
                trackCounts[k] = (trackCounts[k] ?: 0) + t.playCount.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            }
            for (a in fl) {
                val k = TasteCompat.keyOfAlbum(a)
                albumCounts[k] = (albumCounts[k] ?: 0) + a.playCount.coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
            }
            myArtistW = TasteCompat.weightsFromCounts(artistCounts, fa.map { TasteCompat.keyOfArtist(it) })
            myTrackW = TasteCompat.weightsFromCounts(trackCounts, ft.map { TasteCompat.keyOfTrack(it) })
            myAlbumW = TasteCompat.weightsFromCounts(albumCounts, fl.map { TasteCompat.keyOfAlbum(it) })
        }

        // ── Genre signal (optional) ──────────────────────────────────────────
        var myGenreW: Map<String, Double> = emptyMap()
        var theirGenreW: Map<String, Double> = emptyMap()
        if (myArtistW.isNotEmpty() && theirArtists.isNotEmpty()) {
            try {
                val myTop = TasteCompat.topKeys(myArtistW, GENRE_ARTISTS)
                val theirTopItems = theirArtists
                    .map { TasteCompat.keyOfArtist(it) to it.name }
                    .filter { it.first.isNotEmpty() }
                    .take(GENRE_ARTISTS)
                val theirTop = theirTopItems.map { it.first }
                val theirTopW = HashMap<String, Double>()
                theirTop.forEachIndexed { idx, k -> theirTopW[k] = 1.0 - idx.toDouble() / theirTop.size }

                // Ask Last.fm with the real name, keep the result under the comparison key.
                val toFetch = LinkedHashMap<String, String>()
                for (k in myTop) toFetch[k] = myNames[k] ?: k
                for ((k, n) in theirTopItems) toFetch.getOrPut(k) { n }
                val keys = toFetch.keys.toList()
                val tagLists: List<List<Tag>> = tastePool(keys, size = 6) { k -> service.getArtistTopTags(toFetch.getValue(k)) }
                val byArtist = keys.indices.associate { keys[it] to tagLists[it] }

                myGenreW = TasteCompat.buildGenreWeights(myTop, myArtistW, byArtist)
                theirGenreW = TasteCompat.buildGenreWeights(theirTop, theirTopW, byArtist)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // No tags (offline or limited): the score uses artists, tracks and albums only.
            }
        }

        val args = mapOf("uniqueArti" to "${myArtistW.size}", "targetUser" to targetUser)
        val dataLabel = when {
            hasMeaningful && theirLib != null -> tx("ui_artists_from_your_hist", args)
            hasMeaningful -> tx("ui_artists_from_your_hist_2", args)
            theirLib != null -> tx("ui_full_library_api")
            else -> tx("ui_top_200_artists_tracks")
        }

        val analysis = TasteCompat.analyze(
            myArtistW = myArtistW,
            myTrackW = myTrackW,
            myAlbumW = myAlbumW,
            myArtistCounts = artistCounts,
            myTrackCounts = trackCounts,
            myAlbumCounts = albumCounts,
            theirArtists = theirArtists,
            theirTracks = theirTracks,
            theirAlbums = theirAlbums,
            myGenreW = myGenreW,
            theirGenreW = theirGenreW,
            dataLabel = dataLabel,
        )
        TasteCompareResult(
            isSelf = false,
            myAvatar = myAvatar,
            theirAvatar = theirAvatar,
            analysis = analysis,
            countsAsComparison = true,
            myName = myName,
            theirName = theirName,
        )
    }
}
