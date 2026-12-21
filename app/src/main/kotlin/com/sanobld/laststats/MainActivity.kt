package com.sanobld.laststats

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.sanobld.laststats.system.ActivityBridge
import com.sanobld.laststats.system.AndroidSystem
import com.sanobld.laststats.system.NotifAction
import com.sanobld.laststats.system.NotificationCenter
import com.sanobld.laststats.system.notifications.NotifIntents
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** "Save as" dialog with a name and a type chosen at call time. */
private class CreateDocumentContract : ActivityResultContract<Pair<String, String>, Uri?>() {
    override fun createIntent(context: Context, input: Pair<String, String>): Intent =
        Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(input.second)
            .putExtra(Intent.EXTRA_TITLE, input.first)

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? =
        if (resultCode == android.app.Activity.RESULT_OK) intent?.data else null
}

class MainActivity : AppCompatActivity() {
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { ActivityBridge.onPermission(it) }
    private val createLauncher =
        registerForActivityResult(CreateDocumentContract()) { ActivityBridge.onCreate(it) }
    private val openLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { ActivityBridge.onOpen(it) }
    private val treeLauncher =
        registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { ActivityBridge.onTree(it) }

    fun launchNotificationPermission() {
        permissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    fun launchCreateDocument(name: String, mime: String) {
        createLauncher.launch(name to mime)
    }

    fun launchOpenDocument(mimes: List<String>) {
        openLauncher.launch(if (mimes.isEmpty()) arrayOf("*/*") else mimes.toTypedArray())
    }

    fun launchOpenTree() {
        treeLauncher.launch(null)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // The splash shows the chosen launcher logo, on black or white with the system theme
        val iconKey = com.sanobld.laststats.system.icon.enabledIconKey(this)
        setTheme(com.sanobld.laststats.system.icon.splashThemeFor(iconKey))
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AndroidPlatform.activity = this
        ActivityBridge.activity = this
        com.sanobld.laststats.system.icon.applySplashTheme(this, iconKey)
        // A crash last time: show it (with a Copy button) before the app opens, so it can be sent
        if (savedInstanceState == null) {
            CrashReport.showIfAny(this) {
                setContent { App() }
                handleIntent(intent)
            }
        } else {
            setContent { App() }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    /** A tap on a notification, or on one of its buttons that needs the screen. */
    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val link = intent.data
        if (link != null && link.scheme == "laststats") {
            val user = com.sanobld.laststats.data.remote.QrLinkService.usernameFromScan(link.toString())
            intent.data = null
            val c = AppContainer.instanceOrNull
            if (user != null && c != null) {
                c.appScope.launch {
                    withTimeoutOrNull(10_000) { c.storageReady.first { it } }
                    kotlinx.coroutines.delay(600)
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        com.sanobld.laststats.ui.navigation.ProfileLauncher.open(user)
                    }
                }
            }
            return
        }
        val payload = intent.getStringExtra(NotifIntents.PAYLOAD)
        val action = NotifAction.of(intent.getStringExtra(NotifIntents.ACTION))
        val id = intent.getIntExtra(NotifIntents.ID, -1)
        if (payload == null && action == null) return
        // Remove the extras so a new window of the same intent does not run it twice.
        intent.removeExtra(NotifIntents.PAYLOAD)
        intent.removeExtra(NotifIntents.ACTION)
        intent.removeExtra(NotifIntents.ID)
        if (id >= 0 && action != null) {
            try {
                getSystemService(NotificationManager::class.java)?.cancel(id)
            } catch (_: Throwable) {
            }
        }
        val container = AppContainer.instanceOrNull ?: return
        container.appScope.launch {
            withTimeoutOrNull(10_000) { container.storageReady.first { it } }
            if (action != null) NotificationCenter.handleAction(action, payload) else NotificationCenter.handleTap(payload)
        }
    }

    override fun onStart() {
        super.onStart()
        com.sanobld.laststats.core.AppVisibility.set(true)
    }

    override fun onStop() {
        com.sanobld.laststats.core.AppVisibility.set(false)
        AndroidSystem.applyPendingIcon()
        super.onStop()
    }

    override fun onDestroy() {
        if (AndroidPlatform.activity === this) AndroidPlatform.activity = null
        if (ActivityBridge.activity === this) ActivityBridge.activity = null
        AndroidSystem.applyPendingIcon()
        super.onDestroy()
    }
}
