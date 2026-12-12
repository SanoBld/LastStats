package com.sanobld.laststats.data.local

import com.sanobld.laststats.data.remote.LastFmService
import kotlinx.coroutines.CancellationException

/** Where the "enable favorites" flow stands after its first step. */
sealed interface FavoritesAuthStart {
    /** The secret is not 32 characters long. */
    data object InvalidSecret : FavoritesAuthStart

    /** Last.fm did not give a token. */
    data object Failed : FavoritesAuthStart

    /** Open [authUrl] in the browser. When the person approved, call [FavoritesAuth.finish]. */
    class Ready(val token: String, val authUrl: String, val secret: String, val username: String, val apiKey: String) :
        FavoritesAuthStart
}

/**
 * Flow that turns on favorites (loved tracks): ask Last.fm for a token, let the person approve it in the
 * browser, then swap the token for a session key. Screens open the browser and show the dialog between the two steps.
 */
object FavoritesAuth {
    const val SECRET_LENGTH = 32

    suspend fun begin(username: String, apiKey: String, secret: String): FavoritesAuthStart {
        // A built-in key brings its own secret, so the person does not have to type one.
        val typed = secret.trim()
        val trimmed = if (typed.length == SECRET_LENGTH) typed else com.sanobld.laststats.data.remote.InternalKeys.secretFor(apiKey)
        if (trimmed.length != SECRET_LENGTH) return FavoritesAuthStart.InvalidSecret
        return try {
            val service = LastFmService(apiKey = apiKey, username = username, secret = trimmed)
            val token = service.getAuthToken()
            if (token.isEmpty()) FavoritesAuthStart.Failed
            else FavoritesAuthStart.Ready(token, service.authUrl(token), trimmed, username, apiKey)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            FavoritesAuthStart.Failed
        }
    }

    /** Second step. Saves the secret and the session key. True on success. */
    suspend fun finish(settings: SettingsStore, start: FavoritesAuthStart.Ready): Boolean {
        return try {
            val service = LastFmService(apiKey = start.apiKey, username = start.username, secret = start.secret)
            val sessionKey = service.getSessionKey(start.token)
            if (sessionKey.isEmpty()) return false
            settings.putAll { m ->
                Prefs.secretKey.write(m, start.secret)
                Prefs.sessionKey.write(m, sessionKey)
            }
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    /** Clears the secret and the session key. Favorites are off again. */
    fun disconnect(settings: SettingsStore) {
        settings.putAll { m ->
            Prefs.secretKey.remove(m)
            Prefs.sessionKey.remove(m)
        }
    }
}
