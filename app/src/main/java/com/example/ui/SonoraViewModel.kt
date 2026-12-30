package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.audio.AudioCapabilitiesDetector
import com.example.core.audio.HardwareAudioCapabilities
import com.example.core.companion.AutoBackupWorker
import com.example.core.audio.dsp.DspConfig
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.SonoraPlayerController
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.library.data.LibraryRepository
import com.example.core.library.data.ScanStatus
import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.FolderSummary
import com.example.core.library.data.db.GroupSummary
import com.example.core.library.data.db.LibraryCounts
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.ScanReportEntity
import com.example.core.library.data.db.ScanReportItemEntity
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import com.example.core.library.tags.ArtistIndex
import com.example.core.library.tags.MultiValueConfig
import com.example.core.library.data.prefs.AudioPreferences
import com.example.core.library.data.prefs.CompanionPreferences
import com.example.core.library.data.prefs.FolderFilterMode
import com.example.core.library.data.prefs.HeadphoneBehavior
import com.example.core.library.data.prefs.NavTab
import com.example.core.library.data.prefs.SettingsRepository
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.scanner.DiscoveredFolder
import com.example.core.library.scanner.LibraryScanWorker
import com.example.core.library.search.ParsedSearchQuery
import com.example.core.library.playlists.SmartEvalContext
import com.example.core.library.playlists.SmartPlaylistEngine
import com.example.core.library.playlists.SmartPlaylistSpec
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SongMetadataDisplayConfig
import com.example.core.library.sorting.SortListKeys
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val parsedQuery: ParsedSearchQuery = ParsedSearchQuery(),
    val results: List<TrackEntity> = emptyList(),
    val isSearching: Boolean = false
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class SonoraViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val database: SonoraDatabase,
    private val libraryRepo: LibraryRepository,
    private val settingsRepo: SettingsRepository,
    private val playerController: SonoraPlayerController
) : ViewModel() {

    private val audioCapabilitiesDetector = AudioCapabilitiesDetector(appContext)

    val settings: StateFlow<SonoraSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SonoraSettings())

    val libraryCounts: StateFlow<LibraryCounts> = libraryRepo.libraryCounts
        .distinctUntilChanged()
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            LibraryCounts(0, 0, 0, 0)
        )

    val scanStatus: StateFlow<ScanStatus> = libraryRepo.scanStatus

    val playbackState: StateFlow<PlaybackUiState> = playerController.state
    val positionMs: StateFlow<Long> = playerController.positionMs
    val durationMs: StateFlow<Long> = playerController.durationMs

    val hasCurrentTrack: StateFlow<Boolean> = playbackState
        .map { it.currentItem != null }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val currentTrackId: StateFlow<Long?> = playbackState
        .map { it.currentItem?.trackId }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val currentInstanceId: StateFlow<Long?> = playbackState
        .map { it.currentItem?.instanceId }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val playbackError: StateFlow<String?> = playbackState
        .map { it.playbackError }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val usbBitPerfectStatus: StateFlow<com.example.core.audio.UsbBitPerfectStatus?> = playbackState
        .map { it.usbBitPerfectStatus }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val sleepTimerState: StateFlow<com.example.core.audio.playback.SleepTimerState> = playbackState
        .map { it.sleepTimer }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), com.example.core.audio.playback.SleepTimerState())

    val albumArtAccent: StateFlow<Color?> = playerController.artworkAccent
    val artworkPalette: StateFlow<com.example.core.designsystem.SonoraArtworkPalette?> = playerController.artworkPalette

    private val _settledInstanceId = MutableStateFlow<Long?>(null)
    private val _settledAlbumArtAccent = MutableStateFlow<Color?>(null)
    /**
     * Root theme accent gated on the settled track so SonoraTheme's 35 color animations and
     * static LocalSonoraTokens never recompose the entire app tree mid-slide.
     */
    val settledAlbumArtAccent: StateFlow<Color?> = _settledAlbumArtAccent.asStateFlow()

    fun markTrackSettled(instanceId: Long?, accentOverride: Color? = null) {
        _settledInstanceId.value = instanceId
        val next = accentOverride ?: playerController.artworkAccent.value
        if (_settledAlbumArtAccent.value != next) {
            _settledAlbumArtAccent.value = next
        }
    }

    val artCacheMap: StateFlow<Map<Long, com.example.core.library.data.db.TrackArtCacheEntity>> =
        database.artCacheDao().observeAll()
            .distinctUntilChanged()
            .map { list -> list.associateBy { it.trackId } }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val artCacheProgress: StateFlow<Pair<Int, Int>?> =
        androidx.work.WorkManager.getInstance(appContext)
            .getWorkInfosForUniqueWorkFlow(com.example.core.library.scanner.ArtworkCacheWorker.UNIQUE_WORK_NAME)
            .map { infos ->
                val info = infos.firstOrNull { !it.state.isFinished } ?: return@map null
                val done = info.progress.getInt(com.example.core.library.scanner.ArtworkCacheWorker.KEY_PROCESSED, 0)
                val total = info.progress.getInt(com.example.core.library.scanner.ArtworkCacheWorker.KEY_TOTAL, 0)
                if (total > 0 && done < total) done to total else null
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun enqueueArtworkCache(priorityTrackIds: LongArray = longArrayOf(), replace: Boolean = false) {
        com.example.core.library.scanner.ArtworkCacheWorker.enqueue(appContext, priorityTrackIds, replace)
    }

    private val _backupStatusMessage = MutableStateFlow<String?>(null)
    val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

    private val _refreshMessage = MutableStateFlow<String?>(null)
    val refreshMessage: StateFlow<String?> = _refreshMessage.asStateFlow()

    fun clearRefreshMessage() {
        _refreshMessage.value = null
    }

    @Volatile
    private var activeRefreshJob: Job? = null

    private val _discoveredFolders = MutableStateFlow<List<DiscoveredFolder>>(emptyList())
    val discoveredFolders: StateFlow<List<DiscoveredFolder>> = _discoveredFolders.asStateFlow()

    private val _isDiscoveringFolders = MutableStateFlow(false)
    val isDiscoveringFolders: StateFlow<Boolean> = _isDiscoveringFolders.asStateFlow()

    val allTracks: StateFlow<List<TrackEntity>> = combine(
        libraryRepo.allTracks.distinctUntilChanged(),
        settings.map { it.hiddenTrackFingerprints }.distinctUntilChanged()
    ) { tracks, hidden ->
        if (hidden.isEmpty()) tracks else tracks.filter { it.fingerprint !in hidden }
    }.flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAdded: StateFlow<List<TrackEntity>> = libraryRepo.recentlyAdded
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumSummary>> = libraryRepo.albums
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<ArtistSummary>> = libraryRepo.artists
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albumArtists: StateFlow<List<ArtistSummary>> = libraryRepo.albumArtists
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val genres: StateFlow<List<GroupSummary>> = libraryRepo.genres
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val composers: StateFlow<List<GroupSummary>> = libraryRepo.composers
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val years: StateFlow<List<GroupSummary>> = libraryRepo.years
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderSummary>> = libraryRepo.folders
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistSummary>> = libraryRepo.playlists
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tags: StateFlow<List<TagEntity>> = libraryRepo.tags
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val moods: StateFlow<List<MoodEntity>> = libraryRepo.moods
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestScanReport: StateFlow<ScanReportEntity?> = libraryRepo.latestScanReport
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val latestReportItems: StateFlow<List<ScanReportItemEntity>> = latestScanReport
        .flatMapLatest { report ->
            if (report == null) flowOf(emptyList())
            else libraryRepo.observeReportItems(report.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _audioCapabilities = MutableStateFlow<HardwareAudioCapabilities?>(null)
    val audioCapabilities: StateFlow<HardwareAudioCapabilities?> = _audioCapabilities.asStateFlow()

    val hub: SonoraCompanionHub = SonoraCompanionHub(database, settingsRepo, appContext, viewModelScope)

    val likedTracks: StateFlow<List<TrackEntity>> = combine(
        allTracks,
        hub.personalStates
    ) { tracks, states ->
        val favFps = states.filter { it.isFavorite }.mapTo(HashSet()) { it.fingerprint }
        tracks.filter { it.fingerprint in favFps }
    }.flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val personalStatesByFp: StateFlow<Map<String, com.example.core.library.data.db.TrackPersonalStateEntity>> =
        hub.personalStates
            .map { states -> states.associateBy { it.fingerprint } }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Pre-indexed off the main thread for O(1) artist pages & latest-song artist pictures!
    val artistIndex: StateFlow<ArtistIndex> = combine(
        allTracks,
        settings.map { it.multiValueConfig }.distinctUntilChanged()
    ) { tracks, mvConfig ->
        ArtistIndex.build(tracks, mvConfig)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ArtistIndex.Empty)

    // Live resolved tracks for EVERY smart playlist (evaluated off main thread from tags/moods/notes/personal state).
    private val smartEvalContext: StateFlow<SmartEvalContext> = combine(
        hub.personalStates,
        tags,
        hub.trackTags,
        moods,
        hub.trackMoods
    ) { personal, tagList, tTags, moodList, tMoods ->
        arrayOf<Any>(personal, tagList, tTags, moodList, tMoods)
    }.combine(hub.allNotes) { arr, noteList ->
        @Suppress("UNCHECKED_CAST")
        SmartEvalContext.build(
            personal = arr[0] as List<com.example.core.library.data.db.TrackPersonalStateEntity>,
            tags = arr[1] as List<TagEntity>,
            trackTags = arr[2] as List<com.example.core.library.data.db.TrackTagCrossRef>,
            moods = arr[3] as List<MoodEntity>,
            trackMoods = arr[4] as List<com.example.core.library.data.db.TrackMoodCrossRef>,
            notes = noteList
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            SmartEvalContext(emptyMap(), emptyMap(), emptyMap(), emptyMap())
        )

    val resolvedSmartPlaylistTracks: StateFlow<Map<Long, List<TrackEntity>>> = combine(
        playlists,
        allTracks,
        smartEvalContext
    ) { playlistList, tracks, ctx ->
        if (tracks.isEmpty()) return@combine emptyMap()
        val smartOnly = playlistList.filter { it.isSmart }
        if (smartOnly.isEmpty()) return@combine emptyMap()
        smartOnly.associate { pl ->
            val spec = SmartPlaylistSpec.fromJson(pl.smartRuleJson)
            pl.id to SmartPlaylistEngine.evaluate(tracks, spec, ctx)
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Ordered track list preview (up to 4 distinct-album tracks) per playlist ID for dynamic 2x2 collage covers.
    val playlistCoverTracks: StateFlow<Map<Long, List<TrackEntity>>> = combine(
        playlists,
        allTracks,
        hub.allPlaylistTrackRefs,
        resolvedSmartPlaylistTracks
    ) { playlistList, tracks, refs, smartMap ->
        val byFp = tracks.associateBy { it.fingerprint }
        val refsByPl = refs.groupBy { it.playlistId }
        playlistList.associate { pl ->
            val plTracks = if (pl.isSmart) {
                smartMap[pl.id].orEmpty()
            } else {
                refsByPl[pl.id].orEmpty().sortedBy { it.position }.mapNotNull { byFp[it.fingerprint] }
            }
            val distinctAlbumTracks = plTracks
                .distinctBy { t ->
                    when {
                        t.albumId != null && t.albumId > 0L -> "aid:${t.albumId}"
                        t.album.isNotBlank() -> "alb:${t.album.trim().lowercase()}"
                        else -> "uri:${t.contentUri}"
                    }
                }
                .take(4)
            val chosen = if (distinctAlbumTracks.size >= 4) distinctAlbumTracks else plTracks.take(4)
            pl.id to chosen
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private var searchJob: Job? = null

    init {
        refreshAudioCapabilities()
        playerController.connect()
        hub.ensureDefaultMoods()
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepo.ensureFirstLaunchEpochMs()
            libraryRepo.ensureMultiValueRelationsIndexed()
        }
        viewModelScope.launch {
            playerController.artworkAccent.collect { accent ->
                val curId = playerController.state.value.currentItem?.instanceId
                if (curId == null || _settledInstanceId.value == curId) {
                    if (_settledAlbumArtAccent.value != accent) {
                        _settledAlbumArtAccent.value = accent
                    }
                }
            }
        }
    }

    fun setAlbumArtAccent(@Suppress("UNUSED_PARAMETER") color: Color?) {
        // Root artwork accent is now driven directly from Player.Listener.onMediaItemTransition.
    }

    fun refreshDiscoveredFolders() {
        if (_isDiscoveringFolders.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isDiscoveringFolders.value = true
            try {
                _discoveredFolders.value = libraryRepo.discoverAudioFolders()
            } finally {
                _isDiscoveringFolders.value = false
            }
        }
    }

    // Playback & queue delegation
    fun playFromList(
        tracks: List<TrackEntity>,
        startIndex: Int,
        contextKey: String? = null,
        startPositionMs: Long = 0L
    ) {
        playerController.playFromList(tracks, startIndex, contextKey = contextKey, startPositionMs = startPositionMs)
    }

    fun playNext(track: TrackEntity) {
        playerController.playNext(track)
    }

    fun playNextBatch(tracks: List<TrackEntity>) {
        tracks.asReversed().forEach { playerController.playNext(it) }
    }

    fun addToQueue(track: TrackEntity) {
        playerController.addToQueue(track)
    }

    fun addToQueueBatch(tracks: List<TrackEntity>) {
        tracks.forEach { playerController.addToQueue(it) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        playerController.moveQueueItem(fromIndex, toIndex)
    }

    fun removeQueueItem(index: Int) {
        playerController.removeQueueItem(index)
    }

    fun undoLastQueueChange() {
        playerController.undoLastQueueChange()
    }

    fun removeDuplicateQueueItems(): Int = playerController.removeDuplicateQueueItems()

    fun clearPlayedQueueItems(): Int = playerController.clearPlayedQueueItems()

    fun clearUpcomingQueueItems(): Int = playerController.clearUpcomingQueueItems()

    fun reshuffleUpcomingQueueItems() {
        playerController.reshuffleUpcomingQueueItems()
    }

    fun skipToQueueIndex(index: Int) {
        playerController.skipToQueueIndex(index)
    }

    fun togglePlayPause() {
        playerController.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        playerController.seekTo(positionMs)
    }

    fun skipNext() {
        playerController.skipNext()
    }

    fun skipPrevious() {
        playerController.skipPrevious()
    }

    fun cycleShuffle() {
        playerController.cycleShuffle()
    }

    fun cycleRepeat() {
        playerController.cycleRepeat()
    }

    fun setRepeatMode(mode: SonoraRepeatMode) {
        playerController.setRepeatMode(mode)
    }

    fun setRepeatNCount(count: Int) {
        playerController.setRepeatNCount(count)
    }

    fun setLoopPointA() {
        playerController.setLoopPointA()
    }

    fun setLoopPointB() {
        playerController.setLoopPointB()
    }

    fun setLoopRange(startMs: Long, endMs: Long) {
        playerController.setLoopRange(startMs, endMs)
    }

    fun clearAbLoop() {
        playerController.clearAbLoop()
    }

    fun toggleCurrentFavorite() {
        playerController.toggleCurrentFavorite()
    }

    fun clearPlaybackError() {
        playerController.clearPlaybackError()
    }

    fun startSleepTimer(
        minutes: Int,
        finishCurrentTrack: Boolean,
        finishCurrentAlbum: Boolean = false,
        fadeOutEnabled: Boolean = true,
        shakeToExtend: Boolean = false
    ) {
        playerController.startSleepTimer(minutes, finishCurrentTrack, finishCurrentAlbum, fadeOutEnabled, shakeToExtend)
    }

    fun extendSleepTimer() {
        playerController.extendSleepTimer()
    }

    fun cancelSleepTimer() {
        playerController.cancelSleepTimer()
    }

    fun refreshAudioCapabilities() {
        _audioCapabilities.value = audioCapabilitiesDetector.inspect()
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepo.setOnboardingCompleted(true) }
    }

    @Volatile
    private var pendingFolderSaveJob: Job? = null

    fun triggerScan(useWorkManager: Boolean = true) {
        refreshLibrary(userInitiated = useWorkManager || true)
    }

    /**
     * Single entry point for library refresh across pull-to-refresh, startup, MediaStore observer,
     * and app resume. Never runs two scans concurrently and emits a concise summary message.
     */
    fun refreshLibrary(userInitiated: Boolean = true, quietIfUnchanged: Boolean = false) {
        if (activeRefreshJob?.isActive == true || scanStatus.value.isScanning) return
        val pending = pendingFolderSaveJob
        activeRefreshJob = viewModelScope.launch {
            if (pending != null && pending.isActive) pending.join()
            runCatching {
                libraryRepo.runIncrementalScan()
            }.onSuccess { report ->
                val added = report.addedCount
                val removed = report.missingCount
                val msg = when {
                    added > 0 && removed > 0 -> "$added added, $removed removed"
                    added > 0 -> "$added added"
                    removed > 0 -> "$removed removed"
                    report.changedCount > 0 || report.movedCount > 0 ->
                        "${report.changedCount + report.movedCount} updated"
                    else -> "Already up to date"
                }
                if (userInitiated || (!quietIfUnchanged || added > 0 || removed > 0)) {
                    _refreshMessage.value = msg
                }
            }.onFailure { err ->
                if (userInitiated) {
                    _refreshMessage.value = err.message ?: "Library refresh failed"
                }
            }
        }
    }

    fun saveAndStartScan(selectedPaths: Set<String>? = null, useWorkManager: Boolean = true) {
        val job = viewModelScope.launch {
            if (selectedPaths != null) {
                val normalized = selectedPaths.map {
                    com.example.core.library.data.prefs.ScanSettings.displayRelativePath(it).ifBlank { it }
                }.toSet()
                settingsRepo.updateScanSettings { current ->
                    val updated = current.copy(selectedFolders = normalized)
                    playerController.filterQueueByAllowedPaths { filePath -> updated.isFolderPathAllowed(filePath) }
                    updated
                }
            } else {
                pendingFolderSaveJob?.join()
            }
            if (useWorkManager) {
                LibraryScanWorker.enqueue(appContext)
            } else {
                runCatching { libraryRepo.runIncrementalScan() }
            }
        }
        pendingFolderSaveJob = job
    }

    fun onSearchQueryChanged(query: String) {
        _searchState.value = _searchState.value.copy(query = query, isSearching = query.isNotBlank())
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchState.value = SearchUiState()
            return
        }
        searchJob = viewModelScope.launch {
            delay(120)
            val (parsed, results) = libraryRepo.searchTracks(query)
            _searchState.value = SearchUiState(
                query = query,
                parsedQuery = parsed,
                results = results,
                isSearching = false
            )
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch { libraryRepo.createPlaylist(name) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { libraryRepo.deletePlaylist(id) }
    }

    // Appearance mutations (Phase 3 & 10)
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun setParticlesEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setParticlesEnabled(enabled) }
    }

    // Navigation tabs (Phase 5)
    fun saveNavTabs(order: List<NavTab>, visibleIds: Set<String>) {
        viewModelScope.launch { settingsRepo.saveNavTabs(order, visibleIds) }
    }

    fun setHomeTabId(tabId: String) {
        viewModelScope.launch { settingsRepo.setHomeTabId(tabId) }
    }

    fun setPreferLrcOverEmbedded(preferLrc: Boolean) {
        viewModelScope.launch { settingsRepo.setPreferLrcOverEmbedded(preferLrc) }
    }

    fun setPreferSyncedLyrics(preferSynced: Boolean) {
        viewModelScope.launch { settingsRepo.setPreferSyncedLyrics(preferSynced) }
    }

    fun setPlaylistOrderIds(ids: List<Long>) {
        viewModelScope.launch { settingsRepo.setPlaylistOrderIds(ids) }
    }

    fun setPlaylistCoverUri(playlistId: Long, uri: String?) {
        viewModelScope.launch { settingsRepo.setPlaylistCoverUri(playlistId, uri) }
    }

    fun setPlaylistReorderUnlocked(unlocked: Boolean) {
        viewModelScope.launch { settingsRepo.setPlaylistReorderUnlocked(unlocked) }
    }

    fun setHasSeenTour(seen: Boolean) {
        viewModelScope.launch { settingsRepo.setHasSeenTour(seen) }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            database.playlistDao().renamePlaylist(playlistId, clean)
        }
    }

    fun setPlaylistPinned(playlistId: Long, pinned: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            database.playlistDao().setPlaylistPinned(playlistId, pinned)
        }
    }

    private val savedScrollPositions = HashMap<String, Pair<Int, Int>>()

    fun saveScrollPosition(key: String, index: Int, offset: Int) {
        savedScrollPositions[key] = index to offset
    }

    fun getScrollPosition(key: String): Pair<Int, Int> =
        savedScrollPositions[key] ?: (0 to 0)

    // Per-list sorting (Phase 7) — sorting Queue never restarts the current track
    fun setSortForList(listKey: String, option: ListSortOption) {
        viewModelScope.launch { settingsRepo.setSortForList(listKey, option) }
        if (listKey == SortListKeys.QUEUE) {
            playerController.sortQueuePreservingCurrent(option)
        }
    }

    // Music source & folder mode (#5)
    fun setMusicSourceMode(mode: com.example.core.library.data.prefs.MusicSourceMode) {
        val prev = pendingFolderSaveJob
        val job = viewModelScope.launch {
            prev?.join()
            settingsRepo.updateScanSettings { current ->
                val nextFolderMode = if (mode == com.example.core.library.data.prefs.MusicSourceMode.SELECTED_FOLDERS) {
                    FolderFilterMode.INCLUSIVE
                } else {
                    FolderFilterMode.EXCLUSIVE
                }
                val updated = current.copy(musicSourceMode = mode, folderMode = nextFolderMode)
                playerController.filterQueueByAllowedPaths { path -> updated.isFolderPathAllowed(path) }
                updated
            }
            if (settings.value.onboardingCompleted) {
                LibraryScanWorker.enqueue(appContext)
            }
        }
        pendingFolderSaveJob = job
    }

    fun setFolderMode(mode: FolderFilterMode) {
        val prev = pendingFolderSaveJob
        pendingFolderSaveJob = viewModelScope.launch {
            prev?.join()
            settingsRepo.updateScanSettings { current ->
                val updated = current.copy(folderMode = mode)
                playerController.filterQueueByAllowedPaths { path -> updated.isFolderPathAllowed(path) }
                updated
            }
        }
    }

    fun toggleSelectedFolder(path: String, autoRescan: Boolean = true) {
        val display = com.example.core.library.data.prefs.ScanSettings.displayRelativePath(path).ifBlank { path }
        val key = com.example.core.library.data.prefs.ScanSettings.canonicalRelativePath(path)
        val prev = pendingFolderSaveJob
        pendingFolderSaveJob = viewModelScope.launch {
            prev?.join()
            settingsRepo.updateScanSettings { current ->
                val exists = current.selectedFolders.any {
                    com.example.core.library.data.prefs.ScanSettings.canonicalRelativePath(it) == key
                }
                val updatedSet = if (exists) {
                    current.selectedFolders.filterNot {
                        com.example.core.library.data.prefs.ScanSettings.canonicalRelativePath(it) == key
                    }.toSet()
                } else {
                    current.selectedFolders + display
                }
                val updated = current.copy(selectedFolders = updatedSet)
                playerController.filterQueueByAllowedPaths { filePath -> updated.isFolderPathAllowed(filePath) }
                updated
            }
            if (autoRescan && settings.value.onboardingCompleted) {
                LibraryScanWorker.enqueue(appContext)
            }
        }
    }

    fun setSelectedFolders(paths: Set<String>, autoRescan: Boolean = true) {
        val normalized = paths.map {
            com.example.core.library.data.prefs.ScanSettings.displayRelativePath(it).ifBlank { it }
        }.toSet()
        val prev = pendingFolderSaveJob
        pendingFolderSaveJob = viewModelScope.launch {
            prev?.join()
            settingsRepo.updateScanSettings { current ->
                val updated = current.copy(selectedFolders = normalized)
                playerController.filterQueueByAllowedPaths { filePath -> updated.isFolderPathAllowed(filePath) }
                updated
            }
            if (autoRescan && settings.value.onboardingCompleted) {
                LibraryScanWorker.enqueue(appContext)
            }
        }
    }

    fun cycleAbLoop(): String = playerController.cycleAbLoopAtCurrentPosition()

    fun setHideRecordings(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(hideRecordings = enabled) } }
    }

    fun setHideShortClips(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(hideShortClips = enabled) } }
    }

    fun setRespectNoMedia(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(respectNoMedia = enabled) } }
    }

    fun setMinDurationSeconds(sec: Int) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(minDurationSeconds = sec) } }
    }

    fun setMinFileSizeKb(kb: Int) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(minFileSizeKb = kb) } }
    }

    fun resetScanSettings() {
        viewModelScope.launch { settingsRepo.resetScanSettings() }
    }

    // Playback preferences (Phase 10)
    fun setGaplessEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(gaplessEnabled = enabled) } }
    }

    fun setResumeOnRestart(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(resumeOnRestart = enabled) } }
    }

    fun setHeadphoneBehavior(behavior: HeadphoneBehavior) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(headphoneBehavior = behavior) } }
    }

    fun setCrossfadeMs(ms: Int) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(crossfadeMs = ms) } }
    }

    fun setReplayGainMode(mode: String) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(replayGainMode = mode) } }
    }

    fun setUsbBitPerfect(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(usbBitPerfectEnabled = enabled) } }
        playerController.setBitPerfectMode(enabled)
    }

    fun setPlaybackParams(speed: Float, pitchSemitones: Float, linkSpeedAndPitch: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateAudioPreferences {
                it.copy(speed = speed, pitchSemitones = pitchSemitones, linkSpeedAndPitch = linkSpeedAndPitch)
            }
        }
        playerController.setPlaybackParams(speed, pitchSemitones, linkSpeedAndPitch)
    }

    fun updateAudioPreferences(transform: (AudioPreferences) -> AudioPreferences) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences(transform) }
    }

    fun updateThemeConfig(transform: (ThemeConfig) -> ThemeConfig) {
        viewModelScope.launch { settingsRepo.updateThemeConfig(transform) }
    }

    fun updateMultiValueConfig(config: MultiValueConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepo.updateMultiValueConfig { config }
            libraryRepo.reindexMultiValueRelations(config)
        }
    }

    fun updateSongMetadataDisplay(config: SongMetadataDisplayConfig) {
        viewModelScope.launch {
            settingsRepo.setSongMetadataDisplay(config)
        }
    }

    fun updateNowPlayingInfoConfig(config: com.example.core.library.sorting.NowPlayingInfoConfig) {
        viewModelScope.launch {
            settingsRepo.setNowPlayingInfoConfig(config)
        }
    }

    fun updateListFabConfig(config: com.example.core.library.sorting.ListFabConfig) {
        viewModelScope.launch {
            settingsRepo.setListFabConfig(config)
        }
    }

    fun setCustomOrderUnlocked(listKey: String, unlocked: Boolean) {
        viewModelScope.launch {
            settingsRepo.setCustomOrderUnlocked(listKey, unlocked)
        }
    }

    fun setLyricsFolderTreeUri(uriString: String) {
        viewModelScope.launch { settingsRepo.setLyricsFolderTreeUri(uriString) }
    }

    fun setBackupFolderTreeUri(uriString: String) {
        viewModelScope.launch {
            settingsRepo.setBackupFolderTreeUri(uriString)
            _backupStatusMessage.value = "Backup folder connected"
            if (settings.value.autoBackupEnabled) {
                AutoBackupWorker.schedule(appContext, true)
            }
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setAutoBackupEnabled(enabled)
            AutoBackupWorker.schedule(appContext, enabled && settings.value.backupFolderTreeUri.isNotBlank())
            _backupStatusMessage.value = if (enabled) "Daily auto-backup scheduled" else "Auto-backup paused"
        }
    }

    fun runManualBackupNow() {
        val treeUri = settings.value.backupFolderTreeUri
        if (treeUri.isBlank()) {
            _backupStatusMessage.value = "Pick a backup folder first"
            return
        }
        _backupStatusMessage.value = "Writing backup..."
        viewModelScope.launch(Dispatchers.IO) {
            val fileName = AutoBackupWorker.writeBackupToSafFolder(
                context = appContext,
                database = database,
                settingsRepo = settingsRepo,
                treeUriString = treeUri
            )
            _backupStatusMessage.value = if (fileName != null) {
                "Saved $fileName"
            } else {
                "Backup failed — re-select folder"
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        _backupStatusMessage.value = "Restoring backup..."
        viewModelScope.launch(Dispatchers.IO) {
            val json = runCatching {
                appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (json.isNullOrBlank()) {
                _backupStatusMessage.value = "Could not read backup file"
                return@launch
            }
            hub.restoreBackup(json) { ok ->
                _backupStatusMessage.value = if (ok) "Backup restored successfully" else "Invalid backup file"
            }
        }
    }

    fun observeTrackStats(fingerprint: String): Flow<TrackPlayStatsSummary> =
        if (fingerprint.isBlank()) flowOf(TrackPlayStatsSummary())
        else database.phaseDao().observeTrackPlayStats(fingerprint)

    fun observeTrackPlayEvents(fingerprint: String): Flow<List<PlayEventEntity>> =
        if (fingerprint.isBlank()) flowOf(emptyList())
        else database.phaseDao().observePlayEventsForTrack(fingerprint)

    fun observeBookmarks(fingerprint: String): Flow<List<BookmarkEntity>> =
        if (fingerprint.isBlank()) flowOf(emptyList())
        else hub.observeBookmarks(fingerprint)

    fun observeNotesForTrack(fingerprint: String): Flow<List<NoteEntity>> =
        if (fingerprint.isBlank()) flowOf(emptyList())
        else hub.observeNotesFor("track", fingerprint)

    fun addBookmark(fingerprint: String, positionMs: Long, note: String) {
        if (fingerprint.isBlank()) return
        hub.addBookmark(fingerprint, positionMs, note)
    }

    fun deleteBookmark(id: Long) {
        hub.deleteBookmark(id)
    }

    fun setTrackRating(fingerprint: String, ratingStars: Float) {
        if (fingerprint.isBlank()) return
        hub.setRatingHalfStars(fingerprint, (ratingStars * 2f).toInt().coerceIn(0, 10))
    }

    fun toggleTrackTag(fingerprint: String, tagId: Long, currentlyAttached: Boolean) {
        if (fingerprint.isBlank()) return
        hub.toggleTrackTag(fingerprint, tagId, currentlyAttached)
    }

    fun createTagAndAttach(fingerprint: String, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val id = database.tagAndMoodDao().insertTag(TagEntity(name = clean))
            if (fingerprint.isNotBlank() && id > 0L) {
                database.phaseDao().insertTrackTag(com.example.core.library.data.db.TrackTagCrossRef(fingerprint, id))
            }
        }
    }

    fun toggleTrackMood(fingerprint: String, moodId: Long, currentlyAttached: Boolean) {
        if (fingerprint.isBlank()) return
        if (currentlyAttached) hub.removeTrackMood(fingerprint, moodId)
        else hub.setTrackMood(fingerprint, moodId, 75)
    }

    fun addTrackNote(fingerprint: String, body: String, timestampMs: Long?) {
        if (fingerprint.isBlank() || body.isBlank()) return
        hub.addNote("track", fingerprint, body, timestampMs)
    }

    fun addTrackNoteWithPhoto(fingerprint: String, body: String, timestampMs: Long?, photoUri: String?) {
        if (fingerprint.isBlank() || (body.isBlank() && photoUri.isNullOrBlank())) return
        viewModelScope.launch(Dispatchers.IO) {
            database.phaseDao().insertNote(
                NoteEntity(
                    targetType = "track",
                    targetKey = fingerprint,
                    body = body.trim().ifBlank { "Memory" },
                    timestampMs = timestampMs,
                    photoUri = photoUri
                )
            )
        }
    }

    fun deleteNote(id: Long) {
        hub.deleteNote(id)
    }

    fun observeListMemory(contextKey: String): Flow<com.example.core.library.data.db.ListPlaybackMemoryEntity?> =
        database.v7FeaturesDao().observeListMemory(contextKey)

    val allListMemories: StateFlow<Map<String, com.example.core.library.data.db.ListPlaybackMemoryEntity>> =
        database.v7FeaturesDao().observeAllListMemories()
            .map { list -> list.associateBy { it.contextKey } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    fun observeAbLoops(fingerprint: String): Flow<List<com.example.core.library.data.db.SavedAbLoopEntity>> =
        if (fingerprint.isBlank()) flowOf(emptyList())
        else database.v7FeaturesDao().observeAbLoops(fingerprint)

    fun saveAbLoop(fingerprint: String, label: String, startMs: Long, endMs: Long, speed: Float) {
        if (fingerprint.isBlank() || endMs <= startMs) return
        viewModelScope.launch(Dispatchers.IO) {
            database.v7FeaturesDao().insertAbLoop(
                com.example.core.library.data.db.SavedAbLoopEntity(
                    fingerprint = fingerprint,
                    label = label.trim().ifBlank { "Loop" },
                    startMs = startMs,
                    endMs = endMs,
                    speed = speed.coerceIn(0.5f, 2.0f)
                )
            )
        }
    }

    fun deleteAbLoop(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            database.v7FeaturesDao().deleteAbLoop(id)
        }
    }

    fun observeCustomOrder(listKey: String): Flow<List<String>> =
        database.v7FeaturesDao().observeCustomOrder(listKey).map { rows -> rows.map { it.itemKey } }

    fun saveCustomOrder(listKey: String, itemKeys: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            val dao = database.v7FeaturesDao()
            dao.clearCustomOrder(listKey)
            if (itemKeys.isNotEmpty()) {
                dao.upsertCustomOrder(
                    itemKeys.mapIndexed { idx, key ->
                        com.example.core.library.data.db.ListCustomOrderEntity(
                            listKey = listKey,
                            itemKey = key,
                            position = idx
                        )
                    }
                )
            }
        }
    }

    fun setRatingHalfStarsBatch(fingerprints: Collection<String>, halfStars: Int) {
        if (fingerprints.isEmpty()) return
        val clamped = halfStars.coerceIn(0, 10)
        viewModelScope.launch(Dispatchers.IO) {
            val dao = database.personalStateDao()
            for (fp in fingerprints) {
                if (fp.isBlank()) continue
                val existing = dao.observeState(fp).first()
                    ?: com.example.core.library.data.db.TrackPersonalStateEntity(fingerprint = fp)
                dao.upsert(existing.copy(ratingHalfStars = clamped))
            }
        }
    }

    fun setTrackTrimPoints(fingerprint: String, startMs: Long, endMs: Long) {
        if (fingerprint.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dao = database.personalStateDao()
            val existing = dao.observeState(fingerprint).first()
                ?: com.example.core.library.data.db.TrackPersonalStateEntity(fingerprint = fingerprint)
            dao.upsert(
                existing.copy(
                    trimStartMs = startMs.coerceAtLeast(0L),
                    trimEndMs = endMs.coerceAtLeast(0L)
                )
            )
        }
    }

    fun mergePlaylistsIntoNew(name: String, tracks: List<TrackEntity>) {
        val clean = name.trim()
        if (clean.isEmpty() || tracks.isEmpty()) return
        hub.createPlaylistAndAddTracks(clean, tracks.distinctBy { it.fingerprint })
    }

    fun updateCompanion(transform: (CompanionPreferences) -> CompanionPreferences) {
        viewModelScope.launch { settingsRepo.updateCompanion(transform) }
    }

    // Task 1: Library refresh preferences
    fun setRefreshOnStartup(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setRefreshOnStartup(enabled) }
    }

    fun setRefreshOnFileChange(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setRefreshOnFileChange(enabled) }
    }

    // Task 6: App font scale
    fun setFontScalePercent(percent: Int) {
        viewModelScope.launch { settingsRepo.setFontScalePercent(percent) }
    }

    // Task 10: Corner light bulb glow preferences
    fun setGlowEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setGlowEnabled(enabled) }
    }

    fun setGlowIntensity(intensity: Float) {
        viewModelScope.launch { settingsRepo.setGlowIntensity(intensity) }
    }

    fun setGlowSize(size: Float) {
        viewModelScope.launch { settingsRepo.setGlowSize(size) }
    }

    fun setGlowBreathing(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setGlowBreathing(enabled) }
    }

    fun setGlowWarmNightLight(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setGlowWarmNightLight(enabled) }
    }

    // Task 11: Daily mix reshuffle
    fun reshuffleHomeMixes() {
        val epochDay = System.currentTimeMillis() / com.example.core.library.playlists.SmartPlaylistEngine.DAY_MS
        viewModelScope.launch { settingsRepo.bumpMixReshuffleSeed(epochDay) }
    }

    // Task 7: Song menu actions
    fun hideTrack(fingerprint: String) {
        if (fingerprint.isBlank()) return
        viewModelScope.launch {
            settingsRepo.hideTrackFingerprint(fingerprint)
            _refreshMessage.value = "Hidden from library"
        }
    }

    fun unhideAllTracks() {
        viewModelScope.launch {
            settingsRepo.clearHiddenTrackFingerprints()
            _refreshMessage.value = "Restored hidden songs"
        }
    }

    fun deleteTracksFromDb(ids: List<Long>) {
        if (ids.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { database.trackDao().deleteByIds(ids) }
            refreshLibrary(userInitiated = false, quietIfUnchanged = true)
        }
    }

    fun rescanSingleFile(track: TrackEntity) {
        val path = track.filePath
        if (path.isNotBlank()) {
            android.media.MediaScannerConnection.scanFile(
                appContext,
                arrayOf(path),
                null
            ) { _, _ ->
                refreshLibrary(userInitiated = true, quietIfUnchanged = false)
            }
        } else {
            refreshLibrary(userInitiated = true, quietIfUnchanged = false)
        }
    }

    fun replaceTrackCover(track: TrackEntity, imageUri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val raw = appContext.contentResolver.openInputStream(imageUri)?.use { stream ->
                    android.graphics.BitmapFactory.decodeStream(stream)
                } ?: error("Could not decode image")

                val cacheDir = java.io.File(appContext.filesDir, "art_cache").apply { mkdirs() }
                val stamp = System.currentTimeMillis()
                val coverFile = java.io.File(cacheDir, "custom_cover_${track.id}_$stamp.webp")
                val thumbFile = java.io.File(cacheDir, "custom_thumb_${track.id}_$stamp.webp")

                fun scaleDown(src: android.graphics.Bitmap, maxDim: Int): android.graphics.Bitmap {
                    val maxSide = maxOf(src.width, src.height)
                    if (maxSide <= maxDim) return src
                    val ratio = maxDim.toFloat() / maxSide.toFloat()
                    return android.graphics.Bitmap.createScaledBitmap(
                        src,
                        (src.width * ratio).toInt().coerceAtLeast(1),
                        (src.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                }

                val compressFmt = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    android.graphics.Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    android.graphics.Bitmap.CompressFormat.WEBP
                }

                val coverBmp = scaleDown(raw, 1080)
                coverFile.outputStream().use { coverBmp.compress(compressFmt, 88, it) }
                val thumbBmp = scaleDown(coverBmp, 256)
                thumbFile.outputStream().use { thumbBmp.compress(compressFmt, 84, it) }

                val palette = androidx.palette.graphics.Palette.from(thumbBmp).generate()
                val entity = com.example.core.library.data.db.TrackArtCacheEntity(
                    trackId = track.id,
                    lastModifiedMs = track.lastModifiedMs,
                    sizeBytes = track.sizeBytes,
                    hasArt = true,
                    thumbPath = thumbFile.absolutePath,
                    coverPath = coverFile.absolutePath,
                    dominantArgb = palette.getDominantColor(0),
                    vibrantArgb = palette.getVibrantColor(0),
                    lightVibrantArgb = palette.getLightVibrantColor(0),
                    darkVibrantArgb = palette.getDarkVibrantColor(0),
                    mutedArgb = palette.getMutedColor(0),
                    darkMutedArgb = palette.getDarkMutedColor(0),
                    lightMutedArgb = palette.getLightMutedColor(0),
                    updatedAtMs = stamp
                )
                database.artCacheDao().upsert(entity)
                if (thumbBmp !== coverBmp) thumbBmp.recycle()
                if (coverBmp !== raw) coverBmp.recycle()
                raw.recycle()
            }
            _refreshMessage.value = if (result.isSuccess) "Cover updated" else "Could not update cover"
        }
    }

    fun playMixFromTrack(seed: TrackEntity) {
        val pool = allTracks.value
        if (pool.isEmpty()) return
        val seedGenre = seed.genre.trim().lowercase()
        val seedArtist = seed.artist.trim().lowercase()
        val seedYear = seed.year ?: 0
        val related = pool.filter { it.id != seed.id }.sortedByDescending { candidate ->
            var score = 0
            if (seedGenre.isNotBlank() && candidate.genre.trim().lowercase() == seedGenre) score += 4
            if (seedArtist.isNotBlank() && candidate.artist.trim().lowercase() == seedArtist) score += 3
            if (seedYear in 1901..2099 && candidate.year != null && kotlin.math.abs(candidate.year - seedYear) <= 5) score += 2
            score
        }
        val topMatches = related.take(24).shuffled()
        val mix = (listOf(seed) + topMatches).distinctBy { it.id }
        playFromList(mix, 0, contextKey = "mix:${seed.id}")
    }

    fun resetAudioPreferences() {
        viewModelScope.launch {
            settingsRepo.updateAudioPreferences { AudioPreferences() }
        }
        hub.updateDspConfig { DspConfig() }
        playerController.setPlaybackParams(1f, 0f, false)
        playerController.setBitPerfectMode(false)
    }
}
