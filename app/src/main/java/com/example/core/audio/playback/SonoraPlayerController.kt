package com.example.core.audio.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.compose.ui.graphics.Color
import androidx.media3.common.MediaItem
import com.example.core.audio.UsbBitPerfectManager
import com.example.core.audio.UsbBitPerfectStatus
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.ui.AlbumArtResolver
import com.example.core.ui.ArtworkDiskCache
import com.example.core.ui.ArtworkPreloader
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortField
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val isConnected: Boolean = false,
    val queue: List<QueueItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleMode: SonoraShuffleMode = SonoraShuffleMode.OFF,
    val repeatMode: SonoraRepeatMode = SonoraRepeatMode.OFF,
    val repeatNCount: Int = 3,
    val repeatRemaining: Int = 3,
    val loopStartMs: Long? = null,
    val loopEndMs: Long? = null,
    val isCurrentFavorite: Boolean = false,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val canUndoQueue: Boolean = false,
    val playbackError: String? = null,
    val usbBitPerfectStatus: UsbBitPerfectStatus? = null,
    val lastTransitionForward: Boolean = true,
    val transitionSeq: Int = 0,
    val activeListContextKey: String? = null
) {
    val currentItem: QueueItem?
        get() = queue.getOrNull(currentIndex)
    val isAbLoopActive: Boolean
        get() = loopStartMs != null && loopEndMs != null && loopEndMs > loopStartMs
}

/**
 * UI-facing playback controller connected to [SonoraPlaybackService] via Media3 [MediaController].
 * Uses atomic [MutableStateFlow.update], rebuilds queue snapshots only on timeline changes,
 * and sorts the live queue without ever restarting the active track.
 */
