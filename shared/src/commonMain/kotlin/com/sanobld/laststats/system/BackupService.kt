package com.sanobld.laststats.system

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.Service
import com.sanobld.laststats.core.LocaleManager
import com.sanobld.laststats.core.forEachZipEntry
import com.sanobld.laststats.core.looksLikeZip
import com.sanobld.laststats.data.local.ImportFilesStore
import com.sanobld.laststats.system.sync.SyncCategory
import com.sanobld.laststats.system.sync.ZipWriter
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.AccountEntry
import com.sanobld.laststats.data.local.CustomFontStore
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobbleImportCheck
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.remote.InternalKeys
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.LbAuth
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.domain.LibraryMerge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

/** What to put in a backup file. */
data class BackupOptions(
    val includeApiKey: Boolean = true,
    val includeSecretKey: Boolean = true,
    val includeFolders: Boolean = true,
    val includeThemes: Boolean = true,
    val includeLibrary: Boolean = true,
    val includeDashboard: Boolean = true,
    val includeNotifications: Boolean = true,
    val includeProfiles: Boolean = true,
    /** Puts the whole listening history in the file too (can be big). */
    val includeScrobbles: Boolean = false,
    /** The Spotify login used for the Canvas videos. Null: goes with [includeSecretKey]. */
    val includeSpotify: Boolean? = null,
)

class BackupResult(
    val success: Boolean,
    val username: String? = null,
    val apiKey: String? = null,
    /** The main service is not Last.fm. */
    val isListenBrainz: Boolean = false,
)

/** A quick look at a backup file, to ask what to restore before anything is applied. */
class BackupPreview(
    val raw: String,
    val hasApiKey: Boolean,
    val hasSecretKey: Boolean,
    val username: String? = null,
    /** Epoch milliseconds of the backup date, null when unknown. */
    val exportedAt: Long? = null,
    val hasScrobbles: Boolean = false,
    /** The main service of the file. */
    val service: Service = Service.LFM,
) {
    val isListenBrainz: Boolean get() = service == Service.LB
}

/** What to do with years of history that failed the check. */
enum class ScrobbleConflictMode {
    /** Import everything, broken years included. */
    KeepAnyway,

    /** Import no history at all, keep what is on the device. */
    CancelScrobbles,

    /** Skip the broken years: the next sync downloads them again. */
    SkipAndRefetch,
}

/**
 * KEEP IN SYNC WITH THE WEBSITE: the backup files are also written and read by site/js/backup-format.js.
 * A change to the file names, the JSON fields, the history keys or scrobbles.csv goes in both places.
 *
 * Export and import of the settings. Every key that starts with "ls_" is saved automatically (minus a short
 * list of runtime values), so a new setting is backed up without touching this file.
 */
object BackupService {
    private val excluded = setOf(
        "ls_last_update_check", "ls_last_notified_update_version", "ls_last_artwork_color", "ls_update_check",
        "ls_news_check", "ls_recap_check", "ls_milestone_check", "ls_notif_daily_last_day",
        "ls_notif_weekly_last_week", "ls_notif_grand_last", "ls_notif_milestone_last_count",
        "ls_notif_news_last_id", "ls_notif_year_last", "ls_story_last_seen_date", "ls_auto_backup_last",
        "ls_auto_backup_task", "ls_scrobble_sync_task", "ls_widget_refresh_task", "ls_fav_stat_migrated",
        "ls_news_readall_pending", "ls_local_update_news", "ls_update_pending_ver",
        "ls_api_usage_v1",
        // The look saved while the share style of the year recap is tried: a runtime copy, never restored
        "ls_year_style_backup",
        // The installer kept for a pending update: a file of this device only
        "ls_update_kept_url", "ls_update_kept_at",
        "ls_cache_owner", "ls_session_only", "ls_merge_pending",
        // Short-lived values of the Spotify web player never go in a file (the login itself is a secret, below).
        // Each device draws its own built-in key. A folder path only exists on the device that chose it.
        "ls_internal_key", "ls_auto_backup_dir", "ls_spotify_token", "ls_spotify_client_token",
        "ls_spotify_token_exp", "ls_spotify_search_tpl", "ls_spotify_canvas_hash", "ls_spotify_canvas_hash_at",
    )

