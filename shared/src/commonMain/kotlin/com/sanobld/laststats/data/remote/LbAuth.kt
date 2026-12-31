package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.Service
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

/**
 * Token login of ListenBrainz and of Sonosphere, which speaks the same API: the person pastes the
 * user token, found on listenbrainz.org/settings or sonosphere.fm/settings/applications.
 */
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

    private fun host(service: Service) = if (service == Service.SONO) "sonosphere.fm" else "api.listenbrainz.org"

    /** Where the person copies their token. */
    fun tokenPage(service: Service) =
        if (service == Service.SONO) "https://sonosphere.fm/settings/applications" else "https://listenbrainz.org/settings/"

    /** Asks the service whether the token is valid and which user it belongs to. */
    suspend fun validate(input: String, service: Service = Service.LB): LbAuthResult {
        val token = clean(input)
        if (token.isEmpty()) return LbAuthResult(LbAuthStatus.Empty)
        if (!looksLikeToken(token)) return LbAuthResult(LbAuthStatus.BadFormat)
        try {
            val res = ApiHttp.get(
                ApiHttp.url(host(service), "/1/validate-token"),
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

    /** Keeps a validated account without making it the main one. */
    fun remember(settings: SettingsStore, service: Service, name: String, token: String) {
        settings.putAll {
            (if (service == Service.SONO) Prefs.sonoUsername else Prefs.lbUsername).write(it, name)
            (if (service == Service.SONO) Prefs.sonoToken else Prefs.lbToken).write(it, token)
        }
    }

    /** Saves a validated login and makes [service] the main one. */
    fun save(settings: SettingsStore, accounts: AccountManager, name: String, token: String, service: Service = Service.LB) {
        remember(settings, service, name, token)
        activate(settings, accounts, service, name, token)
    }

    /** Makes a remembered account the main one: its name and token are the ones the app signs with. */
    fun activate(settings: SettingsStore, accounts: AccountManager, service: Service, name: String, token: String) {
        settings.putAll {
            Prefs.username.write(it, name)
            Prefs.apiKey.write(it, token)
        }
        settings.remove(Prefs.secretKey)
        settings.remove(Prefs.sessionKey)
        accounts.setSingle(AccountEntry(name, token))
        DataSource.set(settings, service)
    }

    /**
     * After a backup restore, makes the login of a main service other than Last.fm consistent again.
     * Falls back to Last.fm when the user or the token is missing.
     */
    fun reconcileAfterRestore(settings: SettingsStore, accounts: AccountManager, fallbackUser: String? = null, fallbackKey: String? = null) {
        val service = DataSource.main
        if (service == Service.LFM) return
        val saved = DataSource.account(settings, service)
        var u = saved?.user.orEmpty()
        var k = saved?.token.orEmpty()
        if (u.isEmpty()) u = settings.get(Prefs.username).ifEmpty { fallbackUser ?: "" }.trim()
        if (k.isEmpty()) {
            val a = settings.get(Prefs.apiKey).ifEmpty { fallbackKey ?: "" }.trim()
            if (service == Service.TEAL) {
                if (a.startsWith("did:")) k = a
            } else if (looksLikeToken(a)) {
                k = clean(a)
            }
        }
        if (u.isEmpty() || k.isEmpty()) {
            DataSource.set(settings, Service.LFM)
            return
        }
        if (service == Service.TEAL) {
            settings.putAll {
                Prefs.tealHandle.write(it, u)
                Prefs.tealDid.write(it, k)
            }
        } else {
            remember(settings, service, u, k)
        }
        settings.putAll {
            Prefs.username.write(it, u)
            Prefs.apiKey.write(it, k)
        }
        accounts.setSingle(AccountEntry(u, k))
    }
}

/** teal.fm login: a handle is enough, its records are public. No password is ever asked. */
object TealAuth {
    fun remember(settings: SettingsStore, account: TealAccount) {
        settings.putAll {
            Prefs.tealHandle.write(it, account.handle)
            Prefs.tealDid.write(it, account.did)
            Prefs.tealPds.write(it, account.pds)
        }
    }

    fun save(settings: SettingsStore, accounts: AccountManager, account: TealAccount) {
        remember(settings, account)
        LbAuth.activate(settings, accounts, Service.TEAL, account.handle, account.did)
    }
}
