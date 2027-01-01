package com.example.core.library.playlists

import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.TrackTagCrossRef
import com.example.core.library.data.db.MoodEntity
import org.json.JSONArray
import org.json.JSONObject

enum class RuleOperator(val id: String, val label: String) {
    AND("and", "ALL (AND)"),
    OR("or", "ANY (OR)"),
    NOT("not", "NONE (NOT)")
}

enum class RuleField(val id: String, val label: String) {
    TITLE("title", "Title"),
    ARTIST("artist", "Artist"),
    ALBUM("album", "Album"),
    GENRE("genre", "Genre"),
    FORMAT("format", "Format"),
    FOLDER("folder", "Folder"),
    YEAR("year", "Year"),
    DURATION_SEC("duration_sec", "Duration (s)"),
    RATING("rating", "Rating (0–5)"),
    FAVORITE("favorite", "Favorite"),
    PLAY_COUNT("play_count", "Play count"),
    SKIP_COUNT("skip_count", "Skip count"),
    MOOD("mood", "Mood"),
    TAG("tag", "Tag"),
    NOTE("note", "Note text"),
    ADDED_DAYS_AGO("added_days_ago", "Added (days ago)"),
    LAST_PLAYED_DAYS_AGO("last_played_days_ago", "Last played (days ago)")
}

enum class RuleComparison(val id: String, val label: String) {
    CONTAINS("contains", "contains"),
    EQUALS("equals", "equals"),
    GREATER("gt", ">"),
    LESS("lt", "<"),
    IS_TRUE("is_true", "is true"),
    IS_FALSE("is_false", "is false")
}

data class SmartRuleCondition(
    val field: RuleField,
    val comparison: RuleComparison,
    val value: String = ""
)

data class SmartRuleGroup(
    val operator: RuleOperator = RuleOperator.AND,
    val conditions: List<SmartRuleCondition> = emptyList(),
    val subgroups: List<SmartRuleGroup> = emptyList()
)

data class SmartPlaylistSpec(
    val root: SmartRuleGroup = SmartRuleGroup(),
    val sortBy: String = "title", // title, artist, added_desc, plays_desc, rating_desc, duration_asc
    val limit: Int = 100
) {
    fun toJson(): String = JSONObject().apply {
        put("sortBy", sortBy)
        put("limit", limit)
        put("root", groupToJson(root))
    }.toString()

    companion object {
        private fun groupToJson(g: SmartRuleGroup): JSONObject = JSONObject().apply {
            put("op", g.operator.id)
            put("conds", JSONArray().apply {
                g.conditions.forEach { c ->
                    put(JSONObject().apply {
                        put("field", c.field.id)
                        put("cmp", c.comparison.id)
                        put("val", c.value)
                    })
                }
            })
            put("groups", JSONArray().apply {
                g.subgroups.forEach { put(groupToJson(it)) }
            })
        }

        fun fromJson(raw: String?): SmartPlaylistSpec {
            if (raw.isNullOrBlank()) return SmartPlaylistSpec()
            return runCatching {
                val o = JSONObject(raw)
                SmartPlaylistSpec(
                    root = parseGroup(o.optJSONObject("root") ?: JSONObject()),
                    sortBy = o.optString("sortBy", "title"),
                    limit = o.optInt("limit", 100).coerceIn(1, 5000)
                )
            }.getOrDefault(SmartPlaylistSpec())
        }

        private fun parseGroup(o: JSONObject): SmartRuleGroup {
            val op = RuleOperator.entries.firstOrNull { it.id == o.optString("op") } ?: RuleOperator.AND
            val conds = buildList {
                val arr = o.optJSONArray("conds") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val c = arr.optJSONObject(i) ?: continue
                    val field = RuleField.entries.firstOrNull { it.id == c.optString("field") } ?: continue
                    val cmp = RuleComparison.entries.firstOrNull { it.id == c.optString("cmp") } ?: RuleComparison.CONTAINS
                    add(SmartRuleCondition(field, cmp, c.optString("val", "")))
                }
            }
            val subs = buildList {
                val arr = o.optJSONArray("groups") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(parseGroup(it)) }
                }
            }
            return SmartRuleGroup(op, conds, subs)
        }
    }
}

