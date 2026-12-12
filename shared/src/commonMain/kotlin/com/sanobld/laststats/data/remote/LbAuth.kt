package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.core.bool
import com.sanobld.laststats.core.parseJson
import com.sanobld.laststats.core.text
import com.sanobld.laststats.data.local.AccountEntry
import com.sanobld.laststats.data.local.AccountManager
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.SettingsStore
import kotlinx.coroutines.CancellationException

enum class LbAuthStatus { Ok, Empty, BadFormat, Invalid, RateLimited, Server, Network }

data class LbAuthResult(
    val status: LbAuthStatus,
    val userName: String = "",
    val token: String = "",
    val detail: String = "",
) {
    val ok: Boolean get() = status == LbAuthStatus.Ok
}

/** ListenBrainz login: the person pastes the user token, found on listenbrainz.org/settings. */
object LbAuth {
    private val uuid = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    private val junk = Regex("[\"'\\s]")

    /** Cleans what was pasted: quotes, spaces and a "Token " prefix are removed. */
    fun clean(s: String): String {
        var t = s.trim().replace(junk, "")
        if (t.lowercase().startsWith("token")) t = t.substring(5)
        return uuid.find(t)?.value ?: t
    }

    fun looksLikeToken(s: String): Boolean = uuid.containsMatchIn(s)

    /** Asks ListenBrainz whether the token is valid and which user it belongs to. */
    suspend fun validate(input: String): LbAuthResult {
        val token = clean(input)
        if (token.isEmpty()) return LbAuthResult(LbAuthStatus.Empty)
        if (!looksLikeToken(token)) return LbAuthResult(LbAuthStatus.BadFormat)
        try {
            val res = ApiHttp.get(
                ApiHttp.url("api.listenbrainz.org", "/1/validate-token"),
                headers = mapOf("Authorization" to "Token $token", "Accept" to "application/json"),
                timeoutMs = 20_000,
            )
            val c = res.status
            if (c == 429) return LbAuthResult(LbAuthStatus.RateLimited)
            if (c >= 500) return LbAuthResult(LbAuthStatus.Server, detail = "HTTP $c")
            if (c == 401 || c == 403) return LbAuthResult(LbAuthStatus.Invalid)
            if (c != 200) return LbAuthResult(LbAuthStatus.Server, detail = "HTTP $c")
            val raw = res.text.trim().trimStart('\uFEFF')
            val body = parseJson(raw).asObject()
            // JSON first, then a plain text search if the body is wrapped or oddly encoded
            val valid = body?.get("valid")?.bool() ?: Regex("\"valid\"\\s*:\\s*true").containsMatchIn(raw)
            val name = (body?.get("user_name")?.text() ?: Regex("\"user_name\"\\s*:\\s*\"([^\"]+)\"").find(raw)?.groupValues?.get(1) ?: "").trim()
            if (name.isEmpty() && body == null && !valid) return LbAuthResult(LbAuthStatus.Server, detail = "HTTP $c")
            if (!valid || name.isEmpty()) return LbAuthResult(LbAuthStatus.Invalid)
            return LbAuthResult(LbAuthStatus.Ok, userName = name, token = token)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return LbAuthResult(LbAuthStatus.Network)
        }
    }

    /** Saves a validated login and switches the app to ListenBrainz mode. */
    fun save(settings: SettingsStore, accounts: AccountManager, name: String, token: String) {
        settings.putAll {
            Prefs.username.write(it, name)
            Prefs.apiKey.write(it, token)
            Prefs.lbUsername.write(it, name)
            Prefs.lbToken.write(it, token)
        }
        settings.remove(Prefs.secretKey)
        settings.remove(Prefs.sessionKey)
        accounts.setSingle(AccountEntry(name, token))
        DataSource.set(settings, listenbrainz = true)
    }

    /**
     * After a backup restore, makes the ListenBrainz login consistent again.
     * Falls back to Last.fm when the user or the token is missing.
     */
    fun reconcileAfterRestore(settings: SettingsStore, accounts: AccountManager, fallbackUser: String? = null, fallbackKey: String? = null) {
        if (!DataSource.lb) return
        var u = settings.get(Prefs.lbUsername)
        var k = settings.get(Prefs.lbToken)
        if (u.isEmpty()) u = settings.get(Prefs.username).ifEmpty { fallbackUser ?: "" }.trim()
        if (k.isEmpty()) {
            val a = settings.get(Prefs.apiKey).ifEmpty { fallbackKey ?: "" }.trim()
            if (looksLikeToken(a)) k = clean(a)
        }
        if (u.isEmpty() || k.isEmpty()) {
            DataSource.set(settings, listenbrainz = false)
            return
        }
        settings.putAll {
            Prefs.lbUsername.write(it, u)
            Prefs.lbToken.write(it, k)
            Prefs.username.write(it, u)
            Prefs.apiKey.write(it, k)
        }
        accounts.setSingle(AccountEntry(u, k))
    }
}
