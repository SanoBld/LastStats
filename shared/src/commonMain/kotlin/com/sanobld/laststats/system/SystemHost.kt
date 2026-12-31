package com.sanobld.laststats.system

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// ── Notifications ────────────────────────────────────────────────────────────

enum class NotifChannel(val id: String) {
    Milestone("ls_milestone"),
    Grand("ls_grand_milestone"),
    Recap("ls_recap"),
    Update("ls_update"),
    News("ls_news"),
    Download("ls_download"),
    Sync("ls_scrobble_sync"),
}

object NotifId {
    const val MILESTONE = 1
    const val DAILY_RECAP = 2
    const val WEEKLY_RECAP = 3
    const val GRAND = 4
    const val UPDATE = 5
    const val SYNC = 6
    const val YEAR_RECAP = 7
    const val MERGE = 8
    const val DOWNLOAD = 20
    const val TEST = 99

    /** Stable id from the id of the news item, so the same item never shows twice. */
    fun news(newsId: String): Int = 1000 + (newsId.hashCode() and 0x7FFFFFF)
}

/** Buttons under a notification. */
enum class NotifAction(val id: String) {
    MarkRead("mark_read"),
    MarkAll("mark_all"),
    DownloadUpdate("download_update"),
    Install("install");

    companion object {
        fun of(id: String?): NotifAction? = entries.firstOrNull { it.id == id }
    }
}

enum class NotifStyle { Plain, BigText, Inbox }

/** Everything a platform needs to show one notification. */
data class NotificationSpec(
    val id: Int,
    val channel: NotifChannel,
    val title: String,
    val body: String,
    val style: NotifStyle = NotifStyle.BigText,
    /** Lines of the [NotifStyle.Inbox] style. */
    val lines: List<String> = emptyList(),
    val actions: List<NotifAction> = emptyList(),
    val colorArgb: Int = NotificationCenter.BRAND_RED,
    val payload: String = "",
    val important: Boolean = false,
    val ongoing: Boolean = false,
    val autoCancel: Boolean = true,
    val onlyAlertOnce: Boolean = false,
    /** -1 = no progress bar. */
    val progress: Int = -1,
    val progressMax: Int = 0,
    val indeterminate: Boolean = false,
)

data class ActiveNotification(val id: Int, val channelId: String, val body: String, val payload: String)

interface NotificationHost {
    /** False when the platform cannot show notifications (they are then silently skipped). */
    val supported: Boolean
    fun hasPermission(): Boolean
    suspend fun requestPermission(): Boolean
    fun post(spec: NotificationSpec)
    fun cancel(id: Int)
    fun active(): List<ActiveNotification>

    /** Shows the download notification in a service that keeps the app alive (Android). */
    fun startDownloadService(spec: NotificationSpec)
    fun stopDownloadService()
}

// ── Widgets ──────────────────────────────────────────────────────────────────

object WidgetNames {
    const val SCROBBLES = "ScrobbleCountWidgetProvider"
    const val LOVED = "LovedCountWidgetProvider"
    const val WEEKLY = "WeeklyScrobblesWidgetProvider"
    const val RECAP = "RecapWidgetProvider"
    const val HEATMAP = "HeatmapWidgetProvider"
    const val OVERVIEW = "OverviewWidgetProvider"
    const val OV_PLAYS = "OverviewPlaysWidgetProvider"
    const val OV_TOP = "OverviewTopWidgetProvider"
    const val TODAY = "TodayWidgetProvider"
    const val STREAK = "StreakWidgetProvider"
    const val TOP_ARTIST = "TopArtistWidgetProvider"
    const val WEEK_CHART = "WeekChartWidgetProvider"
    const val CARD_NOW = "CardNowPlayingWidgetProvider"
    const val CARD_COUNTERS = "CardCountersWidgetProvider"
    const val HOUR_WEEK = "HourWeekWidgetProvider"
    val cards = listOf(CARD_NOW, CARD_COUNTERS)
    val all = listOf(SCROBBLES, LOVED, WEEKLY, RECAP, HEATMAP, OVERVIEW, OV_PLAYS, OV_TOP, TODAY, STREAK, TOP_ARTIST, WEEK_CHART, HOUR_WEEK) + cards
}

/** One widget of the in-app gallery: its provider name, its title and what it shows. */
data class WidgetInfo(val name: String, val title: String, val description: String, val wDp: Int, val hDp: Int, val installed: Int)

interface WidgetHost {
    val supported: Boolean

    /** Stores values (String, Boolean or Long) for the widgets. */
    fun save(values: Map<String, Any>)

    /** Asks the system to redraw these widgets. */
    fun update(providers: List<String>)

    /** False only when no widget at all sits on the home screen. */
    fun anyPlaced(): Boolean = true

    /** True when the launcher can add a widget from inside the app. */
    val canPin: Boolean get() = false

    /** Asks the launcher to add this widget to the home screen. False when it cannot. */
    fun pin(name: String): Boolean = false

    /** Every widget the app offers, in the gallery order. */
    fun gallery(): List<WidgetInfo> = emptyList()

    /** The widget drawn as it looks now, as PNG bytes, or null when it cannot be drawn here. */
    fun preview(name: String, wDp: Int, hDp: Int): ByteArray? = null
}

// ── Background work ──────────────────────────────────────────────────────────

data class BackgroundTaskSpec(
    val name: String,
    val intervalMinutes: Long,
    val needsNetwork: Boolean = true,
    /** True: restart the schedule. False: keep the one that already runs. */
    val replace: Boolean = true,
)

