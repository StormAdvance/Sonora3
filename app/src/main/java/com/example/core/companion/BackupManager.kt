package com.example.core.companion

import com.example.core.designsystem.ThemeConfig
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.EqPresetEntity
import com.example.core.library.data.db.ListCustomOrderEntity
import com.example.core.library.data.db.ListPlaybackMemoryEntity
import com.example.core.library.data.db.LyricsEntity
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.PlaylistEntity
import com.example.core.library.data.db.PlaylistTrackCrossRef
import com.example.core.library.data.db.SavedAbLoopEntity
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.TrackTagCrossRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupPreview(
    val schemaVersion: Int,
    val createdAtMs: Long,
    val ratingsCount: Int,
    val tagsCount: Int,
    val notesCount: Int,
    val playlistsCount: Int,
    val eqPresetsCount: Int,
    val lyricsCount: Int,
    val playEventsCount: Int,
    val hasTheme: Boolean,
    val abLoopsCount: Int = 0,
    val customOrdersCount: Int = 0,
    val listMemoriesCount: Int = 0
)

data class BackupAppSettings(
    val refreshOnStartup: Boolean = true,
    val refreshOnFileChange: Boolean = true,
    val fontScalePercent: Int = 100,
    val glowEnabled: Boolean = true,
    val glowIntensity: Float = 0.85f,
    val glowSize: Float = 1.0f,
    val glowBreathing: Boolean = true,
    val glowWarmNightLight: Boolean = false,
    val firstLaunchEpochMs: Long = 0L,
    val initialImportCutoffSec: Long = 0L,
    val mixReshuffleSeed: Int = 0,
    val mixReshuffleEpochDay: Long = 0L,
    val hiddenTrackFingerprints: Set<String> = emptySet(),
    val scanFilterConfigJson: String = "",
    val swipeActionsConfigJson: String = "",
    val nowPlayingButtonsConfigJson: String = "",
    val libraryDensityByTabJson: String = "",
    val smartEqPresetEnabled: Boolean = false,
    val smartEqFallbackPresetId: String = "flat",
    val autoCheckUpdatesEnabled: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("refreshOnStartup", refreshOnStartup)
        put("refreshOnFileChange", refreshOnFileChange)
        put("fontScalePercent", fontScalePercent)
        put("glowEnabled", glowEnabled)
        put("glowIntensity", glowIntensity.toDouble())
        put("glowSize", glowSize.toDouble())
        put("glowBreathing", glowBreathing)
        put("glowWarmNightLight", glowWarmNightLight)
        put("firstLaunchEpochMs", firstLaunchEpochMs)
        put("initialImportCutoffSec", initialImportCutoffSec)
        put("mixReshuffleSeed", mixReshuffleSeed)
        put("mixReshuffleEpochDay", mixReshuffleEpochDay)
        put("hiddenTrackFingerprints", JSONArray(hiddenTrackFingerprints.toList()))
        if (scanFilterConfigJson.isNotBlank()) put("scanFilterConfigJson", scanFilterConfigJson)
        if (swipeActionsConfigJson.isNotBlank()) put("swipeActionsConfigJson", swipeActionsConfigJson)
        if (nowPlayingButtonsConfigJson.isNotBlank()) put("nowPlayingButtonsConfigJson", nowPlayingButtonsConfigJson)
        if (libraryDensityByTabJson.isNotBlank()) put("libraryDensityByTabJson", libraryDensityByTabJson)
        put("smartEqPresetEnabled", smartEqPresetEnabled)
        put("smartEqFallbackPresetId", smartEqFallbackPresetId)
        put("autoCheckUpdatesEnabled", autoCheckUpdatesEnabled)
    }

    companion object {
        fun fromJson(o: JSONObject?): BackupAppSettings? {
            if (o == null) return null
            val hiddenArr = o.optJSONArray("hiddenTrackFingerprints")
            val hiddenSet = buildSet {
                if (hiddenArr != null) {
                    for (i in 0 until hiddenArr.length()) {
                        hiddenArr.optString(i).takeIf { it.isNotBlank() }?.let(::add)
                    }
                }
            }
            return BackupAppSettings(
                refreshOnStartup = o.optBoolean("refreshOnStartup", true),
                refreshOnFileChange = o.optBoolean("refreshOnFileChange", true),
                fontScalePercent = o.optInt("fontScalePercent", 100).coerceIn(80, 140),
                glowEnabled = o.optBoolean("glowEnabled", true),
                glowIntensity = o.optDouble("glowIntensity", 0.85).toFloat().coerceIn(0.2f, 1.4f),
                glowSize = o.optDouble("glowSize", 1.0).toFloat().coerceIn(0.6f, 1.6f),
                glowBreathing = o.optBoolean("glowBreathing", true),
                glowWarmNightLight = o.optBoolean("glowWarmNightLight", false),
                firstLaunchEpochMs = o.optLong("firstLaunchEpochMs", 0L),
                initialImportCutoffSec = o.optLong("initialImportCutoffSec", 0L),
                mixReshuffleSeed = o.optInt("mixReshuffleSeed", 0),
                mixReshuffleEpochDay = o.optLong("mixReshuffleEpochDay", 0L),
                hiddenTrackFingerprints = hiddenSet,
                scanFilterConfigJson = o.optString("scanFilterConfigJson", ""),
                swipeActionsConfigJson = o.optString("swipeActionsConfigJson", ""),
                nowPlayingButtonsConfigJson = o.optString("nowPlayingButtonsConfigJson", ""),
                libraryDensityByTabJson = o.optString("libraryDensityByTabJson", ""),
                smartEqPresetEnabled = o.optBoolean("smartEqPresetEnabled", false),
                smartEqFallbackPresetId = o.optString("smartEqFallbackPresetId", "flat"),
                autoCheckUpdatesEnabled = o.optBoolean("autoCheckUpdatesEnabled", true)
            )
        }
    }
}

