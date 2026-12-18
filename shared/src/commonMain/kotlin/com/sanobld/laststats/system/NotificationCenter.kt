package com.sanobld.laststats.system

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.L
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/** Builds and shows every notification of the app. The platform only draws them (see [NotificationHost]). */
object NotificationCenter {
    const val BRAND_RED: Int = 0xFFD51007.toInt()

    private val host: NotificationHost get() = SystemHost.notifications
    private val settings get() = AppContainer.instance.settings

    private var downloadServiceOn = false

    fun channelName(c: NotifChannel): String = when (c) {
        NotifChannel.Milestone -> L.onboardMilestonesSection
        NotifChannel.Grand -> L.onboardGrandMilestonesTitle
        NotifChannel.Recap -> L.notifRecapsSection
        NotifChannel.Update -> L.settingsUpdates
        NotifChannel.News -> L.notifNewsSection
        NotifChannel.Download -> tx("ntf_dl_section")
        NotifChannel.Sync -> L.notifSyncSection
    }

    fun channelDescription(c: NotifChannel): String = when (c) {
        NotifChannel.Milestone -> tx("nch_milestone_d")
        NotifChannel.Grand -> tx("nch_grand_d")
        NotifChannel.Recap -> tx("nch_recap_d")
        NotifChannel.Update -> tx("nch_update_d")
        NotifChannel.News -> tx("nch_news_d")
        NotifChannel.Sync -> tx("nch_sync_d")
        NotifChannel.Download -> tx("ntf_dl_sub")
    }

    // ── Permission ───────────────────────────────────────────────────────────

    fun hasPermission(): Boolean = host.supported && host.hasPermission()

    suspend fun requestPermission(): Boolean = host.supported && host.requestPermission()

    // ── Payload ──────────────────────────────────────────────────────────────

    fun simplePayload(type: String, path: String): String = buildJsonObject {
        put("type", type)
        put("path", path)
        put("title", "")
        put("body", "")
    }.toString()

    private fun payload(
        type: String,
        title: String,
        body: String,
        url: String? = null,
        date: String? = null,
        newsType: String? = null,
        emoji: String? = null,
        id: String? = null,
    ): String = buildJsonObject {
        put("type", type)
        put("title", title)
        put("body", body)
        if (!url.isNullOrEmpty()) put("url", url)
        if (!date.isNullOrEmpty()) put("date", date)
        if (!newsType.isNullOrEmpty()) put("newsType", newsType)
        if (!emoji.isNullOrEmpty()) put("emoji", emoji)
        if (!id.isNullOrEmpty()) put("id", id)
    }.toString()

    /**
     * Reads a payload. Also accepts the old format, a bare download address,
     * so notifications made by earlier versions still work.
     */
    fun decodePayload(raw: String?): Map<String, String>? {
        if (raw.isNullOrEmpty()) return null
        if (!raw.trim().startsWith("{")) {
            return mapOf("type" to "update", "title" to tx("ntf_update_avail"), "body" to "", "url" to raw)
        }
        return try {
            val obj = Json.parseToJsonElement(raw) as? JsonObject ?: return null
            obj.entries.associate { (k, v) -> k to ((v as? JsonPrimitive)?.contentOrNull ?: v.toString()) }
        } catch (_: Exception) {
            null
        }
    }

    // ── Taps and buttons ─────────────────────────────────────────────────────

    /** The person tapped a notification (or the app was opened by one). */
    suspend fun handleTap(raw: String?) {
        val data = decodePayload(raw) ?: return
        when (data["type"]) {
            "install" -> {
                UpdateInstaller.installApkAt(data["path"].orEmpty())
                return
            }
            "downloads" -> {
                UpdateInstaller.openDownloadsFolder(data["path"])
                return
            }
        }
        NotificationRouter.show(data)
    }

    /** The person tapped a button of a notification. */
    suspend fun handleAction(action: NotifAction, raw: String?) {
        when (action) {
            NotifAction.MarkRead -> markSeen(decodePayload(raw))
            NotifAction.MarkAll -> markAllRead()
            NotifAction.Install -> handleTap(raw)
            NotifAction.DownloadUpdate -> {
                val url = decodePayload(raw)?.get("url").orEmpty()
                if (url.isNotEmpty()) NotificationRouter.requestUpdate(url) else handleTap(raw)
            }
        }
    }

