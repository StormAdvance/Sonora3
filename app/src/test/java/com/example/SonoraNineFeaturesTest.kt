package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.example.core.audio.playback.QueueItem
import com.example.core.designsystem.SonoraListTopShadow
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.topShadowProgressProvider
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.library.scanner.AudioFingerprint
import com.example.core.library.scanner.ScanDiffEngine
import com.example.core.library.scanner.ScannedAudioRecord
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.LocalPersonalStatesByFp
import com.example.core.library.sorting.LocalSongMetadataDisplayConfig
import com.example.core.library.sorting.SongMetadataDisplayConfig
import com.example.core.library.sorting.SongMetadataField
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import com.example.core.ui.SonoraSortPill
import com.example.feature.more.SongMetadataStudioSheet
import com.example.feature.player.QueueSheet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class SonoraNineFeaturesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleTrack(id: Long = 1L) = TrackEntity(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        mediaStoreId = id,
        displayName = "All The Way Up.flac",
        title = "All The Way Up",
        artist = "Welshly Arms",
        albumArtist = "Welshly Arms",
        album = "No Place Is Home",
        albumId = 42L,
        genre = "Rock",
        composer = "Sam Getz",
        year = 2018,
        trackNumber = 3,
        discNumber = 1,
        durationMs = 233_000L,
        sizeBytes = 24_000_000L,
        mimeType = "audio/flac",
        formatExtension = "flac",
        bitrateKbps = 1040,
        sampleRateHz = 96000,
        bitDepth = 24,
        folderPath = "Music/Rock",
        folderName = "Rock",
        filePath = "/storage/emulated/0/Music/Rock/All The Way Up.flac",
        dateAddedEpochSec = 1_700_000_000L,
        lastModifiedMs = 1_700_000_000_000L,
        fingerprint = "fp_$id",
        normalizedSearchText = "all the way up welshly arms no place is home"
    )

    private fun sampleQueueItem(idx: Long, title: String = "Track $idx") = QueueItem(
        instanceId = 100L + idx,
        trackId = idx,
        contentUri = "content://media/external/audio/media/$idx",
        fingerprint = "fp_$idx",
        title = title,
        artist = "Welshly Arms",
        album = "No Place Is Home",
        albumId = 42L,
        filePath = "/storage/emulated/0/Music/Rock/$title.flac",
        formatExtension = "flac",
        durationMs = 210_000L,
        sampleRateHz = 96000,
        bitrateKbps = 1040,
        year = 2018
    )

    @Test
    fun songMetadataDisplay_hasAllOptions_andRoundTripsJsonWithOrder() {
        assertEquals(22, SongMetadataField.entries.size)

        val custom = SongMetadataDisplayConfig(
            nextToTitle = listOf(SongMetadataField.YEAR, SongMetadataField.FORMAT_QUALITY, SongMetadataField.RATING),
            underTitle = listOf(
                SongMetadataField.PLAY_COUNT,
                SongMetadataField.ALBUM,
                SongMetadataField.ARTIST,
                SongMetadataField.GENRE,
                SongMetadataField.DURATION,
                SongMetadataField.TRACK_NUMBER,
                SongMetadataField.FOLDER
            )
        )
        val encoded = custom.toJson()
        val decoded = SongMetadataDisplayConfig.fromJson(encoded)
        assertEquals(custom, decoded)
        assertEquals(SongMetadataDisplayConfig.Default, SongMetadataDisplayConfig.fromJson("{broken json"))
    }

    @Test
    fun songMetadataDisplay_formatsTrackAndQueueItemsInConfiguredOrder() {
        val track = sampleTrack(1L)
        val state = TrackPersonalStateEntity(
            fingerprint = track.fingerprint,
            playCount = 14,
            ratingHalfStars = 9
        )
        val config = SongMetadataDisplayConfig(
            nextToTitle = listOf(SongMetadataField.YEAR, SongMetadataField.RATING, SongMetadataField.TRACK_NUMBER),
            underTitle = listOf(SongMetadataField.PLAY_COUNT, SongMetadataField.FORMAT_QUALITY, SongMetadataField.GENRE, SongMetadataField.DURATION, SongMetadataField.FOLDER)
        )

        val badges = config.formatNextToTitleBadges(track, state)
        assertEquals(listOf("2018", "★ 4.5", "#3"), badges)

        val line = config.formatUnderTitleLine(track, state)
        assertEquals("14 plays • FLAC · 24-bit · 96 kHz • Rock • 3:53 • Rock", line)

        val qi = sampleQueueItem(1L, "All The Way Up")
        val qBadges = config.formatQueueNextToTitleBadges(qi, state, genre = "Rock")
        assertEquals(listOf("2018", "★ 4.5"), qBadges)

        val qLine = config.formatQueueUnderTitleLine(qi, state, genre = "Rock")
        assertEquals("14 plays • FLAC · 96 kHz • Rock • 3:30 • Rock", qLine)
    }

    @Test
    fun scanDiffEngine_largeLibrary2000Tracks_isAccurateAndFast() {
        val existing = (1L..2000L).map { id ->
            val title = "Song $id"
            val fp = AudioFingerprint.compute(5_000_000L + id, 180_000L, title, "Artist $id")
            sampleTrack(id).copy(
                id = id,
                contentUri = "content://media/external/audio/media/$id",
                title = title,
                artist = "Artist $id",
                durationMs = 180_000L,
                sizeBytes = 5_000_000L + id,
                lastModifiedMs = 1_000L,
                fingerprint = fp
            )
        }

        val scanned = existing.drop(2).mapIndexed { idx, old ->
            when (idx) {
                0 -> ScannedAudioRecord(
                    contentUri = old.contentUri,
                    mediaStoreId = old.mediaStoreId,
                    displayName = old.displayName,
                    title = "${old.title} (Remaster)",
                    artist = old.artist,
                    albumArtist = old.albumArtist,
                    album = old.album,
                    albumId = old.albumId,
                    genre = old.genre,
                    composer = old.composer,
                    year = old.year,
                    trackNumber = old.trackNumber,
                    discNumber = old.discNumber,
                    durationMs = old.durationMs,
                    sizeBytes = old.sizeBytes,
                    mimeType = old.mimeType,
                    formatExtension = old.formatExtension,
                    bitrateKbps = old.bitrateKbps,
                    sampleRateHz = old.sampleRateHz,
                    bitDepth = old.bitDepth,
                    folderPath = old.folderPath,
                    folderName = old.folderName,
                    filePath = old.filePath,
                    dateAddedEpochSec = old.dateAddedEpochSec,
                    lastModifiedMs = 2_000L,
                    fingerprint = old.fingerprint
                )
                else -> ScannedAudioRecord(
                    contentUri = old.contentUri,
                    mediaStoreId = old.mediaStoreId,
                    displayName = old.displayName,
                    title = old.title,
                    artist = old.artist,
                    albumArtist = old.albumArtist,
                    album = old.album,
                    albumId = old.albumId,
                    genre = old.genre,
                    composer = old.composer,
                    year = old.year,
                    trackNumber = old.trackNumber,
                    discNumber = old.discNumber,
                    durationMs = old.durationMs,
                    sizeBytes = old.sizeBytes,
                    mimeType = old.mimeType,
                    formatExtension = old.formatExtension,
                    bitrateKbps = old.bitrateKbps,
                    sampleRateHz = old.sampleRateHz,
                    bitDepth = old.bitDepth,
                    folderPath = old.folderPath,
                    folderName = old.folderName,
                    filePath = old.filePath,
                    dateAddedEpochSec = old.dateAddedEpochSec,
                    lastModifiedMs = old.lastModifiedMs,
                    fingerprint = old.fingerprint
                )
            }
        } + listOf(
            // Moved track #2 (new URI, same fingerprint)
            ScannedAudioRecord(
                contentUri = "content://media/external/audio/media/99992",
                mediaStoreId = 99992L,
                displayName = "Song 2.flac",
                title = "Song 2",
                artist = "Artist 2",
                albumArtist = "Welshly Arms",
                album = "No Place Is Home",
                albumId = 42L,
                genre = "Rock",
                composer = "Sam Getz",
                year = 2018,
                trackNumber = 2,
                discNumber = 1,
                durationMs = 180_000L,
                sizeBytes = 5_000_002L,
                mimeType = "audio/flac",
                formatExtension = "flac",
                bitrateKbps = 1040,
                sampleRateHz = 96000,
                bitDepth = 24,
                folderPath = "Music/Moved",
                folderName = "Moved",
                filePath = "/storage/emulated/0/Music/Moved/Song 2.flac",
                dateAddedEpochSec = 1_700_000_000L,
                lastModifiedMs = 1_000L,
                fingerprint = existing[1].fingerprint
            ),
            // Newly added track
            ScannedAudioRecord(
                contentUri = "content://media/external/audio/media/99999",
                mediaStoreId = 99999L,
                displayName = "Brand New.flac",
                title = "Brand New",
                artist = "Artist New",
                albumArtist = "Artist New",
                album = "New Album",
                albumId = 55L,
                genre = "Rock",
                composer = "",
                year = 2025,
                trackNumber = 1,
                discNumber = 1,
                durationMs = 195_000L,
                sizeBytes = 8_000_000L,
                mimeType = "audio/flac",
                formatExtension = "flac",
                bitrateKbps = 1040,
                sampleRateHz = 96000,
                bitDepth = 24,
                folderPath = "Music/Rock",
                folderName = "Rock",
                filePath = "/storage/emulated/0/Music/Rock/Brand New.flac",
                dateAddedEpochSec = 1_700_000_000L,
                lastModifiedMs = 3_000L,
                fingerprint = AudioFingerprint.compute(8_000_000L, 195_000L, "Brand New", "Artist New")
            )
        )

        val start = System.currentTimeMillis()
        val diff = ScanDiffEngine.computeDiff(
            existing = existing,
            scannedRecords = scanned,
            settings = ScanSettings(),
            noMediaFolders = emptySet(),
            startedAtMs = start,
            finishedAtMs = start + 10
        )
        val elapsedMs = System.currentTimeMillis() - start

        assertEquals(1, diff.report.addedCount)
        assertEquals(1, diff.report.changedCount)
        assertEquals(1, diff.report.movedCount)
        assertEquals(1, diff.report.missingCount)
        assertTrue("Expected fast O(N) diff under 1500ms, took ${elapsedMs}ms", elapsedMs < 1500L)
    }

    @Test
    fun queueSheet_displaysBoldNowPlayingAndEntersMultiSelect() {
        val queue = listOf(
            sampleQueueItem(1L, "All The Way Up"),
            sampleQueueItem(2L, "Indestructible"),
            sampleQueueItem(3L, "Legendary")
        )
        val metaConfig = SongMetadataDisplayConfig(
            nextToTitle = listOf(SongMetadataField.YEAR),
            underTitle = listOf(SongMetadataField.ARTIST, SongMetadataField.PLAY_COUNT)
        )
        val personal = mapOf(
            "fp_1" to TrackPersonalStateEntity(fingerprint = "fp_1", playCount = 7)
        )

        composeTestRule.setContent {
            SonoraTheme {
                CompositionLocalProvider(
                    LocalSongMetadataDisplayConfig provides metaConfig,
                    LocalPersonalStatesByFp provides personal
                ) {
                    QueueSheet(
                        queue = queue,
                        currentIndex = 0,
                        canUndo = false,
                        sortOption = ListSortOption(SortField.CUSTOM, true),
                        onSortChange = {},
                        onSelectIndex = {},
                        onMoveItem = { _, _ -> },
                        onRemoveItem = {},
                        onUndo = {},
                        onDismiss = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("NOW PLAYING").assertIsDisplayed()
        composeTestRule.onNodeWithText("All The Way Up").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("2018", substring = true).fetchSemanticsNodes().isNotEmpty())

        composeTestRule.onNodeWithTag("queue_item_1").performTouchInput { longClick() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("selection_action_bar").assertIsDisplayed()
        composeTestRule.onNodeWithText("selected", substring = true).assertIsDisplayed()
    }

    @Test
    fun sortPill_opensMenuAndUpdatesSelection() {
        var selected by mutableStateOf(ListSortOption(SortField.TITLE, true))

        composeTestRule.setContent {
            SonoraTheme {
                SonoraSortPill(
                    listKey = SortListKeys.SONGS,
                    currentOption = selected,
                    onSelectOption = { selected = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("sort_pill_${SortListKeys.SONGS}").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sort_field_${SortField.YEAR.id}").performClick()
        composeTestRule.waitForIdle()
        assertEquals(SortField.YEAR, selected.field)
    }

    @Test
    fun songMetadataStudioSheet_updatesPresetsAndOrder() {
        var current by mutableStateOf(SongMetadataDisplayConfig.Default)

        composeTestRule.setContent {
            SonoraTheme {
                SongMetadataStudioSheet(
                    config = current,
                    onUpdateConfig = { current = it },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("metadata_preview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("metadata_preset_audiophile").performClick()
        composeTestRule.waitForIdle()
        assertTrue(SongMetadataField.FORMAT_QUALITY in current.nextToTitle)
        assertTrue(SongMetadataField.YEAR in current.underTitle)
    }

    @Test
    fun listTopShadow_composesCleanlyWithLazyListState() {
        composeTestRule.setContent {
            SonoraTheme {
                val state = rememberLazyListState()
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(state = state) {
                        items(20) { Text("Row $it") }
                    }
                    SonoraListTopShadow(
                        scrollProgressProvider = state.topShadowProgressProvider(),
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Row 0").assertIsDisplayed()
    }

    @Test
    fun playlistAccentTextColors_enforceHighContrastInBothDarkAndLightModes() {
        val accents = listOf(
            androidx.compose.ui.graphics.Color(0xFF00B8D4),
            androidx.compose.ui.graphics.Color(0xFFFF5252),
            androidx.compose.ui.graphics.Color(0xFF7C4DFF),
            androidx.compose.ui.graphics.Color(0xFFFFC107)
        )
        for (accent in accents) {
            val darkBg = com.example.core.designsystem.SonoraColorEngine.mainFlatBackground(accent, isDark = true)
            val darkTitle = com.example.core.designsystem.SonoraColorEngine.playlistTitleColor(accent, darkBg, isDark = true)
            val darkSub = com.example.core.designsystem.SonoraColorEngine.playlistSubtitleColor(accent, darkBg, isDark = true)
            assertTrue(
                "Dark playlist title contrast too low for $accent",
                com.example.core.designsystem.SonoraColorEngine.contrastRatio(darkTitle, darkBg) >= 4.5f
            )
            assertTrue(
                "Dark playlist subtitle contrast too low for $accent",
                com.example.core.designsystem.SonoraColorEngine.contrastRatio(darkSub, darkBg) >= 4.5f
            )

            val lightBg = com.example.core.designsystem.SonoraColorEngine.mainFlatBackground(accent, isDark = false)
            val lightTitle = com.example.core.designsystem.SonoraColorEngine.playlistTitleColor(accent, lightBg, isDark = false)
            val lightSub = com.example.core.designsystem.SonoraColorEngine.playlistSubtitleColor(accent, lightBg, isDark = false)
            assertTrue(
                "Light playlist title contrast too low for $accent",
                com.example.core.designsystem.SonoraColorEngine.contrastRatio(lightTitle, lightBg) >= 4.5f
            )
            assertTrue(
                "Light playlist subtitle contrast too low for $accent",
                com.example.core.designsystem.SonoraColorEngine.contrastRatio(lightSub, lightBg) >= 4.5f
            )
        }
    }

    @Test
    fun cornerLightBulbOverlay_rendersAboveContentWithoutBlockingClicks() {
        var clicked = false
        var trackId by mutableStateOf(1L)
        composeTestRule.setContent {
            SonoraTheme {
                Box(modifier = Modifier.fillMaxSize()) {
                    androidx.compose.material3.Button(onClick = { clicked = true }) {
                        Text("Tap underneath")
                    }
                    com.example.core.designsystem.SonoraCornerLightBulbOverlay(
                        trackKey = trackId,
                        accentColor = androidx.compose.ui.graphics.Color(0xFF29B6F6),
                        isDark = true,
                        reduceMotion = false
                    )
                }
            }
        }

        composeTestRule.onNodeWithText("Tap underneath").performClick()
        assertTrue("Lightbulb overlay must never intercept touches", clicked)
        trackId = 2L
        composeTestRule.waitForIdle()
    }
}