/**
 * Single-file JSON backup & restore matching personal metadata by audio fingerprint
 * so ratings, tags, notes, playlists, EQ presets, lyrics, loops, orders, and stats survive moved files or new phones.
 */
object BackupManager {
    const val SCHEMA_VERSION = 4

    suspend fun exportJson(
        database: SonoraDatabase,
        theme: ThemeConfig,
        appSettings: BackupAppSettings? = null
    ): String = withContext(Dispatchers.IO) {
        val personal = database.personalStateDao().observeAllStates().first()
        val tags = database.tagAndMoodDao().observeTags().first()
        val trackTags = database.phaseDao().getAllTrackTagsSnapshot()
        val moods = database.tagAndMoodDao().observeMoods().first()
        val trackMoods = database.phaseDao().getAllTrackMoodsSnapshot()
        val bookmarks = database.phaseDao().getAllBookmarksSnapshot()
        val notes = database.phaseDao().getAllNotesSnapshot()
        val playlists = database.phaseDao().getAllPlaylistsSnapshot()
        val plTracks = database.phaseDao().getAllPlaylistTracksSnapshot()
        val eqPresets = database.phaseDao().getAllEqPresetsSnapshot()
        val lyrics = database.phaseDao().getAllLyricsSnapshot()
        val events = database.phaseDao().getPlayEventsSnapshot()
        val abLoops = database.v7FeaturesDao().getAllAbLoopsSnapshot()
        val customOrders = database.v7FeaturesDao().observeAllCustomOrders().first()
        val listMemories = database.v7FeaturesDao().observeAllListMemories().first()
        val tagNameById = tags.associateBy({ it.id }, { it.name })
        val moodNameById = moods.associateBy({ it.id }, { it.name })

        JSONObject().apply {
            put("app", "sonata")
            put("schemaVersion", SCHEMA_VERSION)
            put("createdAtMs", System.currentTimeMillis())
            put("theme", JSONObject(theme.toJson()))
            if (appSettings != null) {
                put("appSettings", appSettings.toJson())
            }
            put("personal", JSONArray().apply {
                personal.forEach { p ->
                    put(JSONObject().apply {
                        put("fp", p.fingerprint)
                        put("rating", p.ratingHalfStars)
                        put("fav", p.isFavorite)
                        put("plays", p.playCount)
                        put("skips", p.skipCount)
                        put("lastPos", p.lastPositionMs)
                        put("lastPlayedAt", p.lastPlayedAtMs ?: 0L)
                        put("speed", p.perTrackSpeed.toDouble())
                        put("volDb", p.perTrackVolumeOffsetDb.toDouble())
                        put("trimStart", p.trimStartMs)
                        put("trimEnd", p.trimEndMs)
                    })
                }
            })
            put("tags", JSONArray().apply {
                tags.forEach { t ->
                    put(JSONObject().apply {
                        put("name", t.name)
                        put("group", t.groupName)
                        put("color", t.colorArgb)
                    })
                }
            })
            put("trackTags", JSONArray().apply {
                trackTags.forEach { ref ->
                    val name = tagNameById[ref.tagId] ?: return@forEach
                    put(JSONObject().apply {
                        put("fp", ref.fingerprint)
                        put("tag", name)
                    })
                }
            })
            put("moods", JSONArray().apply {
                moods.forEach { m ->
                    put(JSONObject().apply {
                        put("name", m.name)
                        put("icon", m.iconKey)
                        put("color", m.colorArgb)
                        put("builtIn", m.isBuiltIn)
                    })
                }
            })
            put("trackMoods", JSONArray().apply {
                trackMoods.forEach { ref ->
                    val name = moodNameById[ref.moodId] ?: return@forEach
                    put(JSONObject().apply {
                        put("fp", ref.fingerprint)
                        put("mood", name)
                        put("intensity", ref.intensity)
                    })
                }
            })
            put("bookmarks", JSONArray().apply {
                bookmarks.forEach { b ->
                    put(JSONObject().apply {
                        put("fp", b.fingerprint)
                        put("pos", b.positionMs)
                        put("note", b.note)
                        put("created", b.createdAtMs)
                    })
                }
            })
            put("notes", JSONArray().apply {
                notes.forEach { n ->
                    put(JSONObject().apply {
                        put("type", n.targetType)
                        put("key", n.targetKey)
                        put("body", n.body)
                        n.timestampMs?.let { put("ts", it) }
                        n.photoUri?.takeIf { it.isNotBlank() }?.let { put("photoUri", it) }
                        put("created", n.createdAtMs)
                    })
                }
            })
            put("playlists", JSONArray().apply {
                val grouped = plTracks.groupBy { it.playlistId }
                playlists.forEach { pl ->
                    put(JSONObject().apply {
                        put("name", pl.name)
                        put("desc", pl.description)
                        put("smart", pl.isSmart)
                        pl.smartRuleJson?.let { put("rule", it) }
                        put("pinned", pl.isPinned)
                        put("tracks", JSONArray().apply {
                            grouped[pl.id].orEmpty().sortedBy { it.position }.forEach { ref ->
                                put(ref.fingerprint)
                            }
                        })
                    })
                }
            })
            put("eqPresets", JSONArray().apply {
                eqPresets.forEach { eq ->
                    put(JSONObject().apply {
                        put("name", eq.name)
                        put("json", eq.presetJson)
                        put("assignType", eq.assignType)
                        put("assignKey", eq.assignKey)
                    })
                }
            })
            put("lyrics", JSONArray().apply {
                lyrics.forEach { ly ->
                    put(JSONObject().apply {
                        put("fp", ly.fingerprint)
                        put("lrc", ly.lrcContent)
                        put("trans", ly.translationContent)
                        put("trlit", ly.transliterationContent)
                        put("offset", ly.offsetMs)
                        put("rtl", ly.isRtl)
                    })
                }
            })
            put("events", JSONArray().apply {
                events.forEach { ev ->
                    put(JSONObject().apply {
                        put("fp", ev.fingerprint)
                        put("title", ev.title)
                        put("artist", ev.artist)
                        put("album", ev.album)
                        put("genre", ev.genre)
                        put("fmt", ev.formatExtension)
                        put("dur", ev.durationPlayedMs)
                        put("at", ev.playedAtMs)
                    })
                }
            })
            put("savedAbLoops", JSONArray().apply {
                abLoops.forEach { lp ->
                    put(JSONObject().apply {
                        put("fp", lp.fingerprint)
                        put("label", lp.label)
                        put("startMs", lp.startMs)
                        put("endMs", lp.endMs)
                        put("speed", lp.speed.toDouble())
                        put("created", lp.createdAtMs)
                    })
                }
            })
            put("listCustomOrder", JSONArray().apply {
                customOrders.forEach { co ->
                    put(JSONObject().apply {
                        put("listKey", co.listKey)
                        put("itemKey", co.itemKey)
                        put("pos", co.position)
                    })
                }
            })
            put("listPlaybackMemory", JSONArray().apply {
                listMemories.forEach { lm ->
                    put(JSONObject().apply {
                        put("contextKey", lm.contextKey)
                        put("fp", lm.songFingerprint)
                        put("pos", lm.positionMs)
                        put("updated", lm.updatedAtMs)
                    })
                }
            })
        }.toString(2)
    }