data class SmartEvalContext(
    val personalByFp: Map<String, TrackPersonalStateEntity>,
    val tagNamesByFp: Map<String, Set<String>>,
    val moodNamesByFp: Map<String, Set<String>>,
    val notesByFp: Map<String, String>,
    val nowMs: Long = System.currentTimeMillis()
) {
    companion object {
        fun build(
            personal: List<TrackPersonalStateEntity>,
            tags: List<TagEntity>,
            trackTags: List<TrackTagCrossRef>,
            moods: List<MoodEntity>,
            trackMoods: List<TrackMoodCrossRef>,
            notes: List<NoteEntity>,
            nowMs: Long = System.currentTimeMillis()
        ): SmartEvalContext {
            val tagLookup = tags.associateBy { it.id }
            val moodLookup = moods.associateBy { it.id }
            val tagNames = trackTags.groupBy { it.fingerprint }
                .mapValues { e -> e.value.mapNotNull { tagLookup[it.tagId]?.name?.lowercase() }.toSet() }
            val moodNames = trackMoods.groupBy { it.fingerprint }
                .mapValues { e -> e.value.mapNotNull { moodLookup[it.moodId]?.name?.lowercase() }.toSet() }
            val noteText = notes.filter { it.targetType == "track" }
                .groupBy { it.targetKey }
                .mapValues { e -> e.value.joinToString(" ") { it.body }.lowercase() }
            return SmartEvalContext(
                personalByFp = personal.associateBy { it.fingerprint },
                tagNamesByFp = tagNames,
                moodNamesByFp = moodNames,
                notesByFp = noteText,
                nowMs = nowMs
            )
        }
    }
}

/**
 * Recursive smart-playlist rule evaluator supporting nested AND / OR / NOT groups.
 */
object SmartPlaylistEngine {

    const val DAY_MS = 86_400_000L
    const val MIN_MIX_TRACKS = 8
    const val MIN_MOST_PLAYED_TRACKS = 10
    const val FORGOTTEN_MIN_PLAYS = 3
    const val FORGOTTEN_MIN_DAYS_UNPLAYED = 60L
    const val FORGOTTEN_MIN_APP_DAYS = 30L
    const val NEVER_PLAYED_MIN_APP_DAYS = 7L
    const val RECENTLY_ADDED_MAX_DAYS = 30L
    const val SURPRISE_MIX_SIZE = 40
    const val DEEP_CUTS_MIX_SIZE = 35

    data class HomeMix(
        val id: String,
        val title: String,
        val subtitle: String,
        val tracks: List<TrackEntity>,
        val isDailyRandom: Boolean,
        val iconKey: String
    )

    fun builtInPresets(): List<Pair<String, SmartPlaylistSpec>> = listOf(
        "Recently Added" to SmartPlaylistSpec(
            root = SmartRuleGroup(RuleOperator.AND, listOf(SmartRuleCondition(RuleField.ADDED_DAYS_AGO, RuleComparison.LESS, "31"))),
            sortBy = "added_desc",
            limit = 50
        ),
        "Most Played" to SmartPlaylistSpec(
            root = SmartRuleGroup(RuleOperator.AND, listOf(SmartRuleCondition(RuleField.PLAY_COUNT, RuleComparison.GREATER, "1"))),
            sortBy = "plays_desc",
            limit = 50
        ),
        "Forgotten Favorites" to SmartPlaylistSpec(
            root = SmartRuleGroup(
                RuleOperator.AND,
                listOf(
                    SmartRuleCondition(RuleField.FAVORITE, RuleComparison.IS_TRUE),
                    SmartRuleCondition(RuleField.PLAY_COUNT, RuleComparison.GREATER, "2"),
                    SmartRuleCondition(RuleField.LAST_PLAYED_DAYS_AGO, RuleComparison.GREATER, "60")
                )
            ),
            sortBy = "rating_desc",
            limit = 50
        ),
        "Never Played" to SmartPlaylistSpec(
            root = SmartRuleGroup(RuleOperator.AND, listOf(SmartRuleCondition(RuleField.PLAY_COUNT, RuleComparison.EQUALS, "0"))),
            sortBy = "added_desc",
            limit = 100
        ),
        "Short on Time" to SmartPlaylistSpec(
            root = SmartRuleGroup(RuleOperator.AND, listOf(SmartRuleCondition(RuleField.DURATION_SEC, RuleComparison.LESS, "180"))),
            sortBy = "duration_asc",
            limit = 50
        )
    )

