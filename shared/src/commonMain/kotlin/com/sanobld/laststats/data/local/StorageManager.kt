package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.fmtSize

/** How much room each kind of data takes. A limit of 0 means no limit. */
data class StorageStats(
    val imageBytes: Long,
    val scrobbleBytes: Long,
    val apiBytes: Long,
    val videoBytes: Long,
    val friendsBytes: Long,
    val maxBytes: Long,
    /** 0 is no limit, a negative value means the video cache is off. */
    val videoMaxBytes: Long,
    val apiMaxBytes: Long,
    val recapBytes: Long = 0L,
) {
    val totalBytes: Long get() = imageBytes + scrobbleBytes + apiBytes + videoBytes + friendsBytes + recapBytes

    /** 0.0 to 1.0 of the picture limit, 0 when there is no limit. */
    val usedFraction: Double
        get() = if (maxBytes <= 0L) 0.0 else (imageBytes.toDouble() / maxBytes).coerceIn(0.0, 1.0)
}

/**
 * Limits and clean-up of every cache. Pictures, videos and API data have a limit the person can change.
 * The scrobble history never has a limit.
 */
object StorageManager {
    const val NO_LIMIT = 0L
    const val DEFAULT_IMAGE_MAX = 500L * 1024 * 1024
    const val DEFAULT_VIDEO_MAX = 500L * 1024 * 1024

    private var settings: SettingsStore? = null
    private var friends: FriendsLibraryStore? = null

    val maxBytes: Long get() = settings?.get(Prefs.maxImageBytes) ?: DEFAULT_IMAGE_MAX
    val videoMaxBytes: Long get() = settings?.get(Prefs.maxVideoBytes) ?: DEFAULT_VIDEO_MAX
    val apiMaxBytes: Long get() = settings?.get(Prefs.maxApiBytes) ?: NO_LIMIT

    /** Reads the limits and hands them to the caches. Call once at start. */
    suspend fun init(settings: SettingsStore, friends: FriendsLibraryStore? = null) {
        this.settings = settings
        this.friends = friends
        OfflineImageCache.maxBytes = maxBytes
        VideoDiskCache.maxBytes = videoMaxBytes
        DataCache.maxBytes = apiMaxBytes
    }

    suspend fun setMaxBytes(bytes: Long) {
        settings?.put(Prefs.maxImageBytes, bytes)
        OfflineImageCache.maxBytes = bytes
        OfflineImageCache.enforce()
    }

    suspend fun setVideoMaxBytes(bytes: Long) {
        settings?.put(Prefs.maxVideoBytes, bytes)
        VideoDiskCache.maxBytes = bytes
        VideoDiskCache.enforce(bytes)
    }

    suspend fun setApiMaxBytes(bytes: Long) {
        settings?.put(Prefs.maxApiBytes, bytes)
        DataCache.maxBytes = bytes
        DataCache.enforce()
    }

    suspend fun getStats(): StorageStats = StorageStats(
        imageBytes = OfflineImageCache.totalBytes(),
        scrobbleBytes = ScrobblesStore.diskUsageBytes(),
        apiBytes = DataCache.estimateDiskBytes(),
        videoBytes = VideoDiskCache.totalBytes(),
        friendsBytes = friends?.diskBytes() ?: 0L,
        maxBytes = maxBytes,
        videoMaxBytes = videoMaxBytes,
        apiMaxBytes = apiMaxBytes,
        recapBytes = RecapAudioCache.totalBytes(),
    )

    /** Call after saving new pictures. Removes the least used ones when the limit is passed. */
    suspend fun enforceQuota() {
        OfflineImageCache.enforce()
    }

    suspend fun clearImages() = OfflineImageCache.clear()

    suspend fun clearApiData() = DataCache.clear()

    suspend fun clearVideos() {
        VideoDiskCache.clear()
    }

    suspend fun clearRecapAudio() = RecapAudioCache.clear()

    suspend fun clearFriends() {
        friends?.clearAll()
    }

    /** Empties the scrobble history. The next sync downloads it again. */
    suspend fun clearHistory() = ScrobblesStore.clear()

    /** Empties every cache except the history. */
    suspend fun clearAllCaches() {
        clearImages()
        clearApiData()
        clearVideos()
        clearFriends()
        clearRecapAudio()
        com.sanobld.laststats.data.remote.ArtistLogoService.clear()
    }

    fun formatBytes(bytes: Long): String = fmtSize(bytes)
}
