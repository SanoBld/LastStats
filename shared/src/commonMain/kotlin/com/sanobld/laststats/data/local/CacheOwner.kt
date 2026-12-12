package com.sanobld.laststats.data.local

/**
 * Remembers which account the user-bound caches belong to.
 *
 * The scrobble history and the API data are stored once, not per account. Without this check,
 * switching account would keep the old data and the next sync would mix the two histories.
 * Artwork caches do not depend on the account and are kept.
 */
object CacheOwner {
    /** Call with the active username before any cached user data is used. */
    suspend fun ensure(settings: SettingsStore, username: String) {
        val user = username.trim().lowercase()
        if (user.isEmpty()) return
        val had = settings.contains(Prefs.cacheOwner)
        val previous = settings.get(Prefs.cacheOwner)
        if (had && previous == user) return
        // No owner yet: this install is older than the check, so its cache almost surely belongs to this account.
        if (had) {
            ScrobblesStore.clear()
            DataCache.clear()
        }
        settings.put(Prefs.cacheOwner, user)
    }

    /** Full logout. Last.fm data must not outlive the session (API terms). */
    suspend fun purge(settings: SettingsStore) {
        ScrobblesStore.clear()
        DataCache.clear()
        settings.remove(Prefs.cacheOwner)
    }
}
