package com.sanobld.laststats.system

import com.sanobld.laststats.AppContainer
import com.sanobld.laststats.core.IoDispatcher
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.awt.Image
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import kotlin.system.exitProcess

private val isWindows: Boolean get() = System.getProperty("os.name").lowercase().contains("win")

private fun downloadsDir(): File {
    val dir = File(System.getProperty("user.home"), "Downloads")
    dir.mkdirs()
    return dir
}

/** Runs [block] on the Swing thread and waits for the result. */
private fun <T> onEdt(block: () -> T): T {
    var out: Result<T>? = null
    EventQueue.invokeAndWait { out = runCatching(block) }
    return out!!.getOrThrow()
}

private fun trayImage(): Image {
    try {
        val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream("icon.png")
        if (stream != null) {
            val img = stream.use { ImageIO.read(it) }
            if (img != null) return img
        }
    } catch (_: Throwable) {
    }
    val img = BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.color = java.awt.Color(0xD5, 0x10, 0x07)
    g.fillOval(2, 2, 28, 28)
    g.dispose()
    return img
}

/**
 * Native notifications of each system:
 * - Windows: the tray icon message, which Windows 10 and 11 show as a real toast in the action centre
 *   (named "LastStats" with its icon, as the app sets its AppUserModelID at start);
 * - Linux: notify-send (libnotify), the notifications of GNOME, KDE and the others, with the app icon;
 * - macOS: the notification centre (osascript).
 * Progress notifications are skipped, results are shown.
 */
class DesktopNotifications : NotificationHost {
    private var tray: TrayIcon? = null
    private var failed = false
    private var lastPayload: String = ""
    private val os = System.getProperty("os.name").lowercase()
    private val linux = os.contains("linux")
    private val mac = os.contains("mac")

    override val supported: Boolean
        get() = !java.awt.GraphicsEnvironment.isHeadless() && (linux || mac || (!failed && SystemTray.isSupported()))

    private fun icon(): TrayIcon? {
        tray?.let { return it }
        if (failed || !SystemTray.isSupported()) return null
        return try {
            val t = TrayIcon(trayImage(), "LastStats")
            t.isImageAutoSize = true
            t.addActionListener {
                val payload = lastPayload
                AppContainer.instanceOrNull?.appScope?.launch {
                    try {
                        NotificationCenter.handleTap(payload)
                    } catch (_: Exception) {
                    }
                }
            }
            SystemTray.getSystemTray().add(t)
            tray = t
            t
        } catch (_: Throwable) {
            failed = true
            null
        }
    }

    /** The app icon as a file, for notify-send. */
    private val iconFile: String by lazy {
        try {
            val f = File(System.getProperty("java.io.tmpdir"), "laststats_notif_icon.png")
            if (!f.exists()) ImageIO.write(trayImage() as java.awt.image.RenderedImage, "png", f)
            f.absolutePath
        } catch (_: Throwable) {
            ""
        }
    }

    private fun run(vararg cmd: String): Boolean = try {
        ProcessBuilder(*cmd).redirectErrorStream(true).start().let { p ->
            p.inputStream.close()
            true
        }
    } catch (_: Throwable) {
        false
    }

    private fun postLinux(spec: NotificationSpec): Boolean {
        val args = mutableListOf("notify-send", "--app-name=LastStats", "--hint=string:desktop-entry:laststats")
        if (iconFile.isNotEmpty()) args += "--icon=$iconFile"
        args += "--urgency=" + if (spec.important) "critical" else "normal"
        args += spec.title
        args += spec.body
        return run(*args.toTypedArray())
    }

    private fun postMac(spec: NotificationSpec): Boolean = run(
        "osascript",
        "-e", "on run argv",
        "-e", "display notification (item 2 of argv) with title \"LastStats\" subtitle (item 1 of argv)",
        "-e", "end run",
        spec.title, spec.body,
    )

    override fun hasPermission(): Boolean = supported

    override suspend fun requestPermission(): Boolean = supported

    override fun post(spec: NotificationSpec) {
        if (spec.progress >= 0 || spec.indeterminate) return
        lastPayload = spec.payload
        if (linux && postLinux(spec)) return
        if (mac && postMac(spec)) return
        val t = icon() ?: return
        // NONE: Windows shows the app icon in the toast instead of a generic "info" sign
        t.displayMessage(spec.title, spec.body, TrayIcon.MessageType.NONE)
    }

    override fun cancel(id: Int) {}

    override fun active(): List<ActiveNotification> = emptyList()

    override fun startDownloadService(spec: NotificationSpec) {}

    override fun stopDownloadService() {}
}

/**
 * Installs updates in place: the Windows setup, the macOS disk image (copied over the app) and the Linux
 * package the app came from (through the system password prompt). Also saves downloads to the Downloads folder.
 */
