package com.example.feature.player

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.audio.playback.QueueItem
import com.example.core.companion.LyricsLoader
import com.example.core.debug.SonoraTransitionProbe
import com.example.core.designsystem.SonoraCornerLightBulbOverlay
import com.example.core.designsystem.SonoraTheme
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.sorting.SortListKeys
import com.example.feature.companion.LyricsScreen
import com.example.ui.SonoraViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Pure helper verifying whether settled per-track data belongs to [currentItem].
 * Prevents showing the previous track's lyrics, notes, bookmarks, or stats while a new track
 * is sliding or loading.
 */
internal fun isSettledForCurrentTrack(
    currentItem: QueueItem?,
    settledInstanceId: Long?,
    settledFingerprint: String
): Boolean {
    if (currentItem == null || settledInstanceId == null) return false
    return settledInstanceId == currentItem.instanceId &&
        settledFingerprint == currentItem.fingerprint
}

/**
 * Hosts [SonoraPlayerOverlay] and isolates all high-frequency playback and per-track
 * flow collections from [com.example.SonoraAppShell].
 *
 * - Keeps title, artist, album, cover, and duration immediate.
 * - Uses ONE shared settled-track value (waiting for the cover pager to stop scrolling, with a
 *   600ms safety timeout) before loading lyrics, stats, bookmarks, notes, tags, moods, palette,
 *   background tint, and root theme accent.
 * - Never leaks the previous track's lyrics, notes, bookmarks, or stats as the new track's.
 */
