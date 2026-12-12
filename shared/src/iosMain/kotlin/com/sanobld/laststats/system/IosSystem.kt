@file:OptIn(ExperimentalForeignApi::class)

package com.sanobld.laststats.system

import com.sanobld.laststats.AppContainer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUUID
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UIKit.popoverPresentationController
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNAuthorizationStatusAuthorized
import platform.UserNotifications.UNAuthorizationStatusProvisional
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationPresentationOptionBanner
import platform.UserNotifications.UNNotificationPresentationOptionSound
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationResponse
import platform.UserNotifications.UNUserNotificationCenter
import platform.UserNotifications.UNUserNotificationCenterDelegateProtocol
import platform.darwin.NSObject
import kotlin.coroutines.resume

/** Shows banners while the app is open and sends taps to the app. */
private class IosNotificationDelegate : NSObject(), UNUserNotificationCenterDelegateProtocol {
    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        willPresentNotification: UNNotification,
        withCompletionHandler: (platform.UserNotifications.UNNotificationPresentationOptions) -> Unit,
    ) {
        withCompletionHandler(UNNotificationPresentationOptionBanner or UNNotificationPresentationOptionSound)
    }

    override fun userNotificationCenter(
        center: UNUserNotificationCenter,
        didReceiveNotificationResponse: UNNotificationResponse,
        withCompletionHandler: () -> Unit,
    ) {
        val payload = didReceiveNotificationResponse.notification.request.content.userInfo["payload"] as? String ?: ""
        AppContainer.instanceOrNull?.appScope?.launch {
            try {
                NotificationCenter.handleTap(payload)
            } catch (_: Exception) {
            }
        }
        withCompletionHandler()
    }
}

/**
 * Local notifications on iPhone. The app can only show them while it runs or when the system delivers
 * ones that were scheduled by the app itself: there are no background workers here.
 */
class IosNotifications : NotificationHost {
    private val center = UNUserNotificationCenter.currentNotificationCenter()
    private val delegate = IosNotificationDelegate()

    private var allowed = false

    init {
        center.delegate = delegate
        refreshStatus()
    }

    private fun refreshStatus() {
        center.getNotificationSettingsWithCompletionHandler { settings ->
            val s = settings?.authorizationStatus
            allowed = s == UNAuthorizationStatusAuthorized || s == UNAuthorizationStatusProvisional
        }
    }

    override val supported: Boolean = true

    override fun hasPermission(): Boolean = allowed

    override suspend fun requestPermission(): Boolean = suspendCancellableCoroutine { cont ->
        center.requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionBadge or UNAuthorizationOptionSound,
        ) { granted, _ ->
            allowed = granted
            if (cont.isActive) cont.resume(granted)
        }
    }

    override fun post(spec: NotificationSpec) {
        if (!allowed) return
        // A progress notification cannot be updated in place on iOS: only the results are shown.
        if (spec.progress >= 0 || spec.indeterminate) return
        val content = UNMutableNotificationContent()
        content.setTitle(spec.title)
        content.setBody(spec.body)
        content.setUserInfo(mapOf("payload" to spec.payload))
        // Native look: grouped by kind in the notification centre, the kind as subtitle, a sound for big news
        content.setThreadIdentifier(spec.channel.id)
        content.setSubtitle(NotificationCenter.channelName(spec.channel))
        if (spec.important) content.setSound(platform.UserNotifications.UNNotificationSound.defaultSound())
        val request = UNNotificationRequest.requestWithIdentifier(spec.id.toString(), content, null)
        center.addNotificationRequest(request, withCompletionHandler = null)
    }

    override fun cancel(id: Int) {
        center.removePendingNotificationRequestsWithIdentifiers(listOf(id.toString()))
        center.removeDeliveredNotificationsWithIdentifiers(listOf(id.toString()))
    }

    // The delivered list can only be read asynchronously on iOS.
    override fun active(): List<ActiveNotification> = emptyList()

    override fun startDownloadService(spec: NotificationSpec) {}

    override fun stopDownloadService() {}
}