    /**
     * Builds Home smart mixes enforcing every Task 11 qualification rule:
     * - Qualified personal mixes stay hidden until their rule qualifies AND has >= 8 songs.
     * - Daily random mixes (Surprise, Deep Cuts, Artist Spotlight, Time Machine) appear from day one
     *   and stay stable for the calendar day until [reshuffleSeed] changes.
     */
    fun buildHomeMixes(
        tracks: List<TrackEntity>,
        personalStates: Map<String, TrackPersonalStateEntity>,
        moods: List<MoodEntity>,
        trackMoods: List<TrackMoodCrossRef>,
        tags: List<TagEntity>,
        trackTags: List<TrackTagCrossRef>,
        firstLaunchEpochMs: Long,
        initialImportCutoffSec: Long,
        nowMs: Long = System.currentTimeMillis(),
        epochDay: Long = nowMs / DAY_MS,
        reshuffleSeed: Int = 0
    ): List<HomeMix> {
        if (tracks.isEmpty()) return emptyList()
        val appAgeDays = if (firstLaunchEpochMs > 0L && nowMs >= firstLaunchEpochMs) {
            (nowMs - firstLaunchEpochMs) / DAY_MS
        } else 0L

        val out = mutableListOf<HomeMix>()

        // 1. Forgotten Favorites: favorite, played 3+, not played 60+ days, app used 30+ days
        if (appAgeDays >= FORGOTTEN_MIN_APP_DAYS) {
            val cutoffMs = nowMs - FORGOTTEN_MIN_DAYS_UNPLAYED * DAY_MS
            val forgotten = tracks.filter { t ->
                val st = personalStates[t.fingerprint] ?: return@filter false
                st.isFavorite &&
                    st.playCount >= FORGOTTEN_MIN_PLAYS &&
                    st.lastPlayedAtMs != null &&
                    st.lastPlayedAtMs > 0L &&
                    st.lastPlayedAtMs <= cutoffMs
            }.sortedBy { personalStates[it.fingerprint]?.lastPlayedAtMs ?: Long.MAX_VALUE }
            if (forgotten.size >= MIN_MIX_TRACKS) {
                out.add(
                    HomeMix(
                        id = "forgotten_favorites",
                        title = "Forgotten favorites",
                        subtitle = "Favorites played 3+ times, unplayed 60+ days",
                        tracks = forgotten.take(50),
                        isDailyRandom = false,
                        iconKey = "history"
                    )
                )
            }
        }

        // 2. Most Played: 10+ songs with 2+ plays
        val mostPlayed = tracks.filter { (personalStates[it.fingerprint]?.playCount ?: 0) >= 2 }
            .sortedByDescending { personalStates[it.fingerprint]?.playCount ?: 0 }
        if (mostPlayed.size >= MIN_MOST_PLAYED_TRACKS) {
            out.add(
                HomeMix(
                    id = "most_played",
                    title = "Most played",
                    subtitle = "${mostPlayed.size} songs played 2+ times",
                    tracks = mostPlayed.take(50),
                    isDailyRandom = false,
                    iconKey = "trending"
                )
            )
        }

        // 3. Recently Added: added last 30 days AND strictly after initial library import
        if (initialImportCutoffSec > 0L) {
            val minEpochSec = (nowMs - RECENTLY_ADDED_MAX_DAYS * DAY_MS) / 1000L
            val recent = tracks.filter { t ->
                t.dateAddedEpochSec > initialImportCutoffSec && t.dateAddedEpochSec >= minEpochSec
            }.sortedByDescending { it.dateAddedEpochSec }
            if (recent.size >= MIN_MIX_TRACKS) {
                out.add(
                    HomeMix(
                        id = "recently_added",
                        title = "Recently added",
                        subtitle = "Added in the last 30 days after initial import",
                        tracks = recent.take(50),
                        isDailyRandom = false,
                        iconKey = "new"
                    )
                )
            }
        }

        // 4. Never Played: after 7 days of use
        if (appAgeDays >= NEVER_PLAYED_MIN_APP_DAYS) {
            val neverPlayed = tracks.filter { (personalStates[it.fingerprint]?.playCount ?: 0) == 0 }
                .sortedByDescending { it.dateAddedEpochSec }
            if (neverPlayed.size >= MIN_MIX_TRACKS) {
                out.add(
                    HomeMix(
                        id = "never_played",
                        title = "Never played",
                        subtitle = "Unplayed songs (unlocked after 7 days)",
                        tracks = neverPlayed.take(60),
                        isDailyRandom = false,
                        iconKey = "explore"
                    )
                )
            }
        }

        // 5. Short on Time: available from start
        val shortSongs = tracks.filter { it.durationMs in 1L until 180_000L }
            .sortedBy { it.durationMs }
        if (shortSongs.size >= MIN_MIX_TRACKS) {
            out.add(
                HomeMix(
                    id = "short_on_time",
                    title = "Short on time",
                    subtitle = "Songs under 3 minutes",
                    tracks = shortSongs.take(50),
                    isDailyRandom = false,
                    iconKey = "timer"
                )
            )
        }

        // 6. Mood mixes: only moods user put on 8+ songs
        val byFp = tracks.associateBy { it.fingerprint }
        val moodCounts = trackMoods.groupBy { it.moodId }
        moods.forEach { mood ->
            val matched = moodCounts[mood.id].orEmpty()
                .mapNotNull { byFp[it.fingerprint] }
                .distinctBy { it.fingerprint }
            if (matched.size >= MIN_MIX_TRACKS) {
                out.add(
                    HomeMix(
                        id = "mood_${mood.id}",
                        title = "${mood.name} mix",
                        subtitle = "${matched.size} songs in ${mood.name} mood",
                        tracks = matched,
                        isDailyRandom = false,
                        iconKey = "mood"
                    )
                )
            }
        }

        // 7. Tag mixes: only tags user put on 8+ songs
        val tagCounts = trackTags.groupBy { it.tagId }
        tags.forEach { tag ->
            val matched = tagCounts[tag.id].orEmpty()
                .mapNotNull { byFp[it.fingerprint] }
                .distinctBy { it.fingerprint }
            if (matched.size >= MIN_MIX_TRACKS) {
                out.add(
                    HomeMix(
                        id = "tag_${tag.id}",
                        title = "#${tag.name}",
                        subtitle = "${matched.size} songs tagged ${tag.name}",
                        tracks = matched,
                        isDailyRandom = false,
                        iconKey = "tag"
                    )
                )
            }
        }

        // Daily-stable random mixes from day one
        val baseSeed = epochDay * 1_000_003L + reshuffleSeed.toLong() * 7_919L

        // Surprise Mix (40 songs)
        if (tracks.size >= MIN_MIX_TRACKS) {
            val surprise = tracks.shuffled(kotlin.random.Random(baseSeed + 11L)).take(SURPRISE_MIX_SIZE)
            out.add(
                HomeMix(
                    id = "surprise_mix",
                    title = "Surprise mix",
                    subtitle = "${surprise.size} songs picked for today",
                    tracks = surprise,
                    isDailyRandom = true,
                    iconKey = "shuffle"
                )
            )
        }

        // Deep Cuts (least played)
        if (tracks.size >= MIN_MIX_TRACKS) {
            val shuffled = tracks.shuffled(kotlin.random.Random(baseSeed + 23L))
            val deepCuts = shuffled.sortedBy { personalStates[it.fingerprint]?.playCount ?: 0 }
                .take(DEEP_CUTS_MIX_SIZE)
            out.add(
                HomeMix(
                    id = "deep_cuts",
                    title = "Deep cuts",
                    subtitle = "Least-played tracks in your library",
                    tracks = deepCuts,
                    isDailyRandom = true,
                    iconKey = "deep"
                )
            )
        }

        // Artist Spotlight (one artist, prefers >= 8 songs)
        val byArtist = tracks.filter { it.artist.isNotBlank() }
            .groupBy { it.artist.trim() }
        val eligibleArtists = byArtist.entries
            .filter { it.value.size >= MIN_MIX_TRACKS }
            .sortedBy { it.key.lowercase() }
            .ifEmpty {
                byArtist.entries.filter { it.value.size >= 3 }.sortedBy { it.key.lowercase() }
            }
        if (eligibleArtists.isNotEmpty()) {
            val pickIdx = kotlin.random.Random(baseSeed + 37L).nextInt(eligibleArtists.size)
            val chosen = eligibleArtists[pickIdx]
            out.add(
                HomeMix(
                    id = "artist_spotlight",
                    title = "Artist spotlight",
                    subtitle = "Today: ${chosen.key} (${chosen.value.size} songs)",
                    tracks = chosen.value.shuffled(kotlin.random.Random(baseSeed + 41L)),
                    isDailyRandom = true,
                    iconKey = "artist"
                )
            )
        }

        // Time Machine (one decade if valid years exist)
        val byDecade = tracks.mapNotNull { t ->
            val y = t.year
            if (y != null && y in 1900..2100) ((y / 10) * 10) to t else null
        }.groupBy({ it.first }, { it.second })
        val eligibleDecades = byDecade.entries
            .filter { it.value.size >= MIN_MIX_TRACKS }
            .sortedBy { it.key }
        if (eligibleDecades.isNotEmpty()) {
            val pickIdx = kotlin.random.Random(baseSeed + 53L).nextInt(eligibleDecades.size)
            val chosen = eligibleDecades[pickIdx]
            out.add(
                HomeMix(
                    id = "time_machine",
                    title = "Time machine: ${chosen.key}s",
                    subtitle = "${chosen.value.size} songs from the ${chosen.key}s",
                    tracks = chosen.value.shuffled(kotlin.random.Random(baseSeed + 59L)),
                    isDailyRandom = true,
                    iconKey = "time"
                )
            )
        }

        // 8 new mixes (Part 1, Phase 5.2)
        // 1. Long journeys (6+ minutes)
        val longJourneys = tracks.filter { it.durationMs >= 360_000L }
            .sortedByDescending { it.durationMs }
        if (longJourneys.size >= MIN_MIX_TRACKS) {
            out.add(
                HomeMix(
                    id = "long_journeys",
                    title = "Long journeys",
                    subtitle = "Tracks 6 minutes or longer",
                    tracks = longJourneys.take(50),
                    isDailyRandom = false,
                    iconKey = "long"
                )
            )
        }

        // 2. Back in rotation (played before, resting 14+ days)
        val restingCutoffMs = nowMs - 14L * DAY_MS
        val backInRotation = tracks.filter { t ->
            val st = personalStates[t.fingerprint] ?: return@filter false
            st.playCount >= 1 && st.lastPlayedAtMs != null && st.lastPlayedAtMs > 0L && st.lastPlayedAtMs <= restingCutoffMs
        }.sortedWith(
            compareByDescending<TrackEntity> { personalStates[it.fingerprint]?.playCount ?: 0 }
                .thenBy { personalStates[it.fingerprint]?.lastPlayedAtMs ?: Long.MAX_VALUE }
        )
        if (backInRotation.size >= MIN_MIX_TRACKS) {
            out.add(
                HomeMix(
                    id = "back_in_rotation",
                    title = "Back in rotation",
                    subtitle = "Previously played songs ready for a return",
                    tracks = backInRotation.take(50),
                    isDailyRandom = false,
                    iconKey = "rotation"
                )
            )
        }

        // 3. Second chance (skipped before)
        val secondChance = tracks.filter { (personalStates[it.fingerprint]?.skipCount ?: 0) >= 1 }
            .sortedWith(
                compareByDescending<TrackEntity> { personalStates[it.fingerprint]?.skipCount ?: 0 }
                    .thenBy { personalStates[it.fingerprint]?.playCount ?: 0 }
            )
        if (secondChance.size >= MIN_MIX_TRACKS) {
            out.add(
                HomeMix(
                    id = "second_chance",
                    title = "Second chance",
                    subtitle = "Skipped songs worth another listen",
                    tracks = secondChance.take(50),
                    isDailyRandom = false,
                    iconKey = "second_chance"
                )
            )
        }

        // 4. Album openers (track #1)
        val albumOpeners = tracks.filter { it.trackNumber == 1 }
        if (albumOpeners.size >= MIN_MIX_TRACKS) {
            out.add(
                HomeMix(
                    id = "album_openers",
                    title = "Album openers",
                    subtitle = "Track 1 from albums across your library",
                    tracks = albumOpeners.shuffled(kotlin.random.Random(baseSeed + 71L)).take(50),
                    isDailyRandom = true,
                    iconKey = "openers"
                )
            )
        }

        // 5. One per artist
        val distinctArtistTracks = tracks.filter { it.artist.isNotBlank() }
            .groupBy { it.artist.trim().lowercase() }
            .toSortedMap()
            .values
            .mapIndexed { idx, list ->
                list[kotlin.random.Random(baseSeed + 83L + idx).nextInt(list.size)]
            }
        if (distinctArtistTracks.size >= MIN_MIX_TRACKS) {
            out.add(
                HomeMix(
                    id = "one_per_artist",
                    title = "One per artist",
                    subtitle = "A single song from each artist",
                    tracks = distinctArtistTracks.shuffled(kotlin.random.Random(baseSeed + 89L)).take(SURPRISE_MIX_SIZE),
                    isDailyRandom = true,
                    iconKey = "one_per_artist"
                )
            )
        }

        // 6. Top rated (4+ stars, ratingHalfStars >= 8)
        val topRated = tracks.filter { (personalStates[it.fingerprint]?.ratingHalfStars ?: 0) >= 8 }
            .sortedWith(
                compareByDescending<TrackEntity> { personalStates[it.fingerprint]?.ratingHalfStars ?: 0 }
                    .thenByDescending { personalStates[it.fingerprint]?.playCount ?: 0 }
            )
        if (topRated.size >= MIN_MIX_TRACKS) {
            out.add(
                HomeMix(
                    id = "top_rated",
                    title = "Top rated",
                    subtitle = "Your 4 and 5 star favorites",
                    tracks = topRated.take(50),
                    isDailyRandom = false,
                    iconKey = "star"
                )
            )
        }

        // 7. Fresh and unheard (added last 30 days & 0 plays)
        val recentCutoffSec = (nowMs - RECENTLY_ADDED_MAX_DAYS * DAY_MS) / 1000L
        val freshUnheard = tracks.filter { t ->
            t.dateAddedEpochSec >= recentCutoffSec &&
                (personalStates[t.fingerprint]?.playCount ?: 0) == 0
        }.sortedByDescending { it.dateAddedEpochSec }
        if (freshUnheard.size >= MIN_MIX_TRACKS) {
            out.add(
                HomeMix(
                    id = "fresh_and_unheard",
                    title = "Fresh and unheard",
                    subtitle = "Added recently and not yet played",
                    tracks = freshUnheard.take(50),
                    isDailyRandom = false,
                    iconKey = "fresh"
                )
            )
        }

        // 8. Night owl (calm/night genres/moods/tags or played between 22:00–04:59)
        val nightKeywords = setOf(
            "chill", "calm", "night", "ambient", "sleep", "acoustic", "jazz",
            "lofi", "lo-fi", "piano", "classical", "slow", "ballad", "soft", "dream"
        )
        val moodNameById = moods.associate { it.id to it.name.lowercase() }
        val tagNameById = tags.associate { it.id to it.name.lowercase() }
        val nightMoodFps = trackMoods.filter { ref ->
            val name = moodNameById[ref.moodId].orEmpty()
            nightKeywords.any { name.contains(it) }
        }.mapTo(HashSet()) { it.fingerprint }
        val nightTagFps = trackTags.filter { ref ->
            val name = tagNameById[ref.tagId].orEmpty()
            nightKeywords.any { name.contains(it) }
        }.mapTo(HashSet()) { it.fingerprint }
        val cal = java.util.Calendar.getInstance()
        val nightOwl = tracks.filter { t ->
            val genreLower = t.genre.lowercase()
            val matchesKeyword = nightKeywords.any { genreLower.contains(it) } ||
                t.fingerprint in nightMoodFps ||
                t.fingerprint in nightTagFps
            val playedAtNight = personalStates[t.fingerprint]?.lastPlayedAtMs?.let { ms ->
                if (ms <= 0L) false else {
                    cal.timeInMillis = ms
                    val h = cal.get(java.util.Calendar.HOUR_OF_DAY)
                    h >= 22 || h < 5
                }
            } ?: false
            matchesKeyword || playedAtNight
        }
        if (nightOwl.size >= MIN_MIX_TRACKS) {
            out.add(
                HomeMix(
                    id = "night_owl",
                    title = "Night owl",
                    subtitle = "Late-night plays and mellow moods",
                    tracks = nightOwl.shuffled(kotlin.random.Random(baseSeed + 97L)).take(50),
                    isDailyRandom = false,
                    iconKey = "night"
                )
            )
        }

        return out
    }

