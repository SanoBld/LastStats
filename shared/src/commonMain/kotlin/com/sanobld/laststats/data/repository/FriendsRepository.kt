package com.sanobld.laststats.data.repository

import com.sanobld.laststats.AppContainer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.domain.AchievementsExtras
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** One person in the friends block of the dashboard. */
data class FriendEntry(
    val username: String,
    val realName: String = "",
    val avatarUrl: String = "",
    val isOnline: Boolean = false,
    val nowPlayingTrack: String = "",
    val nowPlayingArtist: String = "",
    val lastTrack: String = "",
    val lastArtist: String = "",
    val playCount: Long = 0,
    /** "" = friend on the app's main service, "other" = friend found on the second service only. */
    val source: String = "",
    /** The same person's name on the second service, when linked. */
    val alsoAs: String = "",
    /** When they last listened (epoch seconds), [Long.MAX_VALUE] while they listen now, 0 when unknown. */
    val lastSeen: Long = 0,
) {
    /** The name they chose on their profile, or their user name when they chose none. */
    val shownName: String get() = realName.trim().ifEmpty { username }
}

/** Two friends with the same name on both services, not yet confirmed as the same person. */
data class FriendPair(val main: String, val other: String)

/** Friends, starred friends and starred profiles from the search. */
object FriendsRepository {
    private const val FRIEND_LIMIT = 50

    private val settings: SettingsStore get() = AppContainer.instance.settings

    /** Same name on both services, waiting for a yes / no from the person (shown on the dashboard). */
    var suggestions by androidx.compose.runtime.mutableStateOf<List<FriendPair>>(emptyList())

    /** Names (lowercase) of friends that only exist on the second service: their pages read that service. */
    private val otherOnly = HashSet<String>()

    /** Friends of the second service seen last time (for the manual link list). */
    var otherNames by androidx.compose.runtime.mutableStateOf<List<String>>(emptyList())
        internal set

    fun links(): Map<String, String> = settings.get(Prefs.friendLinks).mapNotNull { e ->
        val i = e.indexOf('|')
        if (i <= 0) null else e.substring(0, i).lowercase() to e.substring(i + 1)
    }.toMap()

    /** Says that [main] (main service) and [other] (second service) are the same person. */
    fun link(main: String, other: String) {
        val list = settings.get(Prefs.friendLinks).filterNot { it.substringBefore('|').equals(main, true) }
        settings.put(Prefs.friendLinks, list + "$main|$other")
        suggestions = suggestions.filterNot { it.main.equals(main, true) }
    }

    fun unlink(main: String) {
        settings.put(Prefs.friendLinks, settings.get(Prefs.friendLinks).filterNot { it.substringBefore('|').equals(main, true) })
    }

    /** The person said these two are not the same: never asked again. */
    fun refuse(p: FriendPair) {
        settings.put(Prefs.friendLinksNo, settings.get(Prefs.friendLinksNo) + "${p.main}|${p.other}".lowercase())
        suggestions = suggestions - p
    }

    /** The service that knows [username]: the second one for friends found only there. */
    fun serviceFor(username: String, main: LastFmService): LastFmService =
        if (otherOnly.contains(username.lowercase())) otherService() ?: main else main

    /** A service reading another connected account that has friends, when one is joined. */
    fun otherService(): LastFmService? {
        val acc = com.sanobld.laststats.core.DataSource.others(settings).firstOrNull { it.service.friends } ?: return null
        return com.sanobld.laststats.data.remote.ServiceClients.of(settings, acc)
    }

    /** Name of that other service, empty when there is none. */
    fun otherLabel(): String = com.sanobld.laststats.core.DataSource.others(settings)
        .firstOrNull { it.service.friends }?.service?.label.orEmpty()

    fun favFriends(): Set<String> = settings.get(Prefs.favFriends).toSet()

    fun favProfiles(): Set<String> = settings.get(Prefs.favProfiles).toSet()

    fun isFavorite(name: String): Boolean = favFriends().contains(name) || favProfiles().contains(name)

    /**
     * Who listened last comes first: listening now, then the most recent listen. Starred friends win a tie;
     * friends never seen are last, A to Z.
     */
    fun sort(list: List<FriendEntry>, favFriends: Set<String>, favProfiles: Set<String>): List<FriendEntry> {
        fun fav(f: FriendEntry) = favFriends.contains(f.username) || favProfiles.contains(f.username)
        return list.sortedWith(
            compareByDescending<FriendEntry> { if (it.isOnline) Long.MAX_VALUE else it.lastSeen }
                .thenByDescending { fav(it) }
                .thenBy { it.shownName.lowercase() },
        )
    }