    private val folderKeys = setOf("ls_fav_folders", "ls_folder_items", "ls_folder_item_meta", "ls_folder_order")

    private val themeKeys = setOf(
        "ls_theme", "ls_accent", "ls_use_dynamic_color", "ls_use_nowplaying_color", "ls_nowplaying_fallback_color",
        "ls_theme_style", "ls_oled_mode", "ls_color_harmony", "ls_artwork_color_theme", "ls_keep_last_artwork_color",
        "ls_living_artwork", "ls_motion_artwork", "ls_motion_blur", "ls_motion_source", "ls_motion_order",
        "ls_motion_quality", "ls_motion_tracks", "ls_motion_albums", "ls_motion_artists", "ls_image_shape",
        "ls_nav_labels", "ls_rail_collapsed", "ls_pc_mode", "ls_widget_tint", "ls_widget_bg", "ls_widget_images", "ls_year_share_profile",
        "ls_use_daynight_accent", "ls_accent_dark", "ls_daynight_use_hours", "ls_daynight_day_start_hour",
        "ls_daynight_night_start_hour", "ls_year_bg", "ls_year_sum_bg", "ls_year_cover_colours2", "ls_year_own_colour",
        // Pictures: logos in place of names, their order of sources, the look of a shared artist card
        "ls_artist_logos", "ls_share_artist_style", "ls_img_order",
        // Also part of the look: font (custom one included), floating bar, moving covers on the dashboard
        "ls_app_font", "ls_custom_font_b64", "ls_custom_font_name", "ls_nav_floating", "ls_nav_style", "ls_dash_motion",
        "ls_motion_yt_dash", "ls_last_artwork_color",
        // The rest of the Appearance settings: text size, animations, card outline, lyrics, vibrations
        "ls_text_scale", "ls_anim_level", "ls_card_border", "ls_preview_lyrics", "ls_haptic_feedback",
        "ls_preview_haptics", "ls_year_haptics", "ls_year_auto_play", "ls_trend_mode",
    )

    /** Look settings that depend on the screen or the phone: in the file, never pushed to another device. */
    private val ownScreenKeys = setOf("ls_text_scale", "ls_anim_level")

    /** The launcher icon is not a setting (the system holds it): it gets this name in a backup file. */
    private const val APP_ICON_KEY = "ls_app_icon"

    private val libraryKeys = setOf("ls_merge_versions", "ls_split_collabs")

    private val dashboardKeys = setOf(
        "ls_header_source", "ls_header_animation", "ls_header_period", "ls_header_blur", "ls_header_custom_url",
        "ls_header_music_anim", "ls_header_fallback_enabled", "ls_header_fallback_type", "ls_header_fallback_period",
        "ls_header_fallback_url", "ls_show_nowplay", "ls_show_stats", "ls_show_recent", "ls_show_discover",
        "ls_show_friends", "ls_show_favorites", "ls_dashboard_chart", "ls_stat_cards", "ls_section_order",
        "ls_infinite_scroll", "ls_discover_smart", "ls_discover_solo", "ls_discover_sources", "ls_startup_tab",
        // Activity card and coloured stat cards
        "ls_show_pulse", "ls_pulse_period", "ls_pulse_tiles", "ls_dash_colorful", "ls_header_local_b64",
        // Charts page
        "ls_charts_hidden", "ls_charts_pinned", "ls_charts_hours",
    )

    private val notificationKeys = setOf(
        "ls_notif_news_enabled", "ls_notif_sync_enabled", "ls_notif_sync_progress_detail", "ls_notif_download_enabled",
        "ls_notif_daily_enabled", "ls_notif_daily_hour", "ls_notif_daily_min", "ls_notif_weekly_enabled",
        "ls_notif_weekly_day", "ls_notif_weekly_hour", "ls_notif_weekly_min", "ls_notif_milestone_enabled",
        "ls_notif_milestone_interval", "ls_notif_sync_full_enabled", "ls_notif_grand_enabled", "ls_show_news_badge", "ls_show_loved_badge",
        "ls_auto_update_check", "ls_beta_channel", "ls_scrobble_sync_enabled", "ls_scrobble_sync_freq_hours",
    )

