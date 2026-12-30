package com.example

import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.QueueSimilarityScorer
import com.example.core.audio.playback.SeekHoldTracker
import com.example.core.audio.playback.SleepTimerState
import com.example.core.audio.playback.evaluateTrackTransition
import com.example.core.companion.HomeDiscoveryHelpers
import com.example.core.companion.StatsEngine
import com.example.core.companion.StatsPeriod
import com.example.core.designsystem.TrackTransitionId
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import com.example.core.library.tags.TagTools
import com.example.core.ui.pickWeightedSurpriseIndex
import com.example.feature.player.ConcreteTrackTransitions
import com.example.feature.player.pickNextRandomTransition
import com.example.feature.player.resolveTrackTransitionStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import kotlin.random.Random

class SonoraV7FeaturesTest {

    private fun track(
        id: Long,
        title: String = "Song $id",
        artist: String = "Artist A",
        albumArtist: String = artist,
        album: String = "Album 1",
        genre: String = "Rock",
        year: Int? = 2020,
        durationMs: Long = 180_000L,
        sizeBytes: Long = 4_000_000L,
        bitrateKbps: Int? = 320,
        format: String = "mp3",
        folderPath: String = "Music/Rock",
        folderName: String = "Rock",
        fileName: String = "$title.$format",
        fp: String = "fp_$id"
    ) = TrackEntity(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        mediaStoreId = id,
        displayName = fileName,
        title = title,
        artist = artist,
        albumArtist = albumArtist,
        album = album,
        albumId = id,
        genre = genre,
        composer = "",
        year = year,
        trackNumber = id.toInt(),
        discNumber = 1,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        mimeType = "audio/$format",
        formatExtension = format,
        bitrateKbps = bitrateKbps,
        sampleRateHz = 44100,
        bitDepth = 16,
        folderPath = folderPath,
        folderName = folderName,
        filePath = "/$folderPath/$fileName",
        dateAddedEpochSec = 1000L + id,
        lastModifiedMs = 1000L + id,
        fingerprint = fp,
        normalizedSearchText = "$title $artist $album".lowercase()
    )

    private fun queueItem(instanceId: Long, trackId: Long = instanceId) = QueueItem(
        instanceId = instanceId,
        trackId = trackId,
        contentUri = "content://media/$trackId",
        fingerprint = "fp_$trackId",
        title = "Track $trackId",
        artist = "Artist",
        album = "Album",
        albumId = 1L,
        filePath = "/Music/$trackId.mp3",
        formatExtension = "mp3",
        durationMs = 180_000L,
        sampleRateHz = 44100,
        bitrateKbps = 320
    )

    // --- Part 1: Track transitions ---

    @Test
    fun `pickNextRandomTransition never repeats previous transition twice in a row`() {
        val rng = Random(42)
        var previous: TrackTransitionId? = null
        repeat(200) {
            val next = pickNextRandomTransition(previous, rng)
            assertNotEquals(TrackTransitionId.RANDOM, next)
            assertTrue(next in ConcreteTrackTransitions)
            if (previous != null) {
                assertNotEquals(previous, next)
            }
            previous = next
        }
    }

    @Test
    fun `resolveTrackTransitionStyle returns concrete style directly`() {
        assertEquals(
            TrackTransitionId.CUBE,
            resolveTrackTransitionStyle(TrackTransitionId.CUBE, TrackTransitionId.CUBE, Random(1))
        )
    }

    // --- Part 6: Sorting & surprise picker ---

    @Test
    fun `songs tab rejects CUSTOM sort and falls back to TITLE`() {
        val sanitized = SortListKeys.sanitizeOption(
            SortListKeys.SONGS,
            ListSortOption(SortField.CUSTOM, ascending = false)
        )
        assertEquals(SortField.TITLE, sanitized.field)
        assertFalse(sanitized.ascending)

        // Playlists and albums still allow CUSTOM.
        val playlistOpt = SortListKeys.sanitizeOption(
            SortListKeys.playlist(10L),
            ListSortOption(SortField.CUSTOM, ascending = true)
        )
        assertEquals(SortField.CUSTOM, playlistOpt.field)
    }

    @Test
    fun `ListSortOption encodes and decodes cleanly`() {
        val original = ListSortOption(SortField.BITRATE, ascending = false)
        assertEquals(original, ListSortOption.decode(original.encode()))
    }

