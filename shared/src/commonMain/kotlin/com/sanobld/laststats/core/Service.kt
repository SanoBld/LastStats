package com.sanobld.laststats.core

/**
 * The listening services the app can read, each with what it offers. Screens hide or grey out
 * what a service lacks instead of showing an empty page.
 */
enum class Service(
    /** Saved id: the source setting, the priority list and the backups. */
    val id: String,
    val label: String,
    /** Name of the logo in BrandPaths. */
    val icon: String,
    val friends: Boolean,
    /** Loved tracks, and the love button. */
    val loves: Boolean,
    /** Searching other people by name. */
    val userSearch: Boolean,
) {
    LFM("lfm", "Last.fm", "lastfm", friends = true, loves = true, userSearch = true),
    LB("lb", "ListenBrainz", "listenbrainz", friends = true, loves = true, userSearch = true),
    SONO("sono", "Sonosphere", "sonosphere", friends = true, loves = true, userSearch = true),

    /** teal.fm plays are public records of an AT Protocol account: no friends and no loved tracks there. */
    TEAL("teal", "teal.fm", "tealfm", friends = false, loves = false, userSearch = false);

    /** Web page of a person's profile. */
    fun profileUrl(name: String): String = when (this) {
        LFM -> "https://www.last.fm/user/$name"
        LB -> "https://listenbrainz.org/user/$name/"
        SONO -> "https://sonosphere.fm/user/$name"
        TEAL -> "https://bsky.app/profile/$name"
    }

    companion object {
        fun of(id: String): Service? = entries.firstOrNull { it.id == id }
    }
}
