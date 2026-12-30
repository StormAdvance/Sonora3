package com.example

import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.TrackTagCrossRef
import com.example.core.library.playlists.RuleComparison
import com.example.core.library.playlists.RuleField
import com.example.core.library.playlists.RuleOperator
import com.example.core.library.playlists.SmartEvalContext
import com.example.core.library.playlists.SmartPlaylistEngine
import com.example.core.library.playlists.SmartPlaylistSpec
import com.example.core.library.playlists.SmartRuleCondition
import com.example.core.library.playlists.SmartRuleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartPlaylistEngineTest {

    private fun track(
        id: Long,
        title: String,
        artist: String,
        format: String,
        durationMs: Long,
        addedSec: Long
    ) = TrackEntity(
        id = id,
        contentUri = "content://audio/$id",
        mediaStoreId = id,
        displayName = "$title.$format",
        title = title,
        artist = artist,
        albumArtist = artist,
        album = "Album",
        albumId = 1L,
        genre = "Jazz",
        composer = "",
        year = 2021,
        trackNumber = id.toInt(),
        discNumber = 1,
        durationMs = durationMs,
        sizeBytes = 10_000_000L,
        mimeType = "audio/$format",
        formatExtension = format,
        bitrateKbps = 900,
        sampleRateHz = 48000,
        bitDepth = 24,
        folderPath = "/Music",
        folderName = "Music",
        filePath = "/Music/$title.$format",
        dateAddedEpochSec = addedSec,
        lastModifiedMs = addedSec * 1000L,
        fingerprint = "fp_$id",
        normalizedSearchText = "$title $artist".lowercase()
    )

    @Test
    fun `nested AND OR NOT rules filter accurately`() {
        val nowMs = 1_700_000_000_000L
        val tracks = listOf(
            track(1, "Oud Calm", "Tariq", "flac", 150_000L, nowMs / 1000L - 86400L),
            track(2, "Loud Rock", "Ziad", "mp3", 220_000L, nowMs / 1000L - 86400L),
            track(3, "Night Jazz", "Layla", "flac", 260_000L, nowMs / 1000L - 86400L)
        )
        val ctx = SmartEvalContext.build(
            personal = listOf(
                TrackPersonalStateEntity(fingerprint = "fp_1", isFavorite = true, ratingHalfStars = 9, playCount = 5),
                TrackPersonalStateEntity(fingerprint = "fp_2", isFavorite = false, ratingHalfStars = 4, playCount = 0),
                TrackPersonalStateEntity(fingerprint = "fp_3", isFavorite = true, ratingHalfStars = 8, playCount = 2)
            ),
            tags = listOf(TagEntity(id = 1, name = "Vinyl", groupName = "Source", colorArgb = 0xFFFFFFFF)),
            trackTags = listOf(TrackTagCrossRef("fp_1", 1)),
            moods = listOf(MoodEntity(id = 1, name = "Calm", iconKey = "spa", colorArgb = 0xFFFFFFFF, isBuiltIn = true)),
            trackMoods = listOf(TrackMoodCrossRef("fp_1", 1, 80)),
            notes = listOf(NoteEntity(id = 1, targetType = "track", targetKey = "fp_3", body = "great trumpet solo")),
            nowMs = nowMs
        )

        val spec = SmartPlaylistSpec(
            root = SmartRuleGroup(
                operator = RuleOperator.AND,
                conditions = listOf(SmartRuleCondition(RuleField.FORMAT, RuleComparison.EQUALS, "flac")),
                subgroups = listOf(
                    SmartRuleGroup(
                        operator = RuleOperator.OR,
                        conditions = listOf(
                            SmartRuleCondition(RuleField.MOOD, RuleComparison.EQUALS, "calm"),
                            SmartRuleCondition(RuleField.NOTE, RuleComparison.CONTAINS, "trumpet")
                        )
                    ),
                    SmartRuleGroup(
                        operator = RuleOperator.NOT,
                        conditions = listOf(SmartRuleCondition(RuleField.TAG, RuleComparison.EQUALS, "vinyl"))
                    )
                )
            ),
            sortBy = "rating_desc",
            limit = 10
        )

        val matched = SmartPlaylistEngine.evaluate(tracks, spec, ctx)
        assertEquals(listOf(3L), matched.map { it.id })
    }

    @Test
    fun `built-in presets execute cleanly`() {
        val presets = SmartPlaylistEngine.builtInPresets()
        assertTrue(presets.size >= 5)
        val nowMs = 1_700_000_000_000L
        val tracks = listOf(track(1, "Short", "A", "flac", 120_000L, nowMs / 1000L - 100L))
        val ctx = SmartEvalContext(emptyMap(), emptyMap(), emptyMap(), emptyMap(), nowMs)
        val shortPreset = presets.first { it.first == "Short on Time" }.second
        assertEquals(1, SmartPlaylistEngine.evaluate(tracks, shortPreset, ctx).size)
    }

    @Test
    fun `never-played favorite does NOT match LAST_PLAYED_DAYS_AGO or Forgotten Favorites`() {
        val nowMs = 1_700_000_000_000L
        val nowSec = nowMs / 1000L
        val tracks = (1..10).map { i -> track(i.toLong(), "Song $i", "Artist", "flac", 200_000L, nowSec - 86_400L) }
        val personal = tracks.associate { t ->
            t.fingerprint to TrackPersonalStateEntity(
                fingerprint = t.fingerprint,
                isFavorite = true,
                playCount = 0,
                lastPlayedAtMs = null
            )
        }
        val ctx = SmartEvalContext(personal, emptyMap(), emptyMap(), emptyMap(), nowMs)
        val forgottenSpec = SmartPlaylistEngine.builtInPresets().first { it.first == "Forgotten Favorites" }.second
        assertEquals(0, SmartPlaylistEngine.evaluate(tracks, forgottenSpec, ctx).size)

        // Fresh install: no Forgotten Favorites, no Never Played, no Recently Added (initial import)
        val freshMixes = SmartPlaylistEngine.buildHomeMixes(
            tracks = tracks,
            personalStates = personal,
            moods = emptyList(),
            trackMoods = emptyList(),
            tags = emptyList(),
            trackTags = emptyList(),
            firstLaunchEpochMs = nowMs,
            initialImportCutoffSec = nowSec,
            nowMs = nowMs
        )
        assertTrue(freshMixes.none { it.id == "forgotten_favorites" })
        assertTrue(freshMixes.none { it.id == "never_played" })
        assertTrue(freshMixes.none { it.id == "most_played" })
        assertTrue(freshMixes.none { it.id == "recently_added" })
        // Daily random mixes appear from day one
        assertTrue(freshMixes.any { it.id == "surprise_mix" })
        assertTrue(freshMixes.any { it.id == "deep_cuts" })
    }

    @Test
    fun `all Task 11 mix rules unlock only when qualified and have at least 8 tracks`() {
        val dayMs = SmartPlaylistEngine.DAY_MS
        val nowMs = 1_750_000_000_000L
        val nowSec = nowMs / 1000L
        val firstLaunchMs = nowMs - 40L * dayMs
        val initialImportSec = nowSec - 35L * 86_400L

        val tracks = (1..12).map { i ->
            track(
                id = i.toLong(),
                title = "Track $i",
                artist = if (i <= 9) "Main Artist" else "Other Artist",
                format = "flac",
                durationMs = if (i <= 8) 150_000L else 240_000L,
                addedSec = if (i <= 9) nowSec - 5L * 86_400L else initialImportSec - 100L
            ).copy(year = if (i <= 10) 1995 else 2022)
        }
        val personal = tracks.associate { t ->
            t.fingerprint to TrackPersonalStateEntity(
                fingerprint = t.fingerprint,
                isFavorite = t.id <= 8,
                playCount = if (t.id <= 10) 3 else 0,
                lastPlayedAtMs = if (t.id <= 8) nowMs - 65L * dayMs else if (t.id <= 10) nowMs - 2L * dayMs else null
            )
        }
        val mood = MoodEntity(id = 1, name = "Chill", iconKey = "spa", colorArgb = 0xFFFFFFFF)
        val tag = TagEntity(id = 1, name = "Gym", groupName = "Activity", colorArgb = 0xFFFFFFFF)
        val trackMoods = tracks.take(8).map { TrackMoodCrossRef(it.fingerprint, 1, 70) }
        val trackTags = tracks.take(7).map { TrackTagCrossRef(it.fingerprint, 1) } // Only 7 -> must stay hidden!

        val mixes = SmartPlaylistEngine.buildHomeMixes(
            tracks = tracks,
            personalStates = personal,
            moods = listOf(mood),
            trackMoods = trackMoods,
            tags = listOf(tag),
            trackTags = trackTags,
            firstLaunchEpochMs = firstLaunchMs,
            initialImportCutoffSec = initialImportSec,
            nowMs = nowMs
        )
        val ids = mixes.map { it.id }.toSet()
        assertTrue("forgotten_favorites" in ids)
        assertTrue("most_played" in ids)
        assertTrue("recently_added" in ids)
        assertTrue("short_on_time" in ids)
        assertTrue("mood_1" in ids)
        assertTrue("tag_1" !in ids) // < 8 songs
        assertTrue("never_played" !in ids) // only 2 unplayed songs (< 8)
        assertTrue("artist_spotlight" in ids)
        assertTrue("time_machine" in ids)
        // Daily stability check
        val repeat = SmartPlaylistEngine.buildHomeMixes(
            tracks = tracks,
            personalStates = personal,
            moods = listOf(mood),
            trackMoods = trackMoods,
            tags = listOf(tag),
            trackTags = trackTags,
            firstLaunchEpochMs = firstLaunchMs,
            initialImportCutoffSec = initialImportSec,
            nowMs = nowMs,
            reshuffleSeed = 0
        )
        assertEquals(
            mixes.first { it.id == "surprise_mix" }.tracks.map { it.id },
            repeat.first { it.id == "surprise_mix" }.tracks.map { it.id }
        )
        val reshuffled = SmartPlaylistEngine.buildHomeMixes(
            tracks = tracks,
            personalStates = personal,
            moods = listOf(mood),
            trackMoods = trackMoods,
            tags = listOf(tag),
            trackTags = trackTags,
            firstLaunchEpochMs = firstLaunchMs,
            initialImportCutoffSec = initialImportSec,
            nowMs = nowMs,
            reshuffleSeed = 1
        )
        assertTrue(
            mixes.first { it.id == "surprise_mix" }.tracks.map { it.id } !=
                reshuffled.first { it.id == "surprise_mix" }.tracks.map { it.id }
        )
    }
}