    @Test
    fun `SonoraSorter sorts by custom order, bitrate, size, and artist_year`() {
        val a = track(1, title = "Alpha", artist = "Zed", year = 2022, bitrateKbps = 128, sizeBytes = 900)
        val b = track(2, title = "Beta", artist = "Amy", year = 2018, bitrateKbps = 960, sizeBytes = 100)
        val c = track(3, title = "Gamma", artist = "Amy", year = 2021, bitrateKbps = 320, sizeBytes = 500)

        val custom = SonoraSorter.sortTracks(
            listOf(a, b, c),
            ListSortOption(SortField.CUSTOM, true),
            customOrderKeys = listOf("fp_3", "fp_1")
        )
        assertEquals(listOf(3L, 1L, 2L), custom.map { it.id })

        val byBitrateDesc = SonoraSorter.sortTracks(
            listOf(a, b, c),
            ListSortOption(SortField.BITRATE, false)
        )
        assertEquals(listOf(2L, 3L, 1L), byBitrateDesc.map { it.id })

        val bySizeAsc = SonoraSorter.sortTracks(
            listOf(a, b, c),
            ListSortOption(SortField.FILE_SIZE, true)
        )
        assertEquals(listOf(2L, 3L, 1L), bySizeAsc.map { it.id })

        val byArtistYear = SonoraSorter.sortTracks(
            listOf(a, b, c),
            ListSortOption(SortField.ARTIST_YEAR, true)
        )
        assertEquals(listOf(2L, 3L, 1L), byArtistYear.map { it.id })
    }

    @Test
    fun `pickWeightedSurpriseIndex favors favorites over skipped tracks`() {
        val tracks = listOf(
            track(1, fp = "fav"),
            track(2, fp = "skipped")
        )
        val states = mapOf(
            "fav" to TrackPersonalStateEntity("fav", isFavorite = true, ratingHalfStars = 10, playCount = 5),
            "skipped" to TrackPersonalStateEntity("skipped", skipCount = 10, playCount = 1)
        )
        val rng = Random(7)
        val counts = IntArray(2)
        repeat(400) {
            counts[pickWeightedSurpriseIndex(tracks, states, rng)]++
        }
        assertTrue("Expected favorite (${counts[0]}) to be picked much more often than skipped (${counts[1]})", counts[0] > counts[1] * 5)
    }

    // --- Part 7: Queue similarity scorer ---

    @Test
    fun `QueueSimilarityScorer enforces exclusions, weights, and max 2 per artist`() {
        val seed = track(1, artist = "Fairouz", genre = "Arabic", year = 1978, folderPath = "Music/Arabic")
        val candidates = listOf(
            seed, // in queue -> excluded
            track(2, artist = "Fairouz", genre = "Arabic", year = 1979, folderPath = "Music/Arabic"),
            track(3, artist = "Fairouz", genre = "Arabic", year = 1980, folderPath = "Music/Arabic"),
            track(4, artist = "Fairouz", genre = "Arabic", year = 1981, folderPath = "Music/Arabic"),
            track(5, artist = "Warda", albumArtist = "Warda", genre = "Arabic", year = 1977, folderPath = "Music/Arabic"),
            track(6, artist = "Other", albumArtist = "Other", genre = "Jazz", year = 2024, folderPath = "Music/Jazz")
        )
        val now = 10_000_000L
        val states = mapOf(
            "fp_5" to TrackPersonalStateEntity("fp_5", isFavorite = true, lastPlayedAtMs = now - 86_400_000L),
            "fp_6" to TrackPersonalStateEntity("fp_6", skipCount = 5, playCount = 2, lastPlayedAtMs = now - 60_000L)
        )
        val recs = QueueSimilarityScorer.scoreSimilarTracks(
            candidates = candidates,
            seedTracks = listOf(seed),
            inQueueFingerprints = setOf("fp_1"),
            personalStates = states,
            tagsByFp = emptyMap(),
            moodsByFp = emptyMap(),
            nowMs = now,
            limit = 10,
            maxPerArtist = 2,
            random = Random(0)
        )
        assertFalse(recs.any { it.track.fingerprint == "fp_1" })
        assertTrue(recs.count { it.track.artist == "Fairouz" } <= 2)
        assertEquals("fp_6", recs.last().track.fingerprint)
    }

    // --- Part 8: Repeat / STOP_AFTER_TRACK tracks by instanceId ---

    @Test
    fun `evaluateTrackTransition ignores queue reorder when instanceId unchanged`() {
        val reordered = listOf(queueItem(20), queueItem(10), queueItem(30))
        val decision = evaluateTrackTransition(
            previousInstanceId = 10L,
            previousIndex = 0,
            previousForward = true,
            currentQueue = reordered,
            currentIndex = 1
        )
        assertFalse(decision.trackChanged)
    }