    /** Stars or unstars a friend. Unstarring also removes the profile star. */
    fun setFavorite(name: String, on: Boolean) {
        val friends = favFriends().toMutableSet()
        val profiles = favProfiles().toMutableSet()
        if (on) {
            friends.add(name)
        } else {
            friends.remove(name)
            profiles.remove(name)
        }
        settings.put(Prefs.favFriends, friends.toList())
        settings.put(Prefs.favProfiles, profiles.toList())
    }

    /** Stars or unstars a profile found in the search. These count as friends for the Social achievements. */
    fun setProfileFavorite(name: String, on: Boolean) {
        val profiles = favProfiles().toMutableSet()
        if (on) profiles.add(name) else profiles.remove(name)
        settings.put(Prefs.favProfiles, profiles.toList())
    }

    /** Counts one finished comparison for the Comparisons achievements. */
    fun recordComparison() = AchievementsExtras.recordComparison()

    private suspend fun entryFor(
        service: LastFmService,
        username: String,
        realName: String,
        avatar: String,
        playCount: Long,
    ): FriendEntry {
        var online = false
        var npTrack = ""
        var npArtist = ""
        var lastTrack = ""
        var lastArtist = ""
        var seen = 0L
        try {
            val t = service.getRecentTracks(limit = 1, user = username).tracks.firstOrNull()
            if (t != null) {
                if (t.nowPlaying) {
                    online = true
                    npTrack = t.name
                    npArtist = t.artist
                } else {
                    lastTrack = t.name
                    lastArtist = t.artist
                    seen = t.playedAt
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // No recent track: the friend is shown without one.
        }
        return FriendEntry(username, realName, avatar, online, npTrack, npArtist, lastTrack, lastArtist, playCount, lastSeen = if (online) Long.MAX_VALUE else seen)
    }

    /**
     * Friends of the account plus the starred profiles that are not friends, sorted for display.
     * Throws when the friends list cannot be read.
     */
    suspend fun load(service: LastFmService): List<FriendEntry> {
        val me = service.username.trim().lowercase()
        val raw = service.getFriends(limit = FRIEND_LIMIT, withRecentTrack = false)
            .filter { it.name.trim().lowercase() != me }
        val entries = ArrayList<FriendEntry>()
        entries.addAll(
            coroutineScope {
                raw.map { f ->
                    async { entryFor(service, f.name, f.realName, f.image.best, f.playCount) }
                }.awaitAll()
            },
        )
        val existing = entries.mapTo(HashSet()) { it.username.lowercase() }
        for (fav in favProfiles()) {
            if (existing.contains(fav.lowercase())) continue
            try {
                val info = service.getUserInfo(user = fav) ?: continue
                val name = info.name.ifEmpty { fav }
                entries.add(entryFor(service, name, info.realName, info.image.best, 0L))
                existing.add(name.lowercase())
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // A profile that cannot be read is left out this time.
            }
        }
        val combined = try {
            addOther(entries)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            entries
        }
        return sort(combined, favFriends(), favProfiles())
    }

    /**
     * Second service connected and "show both" on: its friends join the list. A friend linked to one
     * of the main list is shown once (with both names); a new friend with the same name is proposed
     * as the same person; the others are added as friends of the second service.
     */
    private suspend fun addOther(entries: List<FriendEntry>): List<FriendEntry> {
        // A main service without friends (teal.fm): the joined ones are the only friends there are
        if (!settings.get(Prefs.friendsCombine) && com.sanobld.laststats.core.DataSource.main.friends) {
            otherOnly.clear()
            return entries
        }
        val other = otherService() ?: return entries
        val raw = other.getFriends(limit = FRIEND_LIMIT, withRecentTrack = false)
            .filter { !it.name.equals(other.username, ignoreCase = true) }
        otherNames = raw.map { it.name }
        val links = links()
        val linkedOther = links.values.mapTo(HashSet()) { it.lowercase() }
        val refused = settings.get(Prefs.friendLinksNo).toSet()
        val sameNameAsk = settings.get(Prefs.friendsSameName)
        val mainNames = entries.associateBy { it.username.lowercase() }
        val out = entries.map { e -> links[e.username.lowercase()]?.let { e.copy(alsoAs = it) } ?: e }.toMutableList()
        val asks = ArrayList<FriendPair>()
        otherOnly.clear()
        val extra = coroutineScope {
            raw.filter { f ->
                val n = f.name.lowercase()
                if (linkedOther.contains(n)) return@filter false
                val same = if (sameNameAsk) mainNames[n] else null
                if (same != null && !refused.contains("${same.username}|${f.name}".lowercase())) {
                    asks.add(FriendPair(same.username, f.name))
                    return@filter false
                }
                true
            }.map { f ->
                async { entryFor(other, f.name, f.realName, f.image.best, f.playCount).copy(source = "other") }
            }.awaitAll()
        }
        extra.forEach { otherOnly.add(it.username.lowercase()) }
        suggestions = asks
        return out + extra
    }
}
