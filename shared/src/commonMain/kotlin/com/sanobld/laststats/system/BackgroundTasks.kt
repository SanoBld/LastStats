package com.sanobld.laststats.system

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.tx
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.model.UpdateChannel
import com.sanobld.laststats.data.remote.ApiUsage
import com.sanobld.laststats.data.remote.LastFmService
import com.sanobld.laststats.data.remote.NewsService
import com.sanobld.laststats.data.remote.UpdateService
import com.sanobld.laststats.data.repository.ScrobblesRepository
import com.sanobld.laststats.system.sync.CloudSync
import com.sanobld.laststats.system.sync.SyncCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.Clock
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.math.abs

/** Pure rules of the reminders. Kept apart so they can be tested. */
object RecapSchedule {
    val grandThresholds = listOf(1_000, 5_000, 10_000, 25_000, 50_000, 100_000, 250_000, 500_000, 1_000_000)

    private val months = listOf("", "Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

    fun monthAbbr(m: Int): String = months[m.coerceIn(1, 12)]

    fun timeMinutes(d: LocalDateTime): Int = d.hour * 60 + d.minute

    fun dateId(d: LocalDate): Int = d.year * 10000 + d.monthNumber * 100 + d.dayOfMonth

    /** ISO week: the year it belongs to and its number (the first week has the first Thursday). */
    fun isoWeekYear(d: LocalDate): Pair<Int, Int> {
        val thursday = d.plus(4 - d.dayOfWeek.isoDayNumber, DateTimeUnit.DAY)
        return thursday.year to ((thursday.dayOfYear - 1) / 7 + 1)
    }

    fun isoWeek(d: LocalDate): Int = isoWeekYear(d).second

    fun isoWeekId(d: LocalDate): Int = isoWeekYear(d).let { it.first * 100 + it.second }

    /** The reminder time is near enough: the check runs about every hour, so the window is 30 minutes. */
    fun isNear(nowMinutes: Int, targetMinutes: Int, window: Int = 30): Boolean = abs(nowMinutes - targetMinutes) <= window

    /**
     * The new multiple of [interval] when the count crossed one since [last], else null.
     * [last] 0 means the first run: the count is only recorded.
     */
    fun milestoneCrossed(last: Int, now: Int, interval: Int): Int? {
        val step = interval.coerceAtLeast(1)
        if (last <= 0) return null
        val lastMultiple = (last / step) * step
        val nowMultiple = (now / step) * step
        return if (nowMultiple > lastMultiple) nowMultiple else null
    }

    /** The highest big milestone reached and not announced yet, else null. */
    fun grandToAnnounce(count: Int, lastAnnounced: Int): Int? =
        grandThresholds.reversed().firstOrNull { count >= it && lastAnnounced < it }

    /** Most frequent name, "—" when there is none. Ties keep the first one seen. */
    fun topName(names: List<String>): String {
        val freq = LinkedHashMap<String, Int>()
        for (n in names) {
            val t = n.trim()
            if (t.isNotEmpty()) freq[t] = (freq[t] ?: 0) + 1
        }
        return freq.entries.maxByOrNull { it.value }?.key ?: "—"
    }

    /** The year recap goes out once, from January 1st, for the year that just ended. */
    fun yearRecapDue(today: LocalDate, lastYearSent: Int): Boolean =
        today.monthNumber == 1 && today.dayOfMonth == 1 && lastYearSent < today.year

    fun mondayOf(d: LocalDate): LocalDate = d.minus(d.dayOfWeek.isoDayNumber - 1, DateTimeUnit.DAY)
}

/** Work that runs in the background, with the app closed. Each platform calls [run] at the right time. */
object BackgroundTasks {
    const val MILESTONE = "ls_milestone_check"
    const val RECAP = "ls_recap_check"
    const val UPDATE = "ls_update_check"
    const val NEWS = "ls_news_check"
    const val SCROBBLE_SYNC = "ls_scrobble_sync_task"
    const val WIDGET_REFRESH = "ls_widget_refresh_task"
    const val AUTO_BACKUP = "ls_auto_backup_task"