class DesktopInstaller : InstallerHost {
    override val canInstallApk: Boolean = false
    override val linuxPackage: String? by lazy { if (isLinux) detectLinuxPackage() else null }

    override val canRunInstaller: Boolean get() = isWindows || isMac || linuxPackage != null

    override fun canInstall(): Boolean = false

    override fun openInstallSettings() {}

    override fun installApk(path: String): Boolean = false

    override fun runInstallerAndExit(path: String, args: List<String>): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase()
        if (isMac) return ext == "dmg" && runUnixUpdate(macScript(path))
        if (isLinux) return ext == linuxPackage && runUnixUpdate(linuxScript(path, ext))
        if (!isWindows || ext != "exe") return false
        return try {
            // "start" goes through the shell, so a setup that asks for admin rights still opens.
            ProcessBuilder(listOf("cmd", "/c", "start", "", path) + args).start()
            Thread {
                Thread.sleep(800)
                exitProcess(0)
            }.start()
            true
        } catch (_: Throwable) {
            false
        }
    }

    override fun saveToDownloads(path: String, name: String): String? = try {
        val target = File(downloadsDir(), name)
        File(path).copyTo(target, overwrite = true)
        target.absolutePath
    } catch (_: Throwable) {
        null
    }

    override fun openDownloads(where: String?) {
        try {
            if (!Desktop.isDesktopSupported()) return
            val desktop = Desktop.getDesktop()
            val file = where?.let { File(it) }?.takeIf { it.exists() }
            if (file != null && desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR)) {
                desktop.browseFileDirectory(file)
            } else {
                desktop.open(file?.parentFile ?: downloadsDir())
            }
        } catch (_: Throwable) {
        }
    }

    override fun tempDir(): String = ""
}

/** File dialogs and folders on desktop. Sharing copies the file to Downloads and shows it. */
class DesktopFiles : FileHost {
    override val canPickFolder: Boolean = true

    override suspend fun saveFile(suggestedName: String, bytes: ByteArray, mime: String): Boolean =
        withContext(IoDispatcher) {
            try {
                val chosen = onEdt {
                    val dialog = FileDialog(null as Frame?, "", FileDialog.SAVE)
                    dialog.file = suggestedName
                    dialog.isVisible = true
                    val f = dialog.file
                    val d = dialog.directory
                    if (f == null || d == null) null else File(d, f)
                } ?: return@withContext false
                chosen.writeBytes(bytes)
                true
            } catch (_: Throwable) {
                false
            }
        }

