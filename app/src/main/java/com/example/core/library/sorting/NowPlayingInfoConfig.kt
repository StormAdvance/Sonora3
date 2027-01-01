package com.example.core.library.sorting

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import org.json.JSONArray
import org.json.JSONObject

enum class InfoTextSize(val id: String, val label: String, val fontSizeSp: Float, val rowHeightDp: Int) {
    SMALL("small", "Small", 14f, 22),
    MEDIUM("medium", "Medium", 19f, 28),
    LARGE("large", "Large", 29f, 40);

    companion object {
        fun fromId(id: String?): InfoTextSize =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MEDIUM
    }
}

enum class InfoAlignment(val id: String, val label: String) {
    START("start", "Start"),
    CENTER("center", "Center");

    companion object {
        fun fromId(id: String?): InfoAlignment =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CENTER
    }
}

enum class RatingDisplayStyle(val id: String, val label: String) {
    STARS("stars", "Stars"),
    HEARTS("hearts", "Hearts"),
    NUMBER_10("number_10", "1–10 number"),
    EMOJI("emoji", "Emoji"),
    SLIDER("slider", "Slider"),
    HIDDEN("hidden", "Hidden");

    companion object {
        fun fromId(id: String?): RatingDisplayStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: STARS
    }
}

@Immutable
data class NowPlayingInfoRowConfig(
    val field: SongMetadataField,
    val visible: Boolean = false,
    val textSize: InfoTextSize = InfoTextSize.SMALL
)

/**
 * Configuration for "Information on Now Playing" (Part 5).
 * Supports drag-reordering, visibility, per-field text size, global alignment,
 * rating display style, and optional per-design overrides.
 */
@Immutable
data class NowPlayingInfoConfig(
    val rows: List<NowPlayingInfoRowConfig> = defaultRows(),
    val alignment: InfoAlignment = InfoAlignment.CENTER,
    val ratingStyle: RatingDisplayStyle = RatingDisplayStyle.STARS,
    val perDesignOverrides: Map<String, List<NowPlayingInfoRowConfig>> = emptyMap()
) {
    fun effectiveRowsFor(designId: String): List<NowPlayingInfoRowConfig> =
        perDesignOverrides[designId]?.takeIf { it.isNotEmpty() } ?: rows

    fun visibleRowsFor(designId: String): List<NowPlayingInfoRowConfig> =
        effectiveRowsFor(designId).filter {
            it.visible && !(it.field == SongMetadataField.RATING && ratingStyle == RatingDisplayStyle.HIDDEN)
        }

    fun toJson(): String = JSONObject().apply {
        put("alignment", alignment.id)
        put("ratingStyle", ratingStyle.id)
        put("rows", encodeRows(rows))
        put("overrides", JSONObject().apply {
            perDesignOverrides.forEach { (designId, list) ->
                put(designId, encodeRows(list))
            }
        })
    }.toString()

    companion object {
        val Default = NowPlayingInfoConfig()

        fun defaultRows(): List<NowPlayingInfoRowConfig> {
            val defaults = listOf(
                NowPlayingInfoRowConfig(SongMetadataField.TITLE, visible = true, textSize = InfoTextSize.LARGE),
                NowPlayingInfoRowConfig(SongMetadataField.ARTIST, visible = true, textSize = InfoTextSize.MEDIUM),
                NowPlayingInfoRowConfig(SongMetadataField.ALBUM, visible = true, textSize = InfoTextSize.SMALL),
                NowPlayingInfoRowConfig(SongMetadataField.RATING, visible = false, textSize = InfoTextSize.SMALL),
                NowPlayingInfoRowConfig(SongMetadataField.TAGS, visible = false, textSize = InfoTextSize.SMALL),
                NowPlayingInfoRowConfig(SongMetadataField.MOODS, visible = false, textSize = InfoTextSize.SMALL),
                NowPlayingInfoRowConfig(SongMetadataField.PERSONAL_NOTE, visible = false, textSize = InfoTextSize.SMALL)
            )
            val included = defaults.map { it.field }.toSet()
            val rest = SongMetadataField.entries
                .filter { it !in included && it != SongMetadataField.FORMAT_QUALITY }
                .map { NowPlayingInfoRowConfig(it, visible = false, textSize = InfoTextSize.SMALL) }
            return defaults + rest
        }

        private fun encodeRows(rows: List<NowPlayingInfoRowConfig>): JSONArray = JSONArray().apply {
            rows.forEach { r ->
                put(JSONObject().apply {
                    put("field", r.field.id)
                    put("visible", r.visible)
                    put("size", r.textSize.id)
                })
            }
        }

        private fun decodeRows(arr: JSONArray?): List<NowPlayingInfoRowConfig> {
            if (arr == null || arr.length() == 0) return defaultRows()
            val parsed = (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val field = SongMetadataField.fromId(obj.optString("field")) ?: return@mapNotNull null
                NowPlayingInfoRowConfig(
                    field = field,
                    visible = obj.optBoolean("visible", false),
                    textSize = InfoTextSize.fromId(obj.optString("size", InfoTextSize.SMALL.id))
                )
            }.distinctBy { it.field }
            val existing = parsed.map { it.field }.toSet()
            val missing = defaultRows().filter { it.field !in existing }
            return parsed + missing
        }

        fun fromJson(raw: String?): NowPlayingInfoConfig {
            if (raw.isNullOrBlank()) return Default
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return Default
            val overridesObj = obj.optJSONObject("overrides")
            val overrides = buildMap {
                if (overridesObj != null) {
                    overridesObj.keys().forEach { key ->
                        val arr = overridesObj.optJSONArray(key)
                        if (arr != null) put(key, decodeRows(arr))
                    }
                }
            }
            return NowPlayingInfoConfig(
                rows = decodeRows(obj.optJSONArray("rows")),
                alignment = InfoAlignment.fromId(obj.optString("alignment", InfoAlignment.CENTER.id)),
                ratingStyle = RatingDisplayStyle.fromId(obj.optString("ratingStyle", RatingDisplayStyle.STARS.id)),
                perDesignOverrides = overrides
            )
        }
    }
}

val LocalNowPlayingInfoConfig = compositionLocalOf { NowPlayingInfoConfig.Default }
