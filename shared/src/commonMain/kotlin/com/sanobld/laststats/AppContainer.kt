package com.sanobld.laststats

import kotlinx.coroutines.launch
import com.sanobld.laststats.data.local.RecapAudioCache
import com.sanobld.laststats.core.AppState
import com.sanobld.laststats.core.DataSource
import com.sanobld.laststats.data.local.AccountManager
import com.sanobld.laststats.data.local.CacheOwner
import com.sanobld.laststats.data.local.DataCache
import com.sanobld.laststats.data.local.FavoritesFoldersStore
import com.sanobld.laststats.data.local.FriendsLibraryStore
import com.sanobld.laststats.data.local.OfflineImageCache
import com.sanobld.laststats.data.local.Prefs
import com.sanobld.laststats.data.local.ScrobblesStore
import com.sanobld.laststats.data.local.SettingsStore
import com.sanobld.laststats.data.local.StorageManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Holds the long-lived objects of the app. Created once by [AppBootstrap]. */
class AppContainer(
    val appScope: CoroutineScope,
    val settings: SettingsStore,
    val state: AppState,
) {
    /** Saved accounts (Last.fm or ListenBrainz). */
    val accounts = AccountManager(settings)

    /** Folders of saved tracks. */
    val folders = FavoritesFoldersStore(settings)

    /** Friends' libraries used by the taste comparison. */
    val friendsLibrary = FriendsLibraryStore(settings)

    private val _storageReady = MutableStateFlow(false)

    private val _onboardingPending = MutableStateFlow(false)

    /** True right after a sign-in, until the welcome tour is finished or skipped. */
    val onboardingPending: StateFlow<Boolean> = _onboardingPending

    fun setOnboardingPending(value: Boolean) {
        _onboardingPending.value = value
    }

    /** True once the history, the caches and the limits are loaded. */
    val storageReady: StateFlow<Boolean> = _storageReady

    /** Name that owns the user-bound caches: the active username, with a prefix for the other services. */
    fun cacheOwnerName(): String =
        if (DataSource.lb) DataSource.account(settings, DataSource.main)?.let { "${DataSource.main.id}:${it.user}" } ?: ""
        else settings.get(Prefs.username)

    /** Opens the local storage. [AppBootstrap] runs it in the background so the first frame is not delayed. */
    suspend fun initStorage() {
        CacheOwner.ensure(settings, cacheOwnerName())
        StorageManager.init(settings, friendsLibrary)
        ScrobblesStore.init()
        DataCache.init()
        OfflineImageCache.init()
        friendsLibrary.init()
        _storageReady.value = true
        // Recap extracts older than 30 days leave, after the screen is up
        appScope.launch { RecapAudioCache.prune() }
    }

    /** Call after the account or the data source changed, before cached data is read again. */
    suspend fun onAccountChanged() {
        CacheOwner.ensure(settings, cacheOwnerName())
    }

    companion object {
        private var current: AppContainer? = null

        val instance: AppContainer
            get() = current ?: error("AppContainer is not installed yet")

        val instanceOrNull: AppContainer?
            get() = current

        fun install(container: AppContainer) {
            current = container
        }
    }
}
