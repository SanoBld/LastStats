package com.sanobld.laststats.system.sync

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.AppJson
import com.sanobld.laststats.core.AppVisibility
import com.sanobld.laststats.core.appDataDirectory
import com.sanobld.laststats.core.asArray
import com.sanobld.laststats.core.asObject
import com.sanobld.laststats.data.local.BoolPref
import com.sanobld.laststats.data.local.CrashLogStore
import com.sanobld.laststats.data.local.ImportFilesStore
import com.sanobld.laststats.data.local.ImportedFile
import com.sanobld.laststats.data.local.ImportedPlaysStore
import com.sanobld.laststats.data.local.LongPref
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.local.StorageIo
import com.sanobld.laststats.data.local.StringPref
import com.sanobld.laststats.data.model.Scrobble
import com.sanobld.laststats.data.repository.SpotifyImport
import com.sanobld.laststats.domain.PrefetchService
import com.sanobld.laststats.system.BackupOptions
import com.sanobld.laststats.system.BackupService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** What a device can choose to share. Each device decides for itself. */
enum class SyncCategory(val id: String) {
    Account("account"),
    Look("theme"),
    Layout("dashboard"),
    Notifications("notifications"),
    Library("library"),
    General("settings"),
    History("history"),
    ;

    val pref: BoolPref get() = BoolPref("sy_cat_$id", true)
}

data class SyncStatus(
    val running: Boolean = false,
    /** Null when the last pass went well. */
    val error: SyncError? = null,
    /** Epoch milliseconds of the last pass that went well, 0 for never. */
    val lastSync: Long = 0,
)

@Serializable
private data class SyncState(
    val stamps: MutableMap<String, SyncStamp> = mutableMapOf(),
    /** Groups that have synced once on this device. */
    val joined: MutableSet<String> = mutableSetOf(),
    /** History files as they were at the last pass: cloud revision and local shape. */
    val history: MutableMap<String, String> = mutableMapOf(),
    var lastBackup: Long = 0,
)

/**
 * Keeps the person's devices alike through their own WebDAV server. Devices never talk to
 * each other: each one merges what the cloud holds with what it holds, so they can be anywhere, in any order.
 */
object CloudSync {
    /** "" (off) or "dav". Sync settings start with "sy_": they are never synced nor backed up. */
    val provider = StringPref("sy_provider")
    val davUrl = StringPref("sy_dav_url")
    val davUser = StringPref("sy_dav_user")
    val davPassword = StringPref("sy_dav_pass")
    /** Optional password that encrypts the account file (keys and tokens) in the cloud. */
    val password = StringPref("sy_pass")
    /** Do not download scrobbles in the background: take the ones another device put in the cloud. */
    val historyFromCloud = BoolPref("sy_history_from_cloud", false)
    /** Also keep dated backup zips in the cloud (sync repeats deletions, a backup does not). */
    val cloudBackup = BoolPref("sy_cloud_backup", false)
    private val lastSync = LongPref("sy_last", 0L)

    private const val BACKUP_EVERY = 7 * 86_400_000L
    private const val BACKUPS_KEPT = 4
    private const val SEP = '\u001E'

    /** Lists and maps merged item by item. */
    private val itemKeys = setOf(
        "ls_accounts", "ls_fav_profiles", "ls_fav_friends", "ls_friend_links", "ls_friend_links_no", "ls_fav_folders",
        "ls_folder_items", "ls_folder_item_meta", "ls_folder_order",
    )
    private val mapKeys = setOf("ls_folder_items", "ls_folder_item_meta", "ls_folder_order")

    /** The login of a device is only filled in when it has none: switching account on one never switches the others. */
    private val adoptOnly = setOf(
        "ls_username", "ls_apikey", "ls_active_account", "ls_source", "ls_lb_username", "ls_lb_token",
        "ls_sono_username", "ls_sono_token", "ls_teal_handle", "ls_teal_did", "ls_teal_pds", "ls_secret_key", "ls_session_key",
    )

