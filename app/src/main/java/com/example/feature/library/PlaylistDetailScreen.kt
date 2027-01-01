package com.example.feature.library

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraListTopShadow
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.segmentedCardShape
import com.example.core.designsystem.topShadowProgressProvider
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.sorting.FabSide
import com.example.core.library.sorting.ListFabAction
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.LocalListFabConfig
import com.example.core.library.sorting.LocalPersonalStatesByFp
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import com.example.core.library.sorting.subtitleLine
import com.example.core.ui.AddToPlaylistSheet
import com.example.core.ui.ConfirmRemoveSongsDialog
import com.example.core.ui.InlineListSearchBar
import com.example.core.ui.MostPlayedCountBadge
import com.example.core.ui.SonoraAddSongsPickerSheet
import com.example.core.ui.SonoraBatchRateDialog
import com.example.core.ui.SonoraEmptyState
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
import com.example.ui.SonoraViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.io.File

/**
 * Target for the dedicated full-screen PlaylistDetailScreen.
 */
sealed interface PlaylistDetailTarget {
    data class User(val playlistId: Long) : PlaylistDetailTarget
    data class System(val id: String, val title: String) : PlaylistDetailTarget
}

/**
 * Dedicated full-screen Playlist page (never a cramped bottom sheet):
 * - Dynamic 2x2 album art collage of the first 4 songs OR user-picked gallery photo
 *   via Android Photo Picker (zero storage permissions; persisted in app internal storage)
 * - Live smart playlist evaluation badge & tracks
 * - Play / Shuffle controls, universal SonoraSortPill, drag-to-reorder for manual playlists
 * - Long-press multi-select + floating action bar + delete playlist confirmation
 */