    private const val PAGE = 200
    private const val MAX_PAGES = 5

    private val settings get() = AppContainer.instance.settings

    private fun tz() = TimeZone.currentSystemDefault()

    private fun now(): LocalDateTime = Clock.System.now().toLocalDateTime(tz())

    /** Waits until the history and the caches are open. False when it took too long. */
    private suspend fun awaitReady(): Boolean {
        val c = AppContainer.instanceOrNull ?: return false
        return withTimeoutOrNull(30_000) { c.storageReady.first { it } } != null
    }

    /** Runs one task. Never throws: a failing background job must not be retried in a loop. */
    suspend fun run(taskName: String) {
        if (!awaitReady()) return
        try {
            when (taskName) {
                MILESTONE -> runMilestoneCheck()
                RECAP -> runRecapCheck()
                UPDATE -> runUpdateCheck()
                NEWS -> runNewsCheck()
                SCROBBLE_SYNC -> runScrobbleSync()
                WIDGET_REFRESH -> Unit // the update below covers it
                AUTO_BACKUP -> AutoBackupService.checkAndRunIfDue()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        // Keep the home screen widgets fresh on every background run.
        try {
            WidgetService.updateAll(background = true)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
        try {
            ApiUsage.flush()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    // ── Account ──────────────────────────────────────────────────────────────

    private fun service(): LastFmService? {
        val user = settings.get(Prefs.username)
        val key = settings.get(Prefs.apiKey)
        if (user.isEmpty() || key.isEmpty()) return null
        return LastFmService(apiKey = key, username = user)
    }

    // ── Update check ─────────────────────────────────────────────────────────

    private suspend fun runUpdateCheck() {
        val channel = if (settings.get(Prefs.betaChannel)) UpdateChannel.Beta else UpdateChannel.Stable
        val info = UpdateService.checkForUpdate(channel) ?: return // up to date or offline

        // Keep the newest update as a local news item: the news bell shows it even if we do not notify again.
        val url = if (info.hasDownload) info.downloadUrl!! else info.releaseUrl
        val d = now().date
        settings.put(
            Prefs.localUpdateNews,
            buildJsonObject {
                put("id", "local_update_${info.version}")
                put("title", tx("ntf_update_title", mapOf("v" to info.version)))
                put("body", tx("ntf_update_body"))
                put("type", "update")
                put("emoji", "🆕")
                put("date", "${d.dayOfMonth.toString().padStart(2, '0')}/${d.monthNumber.toString().padStart(2, '0')}")
                put("url", url)
            }.toString(),
        )

        // One notification per version, not one every 6 hours.
        if (settings.get(Prefs.lastNotifiedUpdateVersion) == info.version) return
        NotificationCenter.showUpdateAvailable(info.version, url)
        settings.put(Prefs.lastNotifiedUpdateVersion, info.version)
    }

    // ── News check ───────────────────────────────────────────────────────────

    /** Notifies the announcements published since the last check. Only when the person turned it on. */
    private suspend fun runNewsCheck() {
        if (!settings.get(Prefs.notifNewsEnabled)) return
        val items = NewsService.fetch()
        if (items.isEmpty()) return
        val lastId = settings.get(Prefs.notifNewsLastId)
        val newestId = items.first().id
        if (newestId.isEmpty() || newestId == lastId) return

        val unseen = ArrayList<com.sanobld.laststats.data.model.NewsItem>()
        for (it in items) {
            if (it.id == lastId) break
            unseen.add(it)
        }
        // First run: only the newest one, not the whole backlog.
        val toNotify = if (lastId.isEmpty()) listOf(items.first()) else unseen.reversed().take(5)
        for (it in toNotify) {
            NotificationCenter.showNews(it.id, it.title, it.body, it.type, it.emoji, it.date)
        }
        settings.put(Prefs.notifNewsLastId, newestId)
    }

    // ── Scrobble sync ────────────────────────────────────────────────────────

    /**
     * A full load the first time, then only the new scrobbles. The progress is shown as a notification
     * so the person sees it even with the app closed.
     */
    private suspend fun runScrobbleSync() {
        if (!settings.get(Prefs.scrobbleSyncEnabled)) return
        val cloud = CloudSync.connected() && CloudSync.enabled(SyncCategory.History)
        // What another device already downloaded comes from the cloud first: only the newest plays are asked for
        if (cloud) CloudSync.sync()
        if (cloud && settings.get(CloudSync.historyFromCloud)) return
        val service = service() ?: return
        if (ScrobblesRepository.isRunning) return // do not overlap

        try {
            if (ScrobblesRepository.isFirstLoad) {
                ScrobblesRepository.loadAll(service)
            } else {
                ScrobblesRepository.syncNew(service)
            }
        } catch (e: CancellationException) {
            NotificationCenter.cancelSyncProgress()
            throw e
        } catch (_: Exception) {
            NotificationCenter.cancelSyncProgress()
        }
        if (cloud) CloudSync.sync()
    }

    // ── Milestones ───────────────────────────────────────────────────────────

    private suspend fun runMilestoneCheck() {
        val intervalOn = settings.get(Prefs.notifMilestoneEnabled)
        val grandOn = settings.get(Prefs.notifGrandEnabled)
        if (!intervalOn && !grandOn) return
        val service = service() ?: return
        val count = try {
            service.getUserInfo()?.playCount?.let {
                com.sanobld.laststats.data.local.ScrobblesStore.init()
                com.sanobld.laststats.data.repository.ScrobblesRepository.displayTotal(it).toInt()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return
        if (count <= 0) return

        if (intervalOn) {
            val crossed = RecapSchedule.milestoneCrossed(
                settings.get(Prefs.notifMilestoneLastCount), count, settings.get(Prefs.notifMilestoneInterval),
            )
            if (crossed != null) NotificationCenter.showMilestone(crossed)
        }
        if (grandOn) {
            val grand = RecapSchedule.grandToAnnounce(count, settings.get(Prefs.notifGrandLast))
            if (grand != null) {
                NotificationCenter.showGrandMilestone(grand)
                settings.put(Prefs.notifGrandLast, grand)
            }
        }
        settings.put(Prefs.notifMilestoneLastCount, count)
    }

    // ── Recaps ───────────────────────────────────────────────────────────────

    /** The year recap goes out when any kind of notification is on. */
    fun yearRecapEnabled(): Boolean =
        settings.get(Prefs.notifGrandEnabled) || settings.get(Prefs.notifMilestoneEnabled) ||
            settings.get(Prefs.notifDailyEnabled) || settings.get(Prefs.notifWeeklyEnabled) ||
            settings.get(Prefs.notifNewsEnabled)

    private suspend fun runRecapCheck() {
        val now = now()
        val today = now.date

        if (yearRecapEnabled() && RecapSchedule.yearRecapDue(today, settings.get(Prefs.notifYearLast))) {
            // Mark first: a retry or an overlapping run can never send it twice.
            settings.put(Prefs.notifYearLast, today.year)
            NotificationCenter.showYearRecap(today.year - 1)
        }

        val service = service() ?: return
        val nowMinutes = RecapSchedule.timeMinutes(now)

        if (settings.get(Prefs.notifDailyEnabled)) {
            val target = settings.get(Prefs.notifDailyHour) * 60 + settings.get(Prefs.notifDailyMin)
            val todayId = RecapSchedule.dateId(today)
            if (settings.get(Prefs.notifDailyLastDay) < todayId && RecapSchedule.isNear(nowMinutes, target)) {
                val from = today.atStartOfDayIn(tz()).epochSeconds
                val result = fetchRangeStats(service, from, Clock.System.now().epochSeconds)
                if (result != null) {
                    NotificationCenter.showDailyRecap(result.first, result.second, "${today.dayOfMonth} ${RecapSchedule.monthAbbr(today.monthNumber)}")
                    settings.put(Prefs.notifDailyLastDay, todayId)
                }
            }
        }

        if (settings.get(Prefs.notifWeeklyEnabled)) {
            val target = settings.get(Prefs.notifWeeklyHour) * 60 + settings.get(Prefs.notifWeeklyMin)
            val weekId = RecapSchedule.isoWeekId(today)
            if (today.dayOfWeek.isoDayNumber == settings.get(Prefs.notifWeeklyDay) &&
                settings.get(Prefs.notifWeeklyLastWeek) < weekId && RecapSchedule.isNear(nowMinutes, target)
            ) {
                val from = RecapSchedule.mondayOf(today).atStartOfDayIn(tz()).epochSeconds
                val result = fetchRangeStats(service, from, Clock.System.now().epochSeconds)
                if (result != null) {
                    NotificationCenter.showWeeklyRecap(
                        result.first, result.second, tx("ntf_week", mapOf("w" to "${RecapSchedule.isoWeek(today)}")),
                    )
                    settings.put(Prefs.notifWeeklyLastWeek, weekId)
                }
            }
        }
    }

    /** Number of scrobbles in the range and the most played artist, or null when the service did not answer. */
    private suspend fun fetchRangeStats(service: LastFmService, fromSec: Long, toSec: Long): Pair<Int, String>? {
        return try {
            val first = service.getRecentTracks(limit = PAGE, page = 1, from = fromSec, to = toSec)
            val artists = ArrayList<String>()
            fun add(tracks: List<com.sanobld.laststats.data.model.Track>) {
                for (t in tracks) if (!t.nowPlaying) artists.add(t.artist)
            }
            add(first.tracks)
            var page = 2
            while (page <= first.totalPages && page <= MAX_PAGES) {
                add(service.getRecentTracks(limit = PAGE, page = page, from = fromSec, to = toSec).tracks)
                page++
            }
            first.total.toInt() to RecapSchedule.topName(artists)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    // ── Scheduling ───────────────────────────────────────────────────────────

    /** Registers or cancels every periodic task from the current settings. Call it at start-up and when a setting changes. */
    fun scheduleAll() {
        val host = SystemHost.background
        if (!host.supported) return

        if (settings.get(Prefs.notifMilestoneEnabled) || settings.get(Prefs.notifGrandEnabled)) {
            host.schedule(BackgroundTaskSpec(MILESTONE, 15))
        } else {
            host.cancel(MILESTONE)
        }

        if (settings.get(Prefs.notifDailyEnabled) || settings.get(Prefs.notifWeeklyEnabled) || yearRecapEnabled()) {
            host.schedule(BackgroundTaskSpec(RECAP, 60))
        } else {
            host.cancel(RECAP)
        }

        // Always on: runs every 6 hours and only notifies for a version not announced yet.
        host.schedule(BackgroundTaskSpec(UPDATE, 6 * 60, replace = false))

        if (settings.get(Prefs.notifNewsEnabled)) host.schedule(BackgroundTaskSpec(NEWS, 60)) else host.cancel(NEWS)

        if (settings.get(Prefs.scrobbleSyncEnabled)) {
            val hours = settings.get(Prefs.scrobbleSyncFreqHours).coerceAtLeast(1)
            host.schedule(BackgroundTaskSpec(SCROBBLE_SYNC, hours * 60L))
        } else {
            host.cancel(SCROBBLE_SYNC)
        }

        // Always on: the only way the widgets get fresh data while the app is closed.
        host.schedule(BackgroundTaskSpec(WIDGET_REFRESH, 30, replace = false))

        if (settings.get(Prefs.autoBackupEnabled)) {
            host.schedule(BackgroundTaskSpec(AUTO_BACKUP, 6 * 60, needsNetwork = false, replace = false))
        } else {
            host.cancel(AUTO_BACKUP)
        }
    }

    fun cancelAll() {
        SystemHost.background.cancelAll()
    }

    fun resetMilestoneCount() {
        settings.remove(Prefs.notifMilestoneLastCount)
    }

    fun resetGrandMilestone() {
        settings.remove(Prefs.notifGrandLast)
    }
}