    private fun markSeen(data: Map<String, String>?) {
        val id = data?.get("id").orEmpty()
        if (id.isEmpty()) return
        val seen = settings.get(Prefs.newsSeen)
        if (!seen.contains(id)) settings.put(Prefs.newsSeen, seen + id)
    }

    private val clearable = listOf(
        NotifId.MILESTONE, NotifId.DAILY_RECAP, NotifId.WEEKLY_RECAP,
        NotifId.GRAND, NotifId.UPDATE, NotifId.YEAR_RECAP,
    )

    private val percentBody = Regex("""^\d+ %$""")

    /**
     * Marks every shown message as read and clears the notifications of the app.
     * A download in progress and the sync progress stay.
     */
    fun markAllRead(extraIds: List<String> = emptyList()) {
        for (id in clearable) host.cancel(id)
        val seen = settings.get(Prefs.newsSeen).toMutableList()
        for (id in extraIds) if (id.isNotEmpty() && !seen.contains(id)) seen.add(id)
        try {
            for (n in host.active()) {
                if (n.channelId == NotifChannel.Sync.id) continue
                if (n.channelId == NotifChannel.Download.id && percentBody.matches(n.body)) continue
                val mid = decodePayload(n.payload)?.get("id").orEmpty()
                if (mid.isNotEmpty() && !seen.contains(mid)) seen.add(mid)
                host.cancel(n.id)
            }
        } catch (_: Exception) {
        }
        for (id in clearable) host.cancel(id)
        settings.put(Prefs.newsSeen, seen)
        settings.put(Prefs.newsReadAllPending, true) // the app marks the rest when it comes back
    }

    // ── Showing ──────────────────────────────────────────────────────────────

    private fun post(spec: NotificationSpec) {
        if (!host.supported) return
        try {
            host.post(spec)
        } catch (_: Exception) {
        }
    }

    fun showMilestone(count: Int) {
        val title = tx("ntf_milestone_title", mapOf("n" to fmt(count)))
        val body = tx("ntf_milestone_body", mapOf("n" to fmt(count)))
        post(
            NotificationSpec(
                id = NotifId.MILESTONE, channel = NotifChannel.Milestone, title = title, body = body,
                actions = listOf(NotifAction.MarkAll), payload = payload("milestone", title, body),
            ),
        )
    }

    fun showYearRecap(year: Int) {
        val title = tx("ntf_year_title", mapOf("y" to "$year"))
        val body = tx("ntf_year_body", mapOf("y" to "$year"))
        post(
            NotificationSpec(
                id = NotifId.YEAR_RECAP, channel = NotifChannel.Recap, title = title, body = body,
                actions = listOf(NotifAction.MarkAll), payload = payload("year", title, body, emoji = "👀"),
            ),
        )
    }

    fun showGrandMilestone(count: Int) {
        val title = "🏆 ${grandTitle(count)}"
        val body = grandBody(count)
        post(
            NotificationSpec(
                id = NotifId.GRAND, channel = NotifChannel.Grand, title = title, body = body,
                actions = listOf(NotifAction.MarkAll), important = true,
                payload = payload("grand", title, body),
            ),
        )
    }

    fun showDailyRecap(count: Int, topArtist: String, date: String) {
        val title = tx("ntf_daily_title", mapOf("d" to date))
        val body = tx("ntf_recap_body", mapOf("n" to fmt(count), "a" to topArtist))
        post(
            NotificationSpec(
                id = NotifId.DAILY_RECAP, channel = NotifChannel.Recap, title = title, body = body,
                style = NotifStyle.Inbox,
                lines = listOf(tx("ntf_n_today", mapOf("n" to fmt(count))), tx("ntf_top_artist", mapOf("a" to topArtist))),
                actions = listOf(NotifAction.MarkAll), payload = payload("daily", title, body, date = date),
            ),
        )
    }

    fun showWeeklyRecap(count: Int, topArtist: String, weekLabel: String) {
        val title = tx("ntf_weekly_title", mapOf("w" to weekLabel))
        val body = tx("ntf_recap_body", mapOf("n" to fmt(count), "a" to topArtist))
        post(
            NotificationSpec(
                id = NotifId.WEEKLY_RECAP, channel = NotifChannel.Recap, title = title, body = body,
                style = NotifStyle.Inbox,
                lines = listOf(tx("ntf_n_week", mapOf("n" to fmt(count))), tx("ntf_top_artist", mapOf("a" to topArtist))),
                actions = listOf(NotifAction.MarkAll), payload = payload("weekly", title, body, date = weekLabel),
            ),
        )
    }

