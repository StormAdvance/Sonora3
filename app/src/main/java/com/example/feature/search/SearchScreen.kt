package com.example.feature.search

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.LocalSonoraHazeState
import com.example.core.designsystem.SonoraAmbientParticles
import com.example.core.designsystem.SonoraListTopShadow
import com.example.core.designsystem.topShadowProgressProvider
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.RecentSearchEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortListKeys
import androidx.compose.runtime.rememberCoroutineScope
import com.example.core.library.sorting.FabSide
import com.example.core.library.sorting.ListFabAction
import com.example.core.library.sorting.LocalListFabConfig
import com.example.core.library.sorting.LocalPersonalStatesByFp
import com.example.core.ui.AddToPlaylistSheet
import com.example.core.ui.SonoraEmptyState
import com.example.core.ui.SonoraListFab
import com.example.core.ui.SonoraSelectionActionBar
import com.example.core.ui.SonoraSelectionInfoDialog
import com.example.core.ui.SonoraSortPill
import com.example.core.ui.SonoraTrackRow
import com.example.core.ui.pickWeightedSurpriseIndex
import com.example.core.ui.rememberFabVisibleOnScroll
import com.example.core.ui.shareTracks
import com.example.core.ui.sonoraListEdgeFade
import kotlinx.coroutines.launch
import com.example.ui.SearchUiState
import dev.chrisbanes.haze.hazeSource

