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

    /**
     * ntfy.sh takes 2 MB a file and 20 MB in all per address for people without an account (checked on
     * 30 December on /v1/account), so a long message goes in several files.
     */
    private const val PART = 1_900_000

    /** The longest message that fits, all its files together, with room left for their headers. */
    const val ROOM = 18 * 1024 * 1024
    private val seen = HashSet<String>()

    /** Parts received so far, by message. */
    private val parts = HashMap<String, Array<ByteArray?>>()

    /** What became of a message left on the relay. */
    enum class Sent { Ok, Refused, NoRoom, NoAnswer }

    /** A message read from the relay; [id] goes back with the answer. */
    class Received(val id: String, val text: String)

    /** ntfy.sh takes about one request every 5 s per address once its first burst is used. */
    const val POLL_MS = 6_000L

    private fun topic(key: String, way: String): String =
        "ls-" + SyncCryptoPlatform.hmacSha256(key.encodeToByteArray(), "laststats-relay-$way".encodeToByteArray())
            .joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }.take(40)

    /** Each part: "LSP1", 16 hex characters naming the message, its number, how many there are, then the bytes. */
    private suspend fun put(key: String, way: String, id: String, text: String): Sent {
        val body = text.encodeToByteArray()
        if (body.size > ROOM) return Sent.NoRoom
        val count = maxOf(1, (body.size + PART - 1) / PART)
        for (i in 0 until count) {
            val head = "LSP1$id".encodeToByteArray() + byteArrayOf(i.toByte(), count.toByte())
            val part = SyncCrypto.encrypt(head + body.copyOfRange(i * PART, minOf(body.size, (i + 1) * PART)), key)
            var status = 0
            // A lost connection is tried again, and so is "too many requests" (429), which passes in a few
            // seconds. A file over the quota (413) frees up after 3 hours only.
            for (attempt in 1..4) {
                status = attempt {
                    syncHttp.put("$base/${topic(key, way)}") {
                        header("Filename", "data.bin")
                        setBody(part)
                    }.status.value
                } ?: 0
                if (status == 200 || status == 413) break
                if (attempt < 4) delay(POLL_MS * attempt)
            }
            if (status == 413 || status == 429) return Sent.NoRoom
            if (status != 200) return Sent.NoAnswer
        }
        return Sent.Ok
    }

    /** The next message of a channel whose parts are all there, decrypted; null when there is none yet. */
    private suspend fun take(key: String, way: String): Received? = attempt {
        val lines = syncHttp.get("$base/${topic(key, way)}/json?poll=1&since=all").bodyAsText().lines()
        for (line in lines) {
            if (line.isBlank()) continue
            val o = Json.parseToJsonElement(line).jsonObject
            val file = o["id"]?.jsonPrimitive?.content ?: continue
            val url = o["attachment"]?.jsonObject?.get("url")?.jsonPrimitive?.content ?: continue
            if (file in seen || !url.startsWith(base)) continue
            val answer = syncHttp.get(url)
            if (answer.status.value != 200) continue
            val sealed = answer.bodyAsBytes()
            seen += file
            // Anything not sealed with this key is ignored
            val part = SyncCrypto.decrypt(sealed, key) ?: continue
            if (part.size < 22 || part.decodeToString(0, 4) != "LSP1") continue
            val id = part.decodeToString(4, 20)
            val i = part[20].toInt()
            val all = parts.getOrPut(id) { arrayOfNulls(maxOf(1, part[21].toInt())) }
            if (i !in all.indices) continue
            all[i] = part.copyOfRange(22, part.size)
            if (all.any { it == null }) continue
            parts.remove(id)
            val whole = ByteArray(all.sumOf { it!!.size })
            var at = 0
            for (p in all) {
                p!!.copyInto(whole, at)
                at += p.size
            }
            return@attempt Received(id, whole.decodeToString())
        }
        null
    }

    private fun messageId(): String = SyncCryptoPlatform.random(8).joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Leaves [message] for the new device and waits for its answer: 5 minutes, a long history takes a while. */
    suspend fun send(key: String, message: String): Sent {
        val id = messageId()
        val left = put(key, "up", id, message)
        if (left != Sent.Ok) return left
        repeat(50) {
            delay(POLL_MS)
            val answer = take(key, "down")?.text
            // The answer names its message: a late one for an earlier try is not taken for this one
            if (answer == "ok:$id") return Sent.Ok
            if (answer == "no:$id") return Sent.Refused
        }
        return Sent.NoAnswer
    }

    suspend fun receive(key: String): Received? = take(key, "up")

    /** A new device that scanned a code asks for the account. */
    suspend fun ask(key: String, message: String): Boolean = put(key, "ask", messageId(), message) == Sent.Ok

    suspend fun takeAsk(key: String): Received? = take(key, "ask")

    suspend fun answer(key: String, id: String, ok: Boolean) {
        put(key, "down", messageId(), if (ok) "ok:$id" else "no:$id")
    }
}