    /** A new version exists. The detail page then offers the download. */
    fun showUpdateAvailable(version: String, downloadUrl: String) {
        val title = tx("ntf_update_avail")
        val body = tx("ntf_update_ready", mapOf("v" to version))
        post(
            NotificationSpec(
                id = NotifId.UPDATE, channel = NotifChannel.Update, title = title, body = body,
                actions = listOf(NotifAction.DownloadUpdate, NotifAction.MarkAll), important = true,
                payload = payload("update", title, body, url = downloadUrl, id = "update_v$version"),
            ),
        )
    }

    /** A new announcement. [type] is feature, fix, update, alert or info. */
    fun showNews(id: String, title: String, body: String, type: String, emoji: String = "", date: String = "") {
        val em = emoji.ifEmpty { newsEmoji(type) }
        val fullTitle = "$em $title"
        val shown = plainMarkdown(body)
        post(
            NotificationSpec(
                id = NotifId.news(id), channel = NotifChannel.News, title = fullTitle, body = shown,
                actions = listOf(NotifAction.MarkRead, NotifAction.MarkAll), colorArgb = newsColor(type),
                payload = payload("news", title, body, date = date, newsType = type, emoji = em, id = id),
            ),
        )
    }

    fun newsEmoji(type: String): String = when (type) {
        "feature" -> "✨"
        "fix" -> "🛠️"
        "update" -> "⬆️"
        "alert" -> "⚠️"
        else -> "ℹ️"
    }

    fun newsColor(type: String): Int = when (type) {
        "feature" -> 0xFF7C3AED
        "fix" -> 0xFFD97706
        "update" -> 0xFF059669
        "alert" -> 0xFFDC2626
        else -> 0xFF1D4ED8
    }.toInt()

    private var syncServiceOn = false
    private var syncWatching = false
    private var lastSyncPost = 0L
    private var lastSyncPercent = -1

    /**
     * Follows every history sync, whoever started it (the app screens or the background task), and keeps one
     * live progress notification: real percentage over all the years, year and counter. A foreground service keeps
     * the sync alive while the app is closed.
     */
    fun watchSync(scope: kotlinx.coroutines.CoroutineScope) {
        if (syncWatching) return
        syncWatching = true
        scope.launch {
            var wasLoading = false
            com.sanobld.laststats.data.repository.ScrobblesRepository.progress.collect { p ->
                try {
                    if (p.isLoading) {
                        wasLoading = true
                        showSyncProgress(p)
                    } else if (wasLoading) {
                        wasLoading = false
                        lastSyncPercent = -1
                        if (p.failed || p.mode == com.sanobld.laststats.data.repository.SyncMode.Full) {
                            cancelSyncProgress()
                        } else {
                            showSyncDone(p.newCount)
                        }
                    }
                } catch (_: Exception) {
                }
            }
        }
    }

    /** Ongoing progress while a sync runs: bar and percentage over all the years. */
    fun showSyncProgress(p: com.sanobld.laststats.data.repository.SyncProgress) {
        val fullLoad = p.mode == com.sanobld.laststats.data.repository.SyncMode.Full
        // Two separate choices: the whole history download, and the other (regular) syncs
        if (!host.supported || !settings.get(if (fullLoad) Prefs.notifSyncFullEnabled else Prefs.notifSyncEnabled)) return
        val detail = settings.get(Prefs.notifSyncProgressDetail)
        val known = p.totalYears > 0 && (p.mode == com.sanobld.laststats.data.repository.SyncMode.Full || p.total > 0)
        val percent = (p.fraction * 100).toInt().coerceIn(0, 100)
        // Android limits how often a notification can change: only when the percentage moved, or twice a second
        val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
        if (syncServiceOn && percent == lastSyncPercent && now - lastSyncPost < 1500) return
        if (syncServiceOn && now - lastSyncPost < 400) return
        lastSyncPost = now
        lastSyncPercent = percent
        val parts = ArrayList<String>()
        if (known && detail) parts.add("$percent %")
        if (p.mode == com.sanobld.laststats.data.repository.SyncMode.Full && p.currentYear != 0) {
            parts.add(tx("ntf_year", mapOf("y" to "${p.currentYear}")))
        }
        if (detail && p.loaded > 0) parts.add(if (p.total > 0) "${p.loaded} / ${p.total}" else "${p.loaded}")
        val indeterminate = !known
        val spec = NotificationSpec(
            id = NotifId.SYNC, channel = NotifChannel.Sync, title = tx("ntf_sync_title"),
            body = parts.joinToString("  ·  "),
            style = NotifStyle.Plain, ongoing = true, autoCancel = false, onlyAlertOnce = true,
            progress = if (indeterminate) 0 else percent, progressMax = if (indeterminate) 0 else 100,
            indeterminate = indeterminate,
        )
        if (!syncServiceOn) {
            syncServiceOn = true
            host.startDownloadService(spec)
        } else {
            host.post(spec)
        }
    }