interface BackgroundHost {
    val supported: Boolean
    fun schedule(task: BackgroundTaskSpec)
    fun cancel(name: String)
    fun cancelAll()
}

// ── App update and downloads ─────────────────────────────────────────────────

interface InstallerHost {
    /** The platform can install an Android package. */
    val canInstallApk: Boolean

    /** The platform can run a desktop installer (Windows setup, macOS disk image, Linux package). */
    val canRunInstaller: Boolean

    /** Linux only: "deb" or "rpm" when the app was installed from that package, so updates use it too. */
    val linuxPackage: String? get() = null

    /** The person allowed installs from this app (Android). */
    fun canInstall(): Boolean
    fun openInstallSettings()
    fun installApk(path: String): Boolean

    /** Starts the installer then quits the app. Returns false when it could not start. */
    fun runInstallerAndExit(path: String, args: List<String>): Boolean

    /** Copies a file to the Downloads folder. Returns where it went, or null. */
    fun saveToDownloads(path: String, name: String): String?
    fun openDownloads(where: String?)
    fun tempDir(): String
}

// ── App icon ─────────────────────────────────────────────────────────────────

interface AppIconHost {
    val supported: Boolean
    fun current(): String
    fun set(key: String): Boolean
    fun pin(key: String): Boolean
}

// ── Files and sharing ────────────────────────────────────────────────────────

class PickedFile(val name: String, val bytes: ByteArray)

interface FileHost {
    /** The person can pick a folder (used by the automatic backup). */
    val canPickFolder: Boolean

    /** "Save as" dialog. True when the file was written. */
    suspend fun saveFile(suggestedName: String, bytes: ByteArray, mime: String): Boolean

    /** File picker. Null when cancelled or unreadable. */
    suspend fun pickFile(mimes: List<String>): PickedFile?

    /** Folder picker. Returns a path or a content address, or null. */
    suspend fun pickFolder(): String?

    /** Writes a file inside a folder given by [pickFolder] (or a plain path). */
    fun writeInFolder(folder: String, name: String, bytes: ByteArray): Boolean
    fun listFolder(folder: String): List<String>
    fun deleteInFolder(folder: String, name: String)
    fun folderExists(folder: String): Boolean

    /** Opens the share sheet. On desktop the file is copied to Downloads and shown instead. */
    suspend fun shareFile(path: String, mime: String, text: String?): Boolean
}

// ── Registry ─────────────────────────────────────────────────────────────────

private object NoNotifications : NotificationHost {
    override val supported = false
    override fun hasPermission() = false
    override suspend fun requestPermission() = false
    override fun post(spec: NotificationSpec) {}
    override fun cancel(id: Int) {}
    override fun active(): List<ActiveNotification> = emptyList()
    override fun startDownloadService(spec: NotificationSpec) {}
    override fun stopDownloadService() {}
}

private object NoWidgets : WidgetHost {
    override val supported = false
    override fun save(values: Map<String, Any>) {}
    override fun update(providers: List<String>) {}
}

private object NoBackground : BackgroundHost {
    override val supported = false
    override fun schedule(task: BackgroundTaskSpec) {}
    override fun cancel(name: String) {}
    override fun cancelAll() {}
}

private object NoInstaller : InstallerHost {
    override val canInstallApk = false
    override val canRunInstaller = false
    override fun canInstall() = false
    override fun openInstallSettings() {}
    override fun installApk(path: String) = false
    override fun runInstallerAndExit(path: String, args: List<String>) = false
    override fun saveToDownloads(path: String, name: String): String? = null
    override fun openDownloads(where: String?) {}
    override fun tempDir(): String = ""
}

private object NoAppIcon : AppIconHost {
    override val supported = false
    override fun current() = "default"
    override fun set(key: String) = false
    override fun pin(key: String) = false
}

private object NoFiles : FileHost {
    override val canPickFolder = false
    override suspend fun saveFile(suggestedName: String, bytes: ByteArray, mime: String) = false
    override suspend fun pickFile(mimes: List<String>): PickedFile? = null
    override suspend fun pickFolder(): String? = null
    override fun writeInFolder(folder: String, name: String, bytes: ByteArray) = false
    override fun listFolder(folder: String): List<String> = emptyList()
    override fun deleteInFolder(folder: String, name: String) {}
    override fun folderExists(folder: String) = false
    override suspend fun shareFile(path: String, mime: String, text: String?) = false
}

/** Each platform installs its own implementations once at start-up. */
object SystemHost {
    var notifications: NotificationHost = NoNotifications
    var widgets: WidgetHost = NoWidgets
    var background: BackgroundHost = NoBackground
    var installer: InstallerHost = NoInstaller
    var appIcon: AppIconHost = NoAppIcon
    var files: FileHost = NoFiles
}

/** Taps on notifications reach the screens through here. */
object NotificationRouter {
    private val _open = MutableStateFlow<Map<String, String>?>(null)

    /** Decoded payload of the notification the person tapped: the detail page shows it. */
    val open: StateFlow<Map<String, String>?> = _open

    private val _updateUrl = MutableStateFlow<String?>(null)

    /** Set when the person tapped "Download" on the update notification: the install sheet opens. */
    val updateUrl: StateFlow<String?> = _updateUrl

    fun show(data: Map<String, String>) {
        _open.value = data
    }

    fun consume() {
        _open.value = null
    }

    fun requestUpdate(url: String) {
        _updateUrl.value = url
    }

    fun consumeUpdate() {
        _updateUrl.value = null
    }
}
