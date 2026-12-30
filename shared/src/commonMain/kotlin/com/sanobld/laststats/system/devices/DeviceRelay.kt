package com.sanobld.laststats.system.devices

import com.sanobld.laststats.system.sync.SyncCrypto
import com.sanobld.laststats.system.sync.SyncCryptoPlatform
import com.sanobld.laststats.system.sync.syncHttp
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The way between two devices that share no network (Wi-Fi on one, mobile data on the other): the sender leaves
 * an encrypted file on a relay, the new device picks it up. Only after a QR scan: its 128-bit key encrypts the
 * file (AES-256 with a MAC) and names the channel, and never goes to the relay. The relay is ntfy.sh, a free
 * public service that drops files after 3 hours. It sees sizes, times and addresses, never the content.
 *
 * The app's publisher agreed to this outside service (30 December); the privacy page of the website says so.
 */
object DeviceRelay {
    var enabled = true
    var base = "https://ntfy.sh"

    /** The file limit of the relay is 15 MB. */
    private const val MAX = 14 * 1024 * 1024
    private val seen = HashSet<String>()

    /** ntfy.sh takes about one request every 5 s per address once its first burst is used. */
    const val POLL_MS = 6_000L

    private fun topic(key: String, way: String): String =
        "ls-" + SyncCryptoPlatform.hmacSha256(key.encodeToByteArray(), "laststats-relay-$way".encodeToByteArray())
            .joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }.take(40)

    private suspend fun put(key: String, way: String, text: String): Boolean {
        val body = SyncCrypto.encrypt(text.encodeToByteArray(), key)
        if (body.size > MAX) return false
        return attempt {
            syncHttp.put("$base/${topic(key, way)}") {
                header("Filename", "data.bin")
                setBody(body)
            }.status.value == 200
        } == true
    }

    /** The newest file of a channel not read yet, decrypted; null when there is none. */
    private suspend fun take(key: String, way: String): String? = attempt {
        val lines = syncHttp.get("$base/${topic(key, way)}/json?poll=1&since=all").bodyAsText().lines()
        for (line in lines.asReversed()) {
            if (line.isBlank()) continue
            val o = Json.parseToJsonElement(line).jsonObject
            val id = o["id"]?.jsonPrimitive?.content ?: continue
            val url = o["attachment"]?.jsonObject?.get("url")?.jsonPrimitive?.content ?: continue
            if (id in seen || !url.startsWith(base)) continue
            val file = syncHttp.get(url).bodyAsBytes()
            seen += id
            // Anything not sealed with this key is ignored
            SyncCrypto.decrypt(file, key)?.let { return@attempt it.decodeToString() }
        }
        null
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Leaves [message] for the new device and waits for its answer. */
    suspend fun send(key: String, message: String): Boolean {
        if (!put(key, "up", message)) return false
        repeat(20) {
            delay(POLL_MS)
            take(key, "down")?.let { return it == "ok" }
        }
        return false
    }

    suspend fun receive(key: String): String? = take(key, "up")

    suspend fun answer(key: String, ok: Boolean) {
        put(key, "down", if (ok) "ok" else "no")
    }
}