    @Test
    fun `evaluateTrackTransition detects real track change and direction`() {
        val queue = listOf(queueItem(10), queueItem(20), queueItem(30))
        val forward = evaluateTrackTransition(10L, 0, true, queue, 2)
        assertTrue(forward.trackChanged)
        assertTrue(forward.moveForward)

        val backward = evaluateTrackTransition(30L, 2, true, queue, 0)
        assertTrue(backward.trackChanged)
        assertFalse(backward.moveForward)
    }

    // --- Part 11: SeekHoldTracker ---

    @Test
    fun `SeekHoldTracker holds until discontinuity and tolerance`() {
        val tracker = SeekHoldTracker(toleranceMs = 1_500L, timeoutMs = 2_000L)
        tracker.onSeekRequested(targetMs = 90_000L, nowMs = 1_000L)
        assertEquals(90_000L, tracker.resolveDisplayPosition(12_000L, nowMs = 1_200L))
        // Even if reported position happens to match before discontinuity, keep holding until confirmed.
        assertEquals(90_000L, tracker.resolveDisplayPosition(90_000L, nowMs = 1_300L))
        // Discontinuity received, but player still reporting old position -> hold.
        tracker.onSeekDiscontinuity()
        assertEquals(90_000L, tracker.resolveDisplayPosition(12_000L, nowMs = 1_400L))
        // Player reports position within tolerance after discontinuity -> release hold.
        assertEquals(90_400L, tracker.resolveDisplayPosition(90_400L, nowMs = 1_500L))
        assertNull(tracker.pendingTargetMs)
    }

    @Test
    fun `SeekHoldTracker times out after 2s and allows newer seek to replace old one`() {
        val tracker = SeekHoldTracker(toleranceMs = 1_500L, timeoutMs = 2_000L)
        tracker.onSeekRequested(targetMs = 50_000L, nowMs = 0L)
        tracker.onSeekRequested(targetMs = 120_000L, nowMs = 500L)
        assertEquals(120_000L, tracker.resolveDisplayPosition(10_000L, nowMs = 1_000L))
        // At 2,500ms (>= 500 + 2,000), timeout expires and reported position wins.
        assertEquals(10_000L, tracker.resolveDisplayPosition(10_000L, nowMs = 2_500L))
        assertNull(tracker.pendingTargetMs)

        // Clear on track change
        tracker.onSeekRequested(targetMs = 30_000L, nowMs = 3_000L)
        tracker.clear()
        assertEquals(0L, tracker.resolveDisplayPosition(0L, nowMs = 3_100L))
    }

    // --- Part 12: Offline discovery, sleep timer, stats periods, near-duplicates ---