    private val settings get() = AppContainer.instance.settings
    private val stateFile by lazy { StorageIo.path(appDataDirectory(), "cloud_sync.json") }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lock = Mutex()
    private var installed = false

    private val _status = MutableStateFlow(SyncStatus())
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    fun connected(): Boolean = settings.get(provider).isNotEmpty()

    fun enabled(c: SyncCategory): Boolean = settings.get(c.pref)

    private fun store(): CloudStore = when (settings.get(provider)) {
        "dav" -> WebDavStore(settings.get(davUrl), settings.get(davUser), settings.get(davPassword))
        else -> throw SyncException(SyncError.Config)
    }

    /** Called once at start-up. Syncs at launch, after each change, and now and then while the app is open. */
    @OptIn(FlowPreview::class)
    fun install() {
        if (installed) return
        installed = true
        dropGoogleDrive()
        _status.value = SyncStatus(lastSync = settings.get(lastSync))
        scope.launch {
            AppContainer.instance.storageReady.first { it }
            combine(AppVisibility.visible, settings.flow(provider)) { v, p -> v && p.isNotEmpty() }
                .distinctUntilChanged().collectLatest { on ->
                    while (on) {
                        sync()
                        delay(15 * 60_000L)
                    }
                }
        }
        scope.launch {
            // A change of a synced setting goes out a few seconds later
            settings.snapshot.map { p -> p.asMap().filterKeys { BackupService.categoryOf(it.name) != null }.hashCode() }
                .distinctUntilChanged().drop(1).debounce(5_000).collect { if (connected()) sync(history = false) }
        }
        scope.launch {
            ScrobblesStore.revision.drop(1).debounce(30_000).collect { if (connected() && AppVisibility.visible.value) sync() }
        }
    }

    /** Google Drive sync was removed: a device connected to it goes back to "off", its sign-in erased. */
    private fun dropGoogleDrive() {
        if (settings.get(provider) == "drive") {
            settings.remove(provider)
            settings.remove(lastSync)
            StorageIo.delete(stateFile)
        }
        for (name in listOf("sy_g_refresh", "sy_g_access", "sy_g_email", "sy_g_pending")) settings.remove(StringPref(name))
        settings.remove(LongPref("sy_g_exp"))
    }

    /**
     * One full pass. [deviceWins] is used when connecting: true keeps this device's values over the cloud's.
     * Never throws: the result shows in [status].
     */
    suspend fun sync(history: Boolean = true, deviceWins: Boolean = false): Boolean = lock.withLock {
        if (!connected()) return false
        _status.value = _status.value.copy(running = true)
        val error = try {
            withContext(Dispatchers.Default) { run(store(), history, deviceWins) }
        } catch (e: CancellationException) {
            _status.value = _status.value.copy(running = false)
            throw e
        } catch (e: SyncException) {
            e.kind
        } catch (e: Exception) {
            CrashLogStore.logErrorBlocking(e, "cloud sync")
            SyncError.Network
        }
        if (error == null) settings.put(lastSync, now())
        _status.value = SyncStatus(error = error, lastSync = settings.get(lastSync))
        error == null
    }

    /**
     * Sets, changes or removes (empty) the password of the account file. False when the file is protected by
     * another password that this device does not know.
     */
    suspend fun changePassword(new: String): Boolean {
        val ok = lock.withLock {
            val store = store()
            val name = "${SyncCategory.Account.id}.json"
            val bytes = if (name in store.list()) store.read(name) else null
            if (bytes != null && !(SyncCrypto.isEncrypted(bytes) && SyncCrypto.decrypt(bytes, new) != null)) {
                val plain = (if (SyncCrypto.isEncrypted(bytes)) SyncCrypto.decrypt(bytes, settings.get(password)) else bytes)
                    ?: return@withLock false
                store.write(name, if (new.isEmpty()) plain else SyncCrypto.encrypt(plain, new))
            }
            settings.put(password, new)
            true
        }
        if (ok) sync()
        return ok
    }

