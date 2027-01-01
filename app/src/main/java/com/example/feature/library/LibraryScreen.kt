package com.example.feature.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.LocalSonoraHazeState
import com.example.core.designsystem.SonoraAmbientParticles
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraListTopShadow
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.listArtShape
import com.example.core.designsystem.segmentedCardShape
import com.example.core.designsystem.topShadowProgressProvider
import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.FolderSummary
import com.example.core.library.data.db.GroupSummary
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.LibraryDensityStep
import com.example.core.library.data.prefs.NavTab
import com.example.core.ui.sonoraPinchDensity
import com.example.core.ui.sonoraTabEntranceItem
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import com.example.core.library.sorting.subtitleLine
import com.example.core.library.tags.ArtistIndex
import com.example.core.library.tags.MultiValueSplitter
import androidx.compose.runtime.rememberCoroutineScope
import com.example.core.library.sorting.FabSide
import com.example.core.library.sorting.ListFabAction
import com.example.core.library.sorting.LocalListFabConfig
import com.example.core.library.sorting.LocalPersonalStatesByFp
import com.example.core.ui.AddToPlaylistSheet
import com.example.core.ui.ConfirmRemoveSongsDialog
import com.example.core.ui.InlineListSearchBar
import com.example.core.ui.MostPlayedCountBadge
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.SonoraBatchRateDialog
import com.example.core.ui.SonoraEmptyState
import com.example.core.ui.SonoraFastScroller
import com.example.core.ui.SonoraListFab
import com.example.core.ui.SonoraSelectionActionBar
import com.example.core.ui.SonoraSelectionInfoDialog
import com.example.core.ui.SonoraSortPill
import com.example.core.ui.SonoraTrackRow
import com.example.core.ui.formatDuration
import com.example.core.ui.pickWeightedSurpriseIndex
import com.example.core.ui.rememberFabVisibleOnScroll
import com.example.core.ui.rememberMediaStoreDeleteRequester
import com.example.core.ui.shareTracks
import com.example.core.ui.sonoraListEdgeFade
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import com.example.ui.SonoraViewModel
import dev.chrisbanes.haze.hazeSource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private sealed interface LibraryDetail {
    data class Album(val summary: AlbumSummary) : LibraryDetail
    data class Artist(val summary: ArtistSummary) : LibraryDetail
    data class Genre(val summary: GroupSummary) : LibraryDetail
    data class Folder(val summary: FolderSummary) : LibraryDetail
    data class Playlist(val summary: PlaylistSummary) : LibraryDetail
    data class SystemCollection(val id: String, val title: String, val tracks: List<TrackEntity>) : LibraryDetail
}

/**
 * Single-category Library view controlled by the floating bottom bar [activeTab].
 * - Zero top tab row (categories live inside the bottom bar)
 * - Universal Haze-blurred Sort Pill remembered per list
 * - Immediate rendering while scrolling (zero isScrollInProgress gating, zero stagger delays)
 * - Unique composite keys + contentType + draggable fast scroller with letter bubble
 * - Long-press multi-select + floating action bar across Songs, Liked, Playlists & details
 */
