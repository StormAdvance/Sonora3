package com.example.core.library.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Per-list playback position memory (Part 9).
 * Stores the last played song and position for each stable list context key
 * (e.g. "songs", "favorites", "album:<name>", "artist:<name>", "playlist:<id>").
 */
@Entity(tableName = "list_playback_memory")
data class ListPlaybackMemoryEntity(
    @PrimaryKey val contextKey: String,
    val songFingerprint: String,
    val positionMs: Long,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Saved A-B practice loops with playback speed (Part 12 #9).
 */
@Entity(
    tableName = "saved_ab_loops",
    indices = [Index(value = ["fingerprint"])]
)
data class SavedAbLoopEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val label: String,
    val startMs: Long,
    val endMs: Long,
    val speed: Float = 1.0f,
    val createdAtMs: Long = System.currentTimeMillis()
)

/**
 * Persisted custom drag order for any list (Part 6).
 * New items not yet present in this table are appended at the end.
 */
@Entity(
    tableName = "list_custom_order",
    primaryKeys = ["listKey", "itemKey"],
    indices = [Index(value = ["listKey"])]
)
data class ListCustomOrderEntity(
    val listKey: String,
    val itemKey: String,
    val position: Int
)

@Dao
interface V7FeaturesDao {
    // Per-list playback memory
    @Query("SELECT * FROM list_playback_memory WHERE contextKey = :contextKey LIMIT 1")
    suspend fun getListMemory(contextKey: String): ListPlaybackMemoryEntity?

    @Query("SELECT * FROM list_playback_memory WHERE contextKey = :contextKey LIMIT 1")
    fun observeListMemory(contextKey: String): Flow<ListPlaybackMemoryEntity?>

    @Query("SELECT * FROM list_playback_memory")
    fun observeAllListMemories(): Flow<List<ListPlaybackMemoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertListMemory(entry: ListPlaybackMemoryEntity)

    @Query("DELETE FROM list_playback_memory WHERE contextKey = :contextKey")
    suspend fun clearListMemory(contextKey: String)

    // Saved A-B loops
    @Query("SELECT * FROM saved_ab_loops WHERE fingerprint = :fingerprint ORDER BY createdAtMs DESC")
    fun observeAbLoops(fingerprint: String): Flow<List<SavedAbLoopEntity>>

    @Query("SELECT * FROM saved_ab_loops ORDER BY createdAtMs DESC")
    suspend fun getAllAbLoopsSnapshot(): List<SavedAbLoopEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAbLoop(loop: SavedAbLoopEntity): Long

    @Query("DELETE FROM saved_ab_loops WHERE id = :id")
    suspend fun deleteAbLoop(id: Long)

    // Custom list ordering
    @Query("SELECT * FROM list_custom_order WHERE listKey = :listKey ORDER BY position ASC")
    fun observeCustomOrder(listKey: String): Flow<List<ListCustomOrderEntity>>

    @Query("SELECT * FROM list_custom_order WHERE listKey = :listKey ORDER BY position ASC")
    suspend fun getCustomOrderSnapshot(listKey: String): List<ListCustomOrderEntity>

    @Query("SELECT * FROM list_custom_order ORDER BY listKey ASC, position ASC")
    fun observeAllCustomOrders(): Flow<List<ListCustomOrderEntity>>

    @Query("DELETE FROM list_custom_order WHERE listKey = :listKey")
    suspend fun clearCustomOrder(listKey: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomOrder(items: List<ListCustomOrderEntity>)
}

/**
 * Single explicit Room migration from schema version 6 to 7.
 * Preserves all existing user data and tables without wiping.
 */
object SonoraV7Migrations {
    val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `list_playback_memory` (" +
                    "`contextKey` TEXT NOT NULL, " +
                    "`songFingerprint` TEXT NOT NULL, " +
                    "`positionMs` INTEGER NOT NULL, " +
                    "`updatedAtMs` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`contextKey`))"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `saved_ab_loops` (" +
                    "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`fingerprint` TEXT NOT NULL, " +
                    "`label` TEXT NOT NULL, " +
                    "`startMs` INTEGER NOT NULL, " +
                    "`endMs` INTEGER NOT NULL, " +
                    "`speed` REAL NOT NULL, " +
                    "`createdAtMs` INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_saved_ab_loops_fingerprint` ON `saved_ab_loops` (`fingerprint`)"
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `list_custom_order` (" +
                    "`listKey` TEXT NOT NULL, " +
                    "`itemKey` TEXT NOT NULL, " +
                    "`position` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`listKey`, `itemKey`))"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_list_custom_order_listKey` ON `list_custom_order` (`listKey`)"
            )
            db.execSQL("ALTER TABLE `notes` ADD COLUMN `photoUri` TEXT")
        }
    }
}
