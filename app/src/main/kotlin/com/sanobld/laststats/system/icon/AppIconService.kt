package com.sanobld.laststats.system.icon

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import com.sanobld.laststats.MainActivity
import com.sanobld.laststats.R
import com.sanobld.laststats.system.AppIconHost

/**
 * Chooses the launcher icon with activity aliases. Changing an alias can close the app on some launchers,
 * so the change waits in [pending] and is applied when the app goes to the background.
 */
class AndroidAppIcon(private val context: Context) : AppIconHost {
    private companion object {
        /** Every icon, the Nothing ones (with their red dot) included. */
        val ALL = listOf("default", "white", "nothing_black", "nothing_white", "blue", "red", "google", "google_blue", "google_green", "google_yellow", "google_violet", "google_magenta", "google_rose", "google_orange", "google_lime", "google_turquoise", "google_cyan", "google_gray", "old_default", "old_white", "old_nothing_black", "old_nothing_white", "old_blue", "old_red")
    }

    override val supported: Boolean = true

    @Volatile
    private var pending: String? = null

    private fun alias(key: String): String = when (key) {
        "white" -> "IconWhite"
        "nothing_black" -> "IconNothingBlack"
        "nothing_white" -> "IconNothingWhite"
        "blue" -> "IconBlue"
        "red" -> "IconRed"
        "google" -> "IconGoogle"
        "google_blue" -> "IconGoogleBlue"
        "google_green" -> "IconGoogleGreen"
        "google_yellow" -> "IconGoogleYellow"
        "google_violet" -> "IconGoogleViolet"
        "google_magenta" -> "IconGoogleMagenta"
        "google_rose" -> "IconGoogleRose"
        "google_orange" -> "IconGoogleOrange"
        "google_lime" -> "IconGoogleLime"
        "google_turquoise" -> "IconGoogleTurquoise"
        "google_cyan" -> "IconGoogleCyan"
        "google_gray" -> "IconGoogleGray"
        "old_default" -> "IconOldDefault"
        "old_white" -> "IconOldWhite"
        "old_nothing_black" -> "IconOldNothingBlack"
        "old_nothing_white" -> "IconOldNothingWhite"
        "old_blue" -> "IconOldBlue"
        "old_red" -> "IconOldRed"
        else -> "IconDefault"
    }

    private fun component(key: String) = ComponentName(context.packageName, "com.sanobld.laststats.${alias(key)}")

