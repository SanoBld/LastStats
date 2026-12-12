package com.sanobld.laststats.system

import android.net.Uri
import com.sanobld.laststats.MainActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Lets code outside the activity open system dialogs (permission, file pickers) and wait for the answer.
 * The activity registers its launchers once and sets [activity].
 */
object ActivityBridge {
    @Volatile
    var activity: MainActivity? = null

    private val lock = Mutex()

    private var permission: CompletableDeferred<Boolean>? = null
    private var create: CompletableDeferred<Uri?>? = null
    private var open: CompletableDeferred<Uri?>? = null
    private var tree: CompletableDeferred<Uri?>? = null

    // Only one dialog at a time: the launchers keep a single pending answer.
    private suspend fun <T> dialog(
        slot: (CompletableDeferred<T>?) -> Unit,
        launch: (MainActivity) -> Unit,
        none: T,
    ): T {
        val a = activity ?: return none
        return lock.withLock {
            val d = CompletableDeferred<T>()
            slot(d)
            try {
                launch(a)
                d.await()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                none
            } finally {
                slot(null)
            }
        }
    }

    suspend fun requestNotifications(): Boolean = dialog<Boolean>({ permission = it }, { it.launchNotificationPermission() }, false)

    suspend fun createDocument(name: String, mime: String): Uri? =
        dialog<Uri?>({ create = it }, { it.launchCreateDocument(name, mime) }, null)

    suspend fun openDocument(mimes: List<String>): Uri? =
        dialog<Uri?>({ open = it }, { it.launchOpenDocument(mimes) }, null)

    suspend fun openTree(): Uri? = dialog<Uri?>({ tree = it }, { it.launchOpenTree() }, null)

    fun onPermission(granted: Boolean) {
        permission?.complete(granted)
    }

    fun onCreate(uri: Uri?) {
        create?.complete(uri)
    }

    fun onOpen(uri: Uri?) {
        open?.complete(uri)
    }

    fun onTree(uri: Uri?) {
        tree?.complete(uri)
    }
}