    fun evaluate(
        tracks: List<TrackEntity>,
        spec: SmartPlaylistSpec,
        ctx: SmartEvalContext
    ): List<TrackEntity> {
        val matched = tracks.filter { evalGroup(it, spec.root, ctx) }
        val sorted = when (spec.sortBy) {
            "artist" -> matched.sortedBy { it.artist.lowercase() }
            "added_desc" -> matched.sortedByDescending { it.dateAddedEpochSec }
            "plays_desc" -> matched.sortedByDescending { ctx.personalByFp[it.fingerprint]?.playCount ?: 0 }
            "rating_desc" -> matched.sortedByDescending { ctx.personalByFp[it.fingerprint]?.ratingHalfStars ?: 0 }
            "duration_asc" -> matched.sortedBy { it.durationMs }
            else -> matched.sortedBy { it.title.lowercase() }
        }
        return sorted.take(spec.limit.coerceIn(1, 5000))
    }

    private fun evalGroup(track: TrackEntity, group: SmartRuleGroup, ctx: SmartEvalContext): Boolean {
        val results = buildList {
            group.conditions.forEach { add(evalCondition(track, it, ctx)) }
            group.subgroups.forEach { add(evalGroup(track, it, ctx)) }
        }
        if (results.isEmpty()) return true
        return when (group.operator) {
            RuleOperator.AND -> results.all { it }
            RuleOperator.OR -> results.any { it }
            RuleOperator.NOT -> results.none { it }
        }
    }