    @Test
    fun `HomeDiscoveryHelpers evaluates long track resume, on this day, forgotten favs, mood mix, and time preset`() {
        assertFalse(HomeDiscoveryHelpers.shouldOfferLongTrackResume(5 * 60_000L, 60_000L))
        assertTrue(HomeDiscoveryHelpers.shouldOfferLongTrackResume(15 * 60_000L, 60_000L))
        assertFalse(HomeDiscoveryHelpers.shouldOfferLongTrackResume(15 * 60_000L, 1_000L))

        val nowCal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 30, 10, 0, 0) }
        val lastYearSameDay = Calendar.getInstance().apply { set(2025, Calendar.DECEMBER, 30, 21, 0, 0) }
        val lastYearOtherDay = Calendar.getInstance().apply { set(2025, Calendar.JUNE, 12, 12, 0, 0) }
        val notes = listOf(
            NoteEntity(1, "track", "fp_1", "Today note", createdAtMs = nowCal.timeInMillis),
            NoteEntity(2, "track", "fp_2", "Last year memory", createdAtMs = lastYearSameDay.timeInMillis),
            NoteEntity(3, "track", "fp_3", "Other day", createdAtMs = lastYearOtherDay.timeInMillis)
        )
        val memories = HomeDiscoveryHelpers.findOnThisDayNotes(notes, nowCal.timeInMillis)
        assertEquals(listOf(2L), memories.map { it.id })

        val nowMs = nowCal.timeInMillis
        val t1 = track(1, fp = "old_fav")
        val t2 = track(2, fp = "recent_fav")
        val states = mapOf(
            "old_fav" to TrackPersonalStateEntity("old_fav", isFavorite = true, playCount = 4, lastPlayedAtMs = nowMs - 90L * 86_400_000L),
            "recent_fav" to TrackPersonalStateEntity("recent_fav", isFavorite = true, playCount = 4, lastPlayedAtMs = nowMs - 2L * 86_400_000L)
        )
        // Brand-new app (< 30 days since first launch) returns empty forgotten favorites.
        assertTrue(HomeDiscoveryHelpers.findForgottenFavorites(listOf(t1, t2), states, nowMs, firstLaunchEpochMs = nowMs - 5L * 86_400_000L).isEmpty())
        val forgotten = HomeDiscoveryHelpers.findForgottenFavorites(
            listOf(t1, t2),
            states,
            nowMs,
            firstLaunchEpochMs = nowMs - 120L * 86_400_000L
        )
        assertEquals(listOf("old_fav"), forgotten.map { it.fingerprint })

        val moodMix = HomeDiscoveryHelpers.buildMoodMix(
            tracks = listOf(t1, t2),
            moodIds = setOf(1L),
            trackMoods = listOf(TrackMoodCrossRef("old_fav", 1L, 80), TrackMoodCrossRef("recent_fav", 2L, 20)),
            personalStates = states,
            targetEnergy = 80
        )
        assertEquals(listOf("old_fav"), moodMix.map { it.fingerprint })

        assertEquals(HomeDiscoveryHelpers.TimeOfDayPreset.MORNING, HomeDiscoveryHelpers.timeOfDayPresetForHour(8))
        assertEquals(HomeDiscoveryHelpers.TimeOfDayPreset.AFTERNOON, HomeDiscoveryHelpers.timeOfDayPresetForHour(14))
        assertEquals(HomeDiscoveryHelpers.TimeOfDayPreset.EVENING, HomeDiscoveryHelpers.timeOfDayPresetForHour(19))
        assertEquals(HomeDiscoveryHelpers.TimeOfDayPreset.LATE_NIGHT, HomeDiscoveryHelpers.timeOfDayPresetForHour(23))
    }

    @Test
    fun `SleepTimerState supports end-of-album, fadeOutEnabled, and extend reset`() {
        val albumTimer = SleepTimerState.start(
            minutes = 30,
            finishCurrentTrack = false,
            finishCurrentAlbum = true,
            fadeOutEnabled = false,
            shakeToExtend = true
        )
        assertTrue(albumTimer.finishCurrentAlbum)
        assertFalse(albumTimer.fadeOutEnabled)
        assertTrue(albumTimer.shakeToExtend)
        assertEquals(1f, albumTimer.volumeMultiplier())
        assertEquals("End of album", albumTimer.formattedRemaining())

        val extended = SleepTimerState.extend(albumTimer, addMinutes = 5)
        assertFalse(extended.finishCurrentAlbum)
        assertEquals(5 * 60_000L, extended.remainingMs)
    }

    @Test
    fun `StatsEngine computeForPeriod filters WEEKLY, MONTHLY, and ALL_TIME`() {
        val day = 86_400_000L
        val now = 100L * day
        val events = listOf(
            PlayEventEntity(1, "fp_1", "A", "Art", "Alb", "Rock", "mp3", 100_000L, now - 2 * day),
            PlayEventEntity(2, "fp_2", "B", "Art", "Alb", "Rock", "mp3", 100_000L, now - 15 * day),
            PlayEventEntity(3, "fp_3", "C", "Art", "Alb", "Rock", "flac", 100_000L, now - 60 * day)
        )
        assertEquals(1, StatsEngine.computeForPeriod(events, StatsPeriod.WEEKLY, now).totalPlays)
        assertEquals(2, StatsEngine.computeForPeriod(events, StatsPeriod.MONTHLY, now).totalPlays)
        assertEquals(3, StatsEngine.computeForPeriod(events, StatsPeriod.ALL_TIME, now).totalPlays)
    }

    @Test
    fun `TagTools analyzeHealth groups near-duplicates with normalized title, artist, and duration`() {
        val a = track(1, title = "Bohemian Rhapsody!", artist = "Queen", durationMs = 354_000L, fp = "fp_a", format = "flac")
        val b = track(2, title = "bohemian rhapsody", artist = "Queen", durationMs = 355_000L, fp = "fp_b", format = "mp3")
        val c = track(3, title = "Unique Track", artist = "Someone", durationMs = 200_000L, fp = "fp_c")
        val report = TagTools.analyzeHealth(listOf(a, b, c))
        assertEquals(1, report.duplicateGroups.size)
        assertEquals(2, report.duplicateGroups.first().size)
    }
}