@Composable
fun PlaylistDetailScreen(
    target: PlaylistDetailTarget,
    allTracks: List<TrackEntity>,
    playlists: List<PlaylistSummary>,
    resolvedSmartTracks: Map<Long, List<TrackEntity>>,
    playlistCoverTracks: Map<Long, List<TrackEntity>>,
    favoriteFps: Set<String>,
    settings: SonoraSettings,
    viewModel: SonoraViewModel,
    currentTrackId: Long?,
    bottomPadding: Dp,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onSetSort: (String, ListSortOption) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenTagEditor: (List<TrackEntity>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val isUser = target is PlaylistDetailTarget.User
    val userPlaylist = if (target is PlaylistDetailTarget.User) {
        playlists.firstOrNull { it.id == target.playlistId }
    } else null

    val personalStates by viewModel.hub.personalStates.collectAsStateWithLifecycle()
    val playEvents by viewModel.hub.playEvents.collectAsStateWithLifecycle()
    val trackByFp = remember(allTracks) { allTracks.associateBy { it.fingerprint } }

    val manualRefs by remember(target) {
        if (target is PlaylistDetailTarget.User) {
            viewModel.hub.observePlaylistTrackRefs(target.playlistId)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val baseTracks: List<TrackEntity> = when (target) {
        is PlaylistDetailTarget.User -> {
            if (userPlaylist?.isSmart == true) {
                resolvedSmartTracks[target.playlistId].orEmpty()
            } else {
                remember(manualRefs, trackByFp) {
                    manualRefs.sortedBy { it.position }.mapNotNull { trackByFp[it.fingerprint] }
                }
            }
        }
        is PlaylistDetailTarget.System -> when (target.id) {
            "favorites" -> remember(allTracks, favoriteFps) { allTracks.filter { it.fingerprint in favoriteFps } }
            "most_played" -> remember(personalStates, trackByFp) {
                personalStates.filter { it.playCount > 0 }
                    .sortedByDescending { it.playCount }
                    .mapNotNull { trackByFp[it.fingerprint] }
            }
            "history" -> remember(playEvents, trackByFp) {
                val seen = HashSet<String>()
                playEvents.sortedByDescending { it.playedAtMs }
                    .mapNotNull { ev -> if (seen.add(ev.fingerprint)) trackByFp[ev.fingerprint] else null }
            }
            "recently_added" -> remember(allTracks) { allTracks.sortedByDescending { it.dateAddedEpochSec } }
            else -> emptyList()
        }
    }

    val title = when (target) {
        is PlaylistDetailTarget.User -> userPlaylist?.name ?: "Playlist"
        is PlaylistDetailTarget.System -> target.title
    }
    val listKey = when (target) {
        is PlaylistDetailTarget.User -> SortListKeys.playlist(target.playlistId)
        is PlaylistDetailTarget.System -> SortListKeys.systemCollection(target.id)
    }
    val isSmart = userPlaylist?.isSmart == true
    val isManualUserPlaylist = target is PlaylistDetailTarget.User && !isSmart
    val sortOption = settings.sortOptionFor(listKey)
    val personalStatesByFp = LocalPersonalStatesByFp.current
    val customOrderKeys by remember(listKey, isManualUserPlaylist) {
        if (!isManualUserPlaylist) viewModel.observeCustomOrder(listKey)
        else kotlinx.coroutines.flow.flowOf(emptyList())
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val sortedDisplayTracks = remember(baseTracks, sortOption, personalStatesByFp, customOrderKeys) {
        SonoraSorter.sortTracks(baseTracks, sortOption, personalStatesByFp, customOrderKeys)
    }
    var inlineSearchOpen by remember(target) { mutableStateOf(false) }
    var inlineSearchQuery by remember(target) { mutableStateOf("") }
    val displayTracks = remember(sortedDisplayTracks, inlineSearchQuery) {
        val q = inlineSearchQuery.trim().lowercase()
        if (q.isEmpty()) sortedDisplayTracks
        else sortedDisplayTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }
    val listMemory by remember(listKey) {
        viewModel.observeListMemory(listKey)
    }.collectAsStateWithLifecycle(initialValue = null)
    val fabConfig = LocalListFabConfig.current
    val playWithCtx: (List<TrackEntity>, Int, Long) -> Unit = { list, idx, startMs ->
        viewModel.playFromList(list, idx, contextKey = listKey, startPositionMs = startMs)
    }
    val isReorderUnlocked = settings.playlistReorderUnlocked
    val isCustomOrder = sortOption.field == SortField.CUSTOM
    val canReorder = isCustomOrder && isReorderUnlocked && inlineSearchQuery.isBlank()

    val customCoverPath = if (target is PlaylistDetailTarget.User) {
        settings.playlistCoverUris[target.playlistId]
    } else null

    val coverTracks = remember(target, playlistCoverTracks, displayTracks) {
        if (target is PlaylistDetailTarget.User) {
            playlistCoverTracks[target.playlistId].orEmpty().ifEmpty { displayTracks.take(4) }
        } else {
            displayTracks.distinctBy { it.albumId ?: it.contentUri }.take(4).ifEmpty { displayTracks.take(4) }
        }
    }

    val fallbackIcon: ImageVector = when (target) {
        is PlaylistDetailTarget.User -> if (isSmart) Icons.Rounded.AutoAwesome else Icons.Rounded.QueueMusic
        is PlaylistDetailTarget.System -> when (target.id) {
            "favorites" -> Icons.Rounded.Favorite
            "most_played" -> Icons.Rounded.TrendingUp
            "history" -> Icons.Rounded.History
            else -> Icons.Rounded.Schedule
        }
    }

    var selectedIds by remember(target) { mutableStateOf<Set<Long>>(emptySet()) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showAddSongsPicker by remember { mutableStateOf(false) }
    var showBatchRateDialog by remember { mutableStateOf(false) }
    var showSelectionInfoDialog by remember { mutableStateOf(false) }
    var showConfirmRemove by remember { mutableStateOf(false) }
    var showConfirmDelete by remember { mutableStateOf(false) }
    val isSelectionMode = selectedIds.isNotEmpty()
    val deleteRequester = rememberMediaStoreDeleteRequester { deleted, _ ->
        if (deleted) {
            selectedIds = emptySet()
            viewModel.triggerScan()
        }
    }

    val playerCovering = com.example.core.designsystem.LocalSonoraPlayerCovering.current
    BackHandler(enabled = !playerCovering) {
        when {
            isSelectionMode -> selectedIds = emptySet()
            inlineSearchOpen -> {
                inlineSearchOpen = false
                inlineSearchQuery = ""
            }
            else -> onBack()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && target is PlaylistDetailTarget.User) {
            scope.launch {
                val savedPath = copyCoverImageToInternal(context, target.playlistId, uri)
                if (savedPath != null) {
                    viewModel.setPlaylistCoverUri(target.playlistId, savedPath)
                }
            }
        }
    }

    val scrollKey = "pl_$listKey"
    val (savedIdx, savedOffset) = remember(scrollKey) { viewModel.getScrollPosition(scrollKey) }
    val lazyListState = remember(scrollKey) {
        androidx.compose.foundation.lazy.LazyListState(
            firstVisibleItemIndex = savedIdx,
            firstVisibleItemScrollOffset = savedOffset
        )
    }
    androidx.compose.runtime.DisposableEffect(scrollKey, lazyListState) {
        onDispose {
            viewModel.saveScrollPosition(scrollKey, lazyListState.firstVisibleItemIndex, lazyListState.firstVisibleItemScrollOffset)
        }
    }
    var localReorderTracks by remember(listKey) { mutableStateOf(displayTracks) }
    var isDraggingTrack by remember(listKey) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(displayTracks, isDraggingTrack) {
        if (!isDraggingTrack) {
            localReorderTracks = displayTracks
        }
    }
    val shownTracks = if (canReorder) localReorderTracks else displayTracks
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        if (canReorder) {
            val fromIdx = localReorderTracks.indexOfFirst { "${listKey}_${it.id}_${it.fingerprint.take(10)}" == from.key }
            val toIdx = localReorderTracks.indexOfFirst { "${listKey}_${it.id}_${it.fingerprint.take(10)}" == to.key }
            if (fromIdx in localReorderTracks.indices && toIdx in localReorderTracks.indices && fromIdx != toIdx) {
                localReorderTracks = localReorderTracks.toMutableList().apply {
                    add(toIdx, removeAt(fromIdx))
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    val cs = MaterialTheme.colorScheme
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
    val totalDurationMs = remember(shownTracks) { shownTracks.sumOf { it.durationMs } }

    com.example.core.ui.SonoraPullToRefreshBox(
        enabled = !isDraggingTrack,
        modifier = modifier.fillMaxSize()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (isSelectionMode) selectedIds = emptySet() else onBack() },
                    modifier = Modifier.testTag("playlist_detail_back")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.weight(1f))
                if (isCustomOrder) {
                    IconButton(
                        onClick = { viewModel.setPlaylistReorderUnlocked(!isReorderUnlocked) },
                        modifier = Modifier.testTag("playlist_detail_reorder_lock")
                    ) {
                        Icon(
                            imageVector = if (isReorderUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = if (isReorderUnlocked) "Lock custom order" else "Unlock to drag reorder",
                            tint = if (isReorderUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SonoraSortPill(
                    listKey = listKey,
                    currentOption = sortOption,
                    onSelectOption = { onSetSort(listKey, it) }
                )
                val playlistCanvasActions = com.example.core.ui.LocalSonoraCanvasActions.current
                IconButton(
                    onClick = {
                        val firstTrack = displayTracks.firstOrNull()
                        val (itemType, stableRef) = when (target) {
                            is PlaylistDetailTarget.User -> {
                                val t = if (isSmart) com.example.core.library.data.db.CanvasItemType.SMART_PLAYLIST
                                else com.example.core.library.data.db.CanvasItemType.PLAYLIST
                                t to "pl:${target.playlistId}"
                            }
                            else -> com.example.core.library.data.db.CanvasItemType.SMART_PLAYLIST to "smart:$title"
                        }
                        playlistCanvasActions.addItem(
                            com.example.core.ui.CanvasAddRequest(
                                type = itemType,
                                stableRef = stableRef,
                                title = title,
                                subtitle = "${shownTracks.size} songs",
                                artUri = customCoverPath ?: firstTrack?.contentUri,
                                artFilePath = firstTrack?.filePath,
                                artAlbumId = firstTrack?.albumId
                            )
                        )
                    },
                    modifier = Modifier.testTag("playlist_detail_add_canvas")
                ) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Rounded.DashboardCustomize,
                        contentDescription = "Add to Freestyle Canvas",
                        tint = cs.onSurfaceVariant
                    )
                }
                if (isUser) {
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { showConfirmDelete = true },
                        modifier = Modifier.testTag("playlist_detail_delete")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete playlist", tint = cs.error)
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                state = lazyListState,
                modifier = Modifier
                    .fillMaxSize()
                    .sonoraListEdgeFade(
                        listState = lazyListState,
                        topFadeHeight = 28.dp,
                        bottomFadeHeight = (bottomPadding * 0.6f).coerceIn(56.dp, 120.dp)
                    ),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Hero cover & actions header
                item(key = "playlist_hero_header", contentType = "hero") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PlaylistCoverArt(
                            coverTracks = coverTracks,
                            customCoverPath = customCoverPath,
                            contentDescription = title,
                            shape = if (isSmart) SonoraExpressiveShapes.Cookie7Shape else RoundedCornerShape(30.dp),
                            isSmart = isSmart,
                            fallbackIcon = fallbackIcon,
                            iconSize = 60.dp,
                            maxDecodePx = 640,
                            modifier = Modifier.size(216.dp)
                        )

                        if (isUser) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.testTag("playlist_change_cover")
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (customCoverPath != null) "Change cover" else "Custom cover")
                                }
                                if (customCoverPath != null && target is PlaylistDetailTarget.User) {
                                    FilledTonalButton(
                                        onClick = {
                                            viewModel.setPlaylistCoverUri(target.playlistId, null)
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.testTag("playlist_reset_cover")
                                    ) {
                                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Collage")
                                    }
                                }
                            }
                        }

                        if (isSmart) {
                            Surface(
                                shape = CircleShape,
                                color = cs.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = cs.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        "Smart playlist • updates live",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Black
                            ),
                            color = playlistTitleInk,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${shownTracks.size} ${if (shownTracks.size == 1) "song" else "songs"} • ${formatDuration(totalDurationMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = playlistSubtitleInk
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { if (displayTracks.isNotEmpty()) playWithCtx(displayTracks, 0, 0L) },
                                enabled = displayTracks.isNotEmpty(),
                                shape = CircleShape,
                                modifier = Modifier.weight(1f).height(52.dp).testTag("playlist_play_all")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play", fontWeight = FontWeight.Bold)
                            }
                            FilledTonalButton(
                                onClick = { if (displayTracks.isNotEmpty()) playWithCtx(displayTracks.shuffled(), 0, 0L) },
                                enabled = displayTracks.isNotEmpty(),
                                shape = CircleShape,
                                modifier = Modifier.weight(1f).height(52.dp).testTag("playlist_shuffle_all")
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (isUser && !isSmart) {
                            FilledTonalButton(
                                onClick = { showAddSongsPicker = true },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().testTag("playlist_add_songs_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add songs")
                            }
                        }

                        if (inlineSearchOpen) {
                            InlineListSearchBar(
                                query = inlineSearchQuery,
                                onQueryChange = { inlineSearchQuery = it },
                                onClose = {
                                    inlineSearchOpen = false
                                    inlineSearchQuery = ""
                                }
                            )
                        }
                    }
                }

                if (displayTracks.isEmpty()) {
                    item(key = "playlist_empty", contentType = "empty") {
                        SonoraEmptyState(
                            title = if (isSmart) "No matching songs yet" else "This playlist is empty",
                            subtitle = if (isSmart) {
                                "No tracks currently match this smart playlist's rules. Add tags, moods, or ratings to populate it automatically."
                            } else {
                                "Long-press songs anywhere in your library to add them here."
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
                        )
                    }
                } else {
                    itemsIndexed(
                        items = shownTracks,
                        key = { _, t -> "${listKey}_${t.id}_${t.fingerprint.take(10)}" },
                        contentType = { _, _ -> "playlist_track_row" }
                    ) { idx, track ->
                        val itemKey = "${listKey}_${track.id}_${track.fingerprint.take(10)}"
                        val isMostPlayed = target is PlaylistDetailTarget.System && target.id == "most_played"
                        val playCount = if (isMostPlayed) personalStatesByFp[track.fingerprint]?.playCount ?: 0 else 0
                        if (canReorder) {
                            ReorderableItem(reorderState, key = itemKey) { isDragging ->
                                SonoraTrackRow(
                                    track = track,
                                    index = idx,
                                    count = shownTracks.size,
                                    isPlaying = isDragging || track.id == currentTrackId,
                                    isFavorite = track.fingerprint in favoriteFps,
                                    suppressPlayCountBadge = isMostPlayed,
                                    enableSwipe = false,
                                    outsideTrailingSlot = if (isMostPlayed) ({ MostPlayedCountBadge(playCount) }) else null,
                                    onClick = { playWithCtx(shownTracks, idx, 0L) },
                                    leadingSlot = {
                                        IconButton(
                                            onClick = {},
                                            modifier = Modifier.draggableHandle(
                                                onDragStarted = {
                                                    isDraggingTrack = true
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDragStopped = {
                                                    isDraggingTrack = false
                                                    val orderedFps = localReorderTracks.map { it.fingerprint }
                                                    if (isManualUserPlaylist && target is PlaylistDetailTarget.User) {
                                                        viewModel.hub.reorderPlaylistTracks(target.playlistId, orderedFps)
                                                    } else {
                                                        viewModel.saveCustomOrder(listKey, orderedFps)
                                                    }
                                                }
                                            )
                                        ) {
                                            Icon(
                                                Icons.Rounded.DragHandle,
                                                contentDescription = "Reorder ${track.title}",
                                                tint = if (isDragging) cs.onPrimaryContainer else playlistSubtitleInk
                                            )
                                        }
                                    },
                                    trailingSlot = {
                                        Text(
                                            formatDuration(track.durationMs),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isDragging) cs.onPrimaryContainer.copy(alpha = 0.8f) else playlistSubtitleInk,
                                            modifier = Modifier.padding(end = 10.dp)
                                        )
                                    }
                                )
                            }
                        } else {
                            val isSel = track.id in selectedIds
                            val songActions = com.example.core.ui.LocalSonoraSongActions.current
                            val removeFromPlaylist: (() -> Unit)? = if (userPlaylist != null && !userPlaylist.isSmart) {
                                { viewModel.hub.removeTrackFromPlaylist(userPlaylist.id, track.fingerprint) }
                            } else null
                            SonoraTrackRow(
                                track = track,
                                index = idx,
                                count = displayTracks.size,
                                isPlaying = track.id == currentTrackId,
                                isFavorite = track.fingerprint in favoriteFps,
                                isSelectionMode = isSelectionMode,
                                isSelected = isSel,
                                suppressPlayCountBadge = isMostPlayed,
                                swipeContextList = displayTracks,
                                outsideTrailingSlot = if (isMostPlayed) ({ MostPlayedCountBadge(playCount) }) else null,
                                onClick = {
                                    if (isSelectionMode) {
                                        selectedIds = if (isSel) selectedIds - track.id else selectedIds + track.id
                                    } else {
                                        playWithCtx(displayTracks, idx, 0L)
                                    }
                                },
                                onLongClick = {
                                    selectedIds = if (isSel) selectedIds - track.id else selectedIds + track.id
                                },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onEditTags = { onOpenTagEditor(listOf(track)) },
                                onToggleFavorite = {
                                    viewModel.hub.setFavorite(track.fingerprint, track.fingerprint !in favoriteFps)
                                },
                                onOpenActions = {
                                    songActions.open(
                                        com.example.core.ui.SongActionRequest(
                                            track = track,
                                            contextList = displayTracks,
                                            indexInContext = idx,
                                            playlistName = userPlaylist?.name,
                                            onRemoveFromPlaylist = removeFromPlaylist
                                        )
                                    )
                                }
                            )
                        }
                    }
                }
                }
            }
        }

        val fabVisibleByScroll = rememberFabVisibleOnScroll(lazyListState, fabConfig)
        if (!isSelectionMode) {
            val availableFabActions = remember(isUser, isSmart, listMemory) {
                buildSet {
                    add(ListFabAction.PLAY_ALL)
                    add(ListFabAction.SHUFFLE_ALL)
                    add(ListFabAction.SURPRISE_ME)
                    add(ListFabAction.GO_TO_CURRENT)
                    if (listMemory != null) add(ListFabAction.RESUME_LIST)
                    add(ListFabAction.PLAY_FAVORITES)
                    if (isUser && !isSmart) add(ListFabAction.ADD_SONGS)
                    add(ListFabAction.SEARCH_IN_LIST)
                    add(ListFabAction.SCROLL_TOP)
                    add(ListFabAction.SCROLL_BOTTOM)
                }
            }
            SonoraListFab(
                visibleByScroll = fabVisibleByScroll,
                config = fabConfig,
                availableActions = availableFabActions,
                onAction = { action ->
                    when (action) {
                        ListFabAction.PLAY_ALL -> if (shownTracks.isNotEmpty()) playWithCtx(shownTracks, 0, 0L)
                        ListFabAction.SHUFFLE_ALL -> if (shownTracks.isNotEmpty()) playWithCtx(shownTracks.shuffled(), 0, 0L)
                        ListFabAction.SURPRISE_ME -> {
                            val pick = pickWeightedSurpriseIndex(shownTracks, personalStatesByFp)
                            if (pick >= 0) playWithCtx(shownTracks, pick, 0L)
                        }
                        ListFabAction.GO_TO_CURRENT -> {
                            val idx = shownTracks.indexOfFirst { it.id == currentTrackId }
                            if (idx >= 0) scope.launch { lazyListState.animateScrollToItem(idx + 1) }
                        }
                        ListFabAction.RESUME_LIST -> {
                            val mem = listMemory
                            if (mem != null) {
                                val idx = shownTracks.indexOfFirst { it.fingerprint == mem.songFingerprint }
                                if (idx >= 0) playWithCtx(shownTracks, idx, mem.positionMs)
                            }
                        }
                        ListFabAction.PLAY_FAVORITES -> {
                            val favs = shownTracks.filter { it.fingerprint in favoriteFps }
                            if (favs.isNotEmpty()) playWithCtx(favs, 0, 0L)
                        }
                        ListFabAction.ADD_SONGS -> if (isUser && !isSmart) showAddSongsPicker = true
                        ListFabAction.SEARCH_IN_LIST -> inlineSearchOpen = !inlineSearchOpen
                        ListFabAction.SORT -> Unit
                        ListFabAction.SCROLL_TOP -> scope.launch { lazyListState.animateScrollToItem(0) }
                        ListFabAction.SCROLL_BOTTOM -> if (shownTracks.isNotEmpty()) scope.launch { lazyListState.animateScrollToItem(shownTracks.size) }
                    }
                },
                modifier = Modifier
                    .align(if (fabConfig.side == FabSide.END) Alignment.BottomEnd else Alignment.BottomStart)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = bottomPadding + 8.dp)
            )
        }

        val chosen = remember(selectedIds, displayTracks) { displayTracks.filter { it.id in selectedIds } }
        val allFav = chosen.isNotEmpty() && chosen.all { it.fingerprint in favoriteFps }
        SonoraSelectionActionBar(
            selectedCount = chosen.size,
            totalCount = displayTracks.size,
            onClear = { selectedIds = emptySet() },
            onSelectAll = { selectedIds = displayTracks.mapTo(HashSet()) { it.id } },
            onPlayNow = {
                if (chosen.isNotEmpty()) {
                    playWithCtx(chosen, 0, 0L)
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
                onOpenTagEditor(list)
            },
            onShare = {
                shareTracks(context, chosen)
                selectedIds = emptySet()
            },
            onRemove = if (target is PlaylistDetailTarget.User && !isSmart) {
                { showConfirmRemove = true }
            } else null,
            removeLabel = "Remove",
            onInvertSelection = {
                val allIds = displayTracks.mapTo(HashSet()) { it.id }
                selectedIds = allIds - selectedIds
            },
            onRateSelected = if (chosen.isNotEmpty()) { { showBatchRateDialog = true } } else null,
            onShowInfo = if (chosen.isNotEmpty()) { { showSelectionInfoDialog = true } } else null,
            onDeleteFromDevice = if (chosen.isNotEmpty()) { { deleteRequester(chosen) } } else null,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (bottomPadding - 8.dp).coerceAtLeast(16.dp))
        )
    }

    if (showAddSongsPicker && target is PlaylistDetailTarget.User && !isSmart) {
        val existingFps = remember(baseTracks) { baseTracks.mapTo(HashSet()) { it.fingerprint } }
        SonoraAddSongsPickerSheet(
            allTracks = allTracks,
            existingFingerprints = existingFps,
            title = "Add to $title",
            onConfirm = { picked ->
                if (picked.isNotEmpty()) viewModel.hub.addTracksToPlaylist(target.playlistId, picked)
            },
            onDismiss = { showAddSongsPicker = false }
        )
    }

    if (showBatchRateDialog) {
        val chosen = displayTracks.filter { it.id in selectedIds }
        SonoraBatchRateDialog(
            songCount = chosen.size,
            onApplyHalfStars = { hs ->
                viewModel.setRatingHalfStarsBatch(chosen.map { it.fingerprint }, hs)
                selectedIds = emptySet()
            },
            onDismiss = { showBatchRateDialog = false }
        )
    }

    if (showSelectionInfoDialog) {
        val chosen = displayTracks.filter { it.id in selectedIds }
        SonoraSelectionInfoDialog(
            tracks = chosen,
            onDismiss = { showSelectionInfoDialog = false }
        )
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

    if (showConfirmRemove && target is PlaylistDetailTarget.User) {
        val chosen = displayTracks.filter { it.id in selectedIds }
        ConfirmRemoveSongsDialog(
            title = "Remove from $title?",
            message = "Remove ${chosen.size} selected ${if (chosen.size == 1) "song" else "songs"} from this playlist?",
            confirmLabel = "Remove",
            onConfirm = {
                viewModel.hub.removeTracksFromPlaylist(target.playlistId, chosen.map { it.fingerprint })
                selectedIds = emptySet()
            },
            onDismiss = { showConfirmRemove = false }
        )
    }

    if (showConfirmDelete && target is PlaylistDetailTarget.User) {
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            title = { Text("Delete playlist?") },
            text = { Text("Delete \"$title\"? Your music files will not be deleted.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                    onClick = {
                        showConfirmDelete = false
                        viewModel.setPlaylistCoverUri(target.playlistId, null)
                        onDeletePlaylist(target.playlistId)
                        onBack()
                    },
                    modifier = Modifier.testTag("playlist_confirm_delete")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

private suspend fun copyCoverImageToInternal(
    context: Context,
    playlistId: Long,
    sourceUri: Uri
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.filesDir, "playlist_covers").apply { mkdirs() }
        // Unique timestamp suffix ensures Coil invalidates cache immediately on cover change.
        val out = File(dir, "pl_${playlistId}_${System.currentTimeMillis()}.jpg")
        // Clean previous copies for this playlist ID.
        dir.listFiles()?.filter { it.name.startsWith("pl_${playlistId}_") }?.forEach { it.delete() }
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        } ?: return@withContext null
        out.absolutePath
    }.getOrNull()
}