    /** True when the cloud already holds settings: connecting then asks which side wins. */
    suspend fun cloudHasData(): Boolean = withContext(Dispatchers.Default) {
        store().list().keys.any { it.endsWith(".json") }
    }

    private fun loadState(): SyncState = StorageIo.readText(stateFile)?.let {
        runCatching { AppJson.decodeFromString(SyncState.serializer(), it) }.getOrNull()
    } ?: SyncState()

    private fun saveState(s: SyncState) = StorageIo.writeText(stateFile, AppJson.encodeToString(SyncState.serializer(), s))

    /** Forgets the cloud. Nothing is deleted there. */
    suspend fun disconnect() = lock.withLock {
        settings.remove(provider)
        settings.remove(davPassword)
        settings.remove(password)
        StorageIo.delete(stateFile)
        settings.remove(lastSync)
        _status.value = SyncStatus()
    }

    /** A new connection starts from a clean memory: old memory would read as deletions. */
    suspend fun forgetMemory() = lock.withLock { StorageIo.delete(stateFile) }

    /** Removes every LastStats file from the cloud, then disconnects. */
    suspend fun wipe() {
        lock.withLock {
            val store = store()
            for (name in store.list().keys) store.delete(name)
        }
        disconnect()
    }

    private suspend fun run(store: CloudStore, history: Boolean, deviceWins: Boolean): SyncError? {
        val state = loadState()
        val files = store.list()
        var error: SyncError? = null
        for (c in SyncCategory.entries) {
            if (c == SyncCategory.History || !enabled(c)) continue
            if (!syncSettings(store, files, state, c, deviceWins)) error = SyncError.Password
            saveState(state)
        }
        if (history && enabled(SyncCategory.History)) {
            syncImports(store, files, state)
            saveState(state)
            syncHistory(store, files, state)
            saveState(state)
        }
        if (history && settings.get(cloudBackup)) backup(store, files, state)
        saveState(state)
        return error
    }

    // ── Settings ─────────────────────────────────────────────────────────────

    /** The values of a group on this device, lists and maps cut into items. */
    private fun values(c: SyncCategory): Map<String, JsonElement> {
        val out = LinkedHashMap<String, JsonElement>()
        for ((key, raw) in settings.asMap()) {
            if (BackupService.categoryOf(key) != c) continue
            val v = BackupService.jsonValue(key, raw) ?: continue
            if (key !in itemKeys) out[key] = v else items(key, v).forEach { (id, item) -> out["$key$SEP$id"] = item }
        }
        return out
    }

    private fun parsed(v: JsonElement): JsonElement =
        if (v is JsonPrimitive && v.isString) runCatching { AppJson.parseToJsonElement(v.content) }.getOrDefault(v) else v

    private fun text(v: JsonElement?): String = (v as? JsonPrimitive)?.contentOrNull.orEmpty()

    private fun items(key: String, v: JsonElement): Map<String, JsonElement> = when (val e = parsed(v)) {
        is JsonObject -> e
        is JsonArray -> e.associateBy { item ->
            if (item is JsonObject) text(item["id"]).ifEmpty { text(item["username"]).lowercase() } else text(item)
        }
        else -> emptyMap()
    }

    /** Puts the changed items back into the list or map, keeping the order of this device. */
    private fun rebuild(key: String, changes: Map<String, JsonElement>): JsonElement {
        val current = settings.asMap()[key]?.let { BackupService.jsonValue(key, it) }
        val all = LinkedHashMap(current?.let { items(key, it) }.orEmpty())
        for ((id, v) in changes) if (v is JsonNull) all.remove(id) else all[id] = v
        val joined: JsonElement = if (key in mapKeys) JsonObject(all) else JsonArray(all.values.toList())
        return JsonPrimitive(joined.toString())
    }

