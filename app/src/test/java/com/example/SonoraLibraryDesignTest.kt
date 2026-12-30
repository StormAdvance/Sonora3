package com.example

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.designsystem.FontPresetId
import com.example.core.designsystem.SonoraColorEngine
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.sonoraHeavyWeight
import com.example.core.designsystem.sonoraTypography
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.NavTab
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.tags.MultiValueConfig
import com.example.core.ui.LocalSonoraSelectionHostState
import com.example.core.ui.SonoraFloatingBottomBar
import com.example.core.ui.SonoraSelectionActionBar
import com.example.core.ui.SonoraSelectionBarOverlayHost
import com.example.core.ui.SonoraSelectionHostState
import com.example.feature.library.EntityDetailScreen
import com.example.feature.library.EntityKind
import com.example.feature.library.EntityPageTarget
import com.example.feature.player.SonoraPlayerOverlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs
import kotlin.math.hypot

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class SonoraLibraryDesignTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleTrack(
        id: Long,
        title: String = "Track $id",
        artist: String = "Artist One",
        album: String = "Album One",
        genre: String = "Electronic",
        year: Int = 2024,
        trackNumber: Int? = id.toInt(),
        durationMs: Long = 185_000L
    ) = TrackEntity(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        mediaStoreId = id,
        displayName = "$title.flac",
        title = title,
        artist = artist,
        albumArtist = artist,
        album = album,
        albumId = 10L + id,
        genre = genre,
        composer = "",
        year = year,
        trackNumber = trackNumber,
        discNumber = 1,
        durationMs = durationMs,
        sizeBytes = 24_000_000L,
        mimeType = "audio/flac",
        formatExtension = "flac",
        bitrateKbps = 900,
        sampleRateHz = 44100,
        bitDepth = 16,
        folderPath = "Music/$album",
        folderName = album,
        filePath = "/storage/emulated/0/Music/$album/$title.flac",
        dateAddedEpochSec = 1_700_000_000L + id,
        lastModifiedMs = 1_700_000_000_000L + id,
        fingerprint = "fp_$id",
        normalizedSearchText = "$title $artist $album $genre".lowercase()
    )

    private fun sampleQueueItem(id: Long = 1L) = QueueItem(
        instanceId = id,
        trackId = id,
        contentUri = "content://media/external/audio/media/$id",
        fingerprint = "fp_$id",
        title = "Queued Track $id",
        artist = "Artist One",
        album = "Album One",
        albumId = 10L + id,
        filePath = "/storage/emulated/0/Music/Track$id.flac",
        formatExtension = "flac",
        durationMs = 200_000L,
        sampleRateHz = 44100,
        bitrateKbps = 900
    )

    @Test
    fun `header glow uses tone 70 light and tone 35 dark with high saturation`() {
        val accent = Color(0xFF00BFA5)
        val lightGlow = SonoraColorEngine.headerGlowColor(accent, isDark = false)
        val darkGlow = SonoraColorEngine.headerGlowColor(accent, isDark = true)

        val lightLab = SonoraColorEngine.colorToOklab(lightGlow)
        val darkLab = SonoraColorEngine.colorToOklab(darkGlow)

        // SonoraColorEngine maps tone T -> L = (T / 100) * 0.94 + 0.04
        val expectedLightL = (70f / 100f) * 0.94f + 0.04f
        val expectedDarkL = (35f / 100f) * 0.94f + 0.04f
        assertTrue("Light glow L=${lightLab[0]} expected ~$expectedLightL", abs(lightLab[0] - expectedLightL) < 0.04f)
        assertTrue("Dark glow L=${darkLab[0]} expected ~$expectedDarkL", abs(darkLab[0] - expectedDarkL) < 0.04f)

        val lightChroma = hypot(lightLab[1], lightLab[2])
        val darkChroma = hypot(darkLab[1], darkLab[2])
        assertTrue("Light glow should be saturated (chroma=$lightChroma)", lightChroma > 0.08f)
        assertTrue("Dark glow should be saturated (chroma=$darkChroma)", darkChroma > 0.08f)
    }

    @Test
    fun `typography uses 40sp weight 900 displayLarge and Black for every font preset`() {
        for (preset in FontPresetId.entries) {
            assertEquals(FontWeight.Black, sonoraHeavyWeight(preset))
            val typo = sonoraTypography(preset)
            assertEquals(40.sp, typo.displayLarge.fontSize)
            assertEquals(FontWeight.Black, typo.displayLarge.fontWeight)
        }
    }

    @Test
    fun `fifty quick tab switches and player open close cycles keep bottom bar responsive`() {
        val tabs = listOf(NavTab.HOME, NavTab.SONGS, NavTab.ALBUMS, NavTab.ARTISTS)
        var currentTab by mutableStateOf(NavTab.HOME)
        var expandCounter by mutableIntStateOf(0)
        var collapseCounter by mutableIntStateOf(0)
        var selectionCount by mutableIntStateOf(0)
        val playback = PlaybackUiState(
            isConnected = true,
            queue = listOf(sampleQueueItem(1L), sampleQueueItem(2L)),
            currentIndex = 0,
            isPlaying = false,
            playWhenReady = false,
            durationMs = 200_000L
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            val hostState = remember { SonoraSelectionHostState() }
            SonoraTheme(themeConfig = ThemeConfig(themeMode = ThemeMode.LIGHT)) {
                CompositionLocalProvider(LocalSonoraSelectionHostState provides hostState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedVisibility(
                            visible = !hostState.visible,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            SonoraFloatingBottomBar(
                                visibleTabs = tabs,
                                selectedTab = currentTab,
                                isSearchSelected = false,
                                onSelectTab = { currentTab = it },
                                onRetapTab = { currentTab = it },
                                onOpenSearch = {},
                                onLongPressEditTabs = {}
                            )
                        }
                        SonoraPlayerOverlay(
                            playback = playback,
                            particlesEnabled = false,
                            bottomBarInsetDp = 88.dp,
                            expandRequestCounter = expandCounter,
                            collapseRequestCounter = collapseCounter,
                            queueSortOption = ListSortOption(),
                            onQueueSortChange = {},
                            onTogglePlayPause = {},
                            onSeekTo = {},
                            onNext = {},
                            onPrevious = {},
                            onSelectQueueIndex = {},
                            onMoveQueueItem = { _, _ -> },
                            onRemoveQueueItem = {},
                            onUndoQueue = {},
                            onCycleShuffle = {},
                            onCycleRepeat = {},
                            onToggleFavorite = {},
                            onAccentColor = {},
                            onOpenLyrics = {},
                            onLocateFile = {},
                            onOpenSleepTimer = {},
                            onOpenAudioEngine = {}
                        )
                        SonoraSelectionActionBar(
                            selectedCount = selectionCount,
                            totalCount = 5,
                            onClear = { selectionCount = 0 },
                            onSelectAll = { selectionCount = 5 }
                        )
                        SonoraSelectionBarOverlayHost(
                            hostState = hostState,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        // 50 quick tab switches (advancing only 32ms per switch so taps occur mid-animation)
        for (i in 1..50) {
            val target = tabs[i % tabs.size]
            composeRule.onNodeWithTag("nav_tab_${target.id}", useUnmergedTree = true).performClick()
            composeRule.mainClock.advanceTimeBy(32L)
            assertEquals("Tab switch $i failed", target, currentTab)
        }

        // 50 rapid player open/close cycles, asserting bottom bar responds after each close
        for (i in 1..50) {
            expandCounter++
            composeRule.mainClock.advanceTimeBy(64L) // mid-opening
            collapseCounter++
            composeRule.mainClock.advanceTimeBy(600L) // settle collapsed
            composeRule.waitForIdle()

            val target = tabs[(i + 1) % tabs.size]
            composeRule.onNodeWithTag("nav_tab_${target.id}", useUnmergedTree = true).performClick()
            composeRule.mainClock.advanceTimeBy(16L)
            assertEquals("Bottom bar unresponsive after player cycle $i", target, currentTab)
        }
    }

    @Test
    fun `multi select bar replaces bottom bar animates count and exposes required actions`() {
        var selectedCount by mutableIntStateOf(0)
        var playNextClicks = 0
        var addPlaylistClicks = 0
        var shareClicks = 0
        var selectAllClicks = 0
        var removeClicks = 0

        composeRule.setContent {
            val hostState = remember { SonoraSelectionHostState() }
            SonoraTheme(themeConfig = ThemeConfig(themeMode = ThemeMode.DARK)) {
                CompositionLocalProvider(LocalSonoraSelectionHostState provides hostState) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedVisibility(
                            visible = !hostState.visible,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            SonoraFloatingBottomBar(
                                visibleTabs = listOf(NavTab.HOME, NavTab.SONGS),
                                selectedTab = NavTab.SONGS,
                                isSearchSelected = false,
                                onSelectTab = {},
                                onOpenSearch = {},
                                onLongPressEditTabs = {}
                            )
                        }
                        SonoraSelectionActionBar(
                            selectedCount = selectedCount,
                            totalCount = 4,
                            onClear = { selectedCount = 0 },
                            onSelectAll = {
                                selectAllClicks++
                                selectedCount = 4
                            },
                            onPlayNext = { playNextClicks++ },
                            onAddToPlaylist = { addPlaylistClicks++ },
                            onShare = { shareClicks++ },
                            onRemove = { removeClicks++ }
                        )
                        SonoraSelectionBarOverlayHost(
                            hostState = hostState,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )
                    }
                }
            }
        }

        // Initially bottom bar visible, selection bar absent
        composeRule.onNodeWithTag("floating_bottom_bar").assertIsDisplayed()
        assertTrue(composeRule.onAllNodesWithTag("selection_action_bar").fetchSemanticsNodes().isEmpty())

        // Enter selection mode -> replaces bottom bar
        selectedCount = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selection_action_bar").assertIsDisplayed()
        composeRule.onNodeWithTag("selection_count_number", useUnmergedTree = true).assertTextEquals("1")
        assertTrue(composeRule.onAllNodesWithTag("floating_bottom_bar").fetchSemanticsNodes().isEmpty())

        // Change count -> updates text
        selectedCount = 3
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("selection_count_number", useUnmergedTree = true).assertTextEquals("3")

        // Invoke Play next, Add to playlist, Share, More -> Remove
        composeRule.onNodeWithTag("sel_play_next").performClick()
        composeRule.onNodeWithTag("sel_add_playlist").performClick()
        composeRule.onNodeWithTag("sel_share").performClick()
        composeRule.onNodeWithTag("sel_more").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("sel_remove").performClick()
        composeRule.waitForIdle()

        assertEquals(1, playNextClicks)
        assertEquals(1, addPlaylistClicks)
        assertEquals(1, shareClicks)
        assertEquals(1, removeClicks)

        // Clear restores bottom bar and removes selection bar after exit animation
        composeRule.onNodeWithTag("selection_clear_button").performClick()
        composeRule.waitForIdle()
        assertEquals(0, selectedCount)
        composeRule.onNodeWithTag("floating_bottom_bar").assertIsDisplayed()
    }

    @Test
    fun `shared entity detail screen renders album artist and genre in light and dark themes`() {
        val tracks = listOf(
            sampleTrack(1L, title = "Dawn", artist = "Aria", album = "Horizon", genre = "Synthwave", year = 2025, trackNumber = 1),
            sampleTrack(2L, title = "Noon", artist = "Aria", album = "Horizon", genre = "Synthwave", year = 2025, trackNumber = 2),
            sampleTrack(3L, title = "Dusk", artist = "Sol", album = "Echoes", genre = "Synthwave", year = 2023, trackNumber = 1)
        )

        var target by mutableStateOf(EntityPageTarget(EntityKind.ALBUM, "Horizon"))
        var themeMode by mutableStateOf(ThemeMode.LIGHT)

        composeRule.setContent {
            SonoraTheme(themeConfig = ThemeConfig(themeMode = themeMode)) {
                EntityDetailScreen(
                    target = target,
                    allTracks = tracks,
                    multiValueConfig = MultiValueConfig(),
                    onPlayTracks = { _, _ -> },
                    onOpenAlbum = {},
                    onOpenArtist = {},
                    onBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Album (Light)
        composeRule.onNodeWithTag("entity_hero_title").assertTextEquals("Horizon")
        composeRule.onNodeWithText("2025", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("entity_play_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("entity_shuffle_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("entity_favorite_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("entity_track_row_1").assertIsDisplayed()
        composeRule.onNodeWithTag("entity_track_menu_1").assertIsDisplayed()

        // Artist (Dark)
        themeMode = ThemeMode.DARK
        target = EntityPageTarget(EntityKind.ARTIST, "Aria")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entity_hero_title").assertTextEquals("Aria")
        composeRule.onNodeWithText("Albums").assertIsDisplayed()
        composeRule.onNodeWithTag("entity_album_card_horizon").assertIsDisplayed()
        composeRule.onNodeWithText("Songs").assertIsDisplayed()

        // Genre (Light)
        themeMode = ThemeMode.LIGHT
        target = EntityPageTarget(EntityKind.GENRE, "Synthwave")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entity_hero_title").assertTextEquals("Synthwave")
        composeRule.onNodeWithText("Artists").assertIsDisplayed()
        composeRule.onNodeWithTag("entity_artist_circle_aria").assertIsDisplayed()
        composeRule.onNodeWithText("Albums").assertIsDisplayed()
        composeRule.onNodeWithTag("entity_album_card_horizon").assertIsDisplayed()
        composeRule.onNodeWithTag("entity_album_card_echoes").assertIsDisplayed()
        composeRule.onNodeWithTag("entity_detail_list").performScrollToNode(
            androidx.compose.ui.test.hasText("Songs")
        )
        composeRule.onNodeWithText("Songs").assertIsDisplayed()
    }
}
