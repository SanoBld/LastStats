package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.BuildKeys
import com.sanobld.laststats.data.local.BoolPref
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.local.StringPref
import kotlin.random.Random

/**
 * Built-in Last.fm API keys. They are NOT in the code: they come from GitHub secrets at build time
 * (LS_KEYS = key1,key2,... and LS_SECRETS = secret1,secret2,... in the same order).
 * Without LS_KEYS the pool is empty and the built-in keys stay unused.
 */
object InternalKeys {

    private val pickedKey = StringPref("ls_internal_key")
    private val fallbackEnabled = BoolPref("ls_internal_fallback")

    /**
     * Keys given at build time (LS_KEYS = key1,key2,...). Read exactly like the Flutter app,
     * so the same GitHub secret works without any change: split on commas, trim, drop empty parts.
     */
    val pool: List<String> by lazy {
        BuildKeys.LS_KEYS.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    }

    /** Shared secrets (LS_SECRETS), same order as LS_KEYS. Needed for favorites. Same parsing as Flutter. */
    private val secrets: List<String> by lazy {
        BuildKeys.LS_SECRETS.split(',').map { it.trim() }
    }

    /** Built-in keys are on only when the build got some. */
    val enabled: Boolean get() = pool.isNotEmpty()

    /** Shared secret of a built-in key, or "" when unknown. */
    fun secretFor(key: String): String {
        val i = pool.indexOf(key)
        return if (i >= 0) secrets.getOrElse(i) { "" } else ""
    }

    fun isInternal(key: String): Boolean = key.isNotEmpty() && pool.contains(key)

    /** Key to use when the person has none. Stays the same once picked. */
    fun pick(settings: SettingsStore): String {
        if (pool.isEmpty()) return ""
        val saved = settings.get(pickedKey)
        if (saved.isNotEmpty() && pool.contains(saved)) return saved
        val chosen = pool[Random.nextInt(pool.size)]
        settings.put(pickedKey, chosen)
        return chosen
    }

    /** Another key than [current], for when one is rejected. Null when there is no other. */
    fun otherThan(current: String): String? = pool.filter { it != current }.let { if (it.isEmpty()) null else it[Random.nextInt(it.size)] }

    fun fallbackOn(settings: SettingsStore): Boolean = enabled && settings.get(fallbackEnabled)

    fun setFallback(settings: SettingsStore, on: Boolean) {
        settings.put(fallbackEnabled, on)
        LastFmService.fallbackKey = if (on) pick(settings) else ""
    }

    /** Restores the fallback key at startup. */
    fun loadFallback(settings: SettingsStore) {
        LastFmService.fallbackKey = if (enabled && settings.get(fallbackEnabled)) pick(settings) else ""
    }
}
