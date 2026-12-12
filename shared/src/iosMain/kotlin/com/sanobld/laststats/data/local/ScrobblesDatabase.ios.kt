package com.sanobld.laststats.data.local

import androidx.room.Room
import androidx.room.RoomDatabase
import com.sanobld.laststats.core.appDataDirectory

actual fun scrobblesDatabaseBuilder(): RoomDatabase.Builder<ScrobblesDatabase> =
    Room.databaseBuilder<ScrobblesDatabase>(
        name = appDataDirectory() + "/" + SCROBBLES_DB_FILE,
    )