    private fun stopSyncService() {
        if (!syncServiceOn) return
        syncServiceOn = false
        try {
            host.stopDownloadService()
        } catch (_: Exception) {
        }
    }

    // ── History merge (Last.fm + ListenBrainz) ───────────────────────────────

    /** Analysis of both histories, year [done] of [total]: a progress bar (Android 16 style where it exists). */
    fun showMergeProgress(done: Int, total: Int) {
        try {
            if (!host.supported) return
            post(
                NotificationSpec(
                    id = NotifId.MERGE, channel = NotifChannel.Sync, title = tx("merge_title"),
                    body = tx("merge_loading", mapOf("n" to "$done", "t" to "$total")),
                    style = NotifStyle.Plain, ongoing = true, autoCancel = false, onlyAlertOnce = true,
                    progress = done, progressMax = total.coerceAtLeast(1), indeterminate = total <= 0,
                ),
            )
        } catch (_: Exception) {
        }
    }

    /** The analysis is over: how many plays can be added. */
    fun showMergeDone(found: Int) {
        try {
            if (!host.supported) return
            val title = tx("merge_title")
            val body = if (found == 0) tx("merge_nothing") else tx("merge_ready", mapOf("n" to "$found"))
            post(
                NotificationSpec(
                    id = NotifId.MERGE, channel = NotifChannel.Sync, title = title, body = body,
                    style = NotifStyle.Plain, payload = payload("sync", title, body),
                ),
            )
        } catch (_: Exception) {
        }
    }

    // ── Order of the sources (history joined again) ─────────────────────────

    /**
     * The history is joined again in the new order, year [done] of [total]. Runs through the download service
     * (like a sync) so the system does not stop it when the app is in the background.
     */
    fun showOrderProgress(done: Int, total: Int) {
        try {
            if (!host.supported) return
            val spec = NotificationSpec(
                id = NotifId.SYNC, channel = NotifChannel.Sync, title = tx("prio_title"),
                body = tx("prio_ntf_progress", mapOf("n" to "$done", "t" to "$total")),
                style = NotifStyle.Plain, ongoing = true, autoCancel = false, onlyAlertOnce = true,
                progress = done, progressMax = total.coerceAtLeast(1), indeterminate = total <= 0,
            )
            if (!syncServiceOn) {
                syncServiceOn = true
                host.startDownloadService(spec)
            } else {
                host.post(spec)
            }
        } catch (_: Exception) {
        }
    }

    /** The history follows the new order (or the run failed and can be started again). */
    fun showOrderDone(ok: Boolean) {
        try {
            stopSyncService()
            if (!host.supported) return
            host.cancel(NotifId.SYNC)
            val title = tx("prio_title")
            val body = tx(if (ok) "prio_done" else "prio_error")
            post(
                NotificationSpec(
                    id = NotifId.MERGE, channel = NotifChannel.Sync, title = title, body = body,
                    style = NotifStyle.Plain, payload = payload("sync", title, body),
                ),
            )
        } catch (_: Exception) {
        }
    }

    fun cancelOrder() {
        try {
            stopSyncService()
            if (host.supported) host.cancel(NotifId.SYNC)
        } catch (_: Exception) {
        }
    }

    fun cancelMerge() {
        try {
            if (host.supported) host.cancel(NotifId.MERGE)
        } catch (_: Exception) {
        }
    }

    fun cancelSyncProgress() {
        stopSyncService()
        if (host.supported) host.cancel(NotifId.SYNC)
    }