private class PickerDelegate(private val onDone: (List<NSURL>?) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        onDone(didPickDocumentsAtURLs.filterIsInstance<NSURL>())
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        onDone(null)
    }
}

private fun topViewController(): UIViewController? {
    var vc: UIViewController? = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (true) {
        val next = vc?.presentedViewController ?: break
        vc = next
    }
    return vc
}

/** Save, open and share through the system document picker and share sheet. */
class IosFiles : FileHost {
    // The picker only keeps a weak link to its delegate: hold it here while the picker is open.
    private var activeDelegate: PickerDelegate? = null

    // Folders cannot be kept between runs without bookmarks: the automatic backup uses the app folder.
    override val canPickFolder: Boolean = false

    private suspend fun pick(make: () -> UIDocumentPickerViewController): List<NSURL>? =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val delegate = PickerDelegate { urls ->
                    activeDelegate = null
                    if (cont.isActive) cont.resume(urls)
                }
                activeDelegate = delegate
                val picker = make()
                picker.delegate = delegate
                val top = topViewController()
                if (top == null) {
                    activeDelegate = null
                    cont.resume(null)
                } else {
                    top.presentViewController(picker, animated = true, completion = null)
                }
            }
        }

    override suspend fun saveFile(suggestedName: String, bytes: ByteArray, mime: String): Boolean {
        val tmp = NSTemporaryDirectory().trimEnd('/') + "/" + NSUUID().UUIDString
        val file = "$tmp/$suggestedName".toPath()
        return try {
            FileSystem.SYSTEM.createDirectories(tmp.toPath())
            FileSystem.SYSTEM.write(file) { write(bytes) }
            val urls = pick {
                UIDocumentPickerViewController(forExportingURLs = listOf(NSURL.fileURLWithPath(file.toString())), asCopy = true)
            }
            !urls.isNullOrEmpty()
        } catch (_: Throwable) {
            false
        } finally {
            try {
                FileSystem.SYSTEM.deleteRecursively(tmp.toPath())
            } catch (_: Throwable) {
            }
        }
    }

    override suspend fun pickFile(mimes: List<String>): PickedFile? {
        val urls = pick {
            UIDocumentPickerViewController(forOpeningContentTypes = listOfNotNull(UTTypeItem), asCopy = true)
        }
        val path = urls?.firstOrNull()?.path ?: return null
        return try {
            val p = path.toPath()
            PickedFile(p.name, FileSystem.SYSTEM.read(p) { readByteArray() })
        } catch (_: Throwable) {
            null
        }
    }

    override suspend fun pickFolder(): String? = null

    override fun writeInFolder(folder: String, name: String, bytes: ByteArray): Boolean = PlainFolders.write(folder, name, bytes)

    override fun listFolder(folder: String): List<String> = PlainFolders.list(folder)

    override fun deleteInFolder(folder: String, name: String) = PlainFolders.delete(folder, name)

    override fun folderExists(folder: String): Boolean = PlainFolders.exists(folder)

    override suspend fun shareFile(path: String, mime: String, text: String?): Boolean =
        withContext(Dispatchers.Main) {
            val top = topViewController() ?: return@withContext false
            val items = ArrayList<Any>()
            items.add(NSURL.fileURLWithPath(path))
            if (!text.isNullOrEmpty()) items.add(text)
            val sheet = UIActivityViewController(activityItems = items, applicationActivities = null)
            // On iPad the sheet needs an anchor.
            sheet.popoverPresentationController?.sourceView = top.view
            top.presentViewController(sheet, animated = true, completion = null)
            true
        }
}

/** Puts the iPhone implementations into [SystemHost]. Widgets and the app icon are not available. */
object IosSystem {
    fun install() {
        SystemHost.notifications = IosNotifications()
        SystemHost.background = InProcessScheduler()
        SystemHost.files = IosFiles()
    }
}
