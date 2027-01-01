package com.example

import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.prefs.ScanFilterConfig
import com.example.core.library.data.prefs.SwipeAction
import com.example.core.library.data.prefs.SwipeActionsConfig
import com.example.core.library.playlists.SmartPlaylistEngine
import com.example.core.library.search.TextNormalizer
import com.example.core.library.sorting.SongMetadataDisplayConfig
import com.example.core.library.sorting.SongMetadataField
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SonataPart1FeaturesTest {

    private fun fakeTrack(
        id: Long,
        artist: String = "Artist $id",
        album: String = "Album $id",
        genre: String = "Rock",
        trackNumber: Int? = 1,
        durationMs: Long = 200_000L,
        dateAddedEpochSec: Long = 1_700_000_000L
    ): TrackEntity = TrackEntity(
        id = id,
        contentUri = "content://media/audio/$id",
        mediaStoreId = id,
        displayName = "track_$id.flac",
        title = "Track $id",
        artist = artist,
        albumArtist = artist,
        album = album,
        albumId = id,
        genre = genre,
        composer = "",
        year = 2024,
        trackNumber = trackNumber,
        discNumber = 1,
        durationMs = durationMs,
        sizeBytes = 10_000_000L,
        mimeType = "audio/flac",
        formatExtension = "flac",
        bitrateKbps = 1000,
        sampleRateHz = 44100,
        bitDepth = 16,
        folderPath = "/Music/Test",
        folderName = "Test",
        filePath = "/Music/Test/track_$id.flac",
        dateAddedEpochSec = dateAddedEpochSec,
        lastModifiedMs = 1_700_000_000_000L,
        fingerprint = "fp_$id",
        normalizedSearchText = "track $id"
    )

    @Test
    fun scanFilterConfig_validationMatchesRoundtripAndLegacyMigration() {
        val valid = ScanFilterConfig(
            ignoreShorterEnabled = true,
            ignoreShorterSeconds = 30,
            ignoreLongerEnabled = true,
            ignoreLongerSeconds = 600,
            ignoreSmallerEnabled = true,
            ignoreSmallerKb = 512,
            ignoreLargerEnabled = true,
            ignoreLargerMb = 50
        )
        assertTrue(valid.isDurationRangeValid)
        assertTrue(valid.isSizeRangeValid)

        assertFalse(valid.matches(durationMs = 20_000L, sizeBytes = 5_000_000L))
        assertFalse(valid.matches(durationMs = 700_000L, sizeBytes = 5_000_000L))
        assertFalse(valid.matches(durationMs = 120_000L, sizeBytes = 100_000L))
        assertFalse(valid.matches(durationMs = 120_000L, sizeBytes = 60L * 1024L * 1024L))
        assertTrue(valid.matches(durationMs = 180_000L, sizeBytes = 10L * 1024L * 1024L))

        val invalidDuration = valid.copy(ignoreShorterSeconds = 600, ignoreLongerSeconds = 300)
        assertFalse(invalidDuration.isDurationRangeValid)

        val invalidSize = valid.copy(ignoreSmallerKb = 2048, ignoreLargerMb = 1)
        assertFalse(invalidSize.isSizeRangeValid)

        val restored = ScanFilterConfig.fromJson(valid.toJson())
        assertEquals(valid, restored)

        val migrated = ScanFilterConfig.fromJson(null, legacyMinDurationSec = 45, legacyMinSizeBytes = 2048L)
        assertTrue(migrated.ignoreShorterEnabled)
        assertEquals(45, migrated.ignoreShorterSeconds)
        assertTrue(migrated.ignoreSmallerEnabled)
        assertEquals(2, migrated.ignoreSmallerKb)
    }

    @Test
    fun swipeActionsConfig_defaultsAndJsonRoundtrip() {
        val defaults = SwipeActionsConfig.Default
        assertEquals(SwipeAction.ADD_TO_QUEUE, defaults.swipeRight)
        assertEquals(SwipeAction.TOGGLE_FAVORITE, defaults.swipeLeft)
        assertFalse(defaults.useGlobalInQueue)

        val custom = SwipeActionsConfig(
            swipeRight = SwipeAction.PLAY_NEXT,
            swipeLeft = SwipeAction.HIDE_FROM_LIBRARY,
            useGlobalInQueue = true
        )
        assertEquals(custom, SwipeActionsConfig.fromJson(custom.toJson()))
    }

    @Test
    fun smartPlaylistEngine_buildsAllEightNewHomeMixesDeterministically() {
        val nowMs = 1_750_000_000_000L
        val recentSec = (nowMs - 5L * SmartPlaylistEngine.DAY_MS) / 1000L
        val restingMs = nowMs - 20L * SmartPlaylistEngine.DAY_MS

        val tracks = (1L..12L).map { i ->
            fakeTrack(
                id = i,
                artist = "Artist $i",
                genre = if (i <= 9L) "Ambient Jazz" else "Pop",
                trackNumber = if (i <= 9L) 1 else 2,
                durationMs = if (i <= 9L) 420_000L else 190_000L,
                dateAddedEpochSec = if (i <= 9L) recentSec else (nowMs - 90L * SmartPlaylistEngine.DAY_MS) / 1000L
            )
        }

        val personal = tracks.associate { t ->
            val idx = t.id
            t.fingerprint to TrackPersonalStateEntity(
                fingerprint = t.fingerprint,
                playCount = if (idx <= 9L) 0 else 3,
                skipCount = if (idx <= 9L) 2 else 0,
                ratingHalfStars = if (idx <= 9L) 9 else 4,
                lastPlayedAtMs = if (idx >= 4L) restingMs else null
            )
        }.toMutableMap()
        // Ensure at least 8 tracks qualify for back_in_rotation (playCount >= 1 && resting >= 14d)
        val extraTracks = (13L..20L).map { i ->
            fakeTrack(
                id = i,
                artist = "Artist $i",
                genre = "Rock",
                trackNumber = 3,
                durationMs = 210_000L,
                dateAddedEpochSec = (nowMs - 100L * SmartPlaylistEngine.DAY_MS) / 1000L
            )
        }
        extraTracks.forEach { t ->
            personal[t.fingerprint] = TrackPersonalStateEntity(
                fingerprint = t.fingerprint,
                playCount = 2,
                lastPlayedAtMs = restingMs
            )
        }
        val allTracks = tracks + extraTracks

        val mixesSeed0 = SmartPlaylistEngine.buildHomeMixes(
            tracks = allTracks,
            personalStates = personal,
            moods = emptyList(),
            trackMoods = emptyList(),
            tags = emptyList(),
            trackTags = emptyList(),
            firstLaunchEpochMs = nowMs - 40L * SmartPlaylistEngine.DAY_MS,
            initialImportCutoffSec = (nowMs - 60L * SmartPlaylistEngine.DAY_MS) / 1000L,
            nowMs = nowMs,
            epochDay = 20_254L,
            reshuffleSeed = 0
        )

        val expectedIds = listOf(
            "long_journeys",
            "back_in_rotation",
            "second_chance",
            "album_openers",
            "one_per_artist",
            "top_rated",
            "fresh_and_unheard",
            "night_owl"
        )
        val mixById = mixesSeed0.associateBy { it.id }
        assertEquals("No duplicate mix IDs", mixesSeed0.size, mixById.size)

        expectedIds.forEach { id ->
            val mix = mixById[id]
            assertNotNull("Expected mix $id to be generated", mix)
            assertTrue("Expected mix $id to have >= 8 songs", mix!!.tracks.size >= 8)
            assertTrue("Expected mix $id to have a subtitle", mix.subtitle.isNotBlank())
        }

        assertTrue(mixById["long_journeys"]!!.tracks.all { it.durationMs >= 360_000L })
        assertTrue(mixById["album_openers"]!!.tracks.all { it.trackNumber == 1 })
        assertEquals(
            mixById["one_per_artist"]!!.tracks.size,
            mixById["one_per_artist"]!!.tracks.map { it.artist.lowercase() }.distinct().size
        )
        assertTrue(mixById["top_rated"]!!.tracks.all { (personal[it.fingerprint]?.ratingHalfStars ?: 0) >= 8 })
        assertTrue(mixById["fresh_and_unheard"]!!.tracks.all { (personal[it.fingerprint]?.playCount ?: 0) == 0 })
        assertTrue(mixById["second_chance"]!!.tracks.all { (personal[it.fingerprint]?.skipCount ?: 0) >= 1 })

        val mixesSeed0Again = SmartPlaylistEngine.buildHomeMixes(
            tracks = allTracks,
            personalStates = personal,
            moods = emptyList(),
            trackMoods = emptyList(),
            tags = emptyList(),
            trackTags = emptyList(),
            firstLaunchEpochMs = nowMs - 40L * SmartPlaylistEngine.DAY_MS,
            initialImportCutoffSec = (nowMs - 60L * SmartPlaylistEngine.DAY_MS) / 1000L,
            nowMs = nowMs,
            epochDay = 20_254L,
            reshuffleSeed = 0
        )
        assertEquals(
            mixById["one_per_artist"]!!.tracks.map { it.id },
            mixesSeed0Again.first { it.id == "one_per_artist" }.tracks.map { it.id }
        )
    }

    @Test
    fun songMetadataDisplay_suppressesPlayCountWhenRequested() {
        val track = fakeTrack(1L)
        val personal = TrackPersonalStateEntity(fingerprint = track.fingerprint, playCount = 12)
        val cfg = SongMetadataDisplayConfig(
            nextToTitle = listOf(SongMetadataField.PLAY_COUNT, SongMetadataField.FORMAT),
            underTitle = listOf(SongMetadataField.ARTIST, SongMetadataField.PLAY_COUNT)
        )

        val badgesShown = cfg.formatNextToTitleBadges(track, personal, suppressPlayCount = false)
        assertTrue(badgesShown.contains("12 plays"))
        val badgesSuppressed = cfg.formatNextToTitleBadges(track, personal, suppressPlayCount = true)
        assertFalse(badgesSuppressed.contains("12 plays"))
        assertTrue(badgesSuppressed.contains("FLAC"))

        val underShown = cfg.formatUnderTitleLine(track, personal, suppressPlayCount = false)
        assertTrue(underShown.contains("12 plays"))
        val underSuppressed = cfg.formatUnderTitleLine(track, personal, suppressPlayCount = true)
        assertFalse(underSuppressed.contains("12 plays"))
        assertEquals("Artist 1", underSuppressed)
    }

    @Test
    fun textNormalizer_foldsLatinAccentsAndPreservesNonLatinText() {
        assertEquals("cafe resume naive", TextNormalizer.normalize("  Café   Résumé  NAÏVE "))
        assertEquals("日本語 テスト", TextNormalizer.normalize("  日本語   テスト  "))
        assertEquals("مرحبا", TextNormalizer.normalize("مرحبا"))
    }
}