    fun preview(rawJson: String): BackupPreview? = runCatching {
        val o = JSONObject(rawJson)
        val appId = o.optString("app")
        if (appId != "sonata" && appId != "Sonata" && appId != "Sonora") return null
        BackupPreview(
            schemaVersion = o.optInt("schemaVersion", 1),
            createdAtMs = o.optLong("createdAtMs", 0L),
            ratingsCount = o.optJSONArray("personal")?.length() ?: 0,
            tagsCount = o.optJSONArray("tags")?.length() ?: 0,
            notesCount = o.optJSONArray("notes")?.length() ?: 0,
            playlistsCount = o.optJSONArray("playlists")?.length() ?: 0,
            eqPresetsCount = o.optJSONArray("eqPresets")?.length() ?: 0,
            lyricsCount = o.optJSONArray("lyrics")?.length() ?: 0,
            playEventsCount = o.optJSONArray("events")?.length() ?: 0,
            hasTheme = o.has("theme"),
            abLoopsCount = o.optJSONArray("savedAbLoops")?.length() ?: 0,
            customOrdersCount = o.optJSONArray("listCustomOrder")?.length() ?: 0,
            listMemoriesCount = o.optJSONArray("listPlaybackMemory")?.length() ?: 0
        )
    }.getOrNull()

