package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.data.model.FavFolder
import com.sanobld.laststats.data.model.FolderItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.datetime.Clock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlin.random.Random

/**
 * Folders of saved tracks. A folder holds tracks only. A track can be in several folders.
 *
 * Everything is saved in the settings under `ls_*` keys, so backups pick it up with the rest:
 *  - ls_fav_folders: list of folders
 *  - ls_folder_items: track key -> folder ids
 *  - ls_folder_item_meta: track key -> small snapshot (name, artist, image, time added)
 *  - ls_folder_order: folder id -> track keys in the order the person dragged them
 */
class FavoritesFoldersStore(private val settings: SettingsStore) {
    private val foldersSer = ListSerializer(FavFolder.serializer())
    private val assignSer = MapSerializer(String.serializer(), ListSerializer(String.serializer()))
    private val metaSer = MapSerializer(String.serializer(), FolderItem.serializer())

    private val _folders = MutableStateFlow<List<FavFolder>>(emptyList())
    private val _assign = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    private val _meta = MutableStateFlow<Map<String, FolderItem>>(emptyMap())
    private val _order = MutableStateFlow<Map<String, List<String>>>(emptyMap())

    val folders: StateFlow<List<FavFolder>> = _folders

    /** Track key -> ids of the folders that hold it. */
    val assignments: StateFlow<Map<String, List<String>>> = _assign

    /** Track key -> snapshot to show it without asking the API. */
    val meta: StateFlow<Map<String, FolderItem>> = _meta

    /** Folder id -> track keys in manual order. */
    val order: StateFlow<Map<String, List<String>>> = _order

    init {
        reload()
    }

    /** Reads everything again from the settings, for example after a restore. */
    fun reload() {
        _folders.value = decode(Prefs.favFolders, foldersSer) ?: emptyList()
        _assign.value = decode(Prefs.folderItems, assignSer) ?: emptyMap()
        _meta.value = (decode(Prefs.folderItemMeta, metaSer) ?: emptyMap()).mapValues { (k, v) -> v.copy(key = k) }
        _order.value = decode(Prefs.folderOrder, assignSer) ?: emptyMap()
    }

    private fun <T> decode(pref: StringPref, ser: kotlinx.serialization.KSerializer<T>): T? {
        val raw = settings.get(pref)
        if (raw.isEmpty()) return null
        return try {
            AppJson.decodeFromString(ser, raw)
        } catch (_: Exception) {
            null
        }
    }

    private fun persistFolders() = settings.put(Prefs.favFolders, AppJson.encodeToString(foldersSer, _folders.value))

    private fun persistAssign() = settings.put(Prefs.folderItems, AppJson.encodeToString(assignSer, _assign.value))

    private fun persistMeta() {
        // The key is the map key, so it is not written twice.
        val plain = _meta.value.mapValues { (_, v) -> v.copy(key = "") }
        settings.put(Prefs.folderItemMeta, AppJson.encodeToString(metaSer, plain))
    }

    private fun persistOrder() = settings.put(Prefs.folderOrder, AppJson.encodeToString(assignSer, _order.value))

    private fun nowMs(): Long = Clock.System.now().toEpochMilliseconds()

    // ── Folders ──────────────────────────────────────────────────────────────

    fun createFolder(name: String, emoji: String, colorValue: Long, description: String = ""): FavFolder {
        val folder = FavFolder(
            id = nowMs().toString() + Random.nextInt(100, 1000).toString(),
            name = name.trim().ifEmpty { "📁" },
            emoji = emoji,
            colorValue = colorValue,
            description = description.trim(),
        )
        _folders.update { it + folder }
        persistFolders()
        return folder
    }

    fun updateFolder(
        id: String,
        name: String? = null,
        emoji: String? = null,
        colorValue: Long? = null,
        description: String? = null,
    ) {
        _folders.update { list ->
            list.map { f ->
                if (f.id != id) f
                else f.copy(
                    name = name ?: f.name,
                    emoji = emoji ?: f.emoji,
                    colorValue = colorValue ?: f.colorValue,
                    description = description ?: f.description,
                )
            }
        }
        persistFolders()
    }

