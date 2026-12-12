package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.AppJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** One saved account. For ListenBrainz [apiKey] holds the user token. */
@Serializable
data class AccountEntry(
    val username: String = "",
    val apiKey: String = "",
) {
    val isValid: Boolean
        get() = username.isNotEmpty() && apiKey.isNotEmpty()
}

/** Up to [MAX_ACCOUNTS] saved accounts, one of them active. The active one is copied to the main settings. */
class AccountManager(private val settings: SettingsStore) {
    companion object {
        const val MAX_ACCOUNTS = 3
    }

    private val serializer = ListSerializer(AccountEntry.serializer())

    fun getAll(): List<AccountEntry> {
        val raw = settings.get(Prefs.accounts)
        if (raw.isEmpty()) return migrate()
        return try {
            AppJson.decodeFromString(serializer, raw).filter { it.isValid }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun activeIndex(): Int = settings.get(Prefs.activeAccount)

    fun getActive(): AccountEntry? {
        val all = getAll()
        if (all.isEmpty()) return null
        return all[activeIndex().coerceIn(0, all.size - 1)]
    }

    /** Adds an account. False when invalid, full or already there. */
    fun add(entry: AccountEntry): Boolean {
        if (!entry.isValid) return false
        val all = getAll().toMutableList()
        if (all.size >= MAX_ACCOUNTS) return false
        if (all.any { it.username.equals(entry.username, ignoreCase = true) }) return false
        all.add(entry)
        save(all)
        return true
    }

    /** Replaces every account by this one (used by ListenBrainz, which has a single account). */
    fun setSingle(entry: AccountEntry) {
        if (!entry.isValid) return
        save(listOf(entry))
        settings.put(Prefs.activeAccount, 0)
    }

    /** Removes an account. The last one cannot be removed. */
    fun remove(index: Int) {
        val all = getAll().toMutableList()
        if (index < 0 || index >= all.size || all.size <= 1) return
        val wasActive = activeIndex() == index
        all.removeAt(index)
        save(all)
        val newActive = (if (wasActive) 0 else activeIndex()).coerceIn(0, all.size - 1)
        settings.put(Prefs.activeAccount, newActive)
        syncPrefs(all[newActive])
    }

    fun updateKey(index: Int, newKey: String): Boolean {
        val key = newKey.trim()
        val all = getAll().toMutableList()
        if (key.isEmpty() || index < 0 || index >= all.size) return false
        all[index] = AccountEntry(all[index].username, key)
        save(all)
        if (activeIndex() == index) syncPrefs(all[index])
        return true
    }

    fun switchTo(index: Int) {
        val all = getAll()
        if (index < 0 || index >= all.size) return
        settings.put(Prefs.activeAccount, index)
        syncPrefs(all[index])
    }

    /** First start after an update: builds the list from the single saved login. */
    private fun migrate(): List<AccountEntry> {
        val u = settings.get(Prefs.username)
        val k = settings.get(Prefs.apiKey)
        if (u.isEmpty() || k.isEmpty()) return emptyList()
        val entry = AccountEntry(u, k)
        save(listOf(entry))
        settings.put(Prefs.activeAccount, 0)
        return listOf(entry)
    }

    private fun save(all: List<AccountEntry>) {
        settings.put(Prefs.accounts, AppJson.encodeToString(serializer, all))
    }

    private fun syncPrefs(acc: AccountEntry) {
        settings.put(Prefs.username, acc.username)
        settings.put(Prefs.apiKey, acc.apiKey)
    }
}
