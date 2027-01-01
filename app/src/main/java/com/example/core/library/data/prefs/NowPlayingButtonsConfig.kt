package com.example.core.library.data.prefs

import com.example.core.designsystem.NowPlayingDesignId
import org.json.JSONArray
import org.json.JSONObject

/**
 * Single data-driven registry of all 17 customizable actions that can appear
 * in the Now Playing button bar across every design.
 */
enum class NowPlayingBarAction(
    val id: String,
    val label: String,
    val shortLabel: String
) {
    STATS("stats", "Stats", "Stats"),
    FAVORITE("favorite", "Favorite", "Like"),
    ORGANIZE("organize", "Organize / Rate", "Rate"),
    LYRICS("lyrics", "Lyrics", "Lyrics"),
    QUEUE("queue", "Queue", "Queue"),
    SHUFFLE("shuffle", "Shuffle", "Shuffle"),
    REPEAT("repeat", "Repeat", "Repeat"),
    SLEEP_TIMER("sleep_timer", "Sleep timer", "Sleep"),
    AB_LOOP("ab_loop", "A-B loop", "A-B"),
    QUOTE_CARD("quote_card", "Quote card", "Quote"),
    EQUALIZER("equalizer", "Equalizer", "EQ"),
    ADD_TO_PLAYLIST("add_to_playlist", "Add to playlist", "Playlist"),
    ADD_TO_CANVAS("add_to_canvas", "Add to Canvas", "Canvas"),
    BOOKMARK("bookmark", "Bookmark moment", "Mark"),
    SONG_INFO("song_info", "Song info", "Info"),
    SHARE("share", "Share", "Share"),
    PLAYBACK_SPEED("playback_speed", "Playback speed", "Speed");

    companion object {
        const val MAX_BAR_ACTIONS = 5
        const val MIN_BAR_ACTIONS = 1

        fun fromId(id: String?): NowPlayingBarAction? =
            entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) }
    }
}

/**
 * Persisted configuration for the customizable Now Playing button bar.
 * Supports a global bar plus optional per-design overrides (up to 5 actions each).
 * `GESTURE_ONLY` defaults to empty unless the user explicitly customizes it.
 */
