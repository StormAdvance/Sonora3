package com.example.core.library.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

enum class CanvasItemType(val id: String, val label: String) {
    SONG("song", "Song"),
    ALBUM("album", "Album"),
    ARTIST("artist", "Artist"),
    PLAYLIST("playlist", "Playlist"),
    SMART_PLAYLIST("smart_playlist", "Smart Playlist"),
    GENRE("genre", "Genre"),
    FOLDER("folder", "Folder"),
    MOOD("mood", "Mood"),
    TAG("tag", "Tag"),
    NOTE("note", "Note"),
    GROUP("group", "Group");

    val isCollection: Boolean
        get() = this == ALBUM || this == ARTIST || this == PLAYLIST ||
            this == SMART_PLAYLIST || this == GENRE || this == FOLDER ||
            this == MOOD || this == TAG

    companion object {
        fun fromId(raw: String?): CanvasItemType =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: NOTE
    }
}

enum class CanvasSizePreset(val id: String, val label: String, val defaultWidthDp: Float, val defaultHeightDp: Float) {
    SMALL("S", "S", 136f, 82f),
    MEDIUM("M", "M", 184f, 112f),
    LARGE("L", "L", 244f, 152f);

    companion object {
        fun fromId(raw: String?): CanvasSizePreset =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: MEDIUM
    }
}

@Entity(tableName = "canvas_boards")
data class CanvasBoardEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val sortOrder: Int = 0,
    val viewportX: Float = 0f,
    val viewportY: Float = 0f,
    val viewportZoom: Float = 1f,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "canvas_items",
    indices = [
        Index("boardId"),
        Index("groupId"),
        Index("stableRef")
    ]
)
data class CanvasItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val boardId: Long,
    val itemType: String,
    val stableRef: String = "",
    val title: String,
    val subtitle: String = "",
    val posX: Float = 0f,
    val posY: Float = 0f,
    val widthDp: Float = 184f,
    val heightDp: Float = 112f,
    val sizePreset: String = CanvasSizePreset.MEDIUM.id,
    val colorArgb: Long? = null,
    val zIndex: Int = 0,
    val groupId: Long? = null,
    val noteText: String = "",
    val artUri: String? = null,
    val artFilePath: String? = null,
    val artAlbumId: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Dao
interface CanvasDao {
    @Query("SELECT * FROM canvas_boards ORDER BY sortOrder ASC, id ASC")
    fun observeBoards(): Flow<List<CanvasBoardEntity>>

    @Query("SELECT * FROM canvas_boards ORDER BY sortOrder ASC, id ASC")
    suspend fun getAllBoards(): List<CanvasBoardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBoard(board: CanvasBoardEntity): Long

    @Update
    suspend fun updateBoard(board: CanvasBoardEntity)

    @Update
    suspend fun updateBoards(boards: List<CanvasBoardEntity>)

    @Query("DELETE FROM canvas_boards WHERE id = :boardId")
    suspend fun deleteBoardById(boardId: Long)

    @Query("DELETE FROM canvas_boards")
    suspend fun deleteAllBoards()

    @Query("SELECT * FROM canvas_items WHERE boardId = :boardId ORDER BY zIndex ASC, id ASC")
    fun observeItemsForBoard(boardId: Long): Flow<List<CanvasItemEntity>>

    @Query("SELECT * FROM canvas_items ORDER BY boardId ASC, zIndex ASC, id ASC")
    suspend fun getAllItems(): List<CanvasItemEntity>

    @Query("SELECT * FROM canvas_items WHERE boardId = :boardId ORDER BY zIndex ASC, id ASC")
    suspend fun getItemsForBoard(boardId: Long): List<CanvasItemEntity>

    @Query("SELECT COALESCE(MAX(zIndex), 0) FROM canvas_items WHERE boardId = :boardId")
    suspend fun getMaxZIndex(boardId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: CanvasItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<CanvasItemEntity>): List<Long>

    @Update
    suspend fun updateItem(item: CanvasItemEntity)

    @Update
    suspend fun updateItems(items: List<CanvasItemEntity>)

    @Query("DELETE FROM canvas_items WHERE id = :itemId")
    suspend fun deleteItemById(itemId: Long)

    @Query("DELETE FROM canvas_items WHERE id IN (:itemIds)")
    suspend fun deleteItemsByIds(itemIds: List<Long>)

    @Query("DELETE FROM canvas_items WHERE boardId = :boardId")
    suspend fun deleteItemsForBoard(boardId: Long)

    @Query("DELETE FROM canvas_items")
    suspend fun deleteAllItems()

    @Transaction
    suspend fun deleteBoardWithItems(boardId: Long) {
        deleteItemsForBoard(boardId)
        deleteBoardById(boardId)
    }

    @Transaction
    suspend fun replaceAll(boards: List<CanvasBoardEntity>, items: List<CanvasItemEntity>) {
        deleteAllItems()
        deleteAllBoards()
        boards.forEach { insertBoard(it) }
        if (items.isNotEmpty()) insertItems(items)
    }
}

object SonoraCanvasMigrations {
    val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `canvas_boards` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `sortOrder` INTEGER NOT NULL,
                    `viewportX` REAL NOT NULL,
                    `viewportY` REAL NOT NULL,
                    `viewportZoom` REAL NOT NULL,
                    `createdAtMs` INTEGER NOT NULL,
                    `updatedAtMs` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `canvas_items` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `boardId` INTEGER NOT NULL,
                    `itemType` TEXT NOT NULL,
                    `stableRef` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `subtitle` TEXT NOT NULL,
                    `posX` REAL NOT NULL,
                    `posY` REAL NOT NULL,
                    `widthDp` REAL NOT NULL,
                    `heightDp` REAL NOT NULL,
                    `sizePreset` TEXT NOT NULL,
                    `colorArgb` INTEGER,
                    `zIndex` INTEGER NOT NULL,
                    `groupId` INTEGER,
                    `noteText` TEXT NOT NULL,
                    `artUri` TEXT,
                    `artFilePath` TEXT,
                    `artAlbumId` INTEGER,
                    `createdAtMs` INTEGER NOT NULL,
                    `updatedAtMs` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_canvas_items_boardId` ON `canvas_items` (`boardId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_canvas_items_groupId` ON `canvas_items` (`groupId`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_canvas_items_stableRef` ON `canvas_items` (`stableRef`)")
            val now = System.currentTimeMillis()
            db.execSQL(
                "INSERT INTO `canvas_boards` (`name`, `sortOrder`, `viewportX`, `viewportY`, `viewportZoom`, `createdAtMs`, `updatedAtMs`) VALUES (?, 0, 0.0, 0.0, 1.0, ?, ?)",
                arrayOf<Any>("My Canvas", now, now)
            )
        }
    }
}
