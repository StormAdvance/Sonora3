package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import coil3.request.Options
import coil3.size.Size
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.designsystem.AlbumArtGestureAction
import com.example.core.designsystem.GestureConfig
import com.example.core.designsystem.NowPlayingDesignId
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.TrackTransitionId
import com.example.core.ui.ArtworkDiskCache
import com.example.core.ui.SonoraArtKey
import com.example.core.ui.SonoraArtKeyer
import com.example.feature.player.CoverFlipMode
import com.example.feature.player.GestureAwareArtworkBox
import com.example.feature.player.LocalNowPlayingStageContext
import com.example.feature.player.NowPlayingCallbacks
import com.example.feature.player.NowPlayingDesignStage
import com.example.feature.player.NowPlayingStageContext
import com.example.feature.player.computeQueueIdentity
import com.example.feature.player.resolveTrackTransition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class SonoraArtGesturesAndTransitionsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun testContext() = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun sampleItem(
        instanceId: Long,
        trackId: Long,
        title: String,
        artist: String = "Artist",
        album: String = "Album",
        durationMs: Long = 180_000L
    ) = QueueItem(
        instanceId = instanceId,
        trackId = trackId,
        contentUri = "content://media/external/audio/media/$trackId",
        fingerprint = "fp_$trackId",
        title = title,
        artist = artist,
        album = album,
        albumId = trackId * 10L,
        filePath = "/music/$trackId.mp3",
        formatExtension = "mp3",
        durationMs = durationMs,
        sampleRateHz = 44100,
        bitrateKbps = 320,
        year = 2024,
        dateAddedEpochSec = 1000L,
        lastModifiedMs = 2000L + trackId,
        sizeBytes = 5_000_000L + trackId
    )

    private fun noopCallbacks() = NowPlayingCallbacks(
        onCollapse = {},
        onTogglePlayPause = {},
        onNext = {},
        onPrevious = {},
        onSeekTo = {},
        onCycleShuffle = {},
        onCycleRepeat = {},
        onLongPressRepeat = {},
        onToggleFavorite = {},
        onOpenQueue = {},
        onOpenLyrics = {},
        onOpenStats = {},
        onOpenOrganize = {},
        onOpenSongInfo = {},
        onOpenDesignPicker = {},
        onOpenArtist = {},
        onOpenAlbum = {}
    )

    @Test
    fun artKeyerProducesDistinctKeysWhenSongIdAndTimestampsAreZero() {
        val keyer = SonoraArtKeyer()
        val options = Options(context = testContext(), size = Size(168, 168))

        val uriA = SonoraArtKey(contentUri = "content://audio/1", filePath = null, albumId = null, maxPx = 168)
        val uriB = SonoraArtKey(contentUri = "content://audio/2", filePath = null, albumId = null, maxPx = 168)
        assertNotEquals(keyer.key(uriA, options), keyer.key(uriB, options))

        val pathA = SonoraArtKey(contentUri = null, filePath = "/music/a.flac", albumId = null, maxPx = 168)
        val pathB = SonoraArtKey(contentUri = null, filePath = "/music/b.flac", albumId = null, maxPx = 168)
        assertNotEquals(keyer.key(pathA, options), keyer.key(pathB, options))

        val albumA = SonoraArtKey(contentUri = null, filePath = null, albumId = 101L, maxPx = 168)
        val albumB = SonoraArtKey(contentUri = null, filePath = null, albumId = 202L, maxPx = 168)
        assertNotEquals(keyer.key(albumA, options), keyer.key(albumB, options))

        val thumbKey = keyer.key(uriA.copy(skipThumbnailCache = false), options)
        val fullKey = keyer.key(uriA.copy(skipThumbnailCache = true), options)
        assertNotEquals(thumbKey, fullKey)
    }

    @Test
    fun themeConfigJsonRoundTripsMotionTransitionBgAndGestures() {
        val original = ThemeConfig(
            reduceMotion = true,
            trackTransition = TrackTransitionId.CUBE,
            expressiveBgStrength = 0.42f,
            gestures = GestureConfig(
                singleTap = AlbumArtGestureAction.LYRICS,
                doubleTap = AlbumArtGestureAction.BOOKMARK_MOMENT,
                longPress = AlbumArtGestureAction.FLIP_INFO_CARD
            )
        )

        val restored = ThemeConfig.fromJson(original.toJson())

        assertTrue(restored.reduceMotion)
        assertEquals(TrackTransitionId.CUBE, restored.trackTransition)
        assertEquals(0.42f, restored.expressiveBgStrength, 0.0001f)
        assertEquals(original.gestures, restored.gestures)
    }

    @Test
    fun resolveTrackTransitionPassesConcreteThroughAndMapsRandomDeterministically() {
        for (style in TrackTransitionId.concrete) {
            assertEquals(style, resolveTrackTransition(style, trackIndex = 0))
            assertEquals(style, resolveTrackTransition(style, trackIndex = 7))
        }

        val first = resolveTrackTransition(TrackTransitionId.RANDOM, trackIndex = 3)
        val repeat = resolveTrackTransition(TrackTransitionId.RANDOM, trackIndex = 3)
        assertEquals(first, repeat)
        assertNotEquals(TrackTransitionId.RANDOM, first)
        assertTrue(first in TrackTransitionId.concrete)
    }

    @Test
    fun gestureAwareArtworkBoxDispatchesConfiguredTapDoubleTapLongPressAndFlipBack() {
        val item = sampleItem(instanceId = 1L, trackId = 10L, title = "Track One")
        val actions = mutableListOf<AlbumArtGestureAction>()
        var flipMode by mutableStateOf(CoverFlipMode.NONE)
        val customGestures = GestureConfig(
            singleTap = AlbumArtGestureAction.PLAY_PAUSE,
            doubleTap = AlbumArtGestureAction.FAVORITE,
            longPress = AlbumArtGestureAction.OPTIONS_MENU
        )

        composeRule.setContent {
            SonoraTheme(themeConfig = ThemeConfig(gestures = customGestures, reduceMotion = true)) {
                GestureAwareArtworkBox(
                    item = item,
                    shape = RoundedCornerShape(24.dp),
                    flipMode = flipMode,
                    lyricSnippet = "Hello world",
                    genre = "Indie",
                    controlsEnabled = true,
                    onAction = { action -> actions.add(action) },
                    modifier = Modifier.size(200.dp)
                ) {
                    Box(modifier = Modifier.size(200.dp))
                }
            }
        }

        val node = composeRule.onNodeWithTag("np_gesture_artwork_box")

        // Single tap waits past double-tap timeout
        node.performTouchInput {
            down(Offset(centerX, centerY))
            up()
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()
        assertEquals(listOf(AlbumArtGestureAction.PLAY_PAUSE), actions)

        // Double tap
        actions.clear()
        node.performTouchInput {
            down(Offset(centerX, centerY))
            up()
            advanceEventTime(60L)
            down(Offset(centerX, centerY))
            up()
        }
        composeRule.mainClock.advanceTimeBy(150L)
        composeRule.waitForIdle()
        assertEquals(listOf(AlbumArtGestureAction.FAVORITE), actions)

        // Long press
        actions.clear()
        node.performTouchInput {
            down(Offset(centerX, centerY))
            advanceEventTime(750L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.waitForIdle()
        assertEquals(listOf(AlbumArtGestureAction.OPTIONS_MENU), actions)

        // Flip back on tap when flipped to LYRICS
        actions.clear()
        composeRule.runOnIdle { flipMode = CoverFlipMode.LYRICS }
        composeRule.waitForIdle()
        node.performTouchInput {
            down(Offset(centerX, centerY))
            up()
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()
        assertEquals(listOf(AlbumArtGestureAction.LYRICS), actions)

        // Flip back on tap when flipped to INFO
        actions.clear()
        composeRule.runOnIdle { flipMode = CoverFlipMode.INFO }
        composeRule.waitForIdle()
        node.performTouchInput {
            down(Offset(centerX, centerY))
            up()
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.waitForIdle()
        assertEquals(listOf(AlbumArtGestureAction.FLIP_INFO_CARD), actions)
    }

    @Test
    fun nowPlayingDesignStageRendersForAllTrackTransitionStyles() {
        val queue = listOf(
            sampleItem(instanceId = 1L, trackId = 1L, title = "First Song", durationMs = 233_000L),
            sampleItem(instanceId = 2L, trackId = 2L, title = "Second Song", durationMs = 167_000L)
        )
        val playback = PlaybackUiState(
            queue = queue,
            currentIndex = 0,
            isPlaying = false,
            playWhenReady = false,
            positionMs = 1_000L,
            durationMs = 233_000L
        )
        var selectedTransition by mutableStateOf(TrackTransitionId.SLIDE)

        composeRule.setContent {
            SonoraTheme(
                themeConfig = ThemeConfig(
                    trackTransition = selectedTransition,
                    reduceMotion = false
                )
            ) {
                CompositionLocalProvider(
                    LocalNowPlayingStageContext provides NowPlayingStageContext(
                        queue = queue,
                        currentQueueIndex = 0,
                        controlsEnabled = true
                    )
                ) {
                    NowPlayingDesignStage(
                        design = NowPlayingDesignId.EXPRESSIVE,
                        playback = playback,
                        currentItem = queue[0],
                        forwardDirection = true,
                        lyricSnippet = "Line one",
                        cb = noopCallbacks()
                    )
                }
            }
        }

        for (style in TrackTransitionId.entries) {
            composeRule.runOnIdle { selectedTransition = style }
            composeRule.waitForIdle()
            composeRule.onAllNodesWithTag("np_gesture_artwork_box").onFirst().assertExists()
        }
    }

    @Test
    fun preloadAndLayeredCoverProduceIdenticalMemoryCacheKeys() {
        val keyer = SonoraArtKeyer()
        val item = sampleItem(instanceId = 7L, trackId = 42L, title = "Cached Track")
        val thumbSize = ArtworkDiskCache.THUMB_MAX_PX
        val coverSize = ArtworkDiskCache.COVER_MAX_PX
        val thumbOptions = Options(context = testContext(), size = Size(thumbSize, thumbSize))
        val coverOptions = Options(context = testContext(), size = Size(coverSize, coverSize))

        val preloadThumb = SonoraArtKey(
            contentUri = item.contentUri,
            filePath = item.filePath,
            albumId = item.albumId,
            maxPx = thumbSize,
            songId = item.trackId,
            lastModifiedMs = item.lastModifiedMs,
            sizeBytes = item.sizeBytes,
            skipThumbnailCache = false,
            cachedPath = "/data/user/0/app/cache/thumb_42.webp"
        )
        val layeredThumb = SonoraArtKey(
            contentUri = item.contentUri,
            filePath = item.filePath,
            albumId = item.albumId,
            maxPx = thumbSize,
            songId = item.trackId,
            lastModifiedMs = item.lastModifiedMs,
            sizeBytes = item.sizeBytes,
            skipThumbnailCache = false,
            cachedPath = null
        )
        assertEquals(keyer.key(preloadThumb, thumbOptions), keyer.key(layeredThumb, thumbOptions))

        val preloadCover = SonoraArtKey(
            contentUri = item.contentUri,
            filePath = item.filePath,
            albumId = item.albumId,
            maxPx = coverSize,
            songId = item.trackId,
            lastModifiedMs = item.lastModifiedMs,
            sizeBytes = item.sizeBytes,
            skipThumbnailCache = true,
            cachedPath = "/data/user/0/app/cache/cover_42.webp"
        )
        val layeredCover = SonoraArtKey(
            contentUri = item.contentUri,
            filePath = item.filePath,
            albumId = item.albumId,
            maxPx = coverSize,
            songId = item.trackId,
            lastModifiedMs = item.lastModifiedMs,
            sizeBytes = item.sizeBytes,
            skipThumbnailCache = true,
            cachedPath = "/data/user/0/app/cache/cover_42_alt.webp"
        )
        assertEquals(keyer.key(preloadCover, coverOptions), keyer.key(layeredCover, coverOptions))
        assertNotEquals(keyer.key(preloadThumb, thumbOptions), keyer.key(preloadCover, coverOptions))
    }

    @Test
    fun computeQueueIdentityDetectsChangesBeyondFirstItem() {
        val a = sampleItem(instanceId = 1L, trackId = 1L, title = "A")
        val b = sampleItem(instanceId = 2L, trackId = 2L, title = "B")
        val c = sampleItem(instanceId = 3L, trackId = 3L, title = "C")

        val base = computeQueueIdentity(listOf(a, b))
        val reordered = computeQueueIdentity(listOf(a, c))
        val extended = computeQueueIdentity(listOf(a, b, c))
        val same = computeQueueIdentity(listOf(a, b))

        assertEquals(base, same)
        assertNotEquals(base, reordered)
        assertNotEquals(base, extended)
    }

    @Test
    fun isSettledForCurrentTrackRejectsStaleOrMismatchedTrack() {
        val oldItem = sampleItem(instanceId = 1L, trackId = 10L, title = "Old Song")
        val newItem = sampleItem(instanceId = 2L, trackId = 20L, title = "New Song")

        assertTrue(
            com.example.feature.player.isSettledForCurrentTrack(
                currentItem = newItem,
                settledInstanceId = newItem.instanceId,
                settledFingerprint = newItem.fingerprint
            )
        )
        assertTrue(
            !com.example.feature.player.isSettledForCurrentTrack(
                currentItem = newItem,
                settledInstanceId = oldItem.instanceId,
                settledFingerprint = oldItem.fingerprint
            )
        )
        assertTrue(
            !com.example.feature.player.isSettledForCurrentTrack(
                currentItem = newItem,
                settledInstanceId = newItem.instanceId,
                settledFingerprint = oldItem.fingerprint
            )
        )
        assertTrue(
            !com.example.feature.player.isSettledForCurrentTrack(
                currentItem = null,
                settledInstanceId = oldItem.instanceId,
                settledFingerprint = oldItem.fingerprint
            )
        )
    }

    @Test
    fun slideCubeFlipRoundTripThroughThemeConfigJson() {
        for (style in listOf(TrackTransitionId.SLIDE, TrackTransitionId.CUBE, TrackTransitionId.FLIP)) {
            val encoded = ThemeConfig(trackTransition = style, reduceMotion = false).toJson()
            val decoded = ThemeConfig.fromJson(encoded)
            assertEquals(style, decoded.trackTransition)
            assertTrue(!decoded.reduceMotion)
        }
    }

    @Test
    fun removedNowPlayingDesignsFallBackToExpressive() {
        assertEquals(8, NowPlayingDesignId.entries.size)
        assertEquals(NowPlayingDesignId.EXPRESSIVE, NowPlayingDesignId.fromId("lyrics_first"))
        assertEquals(NowPlayingDesignId.EXPRESSIVE, NowPlayingDesignId.fromId("split_controls"))
        assertEquals(NowPlayingDesignId.EXPRESSIVE, NowPlayingDesignId.fromId(null))
        assertEquals(NowPlayingDesignId.CASSETTE, NowPlayingDesignId.fromId("cassette"))
    }
}
