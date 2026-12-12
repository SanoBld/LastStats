package com.sanobld.laststats.data.local

import com.sanobld.laststats.core.IoDispatcher
import androidx.room.ConstructedBy
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

/** The full scrobble history, one file on every platform. */
@Database(
    entities = [ScrobbleEntity::class, YearStatusEntity::class, SyncMetaEntity::class],
    version = 1,
    exportSchema = false,
)
@ConstructedBy(ScrobblesDatabaseConstructor::class)
abstract class ScrobblesDatabase : RoomDatabase() {
    abstract fun dao(): ScrobblesDao
}

// Room generates the actual objects.
@Suppress("NO_ACTUAL_FOR_EXPECT", "KotlinNoActualForExpect")
expect object ScrobblesDatabaseConstructor : RoomDatabaseConstructor<ScrobblesDatabase> {
    override fun initialize(): ScrobblesDatabase
}

/** File name of the history database, inside the app data folder. */
const val SCROBBLES_DB_FILE = "laststats_scrobbles.db"

/** Platform part: the builder that knows where the file lives. */
expect fun scrobblesDatabaseBuilder(): RoomDatabase.Builder<ScrobblesDatabase>

fun openScrobblesDatabase(): ScrobblesDatabase =
    scrobblesDatabaseBuilder()
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(IoDispatcher)
        .build()
