package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.audio.playback.SonoraSessionCommands
import com.example.core.companion.LyricsLoader
import com.example.core.crash.SonoraCrashHandler
import com.example.core.designsystem.LocalSonoraBackdrop
import com.example.core.designsystem.LocalSonoraHazeState
import com.example.core.designsystem.LocalSonoraSky
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.sonoraAmbientBackground
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import com.example.core.library.data.prefs.NavTab
import com.example.core.library.sorting.SortListKeys
import com.example.core.ui.AddToPlaylistSheet
import com.example.core.ui.CanvasAddRequest
import com.example.core.ui.EditTabsSheet
import com.example.core.ui.LocalSonoraCanvasActions
import com.example.core.ui.LocalSonoraSelectionHostState
import com.example.core.ui.LocalSonoraSelectionOverlaySlot
import com.example.core.ui.MultiValuePickRequest
import com.example.core.ui.MultiValuePickerDialog
import com.example.core.ui.SonoraCanvasActions
import com.example.core.ui.SonoraFloatingBottomBar
import com.example.core.ui.SonoraSelectionBarOverlayHost
import com.example.core.ui.SonoraSelectionHostState
import com.example.core.ui.icon
import com.example.core.ui.openMultiValueOrDirect
import com.example.feature.canvas.FreestyleCanvasScreen
import com.example.feature.companion.LyricsScreen
import com.example.feature.home.HomeScreen
import com.example.feature.library.EntityDetailScreen
import com.example.feature.library.EntityKind
import com.example.feature.library.EntityPageTarget
import com.example.feature.library.LibraryScreen
import com.example.feature.library.PlaylistDetailScreen
import com.example.feature.library.PlaylistDetailTarget
import com.example.feature.more.AboutScreen
import com.example.feature.more.AudioEngineScreen
import com.example.feature.more.ScannerScreen
import com.example.feature.more.SettingsScreen
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.onboarding.SonoraTourGuideOverlay
import com.example.feature.player.SleepTimerSheet
import com.example.feature.player.SonoraPlayerOverlay
import com.example.feature.search.SearchScreen
import com.example.feature.splash.SplashOverlay
import com.example.feature.tags.SmartPlaylistBuilderScreen
import com.example.feature.tags.TagEditorAndHealthScreen
import com.example.ui.SonoraViewModel
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.skydoves.cloudy.rememberSky
import com.skydoves.cloudy.sky
import dagger.hilt.android.AndroidEntryPoint
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.withFrameNanos
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.library.data.prefs.MusicSourceMode
import com.example.core.library.data.prefs.SwipeAction
import com.example.core.library.scanner.LibraryScanCoordinator
import com.example.core.library.sorting.displayArtist
import com.example.core.ui.LocalSonoraLibraryRefresh
import com.example.core.ui.LocalSonoraSongActions
import com.example.core.ui.LocalSonoraSwipeDispatcher
import com.example.core.ui.SongActionRequest
import com.example.core.ui.SongActionsController
import com.example.core.ui.SongActionsSheet
import com.example.core.ui.SonoraLibraryRefreshController
import com.example.core.ui.SonoraSwipeDispatcher
import com.example.core.ui.shareTracks

enum class AppSubScreen {
    NONE,
    SETTINGS,
    SCANNER,
    AUDIO_ENGINE,
    TAG_EDITOR,
    SMART_BUILDER,
    STATS_BACKUP,
    ABOUT
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var expandRequestCounter by mutableIntStateOf(0)
    private var pendingShortcut by mutableStateOf<String?>(null)
    private var shortcutCounter by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = androidx.activity.SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        consumeIntentExtras(intent)
        com.example.core.debug.SonoraTransitionProbe.logBuildType(applicationContext)

