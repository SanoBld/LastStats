package com.sanobld.laststats.system.sync

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.BuildKeys
import com.sanobld.laststats.data.local.LongPref
import com.sanobld.laststats.data.local.StringPref
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.parameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/**
 * Google sign-in with a code typed on google.com/device: the same way on phone, computer and iPhone, with no
 * redirect. The app only asks for the Drive files it made itself (drive.file) and the e-mail (to show which account is used).
 * Do not use drive.appdata (the hidden folder): Google's documentation lists it for this sign-in, but the server
 * refuses it with "invalid_scope" (checked 2026-12-29).
 */
object GoogleAuth {
    private val refresh = StringPref("sy_g_refresh")
    private val access = StringPref("sy_g_access")
    private val expires = LongPref("sy_g_exp")
    val email = StringPref("sy_g_email")
    /** The code being waited for: it survives leaving the app, closing the dialog or a restart. */
    private val pending = StringPref("sy_g_pending")

    private const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    private const val SCOPE = "$DRIVE_SCOPE email"
    /** Shown when the person unticked Drive on Google's consent page. */
    const val NO_DRIVE_SCOPE = "no_drive_scope"

    /** False on a build made without the Google keys (LS_GOOGLE_ID, LS_GOOGLE_SECRET). */
    val available: Boolean get() = BuildKeys.LS_GOOGLE_ID.isNotEmpty()

    private val settings get() = AppContainer.instance.settings

    class Code(val device: String, val user: String, val url: String, val interval: Int, val expiresAt: Long)

    /** What the last check said, while the code is still waited for. */
    enum class Waiting { Google, Network }

    private val wake = MutableStateFlow(0)

    /** Asks Google right now instead of at the next turn. */
    fun checkNow() = wake.update { it + 1 }

    /** True when a sign-in already went through but the first sync did not: no new code is needed. */
    val signedIn: Boolean get() = settings.get(refresh).isNotEmpty()

    private fun pendingCode(): Code? {
        val p = settings.get(pending).split('\n')
        if (p.size != 5) return null
        val code = Code(p[0], p[1], p[2], p[3].toIntOrNull() ?: 5, p[4].toLongOrNull() ?: 0L)
        return code.takeIf { it.expiresAt - now() > 60_000L }
    }

    private suspend fun post(url: String, vararg values: Pair<String, String>): Pair<Int, JsonObject> {
        val r = syncHttp.submitForm(url, parameters { values.forEach { append(it.first, it.second) } })
        val body = runCatching { Json.parseToJsonElement(r.bodyAsText()) as JsonObject }.getOrDefault(JsonObject(emptyMap()))
        return r.status.value to body
    }

    private fun JsonObject.text(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()

    suspend fun start(): Code {
        pendingCode()?.let { return it }
        val (status, o) = post("https://oauth2.googleapis.com/device/code", "client_id" to BuildKeys.LS_GOOGLE_ID, "scope" to SCOPE)
        if (status != 200) {
            val why = SyncException(SyncError.Config, "HTTP $status ${o.text("error")} ${o.text("error_description")}")
            com.sanobld.laststats.data.local.CrashLogStore.logError(why, "google")
            throw why
        }
        val code = Code(
            o.text("device_code"), o.text("user_code"), o.text("verification_url").ifEmpty { "https://www.google.com/device" },
            o.text("interval").toIntOrNull() ?: 5, now() + (o.text("expires_in").toLongOrNull() ?: 1800L) * 1000L,
        )
        settings.put(pending, listOf(code.device, code.user, code.url, code.interval, code.expiresAt).joinToString("\n"))
        return code
    }

    /**
     * Waits until the person has typed the code. Throws when refused or expired. [checkNow] cuts the wait short,
     * and [onState] tells what each check found.
     */
    suspend fun await(code: Code, onState: (Waiting) -> Unit = {}) {
        var wait = code.interval
        var asked = wake.value
        while (now() < code.expiresAt) {
            // The first check is immediate for a code already approved before the app was closed
            val pressed = wake.value != asked
            asked = wake.value
            val answer = try {
                // A connection cut while the app was in the background can hang: give up and ask again
                withTimeoutOrNull(15_000L) {
                    post(
                        "https://oauth2.googleapis.com/token", "client_id" to BuildKeys.LS_GOOGLE_ID,
                        "client_secret" to BuildKeys.LS_GOOGLE_SECRET, "device_code" to code.device,
                        "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null // the phone lost the network while the person was in the browser
            }
            if (answer == null) {
                onState(Waiting.Network)
            } else {
                val (status, o) = answer
                if (status == 200) {
                    settings.remove(pending)
                    val scopes = o.text("scope")
                    if (scopes.isNotEmpty() && DRIVE_SCOPE !in scopes.split(' ')) refused(NO_DRIVE_SCOPE)
                    save(o)
                    settings.put(refresh, o.text("refresh_token"))
                    loadEmail()
                    return
                }
                when (val error = o.text("error")) {
                    "authorization_pending" -> onState(Waiting.Google)
                    // Google also answers this to a check asked by hand too soon: only the automatic pace slows down
                    "slow_down" -> { if (!pressed) wait += 5; onState(Waiting.Google) }
                    else -> {
                        if (status >= 500) onState(Waiting.Network) else {
                            settings.remove(pending)
                            refused("HTTP $status $error ${o.text("error_description")}")
                        }
                    }
                }
            }
            withTimeoutOrNull(wait * 1000L) { wake.first { it != asked } }
        }
        settings.remove(pending)
        refused("expired")
    }

    private fun refused(why: String): Nothing {
        val e = SyncException(SyncError.Auth, why)
        com.sanobld.laststats.data.local.CrashLogStore.logErrorBlocking(e, "google")
        throw e
    }

    private fun save(o: JsonObject) {
        settings.put(access, o.text("access_token"))
        settings.put(expires, now() + ((o.text("expires_in").toLongOrNull() ?: 3600L) - 120L) * 1000L)
    }

    private suspend fun loadEmail() {
        runCatching {
            val r = syncHttp.get("https://openidconnect.googleapis.com/v1/userinfo") { header(HttpHeaders.Authorization, "Bearer ${settings.get(access)}") }
            settings.put(email, (Json.parseToJsonElement(r.bodyAsText()) as JsonObject).text("email"))
        }
    }

    suspend fun token(): String {
        if (settings.get(access).isNotEmpty() && now() < settings.get(expires)) return settings.get(access)
        val rt = settings.get(refresh)
        if (rt.isEmpty()) throw SyncException(SyncError.Auth)
        val (status, o) = post(
            "https://oauth2.googleapis.com/token", "client_id" to BuildKeys.LS_GOOGLE_ID,
            "client_secret" to BuildKeys.LS_GOOGLE_SECRET, "refresh_token" to rt, "grant_type" to "refresh_token",
        )
        if (status != 200) throw SyncException(if (status in 400..401) SyncError.Auth else SyncError.Server, o.text("error"))
        save(o)
        return settings.get(access)
    }

    fun forget() {
        for (p in listOf(refresh, access, email, pending)) settings.remove(p)
        settings.remove(expires)
    }

    private fun now() = Clock.System.now().toEpochMilliseconds()
}
