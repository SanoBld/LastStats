package com.sanobld.laststats.core

import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.SettingsStore

/**
 * Which service the listening data comes from.
 * Last.fm: normal mode. ListenBrainz: no Last.fm request is made at all.
 */
object DataSource {
    var lb: Boolean = false
        private set

    /** True: the history of both services is joined. [lb] stays the main service. */
    var merge: Boolean = false
        private set

    /** Names of the two accounts. Empty text when one is unknown. */
    data class Accounts(val lfmUser: String, val lbUser: String, val lbToken: String)

    /** Reads the saved choice. Call once at startup. */
    fun load(settings: SettingsStore) {
        if (!settings.contains(Prefs.source)) {
            val loggedIn = settings.get(Prefs.username).isNotEmpty() && settings.get(Prefs.apiKey).isNotEmpty()
            if (loggedIn) {
                settings.put(Prefs.source, "lfm")
                settings.put(Prefs.cacheSource, "lfm")
            }
        }
        lb = settings.get(Prefs.source) == "lb"
        merge = settings.get(Prefs.merge)
    }

    fun setMerge(settings: SettingsStore, on: Boolean) {
        merge = on
        settings.put(Prefs.merge, on)
    }

    fun accounts(settings: SettingsStore): Accounts {
        val lfm = settings.get(Prefs.mergeLfmUser).ifEmpty { if (lb) "" else settings.get(Prefs.username) }.trim()
        return Accounts(lfm, settings.get(Prefs.lbUsername).trim(), settings.get(Prefs.lbToken).trim())
    }

    /** Both accounts are known: Last.fm name, ListenBrainz name and token. */
    fun canMerge(settings: SettingsStore): Boolean {
        val a = accounts(settings)
        return a.lfmUser.isNotEmpty() && a.lbUser.isNotEmpty() && a.lbToken.isNotEmpty()
    }

    /** The merge is switched on and both accounts exist. */
    fun mergeActive(settings: SettingsStore): Boolean = merge && canMerge(settings)

    fun set(settings: SettingsStore, listenbrainz: Boolean) {
        lb = listenbrainz
        settings.put(Prefs.source, if (listenbrainz) "lb" else "lfm")
    }
}
