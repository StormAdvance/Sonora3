package com.example.core.library.sorting

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import org.json.JSONArray
import org.json.JSONObject

enum class ListFabAction(val id: String, val label: String) {
    PLAY_ALL("play_all", "Play all"),
    SHUFFLE_ALL("shuffle_all", "Shuffle all"),
    SURPRISE_ME("surprise_me", "Surprise me"),
    GO_TO_CURRENT("go_to_current", "Go to current song"),
    RESUME_LIST("resume_list", "Resume this list"),
    PLAY_FAVORITES("play_favorites", "Play favorites"),
    ADD_SONGS("add_songs", "Add songs"),
    SEARCH_IN_LIST("search_in_list", "Search in list"),
    SORT("sort", "Sort"),
    SCROLL_TOP("scroll_top", "Scroll to top"),
    SCROLL_BOTTOM("scroll_bottom", "Scroll to bottom");

    companion object {
        val DEFAULT_ORDER: List<ListFabAction> = listOf(
            PLAY_ALL,
            SHUFFLE_ALL,
            GO_TO_CURRENT,
            RESUME_LIST,
            SURPRISE_ME,
            PLAY_FAVORITES,
            ADD_SONGS,
            SEARCH_IN_LIST,
            SORT,
            SCROLL_TOP,
            SCROLL_BOTTOM
        )

        fun fromId(id: String?): ListFabAction? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

enum class FabSide(val id: String, val label: String) {
    END("end", "Right (End)"),
    START("start", "Left (Start)");

    companion object {
        fun fromId(id: String?): FabSide =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: END
    }
}

enum class FabSizeMode(val id: String, val label: String, val sizeDp: Int) {
    SMALL("small", "Small", 48),
    MEDIUM("medium", "Medium", 56),
    LARGE("large", "Large", 68);

    companion object {
        fun fromId(id: String?): FabSizeMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: MEDIUM
    }
}

/**
 * Configurable Floating Action Button settings shared across all library/detail lists (Part 9).
 */
@Immutable
data class ListFabConfig(
    val visible: Boolean = true,
    val hideOnScrollDown: Boolean = true,
    val side: FabSide = FabSide.END,
    val sizeMode: FabSizeMode = FabSizeMode.MEDIUM,
    val defaultAction: ListFabAction = ListFabAction.SHUFFLE_ALL,
    val enabledActions: List<ListFabAction> = ListFabAction.DEFAULT_ORDER.take(6)
) {
    fun toJson(): String = JSONObject().apply {
        put("visible", visible)
        put("hideOnScrollDown", hideOnScrollDown)
        put("side", side.id)
        put("size", sizeMode.id)
        put("defaultAction", defaultAction.id)
        put("enabledActions", JSONArray(enabledActions.map { it.id }))
    }.toString()

    companion object {
        val Default = ListFabConfig()

        fun fromJson(raw: String?): ListFabConfig {
            if (raw.isNullOrBlank()) return Default
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return Default
            val arr = obj.optJSONArray("enabledActions")
            val actions = if (arr != null) {
                (0 until arr.length())
                    .mapNotNull { ListFabAction.fromId(arr.optString(it)) }
                    .distinct()
            } else {
                Default.enabledActions
            }
            return ListFabConfig(
                visible = obj.optBoolean("visible", true),
                hideOnScrollDown = obj.optBoolean("hideOnScrollDown", true),
                side = FabSide.fromId(obj.optString("side", FabSide.END.id)),
                sizeMode = FabSizeMode.fromId(obj.optString("size", FabSizeMode.MEDIUM.id)),
                defaultAction = ListFabAction.fromId(obj.optString("defaultAction")) ?: ListFabAction.SHUFFLE_ALL,
                enabledActions = actions.ifEmpty { Default.enabledActions }
            )
        }
    }
}

val LocalListFabConfig = compositionLocalOf { ListFabConfig.Default }