data class NowPlayingButtonsConfig(
    val globalActions: List<NowPlayingBarAction> = DEFAULT_GLOBAL_ACTIONS,
    val perDesignOverrides: Map<String, List<NowPlayingBarAction>> = emptyMap()
) {
    fun hasOverride(design: NowPlayingDesignId): Boolean =
        design.id in perDesignOverrides

    fun actionsFor(design: NowPlayingDesignId): List<NowPlayingBarAction> {
        val override = perDesignOverrides[design.id]
        if (override != null) return sanitize(override, allowEmpty = design == NowPlayingDesignId.GESTURE_ONLY)
        return defaultForDesign(design)
    }

    fun effectiveForEditor(design: NowPlayingDesignId?): List<NowPlayingBarAction> {
        if (design == null) return sanitize(globalActions, allowEmpty = false)
        return perDesignOverrides[design.id] ?: defaultForDesign(design)
    }

    private fun defaultForDesign(design: NowPlayingDesignId): List<NowPlayingBarAction> = when (design) {
        NowPlayingDesignId.GESTURE_ONLY -> emptyList()
        else -> sanitize(globalActions, allowEmpty = false)
    }

    fun withGlobal(actions: List<NowPlayingBarAction>): NowPlayingButtonsConfig =
        copy(globalActions = sanitize(actions, allowEmpty = false))

    fun withDesignOverride(design: NowPlayingDesignId, actions: List<NowPlayingBarAction>): NowPlayingButtonsConfig =
        copy(
            perDesignOverrides = perDesignOverrides + (
                design.id to sanitize(actions, allowEmpty = design == NowPlayingDesignId.GESTURE_ONLY)
                )
        )

    fun resetDesignToGlobal(design: NowPlayingDesignId): NowPlayingButtonsConfig =
        copy(perDesignOverrides = perDesignOverrides - design.id)

    fun resetDesignToDefault(design: NowPlayingDesignId): NowPlayingButtonsConfig =
        when (design) {
            NowPlayingDesignId.GESTURE_ONLY -> copy(perDesignOverrides = perDesignOverrides - design.id)
            else -> copy(perDesignOverrides = perDesignOverrides - design.id)
        }

    fun resetAllToDefault(): NowPlayingButtonsConfig = Default

    fun toJson(): String = JSONObject().apply {
        put("global", JSONArray().apply {
            globalActions.forEach { put(it.id) }
        })
        put("overrides", JSONObject().apply {
            perDesignOverrides.forEach { (designId, actions) ->
                put(designId, JSONArray().apply {
                    actions.forEach { put(it.id) }
                })
            }
        })
    }.toString()

    companion object {
        val DEFAULT_GLOBAL_ACTIONS: List<NowPlayingBarAction> = listOf(
            NowPlayingBarAction.FAVORITE,
            NowPlayingBarAction.LYRICS,
            NowPlayingBarAction.QUEUE,
            NowPlayingBarAction.SHUFFLE,
            NowPlayingBarAction.REPEAT
        )

        val Default = NowPlayingButtonsConfig(
            globalActions = DEFAULT_GLOBAL_ACTIONS,
            perDesignOverrides = emptyMap()
        )

        fun defaultListFor(design: NowPlayingDesignId): List<NowPlayingBarAction> = when (design) {
            NowPlayingDesignId.GESTURE_ONLY -> emptyList()
            NowPlayingDesignId.EXPRESSIVE -> listOf(
                NowPlayingBarAction.SHUFFLE,
                NowPlayingBarAction.FAVORITE,
                NowPlayingBarAction.LYRICS,
                NowPlayingBarAction.QUEUE,
                NowPlayingBarAction.REPEAT
            )
            NowPlayingDesignId.MINIMAL -> listOf(
                NowPlayingBarAction.FAVORITE,
                NowPlayingBarAction.LYRICS,
                NowPlayingBarAction.QUEUE
            )
            NowPlayingDesignId.VINYL_TURNTABLE -> listOf(
                NowPlayingBarAction.FAVORITE,
                NowPlayingBarAction.EQUALIZER,
                NowPlayingBarAction.LYRICS,
                NowPlayingBarAction.QUEUE
            )
            else -> DEFAULT_GLOBAL_ACTIONS
        }

        fun sanitize(raw: List<NowPlayingBarAction>, allowEmpty: Boolean): List<NowPlayingBarAction> {
            val clean = raw.distinct().take(NowPlayingBarAction.MAX_BAR_ACTIONS)
            if (clean.isEmpty() && !allowEmpty) return DEFAULT_GLOBAL_ACTIONS
            return clean
        }

        fun fromJson(raw: String?): NowPlayingButtonsConfig {
            if (raw.isNullOrBlank()) return Default
            return runCatching {
                val obj = JSONObject(raw)
                val globalArr = obj.optJSONArray("global")
                val global = buildList {
                    if (globalArr != null) {
                        for (i in 0 until globalArr.length()) {
                            NowPlayingBarAction.fromId(globalArr.optString(i))?.let(::add)
                        }
                    }
                }.let { sanitize(it, allowEmpty = false) }
                val overridesObj = obj.optJSONObject("overrides")
                val overrides = buildMap<String, List<NowPlayingBarAction>> {
                    if (overridesObj != null) {
                        val keys = overridesObj.keys()
                        while (keys.hasNext()) {
                            val k = keys.next()
                            val arr = overridesObj.optJSONArray(k) ?: continue
                            val allowEmpty = k.equals(NowPlayingDesignId.GESTURE_ONLY.id, ignoreCase = true)
                            val list = buildList {
                                for (i in 0 until arr.length()) {
                                    NowPlayingBarAction.fromId(arr.optString(i))?.let(::add)
                                }
                            }.let { sanitize(it, allowEmpty = allowEmpty) }
                            put(k, list)
                        }
                    }
                }
                NowPlayingButtonsConfig(globalActions = global, perDesignOverrides = overrides)
            }.getOrDefault(Default)
        }
    }
}
