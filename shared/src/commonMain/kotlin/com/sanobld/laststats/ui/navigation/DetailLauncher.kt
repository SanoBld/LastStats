package com.sanobld.laststats.ui.navigation

/** Opens the detail screen of an item. [type] is "artists", "albums" or "tracks". The detail screen sets [opener]. */
object DetailLauncher {
    var opener: ((type: String, name: String, artist: String) -> Unit)? = null

    fun open(type: String, name: String, artist: String) {
        opener?.invoke(type, name, artist)
    }
}

/** Opens the profile sheet of a Last.fm user. The profile sheet sets [opener]. */
object ProfileLauncher {
    var opener: ((username: String) -> Unit)? = null

    fun open(username: String) {
        opener?.invoke(username)
    }
}

/** Opens the folders screen. The folders screen sets [opener]. */
object FoldersLauncher {
    var opener: (() -> Unit)? = null

    fun open() {
        opener?.invoke()
    }
}

/** Opens the "add to folder" sheet for a track. The folders screens set [opener]. */
object FolderAssignLauncher {
    var opener: ((name: String, artist: String, image: String) -> Unit)? = null

    fun open(name: String, artist: String, image: String) {
        opener?.invoke(name, artist, image)
    }
}

/** Opens the taste compatibility screen against a user. The compare screen sets [opener]. */
object TasteCompareLauncher {
    var opener: ((username: String) -> Unit)? = null

    fun open(username: String) {
        opener?.invoke(username)
    }
}

/** Opens the achievements page. [username] is empty for the own account. The achievements page sets [opener]. */
object AchievementsLauncher {
    var opener: ((username: String) -> Unit)? = null

    fun open(username: String = "") {
        opener?.invoke(username)
    }
}
