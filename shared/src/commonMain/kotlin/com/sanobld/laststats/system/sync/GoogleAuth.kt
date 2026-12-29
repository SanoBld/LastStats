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
import kotlinx.coroutines.delay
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

    private const val SCOPE = "https://www.googleapis.com/auth/drive.file email"

    /** False on a build made without the Google keys (LS_GOOGLE_ID, LS_GOOGLE_SECRET). */
    val available: Boolean get() = BuildKeys.LS_GOOGLE_ID.isNotEmpty()

    private val settings get() = AppContainer.instance.settings

    class Code(val device: String, val user: String, val url: String, val interval: Int, val expiresIn: Int)

    private suspend fun post(url: String, vararg values: Pair<String, String>): Pair<Int, JsonObject> {
        val r = syncHttp.submitForm(url, parameters { values.forEach { append(it.first, it.second) } })
        val body = runCatching { Json.parseToJsonElement(r.bodyAsText()) as JsonObject }.getOrDefault(JsonObject(emptyMap()))
        return r.status.value to body
    }

    private fun JsonObject.text(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull.orEmpty()

    suspend fun start(): Code {
        val (status, o) = post("https://oauth2.googleapis.com/device/code", "client_id" to BuildKeys.LS_GOOGLE_ID, "scope" to SCOPE)
        if (status != 200) {
            val why = SyncException(SyncError.Config, "HTTP $status ${o.text("error")} ${o.text("error_description")}")
            com.sanobld.laststats.data.local.CrashLogStore.logError(why, "google")
            throw why
        }
        return Code(
            o.text("device_code"), o.text("user_code"), o.text("verification_url").ifEmpty { "https://www.google.com/device" },
            o.text("interval").toIntOrNull() ?: 5, o.text("expires_in").toIntOrNull() ?: 1800,
        )
    }

    /** Waits until the person has typed the code. Throws when refused or expired. */
    suspend fun await(code: Code) {
        var wait = code.interval
        val end = now() + code.expiresIn * 1000L
        while (now() < end) {
            delay(wait * 1000L)
            val (status, o) = try {
                post(
                    "https://oauth2.googleapis.com/token", "client_id" to BuildKeys.LS_GOOGLE_ID,
                    "client_secret" to BuildKeys.LS_GOOGLE_SECRET, "device_code" to code.device,
                    "grant_type" to "urn:ietf:params:oauth:grant-type:device_code",
                )
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                continue // the phone lost the network while the person was in the browser
            }
            if (status == 200) {
                save(o)
                settings.put(refresh, o.text("refresh_token"))
                loadEmail()
                return
            }
            when (o.text("error")) {
                "authorization_pending" -> {}
                "slow_down" -> wait += 5
                else -> throw SyncException(SyncError.Auth, o.text("error"))
            }
        }
        throw SyncException(SyncError.Auth, "expired")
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
        for (p in listOf(refresh, access, email)) settings.remove(p)
        settings.remove(expires)
    }

    private fun now() = Clock.System.now().toEpochMilliseconds()
}