    private val profileKeys = setOf("ls_fav_profiles", "ls_fav_friends", "ls_friends_combine", "ls_friends_same_name", "ls_friends_sync_interval_h", "ls_friend_links", "ls_friend_links_no")

    private val loginKeys = setOf(
        "ls_apikey", "ls_username", "ls_accounts", "ls_active_account", "ls_lb_token", "ls_lb_username",
        "ls_sono_token", "ls_sono_username", "ls_teal_handle", "ls_teal_did", "ls_teal_pds",
        // Other connected services: their accounts go with the logins
        "ls_merge_lfm_user", "ls_merge_lfm_key",
    )

    private const val SPOTIFY_LOGIN = "ls_spotify_sp_dc"
    private val secretKeys = setOf("ls_secret_key", "ls_session_key", SPOTIFY_LOGIN)

    /** Settings stored as a JSON array text here, and written as a real array in the file (same as the old app). */
    private val listKeys = setOf(
        "ls_section_order", "ls_stat_cards", "ls_discover_sources", "ls_discover_solo", "ls_fav_profiles",
        "ls_fav_friends", "ls_friend_links", "ls_friend_links_no", "ls_recent_items", "ls_recent_searches", "ls_news_seen",
        "ls_pulse_tiles",
    )

    /** Settings read as decimals (DoublePref). */
    private val doubleKeys = setOf("ls_text_scale", "ls_header_blur")

    private val json = Json { ignoreUnknownKeys = true }

    private val settings get() = AppContainer.instance.settings
    private val accounts get() = AppContainer.instance.accounts

    /** Settings that belong to one device (screen, battery, folders, background work): never synced. */
    private val deviceOnly = setOf(
        "ls_pc_mode", "ls_rail_collapsed", "ls_text_scale", "ls_lite_mode", "ls_eco_mode_manual", "ls_eco_mode_auto",
        "ls_eco_mode_threshold", "ls_eco_mode_system", "ls_anim_level", "ls_motion_quality", "ls_auto_backup_enabled",
        "ls_auto_backup_freq", "ls_auto_backup_include_scrobbles", "ls_scrobble_sync_enabled",
        "ls_scrobble_sync_freq_hours", "ls_max_storage_bytes", "ls_max_video_bytes", "ls_max_api_bytes",
        "ls_api_limiter", "ls_cache_source", "ls_charts_tab", "ls_discover_shown", "ls_discover_taps",
        "ls_discover_lastfirst_p", "ls_discover_lastfirst_g", "ls_discover_v2", "ls_new_user_defaults",
        "ls_fav_default_off_migrated", "ls_recent_items", "ls_recent_searches",
    )

    /** The sync group of a setting, or null when it stays on this device. */
    internal fun categoryOf(key: String): SyncCategory? = when {
        !key.startsWith("ls_") || key in excluded || key in deviceOnly -> null
        key in loginKeys || key in secretKeys -> SyncCategory.Account
        key in themeKeys -> SyncCategory.Look
        key in dashboardKeys -> SyncCategory.Layout
        key in notificationKeys || key.startsWith("ls_notif_") -> SyncCategory.Notifications
        key in folderKeys || key in libraryKeys || key in profileKeys -> SyncCategory.Library
        else -> SyncCategory.General
    }

    internal fun jsonValue(key: String, v: Any): JsonElement? = toJson(key, v)

    /** Writes synced values (JsonNull: removes the setting), then puts them to work. */
    internal fun applySynced(values: Map<String, JsonElement>) {
        settings.putAll { m ->
            for ((key, v) in values) {
                if (v is JsonNull) {
                    @Suppress("UNCHECKED_CAST")
                    m.asMap().keys.filter { it.name == key }.forEach { m.remove(it as androidx.datastore.preferences.core.Preferences.Key<Any>) }
                } else if (key in listKeys && v is JsonPrimitive && v.isString) {
                    m[stringPreferencesKey(key)] = v.content
                } else {
                    writeValue(m, key, v)
                }
            }
        }
        fixInternalKeys()
        reloadRuntime()
    }

