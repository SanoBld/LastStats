package com.sanobld.laststats.data.local

import androidx.room.Room
import androidx.room.RoomDatabase
import com.sanobld.laststats.AndroidPlatform
import com.sanobld.laststats.core.appDataDirectory
import java.io.File

actual fun scrobblesDatabaseBuilder(): RoomDatabase.Builder<ScrobblesDatabase> =
    Room.databaseBuilder<ScrobblesDatabase>(
        context = AndroidPlatform.app,
        name = File(appDataDirectory(), SCROBBLES_DB_FILE).absolutePath,
    )
