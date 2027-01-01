package com.example.core.library.data.prefs

import org.json.JSONObject

/**
 * Extensible song-card swipe actions (Part 2 adds Freestyle Canvas without changing storage shape).
 */
enum class SwipeAction(
    val id: String,
    val label: String,
    val shortLabel: String,
    val supportsUndo: Boolean = false
) {
    NONE("none", "Do nothing", "None"),
    PLAY_NEXT("play_next", "Play next", "Next", supportsUndo = false),
    ADD_TO_QUEUE("add_to_queue", "Add to queue", "Queue", supportsUndo = false),
    PLAY_NOW("play_now", "Play now", "Play"),
    TOGGLE_FAVORITE("toggle_favorite", "Toggle favorite", "Favorite", supportsUndo = true),
    ADD_TO_PLAYLIST("add_to_playlist", "Add to playlist", "Playlist"),
    ADD_TO_CANVAS("add_to_canvas", "Add to Freestyle Canvas", "Canvas"),
    EDIT_TAGS("edit_tags", "Edit tags", "Tags"),
    NOTES_AND_MOOD("notes_and_mood", "Notes and mood", "Notes"),
    RATE("rate", "Rate", "Rate"),
    GO_TO_ALBUM("go_to_album", "Go to album", "Album"),
    GO_TO_ARTIST("go_to_artist", "Go to artist", "Artist"),
    SHOW_DETAILS("show_details", "Show details", "Details"),
    SHARE("share", "Share", "Share"),
    HIDE_FROM_LIBRARY("hide_from_library", "Hide from library", "Hide", supportsUndo = true),
    DELETE_FILE("delete_file", "Delete file", "Delete"),
    OPEN_OPTIONS("open_options", "Open options menu", "Options");

    companion object {
        fun fromId(raw: String?): SwipeAction =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) } ?: NONE
    }
}

data class SwipeActionsConfig(
    val swipeRight: SwipeAction = SwipeAction.ADD_TO_QUEUE,
    val swipeLeft: SwipeAction = SwipeAction.TOGGLE_FAVORITE,
    val useGlobalInQueue: Boolean = false
) {
    fun toJson(): String = JSONObject().apply {
        put("swipeRight", swipeRight.id)
        put("swipeLeft", swipeLeft.id)
        put("useGlobalInQueue", useGlobalInQueue)
    }.toString()

    companion object {
        val Default = SwipeActionsConfig()

        fun fromJson(raw: String?): SwipeActionsConfig {
            if (raw.isNullOrBlank()) return Default
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return Default
            return SwipeActionsConfig(
                swipeRight = SwipeAction.fromId(obj.optString("swipeRight", Default.swipeRight.id)),
                swipeLeft = SwipeAction.fromId(obj.optString("swipeLeft", Default.swipeLeft.id)),
                useGlobalInQueue = obj.optBoolean("useGlobalInQueue", false)
            )
        }
    }
}

/**
 * Independent min/max duration and size scan filters stored in DataStore and included in backups.
 */
data class ScanFilterConfig(
    val ignoreShorterEnabled: Boolean = true,
    val ignoreShorterSeconds: Int = 15,
    val ignoreLongerEnabled: Boolean = false,
    val ignoreLongerSeconds: Int = 3600,
    val ignoreSmallerEnabled: Boolean = false,
    val ignoreSmallerKb: Int = 100,
    val ignoreLargerEnabled: Boolean = false,
    val ignoreLargerMb: Int = 500
) {
    val isDurationRangeValid: Boolean
        get() = !ignoreShorterEnabled || !ignoreLongerEnabled || ignoreShorterSeconds < ignoreLongerSeconds

    val isSizeRangeValid: Boolean
        get() = !ignoreSmallerEnabled || !ignoreLargerEnabled || ignoreSmallerKb.toLong() * 1024L < ignoreLargerMb.toLong() * 1024L * 1024L

    val effectiveMinDurationMs: Long
        get() = if (ignoreShorterEnabled) ignoreShorterSeconds.coerceAtLeast(0) * 1000L else 0L

    val effectiveMaxDurationMs: Long?
        get() = if (ignoreLongerEnabled && ignoreLongerSeconds > 0) ignoreLongerSeconds * 1000L else null

    val effectiveMinSizeBytes: Long
        get() = if (ignoreSmallerEnabled) ignoreSmallerKb.coerceAtLeast(0) * 1024L else 0L

    val effectiveMaxSizeBytes: Long?
        get() = if (ignoreLargerEnabled && ignoreLargerMb > 0) ignoreLargerMb.toLong() * 1024L * 1024L else null

    fun matches(durationMs: Long, sizeBytes: Long): Boolean {
        if (ignoreShorterEnabled && durationMs > 0L && durationMs < effectiveMinDurationMs) return false
        val maxDur = effectiveMaxDurationMs
        if (maxDur != null && durationMs > maxDur) return false
        if (ignoreSmallerEnabled && sizeBytes > 0L && sizeBytes < effectiveMinSizeBytes) return false
        val maxSize = effectiveMaxSizeBytes
        if (maxSize != null && sizeBytes > maxSize) return false
        return true
    }

    fun toJson(): String = JSONObject().apply {
        put("ignoreShorterEnabled", ignoreShorterEnabled)
        put("ignoreShorterSeconds", ignoreShorterSeconds)
        put("ignoreLongerEnabled", ignoreLongerEnabled)
        put("ignoreLongerSeconds", ignoreLongerSeconds)
        put("ignoreSmallerEnabled", ignoreSmallerEnabled)
        put("ignoreSmallerKb", ignoreSmallerKb)
        put("ignoreLargerEnabled", ignoreLargerEnabled)
        put("ignoreLargerMb", ignoreLargerMb)
    }.toString()

    companion object {
        val Default = ScanFilterConfig()

        fun fromJson(raw: String?, legacyMinDurationSec: Int = 15, legacyMinSizeBytes: Long = 0L): ScanFilterConfig {
            if (raw.isNullOrBlank()) {
                return Default.copy(
                    ignoreShorterEnabled = legacyMinDurationSec > 0,
                    ignoreShorterSeconds = legacyMinDurationSec.coerceAtLeast(1),
                    ignoreSmallerEnabled = legacyMinSizeBytes > 0L,
                    ignoreSmallerKb = (legacyMinSizeBytes / 1024L).toInt().coerceAtLeast(1)
                )
            }
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return Default
            return ScanFilterConfig(
                ignoreShorterEnabled = obj.optBoolean("ignoreShorterEnabled", legacyMinDurationSec > 0),
                ignoreShorterSeconds = obj.optInt("ignoreShorterSeconds", legacyMinDurationSec).coerceAtLeast(1),
                ignoreLongerEnabled = obj.optBoolean("ignoreLongerEnabled", false),
                ignoreLongerSeconds = obj.optInt("ignoreLongerSeconds", 3600).coerceAtLeast(1),
                ignoreSmallerEnabled = obj.optBoolean("ignoreSmallerEnabled", legacyMinSizeBytes > 0L),
                ignoreSmallerKb = obj.optInt("ignoreSmallerKb", 100).coerceAtLeast(1),
                ignoreLargerEnabled = obj.optBoolean("ignoreLargerEnabled", false),
                ignoreLargerMb = obj.optInt("ignoreLargerMb", 500).coerceAtLeast(1)
            )
        }
    }
}