    fun showSyncDone(newCount: Int) {
        stopSyncService()
        if (newCount <= 0 || !settings.get(Prefs.notifSyncEnabled)) {
            cancelSyncProgress()
            return
        }
        val title = tx("ntf_sync_done")
        val body = tx("ntf_sync_new", mapOf("n" to "$newCount"))
        post(
            NotificationSpec(
                id = NotifId.SYNC, channel = NotifChannel.Sync, title = title, body = body,
                style = NotifStyle.Plain, payload = payload("sync", title, body),
            ),
        )
    }

    // ── Downloads ────────────────────────────────────────────────────────────

    private fun downloadSpec(title: String, body: String, progress: Double?, done: Boolean, actions: List<NotifAction>, payload: String = "") =
        NotificationSpec(
            id = NotifId.DOWNLOAD, channel = NotifChannel.Download, title = title, body = body,
            style = NotifStyle.Plain, actions = actions, ongoing = !done, autoCancel = done,
            onlyAlertOnce = true, payload = payload,
            progress = if (done) -1 else ((progress ?: 0.0) * 100).toInt(),
            progressMax = if (done) 0 else 100,
            indeterminate = !done && progress == null,
        )

    fun showDownloadProgress(title: String, progress: Double?) {
        try {
            if (!host.supported || !settings.get(Prefs.notifDownloadEnabled)) return
            val body = if (progress == null) tx("up_downloading") else "${(progress * 100).toInt()} %"
            val spec = downloadSpec(title, body, progress, false, emptyList())
            if (!downloadServiceOn) {
                downloadServiceOn = true
                host.startDownloadService(spec)
            } else {
                host.post(spec)
            }
        } catch (_: Exception) {
        }
    }

    private fun stopDownloadService() {
        if (!downloadServiceOn) return
        downloadServiceOn = false
        try {
            host.stopDownloadService()
        } catch (_: Exception) {
        }
    }

    fun cancelDownload() {
        try {
            stopDownloadService()
            host.cancel(NotifId.DOWNLOAD)
        } catch (_: Exception) {
        }
    }

    fun showDownloadDone(title: String, body: String, payload: String? = null, install: Boolean = false) {
        try {
            stopDownloadService()
            if (!host.supported || !settings.get(Prefs.notifDownloadEnabled)) {
                host.cancel(NotifId.DOWNLOAD)
                return
            }
            val actions = buildList {
                if (install) add(NotifAction.Install)
                add(NotifAction.MarkAll)
            }
            host.post(downloadSpec(title, body, null, true, actions, payload.orEmpty()))
        } catch (_: Exception) {
        }
    }

    fun showTest() {
        val title = tx("ntf_test_title")
        val body = tx("ntf_test_body")
        post(
            NotificationSpec(
                id = NotifId.TEST, channel = NotifChannel.Milestone, title = title, body = body,
                actions = listOf(NotifAction.MarkAll), payload = payload("test", title, body),
            ),
        )
    }

    // ── Text helpers ─────────────────────────────────────────────────────────

    /** 1234567 -> "1,234,567". */
    fun fmt(n: Int): String {
        val s = n.toString()
        val out = StringBuilder()
        val rem = s.length % 3
        if (rem > 0) out.append(s, 0, rem)
        var i = rem
        while (i < s.length) {
            if (out.isNotEmpty()) out.append(',')
            out.append(s, i, i + 3)
            i += 3
        }
        return out.toString()
    }

    fun grandTitle(count: Int): String = when {
        count >= 1_000_000 -> tx("ntf_grand_t", mapOf("v" to "${count / 1_000_000}M"))
        count >= 1_000 -> tx("ntf_grand_t", mapOf("v" to "${count / 1_000}K"))
        else -> tx("ntf_grand_t", mapOf("v" to fmt(count)))
    }

    private val grandCounts = setOf(1_000_000, 500_000, 250_000, 100_000, 50_000, 25_000, 10_000, 5_000, 1_000)

    fun grandBody(count: Int): String {
        val n = mapOf("n" to fmt(count))
        return if (count in grandCounts) tx("ntf_grand_$count", n) else tx("ntf_milestone_body", n)
    }

    private val mdLink = Regex("""!?\[([^\]]*)]\([^)]*\)""")
    private val mdMarks = Regex("""(\*\*|__|`|~~)""")
    private val mdLead = Regex("""(?m)^\s{0,3}(#{1,6}\s+|>\s?|[-*+]\s+)""")

    /** The system cannot draw markdown: this gives a clean text copy. */
    fun plainMarkdown(text: String): String =
        text.replace(mdLink, "$1").replace(mdLead, "").replace(mdMarks, "").trim()
}
