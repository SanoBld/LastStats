package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.data.remote.TealPlay
import kotlinx.serialization.Serializable
import okio.ByteString.Companion.encodeUtf8

/** The plays of one teal.fm account kept on the device: teal.fm has no server that counts them. */
@Serializable
data class TealSaved(
    val plays: List<TealPlay> = emptyList(),
    /** Collections downloaded down to their first record. */
    val complete: List<String> = emptyList(),
    /** Where an unfinished first download stopped, per collection. */
    val cursors: Map<String, String> = emptyMap(),
    val syncedAt: Long = 0L,
)

object TealStore {
    private fun file(did: String) = StorageIo.path(appDataDirectory(), "teal", did.encodeUtf8().md5().hex() + ".json")

    fun load(did: String): TealSaved = try {
        StorageIo.readText(file(did))?.let { AppJson.decodeFromString(TealSaved.serializer(), it) } ?: TealSaved()
    } catch (_: Exception) {
        TealSaved()
    }

    fun save(did: String, data: TealSaved) {
        StorageIo.writeText(file(did), AppJson.encodeToString(TealSaved.serializer(), data))
    }

    fun delete(did: String) = StorageIo.delete(file(did))

    fun clearAll() = StorageIo.delete(StorageIo.path(appDataDirectory(), "teal"))
}
