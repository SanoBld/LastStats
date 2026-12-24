package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.data.model.Scrobble
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray

/** One imported file: what it was and what it brought. */
@Serializable
data class ImportedFile(
    val id: String,
    val name: String,
    val source: String,
    /** Unix seconds of the import. */
    val importedAt: Long,
    val bytes: Long,
    val plays: Int,
    val tooShort: Int = 0,
    val podcasts: Int = 0,
    val noArtist: Int = 0,
    val firstTs: Long = 0,
    val lastTs: Long = 0,
    /** Plays kept from the file, by year. */
    val years: Map<Int, Int> = emptyMap(),
)

/**
 * The files imported on this device: a list of them, a copy of each file, and the plays each one brought (so a
 * single file can be taken out again).
 */
object ImportFilesStore {
    private val dir by lazy { StorageIo.path(appDataDirectory(), "imports") }
    private val index get() = dir / "index.json"
    private val serializer = ListSerializer(ImportedFile.serializer())

    fun tmpDir(): String = (dir / "tmp").toString()

    /** Newest first. */
    fun list(): List<ImportedFile> {
        val text = StorageIo.readText(index) ?: return emptyList()
        return try {
            AppJson.decodeFromString(serializer, text).sortedByDescending { it.importedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(files: List<ImportedFile>) {
        StorageIo.writeText(index, AppJson.encodeToString(serializer, files))
    }

    private fun playsFile(id: String) = dir / "$id.plays.json"

    /** Records an import. The same file imported again replaces its earlier entry. */
    suspend fun add(name: String, source: String, original: ByteArray?, plays: List<Scrobble>, tooShort: Int, podcasts: Int, noArtist: Int) =
        withContext(Dispatchers.Default) {
            val size = original?.size?.toLong() ?: 0L
            val before = list()
            val same = before.filter { it.name == name && it.bytes == size && it.source == source }
            // A second import of the same file can bring other years: they add up
            val all = (same.flatMap { plays(it.id) } + plays).distinctBy { ImportedPlaysStore.key(it) }.sortedBy { it.ts }
            val now = Clock.System.now().toEpochMilliseconds()
            val id = same.firstOrNull()?.id ?: "f$now"
            same.drop(1).forEach { delete(it.id) }
            StorageIo.writeText(playsFile(id), JsonArray(all.map { it.toJsonArray() }).toString())
            if (original != null) StorageIo.writeAtomic(dir / "$id.original", original)
            val tz = TimeZone.currentSystemDefault()
            val years = all.groupBy { Instant.fromEpochSeconds(it.ts).toLocalDateTime(tz).year }.mapValues { it.value.size }
            val entry = ImportedFile(
                id, name, source, now / 1000, size, all.size, tooShort, podcasts, noArtist,
                all.firstOrNull()?.ts ?: 0L, all.lastOrNull()?.ts ?: 0L, years,
            )
            save(list().filter { it.id != id } + entry)
        }

    /** The plays a file brought. */
    fun plays(id: String): List<Scrobble> {
        val text = StorageIo.readText(playsFile(id)) ?: return emptyList()
        return try {
            AppJson.parseToJsonElement(text).asArray()?.mapNotNull { Scrobble.fromJsonArray(it) } ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** Takes a file off the list, with its copy. Its plays are handled by the caller. */
    fun delete(id: String) {
        StorageIo.delete(playsFile(id))
        StorageIo.delete(dir / "$id.original")
        save(list().filter { it.id != id })
    }

    fun clear() {
        StorageIo.clearDir(dir)
    }
}
