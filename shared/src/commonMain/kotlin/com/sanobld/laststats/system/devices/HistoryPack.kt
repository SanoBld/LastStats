package com.sanobld.laststats.system.devices

import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.data.local.ImportFilesStore
import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.repository.SpotifyImport
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The whole history of a device in a small form, to hand it to another one: every year, the plays imported from
 * files (Spotify, Deezer, Apple Music, YouTube Music, Amazon, CSV) and the list of those files.
 *
 * The same names come back thousands of times, so each text is written once and a play is four short numbers:
 * about 8 bytes a play, which lets years of listening fit through the relay ([DeviceRelay]).
 */
object HistoryPack {
    /** Entry names of the imported files, after the ones of a history backup. */
    private const val FILE = "file_"

    class Content(
        /** As a history backup holds it: "year_2020", "meta", "imported_2020", "imported_dz-2020". */
        val raw: Map<String, String>,
        val files: List<File>,
    )

    class File(val name: String, val source: String, val tooShort: Int, val podcasts: Int, val noArtist: Int, val plays: List<Scrobble>)

    /**
     * The history of this device, packed. [limit] is the longest text the way to the other device takes: past it
     * only the imported plays go, since the other device downloads the rest from the account. Null when even
     * those do not fit: nothing is sent in part without saying so.
     */
    suspend fun build(limit: Int = Int.MAX_VALUE): String? = withContext(Dispatchers.Default) {
        val raw = ScrobblesStore.exportRawForBackup()
        val files = ImportFilesStore.list().map { File(it.name, it.source, it.tooShort, it.podcasts, it.noArtist, ImportFilesStore.plays(it.id)) }
        val whole = encode(Content(raw, files))
        if (whole.length <= limit) return@withContext whole
        encode(Content(raw.filterKeys { it.startsWith(ImportedPlaysStore.BACKUP_PREFIX) }, files)).takeIf { it.length <= limit }
    }

    /** Puts the files of a pack on the import page. A file this device has already is left as it is. */
    suspend fun addFiles(files: List<File>) {
        if (files.isEmpty()) return
        ImportedPlaysStore.mergeLock.withLock {
            for (f in files) {
                if (f.plays.isEmpty()) continue
                val first = f.plays.minOf { it.ts }
                if (ImportFilesStore.list().any { it.name == f.name && it.source == f.source && it.firstTs == first }) continue
                ImportedPlaysStore.add(f.source, f.plays)
                ImportFilesStore.add(f.name, f.source, null, f.plays, f.tooShort, f.podcasts, f.noArtist)
            }
        }
        SpotifyImport.settle(force = true)
    }

    // ── Format ───────────────────────────────────────────────────────────────

    private class Out {
        private var bytes = ByteArray(1 shl 16)
        var size = 0
            private set

        fun byte(v: Int) {
            if (size == bytes.size) bytes = bytes.copyOf(size * 2)
            bytes[size++] = v.toByte()
        }

        fun number(v: Long) {
            var rest = v
            while (rest and 0x7FL.inv() != 0L) {
                byte((rest.toInt() and 0x7F) or 0x80)
                rest = rest ushr 7
            }
            byte(rest.toInt())
        }

        /** Small either side of zero. */
        fun signed(v: Long) = number((v shl 1) xor (v shr 63))

        fun text(s: String) {
            val b = s.encodeToByteArray()
            number(b.size.toLong())
            for (x in b) byte(x.toInt())
        }

        fun result() = bytes.copyOf(size)
    }

    private class In(private val bytes: ByteArray) {
        private var at = 0

        fun number(): Long {
            var out = 0L
            var shift = 0
            while (true) {
                val b = bytes[at++].toInt()
                out = out or ((b and 0x7F).toLong() shl shift)
                if (b and 0x80 == 0) return out
                shift += 7
            }
        }

        fun count() = number().toInt()
        fun signed() = number().let { (it ushr 1) xor -(it and 1) }

        fun text(): String {
            val n = count()
            return bytes.decodeToString(at, at + n).also { at += n }
        }
    }

    private class Entry(val name: String, val plays: List<Scrobble>?, val ok: Boolean?, val text: String)

    /** A year is {"v":2,"ok":…,"data":[plays]}, an imported year just [plays]. Anything else travels as text. */
    private fun entry(name: String, text: String): Entry {
        val parsed = runCatching {
            val e = AppJson.parseToJsonElement(text)
            val year = e as? JsonObject
            if (year != null && year["v"]?.jsonPrimitive?.content != "2") return@runCatching null
            val data = if (year != null) year.getValue("data").jsonArray else e.jsonArray
            val plays = data.map { Scrobble.fromJsonArray(it) ?: return@runCatching null }
            Entry(name, plays, year?.let { it["ok"]?.jsonPrimitive?.content != "false" }, "")
        }.getOrNull()
        return parsed ?: Entry(name, null, null, text)
    }

    private fun json(e: Entry): String {
        val plays = e.plays ?: return e.text
        val data = JsonArray(plays.map { it.toJsonArray() })
        return if (e.ok == null) data.toString()
        else JsonObject(mapOf("v" to JsonPrimitive(2), "ok" to JsonPrimitive(e.ok), "data" to data)).toString()
    }

    @OptIn(ExperimentalEncodingApi::class)
    internal fun encode(content: Content): String {
        val words = LinkedHashMap<String, Int>()
        val body = Out()
        fun word(s: String) = body.number(words.getOrPut(s) { words.size }.toLong())
        fun plays(list: List<Scrobble>) {
            body.number(list.size.toLong())
            var last = 0L
            for (p in list) {
                body.signed(p.ts - last)
                last = p.ts
                word(p.track)
                word(p.artist)
                word(p.album)
            }
        }
        body.number(content.raw.size.toLong())
        for ((name, text) in content.raw) {
            val e = entry(name, text)
            body.text(name)
            // 0: text, 1: list of plays, 2: whole year, 3: year cut short
            val kind = if (e.plays == null) 0 else if (e.ok == null) 1 else if (e.ok) 2 else 3
            body.byte(kind)
            if (e.plays == null) body.text(e.text) else plays(e.plays)
        }
        body.number(content.files.size.toLong())
        for (f in content.files) {
            body.text(FILE + f.name)
            body.text(f.source)
            body.number(f.tooShort.toLong())
            body.number(f.podcasts.toLong())
            body.number(f.noArtist.toLong())
            plays(f.plays)
        }
        val head = Out()
        head.number(words.size.toLong())
        for (w in words.keys) head.text(w)
        return Base64.encode(head.result() + body.result())
    }

    @OptIn(ExperimentalEncodingApi::class)
    internal fun decode(packed: String): Content? = runCatching {
        val input = In(Base64.decode(packed))
        val words = Array(input.count()) { input.text() }
        fun plays(): List<Scrobble> {
            var last = 0L
            return List(input.count()) {
                last += input.signed()
                Scrobble(last, words[input.count()], words[input.count()], words[input.count()])
            }
        }
        val raw = LinkedHashMap<String, String>()
        repeat(input.count()) {
            val name = input.text()
            val kind = input.count()
            raw[name] = if (kind == 0) input.text() else json(Entry(name, plays(), if (kind == 1) null else kind == 2, ""))
        }
        val files = List(input.count()) {
            val name = input.text().removePrefix(FILE)
            File(name, input.text(), input.count(), input.count(), input.count(), plays())
        }
        Content(raw, files)
    }.getOrNull()
}