    private fun keepKey(key: String, o: BackupOptions): Boolean {
        if (!key.startsWith("ls_")) return false
        if (excluded.contains(key)) return false
        if (!o.includeApiKey && loginKeys.contains(key)) return false
        if (key == SPOTIFY_LOGIN) {
            if (!(o.includeSpotify ?: o.includeSecretKey)) return false
        } else if (!o.includeSecretKey && secretKeys.contains(key)) {
            return false
        }
        if (!o.includeFolders && folderKeys.contains(key)) return false
        if (!o.includeThemes && themeKeys.contains(key)) return false
        if (!o.includeLibrary && libraryKeys.contains(key)) return false
        if (!o.includeDashboard && dashboardKeys.contains(key)) return false
        if (!o.includeNotifications && notificationKeys.contains(key)) return false
        if (!o.includeProfiles && profileKeys.contains(key)) return false
        return true
    }

    private fun toJson(key: String, v: Any): JsonElement? = when (v) {
        is Boolean -> JsonPrimitive(v)
        is Int -> JsonPrimitive(v)
        is Long -> JsonPrimitive(v)
        is Float -> JsonPrimitive(v.toDouble())
        is Double -> JsonPrimitive(v)
        is String -> if (listKeys.contains(key)) {
            try {
                json.parseToJsonElement(v) as? JsonArray ?: JsonPrimitive(v)
            } catch (_: Exception) {
                JsonPrimitive(v)
            }
        } else {
            JsonPrimitive(v)
        }
        is Set<*> -> JsonArray(v.map { JsonPrimitive(it.toString()) })
        else -> null
    }

    /** The account that is active, from the saved account list. */
    private fun activeAccount(): AccountEntry? = accounts.getActive()

    // ── Build ────────────────────────────────────────────────────────────────

    suspend fun buildBackupJson(o: BackupOptions = BackupOptions()): String {
        val prefs = LinkedHashMap<String, JsonElement>()
        for ((key, v) in settings.asMap()) {
            if (!keepKey(key, o)) continue
            toJson(key, v)?.let { prefs[key] = it }
        }
        if (o.includeThemes && AppIconService.supported) prefs[APP_ICON_KEY] = JsonPrimitive(AppIconService.current())

        var activeUser = ""
        var activeKey = ""
        if (o.includeApiKey) {
            val acc = activeAccount()
            if (acc != null) {
                activeUser = acc.username
                activeKey = acc.apiKey
            }
            if (activeUser.isEmpty()) activeUser = settings.get(Prefs.username)
            if (activeKey.isEmpty()) activeKey = settings.get(Prefs.apiKey)
        }

        var scrobbles: Map<String, String>? = null
        if (o.includeScrobbles) {
            // Best effort: fetch the newest scrobbles first, so the file really has everything. The login is used
            // even when it is not written to the file.
            val acc = activeAccount()
            val user = acc?.username?.ifEmpty { null } ?: settings.get(Prefs.username)
            val key = acc?.apiKey?.ifEmpty { null } ?: settings.get(Prefs.apiKey)
            if (user.isNotEmpty() && key.isNotEmpty()) {
                try {
                    ScrobblesRepository.syncNew(LastFmService(apiKey = key, username = user))
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Offline or API error: use what is already on the device.
                }
            }
            scrobbles = ScrobblesStore.exportRawForBackup()
        }

        val root = LinkedHashMap<String, JsonElement>()
        root["app"] = JsonPrimitive("LastStats")
        root["version"] = JsonPrimitive("4")
        root["exported_at"] = JsonPrimitive(Clock.System.now().toString())
        root["source"] = JsonPrimitive(DataSource.main.id)
        root["username"] = JsonPrimitive(activeUser)
        root["api_key"] = JsonPrimitive(activeKey)
        root["prefs"] = JsonObject(prefs)
        if (scrobbles != null) root["scrobbles"] = JsonObject(scrobbles.mapValues { JsonPrimitive(it.value) })
        return JsonObject(root).toString()
    }