    private val entries = MapSerializer(String.serializer(), SyncEntry.serializer())

    /** False when the group is encrypted in the cloud and the password is missing or wrong. */
    private suspend fun syncSettings(store: CloudStore, files: Map<String, String>, state: SyncState, c: SyncCategory, deviceWins: Boolean): Boolean {
        val name = "${c.id}.json"
        val pass = if (c == SyncCategory.Account) settings.get(password) else ""
        var encrypted = false
        var remote: Map<String, SyncEntry> = emptyMap()
        if (name in files) {
            val bytes = store.read(name) ?: throw SyncException(SyncError.Server)
            encrypted = SyncCrypto.isEncrypted(bytes)
            val plain = if (encrypted) SyncCrypto.decrypt(bytes, pass) ?: return false else bytes
            // An unreadable file is left alone rather than replaced by this device's values only
            remote = runCatching { AppJson.decodeFromString(entries, plain.decodeToString()) }.getOrNull()
                ?: throw SyncException(SyncError.Server)
        }

        val current = values(c)
        val prefix = "${c.id}|"
        // A setting that moved to another group is left as it is in this group's file, never read as deleted
        fun ours(k: String) = BackupService.categoryOf(k.substringBefore(SEP)) == c
        val foreign = remote.filterKeys { !ours(it) }
        val known = remote.filterKeys { ours(it) }
        val stamps = state.stamps.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }.filterKeys { ours(it) }.toMutableMap()
        SyncMerge.stamp(current, stamps, state.joined.contains(c.id), now())
        if (deviceWins) for ((k, s) in stamps.toMap()) stamps[k] = s.copy(t = maxOf(now(), (remote[k]?.t ?: 0L) + 1))
        val result = SyncMerge.merge(current, stamps, known)

        apply(c, result.apply, current, result.cloud)

        // What is really on the device now is what the next pass compares with
        val after = values(c)
        for (k in result.apply.keys) stamps[k] = SyncStamp(after[k]?.toString(), stamps[k]?.t ?: 0L)
        state.stamps.keys.removeAll { it.startsWith(prefix) }
        for ((k, s) in stamps) state.stamps[prefix + k] = s

