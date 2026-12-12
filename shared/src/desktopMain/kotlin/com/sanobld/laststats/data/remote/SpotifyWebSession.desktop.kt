package com.sanobld.laststats.data.remote

/** No hidden web view on this platform yet: Spotify animated covers are not available here. */
actual object SpotifyWebSession {
    actual val supported: Boolean = false

    actual suspend fun readSpDc(): String? = null

    actual suspend fun refresh(spDc: String): SpotifyTokens? = null

    actual suspend fun clear() {}
}