    override fun current(): String {
        pending?.let { return it }
        val pm = context.packageManager
        for (k in listOf("white", "nothing_black", "nothing_white", "blue", "red", "google", "google_blue", "google_green", "google_yellow", "google_violet", "google_magenta", "google_rose", "google_orange", "google_lime", "google_turquoise", "google_cyan", "google_gray", "old_default", "old_white", "old_nothing_black", "old_nothing_white", "old_blue", "old_red")) {
            if (pm.getComponentEnabledSetting(component(k)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return k
        }
        return "default"
    }

    override fun set(key: String): Boolean {
        pending = if (key in ALL) key else "default"
        applySplashTheme(context, pending ?: "default")
        return true
    }

    /** Called when the activity stops: switches the alias if the person chose another icon. */
    fun applyPending() {
        val key = pending ?: return
        pending = null
        try {
            val pm = context.packageManager
            for (k in ALL) {
                val state = if (k == key) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                pm.setComponentEnabledSetting(component(k), state, PackageManager.DONT_KILL_APP)
            }
        } catch (_: Throwable) {
        }
    }

    override fun pin(key: String): Boolean = try {
        val manager = context.getSystemService(ShortcutManager::class.java)
        if (manager == null || !manager.isRequestPinShortcutSupported) {
            false
        } else {
            val res = when (key) {
                "white" -> R.mipmap.ic_launcher_white
                "nothing_black" -> R.mipmap.ic_launcher_nothing_black
                "nothing_white" -> R.mipmap.ic_launcher_nothing_white
                "blue" -> R.mipmap.ic_launcher_blue
                "red" -> R.mipmap.ic_launcher_red
                "google" -> R.mipmap.ic_launcher_google
                "google_blue" -> R.mipmap.ic_launcher_google_blue
                "google_green" -> R.mipmap.ic_launcher_google_green
                "google_yellow" -> R.mipmap.ic_launcher_google_yellow
                "google_violet" -> R.mipmap.ic_launcher_google_violet
                "google_magenta" -> R.mipmap.ic_launcher_google_magenta
                "google_rose" -> R.mipmap.ic_launcher_google_rose
                "google_orange" -> R.mipmap.ic_launcher_google_orange
                "google_lime" -> R.mipmap.ic_launcher_google_lime
                "google_turquoise" -> R.mipmap.ic_launcher_google_turquoise
                "google_cyan" -> R.mipmap.ic_launcher_google_cyan
                "google_gray" -> R.mipmap.ic_launcher_google_gray
                "old_default" -> R.mipmap.ic_launcher_old_default
                "old_white" -> R.mipmap.ic_launcher_old_white
                "old_nothing_black" -> R.mipmap.ic_launcher_old_nothing_black
                "old_nothing_white" -> R.mipmap.ic_launcher_old_nothing_white
                "old_blue" -> R.mipmap.ic_launcher_old_blue
                "old_red" -> R.mipmap.ic_launcher_old_red
                else -> R.mipmap.ic_launcher
            }
            val info = ShortcutInfo.Builder(context, "laststats_$key")
                .setShortLabel("LastStats")
                .setIcon(Icon.createWithResource(context, res))
                .setIntent(Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN))
                .build()
            manager.requestPinShortcut(info, null)
        }
    } catch (_: Throwable) {
        false
    }
}

/** Splash screen theme of a launcher icon: same logo, on black or white with the system theme. */
fun splashThemeFor(key: String): Int = when (key) {
    "white" -> R.style.Theme_LaunchTheme_White
    "nothing_black" -> R.style.Theme_LaunchTheme_NothingBlack
    "nothing_white" -> R.style.Theme_LaunchTheme_NothingWhite
    "blue" -> R.style.Theme_LaunchTheme_Blue
    "red" -> R.style.Theme_LaunchTheme_Red
    "google" -> R.style.Theme_LaunchTheme_Google
    "google_blue" -> R.style.Theme_LaunchTheme_GoogleBlue
    "google_green" -> R.style.Theme_LaunchTheme_GoogleGreen
    "google_yellow" -> R.style.Theme_LaunchTheme_GoogleYellow
    "google_violet" -> R.style.Theme_LaunchTheme_GoogleViolet
    "google_magenta" -> R.style.Theme_LaunchTheme_GoogleMagenta
    "google_rose" -> R.style.Theme_LaunchTheme_GoogleRose
    "google_orange" -> R.style.Theme_LaunchTheme_GoogleOrange
    "google_lime" -> R.style.Theme_LaunchTheme_GoogleLime
    "google_turquoise" -> R.style.Theme_LaunchTheme_GoogleTurquoise
    "google_cyan" -> R.style.Theme_LaunchTheme_GoogleCyan
    "google_gray" -> R.style.Theme_LaunchTheme_GoogleGray
    "old_default" -> R.style.Theme_LaunchTheme_OldDefault
    "old_white" -> R.style.Theme_LaunchTheme_OldWhite
    "old_nothing_black" -> R.style.Theme_LaunchTheme_OldNothingBlack
    "old_nothing_white" -> R.style.Theme_LaunchTheme_OldNothingWhite
    "old_blue" -> R.style.Theme_LaunchTheme_OldBlue
    "old_red" -> R.style.Theme_LaunchTheme_OldRed
    else -> R.style.Theme_LaunchTheme
}

/** The launcher icon enabled now (read from the activity aliases). */
fun enabledIconKey(context: Context): String {
    val pm = context.packageManager
    val keys = mapOf(
        "white" to "IconWhite", "nothing_black" to "IconNothingBlack", "nothing_white" to "IconNothingWhite",
        "blue" to "IconBlue", "red" to "IconRed", "google" to "IconGoogle", "google_blue" to "IconGoogleBlue",
        "google_green" to "IconGoogleGreen", "google_yellow" to "IconGoogleYellow",
        "google_violet" to "IconGoogleViolet", "google_magenta" to "IconGoogleMagenta", "google_rose" to "IconGoogleRose", "google_orange" to "IconGoogleOrange", "google_lime" to "IconGoogleLime", "google_turquoise" to "IconGoogleTurquoise", "google_cyan" to "IconGoogleCyan", "google_gray" to "IconGoogleGray",
        "old_default" to "IconOldDefault", "old_white" to "IconOldWhite", "old_nothing_black" to "IconOldNothingBlack", "old_nothing_white" to "IconOldNothingWhite", "old_blue" to "IconOldBlue", "old_red" to "IconOldRed",
    )
    for ((k, alias) in keys) {
        try {
            val c = ComponentName(context.packageName, "com.sanobld.laststats.$alias")
            if (pm.getComponentEnabledSetting(c) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) return k
        } catch (_: Throwable) {
        }
    }
    return "default"
}

/**
 * Android 13+ draws the splash before the app runs: the theme chosen here is kept by the
 * system for the next launches. Older versions take the theme set in the activity.
 */
fun applySplashTheme(context: Context, key: String) {
    val activity = com.sanobld.laststats.system.ActivityBridge.activity ?: return
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        try {
            activity.splashScreen.setSplashScreenTheme(splashThemeFor(key))
        } catch (_: Throwable) {
        }
    }
}
