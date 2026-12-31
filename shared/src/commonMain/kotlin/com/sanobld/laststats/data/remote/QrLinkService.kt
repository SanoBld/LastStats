package com.sanobld.laststats.data.remote

import com.sanobld.laststats.core.DataSource

/** Profile links for the QR code and the QR scanner. */
object QrLinkService {
    private val appPattern = Regex("^laststats://profile/([^/?#]+)")
    private val lastfmPattern = Regex("^https?://(?:www\\.)?last\\.fm/user/([^/?#]+)")
    private val lbPattern = Regex("^https?://(?:www\\.|api\\.)?listenbrainz\\.org/user/([^/?#]+)")
    private val sonoPattern = Regex("^https?://(?:www\\.)?sonosphere\\.fm/user/([^/?#]+)")
    private val tealPattern = Regex("^https?://(?:www\\.)?bsky\\.app/profile/([^/?#]+)")

    fun appLink(username: String): String = "laststats://profile/${ApiHttp.encode(username)}"

    fun lastfmLink(username: String): String = "https://www.last.fm/user/${ApiHttp.encode(username)}"

    fun listenBrainzLink(username: String): String = "https://listenbrainz.org/user/${ApiHttp.encode(username)}/"

    fun webLink(username: String): String = DataSource.main.profileUrl(ApiHttp.encode(username))

    /** User name found in a scanned code, or null. */
    fun usernameFromScan(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty()) return null
        for (p in listOf(appPattern, lastfmPattern, lbPattern, sonoPattern, tealPattern)) {
            p.find(text)?.let { return decode(it.groupValues[1]) }
        }
        return null
    }

    private fun decode(s: String): String {
        val bytes = ArrayList<Byte>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '%' && i + 2 < s.length + 0 && s.length - i >= 3) {
                val v = s.substring(i + 1, i + 3).toIntOrNull(16)
                if (v != null) {
                    bytes.add(v.toByte())
                    i += 3
                    continue
                }
            }
            bytes.addAll(c.toString().encodeToByteArray().toList())
            i++
        }
        return bytes.toByteArray().decodeToString()
    }
}