    fun deleteFolder(id: String) {
        _folders.update { list -> list.filter { it.id != id } }
        persistFolders()

        // Drop the folder from every track, then forget tracks that are in no folder any more.
        val newAssign = LinkedHashMap<String, List<String>>()
        for ((key, ids) in _assign.value) {
            val remaining = ids.filter { it != id }
            if (remaining.isNotEmpty()) newAssign[key] = remaining
        }
        _assign.value = newAssign
        persistAssign()

        _meta.update { m -> m.filterKeys { newAssign.containsKey(it) } }
        persistMeta()

        _order.update { it - id }
        persistOrder()
    }

    fun folderById(id: String): FavFolder? = _folders.value.firstOrNull { it.id == id }

    // ── Track and folder links ───────────────────────────────────────────────

    fun foldersForItem(key: String): List<String> = _assign.value[key] ?: emptyList()

    /** Sets the whole list of folders of one track. An empty list removes the track from all folders. */
    fun setFoldersForItem(key: String, folderIds: List<String>, meta: FolderItem? = null) {
        _assign.update { cur ->
            if (folderIds.isEmpty()) cur - key else cur + (key to folderIds)
        }
        persistAssign()

        _meta.update { cur ->
            when {
                folderIds.isEmpty() -> cur - key
                meta != null -> {
                    val existing = cur[key]
                    // Keep the first "added" time, so toggling a folder does not move the track to the top.
                    val addedAt = existing?.addedAt ?: meta.addedAt.takeIf { it > 0L } ?: nowMs()
                    cur + (key to meta.copy(key = key, addedAt = addedAt))
                }
                else -> cur
            }
        }
        persistMeta()
    }

    fun toggleItemInFolder(key: String, folderId: String, meta: FolderItem) {
        val current = foldersForItem(key).toMutableList()
        if (!current.remove(folderId)) current.add(folderId)
        setFoldersForItem(key, current, meta)
    }

    /** Removes a track from every folder. Used when a loved track is unloved. */
    fun clearItem(key: String) = setFoldersForItem(key, emptyList())

    /** Tracks of one folder, in no special order. */
    fun itemsInFolder(folderId: String): List<FolderItem> =
        _assign.value.entries
            .filter { folderId in it.value }
            .mapNotNull { _meta.value[it.key] }

    /** Tracks of one folder in the order the person chose. Tracks added since are put last. */
    fun orderedItemsInFolder(folderId: String): List<FolderItem> {
        val all = LinkedHashMap<String, FolderItem>()
        for (item in itemsInFolder(folderId)) all[item.key] = item
        val ordered = ArrayList<FolderItem>()
        for (key in _order.value[folderId].orEmpty()) {
            val item = all.remove(key)
            if (item != null) ordered.add(item)
        }
        ordered.addAll(all.values)
        return ordered
    }

    fun reorderFolder(folderId: String, keysInOrder: List<String>) {
        _order.update { it + (folderId to keysInOrder) }
        persistOrder()
    }

    fun countInFolder(folderId: String): Int = _assign.value.values.count { folderId in it }

    companion object {
        /** Stable key of a track. */
        fun itemKey(name: String, artist: String): String =
            artist.trim().lowercase() + "|" + name.trim().lowercase()

        /** Folder colours that stay readable on light and dark surfaces (ARGB). */
        val COLORS: List<Long> = listOf(
            0xFFE57373, 0xFFF06292, 0xFFBA68C8, 0xFF9575CD, 0xFF7986CB,
            0xFF64B5F6, 0xFF4FC3F7, 0xFF4DD0E1, 0xFF4DB6AC, 0xFF81C784,
            0xFFAED581, 0xFFDCE775, 0xFFFFD54F, 0xFFFFB74D, 0xFFA1887F,
        )

        /** Quick picks for the folder icon. Any emoji can be typed too. */
        val EMOJIS: List<String> = listOf(
            "📁", "⭐", "❤️", "🔥", "🎧", "🎤", "🎸", "🎹", "🎷", "🥁",
            "🌙", "☀️", "🌧️", "💤", "🏃", "🚗", "📚", "💪", "🎉", "😢",
        )
    }
}
