package com.sanobld.laststats

import com.sanobld.laststats.core.AppState
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.core.LocaleManager
import com.sanobld.laststats.core.createSettingsDataStore
import com.sanobld.laststats.core.platformInstallCrashHandler
import com.sanobld.laststats.data.local.CrashLogStore
import com.sanobld.laststats.domain.LibraryMerge
import com.sanobld.laststats.data.local.CustomFontStore
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.remote.ApiUsage
import com.sanobld.laststats.data.remote.InternalKeys
import com.sanobld.laststats.data.remote.LbAdapter
import com.sanobld.laststats.system.SystemStartup
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/** Starts the shared part of the app. Every platform calls [start] once before showing the UI. */
object AppBootstrap {
    private var started = false

    fun start() {
        if (started) return
        started = true
        platformInstallCrashHandler { CrashLogStore.logErrorBlocking(it, "uncaught") }
        val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.Default +
                CoroutineExceptionHandler { _, e -> CrashLogStore.logErrorBlocking(e, "coroutine") },
        )
        val settings = runBlocking { SettingsStore.create(createSettingsDataStore(), scope) }
        val state = AppState(settings, scope)
        val container = AppContainer(scope, settings, state)
        AppContainer.install(container)
        if (settings.get(Prefs.sessionOnly)) {
            // "Remember me" was off: the login only lasted for the last session.
            settings.putAll {
                Prefs.username.remove(it)
                Prefs.apiKey.remove(it)
                Prefs.secretKey.remove(it)
                Prefs.sessionKey.remove(it)
                Prefs.sessionOnly.remove(it)
                // The cloud would sign the person back in
                com.sanobld.laststats.system.sync.CloudSync.provider.remove(it)
            }
        }
        DataSource.load(settings)
        LibraryMerge.load(settings)
        state.init()

        val explicit = LocaleManager.systemChoice()
        if (explicit != null) {
            if (explicit != settings.get(Prefs.locale)) settings.put(Prefs.locale, explicit)
        } else if (!settings.contains(Prefs.locale)) {
            LocaleManager.deviceLanguage()?.let { settings.put(Prefs.locale, it) }
        }
        LocaleManager.init(settings.get(Prefs.locale))
        CustomFontStore.load(settings)
        ApiUsage.load(settings)
        InternalKeys.loadFallback(settings)
        LbAdapter.install()
        com.sanobld.laststats.data.remote.TealAdapter.install()
        scope.launch { container.initStorage() }
        SystemStartup.start(container)
        com.sanobld.laststats.system.NotificationCenter.watchSync(scope)
        com.sanobld.laststats.domain.EcoModeController.start(scope, settings, state)
        // Paired devices: theme sync and the Devices page (only runs while the app is open)
        com.sanobld.laststats.system.devices.DeviceLink.install()
        // Devices kept alike through the person's own server
        com.sanobld.laststats.system.sync.CloudSync.install()
    }
}