        if (result.cloud != known || (pass.isNotEmpty() && !encrypted && name in files)) {
            val plain = AppJson.encodeToString(entries, foreign + result.cloud).encodeToByteArray()
            store.write(name, if (pass.isNotEmpty()) SyncCrypto.encrypt(plain, pass) else plain)
        }
        state.joined.add(c.id)
        return true
    }

    private fun apply(c: SyncCategory, changes: Map<String, JsonElement>, current: Map<String, JsonElement>, cloud: Map<String, SyncEntry>) {
        if (changes.isEmpty()) return
        val hadUser = settings.get(Prefs.username)
        // Keys and sessions of another user are of no use to this one
        val otherUser = c == SyncCategory.Account && hadUser.isNotEmpty() &&
            text(cloud["ls_username"]?.v).let { it.isNotEmpty() && !it.equals(hadUser, ignoreCase = true) }
        val out = LinkedHashMap<String, JsonElement>()
        val grouped = LinkedHashMap<String, LinkedHashMap<String, JsonElement>>()
        for ((k, v) in changes) {
            val key = k.substringBefore(SEP)
            if (key in adoptOnly) {
                val mine = text(current[key])
                if (v is JsonNull || otherUser || (mine.isNotEmpty() && mine != "0")) continue
            }
            if (SEP in k) grouped.getOrPut(key) { LinkedHashMap() }[k.substringAfter(SEP)] = v else out[key] = v
        }
        for ((key, items) in grouped) out[key] = rebuild(key, items)
        if (out.isEmpty()) return
        BackupService.applySynced(out)
    }

    // ── History ──────────────────────────────────────────────────────────────

    /** The history belongs to an account: each one has its own files. */
    private fun historyPrefix(): String? {
        val user = settings.get(Prefs.username)
        if (user.isEmpty()) return null
        val clean = user.lowercase().map { if (it.isLetterOrDigit() && it.code < 128) it else '-' }.joinToString("")
        val src = settings.get(Prefs.source).ifEmpty { "lfm" }
        return "h_${src}_${clean}_"
    }

    private fun parsePlays(text: String): List<Scrobble> = runCatching {
        val root = AppJson.parseToJsonElement(text)
        val data = root.asArray() ?: root.asObject()?.get("data").asArray()
        data.orEmpty().mapNotNull { Scrobble.fromJsonArray(it) }
    }.getOrDefault(emptyList())

    private fun encodePlays(plays: List<Scrobble>) = JsonArray(plays.map { it.toJsonArray() }).toString().encodeToByteArray()

    private suspend fun syncHistory(store: CloudStore, files: Map<String, String>, state: SyncState) {
        val prefix = historyPrefix() ?: return
        ScrobblesStore.init()
        val remoteYears = files.keys.filter { it.startsWith(prefix) }.mapNotNull { it.removePrefix(prefix).removeSuffix(".json").toIntOrNull() }
        // Plays that only come from imported files travel with their file (see syncImports), so removing a file works
        val service = ImportedPlaysStore.serviceKeys()
        val fromFiles = ImportedPlaysStore.everything().values.flatten().mapTo(HashSet()) { ImportedPlaysStore.key(it) }.apply { removeAll(service) }
        var pulled = false
        for (year in (remoteYears + ScrobblesStore.getCachedYears()).distinct().sorted()) {
            val name = "$prefix$year.json"
            val cached = ScrobblesStore.isYearCached(year)
            var local = ScrobblesStore.getRecords(year).orEmpty()
            var complete = cached && ScrobblesStore.isYearComplete(year)
            val rev = files[name]
            fun shape() = "$rev|${local.size}|${local.lastOrNull()?.ts ?: 0}|$complete"
            if (rev != null && rev.isNotEmpty() && state.history[name] == shape()) continue

            var remote: List<Scrobble> = emptyList()
            var remoteComplete = false
            if (rev != null) {
                val text = store.read(name)?.decodeToString() ?: throw SyncException(SyncError.Server)
                remote = parsePlays(text)
                remoteComplete = runCatching { text(AppJson.parseToJsonElement(text).asObject()?.get("ok")) != "false" }.getOrDefault(false)
                val merged = ScrobblesStore.mergeImported(local, remote)
                if (merged.size != local.size || (!complete && remoteComplete)) {
                    complete = complete || remoteComplete
                    ScrobblesStore.setYear(year, merged, complete)
                    local = merged
                    pulled = true
                }
            }
            val mine = local.filter { ImportedPlaysStore.key(it) !in fromFiles }
            var newRev = rev
            if (mine.isNotEmpty() && (mine.size != remote.size || (complete && !remoteComplete))) {
                val body = """{"v":2,"ok":$complete,"data":""" + encodePlays(mine).decodeToString() + "}"
                newRev = store.write(name, body.encodeToByteArray())
            }
            state.history[name] = "$newRev|${local.size}|${local.lastOrNull()?.ts ?: 0}|$complete"
        }
        if (pulled) {
            SpotifyImport.settle(force = true)
            PrefetchService.clearTopLists()
        }
    }

    /** A file imported on one device is imported on the others, and removing it removes it everywhere. */
    private suspend fun syncImports(store: CloudStore, files: Map<String, String>, state: SyncState) {
        fun unit(f: ImportedFile) = "${f.source}|${f.name}|${f.firstTs}"
        fun blob(unit: String) = "imp_" + ZipWriter.crc32(unit.encodeToByteArray()).toUInt().toString(16) + ".json"
        val index = "imports.json"
        val remote = if (index in files) {
            val text = store.read(index)?.decodeToString() ?: throw SyncException(SyncError.Server)
            runCatching { AppJson.decodeFromString(entries, text) }.getOrNull() ?: throw SyncException(SyncError.Server)
        } else emptyMap()

        fun local(): Map<String, JsonElement> = ImportFilesStore.list().associate {
            unit(it) to JsonObject(mapOf("name" to JsonPrimitive(it.name), "source" to JsonPrimitive(it.source), "plays" to JsonPrimitive(it.plays)))
        }

        val current = local()
        val prefix = "imports|"
        val stamps = state.stamps.filterKeys { it.startsWith(prefix) }.mapKeys { it.key.removePrefix(prefix) }.toMutableMap()
        SyncMerge.stamp(current, stamps, state.joined.contains("imports"), now())
        val result = SyncMerge.merge(current, stamps, remote)

        for ((u, v) in result.apply) {
            val here = ImportFilesStore.list().firstOrNull { unit(it) == u }
            if (v is JsonNull) {
                if (here != null) SpotifyImport.removeFile(here)
                continue
            }
            val o = v as? JsonObject ?: continue
            val plays = store.read(blob(u))?.decodeToString()?.let { parsePlays(it) }.orEmpty()
            if (plays.isEmpty()) continue
            val source = text(o["source"])
            ImportedPlaysStore.mergeLock.withLock {
                ImportedPlaysStore.add(source, plays)
                ImportFilesStore.add(text(o["name"]), source, null, plays, 0, 0, 0)
            }
        }
        if (result.apply.isNotEmpty()) SpotifyImport.settle(force = true)

        for (f in ImportFilesStore.list()) {
            val u = unit(f)
            val there = text((remote[u]?.v as? JsonObject)?.get("plays")).toIntOrNull()
            if (blob(u) !in files || there != f.plays) store.write(blob(u), encodePlays(ImportFilesStore.plays(f.id)))
        }
        for ((u, e) in result.cloud) if (e.v is JsonNull && blob(u) in files) store.delete(blob(u))

        val after = local()
        for (k in result.apply.keys) stamps[k] = SyncStamp(after[k]?.toString(), stamps[k]?.t ?: 0L)
        state.stamps.keys.removeAll { it.startsWith(prefix) }
        for ((k, s) in stamps) state.stamps[prefix + k] = s
        if (result.cloud != remote) store.write(index, AppJson.encodeToString(entries, result.cloud).encodeToByteArray())
        state.joined.add("imports")
    }

    // ── Dated backups ────────────────────────────────────────────────────────

    private suspend fun backup(store: CloudStore, files: Map<String, String>, state: SyncState) {
        if (now() - state.lastBackup < BACKUP_EVERY || historyPrefix() == null) return
        val pass = settings.get(password)
        // Without a password the keys stay out of the file
        val zip = BackupService.buildBackupZip(
            BackupOptions(includeApiKey = pass.isNotEmpty(), includeSecretKey = pass.isNotEmpty(), includeScrobbles = true),
        )
        val now = now()
        store.write("backup_$now.zip" + if (pass.isNotEmpty()) ".enc" else "", if (pass.isNotEmpty()) SyncCrypto.encrypt(zip, pass) else zip)
        state.lastBackup = now
        files.keys.filter { it.startsWith("backup_") }.sortedDescending().drop(BACKUPS_KEPT - 1).forEach { store.delete(it) }
    }

    /** The newest dated backup of the cloud, decrypted, or null. */
    suspend fun latestBackup(): ByteArray? = lock.withLock {
        val store = store()
        val name = store.list().keys.filter { it.startsWith("backup_") }.maxOrNull() ?: return null
        val bytes = store.read(name) ?: return null
        if (SyncCrypto.isEncrypted(bytes)) SyncCrypto.decrypt(bytes, settings.get(password)) else bytes
    }

    private fun now() = Clock.System.now().toEpochMilliseconds()
}
