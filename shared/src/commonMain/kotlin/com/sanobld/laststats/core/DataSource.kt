package com.sanobld.laststats.core

import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.SettingsStore

/**
 * Which service the listening data comes from, and which other accounts are connected.
 * The main one gives the profile, the friends and the first copy of each play; the others
 * can be joined to its history. Without Last.fm as the main one, no Last.fm account call is made.
 */
object DataSource {
    var main: Service = Service.LFM
        private set

    /** The main service is not Last.fm: its calls are answered by an adapter (see LbRouting). */
    val lb: Boolean get() = main != Service.LFM

    /** True: the histories of the connected services are joined. [main] stays the main one. */
    var merge: Boolean = false
        private set

    /**
     * A connected account. [token] is what signs its requests: the user token of ListenBrainz and
     * Sonosphere, empty for Last.fm (read with an API key) and teal.fm (public records).
     */
    data class Account(val service: Service, val user: String, val token: String)

    /** Reads the saved choice. Call once at startup. */
    fun load(settings: SettingsStore) {
        if (!settings.contains(Prefs.source)) {
            val loggedIn = settings.get(Prefs.username).isNotEmpty() && settings.get(Prefs.apiKey).isNotEmpty()
            if (loggedIn) {
                settings.put(Prefs.source, "lfm")
                settings.put(Prefs.cacheSource, "lfm")
            }
        }
        main = Service.of(settings.get(Prefs.source)) ?: Service.LFM
        merge = settings.get(Prefs.merge)
    }

    fun setMerge(settings: SettingsStore, on: Boolean) {
        merge = on
        settings.put(Prefs.merge, on)
    }

    /** The saved account of [service], null when it is not connected. */
    fun account(settings: SettingsStore, service: Service): Account? {
        val (user, token) = when (service) {
            Service.LFM -> settings.get(Prefs.mergeLfmUser).ifEmpty { if (lb) "" else settings.get(Prefs.username) } to ""
            Service.LB -> settings.get(Prefs.lbUsername) to settings.get(Prefs.lbToken)
            Service.SONO -> settings.get(Prefs.sonoUsername) to settings.get(Prefs.sonoToken)
            Service.TEAL -> settings.get(Prefs.tealHandle) to settings.get(Prefs.tealDid)
        }
        val u = user.trim()
        val t = token.trim()
        if (u.isEmpty() || (service != Service.LFM && t.isEmpty())) return null
        return Account(service, u, t)
    }

    /** The connected services other than the main one. */
    fun others(settings: SettingsStore): List<Account> =
        Service.entries.filter { it != main }.mapNotNull { account(settings, it) }

    /** At least one other account is connected. */
    fun canMerge(settings: SettingsStore): Boolean = others(settings).isNotEmpty()

    /** The merge is switched on and there is something to join. */
    fun mergeActive(settings: SettingsStore): Boolean = merge && canMerge(settings)

    /** True when the main service or, with the merge, a joined one has friends. */
    fun friendsAvailable(settings: SettingsStore): Boolean =
        main.friends || others(settings).any { it.service.friends }

    /** Forgets the saved account of a service that is not the main one. */
    fun disconnect(settings: SettingsStore, service: Service) {
        when (service) {
            Service.LFM -> {
                settings.remove(Prefs.mergeLfmUser)
                settings.remove(Prefs.mergeLfmKey)
            }
            Service.LB -> {
                settings.remove(Prefs.lbUsername)
                settings.remove(Prefs.lbToken)
            }
            Service.SONO -> {
                settings.remove(Prefs.sonoUsername)
                settings.remove(Prefs.sonoToken)
            }
            Service.TEAL -> {
                settings.remove(Prefs.tealHandle)
                settings.remove(Prefs.tealDid)
                settings.remove(Prefs.tealPds)
            }
        }
    }

    fun set(settings: SettingsStore, service: Service) {
        main = service
        settings.put(Prefs.source, service.id)
    }
}