        setContent {
            val viewModel: SonoraViewModel = hiltViewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val albumArtAccent by viewModel.settledAlbumArtAccent.collectAsStateWithLifecycle()
            val discoveredFolders by viewModel.discoveredFolders.collectAsStateWithLifecycle()
            val isDiscoveringFolders by viewModel.isDiscoveringFolders.collectAsStateWithLifecycle()
            val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()

            var showSplash by rememberSaveable { mutableStateOf(true) }
            var pendingCrashLog by remember {
                mutableStateOf(SonoraCrashHandler.readPendingCrashLog(applicationContext))
            }

            SonoraTheme(
                themeConfig = settings.themeConfig,
                albumArtAccent = albumArtAccent,
                fontScalePercent = settings.fontScalePercent
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize().sonoraAmbientBackground(),
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (!settings.onboardingCompleted) {
                            OnboardingScreen(
                                settings = settings,
                                discoveredFolders = discoveredFolders,
                                isDiscoveringFolders = isDiscoveringFolders,
                                scanStatus = scanStatus,
                                onRefreshFolders = viewModel::refreshDiscoveredFolders,
                                onToggleFolder = { path -> viewModel.toggleSelectedFolder(path, autoRescan = false) },
                                onSetSelectedFolders = { paths -> viewModel.setSelectedFolders(paths, autoRescan = false) },
                                onSetHideRecordings = viewModel::setHideRecordings,
                                onSetHideShortClips = viewModel::setHideShortClips,
                                onStartScan = { viewModel.saveAndStartScan() },
                                onFinish = { viewModel.completeOnboarding() },
                                onSetMusicSourceMode = viewModel::setMusicSourceMode
                            )
                        } else {
                            SonoraAppShell(
                                viewModel = viewModel,
                                expandRequestCounter = expandRequestCounter,
                                pendingShortcut = pendingShortcut,
                                shortcutCounter = shortcutCounter
                            )
                        }

                        AnimatedVisibility(
                            visible = showSplash,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            SplashOverlay(onFinished = { showSplash = false })
                        }
                    }

                    pendingCrashLog?.let { log ->
                        val clipboard = LocalClipboardManager.current
                        AlertDialog(
                            onDismissRequest = {
                                SonoraCrashHandler.clearPendingCrashLog(applicationContext)
                                pendingCrashLog = null
                            },
                            title = { Text("Sonata stopped unexpectedly") },
                            text = {
                                Column(
                                    modifier = Modifier.verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("A crash report was saved locally on this device so you can inspect or share it.")
                                    Text(
                                        text = log.take(1200),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(log))
                                        SonoraCrashHandler.clearPendingCrashLog(applicationContext)
                                        pendingCrashLog = null
                                    },
                                    modifier = Modifier.testTag("crash_dialog_copy")
                                ) {
                                    Text("Copy crash log")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    SonoraCrashHandler.clearPendingCrashLog(applicationContext)
                                    pendingCrashLog = null
                                }) {
                                    Text("Dismiss")
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntentExtras(intent)
    }

    private fun consumeIntentExtras(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(SonoraSessionCommands.EXTRA_EXPAND_PLAYER, false)) {
            expandRequestCounter++
            intent.removeExtra(SonoraSessionCommands.EXTRA_EXPAND_PLAYER)
        }
        val shortcut = intent.getStringExtra("sonora_shortcut")
        if (!shortcut.isNullOrBlank()) {
            pendingShortcut = shortcut
            shortcutCounter++
            intent.removeExtra("sonora_shortcut")
        }
    }
}

@Composable
fun SonoraAppShell(
    viewModel: SonoraViewModel,
    expandRequestCounter: Int = 0,
    pendingShortcut: String? = null,
    shortcutCounter: Int = 0
) {
    androidx.compose.runtime.SideEffect {
        com.example.core.debug.SonoraTransitionProbe.recordRecomposition("SonoraAppShell")
    }
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val counts by viewModel.libraryCounts.collectAsStateWithLifecycle()
    val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()
    val refreshMessage by viewModel.refreshMessage.collectAsStateWithLifecycle()
    val hasCurrentTrack by viewModel.hasCurrentTrack.collectAsStateWithLifecycle()
    val currentTrackId by viewModel.currentTrackId.collectAsStateWithLifecycle()
    val playbackError by viewModel.playbackError.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val likedTracks by viewModel.likedTracks.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val discoveredFolders by viewModel.discoveredFolders.collectAsStateWithLifecycle()
    val isDiscoveringFolders by viewModel.isDiscoveringFolders.collectAsStateWithLifecycle()
    val audioCaps by viewModel.audioCapabilities.collectAsStateWithLifecycle()
    val recentSearches by viewModel.hub.recentSearches.collectAsStateWithLifecycle()
    val tagEditHistory by viewModel.hub.tagEditHistory.collectAsStateWithLifecycle()
    val eqPresets by viewModel.hub.eqPresets.collectAsStateWithLifecycle()
    val dspConfig by viewModel.hub.dspConfig.collectAsStateWithLifecycle()

    val personalStates by viewModel.hub.personalStates.collectAsStateWithLifecycle()
    val personalStatesByFp by viewModel.personalStatesByFp.collectAsStateWithLifecycle()
    val artistIndex by viewModel.artistIndex.collectAsStateWithLifecycle()
    val artCacheMap by viewModel.artCacheMap.collectAsStateWithLifecycle()
    val artCacheProgress by viewModel.artCacheProgress.collectAsStateWithLifecycle()
    val backupStatusMessage by viewModel.backupStatusMessage.collectAsStateWithLifecycle()
    val allMoods by viewModel.moods.collectAsStateWithLifecycle()
    val trackMoods by viewModel.hub.trackMoods.collectAsStateWithLifecycle()
    val allTags by viewModel.tags.collectAsStateWithLifecycle()
    val trackTags by viewModel.hub.trackTags.collectAsStateWithLifecycle()
    val allNotes by viewModel.hub.allNotes.collectAsStateWithLifecycle()
    val statsReport by viewModel.hub.statsReport.collectAsStateWithLifecycle()
    val playEvents by viewModel.hub.playEvents.collectAsStateWithLifecycle()
    var playerProgressProvider by remember { mutableStateOf<() -> Float>({ 0f }) }
    var playerTravelPx by remember { mutableStateOf(1f) }
    var playerCovering by remember { mutableStateOf(false) }

    // Kick off background WebP artwork & Palette caching ONLY when active tracks are missing from cache.
    LaunchedEffect(allTracks.size) {
        if (allTracks.isNotEmpty() && artCacheMap.size < allTracks.size) {
            val snap = viewModel.playbackState.value
            val priority = buildList {
                snap.currentItem?.trackId?.let { if (it > 0L) add(it) }
                snap.queue.take(15).forEach { if (it.trackId > 0L) add(it.trackId) }
                allTracks.take(30).forEach { if (it.id > 0L) add(it.id) }
            }.distinct().toLongArray()
            viewModel.enqueueArtworkCache(priorityTrackIds = priority, replace = false)
        }
    }
    val favoriteFps = remember(personalStates) {
        personalStates.filter { it.isFavorite }.mapTo(HashSet()) { it.fingerprint }
    }

    val visibleTabs = remember(settings.tabOrder, settings.visibleTabs) {
        settings.visibleOrderedTabs()
    }
    val resolvedSmartTracks by viewModel.resolvedSmartPlaylistTracks.collectAsStateWithLifecycle()
    val playlistCoverTracks by viewModel.playlistCoverTracks.collectAsStateWithLifecycle()
    val allListMemories by viewModel.allListMemories.collectAsStateWithLifecycle()
    val homeTab = remember(settings.homeTabId, settings.tabOrder, settings.visibleTabs) {
        settings.effectiveHomeTab()
    }
    var didApplyInitialHomeTab by rememberSaveable { mutableStateOf(false) }
    var activeTab by rememberSaveable { mutableStateOf(homeTab) }
    LaunchedEffect(homeTab) {
        if (!didApplyInitialHomeTab) {
            activeTab = homeTab
            didApplyInitialHomeTab = true
        }
    }

    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var subScreenStack by remember { mutableStateOf<List<AppSubScreen>>(emptyList()) }
    val subScreen = subScreenStack.lastOrNull() ?: AppSubScreen.NONE
    val pushSubScreen: (AppSubScreen) -> Unit = { next ->
        if (next == AppSubScreen.NONE) {
            subScreenStack = emptyList()
        } else if (subScreenStack.lastOrNull() != next) {
            subScreenStack = subScreenStack + next
        }
    }
    val popSubScreen: () -> Unit = {
        if (subScreenStack.isNotEmpty()) {
            subScreenStack = subScreenStack.dropLast(1)
        }
    }

    var entityStack by remember { mutableStateOf<List<EntityPageTarget>>(emptyList()) }
    val entityTarget = entityStack.lastOrNull()
    val pushEntity: (EntityPageTarget) -> Unit = { target ->
        if (entityStack.lastOrNull() != target) {
            entityStack = entityStack + target
        }
    }
    val popEntity: () -> Unit = {
        if (entityStack.isNotEmpty()) {
            entityStack = entityStack.dropLast(1)
        }
    }

    var playlistStack by remember { mutableStateOf<List<PlaylistDetailTarget>>(emptyList()) }
    val activePlaylistTarget = playlistStack.lastOrNull()
    val pushPlaylist: (PlaylistDetailTarget) -> Unit = { target ->
        if (playlistStack.lastOrNull() != target) {
            playlistStack = playlistStack + target
        }
    }
    val popPlaylist: () -> Unit = {
        if (playlistStack.isNotEmpty()) {
            playlistStack = playlistStack.dropLast(1)
        }
    }

    var collapseRequestCounter by remember { mutableIntStateOf(0) }
    var lyricsOpenRequestCounter by remember { mutableIntStateOf(0) }
    var editButtonsRequestCounter by remember { mutableIntStateOf(0) }
    val activeEqPresetName by viewModel.activeEqPresetName.collectAsStateWithLifecycle()
    val availableUpdateRelease by viewModel.availableUpdateRelease.collectAsStateWithLifecycle()
    val updateDownloadState by viewModel.updateDownloadState.collectAsStateWithLifecycle()
    val checkingUpdates by viewModel.checkingUpdates.collectAsStateWithLifecycle()
    val updateStatusMessage by viewModel.updateStatusMessage.collectAsStateWithLifecycle()
    var showTourReplay by remember { mutableStateOf(false) }
    val selectionHostState = remember { SonoraSelectionHostState() }
    val navRetapController = remember { com.example.core.ui.SonoraNavRetapController() }
    val selectionOverlaySlot = remember { mutableStateOf<(@Composable () -> Unit)?>(null) }

    var activeMultiValuePick by remember { mutableStateOf<MultiValuePickRequest?>(null) }
    val openArtistSmart: (String) -> Unit = { raw ->
        openMultiValueOrDirect(
            rawValue = raw,
            fieldTitle = "artist",
            config = settings.multiValueConfig,
            icon = Icons.Rounded.Person,
            onShowPicker = { activeMultiValuePick = it },
            onDirect = { picked ->
                collapseRequestCounter++
                playlistStack = emptyList()
                pushEntity(EntityPageTarget(EntityKind.ARTIST, picked))
            }
        )
    }
    val openGenreSmart: (String) -> Unit = { raw ->
        openMultiValueOrDirect(
            rawValue = raw,
            fieldTitle = "genre",
            config = settings.multiValueConfig,
            icon = Icons.Rounded.Category,
            onShowPicker = { activeMultiValuePick = it },
            onDirect = { picked ->
                collapseRequestCounter++
                playlistStack = emptyList()
                pushEntity(EntityPageTarget(EntityKind.GENRE, picked))
            }
        )
    }
    val openComposerSmart: (String) -> Unit = { raw ->
        openMultiValueOrDirect(
            rawValue = raw,
            fieldTitle = "composer",
            config = settings.multiValueConfig,
            icon = Icons.Rounded.MusicNote,
            onShowPicker = { activeMultiValuePick = it },
            onDirect = { picked ->
                collapseRequestCounter++
                playlistStack = emptyList()
                pushEntity(EntityPageTarget(EntityKind.COMPOSER, picked))
            }
        )
    }

    var showEditTabsSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var tagEditorSeedTracks by remember { mutableStateOf<List<TrackEntity>>(emptyList()) }

    val hazeState = rememberHazeState()
    val layerBackdrop = rememberLayerBackdrop()
    val sky = rememberSky()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var settingsInitialCategory by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        viewModel.ensureDefaultBackupFoldersIfNeeded()
    }
    val canvasBoards by viewModel.canvasBoards.collectAsStateWithLifecycle()
    val activeCanvasBoardId by viewModel.activeCanvasBoardId.collectAsStateWithLifecycle()
    val activeCanvasItems by viewModel.activeCanvasItems.collectAsStateWithLifecycle()
    val canvasActions = remember(viewModel, scope) {
        SonoraCanvasActions(
            addItems = { requests ->
                viewModel.addItemsToCanvas(requests) { count ->
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val msg = if (count == 1) "Added \"${requests.first().title}\" to Canvas" else "Added $count items to Canvas"
                        val res = snackbarHostState.showSnackbar(
                            message = msg,
                            actionLabel = "View",
                            duration = SnackbarDuration.Short
                        )
                        if (res == SnackbarResult.ActionPerformed) {
                            playlistStack = emptyList()
                            entityStack = emptyList()
                            isSearchOpen = false
                            activeTab = NavTab.CANVAS
                        }
                    }
                }
            },
            openCanvas = {
                playlistStack = emptyList()
                entityStack = emptyList()
                isSearchOpen = false
                activeTab = NavTab.CANVAS
            }
        )
    }
    var pendingPlaylistTracks by remember { mutableStateOf<List<TrackEntity>>(emptyList()) }
    var activeSongAction by remember { mutableStateOf<SongActionRequest?>(null) }
    val songActionsController = remember(allTracks, viewModel) {
        SongActionsController(
            open = { req ->
                val resolvedTrack = allTracks.firstOrNull { it.id == req.track.id } ?: req.track
                val curPos = if (viewModel.currentTrackId.value == resolvedTrack.id) viewModel.positionMs.value else 0L
                activeSongAction = req.copy(track = resolvedTrack, currentPositionMs = curPos)
            }
        )
    }

    val handleRemoveQueueItem: (Int) -> Unit = { idx ->
        viewModel.removeQueueItem(idx)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = "Removed from queue",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) viewModel.undoLastQueueChange()
        }
    }

    val handlePlayNext: (TrackEntity) -> Unit = { track ->
        viewModel.playNext(track)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Playing next: ${track.title}", duration = SnackbarDuration.Short)
        }
    }

    val handleAddToQueue: (TrackEntity) -> Unit = { track ->
        viewModel.addToQueue(track)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Added to queue: ${track.title}", duration = SnackbarDuration.Short)
        }
    }

    val handlePlayNextBatch: (List<TrackEntity>) -> Unit = { list ->
        if (list.isNotEmpty()) {
            viewModel.playNextBatch(list)
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Playing next: ${list.size} songs", duration = SnackbarDuration.Short)
            }
        }
    }

    val handleAddToQueueBatch: (List<TrackEntity>) -> Unit = { list ->
        if (list.isNotEmpty()) {
            viewModel.addToQueueBatch(list)
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Added ${list.size} songs to queue", duration = SnackbarDuration.Short)
            }
        }
    }

    LaunchedEffect(playbackError) {
        playbackError?.let { err ->
            snackbarHostState.showSnackbar(err, duration = SnackbarDuration.Short)
            viewModel.clearPlaybackError()
        }
    }

    LaunchedEffect(refreshMessage) {
        refreshMessage?.let { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearRefreshMessage()
        }
    }

    // Task 1: Incremental startup scan, after first frame, never blocking.
    var didRunStartupRefresh by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(settings.onboardingCompleted, settings.refreshOnStartup) {
        if (!didRunStartupRefresh && settings.onboardingCompleted && settings.refreshOnStartup) {
            didRunStartupRefresh = true
            withFrameNanos { }
            viewModel.refreshLibrary(
                userInitiated = false,
                quietIfUnchanged = true,
                trigger = "startup"
            )
        }
    }

    // Task 1: Watch MediaStore for file changes, debounced 3s, unregistered when off.
    val appContext = LocalContext.current.applicationContext
    DisposableEffect(settings.refreshOnFileChange, settings.onboardingCompleted) {
        if (!settings.onboardingCompleted || !settings.refreshOnFileChange) {
            return@DisposableEffect onDispose {}
        }
        var debounceJob: Job? = null
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                if (LibraryScanCoordinator.shouldIgnoreObserverChange()) return
                debounceJob?.cancel()
                debounceJob = scope.launch {
                    delay(3_000L)
                    if (!LibraryScanCoordinator.shouldIgnoreObserverChange()) {
                        viewModel.refreshLibrary(
                            userInitiated = false,
                            quietIfUnchanged = true,
                            trigger = "mediastore_observer"
                        )
                    }
                }
            }
        }
        runCatching {
            appContext.contentResolver.registerContentObserver(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                true,
                observer
            )
        }
        onDispose {
            debounceJob?.cancel()
            runCatching { appContext.contentResolver.unregisterContentObserver(observer) }
        }
    }

    // Check GitHub Releases at most once per day on launch when auto-check is enabled.
    LaunchedEffect(settings.onboardingCompleted) {
        if (settings.onboardingCompleted) {
            viewModel.checkForUpdates(manual = false)
        }
    }

    // Task 1: Re-check user-chosen folders not covered by MediaStore on app resume.
    val lifecycleOwner = LocalLifecycleOwner.current
    var didSeeInitialResume by remember { mutableStateOf(false) }
    DisposableEffect(
        lifecycleOwner,
        settings.onboardingCompleted,
        settings.refreshOnFileChange,
        settings.scanSettings.musicSourceMode
    ) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResumeCheckInstallPermission()
                if (!didSeeInitialResume) {
                    didSeeInitialResume = true
                } else if (
                    settings.onboardingCompleted &&
                    settings.refreshOnFileChange &&
                    settings.scanSettings.musicSourceMode == MusicSourceMode.SELECTED_FOLDERS
                ) {
                    viewModel.refreshLibrary(
                        userInitiated = false,
                        quietIfUnchanged = true,
                        trigger = "app_resume_selected_folders"
                    )
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(shortcutCounter, pendingShortcut) {
        if (shortcutCounter > 0 && pendingShortcut != null) {
            when (pendingShortcut) {
                "search" -> {
                    subScreenStack = emptyList()
                    playlistStack = emptyList()
                    entityStack = emptyList()
                    isSearchOpen = true
                }
                "resume" -> {
                    val snap = viewModel.playbackState.value
                    if (snap.currentItem != null && !snap.isPlaying) {
                        viewModel.togglePlayPause()
                    } else if (recentlyAdded.isNotEmpty()) {
                        viewModel.playFromList(recentlyAdded, 0)
                    }
                }
            }
        }
    }

    LaunchedEffect(visibleTabs) {
        if (!isSearchOpen && activeTab !in visibleTabs) {
            activeTab = homeTab
        }
    }

    // Part 2: Back exits multi-select before popping navigation. Disabled while player overlay covers.
    BackHandler(enabled = !playerCovering && subScreen == AppSubScreen.NONE && selectionHostState.visible) {
        android.util.Log.d("SonoraBack", "MainActivity cleared multi-select")
        selectionHostState.data?.onClear?.invoke()
    }
    // Proper hierarchical back stack: subScreen -> playlist -> entity -> search -> non-home tab -> exit app on Home.
    BackHandler(enabled = !playerCovering && subScreen != AppSubScreen.NONE) {
        android.util.Log.d("SonoraBack", "MainActivity popped subScreen=$subScreen")
        if (subScreen == AppSubScreen.TAG_EDITOR) tagEditorSeedTracks = emptyList()
        popSubScreen()
    }
    BackHandler(
        enabled = !playerCovering && subScreen == AppSubScreen.NONE && !selectionHostState.visible && (
            playlistStack.isNotEmpty() || entityStack.isNotEmpty() || isSearchOpen || activeTab != homeTab
            )
    ) {
        android.util.Log.d("SonoraBack", "MainActivity popped root nav (playlist=${playlistStack.size}, entity=${entityStack.size}, search=$isSearchOpen, tab=$activeTab)")
        when {
            playlistStack.isNotEmpty() -> popPlaylist()
            entityStack.isNotEmpty() -> popEntity()
            isSearchOpen -> isSearchOpen = false
            else -> activeTab = homeTab
        }
    }

    AnimatedContent(
        targetState = subScreen,
        transitionSpec = {
            val bouncy = spring<Float>(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
            if (targetState != AppSubScreen.NONE) {
                (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(initialScale = 0.96f, animationSpec = bouncy)) togetherWith
                    (fadeOut(spring(stiffness = Spring.StiffnessMedium)) + scaleOut(targetScale = 1.02f))
            } else {
                (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(initialScale = 1.02f, animationSpec = bouncy)) togetherWith
                    (fadeOut(spring(stiffness = Spring.StiffnessMedium)) + scaleOut(targetScale = 0.96f))
            }
        },
        label = "sub_screen_transition"
    ) { activeSub ->
    when (activeSub) {
        AppSubScreen.SETTINGS -> SettingsScreen(
            settings = settings,
            onSetThemeMode = viewModel::setThemeMode,
            onSetParticlesEnabled = viewModel::setParticlesEnabled,
            onSetHideRecordings = viewModel::setHideRecordings,
            onSetHideShortClips = viewModel::setHideShortClips,
            onSetGaplessEnabled = viewModel::setGaplessEnabled,
            onSetResumeOnRestart = viewModel::setResumeOnRestart,
            onSetHeadphoneBehavior = viewModel::setHeadphoneBehavior,
            onRescanLibrary = { viewModel.refreshLibrary(userInitiated = true) },
            onOpenFolders = { pushSubScreen(AppSubScreen.SCANNER) },
            onOpenAudioEngine = { pushSubScreen(AppSubScreen.AUDIO_ENGINE) },
            onOpenEditTabs = { showEditTabsSheet = true },
            onOpenAbout = { pushSubScreen(AppSubScreen.ABOUT) },
            onBack = {
                settingsInitialCategory = null
                popSubScreen()
            },
            onUpdateThemeConfig = viewModel::updateThemeConfig,
            onUpdateMultiValueConfig = viewModel::updateMultiValueConfig,
            onUpdateSongMetadataDisplay = viewModel::updateSongMetadataDisplay,
            backupStatusMessage = backupStatusMessage,
            onSelectBackupFolder = viewModel::setBackupFolderTreeUri,
            onSetAutoBackupEnabled = viewModel::setAutoBackupEnabled,
            onRunBackupNow = viewModel::runManualBackupNow,
            onRestoreBackupUri = viewModel::restoreBackupFromUri,
            onUpdateAudioPreferences = viewModel::updateAudioPreferences,
            onSetPreferLrcOverEmbedded = viewModel::setPreferLrcOverEmbedded,
            onSetPreferSyncedLyrics = viewModel::setPreferSyncedLyrics,
            onReplayTour = {
                showTourReplay = true
                popSubScreen()
            },
            onUpdateNowPlayingInfoConfig = viewModel::updateNowPlayingInfoConfig,
            onUpdateListFabConfig = viewModel::updateListFabConfig,
            onOpenStatsBackup = { pushSubScreen(AppSubScreen.STATS_BACKUP) },
            onOpenDuplicates = { pushSubScreen(AppSubScreen.TAG_EDITOR) },
            onSetRefreshOnStartup = viewModel::setRefreshOnStartup,
            onSetRefreshOnFileChange = viewModel::setRefreshOnFileChange,
            onSetFontScalePercent = viewModel::setFontScalePercent,
            onSetGlowEnabled = viewModel::setGlowEnabled,
            onSetGlowIntensity = viewModel::setGlowIntensity,
            onSetGlowSize = viewModel::setGlowSize,
            onSetGlowBreathing = viewModel::setGlowBreathing,
            onSetGlowWarmNightLight = viewModel::setGlowWarmNightLight,
            onUnhideAllTracks = viewModel::unhideAllTracks,
            onReindexLibrary = viewModel::reindexLibrary,
            onSetScanFilterConfig = viewModel::setScanFilterConfig,
            onUpdateSwipeActions = viewModel::updateSwipeActions,
            initialCategoryId = settingsInitialCategory,
            onConsumeInitialCategory = { settingsInitialCategory = null },
            onOpenNowPlayingButtons = {
                popSubScreen()
                editButtonsRequestCounter++
            },
            onSelectBackupFolderPath = viewModel::setBackupFolderPath,
            onSetAutoBackupSchedule = viewModel::setAutoBackupSchedule,
            onSetAutoBackupKeepCount = viewModel::setAutoBackupKeepCount,
            onSetAutoBackupCategories = viewModel::setAutoBackupCategories,
            onCreateZipBackupNow = viewModel::runManualBackupNow,
            onPreviewBackupUri = viewModel::previewBackupUri,
            onPreviewLatestBackup = viewModel::previewLatestBackupInFolder,
            onConfirmRestoreBackupFile = viewModel::confirmRestoreBackupFile
        )

        AppSubScreen.SCANNER -> ScannerScreen(
            scanSettings = settings.scanSettings,
            discoveredFolders = discoveredFolders,
            isDiscoveringFolders = isDiscoveringFolders,
            scanStatus = scanStatus,
            onRefreshFolders = viewModel::refreshDiscoveredFolders,
            onBack = { popSubScreen() },
            onRunScan = { viewModel.saveAndStartScan() },
            onToggleFolder = { path -> viewModel.toggleSelectedFolder(path, autoRescan = true) },
            onSetSelectedFolders = { paths -> viewModel.setSelectedFolders(paths, autoRescan = true) },
            onSetHideRecordings = viewModel::setHideRecordings,
            onSetHideShortClips = viewModel::setHideShortClips,
            onRespectNoMediaChange = viewModel::setRespectNoMedia,
            onMinDurationChange = viewModel::setMinDurationSeconds,
            onReset = viewModel::resetScanSettings,
            onSetMusicSourceMode = viewModel::setMusicSourceMode
        )

        AppSubScreen.AUDIO_ENGINE -> {
            val usbBitPerfectStatus by viewModel.usbBitPerfectStatus.collectAsStateWithLifecycle()
            AudioEngineScreen(
                audioPreferences = settings.audioPreferences,
                dspConfig = dspConfig,
                presets = eqPresets,
                capabilities = audioCaps,
                onUpdateDsp = { transform ->
                    viewModel.hub.updateDspConfig { prev ->
                        val next = transform(prev)
                        if (next.eqGainsDb != prev.eqGainsDb || next.eqEnabled != prev.eqEnabled || next.eqBandCount != prev.eqBandCount) {
                            viewModel.markManualEqChange()
                        }
                        next
                    }
                },
                onSavePreset = viewModel.hub::saveEqPreset,
                onApplyPreset = { preset ->
                    viewModel.markManualEqChange()
                    viewModel.hub.applyEqPreset(preset)
                },
                onDeletePreset = viewModel.hub::deleteEqPreset,
                onImportAutoEq = viewModel.hub::importAutoEqText,
                onSetGapless = viewModel::setGaplessEnabled,
                onSetCrossfadeMs = viewModel::setCrossfadeMs,
                onSetCrossfadeCurve = { curve -> viewModel.updateAudioPreferences { it.copy(crossfadeCurve = curve) } },
                onSetReplayGainMode = viewModel::setReplayGainMode,
                onSetResamplerQuality = { q -> viewModel.updateAudioPreferences { it.copy(resamplerQuality = q) } },
                onSetUsbBitPerfect = viewModel::setUsbBitPerfect,
                onSetPlaybackParams = viewModel::setPlaybackParams,
                onResetAudio = viewModel::resetAudioPreferences,
                onBack = { popSubScreen() },
                usbBitPerfectStatus = usbBitPerfectStatus,
                onUpdateAudioPreferences = viewModel::updateAudioPreferences,
                smartEqPresetEnabled = settings.smartEqPresetEnabled,
                smartEqFallbackPresetId = settings.smartEqFallbackPresetId,
                activeEqPresetName = activeEqPresetName,
                onSetSmartEqPresetEnabled = viewModel::setSmartEqPresetEnabled,
                onSetSmartEqFallbackPresetId = viewModel::setSmartEqFallbackPresetId,
                onApplyBuiltInPreset = viewModel::applyBuiltInEqPreset
            )
        }

        AppSubScreen.TAG_EDITOR -> TagEditorAndHealthScreen(
            allTracks = allTracks,
            initialSelection = tagEditorSeedTracks,
            history = tagEditHistory,
            onApplyEdits = viewModel.hub::applySafeTagEdits,
            onUndoBatch = viewModel.hub::undoTagEditBatch,
            onBack = {
                tagEditorSeedTracks = emptyList()
                popSubScreen()
            }
        )

        AppSubScreen.SMART_BUILDER -> SmartPlaylistBuilderScreen(
            allTracks = allTracks,
            evaluateSpec = viewModel.hub::evaluateSmartPlaylist,
            onSaveSmartPlaylist = { name, spec ->
                viewModel.hub.createPlaylistWithMeta(
                    name = name,
                    description = "Smart playlist",
                    isSmart = true,
                    smartRuleJson = spec.toJson()
                )
                popSubScreen()
                activeTab = NavTab.PLAYLISTS
            },
            onPlayPreview = { preview -> if (preview.isNotEmpty()) viewModel.playFromList(preview, 0) },
            onBack = { popSubScreen() }
        )

        AppSubScreen.STATS_BACKUP -> com.example.feature.companion.StatsAndBackupScreen(
            stats = statsReport,
            playEvents = playEvents,
            privateSession = settings.companion.privateSession,
            themeConfig = settings.themeConfig,
            onTogglePrivateSession = { enabled ->
                viewModel.updateCompanion { it.copy(privateSession = enabled) }
            },
            onClearStats = viewModel.hub::clearPlayStats,
            onBuildBackupJson = { cfg -> viewModel.hub.buildBackupJson(cfg) },
            onPreviewBackup = viewModel.hub::previewBackup,
            onRestoreBackup = viewModel.hub::restoreBackup,
            onBack = { popSubScreen() },
            onOpenBackupCenter = {
                settingsInitialCategory = "backup_data"
                pushSubScreen(AppSubScreen.SETTINGS)
            }
        )

        AppSubScreen.ABOUT -> AboutScreen(
            onBack = { popSubScreen() },
            autoCheckUpdates = settings.autoCheckUpdatesEnabled,
            onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdatesEnabled,
            checkingUpdates = checkingUpdates,
            updateStatusMessage = updateStatusMessage,
            onCheckForUpdates = { viewModel.checkForUpdates(manual = true) }
        )

        AppSubScreen.NONE -> {
            CompositionLocalProvider(
                LocalSonoraHazeState provides hazeState,
                LocalSonoraBackdrop provides layerBackdrop,
                LocalSonoraSky provides sky,
                LocalSonoraSelectionHostState provides selectionHostState,
                LocalSonoraSelectionOverlaySlot provides selectionOverlaySlot,
                com.example.core.ui.LocalArtworkCacheMap provides artCacheMap,
                com.example.core.library.sorting.LocalSongMetadataDisplayConfig provides settings.songMetadataDisplay,
                com.example.core.library.sorting.LocalPersonalStatesByFp provides personalStatesByFp,
                com.example.core.library.sorting.LocalNowPlayingInfoConfig provides settings.nowPlayingInfoConfig,
                com.example.core.library.sorting.LocalListFabConfig provides settings.listFabConfig,
                com.example.core.designsystem.LocalSonoraPlayerCovering provides playerCovering,
                com.example.core.designsystem.LocalSonoraToggleGlow provides {
                    viewModel.setGlowEnabled(!settings.glowEnabled)
                },
                LocalSonoraLibraryRefresh provides SonoraLibraryRefreshController(
                    isRefreshing = scanStatus.isScanning,
                    onRefresh = { viewModel.refreshLibrary(userInitiated = true) }
                ),
                LocalSonoraSongActions provides songActionsController,
                LocalSonoraCanvasActions provides canvasActions,
                LocalSonoraSwipeDispatcher provides remember(
                    settings.swipeActions,
                    favoriteFps,
                    allTracks,
                    playlists
                ) {
                    SonoraSwipeDispatcher(
                        config = settings.swipeActions,
                        onExecute = { action, track, indexInList, contextList ->
                            when (action) {
                                SwipeAction.NONE -> Unit
                                SwipeAction.PLAY_NEXT -> handlePlayNext(track)
                                SwipeAction.ADD_TO_QUEUE -> handleAddToQueue(track)
                                SwipeAction.PLAY_NOW -> {
                                    val list = contextList?.takeIf { it.isNotEmpty() } ?: listOf(track)
                                    val idx = list.indexOfFirst { it.id == track.id }.takeIf { it >= 0 } ?: indexInList.coerceIn(0, list.lastIndex)
                                    viewModel.playFromList(list, idx)
                                }
                                SwipeAction.TOGGLE_FAVORITE -> {
                                    val wasFav = track.fingerprint in favoriteFps
                                    val newFav = !wasFav
                                    viewModel.hub.setFavorite(track.fingerprint, newFav)
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val res = snackbarHostState.showSnackbar(
                                            message = if (newFav) "Added to favorites" else "Removed from favorites",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                            viewModel.hub.setFavorite(track.fingerprint, wasFav)
                                        }
                                    }
                                }
                                SwipeAction.ADD_TO_PLAYLIST -> pendingPlaylistTracks = listOf(track)
                                SwipeAction.ADD_TO_CANVAS -> canvasActions.addItem(
                                    CanvasAddRequest(
                                        type = com.example.core.library.data.db.CanvasItemType.SONG,
                                        stableRef = track.fingerprint,
                                        title = track.title.ifBlank { track.displayName },
                                        subtitle = track.artist.ifBlank { "Unknown artist" },
                                        artUri = track.contentUri,
                                        artFilePath = track.filePath,
                                        artAlbumId = track.albumId
                                    )
                                )
                                SwipeAction.EDIT_TAGS -> {
                                    tagEditorSeedTracks = listOf(track)
                                    pushSubScreen(AppSubScreen.TAG_EDITOR)
                                }
                                SwipeAction.NOTES_AND_MOOD,
                                SwipeAction.RATE,
                                SwipeAction.SHOW_DETAILS,
                                SwipeAction.DELETE_FILE,
                                SwipeAction.OPEN_OPTIONS -> {
                                    activeSongAction = SongActionRequest(
                                        track = track,
                                        contextList = contextList ?: listOf(track),
                                        indexInContext = indexInList
                                    )
                                }
                                SwipeAction.GO_TO_ALBUM -> {
                                    val albumName = track.album.ifBlank { return@SonoraSwipeDispatcher }
                                    playlistStack = emptyList()
                                    pushEntity(EntityPageTarget(EntityKind.ALBUM, albumName))
                                }
                                SwipeAction.GO_TO_ARTIST -> {
                                    val artistName = track.displayArtist.ifBlank { return@SonoraSwipeDispatcher }
                                    openArtistSmart(artistName)
                                }
                                SwipeAction.SHARE -> shareTracks(appContext, listOf(track))
                                SwipeAction.HIDE_FROM_LIBRARY -> {
                                    viewModel.hideTrack(track.fingerprint)
                                    scope.launch {
                                        snackbarHostState.currentSnackbarData?.dismiss()
                                        val res = snackbarHostState.showSnackbar(
                                            message = "Hidden \"${track.title}\"",
                                            actionLabel = "Undo",
                                            duration = SnackbarDuration.Short
                                        )
                                        if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                                            viewModel.unhideTrack(track.fingerprint)
                                        }
                                    }
                                }
                            }
                        }
                    )
                },
                com.example.core.ui.LocalSonoraNavRetapController provides navRetapController
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp
                    val bottomBarInset = if (useRail) 12.dp else 92.dp
                    val listBottomPad = if (hasCurrentTrack) {
                        if (useRail) 104.dp else 184.dp
                    } else {
                        if (useRail) 24.dp else 108.dp
                    }

                    val visibleTabOrder = remember(settings.tabOrder, settings.visibleTabs) {
                        settings.visibleOrderedTabs()
                    }
                    val mainContent: @Composable (Modifier) -> Unit = { mod ->
                        val backdropMod = mod
                            .layerBackdrop(layerBackdrop)
                            .sky(sky)
                            .hazeSource(hazeState)
                        val routeKey: Any = when {
                            activePlaylistTarget != null -> activePlaylistTarget
                            entityTarget != null -> entityTarget
                            isSearchOpen -> "search"
                            else -> activeTab
                        }
                        LaunchedEffect(routeKey) {
                            if (selectionHostState.visible) {
                                selectionHostState.forceClear()
                            }
                        }
                        var tabEntranceEpoch by remember { mutableIntStateOf(0) }
                        var tabEntranceStartMs by remember { mutableStateOf(0L) }
                        LaunchedEffect(activeTab) {
                            tabEntranceEpoch++
                            tabEntranceStartMs = android.os.SystemClock.elapsedRealtime()
                        }
                        val tabEntranceState = remember(tabEntranceEpoch, tabEntranceStartMs, settings.themeConfig.reduceMotion) {
                            com.example.core.ui.TabEntranceState(
                                epoch = tabEntranceEpoch,
                                switchStartElapsedMs = tabEntranceStartMs,
                                reduceMotion = settings.themeConfig.reduceMotion
                            )
                        }
                        CompositionLocalProvider(
                            com.example.core.ui.LocalSonoraTabEntranceState provides tabEntranceState
                        ) {
                        AnimatedContent(
                            targetState = routeKey,
                            modifier = backdropMod,
                            transitionSpec = {
                                val reduce = settings.themeConfig.reduceMotion
                                val isTabSwitch = initialState is NavTab && targetState is NavTab
                                if (reduce) {
                                    fadeIn(animationSpec = androidx.compose.animation.core.tween(160)) togetherWith
                                        fadeOut(animationSpec = androidx.compose.animation.core.tween(120))
                                } else if (isTabSwitch) {
                                    val fromIdx = visibleTabOrder.indexOf(initialState as NavTab).coerceAtLeast(0)
                                    val toIdx = visibleTabOrder.indexOf(targetState as NavTab).coerceAtLeast(0)
                                    val dir = if (toIdx >= fromIdx) 1 else -1
                                    val overshootSpring = spring<androidx.compose.ui.unit.IntOffset>(
                                        dampingRatio = 0.6f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                    val scaleSpring = spring<Float>(
                                        dampingRatio = 0.6f,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                    val fadeInSpec = androidx.compose.animation.core.tween<Float>(200)
                                    val fadeOutSpec = androidx.compose.animation.core.tween<Float>(140)
                                    (androidx.compose.animation.slideInHorizontally(
                                        animationSpec = overshootSpring,
                                        initialOffsetX = { w -> dir * (w / 7) }
                                    ) + scaleIn(initialScale = 0.95f, animationSpec = scaleSpring) +
                                        fadeIn(animationSpec = fadeInSpec)) togetherWith (
                                        androidx.compose.animation.slideOutHorizontally(
                                            animationSpec = overshootSpring,
                                            targetOffsetX = { w -> -dir * (w / 10) }
                                        ) + fadeOut(animationSpec = fadeOutSpec)
                                    )
                                } else {
                                    val bouncyFloat = spring<Float>(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                    (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                        scaleIn(initialScale = 0.965f, animationSpec = bouncyFloat) +
                                        slideInVertically(
                                            initialOffsetY = { it / 28 },
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )) togetherWith (
                                        fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                                            scaleOut(targetScale = 0.985f)
                                        )
                                }
                            },
                            label = "root_route_transition"
                        ) { key ->
                            when (key) {
                                is PlaylistDetailTarget -> {
                                    PlaylistDetailScreen(
                                        target = key,
                                        allTracks = allTracks,
                                        playlists = playlists,
                                        resolvedSmartTracks = resolvedSmartTracks,
                                        playlistCoverTracks = playlistCoverTracks,
                                        favoriteFps = favoriteFps,
                                        settings = settings,
                                        viewModel = viewModel,
                                        currentTrackId = currentTrackId,
                                        bottomPadding = listBottomPad,
                                        onPlayFromList = viewModel::playFromList,
                                        onPlayNext = handlePlayNext,
                                        onAddToQueue = handleAddToQueue,
                                        onSetSort = viewModel::setSortForList,
                                        onDeletePlaylist = viewModel::deletePlaylist,
                                        onOpenTagEditor = { seed ->
                                            tagEditorSeedTracks = seed
                                            pushSubScreen(AppSubScreen.TAG_EDITOR)
                                        },
                                        onBack = { popPlaylist() },
                                        modifier = mod
                                    )
                                }
                                is EntityPageTarget -> {
                                    val entityKey = when (key.kind) {
                                        EntityKind.ALBUM -> SortListKeys.album(key.name)
                                        EntityKind.ARTIST -> SortListKeys.artist(key.name)
                                        EntityKind.GENRE -> SortListKeys.genre(key.name)
                                        EntityKind.FOLDER -> SortListKeys.folder(key.name)
                                        else -> "${key.kind.name.lowercase()}:${key.name.trim()}"
                                    }
                                    val entityCustomOrder by remember(entityKey) {
                                        viewModel.observeCustomOrder(entityKey)
                                    }.collectAsStateWithLifecycle(initialValue = emptyList())
                                    EntityDetailScreen(
                                        target = key,
                                        allTracks = allTracks,
                                        multiValueConfig = settings.multiValueConfig,
                                        onPlayTracks = viewModel::playFromList,
                                        onOpenAlbum = { album -> pushEntity(EntityPageTarget(EntityKind.ALBUM, album)) },
                                        onOpenArtist = openArtistSmart,
                                        onBack = { popEntity() },
                                        modifier = mod,
                                        artistIndex = artistIndex,
                                        playlists = playlists,
                                        favoriteFps = favoriteFps,
                                        currentTrackId = currentTrackId,
                                        bottomPadding = listBottomPad,
                                        onOpenGenre = openGenreSmart,
                                        onPlayNext = handlePlayNext,
                                        onAddToQueue = handleAddToQueue,
                                        onPlayNextBatch = handlePlayNextBatch,
                                        onAddToQueueBatch = handleAddToQueueBatch,
                                        onToggleFavorite = { t ->
                                            viewModel.hub.setFavorite(t.fingerprint, t.fingerprint !in favoriteFps)
                                        },
                                        onToggleFavoriteBatch = { list, fav ->
                                            viewModel.hub.setFavoriteBatch(list.map { it.fingerprint }, fav)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(
                                                    if (fav) "Liked ${list.size} songs" else "Removed ${list.size} from Liked",
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        },
                                        onAddTracksToPlaylist = { pid, list ->
                                            viewModel.hub.addTracksToPlaylist(pid, list) { added, skipped ->
                                                scope.launch {
                                                    snackbarHostState.currentSnackbarData?.dismiss()
                                                    val msg = if (skipped > 0) "Added $added ($skipped already in playlist)"
                                                    else "Added $added to playlist"
                                                    snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                                                }
                                            }
                                        },
                                        onCreatePlaylistAndAdd = { name, list ->
                                            viewModel.hub.createPlaylistAndAddTracks(name, list) { added ->
                                                scope.launch {
                                                    snackbarHostState.currentSnackbarData?.dismiss()
                                                    snackbarHostState.showSnackbar(
                                                        "Created \"$name\" with $added songs",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                }
                                            }
                                        },
                                        onOpenTagEditor = { seed ->
                                            tagEditorSeedTracks = seed
                                            pushSubScreen(AppSubScreen.TAG_EDITOR)
                                        },
                                        sortOption = settings.sortOptionFor(entityKey),
                                        onSetSort = viewModel::setSortForList,
                                        listMemory = allListMemories[entityKey],
                                        onPlayTracksWithContext = { list, idx, ctx, startMs ->
                                            viewModel.playFromList(list, idx, contextKey = ctx, startPositionMs = startMs)
                                        },
                                        onRateTracksBatch = { list, halfStars ->
                                            viewModel.setRatingHalfStarsBatch(list.map { it.fingerprint }, halfStars)
                                        },
                                        customOrderKeys = entityCustomOrder,
                                        onSaveCustomOrder = viewModel::saveCustomOrder,
                                        isReorderUnlocked = settings.playlistReorderUnlocked,
                                        onToggleReorderLock = {
                                            viewModel.setPlaylistReorderUnlocked(!settings.playlistReorderUnlocked)
                                        }
                                    )
                                }
                                "search" -> {
                                    val (searchScrollIdx, searchScrollOff) = remember { viewModel.getScrollPosition("search") }
                                    SearchScreen(
                                        searchState = searchState,
                                        recentSearches = recentSearches,
                                        sortOption = settings.sortOptionFor(SortListKeys.SEARCH),
                                        particlesEnabled = settings.particlesEnabled,
                                        currentTrackId = currentTrackId,
                                        bottomPadding = listBottomPad,
                                        onPlayFromList = viewModel::playFromList,
                                        onPlayNext = handlePlayNext,
                                        onAddToQueue = handleAddToQueue,
                                        onQueryChange = viewModel::onSearchQueryChanged,
                                        onSetSort = { opt -> viewModel.setSortForList(SortListKeys.SEARCH, opt) },
                                        onSaveSearch = { q -> viewModel.hub.recordSearch(q) },
                                        onDeleteSearch = viewModel.hub::deleteSearch,
                                        modifier = Modifier.fillMaxSize(),
                                        playlists = playlists,
                                        onAddTracksToPlaylist = { plId, list -> viewModel.hub.addTracksToPlaylist(plId, list) },
                                        onCreatePlaylistAndAdd = { name, list -> viewModel.hub.createPlaylistAndAddTracks(name, list) },
                                        initialScrollIndex = searchScrollIdx,
                                        initialScrollOffset = searchScrollOff,
                                        onSaveScroll = { idx, off -> viewModel.saveScrollPosition("search", idx, off) }
                                    )
                                }
                                NavTab.HOME -> {
                                    val (homeScrollIdx, homeScrollOff) = remember { viewModel.getScrollPosition("home") }
                                    HomeScreen(
                                        settings = settings,
                                        counts = counts,
                                        scanStatus = scanStatus,
                                        recentlyAdded = recentlyAdded,
                                        allTracks = allTracks,
                                        currentTrackId = currentTrackId,
                                        bottomPadding = listBottomPad,
                                        onPlayFromList = viewModel::playFromList,
                                        onPlayNext = handlePlayNext,
                                        onAddToQueue = handleAddToQueue,
                                        onTriggerScan = { viewModel.refreshLibrary(userInitiated = true) },
                                        onOpenSettings = {
                                            settingsInitialCategory = null
                                            android.util.Log.d("SonoraSettingsNav", "Opening Settings root from Home")
                                            pushSubScreen(AppSubScreen.SETTINGS)
                                        },
                                        onOpenFolders = { pushSubScreen(AppSubScreen.SCANNER) },
                                        onNavigateTab = { tab ->
                                            playlistStack = emptyList()
                                            entityStack = emptyList()
                                            isSearchOpen = false
                                            activeTab = tab
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        initialScrollIndex = homeScrollIdx,
                                        initialScrollOffset = homeScrollOff,
                                        onSaveScroll = { idx, off -> viewModel.saveScrollPosition("home", idx, off) },
                                        playlists = playlists,
                                        onAddTracksToPlaylist = { plId, list -> viewModel.hub.addTracksToPlaylist(plId, list) },
                                        onCreatePlaylistAndAdd = { name, list -> viewModel.hub.createPlaylistAndAddTracks(name, list) },
                                        moods = allMoods,
                                        trackMoods = trackMoods,
                                        tags = allTags,
                                        trackTags = trackTags,
                                        allNotes = allNotes,
                                        personalStates = personalStatesByFp,
                                        statsReport = statsReport,
                                        onReshuffleMixes = { viewModel.reshuffleHomeMixes() },
                                        onOpenStats = { pushSubScreen(AppSubScreen.STATS_BACKUP) },
                                        onOpenDuplicates = { pushSubScreen(AppSubScreen.TAG_EDITOR) }
                                    )
                                }
                                NavTab.CANVAS -> {
                                    LaunchedEffect(Unit) {
                                        viewModel.ensureDefaultCanvasBoard()
                                    }
                                    val resolvedBoardId = activeCanvasBoardId ?: canvasBoards.firstOrNull()?.id ?: 0L
                                    val resolveCollectionTracks: (com.example.core.library.data.db.CanvasItemEntity) -> List<TrackEntity> = { item ->
                                        val itemType = com.example.core.library.data.db.CanvasItemType.fromId(item.itemType)
                                        when (itemType) {
                                            com.example.core.library.data.db.CanvasItemType.SONG ->
                                                allTracks.filter { it.fingerprint == item.stableRef }
                                            com.example.core.library.data.db.CanvasItemType.ALBUM ->
                                                allTracks.filter { it.album.equals(item.stableRef, ignoreCase = true) }
                                            com.example.core.library.data.db.CanvasItemType.ARTIST ->
                                                artistIndex.lookup(item.stableRef, settings.multiValueConfig)?.tracks
                                                    ?: allTracks.filter { it.artist.contains(item.stableRef, ignoreCase = true) }
                                            com.example.core.library.data.db.CanvasItemType.GENRE ->
                                                artistIndex.lookupGenre(item.stableRef, settings.multiValueConfig)
                                                    ?: allTracks.filter { it.genre.contains(item.stableRef, ignoreCase = true) }
                                            com.example.core.library.data.db.CanvasItemType.FOLDER ->
                                                allTracks.filter { it.folderPath.equals(item.stableRef, ignoreCase = true) }
                                            com.example.core.library.data.db.CanvasItemType.MOOD -> {
                                                val moodId = item.stableRef.toLongOrNull()
                                                val fps = trackMoods.filter { it.moodId == moodId }.map { it.fingerprint }.toHashSet()
                                                allTracks.filter { it.fingerprint in fps }
                                            }
                                            com.example.core.library.data.db.CanvasItemType.TAG -> {
                                                val tagId = item.stableRef.toLongOrNull()
                                                val fps = trackTags.filter { it.tagId == tagId }.map { it.fingerprint }.toHashSet()
                                                allTracks.filter { it.fingerprint in fps }
                                            }
                                            com.example.core.library.data.db.CanvasItemType.PLAYLIST,
                                            com.example.core.library.data.db.CanvasItemType.SMART_PLAYLIST -> emptyList()
                                            else -> emptyList()
                                        }
                                    }
                                    val playlistEntities = remember(playlists) {
                                        playlists.map {
                                            com.example.core.library.data.db.PlaylistEntity(
                                                id = it.id,
                                                name = it.name,
                                                description = it.description,
                                                isSmart = it.isSmart,
                                                smartRuleJson = it.smartRuleJson,
                                                isPinned = it.isPinned,
                                                createdAtMs = it.createdAtMs,
                                                updatedAtMs = it.updatedAtMs
                                            )
                                        }
                                    }
                                    FreestyleCanvasScreen(
                                        boards = canvasBoards,
                                        activeBoardId = resolvedBoardId,
                                        items = activeCanvasItems,
                                        tracks = allTracks,
                                        playlists = playlistEntities,
                                        moods = allMoods,
                                        tags = allTags,
                                        bottomPadding = listBottomPad,
                                        onSelectBoard = viewModel::selectCanvasBoard,
                                        onCreateBoard = viewModel::addCanvasBoard,
                                        onRenameBoard = { b, name -> viewModel.renameCanvasBoard(b.id, name) },
                                        onDeleteBoard = { b -> viewModel.deleteCanvasBoard(b.id) },
                                        onReorderBoards = { from, to ->
                                            val mutable = canvasBoards.map { it.id }.toMutableList()
                                            if (from in mutable.indices && to in mutable.indices) {
                                                val moved = mutable.removeAt(from)
                                                mutable.add(to, moved)
                                                viewModel.reorderCanvasBoards(mutable)
                                            }
                                        },
                                        onSaveViewport = viewModel::updateCanvasViewport,
                                        onSaveItems = viewModel::replaceCanvasBoardItems,
                                        onAddRequests = { bId, reqs, _, _, _ ->
                                            viewModel.addItemsToCanvas(reqs, targetBoardId = bId)
                                        },
                                        onOpenItem = { item ->
                                            val itemType = com.example.core.library.data.db.CanvasItemType.fromId(item.itemType)
                                            when (itemType) {
                                                com.example.core.library.data.db.CanvasItemType.SONG -> {
                                                    val match = allTracks.firstOrNull { it.fingerprint == item.stableRef }
                                                    if (match != null) viewModel.playFromList(listOf(match), 0)
                                                }
                                                com.example.core.library.data.db.CanvasItemType.ALBUM ->
                                                    pushEntity(EntityPageTarget(EntityKind.ALBUM, item.stableRef))
                                                com.example.core.library.data.db.CanvasItemType.ARTIST ->
                                                    openArtistSmart(item.stableRef)
                                                com.example.core.library.data.db.CanvasItemType.GENRE ->
                                                    openGenreSmart(item.stableRef)
                                                com.example.core.library.data.db.CanvasItemType.FOLDER ->
                                                    pushEntity(EntityPageTarget(EntityKind.FOLDER, item.stableRef))
                                                com.example.core.library.data.db.CanvasItemType.PLAYLIST,
                                                com.example.core.library.data.db.CanvasItemType.SMART_PLAYLIST -> {
                                                    val plId = item.stableRef.removePrefix("pl:").toLongOrNull()
                                                    val pl = playlists.firstOrNull { it.id == plId }
                                                    if (pl != null) pushPlaylist(PlaylistDetailTarget.User(pl.id))
                                                }
                                                com.example.core.library.data.db.CanvasItemType.MOOD,
                                                com.example.core.library.data.db.CanvasItemType.TAG -> {
                                                    val list = resolveCollectionTracks(item)
                                                    if (list.isNotEmpty()) viewModel.playFromList(list, 0)
                                                }
                                                else -> Unit
                                            }
                                        },
                                        onPlayCollection = { item ->
                                            val itemType = com.example.core.library.data.db.CanvasItemType.fromId(item.itemType)
                                            val plId = item.stableRef.removePrefix("pl:").toLongOrNull()
                                            if ((itemType == com.example.core.library.data.db.CanvasItemType.PLAYLIST ||
                                                itemType == com.example.core.library.data.db.CanvasItemType.SMART_PLAYLIST) && plId != null) {
                                                scope.launch {
                                                    val list = viewModel.getTracksForPlaylist(plId)
                                                    if (list.isNotEmpty()) viewModel.playFromList(list, 0)
                                                }
                                            } else {
                                                val list = resolveCollectionTracks(item)
                                                if (list.isNotEmpty()) viewModel.playFromList(list, 0)
                                            }
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                else -> {
                                    val tabToRender = key as? NavTab ?: activeTab
                                    LibraryScreen(
                                        activeTab = tabToRender,
                                        settings = settings,
                                        viewModel = viewModel,
                                        tracks = allTracks,
                                        likedTracks = likedTracks,
                                        albums = albums,
                                        artists = artists,
                                        genres = genres,
                                        folders = folders,
                                        playlists = playlists,
                                        currentTrackId = currentTrackId,
                                        bottomPadding = listBottomPad,
                                        onPlayFromList = viewModel::playFromList,
                                        onPlayNext = handlePlayNext,
                                        onAddToQueue = handleAddToQueue,
                                        onSetSort = viewModel::setSortForList,
                                        onCreatePlaylist = viewModel::createPlaylist,
                                        onDeletePlaylist = viewModel::deletePlaylist,
                                        onOpenSmartBuilder = { pushSubScreen(AppSubScreen.SMART_BUILDER) },
                                        onOpenTagEditor = { seed ->
                                            tagEditorSeedTracks = seed
                                            pushSubScreen(AppSubScreen.TAG_EDITOR)
                                        },
                                        onOpenFolders = { pushSubScreen(AppSubScreen.SCANNER) },
                                        modifier = Modifier.fillMaxSize(),
                                        artistIndex = artistIndex,
                                        onOpenArtistPage = openArtistSmart,
                                        onOpenAlbumPage = { name -> pushEntity(EntityPageTarget(EntityKind.ALBUM, name)) },
                                        onOpenGenrePage = openGenreSmart,
                                        onOpenPlaylistScreen = { target -> pushPlaylist(target) }
                                    )
                                }
                            }
                        }
                        }
                    }

                    // Behind-screen content layer: ambient background & corner glow stay COMPLETELY STILL.
                    // Only the foreground content pushes back gently (scale 1 -> 0.94, alpha 1 -> 0.35).
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = playerProgressProvider().coerceIn(0f, 1f)
                                if (p > 0.001f) {
                                    val sc = lerp(1f, 0.94f, p)
                                    scaleX = sc
                                    scaleY = sc
                                    alpha = lerp(1f, 0.35f, p)
                                } else {
                                    scaleX = 1f
                                    scaleY = 1f
                                    alpha = 1f
                                }
                            }
                            .then(
                                if (playerCovering) Modifier.clearAndSetSemantics {} else Modifier
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                        ) {
                            if (useRail) {
                                NavigationRail(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    modifier = Modifier.statusBarsPadding()
                                ) {
                                    visibleTabs.forEach { tab ->
                                        val isOnDetailOverlay = entityTarget != null || activePlaylistTarget != null
                                        val selected = !isSearchOpen && activeTab == tab && !isOnDetailOverlay
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                if (!isSearchOpen && activeTab == tab) {
                                                    val targetKey = if (tab == NavTab.HOME) "home" else "lib_${tab.id}"
                                                    val wasNested = isOnDetailOverlay
                                                    if (wasNested) {
                                                        playlistStack = emptyList()
                                                        entityStack = emptyList()
                                                    }
                                                    navRetapController.requestScrollToTop(targetKey, deferIfReturning = wasNested)
                                                } else {
                                                    playlistStack = emptyList()
                                                    entityStack = emptyList()
                                                    isSearchOpen = false
                                                    activeTab = tab
                                                }
                                            },
                                            icon = { Icon(tab.icon(selected), contentDescription = tab.label) },
                                            label = {
                                                Text(
                                                    tab.label,
                                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Black
                                                )
                                            }
                                        )
                                    }
                                    NavigationRailItem(
                                        selected = isSearchOpen && entityTarget == null && activePlaylistTarget == null,
                                        onClick = {
                                            val isOnDetailOverlay = entityTarget != null || activePlaylistTarget != null
                                            if (isSearchOpen && !isOnDetailOverlay) {
                                                navRetapController.requestScrollToTop("search")
                                            } else {
                                                val wasNested = isOnDetailOverlay
                                                playlistStack = emptyList()
                                                entityStack = emptyList()
                                                isSearchOpen = true
                                                if (wasNested) {
                                                    navRetapController.requestScrollToTop("search", deferIfReturning = true)
                                                }
                                            }
                                        },
                                        icon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                                        label = {
                                            Text(
                                                "Search",
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Black
                                            )
                                        }
                                    )
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                mainContent(Modifier.fillMaxSize())

                                // Subtle compact artwork cache progress badge while background WorkManager job runs.
                                artCacheProgress?.let { (done, total) ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .statusBarsPadding()
                                            .padding(top = 8.dp, end = 12.dp)
                                            .zIndex(80f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                progress = { (done.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Text(
                                                text = "Art $done/$total",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                val isOnDetailOverlay = entityTarget != null || activePlaylistTarget != null
                                if (!useRail) {
                                    // Bottom bar leaves composition when replaced by the floating multi-select pill.
                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = !selectionHostState.visible,
                                        enter = fadeIn(
                                            animationSpec = androidx.compose.animation.core.tween(180)
                                        ) + slideInVertically(
                                            initialOffsetY = { it / 2 },
                                            animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f)
                                        ),
                                        exit = fadeOut(
                                            animationSpec = androidx.compose.animation.core.tween(150)
                                        ) + slideOutVertically(
                                            targetOffsetY = { it / 2 },
                                            animationSpec = androidx.compose.animation.core.tween(150)
                                        ),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .zIndex(70f)
                                    ) {
                                        SonoraFloatingBottomBar(
                                            visibleTabs = visibleTabs,
                                            selectedTab = activeTab,
                                            isSearchSelected = isSearchOpen,
                                            onSelectTab = { tab ->
                                                playlistStack = emptyList()
                                                entityStack = emptyList()
                                                isSearchOpen = false
                                                activeTab = tab
                                            },
                                            onRetapTab = { tab ->
                                                val targetKey = if (tab == NavTab.HOME) "home" else "lib_${tab.id}"
                                                val wasNested = isOnDetailOverlay || isSearchOpen
                                                if (wasNested) {
                                                    playlistStack = emptyList()
                                                    entityStack = emptyList()
                                                    isSearchOpen = false
                                                    activeTab = tab
                                                }
                                                navRetapController.requestScrollToTop(targetKey, deferIfReturning = wasNested)
                                            },
                                            onOpenSearch = {
                                                if (isSearchOpen && !isOnDetailOverlay) {
                                                    navRetapController.requestScrollToTop("search")
                                                } else {
                                                    val wasNested = isOnDetailOverlay
                                                    playlistStack = emptyList()
                                                    entityStack = emptyList()
                                                    isSearchOpen = true
                                                    if (wasNested) {
                                                        navRetapController.requestScrollToTop("search", deferIfReturning = true)
                                                    }
                                                }
                                            },
                                            onLongPressEditTabs = { showEditTabsSheet = true }
                                        )
                                    }
                                }

                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(bottom = if (hasCurrentTrack) bottomBarInset + 84.dp else bottomBarInset + 8.dp)
                                )

                                // Floating 64dp multi-select pill replacing the bottom bar with persistent enter/exit animation.
                                SonoraSelectionBarOverlayHost(
                                    hostState = selectionHostState,
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }
                        }
                    }

                    // Full-size touch blocker over behind-screen content & bottom bar whenever player is covering.
                    if (playerCovering) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(150f)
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

                    // TRUE FULL-SCREEN Now Playing layer — isolated host owns playback, position, and per-track flows.
                    com.example.feature.player.SonoraPlayerOverlayHost(
                        viewModel = viewModel,
                        settings = settings,
                        allTracks = allTracks,
                        bottomBarInsetDp = bottomBarInset,
                        expandRequestCounter = expandRequestCounter,
                        collapseRequestCounter = collapseRequestCounter,
                        lyricsOpenRequestCounter = lyricsOpenRequestCounter,
                        editButtonsRequestCounter = editButtonsRequestCounter,
                        snackbarHostState = snackbarHostState,
                        onOpenLyrics = { lyricsOpenRequestCounter++ },
                        onOpenSleepTimer = { showSleepTimerSheet = true },
                        onOpenAudioEngine = { pushSubScreen(AppSubScreen.AUDIO_ENGINE) },
                        onOpenArtist = openArtistSmart,
                        onOpenAlbum = { album -> playlistStack = emptyList(); pushEntity(EntityPageTarget(EntityKind.ALBUM, album)) },
                        onOpenYear = { year -> playlistStack = emptyList(); pushEntity(EntityPageTarget(EntityKind.YEAR, year.toString())) },
                        onOpenGenre = openGenreSmart,
                        onOpenComposer = openComposerSmart,
                        onOpenMood = { mood -> playlistStack = emptyList(); pushEntity(EntityPageTarget(EntityKind.MOOD, mood)) },
                        onOpenFolder = { filePath ->
                            val folder = filePath.substringBeforeLast('/', missingDelimiterValue = "")
                            if (folder.isNotBlank()) {
                                playlistStack = emptyList()
                                pushEntity(EntityPageTarget(EntityKind.FOLDER, folder))
                            }
                        },
                        onPlayNextTrack = handlePlayNext,
                        onAddToQueueTrack = handleAddToQueue,
                        onRemoveQueueItem = handleRemoveQueueItem,
                        onPendingPlaylistTracks = { matched -> pendingPlaylistTracks = matched },
                        onTransitionStateChanged = { provider, travelPx ->
                            playerProgressProvider = provider
                            playerTravelPx = travelPx
                        },
                        onPlayerCoveringChanged = { covering ->
                            playerCovering = covering
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(200f)
                    )

                    // Realistic non-interactive top-left lightbulb glow drawn above all layers,
                    // fading gradually by ~20% of screen height and blinking off/on to the new song color after 1s.
                    com.example.feature.player.SonoraCornerLightBulbHost(
                        viewModel = viewModel,
                        settings = settings,
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(280f)
                    )

                    // Single non-interactive ambient effect layer drawn ABOVE all other layers
                    if (settings.particlesEnabled) {
                        com.example.core.designsystem.SonoraAmbientParticles(
                            enabled = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(300f)
                        )
                    }
                }
            }
        }
    }
    }

    if (showEditTabsSheet) {
        EditTabsSheet(
            tabOrder = settings.tabOrder,
            visibleIds = settings.visibleTabs,
            homeTabId = homeTab.id,
            onSetHomeTab = viewModel::setHomeTabId,
            onSave = viewModel::saveNavTabs,
            onDismiss = { showEditTabsSheet = false }
        )
    }

    activeMultiValuePick?.let { request ->
        MultiValuePickerDialog(
            request = request,
            onDismiss = { activeMultiValuePick = null },
            artistIndex = artistIndex,
            multiValueConfig = settings.multiValueConfig,
            artCacheMap = artCacheMap
        )
    }

    activeSongAction?.let { req ->
        val track = req.track
        val assignedTagIds = remember(trackTags, track.fingerprint) {
            trackTags.asSequence().filter { it.fingerprint == track.fingerprint }.map { it.tagId }.toSet()
        }
        val assignedMoodIds = remember(trackMoods, track.fingerprint) {
            trackMoods.asSequence().filter { it.fingerprint == track.fingerprint }.map { it.moodId }.toSet()
        }
        CompositionLocalProvider(
            com.example.core.ui.LocalArtworkCacheMap provides artCacheMap,
            LocalSonoraCanvasActions provides canvasActions
        ) {
            SongActionsSheet(
                request = req,
                personalState = personalStatesByFp[track.fingerprint],
                allTags = allTags,
                assignedTagIds = assignedTagIds,
                allMoods = allMoods,
                assignedMoodIds = assignedMoodIds,
                statsFlow = remember(track.fingerprint) { viewModel.observeTrackStats(track.fingerprint) },
                notesFlow = remember(track.fingerprint) { viewModel.observeNotesForTrack(track.fingerprint) },
                bookmarksFlow = remember(track.fingerprint) { viewModel.observeBookmarks(track.fingerprint) },
                onPlayNow = {
                    val list = req.contextList.ifEmpty { listOf(track) }
                    val idx = req.indexInContext.coerceIn(0, list.lastIndex)
                    viewModel.playFromList(list, idx)
                },
                onPlayNext = { handlePlayNext(track) },
                onAddToQueue = { handleAddToQueue(track) },
                onPlayOnlyThis = { viewModel.playFromList(listOf(track), 0) },
                onShuffleFromHere = {
                    val others = req.contextList.filter { it.id != track.id }.shuffled()
                    viewModel.playFromList(listOf(track) + others, 0)
                },
                onStartMix = { viewModel.playMixFromTrack(track) },
                onAddToPlaylist = { pendingPlaylistTracks = listOf(track) },
                onToggleFavorite = { fav -> viewModel.hub.setFavorite(track.fingerprint, fav) },
                onSetRatingHalfStars = { half -> viewModel.hub.setRatingHalfStars(track.fingerprint, half) },
                onToggleTag = { tagId, active -> viewModel.toggleTrackTag(track.fingerprint, tagId, active) },
                onToggleMood = { moodId, active -> viewModel.toggleTrackMood(track.fingerprint, moodId, active) },
                onAddNote = { body -> viewModel.hub.addNote("track", track.fingerprint, body) },
                onAddBookmark = { posMs, note -> viewModel.addBookmark(track.fingerprint, posMs, note) },
                onOpenAlbum = { album ->
                    collapseRequestCounter++
                    playlistStack = emptyList()
                    pushEntity(EntityPageTarget(EntityKind.ALBUM, album))
                },
                onOpenArtist = openArtistSmart,
                onOpenAlbumArtist = openArtistSmart,
                onOpenGenre = openGenreSmart,
                onOpenFolder = { folder ->
                    collapseRequestCounter++
                    playlistStack = emptyList()
                    pushEntity(EntityPageTarget(EntityKind.FOLDER, folder))
                },
                onOpenLyrics = {
                    if (viewModel.currentTrackId.value != track.id) {
                        viewModel.playFromList(listOf(track), 0)
                    }
                    lyricsOpenRequestCounter++
                },
                onEditMetadata = {
                    collapseRequestCounter++
                    tagEditorSeedTracks = listOf(track)
                    pushSubScreen(AppSubScreen.TAG_EDITOR)
                },
                onReplaceCover = { uri -> viewModel.replaceTrackCover(track, uri) },
                onRescanFile = { viewModel.rescanSingleFile(track) },
                onHideFromLibrary = { viewModel.hideTrack(track.fingerprint) },
                onDeleteConfirmed = { deleted -> viewModel.deleteTracksFromDb(deleted.map { it.id }) },
                onFeedback = { msg ->
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                    }
                },
                onDismiss = { activeSongAction = null }
            )
        }
    }

    if (showSleepTimerSheet) {
        val sleepTimer by viewModel.sleepTimerState.collectAsStateWithLifecycle()
        SleepTimerSheet(
            sleepTimer = sleepTimer,
            onStartTimer = { mins, finish, finishAlbum, fadeEnabled, shake ->
                viewModel.startSleepTimer(mins, finish, finishAlbum, fadeEnabled, shake)
                showSleepTimerSheet = false
            },
            onExtendTimer = viewModel::extendSleepTimer,
            onCancelTimer = {
                viewModel.cancelSleepTimer()
                showSleepTimerSheet = false
            },
            onDismiss = { showSleepTimerSheet = false }
        )
    }

    if (pendingPlaylistTracks.isNotEmpty()) {
        val targetTracks = pendingPlaylistTracks
        AddToPlaylistSheet(
            playlists = playlists,
            songCount = targetTracks.size,
            onPickPlaylist = { pid ->
                viewModel.hub.addTracksToPlaylist(pid, targetTracks) { added, skipped ->
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val msg = when {
                            added == 0 && skipped > 0 -> "Already in playlist"
                            targetTracks.size == 1 -> "Added \"${targetTracks.first().title}\" to playlist"
                            skipped > 0 -> "Added $added songs ($skipped already in playlist)"
                            else -> "Added $added songs to playlist"
                        }
                        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                    }
                }
                pendingPlaylistTracks = emptyList()
            },
            onCreateAndAdd = { name ->
                viewModel.hub.createPlaylistAndAddTracks(name, targetTracks) { _ ->
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val msg = if (targetTracks.size == 1) {
                            "Created \"$name\" with \"${targetTracks.first().title}\""
                        } else {
                            "Created \"$name\" with ${targetTracks.size} songs"
                        }
                        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                    }
                }
                pendingPlaylistTracks = emptyList()
            },
            onDismiss = { pendingPlaylistTracks = emptyList() }
        )
    }

    AnimatedVisibility(
        visible = !settings.hasSeenTour || showTourReplay,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(spring(stiffness = Spring.StiffnessMedium))
    ) {
        SonoraTourGuideOverlay(
            onFinish = {
                showTourReplay = false
                viewModel.setHasSeenTour(true)
            }
        )
    }

    availableUpdateRelease?.let { release ->
        com.example.core.companion.AppUpdateDialog(
            release = release,
            downloadState = updateDownloadState,
            onUpdate = viewModel::startUpdateDownload,
            onSkipVersion = viewModel::skipAvailableUpdate,
            onDismiss = viewModel::dismissUpdateDialog,
            onOpenReleasePage = {
                com.example.core.companion.AppUpdateManager.openReleasePage(appContext, release.htmlUrl)
            },
            onGrantInstallPermission = {
                com.example.core.companion.AppUpdateManager.openInstallUnknownAppsSettings(appContext)
            },
            onInstallReady = { apkFile ->
                com.example.core.companion.AppUpdateManager.launchApkInstaller(appContext, apkFile)
            }
        )
    }
}