    /**
     * Only the look of the app (theme, accent, shapes, motion, widgets...): what the Devices page sends to
     * another device of the same person. No login, no folders, no history.
     */
    suspend fun buildThemeJson(): String {
        val full = buildBackupJson(
            BackupOptions(
                includeApiKey = false, includeSecretKey = false, includeFolders = false, includeLibrary = false,
                includeDashboard = false, includeNotifications = false, includeProfiles = false,
            ),
        )
        val root = json.parseToJsonElement(full) as? JsonObject ?: return full
        val prefs = (root["prefs"] as? JsonObject)?.filterKeys { it in themeKeys && it !in ownScreenKeys }.orEmpty()
        return JsonObject(root + ("prefs" to JsonObject(prefs))).toString()
    }

    /** A short fingerprint of the current look: it changes when any theme setting changes. */
    fun themeSignature(): String =
        settings.asMap().filterKeys { it in themeKeys && it !in ownScreenKeys }.entries.sortedBy { it.key }
            .joinToString("|") { it.key + "=" + it.value }.hashCode().toString(16)

    fun defaultFileName(): String {
        val d = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date
        return "laststats_backup_${d.year}-${d.monthNumber.toString().padStart(2, '0')}-${d.dayOfMonth.toString().padStart(2, '0')}.zip"
    }

    /**
     * The backup as a zip of small files, one per subject. Each JSON file is a LastStats backup on its own
     * (history.json alone brings back every scrobble, here or on the website), and scrobbles.csv opens anywhere.
     */
    suspend fun buildBackupZip(o: BackupOptions = BackupOptions()): ByteArray {
        val root = parseRoot(buildBackupJson(o)) ?: return ByteArray(0)
        val prefs = (root["prefs"] as? JsonObject).orEmpty()
        fun part(filter: (String) -> Boolean, withLogin: Boolean = false, scrobbles: JsonElement? = null): ByteArray {
            val m = LinkedHashMap<String, JsonElement>()
            for (k in listOf("app", "version", "exported_at", "source", "username")) root[k]?.let { m[k] = it }
            if (withLogin) root["api_key"]?.let { m["api_key"] = it }
            m["prefs"] = JsonObject(prefs.filterKeys(filter))
            scrobbles?.let { m["scrobbles"] = it }
            return JsonObject(m).toString().encodeToByteArray()
        }
        val account = loginKeys + secretKeys + "ls_source"
        val entries = ArrayList<Pair<String, ByteArray>>()
        if (o.includeApiKey || o.includeSecretKey) entries.add("account.json" to part({ it in account }, withLogin = true))
        if (o.includeThemes) entries.add("theme.json" to part({ it in themeKeys || it == APP_ICON_KEY }))
        entries.add("settings.json" to part({ it !in account && it !in themeKeys && it != APP_ICON_KEY }))
        val history = root["scrobbles"]
        if (history != null) {
            entries.add("history.json" to part({ false }, scrobbles = history))
            entries.add("scrobbles.csv" to csv())
        }
        return ZipWriter.zip(entries)
    }

    private suspend fun csv(): ByteArray {
        val records = ScrobblesStore.allRecords()
        fun q(s: String) = "\"" + s.replace("\"", "\"\"") + "\""
        val out = StringBuilder("date,artist,album,track\n")
        for (r in records) {
            out.append(Instant.fromEpochSeconds(r.ts)).append(',').append(q(r.artist)).append(',')
                .append(q(r.album)).append(',').append(q(r.track)).append('\n')
        }
        return out.toString().encodeToByteArray()
    }

    // ── Export ───────────────────────────────────────────────────────────────