    override suspend fun pickFile(mimes: List<String>): PickedFile? = withContext(IoDispatcher) {
        try {
            val chosen = onEdt {
                val dialog = FileDialog(null as Frame?, "", FileDialog.LOAD)
                dialog.isVisible = true
                val f = dialog.file
                val d = dialog.directory
                if (f == null || d == null) null else File(d, f)
            } ?: return@withContext null
            PickedFile(chosen.name, chosen.readBytes())
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun pickFolder(): String? = withContext(IoDispatcher) {
        try {
            onEdt {
                val chooser = JFileChooser()
                chooser.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile.absolutePath else null
            }
        } catch (_: Throwable) {
            null
        }
    }

    override fun writeInFolder(folder: String, name: String, bytes: ByteArray): Boolean = PlainFolders.write(folder, name, bytes)

    override fun listFolder(folder: String): List<String> = PlainFolders.list(folder)

    override fun deleteInFolder(folder: String, name: String) = PlainFolders.delete(folder, name)

    override fun folderExists(folder: String): Boolean = PlainFolders.exists(folder)

    override suspend fun shareFile(path: String, mime: String, text: String?): Boolean = withContext(IoDispatcher) {
        try {
            val source = File(path)
            val target = File(downloadsDir(), source.name)
            source.copyTo(target, overwrite = true)
            // No share sheet on a computer: the text (with its link) goes to the clipboard, ready to paste
            // next to the file.
            if (!text.isNullOrEmpty()) {
                runCatching {
                    java.awt.Toolkit.getDefaultToolkit().systemClipboard
                        .setContents(java.awt.datatransfer.StringSelection(text), null)
                }
            }
            if (Desktop.isDesktopSupported()) {
                val desktop = Desktop.getDesktop()
                if (desktop.isSupported(Desktop.Action.BROWSE_FILE_DIR)) desktop.browseFileDirectory(target) else desktop.open(target.parentFile)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }
}

/** Puts the desktop implementations into [SystemHost]. Call it before the shared start-up. */
object DesktopSystem {
    fun install() {
        SystemHost.notifications = DesktopNotifications()
        SystemHost.background = InProcessScheduler()
        SystemHost.installer = DesktopInstaller()
        SystemHost.files = DesktopFiles()
    }
}

private val osName: String get() = System.getProperty("os.name").lowercase()
private val isMac: Boolean get() = osName.contains("mac")
private val isLinux: Boolean get() = osName.contains("linux")

/** The launcher of the installed app (jpackage sets it), e.g. /opt/laststats/bin/laststats. */
private fun appLauncher(): String? = System.getProperty("jpackage.app-path")?.takeIf { File(it).exists() }

/** "deb" or "rpm" when this copy was installed from that package (it lives in /opt/laststats). */
private fun detectLinuxPackage(): String? {
    val launcher = appLauncher() ?: return null
    if (!launcher.startsWith("/opt/")) return null
    val owner = fun(cmd: List<String>): Boolean = try {
        ProcessBuilder(cmd).redirectErrorStream(true).start().let { p -> p.inputStream.readBytes(); p.waitFor() == 0 }
    } catch (_: Throwable) {
        false
    }
    return when {
        File("/var/lib/dpkg/info/laststats.list").exists() -> "deb"
        owner(listOf("rpm", "-qf", launcher)) -> "rpm"
        owner(listOf("dpkg", "-S", launcher)) -> "deb"
        else -> null
    }
}

private fun sq(s: String) = "'" + s.replace("'", "'\\''") + "'"

/**
 * macOS: once the app has quit, mounts the disk image, replaces the app bundle with the new one,
 * then opens it again. When the bundle cannot be written (no rights), the disk image is opened instead.
 */
private fun macScript(dmg: String): String {
    val bundle = appLauncher()?.let { File(it).parentFile?.parentFile?.parentFile }?.takeIf { it.name.endsWith(".app") }
    val dest = bundle?.absolutePath ?: "/Applications/LastStats.app"
    return """
        MNT=${'$'}(mktemp -d /tmp/laststats-update.XXXXXX)
        if hdiutil attach -nobrowse -quiet -mountpoint "${'$'}MNT" ${sq(dmg)}; then
          APP=${'$'}(ls -d "${'$'}MNT"/*.app | head -n 1)
          if [ -n "${'$'}APP" ] && rm -rf ${sq(dest)}.old && mv ${sq(dest)} ${sq(dest)}.old 2>/dev/null && ditto "${'$'}APP" ${sq(dest)}; then
            rm -rf ${sq(dest)}.old
            xattr -dr com.apple.quarantine ${sq(dest)} 2>/dev/null
            hdiutil detach -quiet "${'$'}MNT"
            open ${sq(dest)}
            exit 0
          fi
          [ -d ${sq(dest)}.old ] && [ ! -d ${sq(dest)} ] && mv ${sq(dest)}.old ${sq(dest)}
          hdiutil detach -quiet "${'$'}MNT"
        fi
        open ${sq(dmg)}
    """.trimIndent()
}

/**
 * Linux: once the app has quit, installs the package with the system's own tool behind the graphical
 * password prompt (pkexec), then starts the app again. Without pkexec, or when it fails, the package
 * opens in the software centre instead.
 */
private fun linuxScript(pkg: String, ext: String): String {
    val install = if (ext == "deb") {
        "apt-get install -y --allow-downgrades \"${'$'}0\" || dpkg -i \"${'$'}0\""
    } else {
        "dnf install -y \"${'$'}0\" || zypper --non-interactive install --allow-unsigned-rpm \"${'$'}0\" || rpm -U --replacepkgs \"${'$'}0\""
    }
    val launcher = appLauncher() ?: "/opt/laststats/bin/laststats"
    return """
        if command -v pkexec >/dev/null 2>&1 && pkexec sh -c ${sq(install)} ${sq(pkg)}; then
          nohup ${sq(launcher)} >/dev/null 2>&1 &
          exit 0
        fi
        xdg-open ${sq(pkg)}
    """.trimIndent()
}

/** Writes [body] to a script that waits for this app to quit, starts it detached, then quits. */
private fun runUnixUpdate(body: String): Boolean = try {
    val pid = ProcessHandle.current().pid()
    val script = File.createTempFile("laststats-update", ".sh")
    script.writeText("#!/bin/sh\nwhile kill -0 $pid 2>/dev/null; do sleep 0.3; done\n$body\n")
    script.setExecutable(true)
    val log = File(script.parentFile, "laststats-update.log")
    ProcessBuilder("/bin/sh", script.absolutePath)
        .redirectOutput(ProcessBuilder.Redirect.appendTo(log))
        .redirectErrorStream(true)
        .start()
    Thread {
        Thread.sleep(800)
        exitProcess(0)
    }.start()
    true
} catch (_: Throwable) {
    false
}