    private fun evalCondition(track: TrackEntity, c: SmartRuleCondition, ctx: SmartEvalContext): Boolean {
        val p = ctx.personalByFp[track.fingerprint]
        val needle = c.value.trim().lowercase()
        val numNeedle = needle.toDoubleOrNull()

        return when (c.field) {
            RuleField.TITLE -> matchString(track.title, c.comparison, needle)
            RuleField.ARTIST -> matchString(track.artist, c.comparison, needle)
            RuleField.ALBUM -> matchString(track.album, c.comparison, needle)
            RuleField.GENRE -> matchString(track.genre, c.comparison, needle)
            RuleField.FORMAT -> matchString(track.formatExtension, c.comparison, needle)
            RuleField.FOLDER -> matchString(track.folderName + " " + track.folderPath, c.comparison, needle)
            RuleField.NOTE -> matchString(ctx.notesByFp[track.fingerprint].orEmpty(), c.comparison, needle)
            RuleField.TAG -> ctx.tagNamesByFp[track.fingerprint].orEmpty().any { matchString(it, c.comparison, needle) }
            RuleField.MOOD -> ctx.moodNamesByFp[track.fingerprint].orEmpty().any { matchString(it, c.comparison, needle) }
            RuleField.FAVORITE -> if (c.comparison == RuleComparison.IS_FALSE) p?.isFavorite != true else p?.isFavorite == true
            RuleField.YEAR -> matchNumber((track.year ?: 0).toDouble(), c.comparison, numNeedle)
            RuleField.DURATION_SEC -> matchNumber(track.durationMs / 1000.0, c.comparison, numNeedle)
            RuleField.RATING -> matchNumber((p?.ratingHalfStars ?: 0) / 2.0, c.comparison, numNeedle)
            RuleField.PLAY_COUNT -> matchNumber((p?.playCount ?: 0).toDouble(), c.comparison, numNeedle)
            RuleField.SKIP_COUNT -> matchNumber((p?.skipCount ?: 0).toDouble(), c.comparison, numNeedle)
            RuleField.ADDED_DAYS_AGO -> {
                val days = if (track.dateAddedEpochSec > 0) ((ctx.nowMs / 1000L) - track.dateAddedEpochSec) / 86_400.0 else 9999.0
                matchNumber(days.coerceAtLeast(0.0), c.comparison, numNeedle)
            }
            RuleField.LAST_PLAYED_DAYS_AGO -> {
                val last = p?.lastPlayedAtMs
                // Never-played songs must NOT match "last played > N days ago" (forgotten favorites bug).
                if (last == null || last <= 0L) return false
                val days = (ctx.nowMs - last) / 86_400_000.0
                matchNumber(days.coerceAtLeast(0.0), c.comparison, numNeedle)
            }
        }
    }

    private fun matchString(value: String, cmp: RuleComparison, needle: String): Boolean {
        val v = value.lowercase()
        return when (cmp) {
            RuleComparison.EQUALS -> v == needle
            else -> needle.isEmpty() || v.contains(needle)
        }
    }

    private fun matchNumber(value: Double, cmp: RuleComparison, needle: Double?): Boolean {
        val target = needle ?: return false
        return when (cmp) {
            RuleComparison.GREATER -> value > target
            RuleComparison.LESS -> value < target
            RuleComparison.EQUALS -> kotlin.math.abs(value - target) < 0.001
            else -> value >= target
        }
    }
}