@Composable
fun SonoraPlayerOverlayHost(
    viewModel: SonoraViewModel,
    settings: SonoraSettings,
    allTracks: List<TrackEntity>,
    bottomBarInsetDp: Dp,
    expandRequestCounter: Int,
    collapseRequestCounter: Int,
    snackbarHostState: SnackbarHostState,
    onOpenLyrics: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenYear: (Int) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenComposer: (String) -> Unit,
    onOpenMood: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onPlayNextTrack: (TrackEntity) -> Unit,
    onAddToQueueTrack: (TrackEntity) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onPendingPlaylistTracks: (List<TrackEntity>) -> Unit,
    onTransitionStateChanged: (progressProvider: () -> Float, travelPx: Float) -> Unit,
    onPlayerCoveringChanged: (Boolean) -> Unit = {},
    lyricsOpenRequestCounter: Int = 0,
    editButtonsRequestCounter: Int = 0,
    modifier: Modifier = Modifier
) {
    SideEffect {
        SonoraTransitionProbe.recordRecomposition("SonoraPlayerOverlayHost")
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    // Collect position/duration as State objects (NOT `by` delegated) so 200ms ticks only
    // recompose leaf progress bars and time labels.
    val positionMsState: State<Long> = viewModel.positionMs.collectAsStateWithLifecycle()
    val durationMsState: State<Long> = viewModel.durationMs.collectAsStateWithLifecycle()
    val artworkPalette by viewModel.artworkPalette.collectAsStateWithLifecycle()
    val allTags by viewModel.tags.collectAsStateWithLifecycle()
    val allMoods by viewModel.moods.collectAsStateWithLifecycle()
    val trackTags by viewModel.hub.trackTags.collectAsStateWithLifecycle()
    val trackMoods by viewModel.hub.trackMoods.collectAsStateWithLifecycle()
    val personalStates by viewModel.hub.personalStates.collectAsStateWithLifecycle()

    val currentItem = playback.currentItem
    val currentFingerprint = currentItem?.fingerprint.orEmpty()

    var isPagerScrolling by remember { mutableStateOf(false) }
    var isFullScreenVisible by remember { mutableStateOf(false) }
    var settledItem by remember { mutableStateOf<QueueItem?>(currentItem) }
    var settledForInstanceId by remember { mutableStateOf<Long?>(currentItem?.instanceId) }

    // ONE shared settled-track coordinator: cancels automatically on a newer skip.
    LaunchedEffect(currentItem?.instanceId, isFullScreenVisible) {
        val target = currentItem
        if (target == null) {
            settledItem = null
            settledForInstanceId = null
            viewModel.markTrackSettled(null)
            return@LaunchedEffect
        }
        if (settledForInstanceId == target.instanceId) {
            return@LaunchedEffect
        }
        if (!isFullScreenVisible) {
            delay(180L)
            settledItem = target
            settledForInstanceId = target.instanceId
            viewModel.markTrackSettled(target.instanceId)
            SonoraTransitionProbe.logSettledLoad(target.instanceId, target.fingerprint, "mini_player")
            return@LaunchedEffect
        }
        // Let the cover slide finish before loading details/palette/theme colors (600ms safety cap).
        val timedOut = withTimeoutOrNull(600L) {
            delay(48L)
            snapshotFlow { isPagerScrolling }.first { !it }
            true
        } == null
        settledItem = target
        settledForInstanceId = target.instanceId
        viewModel.markTrackSettled(target.instanceId)
        SonoraTransitionProbe.logSettledLoad(
            target.instanceId,
            target.fingerprint,
            if (timedOut) "timeout_600ms" else "pager_settled"
        )
    }

    val settledFingerprint = settledItem?.fingerprint.orEmpty()
    val detailsReady = isSettledForCurrentTrack(currentItem, settledForInstanceId, settledFingerprint)

    val currentTrackEntity = remember(allTracks, settledItem?.trackId, settledFingerprint, detailsReady) {
        if (!detailsReady) null
        else {
            val tid = settledItem?.trackId
            allTracks.firstOrNull { it.id == tid }
                ?: allTracks.firstOrNull { settledFingerprint.isNotBlank() && it.fingerprint == settledFingerprint }
        }
    }

    val currentLyrics by remember(settledFingerprint) {
        if (settledFingerprint.isBlank()) flowOf(null)
        else viewModel.hub.observeLyrics(settledFingerprint)
    }.collectAsStateWithLifecycle(initialValue = null)

    var hasExternalOrEmbeddedLyrics by remember(settledItem?.instanceId) { mutableStateOf(false) }
    var hasExternalCheckedForId by remember(settledItem?.instanceId) { mutableStateOf<Long?>(null) }
    LaunchedEffect(
        settledItem?.instanceId,
        settledItem?.contentUri,
        settledItem?.filePath,
        settings.preferLrcOverEmbedded
    ) {
        val target = settledItem
        val uri = target?.contentUri.orEmpty()
        val path = target?.filePath.orEmpty()
        if (target == null || (uri.isBlank() && path.isBlank())) {
            hasExternalOrEmbeddedLyrics = false
            hasExternalCheckedForId = target?.instanceId
            return@LaunchedEffect
        }
        val found = withContext(Dispatchers.IO) {
            runCatching {
                val bundle = LyricsLoader.loadBundleForTrack(
                    context = context,
                    contentUriString = uri,
                    filePath = path,
                    title = target.title,
                    preferLrcOverEmbedded = settings.preferLrcOverEmbedded
                )
                bundle.synced != null || bundle.plain != null || bundle.preferred != null
            }.getOrDefault(false)
        }
        hasExternalOrEmbeddedLyrics = found
        hasExternalCheckedForId = target.instanceId
    }

    val trackStats by remember(settledFingerprint) {
        viewModel.observeTrackStats(settledFingerprint)
    }.collectAsStateWithLifecycle(initialValue = TrackPlayStatsSummary())

    val trackPlayEvents by remember(settledFingerprint) {
        viewModel.observeTrackPlayEvents(settledFingerprint)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val trackBookmarks by remember(settledFingerprint) {
        viewModel.observeBookmarks(settledFingerprint)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val trackNotes by remember(settledFingerprint) {
        viewModel.observeNotesForTrack(settledFingerprint)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val savedAbLoops by remember(settledFingerprint) {
        if (settledFingerprint.isBlank()) flowOf(emptyList())
        else viewModel.observeAbLoops(settledFingerprint)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val assignedTagIds = remember(trackTags, settledFingerprint, detailsReady) {
        if (!detailsReady || settledFingerprint.isBlank()) emptySet()
        else trackTags.filter { it.fingerprint == settledFingerprint }.mapTo(HashSet()) { it.tagId }
    }
    val assignedMoodIds = remember(trackMoods, settledFingerprint, detailsReady) {
        if (!detailsReady || settledFingerprint.isBlank()) emptySet()
        else trackMoods.filter { it.fingerprint == settledFingerprint }.mapTo(HashSet()) { it.moodId }
    }
    val currentRatingStars = remember(personalStates, settledFingerprint, detailsReady) {
        if (!detailsReady || settledFingerprint.isBlank()) 0f
        else (personalStates.firstOrNull { it.fingerprint == settledFingerprint }?.ratingHalfStars ?: 0) / 2f
    }

    // Strict freshness guards so previous track details never appear under the new track.
    val safeLyrics = if (detailsReady && currentLyrics?.fingerprint == currentFingerprint) currentLyrics else null
    val safeHasLyrics = detailsReady && (
        safeLyrics?.lrcContent?.isNotBlank() == true ||
            (hasExternalCheckedForId == currentItem?.instanceId && hasExternalOrEmbeddedLyrics)
        )
    val safeLyricSnippet = remember(safeLyrics) {
        safeLyrics?.lrcContent?.lineSequence()
            ?.map { it.replace(Regex("\\[[^\\]]*]"), "").trim() }
            ?.firstOrNull { it.isNotBlank() }
    }
    val safeStats = if (detailsReady) trackStats else TrackPlayStatsSummary()
    val safePlayEvents = if (detailsReady) trackPlayEvents else emptyList()
    val safeBookmarks = if (detailsReady) trackBookmarks else emptyList()
    val safeNotes = if (detailsReady) trackNotes else emptyList()
    val safeGenre = if (detailsReady) currentTrackEntity?.genre.orEmpty() else ""
    val safeComposer = if (detailsReady) currentTrackEntity?.composer.orEmpty() else ""
    val safeAlbumArtist = if (detailsReady) currentTrackEntity?.albumArtist.orEmpty() else ""
    val safeTrackNumber = if (detailsReady) currentTrackEntity?.trackNumber else null
    val safeDiscNumber = if (detailsReady) currentTrackEntity?.discNumber else null
    val safePersonalState = remember(personalStates, settledFingerprint, detailsReady) {
        if (!detailsReady || settledFingerprint.isBlank()) null
        else personalStates.firstOrNull { it.fingerprint == settledFingerprint }
    }
    val safePalette = if (detailsReady) artworkPalette else null

    var fullScreenVisible by remember { mutableStateOf(false) }
    var lyricsCovering by remember { mutableStateOf(false) }
    LaunchedEffect(fullScreenVisible, lyricsCovering) {
        onPlayerCoveringChanged(fullScreenVisible || lyricsCovering)
    }

    SonoraPlayerOverlay(
        playback = playback,
        particlesEnabled = settings.particlesEnabled,
        bottomBarInsetDp = bottomBarInsetDp,
        expandRequestCounter = expandRequestCounter,
        collapseRequestCounter = collapseRequestCounter,
        queueSortOption = settings.sortOptionFor(SortListKeys.QUEUE),
        onQueueSortChange = { opt -> viewModel.setSortForList(SortListKeys.QUEUE, opt) },
        onTogglePlayPause = viewModel::togglePlayPause,
        onSeekTo = viewModel::seekTo,
        onNext = viewModel::skipNext,
        onPrevious = viewModel::skipPrevious,
        onSelectQueueIndex = viewModel::skipToQueueIndex,
        onMoveQueueItem = viewModel::moveQueueItem,
        onRemoveQueueItem = onRemoveQueueItem,
        onUndoQueue = viewModel::undoLastQueueChange,
        onCycleShuffle = viewModel::cycleShuffle,
        onCycleRepeat = viewModel::cycleRepeat,
        onToggleFavorite = viewModel::toggleCurrentFavorite,
        onAccentColor = viewModel::setAlbumArtAccent,
        onOpenLyrics = onOpenLyrics,
        lyricsOpenRequestCounter = lyricsOpenRequestCounter,
        onLyricsCoveringChanged = { lyricsCovering = it },
        lyricsLayerContent = { enableBack, onModeChanged, onClose ->
            LyricsScreenHost(
                viewModel = viewModel,
                settings = settings,
                onBack = onClose,
                enableBackHandler = enableBack,
                onModeChanged = onModeChanged
            )
        },
        onLocateFile = { item ->
            val path = item.filePath.ifBlank { item.title }
            scope.launch {
                snackbarHostState.showSnackbar(
                    message = "File: $path",
                    duration = SnackbarDuration.Long
                )
            }
        },
        onOpenSleepTimer = onOpenSleepTimer,
        onOpenAudioEngine = onOpenAudioEngine,
        modifier = modifier,
        onSetRepeatMode = viewModel::setRepeatMode,
        onSetRepeatNCount = viewModel::setRepeatNCount,
        onSetLoopA = viewModel::setLoopPointA,
        onSetLoopB = viewModel::setLoopPointB,
        onClearLoop = viewModel::clearAbLoop,
        trackStats = safeStats,
        trackPlayEvents = safePlayEvents,
        trackRating = currentRatingStars,
        trackBookmarks = safeBookmarks,
        allTags = allTags,
        assignedTagIds = assignedTagIds,
        allMoods = allMoods,
        assignedMoodIds = assignedMoodIds,
        trackNotes = safeNotes,
        trackGenre = safeGenre,
        trackComposer = safeComposer,
        lyricSnippet = safeLyricSnippet,
        onSetRating = { stars -> viewModel.setTrackRating(currentFingerprint, stars) },
        onAddBookmark = { pos, note -> viewModel.addBookmark(currentFingerprint, pos, note) },
        onDeleteBookmark = viewModel::deleteBookmark,
        onToggleTag = { tagId ->
            viewModel.toggleTrackTag(currentFingerprint, tagId, tagId in assignedTagIds)
        },
        onCreateTag = { name -> viewModel.createTagAndAttach(currentFingerprint, name) },
        onToggleMood = { moodId ->
            viewModel.toggleTrackMood(currentFingerprint, moodId, moodId in assignedMoodIds)
        },
        onAddNote = { body, ts -> viewModel.addTrackNote(currentFingerprint, body, ts) },
        onDeleteNote = viewModel::deleteNote,
        onOpenBackup = {
            scope.launch {
                val json = viewModel.hub.buildBackupJson(settings.themeConfig)
                clipboard.setText(AnnotatedString(json))
                snackbarHostState.showSnackbar("Backup JSON copied to clipboard")
            }
        },
        onOpenArtist = onOpenArtist,
        onOpenAlbum = onOpenAlbum,
        onOpenYear = onOpenYear,
        onOpenGenre = onOpenGenre,
        onOpenComposer = onOpenComposer,
        onOpenMood = onOpenMood,
        onSelectNowPlayingDesign = { d -> viewModel.updateThemeConfig { it.copy(nowPlayingDesign = d) } },
        hasLyrics = safeHasLyrics,
        artworkPalette = safePalette,
        onTransitionStateChanged = onTransitionStateChanged,
        onCycleAbLoop = viewModel::cycleAbLoop,
        onOpenFolder = onOpenFolder,
        onPlayNextCurrent = { qi ->
            allTracks.firstOrNull { it.id == qi.trackId }?.let(onPlayNextTrack)
        },
        onAddToQueueCurrent = { qi ->
            allTracks.firstOrNull { it.id == qi.trackId }?.let(onAddToQueueTrack)
        },
        onAddToPlaylistCurrent = { qi ->
            val track = allTracks.firstOrNull { it.id == qi.trackId }
                ?: allTracks.firstOrNull { it.fingerprint == qi.fingerprint }
            if (track != null) {
                onPendingPlaylistTracks(listOf(track))
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("Couldn't find \"${qi.title}\" in library")
                }
            }
        },
        onAddToPlaylistQueueItems = { items ->
            val matched = items.mapNotNull { qi ->
                allTracks.firstOrNull { it.id == qi.trackId }
                    ?: allTracks.firstOrNull { it.fingerprint == qi.fingerprint }
            }.distinctBy { it.id }
            if (matched.isNotEmpty()) {
                onPendingPlaylistTracks(matched)
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar("Couldn't find selected songs in library")
                }
            }
        },
        onDeleteCurrentTrack = { qi ->
            viewModel.removeQueueItem(playback.currentIndex)
            scope.launch {
                snackbarHostState.showSnackbar("Removed \"${qi.title}\" from queue")
            }
        },
        positionMsProvider = { positionMsState.value },
        durationMsProvider = { durationMsState.value },
        onScrollingChanged = { scrolling -> isPagerScrolling = scrolling },
        onFullScreenVisibilityChanged = { visible ->
            isFullScreenVisible = visible
            fullScreenVisible = visible
            com.example.core.designsystem.SonoraPlayerVisibility.isFullScreen = visible
        },
        onRestartTrack = {
            viewModel.seekTo(0L)
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Restarted", duration = SnackbarDuration.Short)
            }
        },
        trackAlbumArtist = safeAlbumArtist,
        trackNumber = safeTrackNumber,
        trackDiscNumber = safeDiscNumber,
        trackPersonalState = safePersonalState,
        onRemoveDuplicatesQueue = {
            val n = viewModel.removeDuplicateQueueItems()
            scope.launch {
                snackbarHostState.showSnackbar(if (n > 0) "Removed $n duplicates" else "No duplicates in queue")
            }
        },
        onClearPlayedQueue = {
            val n = viewModel.clearPlayedQueueItems()
            scope.launch {
                snackbarHostState.showSnackbar(if (n > 0) "Cleared $n played songs" else "Nothing played yet")
            }
        },
        onClearUpcomingQueue = {
            val n = viewModel.clearUpcomingQueueItems()
            scope.launch {
                snackbarHostState.showSnackbar(if (n > 0) "Cleared $n upcoming songs" else "No upcoming songs")
            }
        },
        onReshuffleUpcomingQueue = {
            viewModel.reshuffleUpcomingQueueItems()
            scope.launch { snackbarHostState.showSnackbar("Upcoming songs reshuffled") }
        },
        onLoadSimilarSuggestions = {
            withContext(Dispatchers.Default) {
                val queueFps = playback.queue.mapTo(HashSet()) { it.fingerprint }
                val seedTracks = playback.queue.mapNotNull { qi ->
                    allTracks.firstOrNull { it.fingerprint == qi.fingerprint }
                }.ifEmpty { listOfNotNull(currentTrackEntity) }
                val stateMap = personalStates.associateBy { it.fingerprint }
                val tagsByFp = trackTags.groupBy({ it.fingerprint }, { it.tagId }).mapValues { it.value.toSet() }
                val moodsByFp = trackMoods.groupBy({ it.fingerprint }, { it.moodId }).mapValues { it.value.toSet() }
                com.example.core.audio.playback.QueueSimilarityScorer.scoreSimilarTracks(
                    candidates = allTracks,
                    seedTracks = seedTracks,
                    inQueueFingerprints = queueFps,
                    personalStates = stateMap,
                    tagsByFp = tagsByFp,
                    moodsByFp = moodsByFp
                )
            }
        },
        onAddSimilarTracks = { tracks, playNext ->
            if (playNext) viewModel.playNextBatch(tracks) else viewModel.addToQueueBatch(tracks)
            scope.launch {
                snackbarHostState.showSnackbar(
                    if (playNext) "Playing ${tracks.size} similar songs next"
                    else "Added ${tracks.size} similar songs to queue"
                )
            }
        },
        savedAbLoops = if (detailsReady) savedAbLoops else emptyList(),
        onSaveAbLoop = { label, startMs, endMs, speed ->
            if (currentFingerprint.isNotBlank()) {
                viewModel.saveAbLoop(currentFingerprint, label, startMs, endMs, speed)
            }
        },
        onApplyAbLoop = { loop ->
            viewModel.setLoopRange(loop.startMs, loop.endMs)
            viewModel.setPlaybackParams(loop.speed, 0f, false)
            viewModel.seekTo(loop.startMs)
            scope.launch { snackbarHostState.showSnackbar("Applied loop: ${loop.label}") }
        },
        onDeleteAbLoop = viewModel::deleteAbLoop,
        onSetTrimPoints = { startMs, endMs ->
            if (currentFingerprint.isNotBlank()) {
                viewModel.setTrackTrimPoints(currentFingerprint, startMs, endMs)
                scope.launch { snackbarHostState.showSnackbar("Trim points updated") }
            }
        },
        onAddNoteWithPhoto = { body, ts, photoUri ->
            if (currentFingerprint.isNotBlank()) {
                viewModel.addTrackNoteWithPhoto(currentFingerprint, body, ts, photoUri)
            }
        },
        onSetShuffleMode = viewModel::setShuffleMode,
        buttonsConfig = settings.nowPlayingButtonsConfig,
        editButtonsRequestCounter = editButtonsRequestCounter,
        onUpdateButtonsConfig = viewModel::setNowPlayingButtonsConfig,
        onAddToCanvasCurrent = { qi ->
            viewModel.addItemsToCanvas(
                listOf(
                    com.example.core.ui.CanvasAddRequest(
                        type = com.example.core.library.data.db.CanvasItemType.SONG,
                        stableRef = qi.fingerprint,
                        title = qi.title,
                        subtitle = qi.artist.ifBlank { "Unknown artist" },
                        artUri = qi.contentUri,
                        artFilePath = qi.filePath,
                        artAlbumId = qi.albumId
                    )
                )
            ) {
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar("Added \"${qi.title}\" to Canvas", duration = SnackbarDuration.Short)
                }
            }
        },
        playbackSpeed = settings.audioPreferences.speed,
        pitchSemitones = settings.audioPreferences.pitchSemitones,
        linkSpeedAndPitch = settings.audioPreferences.linkSpeedAndPitch,
        onSetPlaybackParams = viewModel::setPlaybackParams
    )
}

/**
 * Leaf host for [SonoraCornerLightBulbOverlay] so tracking instanceId never recomposes the root shell.
 */
@Composable
fun SonoraCornerLightBulbHost(
    viewModel: SonoraViewModel,
    settings: SonoraSettings,
    modifier: Modifier = Modifier
) {
    val currentInstanceId by viewModel.currentInstanceId.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    SonoraCornerLightBulbOverlay(
        trackKey = currentInstanceId,
        accentColor = SonoraTheme.tokens.accentSeedColor,
        enabled = settings.glowEnabled,
        intensity = settings.glowIntensity,
        sizeScale = settings.glowSize,
        breathingEnabled = settings.glowBreathing,
        warmNightLight = settings.glowWarmNightLight,
        isPlaying = playback.playWhenReady,
        modifier = modifier
    )
}

/**
 * Leaf host for [LyricsScreen] so high-frequency position updates and lyrics DB observation
 * stay scoped strictly to the Lyrics sub-screen.
 */
@Composable
fun LyricsScreenHost(
    viewModel: SonoraViewModel,
    settings: SonoraSettings,
    onBack: () -> Unit,
    enableBackHandler: Boolean = true,
    onModeChanged: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val positionMsState = viewModel.positionMs.collectAsStateWithLifecycle()
    val currentItem = playback.currentItem
    val currentFingerprint = currentItem?.fingerprint.orEmpty()
    val savedLyrics by remember(currentFingerprint) {
        if (currentFingerprint.isBlank()) flowOf(null)
        else viewModel.hub.observeLyrics(currentFingerprint)
    }.collectAsStateWithLifecycle(initialValue = null)
    val safeSavedLyrics = savedLyrics?.takeIf { it.fingerprint == currentFingerprint }

    LyricsScreen(
        title = currentItem?.title ?: context.getString(R.string.app_name),
        artist = currentItem?.artist ?: "Unknown artist",
        positionMs = positionMsState.value,
        savedLyrics = safeSavedLyrics,
        onSaveLyrics = { lrc, trans, trlit, offset, rtl ->
            if (currentFingerprint.isNotBlank()) {
                viewModel.hub.saveLyrics(currentFingerprint, lrc, trans, trlit, offset, rtl)
            }
        },
        onSeekTo = viewModel::seekTo,
        onBack = onBack,
        contentUri = currentItem?.contentUri.orEmpty(),
        filePath = currentItem?.filePath.orEmpty(),
        preferLrcOverEmbedded = settings.preferLrcOverEmbedded,
        preferSyncedLyrics = settings.preferSyncedLyrics,
        positionMsProvider = { positionMsState.value },
        enableBackHandler = enableBackHandler,
        onModeChanged = onModeChanged
    )
}
