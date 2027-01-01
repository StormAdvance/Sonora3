package com.example.feature.player

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.designsystem.AlbumArtGestureAction
import com.example.core.designsystem.NowPlayingDesignId
import com.example.core.designsystem.SonoraAnimatedBackground
import com.example.core.designsystem.SonoraArtworkPalette
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.miniPlayerArtShape
import com.example.core.designsystem.sonoraGlass
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import com.example.core.library.sorting.ListSortOption
import com.example.core.ui.ArtworkDiskCache
import com.example.core.ui.ArtworkPreloader
import com.example.core.ui.LocalArtworkCacheMap
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.squishyPress
import com.example.feature.more.NowPlayingDesignsSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

enum class PlayerSheetValue { COLLAPSED, EXPANDED }

enum class QueueSheetValue { CLOSED, PARTIAL, FULL }

/**
 * Mini Player ↔ Full-Screen Now Playing sheet transition driven by ONE continuous progress value (0..1):
 * - Full-screen Now Playing layer starts at the exact mini player Y position and slides up via graphicsLayer.
 * - Fades 0→1 during the first 30% of motion while mini player content fades out 1→0.
 * - Top corners start rounded (28dp) and become square (0dp) at full screen.
 * - Shares [onTransitionStateChanged] with MainActivity for behind-screen parallax (-15% Y, scale 0.95, 40% black dim).
 * - Settles with a no-bounce spring (short tail) and supports Android Predictive Back.
 * - Pre-composes Now Playing so nothing heavy instantiates mid-opening; controls become interactive from 80% open.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SonoraPlayerOverlay(
    playback: PlaybackUiState,
    particlesEnabled: Boolean,
    bottomBarInsetDp: Dp,
    expandRequestCounter: Int,
    collapseRequestCounter: Int = 0,
    queueSortOption: ListSortOption,
    onQueueSortChange: (ListSortOption) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onUndoQueue: () -> Unit,
    onCycleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAccentColor: (Color?) -> Unit,
    onOpenLyrics: () -> Unit,
    onLocateFile: (QueueItem) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    modifier: Modifier = Modifier,
    lyricsOpenRequestCounter: Int = 0,
    onLyricsCoveringChanged: (Boolean) -> Unit = {},
    lyricsLayerContent: (@Composable (enableBackHandler: Boolean, onModeChanged: (Int) -> Unit, onClose: () -> Unit) -> Unit)? = null,
    artworkPalette: SonoraArtworkPalette? = null,
    onTransitionStateChanged: (progressProvider: () -> Float, travelPx: Float) -> Unit = { _, _ -> },
    onCycleAbLoop: () -> String = { "A-B loop toggled" },
    onSetRepeatMode: (SonoraRepeatMode) -> Unit = { onCycleRepeat() },
    onSetRepeatNCount: (Int) -> Unit = {},
    onSetLoopA: () -> Unit = {},
    onSetLoopB: () -> Unit = {},
    onClearLoop: () -> Unit = {},
    trackStats: TrackPlayStatsSummary = TrackPlayStatsSummary(),
    trackPlayEvents: List<PlayEventEntity> = emptyList(),
    trackRating: Float = 0f,
    trackBookmarks: List<BookmarkEntity> = emptyList(),
    allTags: List<TagEntity> = emptyList(),
    assignedTagIds: Set<Long> = emptySet(),
    allMoods: List<MoodEntity> = emptyList(),
    assignedMoodIds: Set<Long> = emptySet(),
    trackNotes: List<NoteEntity> = emptyList(),
    trackGenre: String = "",
    trackComposer: String = "",
    lyricSnippet: String? = null,
    hasLyrics: Boolean = false,
    onSetRating: (Float) -> Unit = {},
    onAddBookmark: (Long, String) -> Unit = { _, _ -> },
    onDeleteBookmark: (Long) -> Unit = {},
    onToggleTag: (Long) -> Unit = {},
    onCreateTag: (String) -> Unit = {},
    onToggleMood: (Long) -> Unit = {},
    onAddNote: (String, Long?) -> Unit = { _, _ -> },
    onDeleteNote: (Long) -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    onOpenAlbum: (String) -> Unit = {},
    onOpenYear: (Int) -> Unit = {},
    onOpenGenre: (String) -> Unit = {},
    onOpenComposer: (String) -> Unit = {},
    onOpenMood: (String) -> Unit = {},
    onOpenFolder: (String) -> Unit = {},
    onPlayNextCurrent: (QueueItem) -> Unit = {},
    onAddToQueueCurrent: (QueueItem) -> Unit = {},
    onAddToPlaylistCurrent: (QueueItem) -> Unit = {},
    onAddToPlaylistQueueItems: (List<QueueItem>) -> Unit = { items -> items.firstOrNull()?.let(onAddToPlaylistCurrent) },
    onDeleteCurrentTrack: (QueueItem) -> Unit = {},
    onSelectNowPlayingDesign: (NowPlayingDesignId) -> Unit = {},
    positionMsProvider: (() -> Long)? = null,
    durationMsProvider: (() -> Long)? = null,
    onScrollingChanged: (Boolean) -> Unit = {},
    onFullScreenVisibilityChanged: (Boolean) -> Unit = {},
    onRestartTrack: () -> Unit = { onSeekTo(0L) },
    trackAlbumArtist: String = "",
    trackNumber: Int? = null,
    trackDiscNumber: Int? = null,
    trackPersonalState: com.example.core.library.data.db.TrackPersonalStateEntity? = null,
    onRemoveDuplicatesQueue: () -> Unit = {},
    onClearPlayedQueue: () -> Unit = {},
    onClearUpcomingQueue: () -> Unit = {},
    onReshuffleUpcomingQueue: () -> Unit = {},
    onLoadSimilarSuggestions: (suspend () -> List<com.example.core.audio.playback.SimilarTrackRecommendation>)? = null,
    onAddSimilarTracks: (List<com.example.core.library.data.db.TrackEntity>, Boolean) -> Unit = { _, _ -> },
    savedAbLoops: List<com.example.core.library.data.db.SavedAbLoopEntity> = emptyList(),
    onSaveAbLoop: (String, Long, Long, Float) -> Unit = { _, _, _, _ -> },
    onApplyAbLoop: (com.example.core.library.data.db.SavedAbLoopEntity) -> Unit = {},
    onDeleteAbLoop: (Long) -> Unit = {},
    onSetTrimPoints: (Long, Long) -> Unit = { _, _ -> },
    onAddNoteWithPhoto: (String, Long?, String?) -> Unit = { b, ts, _ -> onAddNote(b, ts) },
    onSetShuffleMode: (com.example.core.audio.playback.SonoraShuffleMode) -> Unit = { onCycleShuffle() },
    buttonsConfig: com.example.core.library.data.prefs.NowPlayingButtonsConfig = com.example.core.library.data.prefs.NowPlayingButtonsConfig.Default,
    editButtonsRequestCounter: Int = 0,
    onUpdateButtonsConfig: (com.example.core.library.data.prefs.NowPlayingButtonsConfig) -> Unit = {},
    onAddToCanvasCurrent: (QueueItem) -> Unit = {},
    playbackSpeed: Float = 1f,
    pitchSemitones: Float = 0f,
    linkSpeedAndPitch: Boolean = false,
    onSetPlaybackParams: (Float, Float, Boolean) -> Unit = { _, _, _ -> }
) {
    SideEffect {
        com.example.core.debug.SonoraTransitionProbe.recordRecomposition("SonoraPlayerOverlay")
    }
    val currentItem = playback.currentItem
    if (currentItem == null) {
        DisposableEffect(Unit) {
            onTransitionStateChanged({ 0f }, 1f)
            onFullScreenVisibilityChanged(false)
            onDispose {}
        }
        return
    }

    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tokens = SonoraTheme.tokens
    val config = tokens.themeConfig

    val cacheMap = LocalArtworkCacheMap.current
    val queueIdentity = remember(playback.queue) { computeQueueIdentity(playback.queue) }
    var displayedPage by remember { mutableIntStateOf(playback.currentIndex) }
    var settledPage by remember { mutableIntStateOf(playback.currentIndex) }
    LaunchedEffect(queueIdentity, playback.queue.size, playback.currentIndex) {
        if (playback.queue.isNotEmpty()) {
            val safeIdx = playback.currentIndex.coerceIn(0, playback.queue.lastIndex)
            displayedPage = safeIdx
            if (settledPage !in playback.queue.indices || kotlin.math.abs(safeIdx - settledPage) > 2) {
                settledPage = safeIdx
            } else if (settledPage != safeIdx) {
                // Let the lightweight cover slide finish before updating the heavy full-screen background tint.
                delay(450L)
                settledPage = safeIdx
            }
        }
    }
    val displayedItem = playback.queue.getOrNull(displayedPage) ?: currentItem
    val settledItem = playback.queue.getOrNull(settledPage) ?: currentItem
    val settledPalette = remember(settledItem.trackId, settledItem.lastModifiedMs, settledItem.sizeBytes, cacheMap, artworkPalette, tokens.accentSeedColor) {
        val cached = if (settledItem.trackId > 0L) {
            cacheMap[settledItem.trackId]?.takeIf {
                it.matchesFile(settledItem.lastModifiedMs, settledItem.sizeBytes) ||
                    (settledItem.lastModifiedMs == 0L && settledItem.sizeBytes == 0L)
            }
        } else null
        when {
            cached != null && cached.hasArt -> cached.toArtworkPalette(tokens.accentSeedColor)
            cached != null && !cached.hasArt -> SonoraArtworkPalette.fromAccent(tokens.accentSeedColor)
            settledItem.trackId == currentItem.trackId -> artworkPalette
            else -> SonoraArtworkPalette.fromAccent(tokens.accentSeedColor)
        }
    }
    val displayedAccent = remember(settledPalette, tokens.accentSeedColor) {
        if (settledPalette != null && settledPalette.isFromArtwork) settledPalette.vibrant
        else tokens.accentSeedColor
    }

    // Neighbor cover preloading is handled once in SonoraPlayerController after the transition settles.

    val decay = rememberSplineBasedDecay<Float>()
    val currentDensity by rememberUpdatedState(density)
    val sheetDragInteractionSource = remember { MutableInteractionSource() }
    val isSheetDragging by sheetDragInteractionSource.collectIsDraggedAsState()
    val draggableState = remember {
        lateinit var state: AnchoredDraggableState<PlayerSheetValue>
        state = AnchoredDraggableState(
            initialValue = PlayerSheetValue.COLLAPSED,
            positionalThreshold = { dist: Float ->
                if (state.currentValue == PlayerSheetValue.COLLAPSED) dist * 0.12f else dist * 0.28f
            },
            velocityThreshold = { with(currentDensity) { 100.dp.toPx() } },
            snapAnimationSpec = spring(
                dampingRatio = 0.78f,
                stiffness = 380f,
                visibilityThreshold = 0.5f
            ),
            decayAnimationSpec = decay
        )
        state
    }
    var playerDragStartOffset by remember { mutableStateOf<Float?>(null) }
    var playerDragStartValue by remember { mutableStateOf(PlayerSheetValue.COLLAPSED) }
    val miniBounce = remember { Animatable(1f) }
    var wasExpanded by remember { mutableStateOf(false) }
    LaunchedEffect(draggableState.currentValue) {
        if (draggableState.currentValue == PlayerSheetValue.EXPANDED) {
            wasExpanded = true
        } else if (wasExpanded && draggableState.currentValue == PlayerSheetValue.COLLAPSED) {
            wasExpanded = false
            miniBounce.snapTo(1.04f)
            miniBounce.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.52f, stiffness = 420f)
            )
        }
    }

    var showQueueSheet by remember { mutableStateOf(false) }
    val queueDecay = rememberSplineBasedDecay<Float>()
    val queueBounceSpec = remember(config.reduceMotion) {
        if (config.reduceMotion) tween<Float>(durationMillis = 120)
        else spring<Float>(dampingRatio = 0.65f, stiffness = 340f, visibilityThreshold = 0.5f)
    }
    val queueDraggableState = remember(queueBounceSpec) {
        AnchoredDraggableState(
            initialValue = QueueSheetValue.CLOSED,
            positionalThreshold = { dist: Float -> dist * 0.25f },
            velocityThreshold = { with(currentDensity) { 120.dp.toPx() } },
            snapAnimationSpec = queueBounceSpec,
            decayAnimationSpec = queueDecay
        )
    }
    val queueListState = rememberLazyListState()
    var prePositionedForOpen by remember { mutableStateOf(false) }
    var showStatsPopup by remember { mutableStateOf(false) }
    var showRepeatSheet by remember { mutableStateOf(false) }
    var showOrganizeSheet by remember { mutableStateOf(false) }
    var showSongInfoSheet by remember { mutableStateOf(false) }
    var showDesignPickerSheet by remember { mutableStateOf(false) }
    var showOptionsDialog by remember { mutableStateOf(false) }
    var showFullscreenArtwork by remember { mutableStateOf(false) }
    var showQuoteCardDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var isEditingButtons by remember { mutableStateOf(false) }
    var lastHandledEditButtonsReq by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(editButtonsRequestCounter) {
        if (editButtonsRequestCounter > lastHandledEditButtonsReq) {
            lastHandledEditButtonsReq = editButtonsRequestCounter
            draggableState.animateTo(PlayerSheetValue.EXPANDED)
            isEditingButtons = true
        }
    }
    var showLyricsLayer by remember { mutableStateOf(false) }
    var lyricsMode by remember { mutableIntStateOf(0) }
    var lastHandledLyricsReq by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val lyricsProgress = remember { Animatable(0f) }
    var coverFlipMode by remember { mutableStateOf(CoverFlipMode.NONE) }
    var heartBurstCounter by remember { mutableIntStateOf(0) }
    var rippleCounter by remember { mutableIntStateOf(0) }
    var gestureFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentItem.instanceId) {
        coverFlipMode = CoverFlipMode.NONE
    }
    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(1300L)
            gestureFeedback = null
        }
    }

    val openLyrics: () -> Unit = {
        showLyricsLayer = true
        scope.launch {
            if (config.reduceMotion) {
                lyricsProgress.snapTo(1f)
            } else {
                lyricsProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 300f)
                )
            }
        }
    }
    val closeLyrics: () -> Unit = {
        scope.launch {
            if (config.reduceMotion) {
                lyricsProgress.snapTo(0f)
            } else {
                lyricsProgress.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 300f)
                )
            }
            showLyricsLayer = false
            lyricsMode = 0
        }
    }

    LaunchedEffect(lyricsOpenRequestCounter) {
        if (lyricsOpenRequestCounter > lastHandledLyricsReq) {
            lastHandledLyricsReq = lyricsOpenRequestCounter
            if (lyricsLayerContent != null) {
                openLyrics()
            }
        }
    }

    val collapse: () -> Unit = {
        scope.launch { draggableState.animateTo(PlayerSheetValue.COLLAPSED) }
    }
    val expand: () -> Unit = {
        scope.launch { draggableState.animateTo(PlayerSheetValue.EXPANDED) }
    }

    LaunchedEffect(expandRequestCounter) {
        if (expandRequestCounter > 0) draggableState.animateTo(PlayerSheetValue.EXPANDED)
    }
    LaunchedEffect(collapseRequestCounter) {
        if (collapseRequestCounter > 0) draggableState.animateTo(PlayerSheetValue.COLLAPSED)
    }

    val queueProgressValue: () -> Float = remember(queueDraggableState) {
        {
            val closed = queueDraggableState.anchors.positionOf(QueueSheetValue.CLOSED)
            val partial = queueDraggableState.anchors.positionOf(QueueSheetValue.PARTIAL)
            val off = queueDraggableState.offset
            if (closed.isNaN() || partial.isNaN() || off.isNaN() || closed <= partial) {
                if (queueDraggableState.currentValue == QueueSheetValue.CLOSED) 0f else 1f
            } else {
                // Soft dim ramps 0->1 between CLOSED and PARTIAL, stays 1 from PARTIAL to FULL.
                ((closed - off) / (closed - partial)).coerceIn(0f, 1f)
            }
        }
    }

    val openQueue: () -> Unit = {
        val wasClosed = !showQueueSheet || queueDraggableState.currentValue == QueueSheetValue.CLOSED
        showQueueSheet = true
        scope.launch {
            if (wasClosed && !prePositionedForOpen && playback.queue.isNotEmpty()) {
                val targetIdx = (playback.currentIndex - 1).coerceIn(0, playback.queue.lastIndex)
                queueListState.scrollToItem(targetIdx)
                prePositionedForOpen = true
            }
            if (config.reduceMotion) {
                queueDraggableState.animateTo(QueueSheetValue.PARTIAL, tween(100))
            } else {
                queueDraggableState.animateTo(QueueSheetValue.PARTIAL)
            }
        }
    }
    val closeQueue: () -> Unit = {
        scope.launch {
            if (config.reduceMotion) {
                queueDraggableState.animateTo(QueueSheetValue.CLOSED, tween(100))
            } else {
                queueDraggableState.animateTo(QueueSheetValue.CLOSED)
            }
            showQueueSheet = false
            prePositionedForOpen = false
        }
    }
    val settleQueue: (Float, QueueSheetValue?) -> Unit = { velocityYPxPerSec, startedAt ->
        val closedPos = queueDraggableState.anchors.positionOf(QueueSheetValue.CLOSED)
        val partialPos = queueDraggableState.anchors.positionOf(QueueSheetValue.PARTIAL)
        val fullPos = queueDraggableState.anchors.positionOf(QueueSheetValue.FULL)
        val off = queueDraggableState.offset
        if (closedPos.isNaN() || partialPos.isNaN() || fullPos.isNaN() || off.isNaN()) {
            closeQueue()
        } else {
            val openThresholdPx = with(density) { 64.dp.toPx() }
            val origin = startedAt ?: queueDraggableState.currentValue
            val target = when {
                // Strong fast flicks can jump two steps directly
                velocityYPxPerSec < -1800f -> QueueSheetValue.FULL
                velocityYPxPerSec > 1800f -> QueueSheetValue.CLOSED
                origin == QueueSheetValue.CLOSED -> when {
                    velocityYPxPerSec < -240f -> QueueSheetValue.PARTIAL
                    (closedPos - off) >= openThresholdPx -> QueueSheetValue.PARTIAL
                    else -> QueueSheetValue.CLOSED
                }
                origin == QueueSheetValue.PARTIAL -> when {
                    velocityYPxPerSec < -300f -> QueueSheetValue.FULL
                    velocityYPxPerSec > 300f -> QueueSheetValue.CLOSED
                    off < (partialPos + fullPos) * 0.5f -> QueueSheetValue.FULL
                    off > (partialPos + closedPos) * 0.5f -> QueueSheetValue.CLOSED
                    else -> QueueSheetValue.PARTIAL
                }
                else -> when {
                    velocityYPxPerSec > 300f -> QueueSheetValue.PARTIAL
                    off > fullPos + openThresholdPx -> QueueSheetValue.PARTIAL
                    else -> QueueSheetValue.FULL
                }
            }
            scope.launch {
                val spec = if (config.reduceMotion) tween<Float>(100)
                else spring(dampingRatio = 0.65f, stiffness = 340f, visibilityThreshold = 0.5f)
                queueDraggableState.animateTo(target, spec)
                if (target == QueueSheetValue.CLOSED) {
                    showQueueSheet = false
                    prePositionedForOpen = false
                }
            }
        }
    }

    val isExpanded by remember {
        derivedStateOf {
            draggableState.currentValue == PlayerSheetValue.EXPANDED ||
                draggableState.targetValue == PlayerSheetValue.EXPANDED
        }
    }
    val isLyricsVisible by remember {
        derivedStateOf { showLyricsLayer || lyricsProgress.value > 0.005f }
    }
    val isQueueVisible by remember {
        derivedStateOf {
            showQueueSheet ||
                queueDraggableState.currentValue != QueueSheetValue.CLOSED ||
                queueProgressValue() > 0.005f
        }
    }
    LaunchedEffect(isLyricsVisible) {
        onLyricsCoveringChanged(isLyricsVisible)
    }

    val hasBlockingModalOpen = showStatsPopup || showRepeatSheet ||
        showOrganizeSheet || showSongInfoSheet || showDesignPickerSheet ||
        showOptionsDialog || showFullscreenArtwork
    val hasModalOpen = hasBlockingModalOpen || showQueueSheet

    // Predictive Back priority: dialogs/modals > queue (FULL->PARTIAL->CLOSED) > lyrics > Now Playing.
    PredictiveBackHandler(enabled = isQueueVisible && !hasBlockingModalOpen) { backEvents: Flow<BackEventCompat> ->
        val startOffset = queueDraggableState.offset
        val closedPos = queueDraggableState.anchors.positionOf(QueueSheetValue.CLOSED)
        val partialPos = queueDraggableState.anchors.positionOf(QueueSheetValue.PARTIAL)
        val startValue = queueDraggableState.currentValue
        val targetValue = if (startValue == QueueSheetValue.FULL) QueueSheetValue.PARTIAL else QueueSheetValue.CLOSED
        val targetPos = if (targetValue == QueueSheetValue.PARTIAL) partialPos else closedPos
        if (startOffset.isNaN() || targetPos.isNaN()) {
            try {
                backEvents.collect { }
                closeQueue()
            } catch (_: CancellationException) {
                scope.launch { queueDraggableState.animateTo(startValue) }
            }
            return@PredictiveBackHandler
        }
        var lastOffset = startOffset
        try {
            backEvents.collect { event ->
                val next = lerp(startOffset, targetPos, event.progress)
                queueDraggableState.dispatchRawDelta(next - lastOffset)
                lastOffset = next
            }
            val spec = if (config.reduceMotion) tween<Float>(100)
            else spring(dampingRatio = 0.65f, stiffness = 340f, visibilityThreshold = 0.5f)
            queueDraggableState.animateTo(targetValue, spec)
            if (targetValue == QueueSheetValue.CLOSED) {
                showQueueSheet = false
                prePositionedForOpen = false
            }
        } catch (_: CancellationException) {
            queueDraggableState.animateTo(startValue)
        }
    }

    PredictiveBackHandler(enabled = isLyricsVisible && !hasModalOpen && lyricsMode == 0) { backEvents: Flow<BackEventCompat> ->
        android.util.Log.d("SonoraBack", "SonoraPlayerOverlay Lyrics PredictiveBackHandler started")
        try {
            backEvents.collect { event ->
                lyricsProgress.snapTo((1f - event.progress).coerceIn(0f, 1f))
            }
            android.util.Log.d("SonoraBack", "SonoraPlayerOverlay Lyrics PredictiveBackHandler committed close")
            if (config.reduceMotion) {
                lyricsProgress.snapTo(0f)
            } else {
                lyricsProgress.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 300f))
            }
            showLyricsLayer = false
            lyricsMode = 0
        } catch (_: CancellationException) {
            android.util.Log.d("SonoraBack", "SonoraPlayerOverlay Lyrics PredictiveBackHandler cancelled")
            lyricsProgress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 300f))
        }
    }

    // Predictive Back scrubs the exact same continuous progress value smoothly.
    // Modals/sheets and the lyrics layer have higher priority and handle Back before Now Playing collapses.
    PredictiveBackHandler(enabled = isExpanded && !hasModalOpen && !isLyricsVisible) { backEvents: Flow<BackEventCompat> ->
        android.util.Log.d("SonoraBack", "SonoraPlayerOverlay PredictiveBackHandler started (isExpanded=$isExpanded)")
        val expandedOffset = draggableState.anchors.positionOf(PlayerSheetValue.EXPANDED)
        val collapsedOffset = draggableState.anchors.positionOf(PlayerSheetValue.COLLAPSED)
        if (expandedOffset.isNaN() || collapsedOffset.isNaN()) {
            try {
                backEvents.collect { }
                draggableState.animateTo(PlayerSheetValue.COLLAPSED)
            } catch (_: CancellationException) {
                draggableState.animateTo(PlayerSheetValue.EXPANDED)
            }
            return@PredictiveBackHandler
        }
        var lastOffset = if (draggableState.offset.isNaN()) expandedOffset else draggableState.offset
        try {
            backEvents.collect { event ->
                val targetPx = lerp(expandedOffset, collapsedOffset, event.progress)
                val delta = targetPx - lastOffset
                lastOffset = targetPx
                draggableState.dispatchRawDelta(delta)
            }
            android.util.Log.d("SonoraBack", "SonoraPlayerOverlay PredictiveBackHandler committed collapse")
            draggableState.animateTo(PlayerSheetValue.COLLAPSED)
        } catch (_: CancellationException) {
            android.util.Log.d("SonoraBack", "SonoraPlayerOverlay PredictiveBackHandler cancelled")
            draggableState.animateTo(PlayerSheetValue.EXPANDED)
        }
    }

    val handleArtAction: (AlbumArtGestureAction) -> Unit = { action ->
        when (action) {
            AlbumArtGestureAction.OPTIONS_MENU -> showOptionsDialog = true
            AlbumArtGestureAction.SONG_STATS -> showStatsPopup = true
            AlbumArtGestureAction.ADD_TO_PLAYLIST -> onAddToPlaylistCurrent(currentItem)
            AlbumArtGestureAction.FAVORITE -> {
                onToggleFavorite()
                heartBurstCounter++
                gestureFeedback = if (!playback.isCurrentFavorite) "Added to Favorites" else "Removed from Favorites"
            }
            AlbumArtGestureAction.PLAY_PAUSE -> {
                onTogglePlayPause()
                rippleCounter++
                gestureFeedback = if (playback.playWhenReady) "Paused" else "Playing"
            }
            AlbumArtGestureAction.LYRICS -> {
                coverFlipMode = if (coverFlipMode == CoverFlipMode.LYRICS) CoverFlipMode.NONE else CoverFlipMode.LYRICS
            }
            AlbumArtGestureAction.NOTES_AND_MOOD -> showOrganizeSheet = true
            AlbumArtGestureAction.FLIP_INFO_CARD -> {
                coverFlipMode = if (coverFlipMode == CoverFlipMode.INFO) CoverFlipMode.NONE else CoverFlipMode.INFO
            }
            AlbumArtGestureAction.BOOKMARK_MOMENT -> {
                val pos = positionMsProvider?.invoke() ?: playback.positionMs
                onAddBookmark(pos, "Moment at ${com.example.core.ui.formatDuration(pos)}")
                gestureFeedback = "Bookmark saved"
            }
            AlbumArtGestureAction.AB_REPEAT -> {
                gestureFeedback = onCycleAbLoop()
            }
            AlbumArtGestureAction.SLEEP_AFTER_SONG -> {
                val turningOn = playback.repeatMode != SonoraRepeatMode.STOP_AFTER_TRACK
                onSetRepeatMode(if (turningOn) SonoraRepeatMode.STOP_AFTER_TRACK else SonoraRepeatMode.OFF)
                gestureFeedback = if (turningOn) "Sleep after this song" else "Sleep after song off"
            }
            AlbumArtGestureAction.FULLSCREEN_ARTWORK -> showFullscreenArtwork = true
            AlbumArtGestureAction.DO_NOTHING -> Unit
        }
    }

    val latestOnArtAction by rememberUpdatedState(handleArtAction)
    val latestOnSelectQueueIndex by rememberUpdatedState(onSelectQueueIndex)
    val latestOnNext by rememberUpdatedState(onNext)
    val latestOnPrevious by rememberUpdatedState(onPrevious)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullHeightDp = maxHeight
        val fullHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val navBarBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val miniHeightDp = 70.dp
        val miniHeightPx = with(density) { miniHeightDp.toPx() }
        val miniBottomOffsetPx = with(density) { (bottomBarInsetDp + navBarBottomDp + 6.dp).toPx() }
        val miniTopPx = (fullHeightPx - miniBottomOffsetPx - miniHeightPx).coerceAtLeast(1f)
        val corner28Px = with(density) { 28.dp.toPx() }
        val lyricsParallaxShiftPx = with(density) { 24.dp.toPx() }

        val statusBarTopPx = with(density) { WindowInsets.statusBars.asPaddingValues().calculateTopPadding().toPx() }
        val queueFullTopPx = statusBarTopPx + with(density) { 12.dp.toPx() }
        val queuePartialTopPx = (fullHeightPx * 0.35f).coerceAtLeast(queueFullTopPx + 120f)
        val queueClosedTopPx = fullHeightPx

        LaunchedEffect(miniTopPx) {
            draggableState.updateAnchors(
                newAnchors = DraggableAnchors {
                    PlayerSheetValue.COLLAPSED at miniTopPx
                    PlayerSheetValue.EXPANDED at 0f
                },
                newTarget = draggableState.currentValue
            )
        }
        LaunchedEffect(queueClosedTopPx, queuePartialTopPx, queueFullTopPx) {
            queueDraggableState.updateAnchors(
                newAnchors = DraggableAnchors {
                    QueueSheetValue.CLOSED at queueClosedTopPx
                    QueueSheetValue.PARTIAL at queuePartialTopPx
                    QueueSheetValue.FULL at queueFullTopPx
                },
                newTarget = queueDraggableState.currentValue
            )
        }

        // Safety settle: if no finger is down, no animation is running, and the offset rests
        // between anchors (e.g., after an interrupted drag or resize), settle to nearest anchor.
        LaunchedEffect(isSheetDragging, draggableState.isAnimationRunning, miniTopPx) {
            if (!isSheetDragging && !draggableState.isAnimationRunning) {
                val off = draggableState.offset
                if (!off.isNaN() && off > 2f && off < miniTopPx - 2f) {
                    val target = if (off < miniTopPx * 0.5f) {
                        PlayerSheetValue.EXPANDED
                    } else {
                        PlayerSheetValue.COLLAPSED
                    }
                    draggableState.animateTo(target)
                }
            }
        }

        // Unclamped raw progress allows spring overshoot (dampingRatio 0.75) to breathe past 0/1.
        val rawProgressProvider: () -> Float = remember(draggableState, miniTopPx) {
            {
                val off = if (draggableState.offset.isNaN()) miniTopPx else draggableState.offset
                1f - (off / miniTopPx)
            }
        }
        // Clamped normalized progress (0 = collapsed, 1 = expanded) for corners/alpha/parallax/scrim.
        val progressProvider: () -> Float = remember(rawProgressProvider) {
            { rawProgressProvider().coerceIn(0f, 1f) }
        }
        val coverEntranceScaleProvider: () -> Float = remember(progressProvider) {
            { lerp(0.85f, 1f, progressProvider()) }
        }
        val controlsEntryProvider: () -> Float = remember(progressProvider) {
            { ((progressProvider() - 0.4f) / 0.6f).coerceIn(0f, 1f) }
        }

        DisposableEffect(progressProvider, miniTopPx) {
            onTransitionStateChanged(progressProvider, miniTopPx)
            onDispose { onTransitionStateChanged({ 0f }, 1f) }
        }

        // Controls unlock immediately at 80% open.
        val controlsEnabled by remember {
            derivedStateOf { progressProvider() >= 0.80f }
        }
        val miniInteractive by remember {
            derivedStateOf { progressProvider() < 0.20f }
        }
        // Keep mini player composed while dragging so the drag node is NEVER torn down mid-swipe.
        val miniVisible by remember {
            derivedStateOf {
                isSheetDragging ||
                    progressProvider() < 0.35f ||
                    draggableState.targetValue == PlayerSheetValue.COLLAPSED
            }
        }
        val isFullScreenVisible by remember(miniTopPx) {
            derivedStateOf {
                val off = draggableState.offset
                val movedFromCollapsed = !off.isNaN() && (miniTopPx - off) > 2f
                movedFromCollapsed ||
                    draggableState.currentValue == PlayerSheetValue.EXPANDED ||
                    draggableState.targetValue == PlayerSheetValue.EXPANDED
            }
        }
        val bgAnimActive by remember {
            derivedStateOf { progressProvider() > 0.25f }
        }
        val blockBehindTouches by remember {
            derivedStateOf { progressProvider() >= 0.80f }
        }
        LaunchedEffect(isFullScreenVisible) {
            onFullScreenVisibilityChanged(isFullScreenVisible)
        }

        val cs = MaterialTheme.colorScheme
        val miniArtShape = remember(config.shapes) { config.shapes.miniPlayerArtShape() }
        val miniPillShape = remember { RoundedCornerShape(28.dp) }

        // Invisible touch blocker once >=80% open so nothing behind receives stray touches.
        if (blockBehindTouches) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
            )
        }

        val npQueueOpenSlopPx = with(density) { 12.dp.toPx() }
        var routingToQueue by remember { mutableStateOf(false) }
        var queueDragStartValue by remember { mutableStateOf<QueueSheetValue?>(null) }
        val latestPlaybackQueueSize by rememberUpdatedState(playback.queue.size)
        val latestCurrentIndex by rememberUpdatedState(playback.currentIndex)
        val unifiedVerticalDragState = rememberDraggableState { delta ->
            val currentOffset = if (draggableState.offset.isNaN()) miniTopPx else draggableState.offset
            val npExpanded = draggableState.currentValue == PlayerSheetValue.EXPANDED || currentOffset <= npQueueOpenSlopPx
            val qp = queueProgressValue()
            val wantsQueue = routingToQueue || qp > 0.001f || (npExpanded && delta < 0f && !isLyricsVisible)
            if (wantsQueue && !isLyricsVisible) {
                if (!routingToQueue) {
                    routingToQueue = true
                    queueDragStartValue = queueDraggableState.currentValue
                    android.util.Log.d("SonoraQueueDrag", "Start queue drag from NP (offset=$currentOffset, delta=$delta, start=$queueDragStartValue)")
                }
                if (!showQueueSheet) {
                    showQueueSheet = true
                    if (!prePositionedForOpen && latestPlaybackQueueSize > 0) {
                        prePositionedForOpen = true
                        val idx = (latestCurrentIndex - 1).coerceIn(0, latestPlaybackQueueSize - 1)
                        scope.launch { queueListState.scrollToItem(idx) }
                    }
                }
                queueDraggableState.dispatchRawDelta(delta)
            } else {
                routingToQueue = false
                draggableState.dispatchRawDelta(delta)
            }
        }

        val queueHeaderDragState = rememberDraggableState { delta ->
            queueDraggableState.dispatchRawDelta(delta)
        }
        val queueNestedScrollConnection = remember(queueDraggableState, queueFullTopPx) {
            object : NestedScrollConnection {
                override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                    val off = queueDraggableState.offset
                    // While not yet FULL, vertical drags move the sheet (never scroll the list).
                    if (!off.isNaN() && off > queueFullTopPx + 1.5f && available.y != 0f) {
                        val consumed = queueDraggableState.dispatchRawDelta(available.y)
                        return Offset(0f, consumed)
                    }
                    return Offset.Zero
                }

                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource
                ): Offset {
                    // When the list is already scrolled to the top, downward drag pulls the sheet down (FULL->PARTIAL->CLOSED).
                    if (available.y > 0f && source == NestedScrollSource.UserInput && !queueListState.canScrollBackward) {
                        val consumedSheet = queueDraggableState.dispatchRawDelta(available.y)
                        return Offset(0f, consumedSheet)
                    }
                    return Offset.Zero
                }

                override suspend fun onPreFling(available: Velocity): Velocity {
                    val off = queueDraggableState.offset
                    if (!off.isNaN() && off > queueFullTopPx + 1.5f) {
                        settleQueue(available.y, null)
                        return available
                    }
                    return Velocity.Zero
                }
            }
        }

        // FULL-SCREEN NOW PLAYING LAYER — leaves composition completely when collapsed & settled
        // so it can NEVER sit transparently over the bottom bar or intercept taps.
        if (isFullScreenVisible) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val rawP = rawProgressProvider()
                    val p = rawP.coerceIn(0f, 1f)
                    // Only LYRICS applies scale, parallax, and rounded corners behind itself.
                    // The queue overlay uses ONLY a soft dim scrim so no rectangle appears behind it.
                    val lyricsDepth = lyricsProgress.value.coerceIn(0f, 1f)
                    val npScale = lerp(1f, 0.92f, lyricsDepth)
                    scaleX = npScale
                    scaleY = npScale
                    translationY = lerp(miniTopPx, 0f, rawP) - (lyricsParallaxShiftPx * lyricsDepth)
                    alpha = (p / 0.28f).coerceIn(0f, 1f)
                    if (p < 0.995f || lyricsDepth > 0.005f) {
                        val corner = maxOf(lerp(corner28Px, 0f, p), corner28Px * lyricsDepth)
                        shape = RoundedCornerShape(
                            topStart = corner,
                            topEnd = corner,
                            bottomEnd = 0f,
                            bottomStart = 0f
                        )
                        clip = true
                    } else {
                        clip = false
                    }
                }
                .then(
                    if (isLyricsVisible || isQueueVisible) Modifier.clearAndSetSemantics {}
                    else Modifier
                )
                .draggable(
                    state = unifiedVerticalDragState,
                    orientation = Orientation.Vertical,
                    enabled = !isLyricsVisible && !isQueueVisible,
                    interactionSource = sheetDragInteractionSource,
                    onDragStarted = {
                        routingToQueue = false
                        queueDragStartValue = queueDraggableState.currentValue
                    },
                    onDragStopped = { velocity ->
                        if (routingToQueue || queueProgressValue() > 0.001f) {
                            val startVal = queueDragStartValue
                            routingToQueue = false
                            queueDragStartValue = null
                            settleQueue(velocity, startVal)
                        } else {
                            scope.launch { draggableState.settle(velocity) }
                        }
                    }
                )
        ) {
            // Animated background extends 80dp below screen to cover spring bounce overshoot.
            // Uses settledItem/settledPalette so expensive blur/shader backgrounds don't stutter mid-swipe.
            SonoraAnimatedBackground(
                style = config.backgroundStyle,
                intensity = config.backgroundIntensity,
                speed = config.backgroundSpeed,
                artUri = settledItem.contentUri,
                artFilePath = settledItem.filePath,
                artAlbumId = settledItem.albumId,
                artSongId = settledItem.trackId,
                artLastModifiedMs = settledItem.lastModifiedMs,
                artSizeBytes = settledItem.sizeBytes,
                artworkPalette = settledPalette,
                isPlaying = playback.playWhenReady,
                active = bgAnimActive,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(fullHeightDp + 80.dp)
            )

            val callbacks = remember(
                onTogglePlayPause, onNext, onPrevious, onSeekTo,
                onCycleShuffle, onSetShuffleMode, onCycleRepeat, onToggleFavorite,
                onOpenLyrics, onOpenArtist, onOpenAlbum, onOpenGenre,
                onSetRating, onRestartTrack, currentItem, onOpenAudioEngine,
                onAddToPlaylistCurrent, onAddToCanvasCurrent, onOpenSleepTimer
            ) {
                NowPlayingCallbacks(
                    onCollapse = collapse,
                    onTogglePlayPause = onTogglePlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekTo = onSeekTo,
                    onCycleShuffle = onCycleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onLongPressRepeat = { showRepeatSheet = true },
                    onToggleFavorite = onToggleFavorite,
                    onOpenQueue = openQueue,
                    onOpenLyrics = {
                        if (lyricsLayerContent != null) openLyrics() else { collapse(); onOpenLyrics() }
                    },
                    onOpenStats = { showStatsPopup = true },
                    onOpenOrganize = { showOrganizeSheet = true },
                    onOpenSongInfo = { showSongInfoSheet = true },
                    onOpenDesignPicker = { showDesignPickerSheet = true },
                    onOpenArtist = { artist -> onOpenArtist(artist) },
                    onOpenAlbum = { album -> collapse(); onOpenAlbum(album) },
                    onRestartTrack = {
                        onRestartTrack()
                        gestureFeedback = "Restarted"
                    },
                    onOpenGenre = { g -> onOpenGenre(g) },
                    onSetRatingHalfStars = { half -> onSetRating(half / 2f) },
                    onSetShuffleMode = onSetShuffleMode,
                    onOpenSleepTimer = onOpenSleepTimer,
                    onCycleAbLoop = { gestureFeedback = onCycleAbLoop() },
                    onOpenQuoteCard = { showQuoteCardDialog = true },
                    onOpenEqualizer = { collapse(); onOpenAudioEngine() },
                    onAddToPlaylist = { onAddToPlaylistCurrent(currentItem) },
                    onAddToCanvas = { onAddToCanvasCurrent(currentItem) },
                    onAddQuickBookmark = {
                        val pos = positionMsProvider?.invoke() ?: playback.positionMs
                        onAddBookmark(pos, "Moment at ${com.example.core.ui.formatDuration(pos)}")
                        gestureFeedback = "Bookmark saved"
                    },
                    onShareTrack = {
                        runCatching {
                            val sendIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    "${currentItem.title} — ${currentItem.artist.ifBlank { "Unknown artist" }}"
                                )
                            }
                            context.startActivity(android.content.Intent.createChooser(sendIntent, "Share song"))
                        }
                    },
                    onOpenPlaybackSpeed = { showSpeedDialog = true }
                )
            }

            val metaPreview = remember(allMoods, assignedMoodIds, allTags, assignedTagIds, trackNotes) {
                NowPlayingMetaPreview(
                    moods = allMoods.filter { it.id in assignedMoodIds },
                    tags = allTags.filter { it.id in assignedTagIds },
                    notes = trackNotes
                )
            }

            val bookmarkFractions = remember(trackBookmarks, currentItem.durationMs, playback.durationMs) {
                val dur = (currentItem.durationMs.takeIf { it > 0L } ?: playback.durationMs).coerceAtLeast(1L).toFloat()
                trackBookmarks.map { (it.positionMs / dur).coerceIn(0f, 1f) }
            }

            val latestCoverEntranceScaleProvider by rememberUpdatedState(coverEntranceScaleProvider)
            val latestControlsEntryProvider by rememberUpdatedState(controlsEntryProvider)
            val latestOnScrollingChanged by rememberUpdatedState(onScrollingChanged)
            val latestPosProvider by rememberUpdatedState(positionMsProvider)
            val latestDurProvider by rememberUpdatedState(durationMsProvider)

            val stageContext = remember {
                NowPlayingStageContext(
                    controlsEnabled = controlsEnabled,
                    bookmarkFractions = bookmarkFractions,
                    flipMode = coverFlipMode,
                    lyricSnippet = lyricSnippet,
                    genre = trackGenre,
                    composer = trackComposer,
                    albumArtist = trackAlbumArtist,
                    trackNumber = trackNumber,
                    discNumber = trackDiscNumber,
                    personalState = trackPersonalState,
                    heartBurstCounter = heartBurstCounter,
                    rippleCounter = rippleCounter,
                    queue = playback.queue,
                    currentQueueIndex = playback.currentIndex,
                    displayAccentColor = displayedAccent,
                    onSelectQueueIndex = { idx -> latestOnSelectQueueIndex(idx) },
                    onDisplayedPageChanged = { page -> displayedPage = page },
                    onSettledPageChanged = { page -> settledPage = page },
                    onScrollingChanged = { scrolling -> latestOnScrollingChanged(scrolling) },
                    coverEntranceScaleProvider = { latestCoverEntranceScaleProvider() },
                    controlsEntryProvider = { latestControlsEntryProvider() },
                    positionMsProvider = { latestPosProvider?.invoke() ?: playback.positionMs },
                    durationMsProvider = { latestDurProvider?.invoke() ?: playback.durationMs },
                    onArtAction = { action -> latestOnArtAction(action) },
                    onSwipeNext = { latestOnNext() },
                    onSwipePrev = { latestOnPrevious() },
                    isPlaying = playback.playWhenReady,
                    buttonsConfig = buttonsConfig,
                    isEditingButtons = isEditingButtons,
                    onUpdateButtonsConfig = onUpdateButtonsConfig,
                    onEnterEditButtonsMode = { isEditingButtons = true },
                    onExitEditButtonsMode = { isEditingButtons = false }
                )
            }
            SideEffect {
                stageContext.controlsEnabled = controlsEnabled
                stageContext.bookmarkFractions = bookmarkFractions
                stageContext.flipMode = coverFlipMode
                stageContext.lyricSnippet = lyricSnippet
                stageContext.genre = trackGenre
                stageContext.composer = trackComposer
                stageContext.albumArtist = trackAlbumArtist
                stageContext.trackNumber = trackNumber
                stageContext.discNumber = trackDiscNumber
                stageContext.personalState = trackPersonalState
                stageContext.heartBurstCounter = heartBurstCounter
                stageContext.rippleCounter = rippleCounter
                stageContext.queue = playback.queue
                stageContext.currentQueueIndex = playback.currentIndex
                stageContext.displayAccentColor = displayedAccent
                stageContext.isPlaying = playback.playWhenReady
                stageContext.buttonsConfig = buttonsConfig
                stageContext.isEditingButtons = isEditingButtons
            }

            CompositionLocalProvider(LocalNowPlayingStageContext provides stageContext) {
                NowPlayingDesignStage(
                    design = config.nowPlayingDesign,
                    playback = playback,
                    currentItem = displayedItem,
                    forwardDirection = playback.lastTransitionForward,
                    lyricSnippet = lyricSnippet,
                    cb = callbacks,
                    metaPreview = metaPreview,
                    hasLyrics = hasLyrics || !lyricSnippet.isNullOrBlank(),
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Short on-screen confirmation pill after album art gestures
            GestureConfirmationPill(
                message = gestureFeedback,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 112.dp)
                    .zIndex(20f)
            )

            // Soft dim scrim over Now Playing while lyrics or queue slide up.
            if (isLyricsVisible || isQueueVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(30f)
                        .graphicsLayer {
                            val depth = maxOf(
                                lyricsProgress.value.coerceIn(0f, 1f) * 0.48f,
                                queueProgressValue().coerceIn(0f, 1f) * 0.42f
                            )
                            alpha = depth
                        }
                        .background(Color.Black)
                        .then(
                            if (isQueueVisible && !isLyricsVisible) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = closeQueue
                                )
                            } else Modifier
                        )
                )
            }
        }
        }

        // MINI PLAYER BAR — sits at collapsed Y, fades out over the first 30% of opening and leaves composition once faded.
        if (miniVisible) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(miniHeightDp)
                .graphicsLayer {
                    val p = progressProvider()
                    translationY = miniTopPx
                    alpha = (1f - (p / 0.30f)).coerceIn(0f, 1f)
                    val b = miniBounce.value
                    scaleX = b
                    scaleY = b
                }
                .sonoraGlass(
                    shape = miniPillShape,
                    tintColor = cs.surfaceContainerHigh,
                    allowLens = true
                )
                .draggable(
                    state = rememberDraggableState { delta ->
                        draggableState.dispatchRawDelta(delta)
                    },
                    orientation = Orientation.Vertical,
                    enabled = true,
                    interactionSource = sheetDragInteractionSource,
                    onDragStarted = {
                        playerDragStartOffset = if (draggableState.offset.isNaN()) miniTopPx else draggableState.offset
                        playerDragStartValue = draggableState.currentValue
                    },
                    onDragStopped = { velocity ->
                        val curOff = if (draggableState.offset.isNaN()) miniTopPx else draggableState.offset
                        val startOff = playerDragStartOffset ?: miniTopPx
                        val startVal = playerDragStartValue
                        playerDragStartOffset = null
                        val openDragThresholdPx = with(density) { 48.dp.toPx() }
                        val draggedUpPx = (startOff - curOff).coerceAtLeast(0f)
                        val target = if (startVal == PlayerSheetValue.COLLAPSED) {
                            // 48dp upward drag OR any upward flick expands immediately.
                            if (draggedUpPx >= openDragThresholdPx || velocity < -220f) {
                                PlayerSheetValue.EXPANDED
                            } else {
                                PlayerSheetValue.COLLAPSED
                            }
                        } else {
                            // Preserve existing closing feel (~28% drag or downward fling).
                            val closeDragPx = (curOff - startOff).coerceAtLeast(0f)
                            if (closeDragPx >= miniTopPx * 0.28f || velocity > with(density) { 100.dp.toPx() }) {
                                PlayerSheetValue.COLLAPSED
                            } else {
                                PlayerSheetValue.EXPANDED
                            }
                        }
                        android.util.Log.d(
                            "SonoraPlayerDrag",
                            "mini settle: startVal=$startVal draggedUpPx=$draggedUpPx threshold=$openDragThresholdPx vel=$velocity -> $target"
                        )
                        scope.launch { draggableState.animateTo(target) }
                    }
                )
                .clickable(enabled = miniInteractive, onClick = expand)
                .testTag("mini_player_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = 10.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SonoraArtwork(
                    contentUri = currentItem.contentUri,
                    filePath = currentItem.filePath,
                    albumId = currentItem.albumId,
                    contentDescription = currentItem.title,
                    songId = currentItem.trackId,
                    lastModifiedMs = currentItem.lastModifiedMs,
                    sizeBytes = currentItem.sizeBytes,
                    shape = miniArtShape,
                    iconSize = 20.dp,
                    maxDecodePx = ArtworkDiskCache.THUMB_MAX_PX,
                    modifier = Modifier.size(50.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = currentItem.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (!config.reduceMotion) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier
                    )
                    Text(
                        text = currentItem.artist.ifBlank { "Unknown artist" },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = if (!config.reduceMotion) Modifier.basicMarquee(iterations = Int.MAX_VALUE) else Modifier
                    )
                }
                val miniPlayInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .squishyPress(miniPlayInteraction)
                        .clip(CircleShape)
                        .background(cs.primary)
                        .combinedClickable(
                            enabled = miniInteractive,
                            interactionSource = miniPlayInteraction,
                            indication = androidx.compose.material3.ripple(bounded = true),
                            onClick = onTogglePlayPause,
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onRestartTrack()
                                gestureFeedback = "Restarted"
                            }
                        )
                        .testTag("mini_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.playWhenReady) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playback.playWhenReady) "Pause (hold to restart)" else "Play (hold to restart)",
                        tint = cs.onPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            MiniPlayerProgressBar(
                positionMsProvider = positionMsProvider ?: { playback.positionMs },
                durationMsProvider = durationMsProvider ?: { playback.durationMs },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }
        }

        // LYRICS OVERLAY LAYER — slides up over Now Playing (or over the active page when collapsed)
        // driven by one Animatable progress so Predictive Back smoothly scrubs only lyrics.
        if (isLyricsVisible && lyricsLayerContent != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(50f)
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                            }
                        }
                    }
            ) {
                if (!isFullScreenVisible) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = lyricsProgress.value.coerceIn(0f, 1f) * 0.45f
                            }
                            .background(Color.Black)
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val lp = lyricsProgress.value
                            translationY = (1f - lp) * fullHeightPx
                            alpha = (lp / 0.16f).coerceIn(0f, 1f)
                            if (lp < 0.995f) {
                                val corner = lerp(corner28Px, 0f, lp.coerceIn(0f, 1f))
                                shape = RoundedCornerShape(
                                    topStart = corner,
                                    topEnd = corner,
                                    bottomEnd = 0f,
                                    bottomStart = 0f
                                )
                                clip = true
                            } else {
                                clip = false
                            }
                        }
                ) {
                    lyricsLayerContent(
                        /* enableBackHandler = */ false,
                        /* onModeChanged = */ { lyricsMode = it },
                        /* onClose = */ closeLyrics
                    )
                }
            }
        }

        // SWIPE-UP QUEUE OVERLAY LAYER — 3-height AnchoredDraggable (CLOSED -> PARTIAL ~65% -> FULL)
        // with bounce (damping 0.65), bottom overshoot fill (no gap), and nested scroll handoff.
        if (isQueueVisible) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(45f)
            ) {
                // Tap dimmed area above the partial queue sheet to dismiss.
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = closeQueue
                        )
                )
                val sheetBottomOvershootDp = 160.dp
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(fullHeightDp + sheetBottomOvershootDp)
                        .graphicsLayer {
                            val off = queueDraggableState.offset
                            translationY = if (off.isNaN()) queueClosedTopPx else off
                        }
                        .testTag("np_queue_overlay_sheet")
                ) {
                    // Solid backdrop extending past screen bottom so spring overshoot never shows a gap.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                            .background(cs.surfaceContainerLow)
                    )
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = cs.surfaceContainerLow,
                        shadowElevation = 12.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((fullHeightDp - with(density) { queueFullTopPx.toDp() }).coerceAtLeast(320.dp))
                    ) {
                        QueueSheetOverlayContent(
                            queue = playback.queue,
                            currentIndex = playback.currentIndex,
                            canUndo = playback.canUndoQueue,
                            sortOption = queueSortOption,
                            onSortChange = onQueueSortChange,
                            onSelectIndex = onSelectQueueIndex,
                            onMoveItem = onMoveQueueItem,
                            onRemoveItem = onRemoveQueueItem,
                            onUndo = onUndoQueue,
                            onPlayNextItems = { items -> items.asReversed().forEach { onPlayNextCurrent(it) } },
                            onAddToPlaylistItems = { items -> if (items.isNotEmpty()) onAddToPlaylistQueueItems(items) },
                            onSaveQueueAsPlaylist = { items -> if (items.isNotEmpty()) onAddToPlaylistQueueItems(items) },
                            onRemoveDuplicates = onRemoveDuplicatesQueue,
                            onClearPlayed = onClearPlayedQueue,
                            onClearUpcoming = onClearUpcomingQueue,
                            onReshuffleUpcoming = onReshuffleUpcomingQueue,
                            onStopAfterSong = {
                                val turningOn = playback.repeatMode != SonoraRepeatMode.STOP_AFTER_TRACK
                                onSetRepeatMode(if (turningOn) SonoraRepeatMode.STOP_AFTER_TRACK else SonoraRepeatMode.OFF)
                                gestureFeedback = if (turningOn) "Stopping after this song" else "Stop after song off"
                            },
                            onLoadSimilarSuggestions = onLoadSimilarSuggestions,
                            onAddSimilarTracks = onAddSimilarTracks,
                            listState = queueListState,
                            showDragPill = true,
                            fillAvailableHeight = true,
                            headerDragModifier = Modifier.draggable(
                                state = queueHeaderDragState,
                                orientation = Orientation.Vertical,
                                onDragStarted = { queueDragStartValue = queueDraggableState.currentValue },
                                onDragStopped = { velocity ->
                                    val s = queueDragStartValue
                                    queueDragStartValue = null
                                    settleQueue(velocity, s)
                                }
                            ),
                            listNestedScrollModifier = Modifier.nestedScroll(queueNestedScrollConnection),
                            onDismiss = closeQueue
                        )
                    }
                }
            }
        }
    }

    if (showOptionsDialog) {
        NowPlayingOptionsDialog(
            item = currentItem,
            onAddToPlaylist = { onAddToPlaylistCurrent(currentItem) },
            onPlayNext = { onPlayNextCurrent(currentItem) },
            onAddToQueue = { onAddToQueueCurrent(currentItem) },
            onGoToAlbum = { collapse(); onOpenAlbum(currentItem.album) },
            onGoToArtist = { onOpenArtist(currentItem.artist) },
            onGoToFolder = { collapse(); onOpenFolder(currentItem.filePath) },
            onEditTags = { showOrganizeSheet = true },
            onSongInfo = { showSongInfoSheet = true },
            onOpenSleepTimer = onOpenSleepTimer,
            onDeleteConfirmed = { onDeleteCurrentTrack(currentItem) },
            onFeedback = { gestureFeedback = it },
            onDismiss = { showOptionsDialog = false }
        )
    }

    if (showFullscreenArtwork) {
        FullscreenArtworkDialog(
            item = currentItem,
            onDismiss = { showFullscreenArtwork = false }
        )
    }

    if (showStatsPopup) {
        TrackStatsPopup(
            item = currentItem,
            stats = trackStats,
            events = trackPlayEvents,
            onDismiss = { showStatsPopup = false }
        )
    }

    if (showRepeatSheet) {
        RepeatModeSheet(
            currentMode = playback.repeatMode,
            repeatNCount = playback.repeatNCount,
            repeatRemaining = playback.repeatRemaining,
            onSelectMode = { mode ->
                onSetRepeatMode(mode)
                showRepeatSheet = false
            },
            onChangeN = onSetRepeatNCount,
            onDismiss = { showRepeatSheet = false }
        )
    }

    if (showOrganizeSheet) {
        val livePos = positionMsProvider?.invoke() ?: playback.positionMs
        val liveDur = durationMsProvider?.invoke()?.takeIf { it > 0L } ?: playback.durationMs
        OrganizeTrackSheet(
            item = currentItem,
            playback = playback.copy(positionMs = livePos, durationMs = liveDur),
            rating = trackRating,
            bookmarks = trackBookmarks,
            allTags = allTags,
            assignedTagIds = assignedTagIds,
            allMoods = allMoods,
            assignedMoodIds = assignedMoodIds,
            notes = trackNotes,
            onSetRating = onSetRating,
            onAddBookmark = onAddBookmark,
            onDeleteBookmark = onDeleteBookmark,
            onSeekTo = { pos ->
                onSeekTo(pos)
                showOrganizeSheet = false
            },
            onToggleTag = onToggleTag,
            onCreateTag = onCreateTag,
            onToggleMood = onToggleMood,
            onAddNote = onAddNote,
            onDeleteNote = onDeleteNote,
            onSetLoopA = onSetLoopA,
            onSetLoopB = onSetLoopB,
            onClearLoop = onClearLoop,
            onOpenSleepTimer = {
                showOrganizeSheet = false
                onOpenSleepTimer()
            },
            onOpenBackup = {
                showOrganizeSheet = false
                onOpenBackup()
            },
            onDismiss = { showOrganizeSheet = false },
            savedAbLoops = savedAbLoops,
            onSaveAbLoop = onSaveAbLoop,
            onApplyAbLoop = onApplyAbLoop,
            onDeleteAbLoop = onDeleteAbLoop,
            trimStartMs = trackPersonalState?.trimStartMs ?: 0L,
            trimEndMs = trackPersonalState?.trimEndMs ?: 0L,
            onSetTrimPoints = onSetTrimPoints,
            lastPositionMs = trackPersonalState?.lastPositionMs ?: 0L,
            lyricSnippet = lyricSnippet,
            onAddNoteWithPhoto = onAddNoteWithPhoto
        )
    }

    if (showSongInfoSheet) {
        val moodNames = allMoods.filter { it.id in assignedMoodIds }.map { it.name }
        SongInfoTagLibSheet(
            item = currentItem,
            genre = trackGenre,
            composer = trackComposer,
            assignedMoodNames = moodNames,
            onOpenArtist = { artist -> onOpenArtist(artist) },
            onOpenAlbum = { album -> collapse(); onOpenAlbum(album) },
            onOpenYear = { year -> collapse(); onOpenYear(year) },
            onOpenGenre = { g -> onOpenGenre(g) },
            onOpenComposer = { c -> onOpenComposer(c) },
            onOpenMood = { m -> collapse(); onOpenMood(m) },
            onDismiss = { showSongInfoSheet = false }
        )
    }

    if (showDesignPickerSheet) {
        NowPlayingDesignsSheet(
            current = config.nowPlayingDesign,
            onSelect = { design ->
                onSelectNowPlayingDesign(design)
            },
            onDismiss = { showDesignPickerSheet = false }
        )
    }

    if (showQuoteCardDialog) {
        NowPlayingQuoteCardDialog(
            item = currentItem,
            initialQuote = lyricSnippet ?: trackNotes.firstOrNull()?.body,
            onDismiss = { showQuoteCardDialog = false }
        )
    }

    if (showSpeedDialog) {
        NowPlayingSpeedDialog(
            initialSpeed = playbackSpeed,
            initialPitchSemitones = pitchSemitones,
            initialLinkSpeedPitch = linkSpeedAndPitch,
            onApply = onSetPlaybackParams,
            onDismiss = { showSpeedDialog = false }
        )
    }
}

/**
 * Leaf composable for the mini-player progress bar so 200ms position updates never recompose
 * the mini player row, player overlay, or app shell.
 */
@Composable
private fun MiniPlayerProgressBar(
    positionMsProvider: () -> Long,
    durationMsProvider: () -> Long,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val pos = positionMsProvider()
    val dur = durationMsProvider().coerceAtLeast(1L)
    val progressFrac by animateFloatAsState(
        targetValue = (pos.toFloat() / dur).coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "mini_prog"
    )
    Box(
        modifier = modifier.background(cs.onSurface.copy(alpha = 0.08f))
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progressFrac)
                .background(Brush.horizontalGradient(listOf(cs.primary, cs.tertiary)))
        )
    }
}