@Composable
fun SearchScreen(
    searchState: SearchUiState,
    recentSearches: List<RecentSearchEntity>,
    sortOption: ListSortOption,
    particlesEnabled: Boolean,
    currentTrackId: Long?,
    bottomPadding: Dp,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onQueryChange: (String) -> Unit,
    onSetSort: (ListSortOption) -> Unit,
    onSaveSearch: (String) -> Unit,
    onDeleteSearch: (String) -> Unit,
    modifier: Modifier = Modifier,
    playlists: List<PlaylistSummary> = emptyList(),
    onAddTracksToPlaylist: (Long, List<TrackEntity>) -> Unit = { _, _ -> },
    onCreatePlaylistAndAdd: (String, List<TrackEntity>) -> Unit = { _, _ -> },
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onSaveScroll: ((Int, Int) -> Unit)? = null
) {
    val context = LocalContext.current
    val hazeState = LocalSonoraHazeState.current
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = initialScrollIndex,
        initialFirstVisibleItemScrollOffset = initialScrollOffset
    )
    androidx.compose.runtime.DisposableEffect(listState) {
        onDispose {
            onSaveScroll?.invoke(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }
    val retapController = com.example.core.ui.LocalSonoraNavRetapController.current
    val reduceMotion = com.example.core.designsystem.SonoraTheme.tokens.motion.reduceMotion
    androidx.compose.runtime.LaunchedEffect(retapController, listState, reduceMotion) {
        if (retapController == null) return@LaunchedEffect
        with(com.example.core.ui.SonoraNavScroll) {
            if (retapController.consumePending("search")) {
                listState.smoothScrollToTopSmart(reduceMotion)
            }
            retapController.events.collect { key ->
                if (key == "search") {
                    listState.smoothScrollToTopSmart(reduceMotion)
                }
            }
        }
    }
    val scope = rememberCoroutineScope()
    val fabConfig = LocalListFabConfig.current
    val personalStatesByFp = LocalPersonalStatesByFp.current
    var selectedTrackIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var pendingPlaylistTracks by remember { mutableStateOf<List<TrackEntity>?>(null) }
    var showSelectionInfoDialog by remember { mutableStateOf(false) }
    val playerCovering = com.example.core.designsystem.LocalSonoraPlayerCovering.current
    val isSelectionMode = selectedTrackIds.isNotEmpty()
    BackHandler(enabled = !playerCovering && isSelectionMode) { selectedTrackIds = emptySet() }
    val sortedResults = remember(searchState.results, sortOption) {
        SonoraSorter.sortTracks(searchState.results, sortOption)
    }

    val tokens = com.example.core.designsystem.SonoraTheme.tokens
    val heavyWeight = com.example.core.designsystem.sonoraHeavyWeight(tokens.themeConfig.fontPreset)

    Box(modifier = modifier.fillMaxSize()) {
        com.example.core.designsystem.SonoraTopLeftGlowBackdrop(
            collapseProgressProvider = { 0f },
            modifier = Modifier.align(Alignment.TopStart)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-1.0).sp
                    ),
                    color = tokens.headerTitleColor
                )
                SonoraSortPill(
                    listKey = SortListKeys.SEARCH,
                    currentOption = sortOption,
                    onSelectOption = onSetSort
                )
            }

            OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Songs, artists, albums, folders…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchState.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("search_input")
            )

            if (searchState.isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp)
                )
            }

            if (searchState.query.isBlank() && recentSearches.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = recentSearches.take(10),
                        key = { idx, item -> "recent_${item.query}_$idx" }
                    ) { _, item ->
                        AssistChip(
                            onClick = { onQueryChange(item.query) },
                            label = { Text(item.query) },
                            trailingIcon = {
                                IconButton(onClick = { onDeleteSearch(item.query) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove recent search")
                                }
                            }
                        )
                    }
                }
            }

            when {
                searchState.query.isBlank() -> {
                    SonoraEmptyState(
                        title = "Find anything offline",
                        subtitle = "Instant search with accent folding and typo tolerance.",
                        modifier = Modifier.weight(1f)
                    )
                }
                sortedResults.isEmpty() && !searchState.isSearching -> {
                    SonoraEmptyState(
                        title = "No matches for \"${searchState.query}\"",
                        subtitle = "Try a shorter word, artist name, or album title.",
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .fillMaxSize()
                                .sonoraListEdgeFade(
                                    listState = listState,
                                    topFadeHeight = 28.dp,
                                    bottomFadeHeight = (bottomPadding * 0.6f).coerceIn(64.dp, 120.dp)
                                ),
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 12.dp,
                                bottom = bottomPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(
                                items = sortedResults,
                                key = { idx, t -> "search_${t.id}_$idx" },
                                contentType = { _, _ -> "track_row" }
                            ) { idx, track ->
                                val isSelected = track.id in selectedTrackIds
                                SonoraTrackRow(
                                    track = track,
                                    index = idx,
                                    count = sortedResults.size,
                                    isPlaying = track.id == currentTrackId,
                                    isSelectionMode = isSelectionMode,
                                    isSelected = isSelected,
                                    onClick = {
                                        if (isSelectionMode) {
                                            selectedTrackIds = if (isSelected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                        } else {
                                            onSaveSearch(searchState.query)
                                            onPlayFromList(sortedResults, idx)
                                        }
                                    },
                                    onLongClick = {
                                        selectedTrackIds = if (isSelected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                    },
                                    onPlayNext = { onPlayNext(track) },
                                    onAddToQueue = { onAddToQueue(track) }
                                )
                            }
                        }
                    }
                }
            }
        }

        val fabVisibleByScroll = rememberFabVisibleOnScroll(listState, fabConfig)
        if (!isSelectionMode && sortedResults.isNotEmpty()) {
            SonoraListFab(
                visibleByScroll = fabVisibleByScroll,
                config = fabConfig,
                availableActions = setOf(
                    ListFabAction.PLAY_ALL,
                    ListFabAction.SHUFFLE_ALL,
                    ListFabAction.SURPRISE_ME,
                    ListFabAction.GO_TO_CURRENT,
                    ListFabAction.SCROLL_TOP,
                    ListFabAction.SCROLL_BOTTOM
                ),
                onAction = { action ->
                    when (action) {
                        ListFabAction.PLAY_ALL -> onPlayFromList(sortedResults, 0)
                        ListFabAction.SHUFFLE_ALL -> onPlayFromList(sortedResults.shuffled(), 0)
                        ListFabAction.SURPRISE_ME -> {
                            val idx = pickWeightedSurpriseIndex(sortedResults, personalStatesByFp)
                            if (idx >= 0) onPlayFromList(sortedResults, idx)
                        }
                        ListFabAction.GO_TO_CURRENT -> {
                            val idx = sortedResults.indexOfFirst { it.id == currentTrackId }
                            if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                        }
                        ListFabAction.SCROLL_TOP -> scope.launch { listState.animateScrollToItem(0) }
                        ListFabAction.SCROLL_BOTTOM -> scope.launch { listState.animateScrollToItem(sortedResults.lastIndex) }
                        else -> Unit
                    }
                },
                modifier = Modifier
                    .align(if (fabConfig.side == FabSide.END) Alignment.BottomEnd else Alignment.BottomStart)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = bottomPadding + 8.dp)
            )
        }

        val selectedTracks = remember(sortedResults, selectedTrackIds) {
            sortedResults.filter { it.id in selectedTrackIds }
        }
        SonoraSelectionActionBar(
            selectedCount = selectedTrackIds.size,
            totalCount = sortedResults.size,
            onClear = { selectedTrackIds = emptySet() },
            onSelectAll = { selectedTrackIds = sortedResults.mapTo(HashSet()) { it.id } },
            onPlayNow = {
                if (selectedTracks.isNotEmpty()) onPlayFromList(selectedTracks, 0)
                selectedTrackIds = emptySet()
            },
            onPlayNext = {
                selectedTracks.asReversed().forEach { onPlayNext(it) }
                selectedTrackIds = emptySet()
            },
            onAddToQueue = {
                selectedTracks.forEach { onAddToQueue(it) }
                selectedTrackIds = emptySet()
            },
            onAddToPlaylist = {
                if (selectedTracks.isNotEmpty()) pendingPlaylistTracks = selectedTracks
            },
            onShare = {
                shareTracks(context, selectedTracks)
                selectedTrackIds = emptySet()
            },
            onRemove = null,
            onInvertSelection = {
                val allIds = sortedResults.mapTo(HashSet()) { it.id }
                selectedTrackIds = allIds - selectedTrackIds
            },
            onShowInfo = if (selectedTracks.isNotEmpty()) { { showSelectionInfoDialog = true } } else null,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showSelectionInfoDialog) {
        val selectedTracks = sortedResults.filter { it.id in selectedTrackIds }
        SonoraSelectionInfoDialog(
            tracks = selectedTracks,
            onDismiss = { showSelectionInfoDialog = false }
        )
    }

    val plTracks = pendingPlaylistTracks
    if (plTracks != null) {
        AddToPlaylistSheet(
            playlists = playlists.filter { !it.isSmart },
            songCount = plTracks.size,
            onPickPlaylist = { plId ->
                onAddTracksToPlaylist(plId, plTracks)
                pendingPlaylistTracks = null
                selectedTrackIds = emptySet()
            },
            onCreateAndAdd = { name ->
                onCreatePlaylistAndAdd(name, plTracks)
                pendingPlaylistTracks = null
                selectedTrackIds = emptySet()
            },
            onDismiss = { pendingPlaylistTracks = null }
        )
    }
}