    suspend fun restore(rawJson: String, database: SonoraDatabase): ThemeConfig? = withContext(Dispatchers.IO) {
        val o = JSONObject(rawJson)
        val pArr = o.optJSONArray("personal") ?: JSONArray()
        for (i in 0 until pArr.length()) {
            val item = pArr.optJSONObject(i) ?: continue
            val fp = item.optString("fp")
            if (fp.isBlank()) continue
            database.personalStateDao().upsert(
                TrackPersonalStateEntity(
                    fingerprint = fp,
                    ratingHalfStars = item.optInt("rating", 0),
                    isFavorite = item.optBoolean("fav", false),
                    playCount = item.optInt("plays", 0),
                    skipCount = item.optInt("skips", 0),
                    lastPlayedAtMs = item.optLong("lastPlayedAt", 0L).takeIf { it > 0L },
                    lastPositionMs = item.optLong("lastPos", 0L),
                    perTrackSpeed = item.optDouble("speed", 1.0).toFloat(),
                    perTrackVolumeOffsetDb = item.optDouble("volDb", 0.0).toFloat(),
                    trimStartMs = item.optLong("trimStart", 0L),
                    trimEndMs = item.optLong("trimEnd", 0L)
                )
            )
        }
        val tArr = o.optJSONArray("tags") ?: JSONArray()
        for (i in 0 until tArr.length()) {
            val item = tArr.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            if (name.isEmpty()) continue
            database.tagAndMoodDao().insertTag(
                TagEntity(
                    name = name,
                    groupName = item.optString("group", "General"),
                    colorArgb = item.optLong("color", 0xFFFF9B66)
                )
            )
        }
        val tagIdByName = database.tagAndMoodDao().observeTags().first().associateBy({ it.name.lowercase() }, { it.id })
        val ttArr = o.optJSONArray("trackTags") ?: JSONArray()
        for (i in 0 until ttArr.length()) {
            val item = ttArr.optJSONObject(i) ?: continue
            val fp = item.optString("fp")
            val tagId = tagIdByName[item.optString("tag").lowercase()] ?: continue
            if (fp.isBlank()) continue
            database.phaseDao().insertTrackTag(TrackTagCrossRef(fp, tagId))
        }
        val mArr = o.optJSONArray("moods") ?: JSONArray()
        val existingMoods = database.tagAndMoodDao().observeMoods().first().mapTo(HashSet()) { it.name.lowercase() }
        for (i in 0 until mArr.length()) {
            val item = mArr.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            if (name.isEmpty() || name.lowercase() in existingMoods) continue
            database.phaseDao().insertMood(
                MoodEntity(
                    name = name,
                    iconKey = item.optString("icon", "bolt"),
                    colorArgb = item.optLong("color", 0xFFFF9B66),
                    isBuiltIn = item.optBoolean("builtIn", false)
                )
            )
        }
        val moodIdByName = database.tagAndMoodDao().observeMoods().first().associateBy({ it.name.lowercase() }, { it.id })
        val tmArr = o.optJSONArray("trackMoods") ?: JSONArray()
        for (i in 0 until tmArr.length()) {
            val item = tmArr.optJSONObject(i) ?: continue
            val fp = item.optString("fp")
            val moodId = moodIdByName[item.optString("mood").lowercase()] ?: continue
            if (fp.isBlank()) continue
            database.phaseDao().upsertTrackMood(
                TrackMoodCrossRef(fp, moodId, item.optInt("intensity", 75))
            )
        }
        val bmArr = o.optJSONArray("bookmarks") ?: JSONArray()
        for (i in 0 until bmArr.length()) {
            val item = bmArr.optJSONObject(i) ?: continue
            val fp = item.optString("fp")
            if (fp.isBlank()) continue
            database.phaseDao().insertBookmark(
                BookmarkEntity(
                    fingerprint = fp,
                    positionMs = item.optLong("pos", 0L),
                    note = item.optString("note", "Bookmark"),
                    createdAtMs = item.optLong("created", System.currentTimeMillis())
                )
            )
        }
        val nArr = o.optJSONArray("notes") ?: JSONArray()
        for (i in 0 until nArr.length()) {
            val item = nArr.optJSONObject(i) ?: continue
            database.phaseDao().insertNote(
                NoteEntity(
                    targetType = item.optString("type", "track"),
                    targetKey = item.optString("key"),
                    body = item.optString("body"),
                    timestampMs = if (item.has("ts")) item.optLong("ts") else null,
                    createdAtMs = item.optLong("created", System.currentTimeMillis()),
                    photoUri = item.optString("photoUri").takeIf { it.isNotBlank() }
                )
            )
        }
        val plArr = o.optJSONArray("playlists") ?: JSONArray()
        for (i in 0 until plArr.length()) {
            val item = plArr.optJSONObject(i) ?: continue
            val id = database.playlistDao().insertPlaylist(
                PlaylistEntity(
                    name = item.optString("name", "Imported"),
                    description = item.optString("desc", ""),
                    isSmart = item.optBoolean("smart", false),
                    smartRuleJson = if (item.has("rule")) item.optString("rule") else null,
                    isPinned = item.optBoolean("pinned", false)
                )
            )
            val refs = item.optJSONArray("tracks") ?: JSONArray()
            val list = buildList {
                for (j in 0 until refs.length()) {
                    add(PlaylistTrackCrossRef(id, j, refs.optString(j)))
                }
            }
            if (list.isNotEmpty()) database.phaseDao().insertPlaylistTracks(list)
        }
        val eqArr = o.optJSONArray("eqPresets") ?: JSONArray()
        for (i in 0 until eqArr.length()) {
            val item = eqArr.optJSONObject(i) ?: continue
            database.phaseDao().upsertEqPreset(
                EqPresetEntity(
                    name = item.optString("name", "Preset"),
                    presetJson = item.optString("json", "{}"),
                    assignType = item.optString("assignType", "none"),
                    assignKey = item.optString("assignKey", "")
                )
            )
        }
        val lyArr = o.optJSONArray("lyrics") ?: JSONArray()
        for (i in 0 until lyArr.length()) {
            val item = lyArr.optJSONObject(i) ?: continue
            database.phaseDao().upsertLyrics(
                LyricsEntity(
                    fingerprint = item.optString("fp"),
                    lrcContent = item.optString("lrc"),
                    translationContent = item.optString("trans"),
                    transliterationContent = item.optString("trlit"),
                    offsetMs = item.optLong("offset", 0L),
                    isRtl = item.optBoolean("rtl", false)
                )
            )
        }
        val evArr = o.optJSONArray("events") ?: JSONArray()
        for (i in 0 until evArr.length()) {
            val item = evArr.optJSONObject(i) ?: continue
            database.phaseDao().insertPlayEvent(
                PlayEventEntity(
                    fingerprint = item.optString("fp"),
                    title = item.optString("title"),
                    artist = item.optString("artist"),
                    album = item.optString("album"),
                    genre = item.optString("genre"),
                    formatExtension = item.optString("fmt"),
                    durationPlayedMs = item.optLong("dur", 0L),
                    playedAtMs = item.optLong("at", System.currentTimeMillis())
                )
            )
        }
        val abArr = o.optJSONArray("savedAbLoops") ?: JSONArray()
        for (i in 0 until abArr.length()) {
            val item = abArr.optJSONObject(i) ?: continue
            val fp = item.optString("fp")
            if (fp.isBlank()) continue
            database.v7FeaturesDao().insertAbLoop(
                SavedAbLoopEntity(
                    fingerprint = fp,
                    label = item.optString("label", "Loop"),
                    startMs = item.optLong("startMs", 0L),
                    endMs = item.optLong("endMs", 0L),
                    speed = item.optDouble("speed", 1.0).toFloat().coerceIn(0.25f, 3.0f),
                    createdAtMs = item.optLong("created", System.currentTimeMillis())
                )
            )
        }
        val coArr = o.optJSONArray("listCustomOrder") ?: JSONArray()
        val coItems = buildList {
            for (i in 0 until coArr.length()) {
                val item = coArr.optJSONObject(i) ?: continue
                val listKey = item.optString("listKey")
                val itemKey = item.optString("itemKey")
                if (listKey.isNotBlank() && itemKey.isNotBlank()) {
                    add(ListCustomOrderEntity(listKey = listKey, itemKey = itemKey, position = item.optInt("pos", i)))
                }
            }
        }
        if (coItems.isNotEmpty()) database.v7FeaturesDao().upsertCustomOrder(coItems)
        val lmArr = o.optJSONArray("listPlaybackMemory") ?: JSONArray()
        for (i in 0 until lmArr.length()) {
            val item = lmArr.optJSONObject(i) ?: continue
            val ctxKey = item.optString("contextKey")
            val fp = item.optString("fp")
            if (ctxKey.isNotBlank() && fp.isNotBlank()) {
                database.v7FeaturesDao().upsertListMemory(
                    ListPlaybackMemoryEntity(
                        contextKey = ctxKey,
                        songFingerprint = fp,
                        positionMs = item.optLong("pos", 0L),
                        updatedAtMs = item.optLong("updated", System.currentTimeMillis())
                    )
                )
            }
        }
        o.optJSONObject("theme")?.let { ThemeConfig.fromJson(it.toString()) }
    }

    fun parseAppSettings(rawJson: String): BackupAppSettings? = runCatching {
        BackupAppSettings.fromJson(JSONObject(rawJson).optJSONObject("appSettings"))
    }.getOrNull()
}