    /** Opens "Save as" and writes the file. True when a file was written. */
    suspend fun exportToFile(o: BackupOptions = BackupOptions()): Boolean {
        return try {
            SystemHost.files.saveFile(defaultFileName(), buildBackupZip(o), "application/zip")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    // ── Import ───────────────────────────────────────────────────────────────

    val fileTypes = listOf("application/zip", "application/x-zip-compressed", "application/x-zip", "application/json", "text/plain", "application/octet-stream")

    /** The text of a picked backup: a JSON file as it is, a zip with its parts put back together. */
    fun readBackup(bytes: ByteArray): String? = try {
        if (!looksLikeZip(bytes)) bytes.decodeToString() else {
            val parts = ArrayList<JsonObject>()
            forEachZipEntry(ImportFilesStore.tmpDir(), bytes, { it.endsWith(".json") }) { _, data ->
                parseRoot(data.decodeToString())?.takeIf { it["app"].str() == "LastStats" }?.let { parts.add(it) }
            }
            if (parts.isEmpty()) null else {
                val root = LinkedHashMap<String, JsonElement>()
                val prefs = LinkedHashMap<String, JsonElement>()
                val scrobbles = LinkedHashMap<String, JsonElement>()
                for (p in parts) {
                    for ((k, v) in p) if (k != "prefs" && k != "scrobbles" && v.str().isNotEmpty()) root[k] = v
                    (p["prefs"] as? JsonObject)?.let { prefs.putAll(it) }
                    (p["scrobbles"] as? JsonObject)?.let { scrobbles.putAll(it) }
                }
                root["prefs"] = JsonObject(prefs)
                if (scrobbles.isNotEmpty()) root["scrobbles"] = JsonObject(scrobbles)
                JsonObject(root).toString()
            }
        }
    } catch (_: Exception) {
        null
    }

    /** Opens the file picker and reads the file. Null when cancelled or unreadable. */
    suspend fun pickAndPreviewFile(): BackupPreview? {
        val file = SystemHost.files.pickFile(fileTypes) ?: return null
        return previewBackup(readBackup(file.bytes) ?: return null)
    }

    private fun parseRoot(raw: String): JsonObject? = try {
        json.parseToJsonElement(raw) as? JsonObject
    } catch (_: Exception) {
        null
    }

    private fun JsonElement?.str(): String = (this as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull.orEmpty()

    /** The old app wrote the local time without a zone: both forms are read. */
    private fun parseDate(text: String): Long? {
        if (text.isEmpty()) return null
        return try {
            Instant.parse(text).toEpochMilliseconds()
        } catch (_: Exception) {
            try {
                LocalDateTime.parse(text).toInstant(TimeZone.currentSystemDefault()).toEpochMilliseconds()
            } catch (_: Exception) {
                null
            }
        }
    }

    /** Reads a file without applying anything. */
    fun previewBackup(raw: String): BackupPreview? {
        val parsed = parseRoot(raw) ?: return null
        var username = ""
        var hasApiKey = false
        var hasSecret = false
        var hasScrobbles = false
        var service = Service.LFM
        var exportedAt: Long? = null

        if (parsed["app"].str() == "LastStats") {
            val prefs = parsed["prefs"] as? JsonObject
            if (prefs != null) {
                hasApiKey = prefs["ls_apikey"].str().isNotEmpty() || parsed["api_key"].str().isNotEmpty()
                hasSecret = prefs["ls_secret_key"].str().isNotEmpty()
                if (listOf("ls_lb_token", "ls_sono_token", "ls_teal_did").any { prefs[it].str().isNotEmpty() }) hasApiKey = true
            }
            username = parsed["username"].str()
            hasScrobbles = (parsed["scrobbles"] as? JsonObject)?.isNotEmpty() == true
            exportedAt = parseDate(parsed["exported_at"].str())
            service = serviceOf(prefs?.get("ls_source").str(), parsed["source"].str())
        } else {
            // Simple format: {"username":"...","api_key":"..."}
            val k = parsed["api_key"].str().ifEmpty { parsed["apiKey"].str() }.ifEmpty { parsed["api-key"].str() }
            hasApiKey = k.isNotEmpty()
            username = parsed["username"].str()
        }
        return BackupPreview(
            raw = raw, hasApiKey = hasApiKey, hasSecretKey = hasSecret,
            username = username.ifEmpty { null }, exportedAt = exportedAt,
            hasScrobbles = hasScrobbles, service = service,
        )
    }

    /** The main service a file was made with. Old and simple files carry none: they are Last.fm ones. */
    private fun serviceOf(vararg ids: String): Service = ids.firstNotNullOfOrNull { Service.of(it) } ?: Service.LFM

    private fun scrobblesOf(raw: String): Map<String, String>? {
        val parsed = parseRoot(raw) ?: return null
        val obj = parsed["scrobbles"] as? JsonObject ?: return null
        return obj.entries.associate { (k, v) -> k to v.str() }
    }

    /** Checks the history of a file for damage, without importing anything. Call it before [applyBackupJson]. */
    suspend fun checkScrobbles(raw: String): ScrobbleImportCheck {
        val map = scrobblesOf(raw) ?: return ScrobbleImportCheck(emptyList(), emptyList())
        return ScrobblesStore.checkRawForImport(map)
    }

    // ── Apply ────────────────────────────────────────────────────────────────

    suspend fun applyBackupJson(
        raw: String,
        restoreApiKey: Boolean = true,
        restoreSecretKey: Boolean = true,
        restoreScrobbles: Boolean = false,
        scrobbleMode: ScrobbleConflictMode = ScrobbleConflictMode.KeepAnyway,
    ): BackupResult {
        val parsed = parseRoot(raw) ?: return BackupResult(false)

        val prefsMap = LinkedHashMap<String, JsonElement>()
        var username: String?
        var apiKey: String?

        if (parsed["app"].str() == "LastStats") {
            val prefs = parsed["prefs"] as? JsonObject ?: return BackupResult(false)
            prefsMap.putAll(prefs)
            username = parsed["username"].str().trim()
            apiKey = parsed["api_key"].str().trim()
        } else {
            val u = parsed["username"].str().trim()
            val k = parsed["api_key"].str().ifEmpty { parsed["apiKey"].str() }.ifEmpty { parsed["api-key"].str() }.trim()
            if (u.isEmpty() || k.isEmpty()) return BackupResult(false)
            prefsMap["ls_username"] = JsonPrimitive(u)
            prefsMap["ls_apikey"] = JsonPrimitive(k)
            username = u
            apiKey = k
        }

        // Drop the secrets the person chose not to restore.
        val drop = HashSet<String>()
        val backupService = serviceOf(prefsMap["ls_source"].str(), parsed["source"].str())
        if (!restoreApiKey) {
            // Without the login, the service stays as on this device.
            drop.addAll(loginKeys)
            drop.add("ls_source")
            username = null
            apiKey = null
        }
        if (!restoreSecretKey) {
            // The session key only works with the secret it came from: both go together.
            drop.addAll(secretKeys)
        }
        // The label of the history cache follows the history really imported.
        drop.add("ls_cache_source")
        prefsMap.keys.removeAll(drop)
        if (restoreApiKey) {
            // Old and simple files carry no service: they are Last.fm ones.
            prefsMap["ls_source"] = JsonPrimitive(backupService.id)
            val k = (apiKey ?: "").trim()
            val u = (username ?: "").trim()
            if (u.isNotEmpty()) {
                val token = if (backupService == Service.SONO) "ls_sono_token" else "ls_lb_token"
                val name = if (backupService == Service.SONO) "ls_sono_username" else "ls_lb_username"
                if (backupService == Service.TEAL) {
                    if (k.startsWith("did:") && !prefsMap.containsKey("ls_teal_did")) {
                        prefsMap["ls_teal_did"] = JsonPrimitive(k)
                        prefsMap["ls_teal_handle"] = JsonPrimitive(u)
                    }
                } else if (backupService != Service.LFM && !prefsMap.containsKey(token) && LbAuth.looksLikeToken(k)) {
                    prefsMap[token] = JsonPrimitive(LbAuth.clean(k))
                    prefsMap[name] = JsonPrimitive(u)
                }
            }
        }

        applyPrefs(prefsMap)
        // Android changes the icon when the app goes to the background
        prefsMap[APP_ICON_KEY].str().takeIf { it in AppIconService.keys && it != AppIconService.current() }?.let { AppIconService.set(it) }
        if (restoreApiKey) {
            DataSource.load(settings)
            LbAuth.reconcileAfterRestore(settings, accounts, fallbackUser = username, fallbackKey = apiKey)
        }

        // History: optional and can be big. "Cancel" means do not touch it at all.
        val history = scrobblesOf(raw)
        if (restoreScrobbles && scrobbleMode != ScrobbleConflictMode.CancelScrobbles && history != null) {
            val mode = if (scrobbleMode == ScrobbleConflictMode.SkipAndRefetch) "refetch" else "keep"
            ScrobblesStore.importRawFromBackup(history, mode)
            settings.put(Prefs.cacheSource, backupService.id)
        }

        reloadRuntime()
        settings.flush()
        if (restoreScrobbles && scrobbleMode != ScrobbleConflictMode.CancelScrobbles && history != null) syncAfterImport()
        return BackupResult(
            success = true,
            username = settings.get(Prefs.username).ifEmpty { username },
            apiKey = settings.get(Prefs.apiKey).ifEmpty { apiKey },
            isListenBrainz = DataSource.lb,
        )
    }

    /**
     * Right after a history is restored: downloads the years the file lacks or holds only in part (from the
     * account's first year to now), then the scrobbles newer than the file. Years already whole are skipped.
     * It runs in the app's scope, so leaving the page does not stop it.
     */
    private fun syncAfterImport() {
        val user = settings.get(Prefs.username)
        val key = settings.get(Prefs.apiKey)
        if (user.isEmpty() || key.isEmpty()) return
        AppContainer.instance.appScope.launch {
            try {
                ScrobblesRepository.loadAll(LastFmService(apiKey = key, username = user))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Offline: the next sync does the same.
            }
        }
    }

    private fun writeValue(m: androidx.datastore.preferences.core.MutablePreferences, key: String, v: JsonElement) {
        when (v) {
            is JsonArray -> {
                val items = v.map { it.str() }
                m[stringPreferencesKey(key)] = JsonArray(items.map { JsonPrimitive(it) }).toString()
            }
            is JsonPrimitive -> {
                if (v is JsonNull) return
                if (v.isString) {
                    m[stringPreferencesKey(key)] = v.content
                    return
                }
                val b = v.booleanOrNull
                if (b != null) {
                    m[booleanPreferencesKey(key)] = b
                    return
                }
                val text = v.content
                // A key keeps one type: a whole number in a decimal setting stays a decimal, or reading it would fail.
                if (key in doubleKeys) {
                    text.toDoubleOrNull()?.let { m[doublePreferencesKey(key)] = it }
                    return
                }
                val asLong = text.toLongOrNull()
                if (asLong != null) {
                    m[longPreferencesKey(key)] = asLong
                    return
                }
                val asDouble = text.toDoubleOrNull()
                if (asDouble != null) m[doublePreferencesKey(key)] = asDouble
            }
            else -> Unit
        }
    }

    private fun applyPrefs(prefs: Map<String, JsonElement>) {
        settings.putAll { m ->
            for ((key, v) in prefs) {
                if (!key.startsWith("ls_")) continue
                // Old files: keep this device's own pick and folders
                if (key == "ls_internal_key" || key == "ls_auto_backup_dir" || key == APP_ICON_KEY) continue
                writeValue(m, key, v)
            }
            // The look of the old Nothing OS style is gone: the default style only.
            m[stringPreferencesKey("ls_theme_style")] = "default"
        }

        fixInternalKeys()

        // Keep the main login in step with the active saved account.
        accounts.getActive()?.let { acc ->
            if (acc.username.isNotEmpty()) settings.put(Prefs.username, acc.username)
            if (acc.apiKey.isNotEmpty()) settings.put(Prefs.apiKey, acc.apiKey)
        }
    }

    /** A file or the cloud carries the built-in key of the OTHER device: swap it for this device's own pick. */
    private fun fixInternalKeys() {
        val own = InternalKeys.pick(settings)
        if (own.isNotEmpty()) {
            val all = accounts.getAll()
            all.forEachIndexed { i, a -> if (InternalKeys.isInternal(a.apiKey)) accounts.updateKey(i, own) }
            if (InternalKeys.isInternal(settings.get(Prefs.apiKey))) settings.put(Prefs.apiKey, own)
        }
    }

    /** Puts the restored values to work: parts of the app read them once at start-up. */
    private fun reloadRuntime() {
        DataSource.load(settings)
        LibraryMerge.load(settings)
        CustomFontStore.load(settings)
        InternalKeys.loadFallback(settings)
        LocaleManager.init(settings.get(Prefs.locale))
        // Folders are read once: without this, restored ones only showed after a restart
        AppContainer.instance.folders.reload()
        // The restored look is sent to the home screen widgets too.
        AppContainer.instance.appScope.launch { WidgetService.updateAll(themeOnly = true) }
    }

    /** Text for the "Save as" dialog title. */
    val saveTitle: String get() = tx("bk_save_title")
}
