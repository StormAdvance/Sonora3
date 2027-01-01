package com.example.core.companion

import java.util.Calendar

enum class BackupCategory(
    val id: String,
    val label: String,
    val description: String,
    val entryFile: String
) {
    APP_SETTINGS(
        id = "app_settings",
        label = "App settings",
        description = "Theme, backgrounds, motion, audio, swipe actions & tabs",
        entryFile = "settings.json"
    ),
    STATS_HISTORY(
        id = "stats_history",
        label = "Listening stats & play history",
        description = "Play events, streaks & listening history",
        entryFile = "stats_history.json"
    ),
    RATINGS_FAVORITES(
        id = "ratings_favorites",
        label = "Ratings & favorites",
        description = "Star ratings and favorite flags",
        entryFile = "ratings_favorites.json"
    ),
    PLAYLISTS(
        id = "playlists",
        label = "Playlists, folders & covers",
        description = "User/smart playlists, playlist folders & custom covers",
        entryFile = "playlists.json"
    ),
    TAGS_MOODS_NOTES(
        id = "tags_moods_notes",
        label = "Tags, moods & notes",
        description = "Custom tags, moods, song notes & attached photos",
        entryFile = "tags_moods_notes.json"
    ),
    CUSTOM_ORDERS_MEMORY(
        id = "custom_orders_memory",
        label = "Custom orders & list memory",
        description = "Manual list orders and last-played positions per list",
        entryFile = "orders_memory.json"
    ),
    CANVAS(
        id = "canvas",
        label = "Freestyle Canvas",
        description = "Boards, cards, groups, notes, colors & viewport zoom",
        entryFile = "canvas.json"
    ),
    LYRICS(
        id = "lyrics",
        label = "Lyrics",
        description = "Saved LRC lyrics, translations & timing offsets",
        entryFile = "lyrics.json"
    ),
    BOOKMARKS_LOOPS(
        id = "bookmarks_loops",
        label = "Bookmarks & A-B loops",
        description = "Song bookmarks and saved A-B loop ranges",
        entryFile = "bookmarks_loops.json"
    ),
    OTHER(
        id = "other",
        label = "Other",
        description = "Alarms, EQ presets, recent searches, queue, per-song audio & hidden tracks",
        entryFile = "other.json"
    );

    companion object {
        val ALL_SET: Set<BackupCategory> = entries.toSet()

        fun fromId(raw: String): BackupCategory? =
            entries.firstOrNull { it.id.equals(raw.trim(), ignoreCase = true) }

        fun parseCsv(csv: String?): Set<BackupCategory> {
            if (csv.isNullOrBlank()) return ALL_SET
            val parsed = csv.split(',')
                .mapNotNull { fromId(it) }
                .toSet()
            return parsed.ifEmpty { ALL_SET }
        }

        fun toCsv(categories: Set<BackupCategory>): String =
            entries.filter { it in categories }.joinToString(",") { it.id }
    }
}

enum class BackupScheduleUnit(val id: String, val label: String) {
    DAYS("days", "Days"),
    WEEKS("weeks", "Weeks"),
    MONTHS("months", "Months");

    companion object {
        fun fromId(raw: String?): BackupScheduleUnit =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: DAYS
    }
}

enum class BackupRestoreMode(val label: String) {
    MERGE("Merge"),
    REPLACE("Replace selected")
}

data class BackupManifest(
    val formatVersion: Int = 2,
    val app: String = "sonata",
    val appVersion: String = "1.0",
    val schemaVersion: Int = 8,
    val createdAtMs: Long = System.currentTimeMillis(),
    val isAuto: Boolean = false,
    val categories: List<String> = emptyList(),
    val counts: Map<String, Int> = emptyMap(),
    val checksums: Map<String, String> = emptyMap()
)

data class BackupZipPreview(
    val displayName: String,
    val isLegacyJson: Boolean,
    val manifest: BackupManifest,
    val availableCategories: Set<BackupCategory>
)

data class BackupRestoreResult(
    val success: Boolean,
    val mode: BackupRestoreMode,
    val restoredCategories: Set<BackupCategory>,
    val totalItemsRestored: Int = 0,
    val rolledBack: Boolean = false,
    val errorMessage: String? = null
)

object BackupScheduleCalculator {
    const val MIN_INTERVAL = 1
    const val MAX_INTERVAL = 365
    const val MIN_KEEP_COUNT = 1
    const val MAX_KEEP_COUNT = 50

    /**
     * Computes the next backup due timestamp using calendar arithmetic so months handle
     * 28/29/30/31-day lengths accurately across DST and leap years.
     */
    fun nextDueMs(
        lastBackupMs: Long,
        interval: Int,
        unit: BackupScheduleUnit,
        nowMs: Long = System.currentTimeMillis()
    ): Long {
        if (lastBackupMs <= 0L) return nowMs
        val safeInterval = interval.coerceIn(MIN_INTERVAL, MAX_INTERVAL)
        val cal = Calendar.getInstance().apply { timeInMillis = lastBackupMs }
        when (unit) {
            BackupScheduleUnit.DAYS -> cal.add(Calendar.DAY_OF_YEAR, safeInterval)
            BackupScheduleUnit.WEEKS -> cal.add(Calendar.WEEK_OF_YEAR, safeInterval)
            BackupScheduleUnit.MONTHS -> cal.add(Calendar.MONTH, safeInterval)
        }
        return cal.timeInMillis
    }

    fun isBackupDue(
        lastBackupMs: Long,
        interval: Int,
        unit: BackupScheduleUnit,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (lastBackupMs <= 0L) return true
        return nowMs >= nextDueMs(lastBackupMs, interval, unit, nowMs)
    }

    /**
     * Returns file names/keys to delete so only the newest [keepCount] auto backups remain.
     * Manual backups ([isAuto] == false) and unrelated files are NEVER returned.
     */
    data class BackupFileRecord(
        val key: String,
        val modifiedMs: Long,
        val isAutoBackup: Boolean
    )

    fun selectAutoBackupsToPrune(
        records: List<BackupFileRecord>,
        keepCount: Int
    ): List<String> {
        val safeKeep = keepCount.coerceIn(MIN_KEEP_COUNT, MAX_KEEP_COUNT)
        val autos = records
            .filter { it.isAutoBackup }
            .sortedByDescending { it.modifiedMs }
        if (autos.size <= safeKeep) return emptyList()
        return autos.drop(safeKeep).map { it.key }
    }
}