@Composable
fun LibraryScreen(
    activeTab: NavTab,
    settings: SonoraSettings,
    viewModel: SonoraViewModel,
    tracks: List<TrackEntity>,
    likedTracks: List<TrackEntity>,
    albums: List<AlbumSummary>,
    artists: List<ArtistSummary>,
    genres: List<GroupSummary>,
    folders: List<FolderSummary>,
    playlists: List<PlaylistSummary>,
    currentTrackId: Long?,
    bottomPadding: Dp,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onSetSort: (String, ListSortOption) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenSmartBuilder: () -> Unit,
    onOpenTagEditor: (List<TrackEntity>) -> Unit,
    onOpenFolders: () -> Unit,
    modifier: Modifier = Modifier,
    artistIndex: ArtistIndex = ArtistIndex.Empty,
    onOpenArtistPage: ((String) -> Unit)? = null,
    onOpenAlbumPage: ((String) -> Unit)? = null,
    onOpenGenrePage: ((String) -> Unit)? = null,
    onOpenPlaylistScreen: ((PlaylistDetailTarget) -> Unit)? = null
) {
    val context = LocalContext.current
    val hazeState = LocalSonoraHazeState.current
    val scrollKey = "lib_${activeTab.id}"
    val (savedIdx, savedOffset) = remember(scrollKey) { viewModel.getScrollPosition(scrollKey) }
    val listState = remember(scrollKey) {
        androidx.compose.foundation.lazy.LazyListState(
            firstVisibleItemIndex = savedIdx,
            firstVisibleItemScrollOffset = savedOffset
        )
    }
    androidx.compose.runtime.DisposableEffect(scrollKey, listState) {
        onDispose {
            viewModel.saveScrollPosition(scrollKey, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }
    var activeDetail by remember { mutableStateOf<LibraryDetail?>(null) }
    val retapController = com.example.core.ui.LocalSonoraNavRetapController.current
    val reduceMotion = SonoraTheme.tokens.motion.reduceMotion
    androidx.compose.runtime.LaunchedEffect(retapController, scrollKey, listState, reduceMotion) {
        if (retapController == null) return@LaunchedEffect
        with(com.example.core.ui.SonoraNavScroll) {
            if (retapController.consumePending(scrollKey)) {
                activeDetail = null
                listState.smoothScrollToTopSmart(reduceMotion)
            }
            retapController.events.collect { key ->
                if (key == scrollKey) {
                    activeDetail = null
                    listState.smoothScrollToTopSmart(reduceMotion)
                }
            }
        }
    }
    val scope = rememberCoroutineScope()
    val fabConfig = LocalListFabConfig.current
    val personalStatesByFp = LocalPersonalStatesByFp.current
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<PlaylistSummary?>(null) }
    var playlistToDelete by remember { mutableStateOf<PlaylistSummary?>(null) }
    var selectedTrackIds by remember(activeTab) { mutableStateOf<Set<Long>>(emptySet()) }
    var selectedGroupKeys by remember(activeTab) { mutableStateOf<Set<String>>(emptySet()) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    var showConfirmUnlike by remember { mutableStateOf(false) }
    var showBatchRateDialog by remember { mutableStateOf(false) }
    var showSelectionInfoDialog by remember { mutableStateOf(false) }
    var showMergePlaylistsDialog by remember { mutableStateOf(false) }
    var inlineSearchOpen by remember(activeTab) { mutableStateOf(false) }
    var inlineSearchQuery by remember(activeTab) { mutableStateOf("") }
    val deleteRequester = rememberMediaStoreDeleteRequester { deleted, _ ->
        if (deleted) {
            selectedTrackIds = emptySet()
            selectedGroupKeys = emptySet()
            viewModel.triggerScan()
        }
    }
    val isGroupTab = activeTab == NavTab.ALBUMS ||
        activeTab == NavTab.ARTISTS ||
        activeTab == NavTab.GENRES ||
        activeTab == NavTab.FOLDERS ||
        activeTab == NavTab.PLAYLISTS
    val playerCovering = com.example.core.designsystem.LocalSonoraPlayerCovering.current
    val isSelectionMode = if (isGroupTab) selectedGroupKeys.isNotEmpty() else selectedTrackIds.isNotEmpty()
    BackHandler(enabled = !playerCovering && (isSelectionMode || inlineSearchOpen)) {
        if (isSelectionMode) {
            selectedTrackIds = emptySet()
            selectedGroupKeys = emptySet()
        } else {
            inlineSearchOpen = false
            inlineSearchQuery = ""
        }
    }

    val sortListKey = when (activeTab) {
        NavTab.SONGS -> SortListKeys.SONGS
        NavTab.ALBUMS -> SortListKeys.ALBUMS
        NavTab.ARTISTS -> SortListKeys.ARTISTS
        NavTab.PLAYLISTS -> SortListKeys.PLAYLISTS
        NavTab.LIKED -> SortListKeys.LIKED
        NavTab.GENRES -> SortListKeys.GENRES
        NavTab.FOLDERS -> SortListKeys.FOLDERS
        NavTab.HOME, NavTab.CANVAS -> SortListKeys.SONGS
    }
    val currentSort = settings.sortOptionFor(sortListKey)
    val listMemory by remember(sortListKey) {
        viewModel.observeListMemory(sortListKey)
    }.collectAsStateWithLifecycle(initialValue = null)

    val sortedTracks = remember(tracks, currentSort, activeTab, personalStatesByFp, inlineSearchQuery) {
        if (activeTab == NavTab.SONGS) {
            val base = SonoraSorter.sortTracks(tracks, currentSort, personalStatesByFp)
            val q = inlineSearchQuery.trim().lowercase()
            if (q.isEmpty()) base else base.filter {
                it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
            }
        } else emptyList()
    }
    val likedCustomOrderKeys by remember(activeTab) {
        if (activeTab == NavTab.LIKED) viewModel.observeCustomOrder(SortListKeys.LIKED)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val sortedLiked = remember(likedTracks, currentSort, activeTab, personalStatesByFp, likedCustomOrderKeys, inlineSearchQuery) {
        if (activeTab == NavTab.LIKED) {
            val base = SonoraSorter.sortTracks(likedTracks, currentSort, personalStatesByFp, likedCustomOrderKeys)
            val q = inlineSearchQuery.trim().lowercase()
            if (q.isEmpty()) base else base.filter {
                it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
            }
        } else emptyList()
    }
    val sortedAlbums = remember(albums, currentSort, activeTab) {
        if (activeTab == NavTab.ALBUMS) SonoraSorter.sortAlbums(albums, currentSort) else emptyList()
    }
    val sortedArtists = remember(artists, currentSort, activeTab) {
        if (activeTab == NavTab.ARTISTS) SonoraSorter.sortArtists(artists, currentSort) else emptyList()
    }
    val sortedGenres = remember(genres, currentSort, activeTab) {
        if (activeTab == NavTab.GENRES) SonoraSorter.sortGroups(genres, currentSort) else emptyList()
    }
    val sortedFolders = remember(folders, currentSort, activeTab) {
        if (activeTab == NavTab.FOLDERS) SonoraSorter.sortFolders(folders, currentSort) else emptyList()
    }
    val resolvedSmartTracks by viewModel.resolvedSmartPlaylistTracks.collectAsStateWithLifecycle()
    val playlistCoverTracks by viewModel.playlistCoverTracks.collectAsStateWithLifecycle()
    val allPlaylistRefs by viewModel.hub.allPlaylistTrackRefs.collectAsStateWithLifecycle()
    val resolvedPlaylistCounts = remember(playlists, resolvedSmartTracks) {
        playlists.associate { pl ->
            pl.id to if (pl.isSmart) resolvedSmartTracks[pl.id]?.size ?: 0 else pl.trackCount
        }
    }
    val sortedPlaylists = remember(playlists, currentSort, activeTab, settings.playlistOrderIds, resolvedPlaylistCounts) {
        if (activeTab == NavTab.PLAYLISTS) {
            SonoraSorter.sortPlaylists(
                playlists = playlists,
                option = currentSort,
                customOrderIds = settings.playlistOrderIds,
                resolvedCounts = resolvedPlaylistCounts
            )
        } else emptyList()
    }
    val haptic = LocalHapticFeedback.current
    val isReorderUnlocked = settings.playlistReorderUnlocked
    val canReorderPlaylists = activeTab == NavTab.PLAYLISTS &&
        currentSort.field == SortField.CUSTOM &&
        isReorderUnlocked &&
        sortedPlaylists.size > 1
    var localPlaylistsOrder by remember { mutableStateOf(sortedPlaylists) }
    var isDraggingPlaylist by remember { mutableStateOf(false) }
    LaunchedEffect(sortedPlaylists, isDraggingPlaylist) {
        if (!isDraggingPlaylist) {
            localPlaylistsOrder = sortedPlaylists
        }
    }
    val displayedPlaylists = if (canReorderPlaylists) localPlaylistsOrder else sortedPlaylists
    val isLikedCustomOrder = activeTab == NavTab.LIKED && currentSort.field == SortField.CUSTOM
    val canReorderLiked = isLikedCustomOrder &&
        isReorderUnlocked &&
        inlineSearchQuery.isBlank() &&
        !isSelectionMode &&
        sortedLiked.size > 1
    var localLikedOrder by remember { mutableStateOf(sortedLiked) }
    var isDraggingLiked by remember { mutableStateOf(false) }
    LaunchedEffect(sortedLiked, isDraggingLiked) {
        if (!isDraggingLiked) {
            localLikedOrder = sortedLiked
        }
    }
    val displayedLiked = if (canReorderLiked) localLikedOrder else sortedLiked
    val playlistReorderState = rememberReorderableLazyListState(listState) { from, to ->
        when {
            canReorderPlaylists -> {
                // Item 0 is playlists_system_grid header
                val fromIdx = from.index - 1
                val toIdx = to.index - 1
                if (fromIdx in localPlaylistsOrder.indices && toIdx in localPlaylistsOrder.indices && fromIdx != toIdx) {
                    localPlaylistsOrder = localPlaylistsOrder.toMutableList().apply {
                        add(toIdx, removeAt(fromIdx))
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
            canReorderLiked -> {
                val fromIdx = localLikedOrder.indexOfFirst { "liked_${it.id}_${it.fingerprint.take(10)}" == from.key }
                val toIdx = localLikedOrder.indexOfFirst { "liked_${it.id}_${it.fingerprint.take(10)}" == to.key }
                if (fromIdx in localLikedOrder.indices && toIdx in localLikedOrder.indices && fromIdx != toIdx) {
                    localLikedOrder = localLikedOrder.toMutableList().apply {
                        add(toIdx, removeAt(fromIdx))
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        }
    }
    val tokens = com.example.core.designsystem.SonoraTheme.tokens
    val playlistTitleInk = remember(tokens.accentSeedColor, tokens.flatBackgroundColor, tokens.isDark) {
        com.example.core.designsystem.SonoraColorEngine.playlistTitleColor(
            accent = tokens.accentSeedColor,
            background = tokens.flatBackgroundColor,
            isDark = tokens.isDark
        )
    }
    val playlistSubtitleInk = remember(tokens.accentSeedColor, tokens.flatBackgroundColor, tokens.isDark) {
        com.example.core.designsystem.SonoraColorEngine.playlistSubtitleColor(
            accent = tokens.accentSeedColor,
            background = tokens.flatBackgroundColor,
            isDark = tokens.isDark
        )
    }

    val elementShapes = SonoraTheme.tokens.themeConfig.shapes
    val listArtShape = remember(elementShapes) { elementShapes.listArtShape() }
    val albumRepTrackById = remember(tracks) {
        val map = HashMap<Long, TrackEntity>()
        for (t in tracks) {
            val id = t.albumId
            if (id != null && id > 0L && !map.containsKey(id)) {
                map[id] = t
            }
        }
        map
    }
    val albumRepTrackByName = remember(tracks) {
        val map = HashMap<String, TrackEntity>()
        for (t in tracks) {
            val key = t.album.trim().lowercase()
            if (key.isNotEmpty() && !map.containsKey(key)) {
                map[key] = t
            }
        }
        map
    }

    val personalStates by viewModel.hub.personalStates.collectAsStateWithLifecycle()
    val playEvents by viewModel.hub.playEvents.collectAsStateWithLifecycle()
    val favoriteFps = remember(personalStates) {
        personalStates.filter { it.isFavorite }.mapTo(HashSet()) { it.fingerprint }
    }
    val trackByFp = remember(tracks) { tracks.associateBy { it.fingerprint } }
    val favCollection = remember(tracks, favoriteFps) {
        tracks.filter { it.fingerprint in favoriteFps }
    }
    val mostPlayedCollection = remember(personalStates, trackByFp) {
        personalStates
            .filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }
            .mapNotNull { trackByFp[it.fingerprint] }
    }
    val historyCollection = remember(playEvents, trackByFp) {
        val seen = HashSet<String>()
        playEvents
            .sortedByDescending { it.playedAtMs }
            .mapNotNull { ev ->
                if (seen.add(ev.fingerprint)) trackByFp[ev.fingerprint] else null
            }
    }
    val recentlyAddedCollection = remember(tracks) {
        tracks.sortedByDescending { it.dateAddedEpochSec }
    }

    val densityStep = if (activeTab != NavTab.HOME && activeTab != NavTab.CANVAS) {
        settings.densityForTab(activeTab.id)
    } else {
        LibraryDensityStep.LIST_MEDIUM
    }
    val densityCols = densityStep.columns
    var prevDensityCols by remember(activeTab) { mutableStateOf(densityCols) }
    val playlistGridHeaderOffset = if (activeTab == NavTab.PLAYLISTS) 1 else 0
    LaunchedEffect(densityStep) {
        if (prevDensityCols != densityCols) {
            val rawFirstRow = (listState.firstVisibleItemIndex - playlistGridHeaderOffset).coerceAtLeast(0)
            val approxItemIdx = rawFirstRow * prevDensityCols
            val targetRow = (approxItemIdx / densityCols) + if (listState.firstVisibleItemIndex < playlistGridHeaderOffset) 0 else playlistGridHeaderOffset
            prevDensityCols = densityCols
            listState.scrollToItem(targetRow.coerceAtLeast(0), 0)
        }
    }

    val (itemCount, labelProvider) = when (activeTab) {
        NavTab.SONGS -> sortedTracks.size to { idx: Int -> sortedTracks.getOrNull(idx)?.title.orEmpty() }
        NavTab.LIKED -> sortedLiked.size to { idx: Int -> sortedLiked.getOrNull(idx)?.title.orEmpty() }
        NavTab.ALBUMS -> sortedAlbums.size to { idx: Int -> sortedAlbums.getOrNull(idx)?.album.orEmpty() }
        NavTab.ARTISTS -> sortedArtists.size to { idx: Int -> sortedArtists.getOrNull(idx)?.name.orEmpty() }
        NavTab.GENRES -> sortedGenres.size to { idx: Int -> sortedGenres.getOrNull(idx)?.name.orEmpty() }
        NavTab.FOLDERS -> sortedFolders.size to { idx: Int -> sortedFolders.getOrNull(idx)?.folderName.orEmpty() }
        NavTab.PLAYLISTS -> sortedPlaylists.size to { idx: Int -> sortedPlaylists.getOrNull(idx)?.name.orEmpty() }
        NavTab.HOME, NavTab.CANVAS -> 0 to { _: Int -> "" }
    }
    val scrollerRowCount = if (densityStep.isGrid) {
        ((itemCount + densityCols - 1) / densityCols) + playlistGridHeaderOffset
    } else {
        itemCount + playlistGridHeaderOffset
    }
    val scrollerLabelProvider: (Int) -> String = { rowIdx ->
        val adjusted = (rowIdx - playlistGridHeaderOffset).coerceAtLeast(0)
        labelProvider(if (densityStep.isGrid) adjusted * densityCols else adjusted)
    }
    val densityPinchEnabled = activeTab != NavTab.HOME &&
        activeTab != NavTab.CANVAS &&
        !isDraggingPlaylist &&
        !isDraggingLiked &&
        !isSelectionMode

    val heavyWeight = com.example.core.designsystem.sonoraHeavyWeight(tokens.themeConfig.fontPreset)

    com.example.core.ui.SonoraPullToRefreshBox(
        enabled = !isDraggingPlaylist && !isDraggingLiked,
        modifier = modifier.fillMaxSize()
    ) {
        com.example.core.designsystem.SonoraTopLeftGlowBackdrop(
            collapseProgressProvider = { 0f },
            modifier = Modifier.align(Alignment.TopStart)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
        ) {
            // Header: give Playlists (and tabs with extra actions) a full-width unbroken single-line title
            // with actions cleanly arranged beneath so words like "Playlists" never split mid-word.
            if (activeTab == NavTab.PLAYLISTS) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = activeTab.label,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-1.0).sp
                            ),
                            color = tokens.headerTitleColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$itemCount items",
                            style = MaterialTheme.typography.bodyMedium,
                            color = playlistSubtitleInk
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = onOpenSmartBuilder,
                                modifier = Modifier.testTag("library_smart_playlist_button")
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = "New smart playlist")
                            }
                            FilledTonalIconButton(
                                onClick = { showCreatePlaylistDialog = true },
                                modifier = Modifier.testTag("library_create_playlist_button")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "New playlist")
                            }
                        }
                        SonoraSortPill(
                            listKey = sortListKey,
                            currentOption = currentSort,
                            onSelectOption = { onSetSort(sortListKey, it) }
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = activeTab.label,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-1.0).sp
                            ),
                            color = tokens.headerTitleColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when (activeTab) {
                                NavTab.SONGS -> "${sortedTracks.size} songs • ${formatDuration(sortedTracks.sumOf { it.durationMs })}"
                                NavTab.LIKED -> "${sortedLiked.size} songs • ${formatDuration(sortedLiked.sumOf { it.durationMs })}"
                                else -> "$itemCount items"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = playlistSubtitleInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isLikedCustomOrder) {
                            IconButton(
                                onClick = { viewModel.setPlaylistReorderUnlocked(!isReorderUnlocked) },
                                modifier = Modifier.testTag("liked_reorder_lock_toggle")
                            ) {
                                Icon(
                                    imageVector = if (isReorderUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                    contentDescription = if (isReorderUnlocked) "Lock custom order" else "Unlock to drag reorder",
                                    tint = if (isReorderUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        SonoraSortPill(
                            listKey = sortListKey,
                            currentOption = currentSort,
                            onSelectOption = { onSetSort(sortListKey, it) }
                        )
                    }
                }
            }
            if ((activeTab == NavTab.SONGS || activeTab == NavTab.LIKED) && inlineSearchOpen) {
                InlineListSearchBar(
                    query = inlineSearchQuery,
                    onQueryChange = { inlineSearchQuery = it },
                    onClose = {
                        inlineSearchOpen = false
                        inlineSearchQuery = ""
                    },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }


            if (itemCount == 0 && activeTab != NavTab.PLAYLISTS) {
                val (emptyTitle, emptySub, ctaLabel, ctaAction) = when (activeTab) {
                    NavTab.LIKED -> listOf("No liked tracks yet", "Tap the heart in Now Playing to save favorites.", null, null)
                    else -> listOf("Nothing here yet", "Choose folders and scan your device to load your library.", "Choose folders", onOpenFolders)
                }
                @Suppress("UNCHECKED_CAST")
                SonoraEmptyState(
                    title = emptyTitle as String,
                    subtitle = emptySub as String,
                    actionLabel = ctaLabel as String?,
                    onAction = ctaAction as (() -> Unit)?,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .sonoraPinchDensity(
                            currentStep = densityStep,
                            enabled = densityPinchEnabled,
                            onStepChange = { next -> viewModel.setLibraryDensityForTab(activeTab.id, next) }
                        )
                ) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .sonoraListEdgeFade(
                                listState = listState,
                                topFadeHeight = 28.dp,
                                bottomFadeHeight = (bottomPadding * 0.6f).coerceIn(64.dp, 128.dp)
                            ),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = if (itemCount >= 18) 28.dp else 16.dp,
                            top = 4.dp,
                            bottom = bottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(if (densityStep.isGrid) 10.dp else when (densityStep) {
                            LibraryDensityStep.LIST_LARGE -> 8.dp
                            LibraryDensityStep.LIST_SMALL -> 2.dp
                            else -> 4.dp
                        })
                    ) {
                        when (activeTab) {
                            NavTab.SONGS -> {
                                if (densityStep.isGrid) {
                                    val chunked = sortedTracks.chunked(densityCols)
                                    itemsIndexed(
                                        items = chunked,
                                        key = { rIdx, row -> "song_grid_${densityCols}_${row.firstOrNull()?.id ?: rIdx}_$rIdx" },
                                        contentType = { _, _ -> "track_grid_row" }
                                    ) { rIdx, rowTracks ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .sonoraTabEntranceItem(rIdx),
                                            horizontalArrangement = Arrangement.spacedBy(if (densityCols >= 4) 6.dp else 10.dp)
                                        ) {
                                            rowTracks.forEachIndexed { colIdx, track ->
                                                val globalIdx = rIdx * densityCols + colIdx
                                                val selected = track.id in selectedTrackIds
                                                LibraryDensityGridCard(
                                                    title = track.title.ifBlank { track.displayName },
                                                    subtitle = track.artist.ifBlank { "Unknown artist" },
                                                    columns = densityCols,
                                                    isHighlighted = track.id == currentTrackId || selected,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = selected,
                                                    artwork = {
                                                        SonoraArtwork(
                                                            contentUri = track.contentUri,
                                                            filePath = track.filePath,
                                                            albumId = track.albumId,
                                                            contentDescription = track.title,
                                                            shape = listArtShape,
                                                            maxDecodePx = if (densityCols >= 4) 192 else 320,
                                                            songId = track.id,
                                                            lastModifiedMs = track.lastModifiedMs,
                                                            sizeBytes = track.sizeBytes,
                                                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                                        )
                                                    },
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                        } else {
                                                            viewModel.playFromList(sortedTracks, globalIdx, contextKey = SortListKeys.SONGS)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat(densityCols - rowTracks.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = sortedTracks,
                                        key = { idx, t -> "song_${t.id}_$idx" },
                                        contentType = { _, _ -> "track_row" }
                                    ) { idx, track ->
                                        val selected = track.id in selectedTrackIds
                                        if (densityStep == LibraryDensityStep.LIST_MEDIUM) {
                                            SonoraTrackRow(
                                                track = track,
                                                index = idx,
                                                count = sortedTracks.size,
                                                isPlaying = track.id == currentTrackId,
                                                isFavorite = track.fingerprint in favoriteFps,
                                                isSelectionMode = isSelectionMode,
                                                isSelected = selected,
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                    } else {
                                                        viewModel.playFromList(sortedTracks, idx, contextKey = SortListKeys.SONGS)
                                                    }
                                                },
                                                onLongClick = {
                                                    selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                },
                                                onPlayNext = { onPlayNext(track) },
                                                onAddToQueue = { onAddToQueue(track) },
                                                onEditTags = { onOpenTagEditor(listOf(track)) },
                                                onToggleFavorite = {
                                                    viewModel.hub.setFavorite(track.fingerprint, track.fingerprint !in favoriteFps)
                                                },
                                                swipeContextList = sortedTracks,
                                                modifier = Modifier.animateItem().sonoraTabEntranceItem(idx)
                                            )
                                        } else {
                                            GroupRowCard(
                                                title = track.title.ifBlank { track.displayName },
                                                subtitle = "${track.artist.ifBlank { "Unknown artist" }} • ${formatDuration(track.durationMs)}",
                                                index = idx,
                                                count = sortedTracks.size,
                                                isSelectionMode = isSelectionMode,
                                                isSelected = selected || track.id == currentTrackId,
                                                densityStep = densityStep,
                                                leading = {
                                                    SonoraArtwork(
                                                        contentUri = track.contentUri,
                                                        filePath = track.filePath,
                                                        albumId = track.albumId,
                                                        contentDescription = track.title,
                                                        shape = listArtShape,
                                                        maxDecodePx = if (densityStep == LibraryDensityStep.LIST_LARGE) 240 else 128,
                                                        songId = track.id,
                                                        lastModifiedMs = track.lastModifiedMs,
                                                        sizeBytes = track.sizeBytes,
                                                        modifier = Modifier.size(if (densityStep == LibraryDensityStep.LIST_LARGE) 68.dp else 40.dp)
                                                    )
                                                },
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                    } else {
                                                        viewModel.playFromList(sortedTracks, idx, contextKey = SortListKeys.SONGS)
                                                    }
                                                },
                                                onLongClick = {
                                                    selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                },
                                                modifier = Modifier.animateItem().sonoraTabEntranceItem(idx)
                                            )
                                        }
                                    }
                                }
                            }
                            NavTab.LIKED -> {
                                if (densityStep.isGrid && !canReorderLiked) {
                                    val chunked = displayedLiked.chunked(densityCols)
                                    itemsIndexed(
                                        items = chunked,
                                        key = { rIdx, row -> "liked_grid_${densityCols}_${row.firstOrNull()?.id ?: rIdx}_$rIdx" },
                                        contentType = { _, _ -> "track_grid_row" }
                                    ) { rIdx, rowTracks ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .sonoraTabEntranceItem(rIdx),
                                            horizontalArrangement = Arrangement.spacedBy(if (densityCols >= 4) 6.dp else 10.dp)
                                        ) {
                                            rowTracks.forEachIndexed { colIdx, track ->
                                                val globalIdx = rIdx * densityCols + colIdx
                                                val selected = track.id in selectedTrackIds
                                                LibraryDensityGridCard(
                                                    title = track.title.ifBlank { track.displayName },
                                                    subtitle = track.artist.ifBlank { "Unknown artist" },
                                                    columns = densityCols,
                                                    isHighlighted = track.id == currentTrackId || selected,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = selected,
                                                    artwork = {
                                                        SonoraArtwork(
                                                            contentUri = track.contentUri,
                                                            filePath = track.filePath,
                                                            albumId = track.albumId,
                                                            contentDescription = track.title,
                                                            shape = listArtShape,
                                                            maxDecodePx = if (densityCols >= 4) 192 else 320,
                                                            songId = track.id,
                                                            lastModifiedMs = track.lastModifiedMs,
                                                            sizeBytes = track.sizeBytes,
                                                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                                        )
                                                    },
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                        } else {
                                                            viewModel.playFromList(displayedLiked, globalIdx, contextKey = SortListKeys.LIKED)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat(densityCols - rowTracks.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = displayedLiked,
                                        key = { _, t -> "liked_${t.id}_${t.fingerprint.take(10)}" },
                                        contentType = { _, _ -> "track_row" }
                                    ) { idx, track ->
                                        val likedKey = "liked_${track.id}_${track.fingerprint.take(10)}"
                                        if (canReorderLiked) {
                                            ReorderableItem(playlistReorderState, key = likedKey) { isDragging ->
                                                SonoraTrackRow(
                                                    track = track,
                                                    index = idx,
                                                    count = displayedLiked.size,
                                                    isPlaying = isDragging || track.id == currentTrackId,
                                                    isFavorite = true,
                                                    enableSwipe = false,
                                                    onClick = { viewModel.playFromList(displayedLiked, idx, contextKey = SortListKeys.LIKED) },
                                                    leadingSlot = {
                                                        IconButton(
                                                            onClick = {},
                                                            modifier = Modifier.draggableHandle(
                                                                onDragStarted = {
                                                                    isDraggingLiked = true
                                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                },
                                                                onDragStopped = {
                                                                    isDraggingLiked = false
                                                                    viewModel.saveCustomOrder(
                                                                        SortListKeys.LIKED,
                                                                        localLikedOrder.map { it.fingerprint }
                                                                    )
                                                                }
                                                            )
                                                        ) {
                                                            Icon(
                                                                Icons.Rounded.DragHandle,
                                                                contentDescription = "Reorder ${track.title}",
                                                                tint = if (isDragging) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    },
                                                    trailingSlot = {
                                                        Text(
                                                            text = formatDuration(track.durationMs),
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (isDragging) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(end = 10.dp)
                                                        )
                                                    },
                                                    modifier = Modifier.sonoraTabEntranceItem(idx)
                                                )
                                            }
                                        } else {
                                            val selected = track.id in selectedTrackIds
                                            if (densityStep == LibraryDensityStep.LIST_MEDIUM) {
                                                SonoraTrackRow(
                                                    track = track,
                                                    index = idx,
                                                    count = displayedLiked.size,
                                                    isPlaying = track.id == currentTrackId,
                                                    isFavorite = true,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = selected,
                                                    swipeContextList = displayedLiked,
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                        } else {
                                                            viewModel.playFromList(displayedLiked, idx, contextKey = SortListKeys.LIKED)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                    },
                                                    onPlayNext = { onPlayNext(track) },
                                                    onAddToQueue = { onAddToQueue(track) },
                                                    onEditTags = { onOpenTagEditor(listOf(track)) },
                                                    onToggleFavorite = {
                                                        viewModel.hub.setFavorite(track.fingerprint, false)
                                                    },
                                                    modifier = Modifier.animateItem().sonoraTabEntranceItem(idx)
                                                )
                                            } else {
                                                GroupRowCard(
                                                    title = track.title.ifBlank { track.displayName },
                                                    subtitle = "${track.artist.ifBlank { "Unknown artist" }} • ${formatDuration(track.durationMs)}",
                                                    index = idx,
                                                    count = displayedLiked.size,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = selected || track.id == currentTrackId,
                                                    densityStep = densityStep,
                                                    leading = {
                                                        SonoraArtwork(
                                                            contentUri = track.contentUri,
                                                            filePath = track.filePath,
                                                            albumId = track.albumId,
                                                            contentDescription = track.title,
                                                            shape = listArtShape,
                                                            maxDecodePx = if (densityStep == LibraryDensityStep.LIST_LARGE) 240 else 128,
                                                            songId = track.id,
                                                            lastModifiedMs = track.lastModifiedMs,
                                                            sizeBytes = track.sizeBytes,
                                                            modifier = Modifier.size(if (densityStep == LibraryDensityStep.LIST_LARGE) 68.dp else 40.dp)
                                                        )
                                                    },
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                        } else {
                                                            viewModel.playFromList(displayedLiked, idx, contextKey = SortListKeys.LIKED)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                    },
                                                    modifier = Modifier.animateItem().sonoraTabEntranceItem(idx)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            NavTab.ALBUMS -> {
                                if (densityStep.isGrid) {
                                    val chunked = sortedAlbums.chunked(densityCols)
                                    itemsIndexed(
                                        items = chunked,
                                        key = { rIdx, row -> "album_grid_${densityCols}_${row.firstOrNull()?.albumId ?: rIdx}_$rIdx" },
                                        contentType = { _, _ -> "album_grid_row" }
                                    ) { rIdx, rowAlbums ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .sonoraTabEntranceItem(rIdx),
                                            horizontalArrangement = Arrangement.spacedBy(if (densityCols >= 4) 6.dp else 10.dp)
                                        ) {
                                            rowAlbums.forEach { album ->
                                                val repTrack = albumRepTrackById[album.albumId]
                                                    ?: albumRepTrackByName[album.album.trim().lowercase()]
                                                val gKey = "alb:${album.albumId ?: -1L}:${album.album.trim().lowercase()}"
                                                val isSel = gKey in selectedGroupKeys
                                                LibraryDensityGridCard(
                                                    title = album.album.ifBlank { "Unknown album" },
                                                    subtitle = "${album.albumArtist.ifBlank { "Unknown artist" }} • ${album.trackCount}",
                                                    columns = densityCols,
                                                    isHighlighted = isSel,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = isSel,
                                                    artwork = {
                                                        SonoraArtwork(
                                                            contentUri = repTrack?.contentUri,
                                                            filePath = repTrack?.filePath,
                                                            albumId = album.albumId ?: repTrack?.albumId,
                                                            contentDescription = album.album,
                                                            shape = listArtShape,
                                                            maxDecodePx = if (densityCols >= 4) 192 else 360,
                                                            songId = repTrack?.id ?: 0L,
                                                            lastModifiedMs = repTrack?.lastModifiedMs ?: 0L,
                                                            sizeBytes = repTrack?.sizeBytes ?: 0L,
                                                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                                        )
                                                    },
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                        } else if (onOpenAlbumPage != null && album.album.isNotBlank()) {
                                                            onOpenAlbumPage(album.album)
                                                        } else {
                                                            activeDetail = LibraryDetail.Album(album)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat(densityCols - rowAlbums.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = sortedAlbums,
                                        key = { idx, a -> "album_${a.album}_${a.albumId}_$idx" },
                                        contentType = { _, _ -> "album_row" }
                                    ) { idx, album ->
                                        val repTrack = albumRepTrackById[album.albumId]
                                            ?: albumRepTrackByName[album.album.trim().lowercase()]
                                        val gKey = "alb:${album.albumId ?: -1L}:${album.album.trim().lowercase()}"
                                        val isSel = gKey in selectedGroupKeys
                                        val artSize = when (densityStep) {
                                            LibraryDensityStep.LIST_LARGE -> 68.dp
                                            LibraryDensityStep.LIST_SMALL -> 40.dp
                                            else -> 56.dp
                                        }
                                        GroupRowCard(
                                            title = album.album.ifBlank { "Unknown album" },
                                            subtitle = "${album.albumArtist.ifBlank { "Unknown artist" }} • ${album.trackCount} tracks",
                                            index = idx,
                                            count = sortedAlbums.size,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = isSel,
                                            densityStep = densityStep,
                                            leading = {
                                                SonoraArtwork(
                                                    contentUri = repTrack?.contentUri,
                                                    filePath = repTrack?.filePath,
                                                    albumId = album.albumId ?: repTrack?.albumId,
                                                    contentDescription = album.album,
                                                    shape = listArtShape,
                                                    maxDecodePx = if (densityStep == LibraryDensityStep.LIST_LARGE) 240 else 168,
                                                    songId = repTrack?.id ?: 0L,
                                                    lastModifiedMs = repTrack?.lastModifiedMs ?: 0L,
                                                    sizeBytes = repTrack?.sizeBytes ?: 0L,
                                                    modifier = Modifier.size(artSize)
                                                )
                                            },
                                            onClick = {
                                                if (isSelectionMode) {
                                                    selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                } else if (onOpenAlbumPage != null && album.album.isNotBlank()) {
                                                    onOpenAlbumPage(album.album)
                                                } else {
                                                    activeDetail = LibraryDetail.Album(album)
                                                }
                                            },
                                            onLongClick = {
                                                selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                            },
                                            modifier = Modifier.animateItem().sonoraTabEntranceItem(idx)
                                        )
                                    }
                                }
                            }
                            NavTab.ARTISTS -> {
                                if (densityStep.isGrid) {
                                    val chunked = sortedArtists.chunked(densityCols)
                                    itemsIndexed(
                                        items = chunked,
                                        key = { rIdx, row -> "artist_grid_${densityCols}_${row.firstOrNull()?.name ?: rIdx}_$rIdx" },
                                        contentType = { _, _ -> "artist_grid_row" }
                                    ) { rIdx, rowArtists ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .sonoraTabEntranceItem(rIdx),
                                            horizontalArrangement = Arrangement.spacedBy(if (densityCols >= 4) 6.dp else 10.dp)
                                        ) {
                                            rowArtists.forEach { artist ->
                                                val cleanName = artist.name.takeIf { it.isNotBlank() && !it.all(Char::isDigit) }
                                                    ?: "Unknown artist"
                                                val indexedEntry = artistIndex.lookup(cleanName, settings.multiValueConfig)
                                                val artTrack = com.example.core.library.tags.ArtistIndex.resolveArtistArtTrack(
                                                    artistEntry = indexedEntry,
                                                    cacheMap = com.example.core.ui.LocalArtworkCacheMap.current
                                                )
                                                val displayTrackCount = indexedEntry?.trackCount ?: artist.trackCount
                                                val gKey = "art:${cleanName.lowercase()}"
                                                val isSel = gKey in selectedGroupKeys
                                                LibraryDensityGridCard(
                                                    title = cleanName,
                                                    subtitle = "$displayTrackCount ${if (displayTrackCount == 1) "track" else "tracks"}",
                                                    columns = densityCols,
                                                    isHighlighted = isSel,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = isSel,
                                                    artwork = {
                                                        SonoraArtwork(
                                                            contentUri = artTrack?.contentUri,
                                                            filePath = artTrack?.filePath,
                                                            albumId = artTrack?.albumId,
                                                            contentDescription = cleanName,
                                                            shape = SonoraExpressiveShapes.Cookie7Shape,
                                                            iconSize = 24.dp,
                                                            maxDecodePx = if (densityCols >= 4) 192 else 360,
                                                            songId = artTrack?.id ?: 0L,
                                                            lastModifiedMs = artTrack?.lastModifiedMs ?: 0L,
                                                            sizeBytes = artTrack?.sizeBytes ?: 0L,
                                                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                                        )
                                                    },
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                        } else if (onOpenArtistPage != null) {
                                                            onOpenArtistPage(cleanName)
                                                        } else {
                                                            activeDetail = LibraryDetail.Artist(artist)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat(densityCols - rowArtists.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = sortedArtists,
                                        key = { idx, a -> "artist_${a.name}_$idx" },
                                        contentType = { _, _ -> "artist_row" }
                                    ) { idx, artist ->
                                        val cleanName = artist.name.takeIf { it.isNotBlank() && !it.all(Char::isDigit) }
                                            ?: "Unknown artist"
                                        val indexedEntry = artistIndex.lookup(cleanName, settings.multiValueConfig)
                                        val artTrack = com.example.core.library.tags.ArtistIndex.resolveArtistArtTrack(
                                            artistEntry = indexedEntry,
                                            cacheMap = com.example.core.ui.LocalArtworkCacheMap.current
                                        )
                                        val displayTrackCount = indexedEntry?.trackCount ?: artist.trackCount
                                        val displayAlbumCount = indexedEntry?.albumCount ?: artist.albumCount
                                        val gKey = "art:${cleanName.lowercase()}"
                                        val isSel = gKey in selectedGroupKeys
                                        val artSize = when (densityStep) {
                                            LibraryDensityStep.LIST_LARGE -> 68.dp
                                            LibraryDensityStep.LIST_SMALL -> 40.dp
                                            else -> 56.dp
                                        }
                                        GroupRowCard(
                                            title = cleanName,
                                            subtitle = "$displayAlbumCount ${if (displayAlbumCount == 1) "album" else "albums"} • $displayTrackCount ${if (displayTrackCount == 1) "track" else "tracks"}",
                                            index = idx,
                                            count = sortedArtists.size,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = isSel,
                                            densityStep = densityStep,
                                            leading = {
                                                SonoraArtwork(
                                                    contentUri = artTrack?.contentUri,
                                                    filePath = artTrack?.filePath,
                                                    albumId = artTrack?.albumId,
                                                    contentDescription = cleanName,
                                                    shape = SonoraExpressiveShapes.Cookie7Shape,
                                                    iconSize = 24.dp,
                                                    maxDecodePx = if (densityStep == LibraryDensityStep.LIST_LARGE) 240 else 168,
                                                    songId = artTrack?.id ?: 0L,
                                                    lastModifiedMs = artTrack?.lastModifiedMs ?: 0L,
                                                    sizeBytes = artTrack?.sizeBytes ?: 0L,
                                                    modifier = Modifier.size(artSize)
                                                )
                                            },
                                            onClick = {
                                                if (isSelectionMode) {
                                                    selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                } else if (onOpenArtistPage != null) {
                                                    onOpenArtistPage(cleanName)
                                                } else {
                                                    activeDetail = LibraryDetail.Artist(artist)
                                                }
                                            },
                                            onLongClick = {
                                                selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                            },
                                            modifier = Modifier.animateItem().sonoraTabEntranceItem(idx)
                                        )
                                    }
                                }
                            }
                            NavTab.GENRES -> {
                                if (densityStep.isGrid) {
                                    val chunked = sortedGenres.chunked(densityCols)
                                    itemsIndexed(
                                        items = chunked,
                                        key = { rIdx, row -> "genre_grid_${densityCols}_${row.firstOrNull()?.name ?: rIdx}_$rIdx" },
                                        contentType = { _, _ -> "genre_grid_row" }
                                    ) { rIdx, rowGenres ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .sonoraTabEntranceItem(rIdx),
                                            horizontalArrangement = Arrangement.spacedBy(if (densityCols >= 4) 6.dp else 10.dp)
                                        ) {
                                            rowGenres.forEach { genre ->
                                                val gKey = "gen:${genre.name.trim().lowercase()}"
                                                val isSel = gKey in selectedGroupKeys
                                                LibraryDensityGridCard(
                                                    title = genre.name.ifBlank { "Unknown genre" },
                                                    subtitle = "${genre.trackCount} tracks",
                                                    columns = densityCols,
                                                    isHighlighted = isSel,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = isSel,
                                                    artwork = {
                                                        Surface(
                                                            shape = SonoraExpressiveShapes.Cookie7Shape,
                                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    Icons.Rounded.Category,
                                                                    contentDescription = null,
                                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                                    modifier = Modifier.size(if (densityCols >= 4) 24.dp else 36.dp)
                                                                )
                                                            }
                                                        }
                                                    },
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                        } else if (onOpenGenrePage != null && genre.name.isNotBlank()) {
                                                            onOpenGenrePage(genre.name)
                                                        } else {
                                                            activeDetail = LibraryDetail.Genre(genre)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat(densityCols - rowGenres.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = sortedGenres,
                                        key = { idx, g -> "genre_${g.name}_$idx" },
                                        contentType = { _, _ -> "genre_row" }
                                    ) { idx, genre ->
                                        val gKey = "gen:${genre.name.trim().lowercase()}"
                                        val isSel = gKey in selectedGroupKeys
                                        GroupRowCard(
                                            title = genre.name.ifBlank { "Unknown genre" },
                                            subtitle = "${genre.trackCount} tracks",
                                            index = idx,
                                            count = sortedGenres.size,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = isSel,
                                            densityStep = densityStep,
                                            leading = { IconBadge(Icons.Rounded.Category, size = if (densityStep == LibraryDensityStep.LIST_LARGE) 64.dp else if (densityStep == LibraryDensityStep.LIST_SMALL) 40.dp else 52.dp) },
                                            onClick = {
                                                if (isSelectionMode) {
                                                    selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                } else if (onOpenGenrePage != null && genre.name.isNotBlank()) {
                                                    onOpenGenrePage(genre.name)
                                                } else {
                                                    activeDetail = LibraryDetail.Genre(genre)
                                                }
                                            },
                                            onLongClick = {
                                                selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                            },
                                            modifier = Modifier.animateItem().sonoraTabEntranceItem(idx)
                                        )
                                    }
                                }
                            }
                            NavTab.FOLDERS -> {
                                if (densityStep.isGrid) {
                                    val chunked = sortedFolders.chunked(densityCols)
                                    itemsIndexed(
                                        items = chunked,
                                        key = { rIdx, row -> "folder_grid_${densityCols}_${row.firstOrNull()?.folderPath ?: rIdx}_$rIdx" },
                                        contentType = { _, _ -> "folder_grid_row" }
                                    ) { rIdx, rowFolders ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .sonoraTabEntranceItem(rIdx),
                                            horizontalArrangement = Arrangement.spacedBy(if (densityCols >= 4) 6.dp else 10.dp)
                                        ) {
                                            rowFolders.forEach { folder ->
                                                val gKey = "fld:${folder.folderPath.trim().lowercase()}"
                                                val isSel = gKey in selectedGroupKeys
                                                LibraryDensityGridCard(
                                                    title = folder.folderName,
                                                    subtitle = "${folder.trackCount} tracks",
                                                    columns = densityCols,
                                                    isHighlighted = isSel,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = isSel,
                                                    artwork = {
                                                        Surface(
                                                            shape = listArtShape,
                                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    Icons.Rounded.Folder,
                                                                    contentDescription = null,
                                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                                    modifier = Modifier.size(if (densityCols >= 4) 24.dp else 36.dp)
                                                                )
                                                            }
                                                        }
                                                    },
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                        } else {
                                                            activeDetail = LibraryDetail.Folder(folder)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat(densityCols - rowFolders.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = sortedFolders,
                                        key = { idx, f -> "folder_${f.folderPath}_$idx" },
                                        contentType = { _, _ -> "folder_row" }
                                    ) { idx, folder ->
                                        val gKey = "fld:${folder.folderPath.trim().lowercase()}"
                                        val isSel = gKey in selectedGroupKeys
                                        GroupRowCard(
                                            title = folder.folderName,
                                            subtitle = "${folder.trackCount} tracks • ${folder.folderPath}",
                                            index = idx,
                                            count = sortedFolders.size,
                                            isSelectionMode = isSelectionMode,
                                            isSelected = isSel,
                                            densityStep = densityStep,
                                            leading = { IconBadge(Icons.Rounded.Folder, size = if (densityStep == LibraryDensityStep.LIST_LARGE) 64.dp else if (densityStep == LibraryDensityStep.LIST_SMALL) 40.dp else 52.dp) },
                                            onClick = {
                                                if (isSelectionMode) {
                                                    selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                                } else {
                                                    activeDetail = LibraryDetail.Folder(folder)
                                                }
                                            },
                                            onLongClick = {
                                                selectedGroupKeys = if (isSel) selectedGroupKeys - gKey else selectedGroupKeys + gKey
                                            },
                                            modifier = Modifier.animateItem().sonoraTabEntranceItem(idx)
                                        )
                                    }
                                }
                            }
                            NavTab.PLAYLISTS -> {
                                item(key = "playlists_system_grid", contentType = "system_grid") {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            SystemPlaylistCard(
                                                title = "Favorites",
                                                count = favCollection.size,
                                                icon = Icons.Rounded.Favorite,
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                onClick = {
                                                    if (onOpenPlaylistScreen != null) {
                                                        onOpenPlaylistScreen(PlaylistDetailTarget.System("favorites", "Favorites"))
                                                    } else {
                                                        activeDetail = LibraryDetail.SystemCollection("favorites", "Favorites", favCollection)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).testTag("playlist_sys_favorites")
                                            )
                                            SystemPlaylistCard(
                                                title = "Most Played",
                                                count = mostPlayedCollection.size,
                                                icon = Icons.Rounded.TrendingUp,
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                onClick = {
                                                    if (onOpenPlaylistScreen != null) {
                                                        onOpenPlaylistScreen(PlaylistDetailTarget.System("most_played", "Most Played"))
                                                    } else {
                                                        activeDetail = LibraryDetail.SystemCollection("most_played", "Most Played", mostPlayedCollection)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).testTag("playlist_sys_most_played")
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            SystemPlaylistCard(
                                                title = "History",
                                                count = historyCollection.size,
                                                icon = Icons.Rounded.History,
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                                onClick = {
                                                    if (onOpenPlaylistScreen != null) {
                                                        onOpenPlaylistScreen(PlaylistDetailTarget.System("history", "History"))
                                                    } else {
                                                        activeDetail = LibraryDetail.SystemCollection("history", "History", historyCollection)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).testTag("playlist_sys_history")
                                            )
                                            SystemPlaylistCard(
                                                title = "Recently Added",
                                                count = recentlyAddedCollection.size,
                                                icon = Icons.Rounded.Schedule,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                onClick = {
                                                    if (onOpenPlaylistScreen != null) {
                                                        onOpenPlaylistScreen(PlaylistDetailTarget.System("recently_added", "Recently Added"))
                                                    } else {
                                                        activeDetail = LibraryDetail.SystemCollection("recently_added", "Recently Added", recentlyAddedCollection)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).testTag("playlist_sys_recently_added")
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Your playlists",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (currentSort.field == SortField.CUSTOM && sortedPlaylists.size > 1) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isReorderUnlocked) MaterialTheme.colorScheme.primaryContainer
                                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    onClick = { viewModel.setPlaylistReorderUnlocked(!isReorderUnlocked) },
                                                    modifier = Modifier.testTag("playlists_reorder_lock_toggle")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isReorderUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                                            contentDescription = if (isReorderUnlocked) "Lock order" else "Unlock to reorder",
                                                            tint = if (isReorderUnlocked) MaterialTheme.colorScheme.onPrimaryContainer
                                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Text(
                                                            text = if (isReorderUnlocked) "Unlocked" else "Locked",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (isReorderUnlocked) MaterialTheme.colorScheme.onPrimaryContainer
                                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (sortedPlaylists.isEmpty()) {
                                    item(key = "playlists_empty_user", contentType = "empty_hint") {
                                        Surface(
                                            shape = RoundedCornerShape(24.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            onClick = { showCreatePlaylistDialog = true },
                                            modifier = Modifier.fillMaxWidth().testTag("playlists_empty_create_card")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                IconBadge(Icons.Rounded.Add)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        "No custom playlists yet",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        color = playlistTitleInk
                                                    )
                                                    Text(
                                                        "Tap to create a manual playlist or use the sparkle icon for a smart one.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = playlistSubtitleInk
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else if (densityStep.isGrid && !canReorderPlaylists) {
                                    val chunked = displayedPlaylists.chunked(densityCols)
                                    itemsIndexed(
                                        items = chunked,
                                        key = { rIdx, row -> "pl_grid_${densityCols}_${row.firstOrNull()?.id ?: rIdx}_$rIdx" },
                                        contentType = { _, _ -> "playlist_grid_row" }
                                    ) { rIdx, rowPlaylists ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .animateItem()
                                                .sonoraTabEntranceItem(rIdx + 1),
                                            horizontalArrangement = Arrangement.spacedBy(if (densityCols >= 4) 6.dp else 10.dp)
                                        ) {
                                            rowPlaylists.forEach { playlist ->
                                                val liveCount = resolvedPlaylistCounts[playlist.id] ?: playlist.trackCount
                                                val coverTracks = playlistCoverTracks[playlist.id].orEmpty()
                                                val customCover = settings.playlistCoverUris[playlist.id]
                                                val plSelKey = "pl:${playlist.id}"
                                                val isPlSel = plSelKey in selectedGroupKeys
                                                LibraryDensityGridCard(
                                                    title = playlist.name,
                                                    subtitle = "${if (playlist.isSmart) "Smart • " else ""}$liveCount ${if (liveCount == 1) "song" else "songs"}",
                                                    columns = densityCols,
                                                    isHighlighted = isPlSel,
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = isPlSel,
                                                    artwork = {
                                                        PlaylistCoverArt(
                                                            coverTracks = coverTracks,
                                                            customCoverPath = customCover,
                                                            contentDescription = playlist.name,
                                                            shape = if (playlist.isSmart) SonoraExpressiveShapes.Cookie7Shape else listArtShape,
                                                            isSmart = playlist.isSmart,
                                                            iconSize = 24.dp,
                                                            maxDecodePx = if (densityCols >= 4) 192 else 320,
                                                            modifier = Modifier.fillMaxWidth().aspectRatio(1f)
                                                        )
                                                    },
                                                    onClick = {
                                                        if (isSelectionMode) {
                                                            selectedGroupKeys = if (isPlSel) selectedGroupKeys - plSelKey else selectedGroupKeys + plSelKey
                                                        } else if (onOpenPlaylistScreen != null) {
                                                            onOpenPlaylistScreen(PlaylistDetailTarget.User(playlist.id))
                                                        } else {
                                                            activeDetail = LibraryDetail.Playlist(playlist)
                                                        }
                                                    },
                                                    onLongClick = {
                                                        selectedGroupKeys = if (isPlSel) selectedGroupKeys - plSelKey else selectedGroupKeys + plSelKey
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                            repeat(densityCols - rowPlaylists.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = displayedPlaylists,
                                        key = { _, p -> "playlist_${p.id}" },
                                        contentType = { _, _ -> "playlist_row" }
                                    ) { idx, playlist ->
                                        val liveCount = resolvedPlaylistCounts[playlist.id] ?: playlist.trackCount
                                        val coverTracks = playlistCoverTracks[playlist.id].orEmpty()
                                        val customCover = settings.playlistCoverUris[playlist.id]
                                        val itemKey = "playlist_${playlist.id}"
                                        val plSelKey = "pl:${playlist.id}"
                                        val isPlSel = plSelKey in selectedGroupKeys
                                        ReorderableItem(playlistReorderState, key = itemKey, enabled = !isSelectionMode) { isDragging ->
                                            GroupRowCard(
                                                title = playlist.name,
                                                subtitle = "${if (playlist.isSmart) "Smart • " else ""}$liveCount ${if (liveCount == 1) "song" else "songs"}",
                                                index = idx,
                                                count = displayedPlaylists.size,
                                                titleWeight = FontWeight.Black,
                                                titleColor = playlistTitleInk,
                                                subtitleColor = playlistSubtitleInk,
                                                isSelectionMode = isSelectionMode,
                                                isSelected = isPlSel,
                                                densityStep = densityStep,
                                                modifier = Modifier.sonoraTabEntranceItem(idx + 1),
                                                leading = {
                                                    PlaylistCoverArt(
                                                        coverTracks = coverTracks,
                                                        customCoverPath = customCover,
                                                        contentDescription = playlist.name,
                                                        shape = if (playlist.isSmart) SonoraExpressiveShapes.Cookie7Shape else listArtShape,
                                                        isSmart = playlist.isSmart,
                                                        iconSize = 24.dp,
                                                        maxDecodePx = 168,
                                                        modifier = Modifier.size(56.dp)
                                                    )
                                                },
                                                trailing = {
                                                    var menuExpanded by remember { mutableStateOf(false) }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (canReorderPlaylists) {
                                                            IconButton(
                                                                onClick = {},
                                                                modifier = Modifier.draggableHandle(
                                                                    onDragStarted = {
                                                                        isDraggingPlaylist = true
                                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    },
                                                                    onDragStopped = {
                                                                        isDraggingPlaylist = false
                                                                        viewModel.setPlaylistOrderIds(localPlaylistsOrder.map { it.id })
                                                                    }
                                                                )
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.DragHandle,
                                                                    contentDescription = "Reorder ${playlist.name}",
                                                                    tint = if (isDragging) MaterialTheme.colorScheme.primary
                                                                    else playlistSubtitleInk
                                                                )
                                                            }
                                                        }
                                                        Box {
                                                            IconButton(
                                                                onClick = { menuExpanded = true },
                                                                modifier = Modifier.testTag("playlist_more_${playlist.id}")
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.MoreVert,
                                                                    contentDescription = "Options for ${playlist.name}",
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                            DropdownMenu(
                                                                expanded = menuExpanded,
                                                                onDismissRequest = { menuExpanded = false }
                                                            ) {
                                                                val tracksForAction = if (playlist.isSmart) {
                                                                    resolvedSmartTracks[playlist.id].orEmpty()
                                                                } else {
                                                                    coverTracks
                                                                }
                                                                DropdownMenuItem(
                                                                    text = { Text("Play") },
                                                                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                                                                    enabled = tracksForAction.isNotEmpty(),
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        onPlayFromList(tracksForAction, 0)
                                                                    }
                                                                )
                                                                DropdownMenuItem(
                                                                    text = { Text("Shuffle play") },
                                                                    leadingIcon = { Icon(Icons.Rounded.Shuffle, null) },
                                                                    enabled = tracksForAction.isNotEmpty(),
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        onPlayFromList(tracksForAction.shuffled(), 0)
                                                                    }
                                                                )
                                                                DropdownMenuItem(
                                                                    text = { Text("Add to queue") },
                                                                    leadingIcon = { Icon(Icons.Rounded.QueueMusic, null) },
                                                                    enabled = tracksForAction.isNotEmpty(),
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        viewModel.addToQueueBatch(tracksForAction)
                                                                    }
                                                                )
                                                                DropdownMenuItem(
                                                                    text = { Text("Open details") },
                                                                    leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) },
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        if (onOpenPlaylistScreen != null) {
                                                                            onOpenPlaylistScreen(PlaylistDetailTarget.User(playlist.id))
                                                                        } else {
                                                                            activeDetail = LibraryDetail.Playlist(playlist)
                                                                        }
                                                                    }
                                                                )
                                                                HorizontalDivider()
                                                                DropdownMenuItem(
                                                                    text = { Text("Rename") },
                                                                    leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        playlistToRename = playlist
                                                                    }
                                                                )
                                                                DropdownMenuItem(
                                                                    text = { Text(if (playlist.isPinned) "Unpin" else "Pin to top") },
                                                                    leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        viewModel.setPlaylistPinned(playlist.id, !playlist.isPinned)
                                                                    }
                                                                )
                                                                if (customCover != null) {
                                                                    DropdownMenuItem(
                                                                        text = { Text("Reset cover to collage") },
                                                                        leadingIcon = { Icon(Icons.Rounded.Restore, null) },
                                                                        onClick = {
                                                                            menuExpanded = false
                                                                            viewModel.setPlaylistCoverUri(playlist.id, null)
                                                                        }
                                                                    )
                                                                }
                                                                DropdownMenuItem(
                                                                    text = { Text("Share tracklist") },
                                                                    leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                                                    enabled = tracksForAction.isNotEmpty(),
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        shareTracks(context, tracksForAction)
                                                                    }
                                                                )
                                                                HorizontalDivider()
                                                                DropdownMenuItem(
                                                                    text = { Text("Delete playlist", color = MaterialTheme.colorScheme.error) },
                                                                    leadingIcon = {
                                                                        Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error)
                                                                    },
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        playlistToDelete = playlist
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    if (isSelectionMode) {
                                                        selectedGroupKeys = if (isPlSel) selectedGroupKeys - plSelKey else selectedGroupKeys + plSelKey
                                                    } else if (onOpenPlaylistScreen != null) {
                                                        onOpenPlaylistScreen(PlaylistDetailTarget.User(playlist.id))
                                                    } else {
                                                        activeDetail = LibraryDetail.Playlist(playlist)
                                                    }
                                                },
                                                onLongClick = {
                                                    selectedGroupKeys = if (isPlSel) selectedGroupKeys - plSelKey else selectedGroupKeys + plSelKey
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            NavTab.HOME, NavTab.CANVAS -> Unit
                        }
                    }

                    SonoraFastScroller(
                        listState = listState,
                        itemCount = scrollerRowCount,
                        labelProvider = scrollerLabelProvider,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 2.dp, bottom = bottomPadding)
                    )
                }
            }
        }

        // Resolve selected tracks across Songs, Liked, Albums, Artists, Genres, Folders, AND Playlists!
        val trackByFp = remember(tracks) { tracks.associateBy { it.fingerprint } }
        val selectableList = if (activeTab == NavTab.LIKED) sortedLiked else sortedTracks
        val selectedTracks = remember(
            activeTab,
            selectedTrackIds,
            selectedGroupKeys,
            selectableList,
            sortedAlbums,
            sortedArtists,
            sortedGenres,
            sortedFolders,
            sortedPlaylists,
            tracks,
            artistIndex,
            settings.multiValueConfig,
            resolvedSmartTracks,
            allPlaylistRefs,
            trackByFp
        ) {
            when (activeTab) {
                NavTab.SONGS, NavTab.LIKED -> selectableList.filter { it.id in selectedTrackIds }
                NavTab.ALBUMS -> {
                    val result = ArrayList<TrackEntity>()
                    val seen = HashSet<Long>()
                    val selectedAlbs = sortedAlbums.filter { "alb:${it.albumId ?: -1L}:${it.album.trim().lowercase()}" in selectedGroupKeys }
                    val albIds = selectedAlbs.mapNotNull { it.albumId }.toHashSet()
                    val albNames = selectedAlbs.map { it.album.trim().lowercase() }.toHashSet()
                    for (t in tracks) {
                        val matchId = t.albumId != null && t.albumId in albIds
                        val matchName = t.album.trim().lowercase() in albNames
                        if ((matchId || matchName) && seen.add(t.id)) result.add(t)
                    }
                    result
                }
                NavTab.ARTISTS -> {
                    val result = ArrayList<TrackEntity>()
                    val seen = HashSet<Long>()
                    for (a in sortedArtists) {
                        val cleanName = a.name.takeIf { it.isNotBlank() && !it.all(Char::isDigit) } ?: "Unknown artist"
                        if ("art:${cleanName.lowercase()}" !in selectedGroupKeys) continue
                        val list = artistIndex.lookup(cleanName, settings.multiValueConfig)?.tracks
                            ?: tracks.filter {
                                MultiValueSplitter.split(it.artist, settings.multiValueConfig)
                                    .any { part -> part.equals(cleanName, ignoreCase = true) }
                            }
                        for (t in list) if (seen.add(t.id)) result.add(t)
                    }
                    result
                }
                NavTab.GENRES -> {
                    val result = ArrayList<TrackEntity>()
                    val seen = HashSet<Long>()
                    for (g in sortedGenres) {
                        if ("gen:${g.name.trim().lowercase()}" !in selectedGroupKeys) continue
                        val list = artistIndex.lookupGenre(g.name, settings.multiValueConfig)
                            ?: tracks.filter {
                                MultiValueSplitter.split(it.genre, settings.multiValueConfig)
                                    .any { part -> part.equals(g.name.trim(), ignoreCase = true) }
                            }
                        for (t in list) if (seen.add(t.id)) result.add(t)
                    }
                    result
                }
                NavTab.FOLDERS -> {
                    val folderSet = sortedFolders
                        .filter { "fld:${it.folderPath.trim().lowercase()}" in selectedGroupKeys }
                        .map { it.folderPath.trim().lowercase() }
                        .toHashSet()
                    tracks.filter { it.folderPath.trim().lowercase() in folderSet }
                }
                NavTab.PLAYLISTS -> {
                    val refsByPl = allPlaylistRefs.groupBy { it.playlistId }
                    val result = ArrayList<TrackEntity>()
                    val seen = HashSet<Long>()
                    for (pl in sortedPlaylists) {
                        if ("pl:${pl.id}" !in selectedGroupKeys) continue
                        val list = if (pl.isSmart) {
                            resolvedSmartTracks[pl.id].orEmpty()
                        } else {
                            refsByPl[pl.id].orEmpty().sortedBy { it.position }.mapNotNull { trackByFp[it.fingerprint] }
                        }
                        for (t in list) if (seen.add(t.id)) result.add(t)
                    }
                    result
                }
                NavTab.HOME, NavTab.CANVAS -> emptyList()
            }
        }
        val selectedUiCount = if (isGroupTab) selectedGroupKeys.size else selectedTracks.size
        val totalUiCount = when (activeTab) {
            NavTab.ALBUMS -> sortedAlbums.size
            NavTab.ARTISTS -> sortedArtists.size
            NavTab.GENRES -> sortedGenres.size
            NavTab.FOLDERS -> sortedFolders.size
            NavTab.PLAYLISTS -> sortedPlaylists.size
            else -> selectableList.size
        }
        val clearSelection: () -> Unit = {
            selectedTrackIds = emptySet()
            selectedGroupKeys = emptySet()
        }
        val fabVisibleByScroll = rememberFabVisibleOnScroll(listState, fabConfig)
        if (!isSelectionMode && (activeTab == NavTab.SONGS || activeTab == NavTab.LIKED) && selectableList.isNotEmpty()) {
            SonoraListFab(
                visibleByScroll = fabVisibleByScroll,
                config = fabConfig,
                availableActions = buildSet {
                    add(ListFabAction.PLAY_ALL)
                    add(ListFabAction.SHUFFLE_ALL)
                    add(ListFabAction.SURPRISE_ME)
                    add(ListFabAction.GO_TO_CURRENT)
                    if (listMemory != null) add(ListFabAction.RESUME_LIST)
                    if (activeTab == NavTab.SONGS) add(ListFabAction.PLAY_FAVORITES)
                    add(ListFabAction.SEARCH_IN_LIST)
                    add(ListFabAction.SCROLL_TOP)
                    add(ListFabAction.SCROLL_BOTTOM)
                },
                onAction = { action ->
                    when (action) {
                        ListFabAction.PLAY_ALL -> viewModel.playFromList(selectableList, 0, contextKey = sortListKey)
                        ListFabAction.SHUFFLE_ALL -> viewModel.playFromList(selectableList.shuffled(), 0, contextKey = sortListKey)
                        ListFabAction.SURPRISE_ME -> {
                            val idx = pickWeightedSurpriseIndex(selectableList, personalStatesByFp)
                            if (idx >= 0) viewModel.playFromList(selectableList, idx, contextKey = sortListKey)
                        }
                        ListFabAction.GO_TO_CURRENT -> {
                            val idx = selectableList.indexOfFirst { it.id == currentTrackId }
                            if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                        }
                        ListFabAction.RESUME_LIST -> {
                            val mem = listMemory
                            if (mem != null) {
                                val idx = selectableList.indexOfFirst { it.fingerprint == mem.songFingerprint }
                                if (idx >= 0) viewModel.playFromList(selectableList, idx, contextKey = sortListKey, startPositionMs = mem.positionMs)
                            }
                        }
                        ListFabAction.PLAY_FAVORITES -> {
                            val favs = selectableList.filter { it.fingerprint in favoriteFps }
                            if (favs.isNotEmpty()) viewModel.playFromList(favs, 0, contextKey = SortListKeys.LIKED)
                        }
                        ListFabAction.SEARCH_IN_LIST -> inlineSearchOpen = !inlineSearchOpen
                        ListFabAction.SCROLL_TOP -> scope.launch { listState.animateScrollToItem(0) }
                        ListFabAction.SCROLL_BOTTOM -> scope.launch { listState.animateScrollToItem(selectableList.lastIndex) }
                        else -> Unit
                    }
                },
                modifier = Modifier
                    .align(if (fabConfig.side == FabSide.END) Alignment.BottomEnd else Alignment.BottomStart)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = bottomPadding + 8.dp)
            )
        }

        val allFavSelected = selectedTracks.isNotEmpty() && selectedTracks.all { it.fingerprint in favoriteFps }
        SonoraSelectionActionBar(
            selectedCount = selectedUiCount,
            totalCount = totalUiCount,
            onClear = clearSelection,
            onSelectAll = {
                when (activeTab) {
                    NavTab.ALBUMS -> selectedGroupKeys = sortedAlbums.mapTo(HashSet()) { "alb:${it.albumId ?: -1L}:${it.album.trim().lowercase()}" }
                    NavTab.ARTISTS -> selectedGroupKeys = sortedArtists.mapTo(HashSet()) { a ->
                        val clean = a.name.takeIf { it.isNotBlank() && !it.all(Char::isDigit) } ?: "Unknown artist"
                        "art:${clean.lowercase()}"
                    }
                    NavTab.GENRES -> selectedGroupKeys = sortedGenres.mapTo(HashSet()) { "gen:${it.name.trim().lowercase()}" }
                    NavTab.FOLDERS -> selectedGroupKeys = sortedFolders.mapTo(HashSet()) { "fld:${it.folderPath.trim().lowercase()}" }
                    NavTab.PLAYLISTS -> selectedGroupKeys = sortedPlaylists.mapTo(HashSet()) { "pl:${it.id}" }
                    else -> selectedTrackIds = selectableList.mapTo(HashSet()) { it.id }
                }
            },
            onPlayNow = {
                if (selectedTracks.isNotEmpty()) {
                    viewModel.playFromList(selectedTracks, 0, contextKey = sortListKey)
                    clearSelection()
                }
            },
            onPlayNext = {
                if (selectedTracks.isNotEmpty()) viewModel.playNextBatch(selectedTracks)
                clearSelection()
            },
            onAddToQueue = {
                if (selectedTracks.isNotEmpty()) viewModel.addToQueueBatch(selectedTracks)
                clearSelection()
            },
            onAddToPlaylist = if (selectedTracks.isNotEmpty() || isGroupTab) { { showAddToPlaylistSheet = true } } else null,
            onAddToCanvas = if (selectedTracks.isNotEmpty()) {
                val canvasActions = com.example.core.ui.LocalSonoraCanvasActions.current
                {
                    canvasActions.addItems(
                        selectedTracks.map { t ->
                            com.example.core.ui.CanvasAddRequest(
                                type = com.example.core.library.data.db.CanvasItemType.SONG,
                                stableRef = t.fingerprint,
                                title = t.title.ifBlank { t.displayName },
                                subtitle = t.artist.ifBlank { "Unknown artist" },
                                artUri = t.contentUri,
                                artFilePath = t.filePath,
                                artAlbumId = t.albumId
                            )
                        }
                    )
                    clearSelection()
                }
            } else null,
            onToggleFavorite = if (selectedTracks.isNotEmpty()) {
                {
                    viewModel.hub.setFavoriteBatch(selectedTracks.map { it.fingerprint }, !allFavSelected)
                    clearSelection()
                }
            } else null,
            favoriteLabel = if (allFavSelected) "Unfavorite" else "Favorite",
            isAllFavorited = allFavSelected,
            onEditTags = if (selectedTracks.isNotEmpty()) {
                {
                    val chosen = selectedTracks
                    clearSelection()
                    onOpenTagEditor(chosen)
                }
            } else null,
            onShare = {
                if (selectedTracks.isNotEmpty()) shareTracks(context, selectedTracks)
                clearSelection()
            },
            onRemove = when (activeTab) {
                NavTab.LIKED -> { { showConfirmUnlike = true } }
                NavTab.PLAYLISTS -> {
                    {
                        val idsToDelete = sortedPlaylists.filter { "pl:${it.id}" in selectedGroupKeys }.map { it.id }
                        idsToDelete.forEach { onDeletePlaylist(it) }
                        clearSelection()
                    }
                }
                else -> null
            },
            removeLabel = if (activeTab == NavTab.PLAYLISTS) "Delete" else "Unlike",
            onInvertSelection = {
                when (activeTab) {
                    NavTab.ALBUMS -> {
                        val all = sortedAlbums.mapTo(HashSet()) { "alb:${it.albumId ?: -1L}:${it.album.trim().lowercase()}" }
                        selectedGroupKeys = all - selectedGroupKeys
                    }
                    NavTab.ARTISTS -> {
                        val all = sortedArtists.mapTo(HashSet()) { a ->
                            val clean = a.name.takeIf { it.isNotBlank() && !it.all(Char::isDigit) } ?: "Unknown artist"
                            "art:${clean.lowercase()}"
                        }
                        selectedGroupKeys = all - selectedGroupKeys
                    }
                    NavTab.GENRES -> {
                        val all = sortedGenres.mapTo(HashSet()) { "gen:${it.name.trim().lowercase()}" }
                        selectedGroupKeys = all - selectedGroupKeys
                    }
                    NavTab.FOLDERS -> {
                        val all = sortedFolders.mapTo(HashSet()) { "fld:${it.folderPath.trim().lowercase()}" }
                        selectedGroupKeys = all - selectedGroupKeys
                    }
                    NavTab.PLAYLISTS -> {
                        val all = sortedPlaylists.mapTo(HashSet()) { "pl:${it.id}" }
                        selectedGroupKeys = all - selectedGroupKeys
                    }
                    else -> {
                        val all = selectableList.mapTo(HashSet()) { it.id }
                        selectedTrackIds = all - selectedTrackIds
                    }
                }
            },
            onRateSelected = if (selectedTracks.isNotEmpty()) { { showBatchRateDialog = true } } else null,
            onMergePlaylists = if (activeTab == NavTab.PLAYLISTS && selectedGroupKeys.size >= 2) {
                { showMergePlaylistsDialog = true }
            } else null,
            onShowInfo = if (selectedTracks.isNotEmpty()) { { showSelectionInfoDialog = true } } else null,
            onDeleteFromDevice = if (!isGroupTab && selectedTracks.isNotEmpty()) {
                { deleteRequester(selectedTracks) }
            } else null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (bottomPadding - 8.dp).coerceAtLeast(16.dp))
        )
    }

    if (showBatchRateDialog) {
        val chosen = (if (activeTab == NavTab.LIKED) sortedLiked else sortedTracks).filter { it.id in selectedTrackIds }
        val fallback = if (chosen.isNotEmpty()) chosen else tracks.filter { it.id in selectedTrackIds }
        if (fallback.isNotEmpty()) {
            SonoraBatchRateDialog(
                songCount = fallback.size,
                onApplyHalfStars = { hs ->
                    viewModel.setRatingHalfStarsBatch(fallback.map { it.fingerprint }, hs)
                    selectedTrackIds = emptySet()
                    selectedGroupKeys = emptySet()
                },
                onDismiss = { showBatchRateDialog = false }
            )
        } else showBatchRateDialog = false
    }

    if (showSelectionInfoDialog) {
        val chosen = (if (activeTab == NavTab.LIKED) sortedLiked else sortedTracks).filter { it.id in selectedTrackIds }
        SonoraSelectionInfoDialog(
            tracks = chosen,
            onDismiss = { showSelectionInfoDialog = false }
        )
    }

    if (showMergePlaylistsDialog) {
        var mergedName by remember { mutableStateOf("Merged Playlist") }
        AlertDialog(
            onDismissRequest = { showMergePlaylistsDialog = false },
            title = { Text("Merge ${selectedGroupKeys.size} playlists") },
            text = {
                OutlinedTextField(
                    value = mergedName,
                    onValueChange = { mergedName = it },
                    label = { Text("New playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = mergedName.isNotBlank(),
                    onClick = {
                        val refsByPl = allPlaylistRefs.groupBy { it.playlistId }
                        val mergedTracks = buildList {
                            for (pl in sortedPlaylists) {
                                if ("pl:${pl.id}" !in selectedGroupKeys) continue
                                if (pl.isSmart) addAll(resolvedSmartTracks[pl.id].orEmpty())
                                else addAll(refsByPl[pl.id].orEmpty().sortedBy { it.position }.mapNotNull { trackByFp[it.fingerprint] })
                            }
                        }
                        viewModel.mergePlaylistsIntoNew(mergedName, mergedTracks)
                        showMergePlaylistsDialog = false
                        selectedGroupKeys = emptySet()
                    }
                ) { Text("Merge") }
            },
            dismissButton = {
                TextButton(onClick = { showMergePlaylistsDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showAddToPlaylistSheet) {
        val trackByFpSheet = remember(tracks) { tracks.associateBy { it.fingerprint } }
        val chosen = when (activeTab) {
            NavTab.SONGS, NavTab.LIKED -> (if (activeTab == NavTab.LIKED) sortedLiked else sortedTracks).filter { it.id in selectedTrackIds }
            NavTab.ALBUMS -> {
                val selectedAlbs = sortedAlbums.filter { "alb:${it.albumId ?: -1L}:${it.album.trim().lowercase()}" in selectedGroupKeys }
                val albIds = selectedAlbs.mapNotNull { it.albumId }.toHashSet()
                val albNames = selectedAlbs.map { it.album.trim().lowercase() }.toHashSet()
                tracks.filter { (it.albumId != null && it.albumId in albIds) || it.album.trim().lowercase() in albNames }
            }
            NavTab.ARTISTS -> {
                val seen = HashSet<Long>()
                buildList {
                    for (a in sortedArtists) {
                        val cleanName = a.name.takeIf { it.isNotBlank() && !it.all(Char::isDigit) } ?: "Unknown artist"
                        if ("art:${cleanName.lowercase()}" !in selectedGroupKeys) continue
                        val list = artistIndex.lookup(cleanName, settings.multiValueConfig)?.tracks.orEmpty()
                        for (t in list) if (seen.add(t.id)) add(t)
                    }
                }
            }
            NavTab.GENRES -> {
                val seen = HashSet<Long>()
                buildList {
                    for (g in sortedGenres) {
                        if ("gen:${g.name.trim().lowercase()}" !in selectedGroupKeys) continue
                        val list = artistIndex.lookupGenre(g.name, settings.multiValueConfig).orEmpty()
                        for (t in list) if (seen.add(t.id)) add(t)
                    }
                }
            }
            NavTab.FOLDERS -> {
                val folderSet = sortedFolders
                    .filter { "fld:${it.folderPath.trim().lowercase()}" in selectedGroupKeys }
                    .map { it.folderPath.trim().lowercase() }
                    .toHashSet()
                tracks.filter { it.folderPath.trim().lowercase() in folderSet }
            }
            NavTab.PLAYLISTS -> {
                val refsByPl = allPlaylistRefs.groupBy { it.playlistId }
                val seen = HashSet<Long>()
                buildList {
                    for (pl in sortedPlaylists) {
                        if ("pl:${pl.id}" !in selectedGroupKeys) continue
                        val list = if (pl.isSmart) resolvedSmartTracks[pl.id].orEmpty()
                        else refsByPl[pl.id].orEmpty().sortedBy { it.position }.mapNotNull { trackByFpSheet[it.fingerprint] }
                        for (t in list) if (seen.add(t.id)) add(t)
                    }
                }
            }
            NavTab.HOME, NavTab.CANVAS -> emptyList()
        }
        AddToPlaylistSheet(
            playlists = playlists,
            songCount = chosen.size,
            onPickPlaylist = { plId ->
                if (chosen.isNotEmpty()) viewModel.hub.addTracksToPlaylist(plId, chosen)
                selectedTrackIds = emptySet()
                selectedGroupKeys = emptySet()
            },
            onCreateAndAdd = { newName ->
                if (chosen.isNotEmpty()) viewModel.hub.createPlaylistAndAddTracks(newName, chosen)
                selectedTrackIds = emptySet()
                selectedGroupKeys = emptySet()
            },
            onDismiss = { showAddToPlaylistSheet = false }
        )
    }

    playlistToRename?.let { target ->
        var nameInput by remember(target) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { playlistToRename = null },
            title = { Text("Rename playlist") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_playlist_input")
                )
            },
            confirmButton = {
                Button(
                    enabled = nameInput.isNotBlank(),
                    onClick = {
                        viewModel.renamePlaylist(target.id, nameInput)
                        playlistToRename = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { playlistToRename = null }) { Text("Cancel") }
            }
        )
    }

    playlistToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = { Text("Delete playlist?") },
            text = { Text("“${target.name}” will be removed. Your songs and personal tags will stay safe.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    onClick = {
                        onDeletePlaylist(target.id)
                        playlistToDelete = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showConfirmUnlike) {
        val chosen = sortedLiked.filter { it.id in selectedTrackIds }
        ConfirmRemoveSongsDialog(
            title = "Remove from Liked?",
            message = "Remove ${chosen.size} selected ${if (chosen.size == 1) "song" else "songs"} from Liked?",
            confirmLabel = "Remove",
            onConfirm = {
                viewModel.hub.setFavoriteBatch(chosen.map { it.fingerprint }, false)
                selectedTrackIds = emptySet()
            },
            onDismiss = { showConfirmUnlike = false }
        )
    }

    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_playlist_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreatePlaylist(name.trim())
                            showCreatePlaylistDialog = false
                        }
                    },
                    modifier = Modifier.testTag("create_playlist_confirm")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }

    activeDetail?.let { detail ->
        LibraryDetailModal(
            detail = detail,
            allTracks = tracks,
            playlists = playlists,
            favoriteFps = favoriteFps,
            artistIndex = artistIndex,
            settings = settings,
            viewModel = viewModel,
            currentTrackId = currentTrackId,
            onPlayFromList = onPlayFromList,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onOpenTagEditor = onOpenTagEditor,
            onSetSort = onSetSort,
            onDismiss = { activeDetail = null }
        )
    }
}

@Composable
private fun IconBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, size: Dp = 52.dp) {
    Surface(
        shape = SonoraExpressiveShapes.Cookie7Shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size((size.value * 0.46f).dp.coerceIn(18.dp, 28.dp))
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryDensityGridCard(
    title: String,
    subtitle: String,
    columns: Int,
    artwork: @Composable () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isHighlighted: Boolean = false,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    val compact = columns >= 4
    Surface(
        shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
        color = if (isHighlighted) cs.secondaryContainer else cs.surfaceContainerLow,
        border = if (isSelected) BorderStroke(1.5.dp, cs.primary) else null,
        modifier = modifier
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { action ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        action()
                    }
                }
            )
    ) {
        Column(
            modifier = Modifier.padding(if (compact) 4.dp else 8.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                artwork()
                if (isSelected || isSelectionMode) {
                    Surface(
                        shape = CircleShape,
                        color = if (isSelected) cs.primary else cs.surfaceContainerHighest.copy(alpha = 0.85f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(20.dp)
                    ) {
                        if (isSelected) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = cs.onPrimary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
            Text(
                text = title,
                style = when {
                    compact -> MaterialTheme.typography.labelSmall
                    columns == 3 -> MaterialTheme.typography.labelMedium
                    else -> MaterialTheme.typography.titleSmall
                },
                fontWeight = FontWeight.SemiBold,
                color = if (isHighlighted) cs.onSecondaryContainer else cs.onSurface,
                maxLines = if (compact) 1 else 2,
                overflow = TextOverflow.Ellipsis
            )
            // GRID_4 intentionally shows artwork + single-line title only.
            if (!compact && subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isHighlighted) cs.onSecondaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupRowCard(
    title: String,
    subtitle: String,
    index: Int,
    count: Int,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    titleWeight: FontWeight? = null,
    titleColor: androidx.compose.ui.graphics.Color? = null,
    subtitleColor: androidx.compose.ui.graphics.Color? = null,
    densityStep: LibraryDensityStep = LibraryDensityStep.LIST_MEDIUM,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    val shape = segmentedCardShape(index, count, outerCorner = 24.dp, innerCorner = 8.dp)
    val minHeight = when (densityStep) {
        LibraryDensityStep.LIST_LARGE -> 88.dp
        LibraryDensityStep.LIST_SMALL -> 54.dp
        else -> 72.dp
    }
    val vertPad = when (densityStep) {
        LibraryDensityStep.LIST_LARGE -> 10.dp
        LibraryDensityStep.LIST_SMALL -> 5.dp
        else -> 8.dp
    }
    Surface(
        shape = shape,
        color = if (isSelected) cs.secondaryContainer else cs.surfaceContainerLow,
        border = if (isSelected) BorderStroke(1.5.dp, cs.primary) else null,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick?.let { action ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        action()
                    }
                }
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (densityStep == LibraryDensityStep.LIST_SMALL) 10.dp else 12.dp, vertical = vertPad),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (densityStep == LibraryDensityStep.LIST_SMALL) 10.dp else 12.dp)
        ) {
            Box {
                leading()
                if (isSelected) {
                    Surface(
                        shape = CircleShape,
                        color = cs.primary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = cs.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (densityStep == LibraryDensityStep.LIST_SMALL) 1.dp else 2.dp)) {
                Text(
                    text = title,
                    style = (if (densityStep == LibraryDensityStep.LIST_LARGE) MaterialTheme.typography.titleLarge else if (densityStep == LibraryDensityStep.LIST_SMALL) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleMedium).let { base ->
                        if (titleWeight != null) base.copy(fontWeight = titleWeight) else base
                    },
                    color = if (isSelected) cs.onSecondaryContainer else (titleColor ?: cs.onSurface),
                    maxLines = if (densityStep == LibraryDensityStep.LIST_SMALL) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = if (densityStep == LibraryDensityStep.LIST_SMALL) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
                    color = if (isSelected) cs.onSecondaryContainer.copy(alpha = 0.8f) else (subtitleColor ?: cs.onSurfaceVariant),
                    maxLines = if (densityStep == LibraryDensityStep.LIST_SMALL) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!isSelectionMode) {
                trailing?.invoke()
            } else {
                Surface(
                    shape = CircleShape,
                    color = if (isSelected) cs.primary else cs.surfaceContainerHighest,
                    modifier = Modifier.size(24.dp)
                ) {
                    if (isSelected) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = cs.onPrimary,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryDetailModal(
    detail: LibraryDetail,
    allTracks: List<TrackEntity>,
    playlists: List<PlaylistSummary>,
    favoriteFps: Set<String>,
    artistIndex: ArtistIndex,
    settings: SonoraSettings,
    viewModel: SonoraViewModel,
    currentTrackId: Long?,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onOpenTagEditor: (List<TrackEntity>) -> Unit,
    onSetSort: (String, ListSortOption) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    var selectedIds by remember(detail) { mutableStateOf<Set<Long>>(emptySet()) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showConfirmRemove by remember { mutableStateOf(false) }
    val isSelectionMode = selectedIds.isNotEmpty()

    val (title, listKey, baseTracks, playlistId) = when (detail) {
        is LibraryDetail.Album -> DetailData(
            detail.summary.album.ifBlank { "Unknown album" },
            SortListKeys.album(detail.summary.album),
            remember(allTracks, detail) { allTracks.filter { it.album.trim().equals(detail.summary.album.trim(), ignoreCase = true) } },
            null
        )
        is LibraryDetail.Artist -> DetailData(
            detail.summary.name.takeIf { it.isNotBlank() && !it.all(Char::isDigit) } ?: "Unknown artist",
            SortListKeys.artist(detail.summary.name),
            remember(artistIndex, detail, settings.multiValueConfig) {
                artistIndex.lookup(detail.summary.name, settings.multiValueConfig)?.tracks.orEmpty()
            },
            null
        )
        is LibraryDetail.Genre -> DetailData(
            detail.summary.name.ifBlank { "Unknown genre" },
            SortListKeys.genre(detail.summary.name),
            remember(allTracks, detail, settings.multiValueConfig) {
                val needle = detail.summary.name.trim().lowercase()
                allTracks.filter { t ->
                    MultiValueSplitter.split(t.genre, settings.multiValueConfig).any { it.lowercase() == needle } ||
                        t.genre.trim().lowercase() == needle
                }
            },
            null
        )
        is LibraryDetail.Folder -> DetailData(
            detail.summary.folderName,
            SortListKeys.folder(detail.summary.folderPath),
            remember(allTracks, detail) { allTracks.filter { it.folderPath == detail.summary.folderPath } },
            null
        )
        is LibraryDetail.Playlist -> {
            val smartTracksMap by viewModel.resolvedSmartPlaylistTracks.collectAsStateWithLifecycle()
            val refs by viewModel.hub.observePlaylistTrackRefs(detail.summary.id)
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val ordered = if (detail.summary.isSmart) {
                smartTracksMap[detail.summary.id].orEmpty()
            } else {
                remember(refs, allTracks) {
                    val byFp = allTracks.associateBy { it.fingerprint }
                    refs.sortedBy { it.position }.mapNotNull { byFp[it.fingerprint] }
                }
            }
            DetailData(detail.summary.name, SortListKeys.playlist(detail.summary.id), ordered, if (detail.summary.isSmart) null else detail.summary.id)
        }
        is LibraryDetail.SystemCollection -> DetailData(
            title = detail.title,
            listKey = SortListKeys.systemCollection(detail.id),
            tracks = detail.tracks,
            playlistId = null
        )
    }

    val sortOption = settings.sortOptionFor(listKey)
    val personalStatesByFp = LocalPersonalStatesByFp.current
    val customOrderKeys by remember(listKey, playlistId) {
        if (playlistId == null) viewModel.observeCustomOrder(listKey)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val displayTracks = remember(baseTracks, sortOption, personalStatesByFp, customOrderKeys) {
        SonoraSorter.sortTracks(baseTracks, sortOption, personalStatesByFp, customOrderKeys)
    }
    val isCustomOrder = sortOption.field == SortField.CUSTOM
    val canReorder = isCustomOrder && settings.playlistReorderUnlocked && displayTracks.size > 1 && !isSelectionMode
    val lazyListState = rememberLazyListState()
    var localDetailTracks by remember(listKey) { mutableStateOf(displayTracks) }
    var isDraggingDetail by remember(listKey) { mutableStateOf(false) }
    LaunchedEffect(displayTracks, isDraggingDetail) {
        if (!isDraggingDetail) localDetailTracks = displayTracks
    }
    val shownDetailTracks = if (canReorder) localDetailTracks else displayTracks
    val tokens = SonoraTheme.tokens
    val detailTitleInk = remember(tokens.accentSeedColor, tokens.flatBackgroundColor, tokens.isDark) {
        com.example.core.designsystem.SonoraColorEngine.playlistTitleColor(
            accent = tokens.accentSeedColor,
            background = tokens.flatBackgroundColor,
            isDark = tokens.isDark
        )
    }
    val detailSubtitleInk = remember(tokens.accentSeedColor, tokens.flatBackgroundColor, tokens.isDark) {
        com.example.core.designsystem.SonoraColorEngine.playlistSubtitleColor(
            accent = tokens.accentSeedColor,
            background = tokens.flatBackgroundColor,
            isDark = tokens.isDark
        )
    }
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        if (canReorder) {
            val fromIdx = localDetailTracks.indexOfFirst { "${listKey}_${it.id}_${it.fingerprint.take(10)}" == from.key }
            val toIdx = localDetailTracks.indexOfFirst { "${listKey}_${it.id}_${it.fingerprint.take(10)}" == to.key }
            if (fromIdx in localDetailTracks.indices && toIdx in localDetailTracks.indices && fromIdx != toIdx) {
                localDetailTracks = localDetailTracks.toMutableList().apply {
                    add(toIdx, removeAt(fromIdx))
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = detailTitleInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${shownDetailTracks.size} tracks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = detailSubtitleInk
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isCustomOrder) {
                        IconButton(
                            onClick = { viewModel.setPlaylistReorderUnlocked(!settings.playlistReorderUnlocked) },
                            modifier = Modifier.testTag("detail_reorder_lock_toggle")
                        ) {
                            Icon(
                                imageVector = if (settings.playlistReorderUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = if (settings.playlistReorderUnlocked) "Lock custom order" else "Unlock to drag reorder",
                                tint = if (settings.playlistReorderUnlocked) MaterialTheme.colorScheme.primary else detailSubtitleInk
                            )
                        }
                    }
                    SonoraSortPill(
                        listKey = listKey,
                        currentOption = sortOption,
                        onSelectOption = { onSetSort(listKey, it) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { if (shownDetailTracks.isNotEmpty()) onPlayFromList(shownDetailTracks, 0) },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play")
                }
                FilledTonalButton(
                    onClick = { if (shownDetailTracks.isNotEmpty()) onPlayFromList(shownDetailTracks.shuffled(), 0) },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                state = lazyListState,
                modifier = Modifier.sonoraListEdgeFade(
                    listState = lazyListState,
                    topFadeHeight = 20.dp,
                    bottomFadeHeight = 40.dp
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(
                    items = shownDetailTracks,
                    key = { _, t -> "${listKey}_${t.id}_${t.fingerprint.take(10)}" }
                ) { idx, track ->
                    val stableKey = "${listKey}_${track.id}_${track.fingerprint.take(10)}"
                    val isMostPlayedDetail = detail is LibraryDetail.SystemCollection && detail.id == "most_played"
                    val playCountDetail = if (isMostPlayedDetail) personalStatesByFp[track.fingerprint]?.playCount ?: 0 else 0
                    if (canReorder) {
                        ReorderableItem(reorderState, key = stableKey) { isDragging ->
                            SonoraTrackRow(
                                track = track,
                                index = idx,
                                count = shownDetailTracks.size,
                                isPlaying = isDragging || track.id == currentTrackId,
                                isFavorite = track.fingerprint in favoriteFps,
                                suppressPlayCountBadge = isMostPlayedDetail,
                                enableSwipe = false,
                                outsideTrailingSlot = if (isMostPlayedDetail) ({ MostPlayedCountBadge(playCountDetail) }) else null,
                                onClick = { onPlayFromList(shownDetailTracks, idx) },
                                leadingSlot = {
                                    IconButton(
                                        onClick = {},
                                        modifier = Modifier.draggableHandle(
                                            onDragStarted = {
                                                isDraggingDetail = true
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDragStopped = {
                                                isDraggingDetail = false
                                                val orderedFps = localDetailTracks.map { it.fingerprint }
                                                if (playlistId != null) {
                                                    viewModel.hub.reorderPlaylistTracks(playlistId, orderedFps)
                                                } else {
                                                    viewModel.saveCustomOrder(listKey, orderedFps)
                                                }
                                            }
                                        )
                                    ) {
                                        Icon(
                                            Icons.Rounded.DragHandle,
                                            contentDescription = "Reorder track",
                                            tint = if (isDragging) MaterialTheme.colorScheme.onPrimaryContainer else detailSubtitleInk
                                        )
                                    }
                                },
                                trailingSlot = {
                                    Text(
                                        formatDuration(track.durationMs),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isDragging) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else detailSubtitleInk,
                                        modifier = Modifier.padding(end = 8.dp)
                                    )
                                }
                            )
                        }
                    } else {
                        val isSel = track.id in selectedIds
                        SonoraTrackRow(
                            track = track,
                            index = idx,
                            count = displayTracks.size,
                            isPlaying = track.id == currentTrackId,
                            isFavorite = track.fingerprint in favoriteFps,
                            isSelectionMode = isSelectionMode,
                            isSelected = isSel,
                            suppressPlayCountBadge = isMostPlayedDetail,
                            swipeContextList = displayTracks,
                            outsideTrailingSlot = if (isMostPlayedDetail) ({ MostPlayedCountBadge(playCountDetail) }) else null,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedIds = if (isSel) selectedIds - track.id else selectedIds + track.id
                                } else {
                                    onPlayFromList(displayTracks, idx)
                                }
                            },
                            onLongClick = {
                                selectedIds = if (isSel) selectedIds - track.id else selectedIds + track.id
                            },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onEditTags = { onDismiss(); onOpenTagEditor(listOf(track)) },
                            onToggleFavorite = {
                                viewModel.hub.setFavorite(track.fingerprint, track.fingerprint !in favoriteFps)
                            }
                        )
                    }
                }
            }

            // Floating multi-select bar inside playlist/system/album/folder detail sheets
            val chosen = remember(selectedIds, displayTracks) { displayTracks.filter { it.id in selectedIds } }
            val allFav = chosen.isNotEmpty() && chosen.all { it.fingerprint in favoriteFps }
            SonoraSelectionActionBar(
                selectedCount = chosen.size,
                totalCount = displayTracks.size,
                onClear = { selectedIds = emptySet() },
                onSelectAll = { selectedIds = displayTracks.mapTo(HashSet()) { it.id } },
                onPlayNow = {
                    if (chosen.isNotEmpty()) {
                        onPlayFromList(chosen, 0)
                        selectedIds = emptySet()
                    }
                },
                onPlayNext = {
                    viewModel.playNextBatch(chosen)
                    selectedIds = emptySet()
                },
                onAddToQueue = {
                    viewModel.addToQueueBatch(chosen)
                    selectedIds = emptySet()
                },
                onAddToPlaylist = { showAddToPlaylist = true },
                onToggleFavorite = {
                    viewModel.hub.setFavoriteBatch(chosen.map { it.fingerprint }, !allFav)
                    selectedIds = emptySet()
                },
                favoriteLabel = if (allFav) "Unfavorite" else "Favorite",
                isAllFavorited = allFav,
                onEditTags = {
                    val list = chosen
                    selectedIds = emptySet()
                    onDismiss()
                    onOpenTagEditor(list)
                },
                onShare = {
                    shareTracks(context, chosen)
                    selectedIds = emptySet()
                },
                onRemove = if (playlistId != null) { { showConfirmRemove = true } } else null,
                removeLabel = "Remove",
                useRootOverlay = false,
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }

    if (showAddToPlaylist) {
        val chosen = displayTracks.filter { it.id in selectedIds }
        AddToPlaylistSheet(
            playlists = playlists,
            songCount = chosen.size,
            onPickPlaylist = { plId ->
                viewModel.hub.addTracksToPlaylist(plId, chosen)
                selectedIds = emptySet()
            },
            onCreateAndAdd = { newName ->
                viewModel.hub.createPlaylistAndAddTracks(newName, chosen)
                selectedIds = emptySet()
            },
            onDismiss = { showAddToPlaylist = false }
        )
    }

    if (showConfirmRemove && playlistId != null) {
        val chosen = displayTracks.filter { it.id in selectedIds }
        ConfirmRemoveSongsDialog(
            title = "Remove from $title?",
            message = "Remove ${chosen.size} selected ${if (chosen.size == 1) "song" else "songs"} from this playlist?",
            confirmLabel = "Remove",
            onConfirm = {
                viewModel.hub.removeTracksFromPlaylist(playlistId, chosen.map { it.fingerprint })
                selectedIds = emptySet()
            },
            onDismiss = { showConfirmRemove = false }
        )
    }
}

@Composable
private fun SystemPlaylistCard(
    title: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        onClick = onClick,
        modifier = modifier.heightIn(min = 96.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = SonoraExpressiveShapes.Cookie7Shape,
                color = contentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$count tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
        }
    }
}

private data class DetailData(
    val title: String,
    val listKey: String,
    val tracks: List<TrackEntity>,
    val playlistId: Long?
)
