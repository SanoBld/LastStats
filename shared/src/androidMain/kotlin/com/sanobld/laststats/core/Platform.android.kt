package com.sanobld.laststats.core

import android.os.Build
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.core.os.LocaleListCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import com.sanobld.laststats.AndroidPlatform
import com.sanobld.laststats.data.local.FlutterPrefsMigration
import okio.Path.Companion.toPath
import java.io.File
import java.util.Locale

actual object PlatformCaps {
    actual val name: String = "android"
    actual val dynamicColor: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    actual val blur: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    actual val lowEnd: Boolean by lazy {
        runCatching {
            val am = AndroidPlatform.app.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            val mem = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
            // Low-RAM flag, under 3 GB of memory, a small app heap or an old Android
            am.isLowRamDevice || mem.totalMem < 3L * 1024 * 1024 * 1024 || am.memoryClass <= 128 ||
                Build.VERSION.SDK_INT < Build.VERSION_CODES.O || Runtime.getRuntime().availableProcessors() <= 4
        }.getOrDefault(false)
    }
}

actual fun createSettingsDataStore(): DataStore<Preferences> {
    val app = AndroidPlatform.app
    return PreferenceDataStoreFactory.createWithPath(
        migrations = listOf(FlutterPrefsMigration(app)),
        produceFile = {
            val dir = File(app.filesDir, "datastore").apply { mkdirs() }
            File(dir, "laststats_settings.preferences_pb").absolutePath.toPath()
        },
    )
}

actual fun platformApplyLocale(code: String) {
    val wanted = LocaleListCompat.forLanguageTags(code)
    if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != wanted.toLanguageTags()) {
        AppCompatDelegate.setApplicationLocales(wanted)
    }
}

actual fun platformSystemLocaleChoice(): String? {
    val tags = AppCompatDelegate.getApplicationLocales()
    if (tags.isEmpty) return null
    return tags[0]?.language
}

actual fun platformDeviceLanguage(): String? = Locale.getDefault().language

actual fun platformCountryName(iso2: String, language: String): String? =
    Locale("", iso2).getDisplayCountry(Locale(language)).takeIf { it.isNotBlank() && !it.equals(iso2, ignoreCase = true) }

@OptIn(ExperimentalTextApi::class)
actual fun fontFromBytes(identity: String, data: ByteArray, weight: FontWeight, style: FontStyle): Font {
    val dir = File(AndroidPlatform.app.cacheDir, "fonts").apply { mkdirs() }
    val file = File(dir, identity.replace(Regex("[^A-Za-z0-9._-]"), "_"))
    if (!file.exists() || file.length() != data.size.toLong()) file.writeBytes(data)
    return Font(file, weight, style)
}

actual fun appDataDirectory(): String = AndroidPlatform.app.filesDir.absolutePath

actual fun platformKey(): String = when (Build.SUPPORTED_ABIS.firstOrNull()) {
    "arm64-v8a" -> "android_arm64"
    "armeabi-v7a" -> "android_arm"
    "x86_64" -> "android_x64"
    else -> "android_other"
}

actual fun platformInstallCrashHandler(onCrash: (Throwable) -> Unit) {
    val previous = Thread.getDefaultUncaughtExceptionHandler()
    Thread.setDefaultUncaughtExceptionHandler { thread, error ->
        try {
            onCrash(error)
        } catch (_: Throwable) {
        }
        previous?.uncaughtException(thread, error)
    }
}