class SonoraPlayerController(
    private val context: Context,
    private val database: SonoraDatabase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var positionPollJob: Job? = null
    private var sleepPollJob: Job? = null
    private var undoSnapshot: QueueSnapshot? = null
    private var originalUnshuffledQueue: List<QueueItem> = emptyList()
    private var randomShuffleActive: Boolean = false
    private var smartShuffleActive: Boolean = false
    private var lastActiveShuffleMode: SonoraShuffleMode = SonoraShuffleMode.RANDOM
    private var customRepeatMode: SonoraRepeatMode? = null
    private var repeatNCount: Int = 3
    private var repeatRemaining: Int = 3
    private var lastObservedIndex: Int = -1
    private var lastObservedInstanceId: Long = -1L
    private var lastObservedPosMs: Long = 0L
    private var pendingPlayRequest: Triple<List<TrackEntity>, Int, String?>? = null
    private var lastSyncedQueueCount: Int = -1
    private var lastFavoriteFp: String = ""
    private var lastAccentKey: String = ""
    private var preloadJob: Job? = null
    private var activeListContextKey: String? = null
    private val seekHold = SeekHoldTracker()

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _artworkAccent = MutableStateFlow<Color?>(null)
    val artworkAccent: StateFlow<Color?> = _artworkAccent.asStateFlow()

    private val _artworkPalette = MutableStateFlow<com.example.core.designsystem.SonoraArtworkPalette?>(null)
    val artworkPalette: StateFlow<com.example.core.designsystem.SonoraArtworkPalette?> = _artworkPalette.asStateFlow()

    fun connect() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, SonoraPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                runCatching { future.get() }.getOrNull()?.let { mc ->
                    controller = mc
                    mc.addListener(playerListener)
                    syncFromController(rebuildQueue = true)
                    startPositionLoop()
                    startSleepPollLoop()
                    pendingPlayRequest?.let { (tracks, idx, ctxKey) ->
                        pendingPlayRequest = null
                        playFromList(tracks, idx, ctxKey)
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun release() {
        persistActiveListMemoryNow()
        positionPollJob?.cancel()
        sleepPollJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
    }

    fun clearPlaybackError() {
        _state.update { it.copy(playbackError = null) }
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val timelineChanged = events.contains(Player.EVENT_TIMELINE_CHANGED)
            syncFromController(rebuildQueue = timelineChanged)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            syncFromController(rebuildQueue = false)
            val currentItems = _state.value.queue
            val idx = _state.value.currentIndex
            currentItems.getOrNull(idx)?.let { active ->
                extractAndPreloadArtwork(active, currentItems, idx)
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            syncFromController(rebuildQueue = true)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val pwr = controller?.playWhenReady ?: isPlaying
            if (!isPlaying) {
                persistActiveListMemoryNow()
            }
            _state.update { it.copy(isPlaying = isPlaying, playWhenReady = pwr, playbackError = if (isPlaying) null else it.playbackError) }
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            _state.update { it.copy(playWhenReady = playWhenReady) }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT) {
                seekHold.onSeekDiscontinuity()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val msg = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "Audio file not found or moved."
                PlaybackException.ERROR_CODE_DECODING_FAILED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED -> "Unsupported or corrupt audio file."
                else -> error.localizedMessage ?: "Couldn't play this track."
            }
            _state.update { it.copy(playbackError = msg) }
        }
    }

    private fun syncFromController(rebuildQueue: Boolean = false) {
        val mc = controller ?: return
        val shouldRebuild = rebuildQueue || mc.mediaItemCount != lastSyncedQueueCount
        val items = if (shouldRebuild) {
            lastSyncedQueueCount = mc.mediaItemCount
            buildList(mc.mediaItemCount) {
                for (i in 0 until mc.mediaItemCount) {
                    mc.getMediaItemAt(i).toQueueItemOrNull(i)?.let(this::add)
                }
            }
        } else {
            _state.value.queue
        }
        val idx = mc.currentMediaItemIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        val dur = mc.duration.takeIf { it > 0L } ?: items.getOrNull(idx)?.durationMs ?: 0L
        val shuffle = when {
            smartShuffleActive -> SonoraShuffleMode.SMART
            randomShuffleActive || mc.shuffleModeEnabled -> SonoraShuffleMode.RANDOM
            else -> SonoraShuffleMode.OFF
        }
        val repeat = customRepeatMode ?: when (mc.repeatMode) {
            Player.REPEAT_MODE_ALL -> SonoraRepeatMode.ALL
            Player.REPEAT_MODE_ONE -> SonoraRepeatMode.ONE
            else -> SonoraRepeatMode.OFF
        }
        val activeItem = items.getOrNull(idx)
        val activeInstanceId = activeItem?.instanceId ?: -1L
        val activeFp = activeItem?.fingerprint.orEmpty()
        val transition = evaluateTrackTransition(
            previousInstanceId = lastObservedInstanceId,
            previousIndex = lastObservedIndex,
            previousForward = _state.value.lastTransitionForward,
            currentQueue = items,
            currentIndex = idx
        )
        val trackChanged = transition.trackChanged
        val moveForward = transition.moveForward
        if (trackChanged) {
            seekHold.clear()
            lastObservedPosMs = 0L
            persistActiveListMemoryNow(
                overrideFingerprint = activeFp.takeIf { it.isNotBlank() },
                overridePositionMs = 0L
            )
        }
        lastObservedIndex = idx
        lastObservedInstanceId = activeInstanceId
        val rawPos = mc.currentPosition.coerceAtLeast(0L)
        val curPos = seekHold.resolveDisplayPosition(rawPos, android.os.SystemClock.elapsedRealtime())
        _positionMs.value = curPos
        _durationMs.value = dur
        _state.update {
            it.copy(
                isConnected = true,
                queue = items,
                currentIndex = idx,
                isPlaying = mc.isPlaying,
                playWhenReady = mc.playWhenReady,
                isBuffering = mc.playbackState == Player.STATE_BUFFERING,
                positionMs = if (trackChanged || it.queue != items) curPos else it.positionMs,
                durationMs = dur,
                shuffleMode = shuffle,
                repeatMode = repeat,
                repeatNCount = repeatNCount,
                repeatRemaining = repeatRemaining,
                loopStartMs = if (trackChanged) null else it.loopStartMs,
                loopEndMs = if (trackChanged) null else it.loopEndMs,
                canUndoQueue = undoSnapshot != null,
                lastTransitionForward = moveForward,
                transitionSeq = if (trackChanged) it.transitionSeq + 1 else it.transitionSeq,
                activeListContextKey = activeListContextKey
            )
        }
        if (activeFp != lastFavoriteFp) {
            lastFavoriteFp = activeFp
            refreshFavorite(activeFp)
        }
        if (activeItem != null) {
            val key = "${activeItem.trackId}|${activeItem.lastModifiedMs}|${activeItem.albumId ?: -1L}|${activeItem.contentUri}"
            if (key != lastAccentKey) {
                extractAndPreloadArtwork(activeItem, items, idx)
            }
        }
    }

    private fun extractAndPreloadArtwork(activeItem: QueueItem, queue: List<QueueItem>, idx: Int) {
        val key = "${activeItem.trackId}|${activeItem.lastModifiedMs}|${activeItem.albumId ?: -1L}|${activeItem.contentUri}"
        lastAccentKey = key
        val cachedPalette = AlbumArtResolver.getCachedPalette(
            songId = activeItem.trackId,
            lastModifiedMs = activeItem.lastModifiedMs,
            contentUri = activeItem.contentUri,
            albumId = activeItem.albumId
        )
        if (cachedPalette != null) {
            if (_artworkPalette.value != cachedPalette) {
                _artworkPalette.value = cachedPalette
            }
            val nextAccent = if (cachedPalette.isFromArtwork) cachedPalette.vibrant else null
            if (_artworkAccent.value != nextAccent) {
                _artworkAccent.value = nextAccent
            }
        } else {
            AlbumArtResolver.getCachedSeedColor(activeItem.contentUri, activeItem.albumId)?.let { cached ->
                if (_artworkAccent.value != cached) _artworkAccent.value = cached
            }
        }
        preloadJob?.cancel()
        preloadJob = scope.launch(Dispatchers.IO) {
            val fallback = _artworkAccent.value ?: com.example.core.designsystem.SonoraCalmBlueSeed
            val palette = cachedPalette ?: AlbumArtResolver.extractArtworkPalette(
                context = context,
                songId = activeItem.trackId,
                lastModifiedMs = activeItem.lastModifiedMs,
                contentUri = activeItem.contentUri,
                filePath = activeItem.filePath,
                albumId = activeItem.albumId,
                fallbackAccent = fallback
            )
            if (lastAccentKey == key) {
                if (_artworkPalette.value != palette) {
                    _artworkPalette.value = palette
                }
                val nextAccent = if (palette.isFromArtwork) palette.vibrant else null
                if (_artworkAccent.value != nextAccent) {
                    _artworkAccent.value = nextAccent
                }
            }
            // Wait briefly so ExoPlayer audio opening and UI color/cover transitions don't contend with bitmap decode.
            kotlinx.coroutines.delay(450L)
            if (lastAccentKey == key) {
                val startIdx = (idx - 2).coerceAtLeast(0)
                val endIdx = (idx + 2).coerceAtMost(queue.lastIndex)
                val neighborCacheMap = buildMap {
                    val artDao = database.artCacheDao()
                    for (i in startIdx..endIdx) {
                        val songId = queue[i].trackId
                        if (songId > 0L && !containsKey(songId)) {
                            artDao.getByTrackId(songId)?.let { put(songId, it) }
                        }
                    }
                }
                ArtworkPreloader.preloadNeighbors(
                    context = context,
                    items = queue.map { Triple(it.contentUri, it.filePath, it.albumId) },
                    currentIndex = idx,
                    nowPlayingPx = ArtworkDiskCache.COVER_MAX_PX,
                    songIds = queue.map { it.trackId },
                    modifiedTimes = queue.map { it.lastModifiedMs },
                    sizeBytesList = queue.map { it.sizeBytes },
                    cacheMap = neighborCacheMap,
                    fallbackAccent = if (palette.isFromArtwork) palette.vibrant else fallback
                )
            }
        }
    }

    private fun refreshFavorite(fingerprint: String) {
        if (fingerprint.isBlank()) {
            _state.update { it.copy(isCurrentFavorite = false) }
            return
        }
        scope.launch(Dispatchers.IO) {
            val fav = database.personalStateDao().observeState(fingerprint).first()?.isFavorite ?: false
            _state.update { state ->
                if (state.currentItem?.fingerprint == fingerprint) state.copy(isCurrentFavorite = fav)
                else state
            }
        }
    }

    private fun startPositionLoop() {
        positionPollJob?.cancel()
        positionPollJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && mc.isPlaying) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    val st = _state.value

                    // A-B loop enforcement.
                    val startA = st.loopStartMs
                    val endB = st.loopEndMs
                    if (startA != null && endB != null && endB > startA && pos >= endB) {
                        mc.seekTo(startA)
                    }

                    // Repeat-N decrement when Media3 loops back to start of the same track.
                    if (st.repeatMode == SonoraRepeatMode.REPEAT_N && lastObservedPosMs > 3_000L && pos < 1_000L) {
                        repeatRemaining = (repeatRemaining - 1).coerceAtLeast(0)
                        if (repeatRemaining <= 0) {
                            customRepeatMode = SonoraRepeatMode.OFF
                            mc.repeatMode = Player.REPEAT_MODE_OFF
                            sendPauseAtEndCommand(false, SonoraRepeatMode.OFF)
                            mc.pause()
                        }
                    }

                    lastObservedPosMs = pos
                    val displayPos = seekHold.resolveDisplayPosition(pos, android.os.SystemClock.elapsedRealtime())
                    _positionMs.value = displayPos
                    if (_durationMs.value != dur) _durationMs.value = dur
                    if (_state.value.repeatRemaining != repeatRemaining || _state.value.durationMs != dur) {
                        _state.update { it.copy(durationMs = dur, repeatRemaining = repeatRemaining) }
                    }
                }
                delay(200L)
            }
        }
    }

    private fun startSleepPollLoop() {
        sleepPollJob?.cancel()
        sleepPollJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && _state.value.sleepTimer.isActive) {
                    val future = mc.sendCustomCommand(SonoraSessionCommands.CMD_GET_SLEEP, Bundle.EMPTY)
                    future.addListener(
                        { runCatching { future.get().extras }.getOrNull()?.let(::applySleepBundle) },
                        ContextCompat.getMainExecutor(context)
                    )
                }
                delay(1_000L)
            }
        }
    }

    private fun applySleepBundle(bundle: Bundle) {
        _state.update {
            it.copy(
                sleepTimer = SleepTimerState(
                    isActive = bundle.getBoolean(SonoraSessionCommands.EXTRA_SLEEP_ACTIVE, false),
                    remainingMs = bundle.getLong(SonoraSessionCommands.EXTRA_SLEEP_REMAINING_MS, 0L),
                    totalDurationMs = bundle.getLong(SonoraSessionCommands.EXTRA_SLEEP_TOTAL_MS, 0L),
                    finishCurrentTrack = bundle.getBoolean(SonoraSessionCommands.EXTRA_SLEEP_FINISH_TRACK, false),
                    finishCurrentAlbum = bundle.getBoolean(SonoraSessionCommands.EXTRA_SLEEP_FINISH_ALBUM, false),
                    fadeOutEnabled = bundle.getBoolean(SonoraSessionCommands.EXTRA_SLEEP_FADE_ENABLED, true),
                    shakeToExtend = bundle.getBoolean(SonoraSessionCommands.EXTRA_SLEEP_SHAKE_EXTEND, false),
                    waitingForTrackEnd = bundle.getBoolean(SonoraSessionCommands.EXTRA_SLEEP_WAITING, false)
                )
            )
        }
    }

    fun playFromList(
        tracks: List<TrackEntity>,
        startIndex: Int,
        contextKey: String? = null,
        startPositionMs: Long = 0L
    ) {
        if (tracks.isEmpty()) return
        val mc = controller ?: run {
            pendingPlayRequest = Triple(tracks, startIndex, contextKey)
            connect()
            return
        }
        if (contextKey != null) {
            activeListContextKey = contextKey
        }
        val safeStart = startIndex.coerceIn(0, tracks.lastIndex)
        val queueItems = tracks.map { QueueItem.fromTrack(it) }
        originalUnshuffledQueue = queueItems
        val finalQueue = when {
            smartShuffleActive -> QueueOperations.buildSmartShuffleOrder(queueItems, safeStart)
            randomShuffleActive -> QueueOperations.buildRandomShuffleOrder(queueItems, safeStart)
            else -> queueItems
        }
        originalUnshuffledQueue = queueItems
        val finalStart = if (smartShuffleActive || randomShuffleActive) 0 else safeStart
        seekHold.clear()
        mc.shuffleModeEnabled = false
        _state.update { it.copy(playbackError = null, activeListContextKey = activeListContextKey) }
        mc.setMediaItems(finalQueue.map(QueueItem::toMediaItem), finalStart, startPositionMs.coerceAtLeast(0L))
        mc.prepare()
        mc.play()
        undoSnapshot = null
        syncFromController(rebuildQueue = true)
        persistActiveListMemoryNow(
            overrideFingerprint = tracks[safeStart].fingerprint,
            overridePositionMs = startPositionMs.coerceAtLeast(0L)
        )
    }

    private fun persistActiveListMemoryNow(
        overrideFingerprint: String? = null,
        overridePositionMs: Long? = null
    ) {
        val ctxKey = activeListContextKey?.takeIf { it.isNotBlank() } ?: return
        val fp = overrideFingerprint ?: _state.value.currentItem?.fingerprint.orEmpty()
        if (fp.isBlank()) return
        val posMs = (overridePositionMs ?: controller?.currentPosition ?: _positionMs.value).coerceAtLeast(0L)
        val now = System.currentTimeMillis()
        scope.launch(Dispatchers.IO) {
            database.v7FeaturesDao().upsertListMemory(
                com.example.core.library.data.db.ListPlaybackMemoryEntity(
                    contextKey = ctxKey,
                    songFingerprint = fp,
                    positionMs = posMs,
                    updatedAtMs = now
                )
            )
        }
    }

    fun playNext(track: TrackEntity) {
        val mc = controller ?: return
        val current = _state.value.queue
        val newItem = QueueItem.fromTrack(track)
        if (current.isEmpty()) {
            mc.setMediaItems(listOf(newItem.toMediaItem()), 0, 0L)
            mc.prepare()
            mc.play()
            syncFromController(rebuildQueue = true)
            return
        }
        val res = QueueOperations.playNext(current, mc.currentMediaItemIndex, newItem)
        undoSnapshot = res.undoSnapshot
        if (originalUnshuffledQueue.isNotEmpty()) {
            val activeId = current.getOrNull(mc.currentMediaItemIndex)?.instanceId
            val origIdx = originalUnshuffledQueue.indexOfFirst { it.instanceId == activeId }
            val mutableOrig = originalUnshuffledQueue.toMutableList()
            if (origIdx >= 0) mutableOrig.add((origIdx + 1).coerceAtMost(mutableOrig.size), newItem)
            else mutableOrig.add(newItem)
            originalUnshuffledQueue = mutableOrig
        }
        val insertIdx = (mc.currentMediaItemIndex + 1).coerceAtMost(mc.mediaItemCount)
        mc.addMediaItem(insertIdx, newItem.toMediaItem())
        syncFromController(rebuildQueue = true)
    }

    fun addToQueue(track: TrackEntity) {
        val mc = controller ?: return
        val current = _state.value.queue
        val newItem = QueueItem.fromTrack(track)
        if (current.isEmpty()) {
            originalUnshuffledQueue = listOf(newItem)
            mc.setMediaItems(listOf(newItem.toMediaItem()), 0, 0L)
            mc.prepare()
            mc.play()
            syncFromController(rebuildQueue = true)
            return
        }
        val res = QueueOperations.addToQueue(current, mc.currentMediaItemIndex, newItem)
        undoSnapshot = res.undoSnapshot
        if (originalUnshuffledQueue.isNotEmpty()) {
            originalUnshuffledQueue = originalUnshuffledQueue + newItem
        }
        mc.addMediaItem(newItem.toMediaItem())
        syncFromController(rebuildQueue = true)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val mc = controller ?: return
        val current = _state.value.queue
        if (mc.shuffleModeEnabled) {
            // Keep ExoPlayer's internal shuffle order aligned with Sonora's explicit queue order.
            mc.shuffleModeEnabled = false
        }
        val safeCurrentIdx = mc.currentMediaItemIndex.coerceIn(0, (current.size - 1).coerceAtLeast(0))
        val res = QueueOperations.moveItem(current, safeCurrentIdx, fromIndex, toIndex)
        if (res.undoSnapshot == null) return
        undoSnapshot = res.undoSnapshot
        if (!randomShuffleActive && !smartShuffleActive) {
            originalUnshuffledQueue = res.items
        }
        val activeId = current.getOrNull(safeCurrentIdx)?.instanceId
        mc.moveMediaItem(fromIndex, toIndex)
        // Verify player & UI order match after move
        if (activeId != null) {
            val expectedIdx = res.items.indexOfFirst { it.instanceId == activeId }
            if (expectedIdx >= 0 && mc.currentMediaItemIndex != expectedIdx) {
                android.util.Log.w("SonoraQueue", "Active index drift after move ($fromIndex->$toIndex): player=${mc.currentMediaItemIndex}, expected=$expectedIdx")
            }
        }
        // Optimistically update UI state in lockstep with player so nothing flashes back
        lastSyncedQueueCount = res.items.size
        lastObservedIndex = res.currentIndex
        _state.update {
            it.copy(
                queue = res.items,
                currentIndex = res.currentIndex,
                canUndoQueue = true
            )
        }
        persistQueueOrderNow(res.items, res.currentIndex)
        syncFromController(rebuildQueue = true)
    }

    private fun persistQueueOrderNow(items: List<QueueItem>, currentIdx: Int) {
        val posMs = _positionMs.value.coerceAtLeast(0L)
        val shuffleStr = _state.value.shuffleMode.id
        val repeatStr = _state.value.repeatMode.id
        scope.launch(Dispatchers.IO) {
            database.queueDao().replaceQueue(items.mapIndexed { idx, item -> item.toEntity(idx) })
            database.queueDao().saveSnapshot(
                com.example.core.library.data.db.PlaybackSnapshotEntity(
                    id = 1,
                    currentQueueIndex = currentIdx.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
                    positionMs = posMs,
                    shuffleMode = shuffleStr,
                    repeatMode = repeatStr
                )
            )
        }
    }

    fun removeQueueItem(index: Int) {
        val mc = controller ?: return
        val current = _state.value.queue
        val removedId = current.getOrNull(index)?.instanceId
        val res = QueueOperations.removeAt(current, mc.currentMediaItemIndex, index)
        if (res.undoSnapshot == null) return
        undoSnapshot = res.undoSnapshot
        if (removedId != null && originalUnshuffledQueue.isNotEmpty()) {
            originalUnshuffledQueue = originalUnshuffledQueue.filterNot { it.instanceId == removedId }
        }
        mc.removeMediaItem(index)
        syncFromController(rebuildQueue = true)
    }

    /**
     * Sorts the queue according to [option] WITHOUT touching or restarting the currently playing item.
     * Removes only indices before and after the active index, then inserts the sorted slices around it.
     */
    fun sortQueuePreservingCurrent(option: ListSortOption) {
        if (option.field == SortField.CUSTOM) return
        val mc = controller ?: return
        val current = _state.value.queue
        if (current.size <= 1) return

        val curIdx = mc.currentMediaItemIndex.coerceIn(0, current.lastIndex)
        val activeItem = current[curIdx]
        val sorted = SonoraSorter.sortQueueItems(current, option)
        val newActiveIdx = sorted.indexOfFirst { it.instanceId == activeItem.instanceId }
        if (newActiveIdx < 0) return

        undoSnapshot = QueueSnapshot(current, curIdx)
        val before = sorted.subList(0, newActiveIdx).map(QueueItem::toMediaItem)
        val after = sorted.subList(newActiveIdx + 1, sorted.size).map(QueueItem::toMediaItem)

        // Remove strictly outside currentIndex so ExoPlayer preserves the active MediaPeriod seamlessly
        if (curIdx > 0) {
            mc.removeMediaItems(0, curIdx)
        }
        // Active item is now guaranteed to be at index 0
        if (mc.mediaItemCount > 1) {
            mc.removeMediaItems(1, mc.mediaItemCount)
        }
        if (before.isNotEmpty()) {
            mc.addMediaItems(0, before)
        }
        if (after.isNotEmpty()) {
            mc.addMediaItems(before.size + 1, after)
        }
        syncFromController(rebuildQueue = true)
    }

    fun undoLastQueueChange() {
        val mc = controller ?: return
        val snap = undoSnapshot ?: return
        undoSnapshot = null
        val curItem = _state.value.currentItem
        val targetIdx = curItem?.let { active ->
            snap.items.indexOfFirst { it.instanceId == active.instanceId }
        }?.takeIf { it >= 0 }

        if (targetIdx != null && curItem != null && mc.mediaItemCount > 0) {
            val activeIdx = mc.currentMediaItemIndex.coerceIn(0, mc.mediaItemCount - 1)
            val before = snap.items.subList(0, targetIdx).map(QueueItem::toMediaItem)
            val after = snap.items.subList(targetIdx + 1, snap.items.size).map(QueueItem::toMediaItem)
            if (activeIdx > 0) mc.removeMediaItems(0, activeIdx)
            if (mc.mediaItemCount > 1) mc.removeMediaItems(1, mc.mediaItemCount)
            if (before.isNotEmpty()) mc.addMediaItems(0, before)
            if (after.isNotEmpty()) mc.addMediaItems(before.size + 1, after)
        } else {
            val wasPlaying = mc.isPlaying
            val pos = mc.currentPosition.coerceAtLeast(0L)
            mc.setMediaItems(
                snap.items.map(QueueItem::toMediaItem),
                snap.currentIndex.coerceIn(0, (snap.items.size - 1).coerceAtLeast(0)),
                pos
            )
            mc.prepare()
            if (wasPlaying) mc.play()
        }
        syncFromController(rebuildQueue = true)
    }

    /** Part 7: Remove duplicate tracks from queue (preserving currently playing item and first occurrence). */
    fun removeDuplicateQueueItems(): Int {
        val mc = controller ?: return 0
        val current = _state.value.queue
        if (current.size <= 1) return 0
        val curIdx = mc.currentMediaItemIndex.coerceIn(0, current.lastIndex)
        val activeItem = current[curIdx]
        val seen = HashSet<String>()
        seen.add(activeItem.fingerprint)
        val keep = mutableListOf<QueueItem>()
        var newActiveIdx = 0
        current.forEachIndexed { idx, item ->
            if (idx == curIdx) {
                newActiveIdx = keep.size
                keep.add(item)
            } else if (seen.add(item.fingerprint)) {
                keep.add(item)
            }
        }
        val removed = current.size - keep.size
        if (removed <= 0) return 0
        undoSnapshot = QueueSnapshot(current, curIdx)
        applyQueueOrderAroundActive(mc, curIdx, keep, newActiveIdx)
        syncFromController(rebuildQueue = true)
        return removed
    }

    /** Part 7: Clear all tracks before the currently playing item. */
    fun clearPlayedQueueItems(): Int {
        val mc = controller ?: return 0
        val curIdx = mc.currentMediaItemIndex
        if (curIdx <= 0) return 0
        val current = _state.value.queue
        undoSnapshot = QueueSnapshot(current, curIdx)
        mc.removeMediaItems(0, curIdx)
        syncFromController(rebuildQueue = true)
        return curIdx
    }

    /** Part 7: Clear all tracks after the currently playing item. */
    fun clearUpcomingQueueItems(): Int {
        val mc = controller ?: return 0
        val curIdx = mc.currentMediaItemIndex
        val count = mc.mediaItemCount
        if (curIdx >= count - 1) return 0
        val current = _state.value.queue
        undoSnapshot = QueueSnapshot(current, curIdx)
        mc.removeMediaItems(curIdx + 1, count)
        syncFromController(rebuildQueue = true)
        return count - (curIdx + 1)
    }

    /** Part 7: Reshuffle only the upcoming tracks after the currently playing item. */
    fun reshuffleUpcomingQueueItems() {
        val mc = controller ?: return
        val current = _state.value.queue
        val curIdx = mc.currentMediaItemIndex.coerceIn(0, (current.size - 1).coerceAtLeast(0))
        if (curIdx >= current.lastIndex - 1) return
        undoSnapshot = QueueSnapshot(current, curIdx)
        val beforeAndCurrent = current.subList(0, curIdx + 1)
        val upcoming = current.subList(curIdx + 1, current.size).shuffled()
        val next = beforeAndCurrent + upcoming
        applyQueueOrderAroundActive(mc, curIdx, next, curIdx)
        syncFromController(rebuildQueue = true)
    }

    /** Part 7: Append or play-next a list of QueueItems constructed from similar tracks. */
    fun addTracksToQueueMode(tracks: List<TrackEntity>, playNext: Boolean) {
        if (tracks.isEmpty()) return
        if (playNext) {
            tracks.asReversed().forEach { playNext(it) }
        } else {
            tracks.forEach { addToQueue(it) }
        }
    }

    fun skipToQueueIndex(index: Int) {
        val mc = controller ?: return
        if (index !in 0 until mc.mediaItemCount) return
        _state.update { it.copy(playbackError = null) }
        mc.seekTo(index, 0L)
        mc.prepare()
        mc.play()
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        mc.sendCustomCommand(SonoraSessionCommands.CMD_FADE_TOGGLE_PLAY, Bundle.EMPTY)
    }

    fun seekTo(positionMs: Long) {
        val mc = controller ?: return
        val dur = _durationMs.value.coerceAtLeast(0L)
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        seekHold.onSeekRequested(clamped, android.os.SystemClock.elapsedRealtime())
        _positionMs.value = clamped
        val args = Bundle().apply { putLong(SonoraSessionCommands.EXTRA_SEEK_POS_MS, clamped) }
        mc.sendCustomCommand(SonoraSessionCommands.CMD_FADE_SEEK, args)
    }

    private fun sendPauseAtEndCommand(enabled: Boolean, mode: SonoraRepeatMode) {
        val mc = controller ?: return
        val args = Bundle().apply {
            putBoolean(SonoraSessionCommands.EXTRA_PAUSE_AT_END, enabled)
            putString(SonoraSessionCommands.EXTRA_REPEAT_MODE_ID, mode.id)
        }
        mc.sendCustomCommand(SonoraSessionCommands.CMD_SET_PAUSE_AT_END, args)
    }

    fun skipNext() {
        val mc = controller ?: return
        if (mc.hasNextMediaItem()) mc.seekToNextMediaItem()
        else if (mc.mediaItemCount > 0) mc.seekTo(0, 0L)
    }

    fun skipPrevious() {
        val mc = controller ?: return
        if (mc.currentPosition > 3_000L || !mc.hasPreviousMediaItem()) {
            mc.seekTo(0L)
        } else {
            mc.seekToPreviousMediaItem()
        }
    }

    fun cycleShuffle() {
        toggleShuffle()
    }

    /**
     * Single-tap shuffle toggle: switches between OFF and [lastActiveShuffleMode].
     * Turning OFF restores [originalUnshuffledQueue] while keeping added/removed items
     * and the currently playing track active.
     */
    fun toggleShuffle() {
        val currentMode = _state.value.shuffleMode
        if (currentMode != SonoraShuffleMode.OFF) {
            lastActiveShuffleMode = currentMode
            setShuffleMode(SonoraShuffleMode.OFF)
        } else {
            val target = if (lastActiveShuffleMode == SonoraShuffleMode.OFF) {
                SonoraShuffleMode.RANDOM
            } else {
                lastActiveShuffleMode
            }
            setShuffleMode(target)
        }
    }

    fun setShuffleMode(target: SonoraShuffleMode) {
        val mc = controller ?: return
        val current = _state.value.queue
        val curIdx = mc.currentMediaItemIndex.coerceIn(0, (current.size - 1).coerceAtLeast(0))
        val activeItem = current.getOrNull(curIdx)

        // Snapshot original order the first time shuffle turns ON
        if (!randomShuffleActive && !smartShuffleActive && current.isNotEmpty() && target != SonoraShuffleMode.OFF) {
            if (originalUnshuffledQueue.isEmpty() || originalUnshuffledQueue.size != current.size) {
                originalUnshuffledQueue = current
            }
        }

        if (target != SonoraShuffleMode.OFF) {
            lastActiveShuffleMode = target
        }

        when (target) {
            SonoraShuffleMode.OFF -> {
                randomShuffleActive = false
                smartShuffleActive = false
                mc.shuffleModeEnabled = false
                if (originalUnshuffledQueue.isNotEmpty() && current.size > 1) {
                    val snap = QueueOperations.restoreOriginalOrder(
                        originalOrder = originalUnshuffledQueue,
                        currentQueue = current,
                        activeInstanceId = activeItem?.instanceId
                    )
                    applyQueueOrderAroundActive(mc, curIdx, snap.items, snap.currentIndex)
                }
            }
            SonoraShuffleMode.RANDOM -> {
                randomShuffleActive = true
                smartShuffleActive = false
                mc.shuffleModeEnabled = false
                if (current.size > 1) {
                    val reordered = QueueOperations.buildRandomShuffleOrder(current, curIdx)
                    applyQueueOrderAroundActive(mc, curIdx, reordered, 0)
                }
            }
            SonoraShuffleMode.SMART -> {
                randomShuffleActive = false
                smartShuffleActive = true
                mc.shuffleModeEnabled = false
                if (current.size > 2) {
                    val reordered = QueueOperations.buildSmartShuffleOrder(current, curIdx)
                    applyQueueOrderAroundActive(mc, curIdx, reordered, 0)
                }
            }
        }
        syncFromController(rebuildQueue = true)
    }

    private fun applyQueueOrderAroundActive(
        mc: MediaController,
        currentActiveIdx: Int,
        targetOrder: List<QueueItem>,
        targetActiveIdx: Int
    ) {
        if (targetOrder.isEmpty() || mc.mediaItemCount == 0) return
        val safeCur = currentActiveIdx.coerceIn(0, mc.mediaItemCount - 1)
        val safeTarget = targetActiveIdx.coerceIn(0, targetOrder.lastIndex)
        val before = targetOrder.subList(0, safeTarget).map(QueueItem::toMediaItem)
        val after = targetOrder.subList(safeTarget + 1, targetOrder.size).map(QueueItem::toMediaItem)
        if (safeCur > 0) mc.removeMediaItems(0, safeCur)
        if (mc.mediaItemCount > 1) mc.removeMediaItems(1, mc.mediaItemCount)
        if (before.isNotEmpty()) mc.addMediaItems(0, before)
        if (after.isNotEmpty()) mc.addMediaItems(before.size + 1, after)
    }

    fun cycleRepeat() {
        setRepeatMode(_state.value.repeatMode.next())
    }

    fun setRepeatMode(mode: SonoraRepeatMode) {
        val mc = controller ?: run {
            customRepeatMode = mode
            _state.update { it.copy(repeatMode = mode, repeatNCount = repeatNCount, repeatRemaining = repeatNCount) }
            return
        }
        customRepeatMode = when (mode) {
            SonoraRepeatMode.REPEAT_N,
            SonoraRepeatMode.STOP_AFTER_TRACK,
            SonoraRepeatMode.STOP_AFTER_QUEUE -> mode
            else -> null
        }
        if (mode == SonoraRepeatMode.REPEAT_N) {
            repeatRemaining = repeatNCount
        }
        mc.repeatMode = when (mode) {
            SonoraRepeatMode.OFF,
            SonoraRepeatMode.STOP_AFTER_TRACK,
            SonoraRepeatMode.STOP_AFTER_QUEUE -> Player.REPEAT_MODE_OFF
            SonoraRepeatMode.ALL -> Player.REPEAT_MODE_ALL
            SonoraRepeatMode.ONE,
            SonoraRepeatMode.REPEAT_N -> Player.REPEAT_MODE_ONE
        }
        sendPauseAtEndCommand(mode == SonoraRepeatMode.STOP_AFTER_TRACK, mode)
        _state.update { it.copy(repeatMode = mode, repeatNCount = repeatNCount, repeatRemaining = repeatRemaining) }
        syncFromController(rebuildQueue = false)
    }

    fun setRepeatNCount(count: Int) {
        repeatNCount = count.coerceIn(2, 99)
        repeatRemaining = repeatNCount
        _state.update { it.copy(repeatNCount = repeatNCount, repeatRemaining = repeatRemaining) }
    }

    fun setLoopPointA(positionMs: Long = _positionMs.value) {
        _state.update { st ->
            val end = st.loopEndMs?.takeIf { it > positionMs + 500L }
            st.copy(loopStartMs = positionMs.coerceAtLeast(0L), loopEndMs = end)
        }
    }

    fun setLoopPointB(positionMs: Long = _positionMs.value) {
        _state.update { st ->
            val start = st.loopStartMs ?: 0L
            if (positionMs > start + 500L) st.copy(loopStartMs = start, loopEndMs = positionMs)
            else st
        }
    }

    fun setLoopRange(startMs: Long, endMs: Long) {
        val safeStart = startMs.coerceAtLeast(0L)
        if (endMs <= safeStart + 500L) return
        _state.update { it.copy(loopStartMs = safeStart, loopEndMs = endMs) }
    }

    fun clearAbLoop() {
        _state.update { it.copy(loopStartMs = null, loopEndMs = null) }
    }

    /**
     * Cycles A-B repeat: sets A, then sets B, then clears the loop.
     */
    fun cycleAbLoopAtCurrentPosition(): String {
        val st = _state.value
        val pos = _positionMs.value.coerceAtLeast(0L)
        return when {
            st.loopStartMs == null -> {
                setLoopPointA(pos)
                "Loop A set"
            }
            st.loopEndMs == null -> {
                if (pos > st.loopStartMs + 500L) {
                    setLoopPointB(pos)
                    "A-B loop active"
                } else {
                    clearAbLoop()
                    "Loop B must be after A"
                }
            }
            else -> {
                clearAbLoop()
                "A-B loop cleared"
            }
        }
    }

    /**
     * Immediately removes unticked/excluded folders' tracks from the live queue and stops/skips
     * playback if the currently playing track is no longer allowed.
     */
    fun filterQueueByAllowedPaths(isAllowedPath: (String) -> Boolean) {
        val mc = controller ?: return
        val current = _state.value.queue
        if (current.isEmpty()) return
        val allowed = current.filter { isAllowedPath(it.filePath) }
        if (allowed.size == current.size) return

        originalUnshuffledQueue = originalUnshuffledQueue.filter { isAllowedPath(it.filePath) }
        if (allowed.isEmpty()) {
            mc.stop()
            mc.clearMediaItems()
            _positionMs.value = 0L
            _durationMs.value = 0L
            _state.update {
                it.copy(
                    queue = emptyList(),
                    currentIndex = 0,
                    isPlaying = false,
                    playWhenReady = false,
                    positionMs = 0L,
                    durationMs = 0L
                )
            }
            lastAccentKey = ""
            _artworkPalette.value = null
            _artworkAccent.value = null
            return
        }

        val activeItem = current.getOrNull(mc.currentMediaItemIndex)
        val activeStillAllowed = activeItem != null && isAllowedPath(activeItem.filePath)
        if (activeStillAllowed && activeItem != null) {
            val newIdx = allowed.indexOfFirst { it.instanceId == activeItem.instanceId }.coerceAtLeast(0)
            applyQueueOrderAroundActive(mc, mc.currentMediaItemIndex, allowed, newIdx)
        } else {
            val wasPlaying = mc.playWhenReady
            mc.setMediaItems(allowed.map(QueueItem::toMediaItem), 0, 0L)
            mc.prepare()
            if (wasPlaying) mc.play() else mc.pause()
        }
        syncFromController(rebuildQueue = true)
    }

    fun toggleCurrentFavorite() {
        val fp = _state.value.currentItem?.fingerprint.orEmpty()
        if (fp.isBlank()) return
        val mc = controller
        if (mc != null) {
            mc.sendCustomCommand(SonoraSessionCommands.CMD_FAVORITE, Bundle.EMPTY)
            _state.update { it.copy(isCurrentFavorite = !it.isCurrentFavorite) }
        } else {
            scope.launch(Dispatchers.IO) {
                val dao = database.personalStateDao()
                val existing = dao.observeState(fp).first() ?: TrackPersonalStateEntity(fingerprint = fp)
                val nextFav = !existing.isFavorite
                dao.upsert(existing.copy(isFavorite = nextFav))
                _state.update { state ->
                    if (state.currentItem?.fingerprint == fp) state.copy(isCurrentFavorite = nextFav)
                    else state
                }
            }
        }
    }

    fun startSleepTimer(
        minutes: Int,
        finishCurrentTrack: Boolean,
        finishCurrentAlbum: Boolean = false,
        fadeOutEnabled: Boolean = true,
        shakeToExtend: Boolean = false
    ) {
        val mc = controller ?: return
        val args = Bundle().apply {
            putInt(SonoraSessionCommands.EXTRA_MINUTES, minutes)
            putBoolean(SonoraSessionCommands.EXTRA_FINISH_TRACK, finishCurrentTrack)
            putBoolean(SonoraSessionCommands.EXTRA_FINISH_ALBUM, finishCurrentAlbum)
            putBoolean(SonoraSessionCommands.EXTRA_FADE_ENABLED, fadeOutEnabled)
            putBoolean(SonoraSessionCommands.EXTRA_SHAKE_EXTEND, shakeToExtend)
        }
        val future = mc.sendCustomCommand(SonoraSessionCommands.CMD_START_SLEEP, args)
        future.addListener(
            { runCatching { future.get().extras }.getOrNull()?.let(::applySleepBundle) },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun extendSleepTimer() {
        val mc = controller ?: return
        val future = mc.sendCustomCommand(SonoraSessionCommands.CMD_EXTEND_SLEEP, Bundle.EMPTY)
        future.addListener(
            { runCatching { future.get().extras }.getOrNull()?.let(::applySleepBundle) },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun cancelSleepTimer() {
        val mc = controller ?: return
        val future = mc.sendCustomCommand(SonoraSessionCommands.CMD_CANCEL_SLEEP, Bundle.EMPTY)
        future.addListener(
            { runCatching { future.get().extras }.getOrNull()?.let(::applySleepBundle) },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun setPlaybackParams(speed: Float, pitchSemitones: Float, linkSpeedPitch: Boolean) {
        val mc = controller ?: return
        val args = Bundle().apply {
            putFloat(SonoraSessionCommands.EXTRA_SPEED, speed)
            putFloat(SonoraSessionCommands.EXTRA_PITCH_SEMITONES, pitchSemitones)
            putBoolean(SonoraSessionCommands.EXTRA_LINK_SPEED_PITCH, linkSpeedPitch)
        }
        mc.sendCustomCommand(SonoraSessionCommands.CMD_SET_PARAMS, args)
    }

    fun setBitPerfectMode(enabled: Boolean) {
        val sampleRate = _state.value.currentItem?.sampleRateHz
        val status = UsbBitPerfectManager.queryAndApply(
            context = context,
            requestEnable = enabled,
            preferredSampleRateHz = sampleRate
        )
        _state.update { it.copy(usbBitPerfectStatus = status) }
        val mc = controller ?: return
        val args = Bundle().apply {
            putBoolean(SonoraSessionCommands.EXTRA_BIT_PERFECT, enabled)
        }
        mc.sendCustomCommand(SonoraSessionCommands.CMD_SET_BIT_PERFECT, args)
    }

    fun refreshUsbBitPerfectStatus(requestEnabled: Boolean) {
        val sampleRate = _state.value.currentItem?.sampleRateHz
        val status = UsbBitPerfectManager.queryAndApply(
            context = context,
            requestEnable = requestEnabled,
            preferredSampleRateHz = sampleRate
        )
        _state.update { it.copy(usbBitPerfectStatus = status) }
    }

    fun resumeLastPositionIfPresent(track: TrackEntity, lastPosMs: Long) {
        val mc = controller ?: return
        if (lastPosMs > 2_000L && lastPosMs < (track.durationMs - 3_000L)) {
            mc.setMediaItems(listOf(QueueItem.fromTrack(track).toMediaItem()), 0, lastPosMs)
            mc.prepare()
            mc.play()
            syncFromController(rebuildQueue = true)
        } else {
            playFromList(listOf(track), 0)
        }
    }
}
