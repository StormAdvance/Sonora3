package com.example.core.library.data.prefs

import org.json.JSONObject

/**
 * 6-step list/grid density scale controlled by 2-finger pinch gestures on library tabs.
 * Spreading fingers moves toward larger items (lower ordinal: LIST_LARGE);
 * pinching fingers moves toward smaller/denser items (higher ordinal: GRID_4).
 */
enum class LibraryDensityStep(
    val id: String,
    val label: String,
    val isGrid: Boolean,
    val columns: Int
) {
    LIST_LARGE("list_large", "Large list", false, 1),
    LIST_MEDIUM("list_medium", "Medium list", false, 1),
    LIST_SMALL("list_small", "Compact list", false, 1),
    GRID_2("grid_2", "2-column grid", true, 2),
    GRID_3("grid_3", "3-column grid", true, 3),
    GRID_4("grid_4", "4-column grid", true, 4);

    /** Spread gesture makes cards larger (earlier step). */
    fun larger(): LibraryDensityStep =
        entries.getOrElse((ordinal - 1).coerceAtLeast(0)) { this }

    /** Pinch gesture makes cards smaller / denser (later step). */
    fun smaller(): LibraryDensityStep =
        entries.getOrElse((ordinal + 1).coerceAtMost(entries.lastIndex)) { this }

    companion object {
        fun fromId(id: String?): LibraryDensityStep =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: LIST_MEDIUM

        fun defaultForTab(tabId: String): LibraryDensityStep = when (tabId.uppercase()) {
            "ALBUMS", "ARTISTS" -> GRID_2
            else -> LIST_MEDIUM
        }

        fun encodeMap(map: Map<String, LibraryDensityStep>): String = JSONObject().apply {
            map.forEach { (k, v) -> put(k, v.id) }
        }.toString()

        fun decodeMap(raw: String?): Map<String, LibraryDensityStep> {
            if (raw.isNullOrBlank()) return emptyMap()
            return runCatching {
                val obj = JSONObject(raw)
                val out = mutableMapOf<String, LibraryDensityStep>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optString(k)
                    out[k] = fromId(v)
                }
                out.toMap()
            }.getOrDefault(emptyMap())
        }
    }
}
