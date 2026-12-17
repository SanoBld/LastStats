package com.sanobld.laststats.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ScrobblesDao {
    // ── Reads ────────────────────────────────────────────────────────────────

    @Query("SELECT * FROM scrobbles WHERE year = :year ORDER BY ts ASC")
    abstract suspend fun forYear(year: Int): List<ScrobbleEntity>

    @Query("SELECT * FROM scrobbles ORDER BY ts ASC")
    abstract suspend fun all(): List<ScrobbleEntity>

    @Query("SELECT * FROM scrobbles WHERE ts >= :from AND ts < :to ORDER BY ts ASC")
    abstract suspend fun between(from: Long, to: Long): List<ScrobbleEntity>

    @Query("SELECT * FROM scrobbles ORDER BY ts DESC LIMIT :limit OFFSET :offset")
    abstract suspend fun page(limit: Int, offset: Int): List<ScrobbleEntity>

    @Query(
        "SELECT * FROM scrobbles WHERE artist LIKE '%' || :q || '%' OR track LIKE '%' || :q || '%' " +
            "OR album LIKE '%' || :q || '%' ORDER BY ts DESC LIMIT :limit",
    )
    abstract suspend fun search(q: String, limit: Int): List<ScrobbleEntity>

    /** One row per year: size, newest time and plays missing names, without reading the rows themselves. */
    @Query(
        "SELECT year, COUNT(*) AS plays, MAX(ts) AS lastTs, " +
            "SUM(CASE WHEN track = '' OR artist = '' OR artist LIKE '{%' THEN 1 ELSE 0 END) AS missing " +
            "FROM scrobbles GROUP BY year ORDER BY year ASC",
    )
    abstract suspend fun yearSummaries(): List<YearSummary>

    @Query("SELECT DISTINCT year FROM scrobbles ORDER BY year ASC")
    abstract suspend fun yearsWithData(): List<Int>

    @Query("SELECT COUNT(*) FROM scrobbles")
    abstract suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM scrobbles")
    abstract fun countFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM scrobbles WHERE year = :year")
    abstract suspend fun countForYear(year: Int): Int

    @Query("SELECT COUNT(*) FROM scrobbles WHERE ts >= :from AND ts < :to")
    abstract suspend fun countBetween(from: Long, to: Long): Int

    @Query("SELECT MAX(ts) FROM scrobbles")
    abstract suspend fun latestTs(): Long?

    @Query("SELECT MIN(ts) FROM scrobbles")
    abstract suspend fun earliestTs(): Long?

    @Query(
        "SELECT artist AS name, COUNT(*) AS plays FROM scrobbles WHERE artist != '' " +
            "AND ts >= :from AND ts < :to GROUP BY artist ORDER BY plays DESC, artist ASC LIMIT :limit",
    )
    abstract suspend fun topArtists(from: Long, to: Long, limit: Int): List<NameCount>

    @Query(
        "SELECT track AS name, artist AS artist, COUNT(*) AS plays FROM scrobbles WHERE track != '' " +
            "AND ts >= :from AND ts < :to GROUP BY track, artist ORDER BY plays DESC, track ASC LIMIT :limit",
    )
    abstract suspend fun topTracks(from: Long, to: Long, limit: Int): List<ItemCount>

    @Query(
        "SELECT album AS name, artist AS artist, COUNT(*) AS plays FROM scrobbles WHERE album != '' " +
            "AND ts >= :from AND ts < :to GROUP BY album, artist ORDER BY plays DESC, album ASC LIMIT :limit",
    )
    abstract suspend fun topAlbums(from: Long, to: Long, limit: Int): List<ItemCount>

    @Query(
        "SELECT (ts / 86400) AS day, COUNT(*) AS plays FROM scrobbles " +
            "WHERE ts >= :from AND ts < :to GROUP BY (ts / 86400) ORDER BY day ASC",
    )
    abstract suspend fun perDay(from: Long, to: Long): List<DayCount>

    // ── Writes ───────────────────────────────────────────────────────────────

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAll(rows: List<ScrobbleEntity>)

    @Query("DELETE FROM scrobbles WHERE year = :year")
    abstract suspend fun deleteYear(year: Int)

    @Query("DELETE FROM scrobbles")
    abstract suspend fun deleteAll()

    // ── Year status ──────────────────────────────────────────────────────────

    @Query("SELECT * FROM year_status ORDER BY year ASC")
    abstract suspend fun statuses(): List<YearStatusEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertStatus(status: YearStatusEntity)

    @Query("DELETE FROM year_status")
    abstract suspend fun deleteAllStatuses()

    // ── Sync meta ────────────────────────────────────────────────────────────

    @Query("SELECT number FROM sync_meta WHERE name = :name")
    abstract suspend fun meta(name: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun upsertMeta(meta: SyncMetaEntity)

    @Query("DELETE FROM sync_meta")
    abstract suspend fun deleteAllMeta()

    // ── Transactions ─────────────────────────────────────────────────────────

    /** Replaces one whole year and its status in one step. */
    @Transaction
    open suspend fun replaceYear(year: Int, rows: List<ScrobbleEntity>, complete: Boolean, writtenAt: Long) {
        deleteYear(year)
        if (rows.isNotEmpty()) insertAll(rows)
        upsertStatus(YearStatusEntity(year = year, complete = complete, writtenAt = writtenAt))
    }

    /** Removes everything: history, statuses and meta. */
    @Transaction
    open suspend fun wipe() {
        deleteAll()
        deleteAllStatuses()
        deleteAllMeta()
    }
}
