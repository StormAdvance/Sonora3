package com.example.feature.player

import android.content.Intent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.SimilarTrackRecommendation
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.listArtShape
import com.example.core.designsystem.segmentedCardShape
import com.example.core.designsystem.sonoraHeavyWeight
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.LocalPersonalStatesByFp
import com.example.core.library.sorting.LocalSongMetadataDisplayConfig
import com.example.core.ui.ArtworkDiskCache
import com.example.core.ui.ConfirmRemoveSongsDialog
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.SonoraSelectionActionBar
import com.example.core.ui.formatDuration
import com.example.core.ui.sonoraListEdgeFade
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.text.DateFormat
import java.util.Date

/**
 * Play Queue sheet (Part 7):
 * - Header shows songs left, time left, and expected local finish time.
 * - No sort modes or Part 9 FAB options (drag-and-drop reorder only).
 * - "Add more songs like this" preview sheet with checkboxes, reason chips, Add to end / Play next.
 * - Save queue as playlist, remove duplicates, clear played, clear upcoming, reshuffle upcoming only,
 *   jump to current, swipe-to-remove with Undo, "Stop after this song" row menu, multi-select, and
 *   Lock Queue toggle against accidental drags.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun QueueSheet(
    queue: List<QueueItem>,
    currentIndex: Int,
    canUndo: Boolean,
    sortOption: ListSortOption,
    onSortChange: (ListSortOption) -> Unit,
    onSelectIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onUndo: () -> Unit,
    onPlayNextItems: (List<QueueItem>) -> Unit = {},
    onAddToPlaylistItems: (List<QueueItem>) -> Unit = {},
    onSaveQueueAsPlaylist: (List<QueueItem>) -> Unit = onAddToPlaylistItems,
    onRemoveDuplicates: () -> Unit = {},
    onClearPlayed: () -> Unit = {},
    onClearUpcoming: () -> Unit = {},
    onReshuffleUpcoming: () -> Unit = {},
    onStopAfterSong: () -> Unit = {},
    onLoadSimilarSuggestions: (suspend () -> List<SimilarTrackRecommendation>)? = null,
    onAddSimilarTracks: (List<TrackEntity>, Boolean) -> Unit = { _, _ -> },
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val initialScrollIdx = remember(queue.size, currentIndex) {
        if (queue.isEmpty()) 0 else (currentIndex - 1).coerceIn(0, queue.lastIndex)
    }
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialScrollIdx)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        QueueSheetOverlayContent(
            queue = queue,
            currentIndex = currentIndex,
            canUndo = canUndo,
            sortOption = sortOption,
            onSortChange = onSortChange,
            onSelectIndex = onSelectIndex,
            onMoveItem = onMoveItem,
            onRemoveItem = onRemoveItem,
            onUndo = onUndo,
            onPlayNextItems = onPlayNextItems,
            onAddToPlaylistItems = onAddToPlaylistItems,
            onSaveQueueAsPlaylist = onSaveQueueAsPlaylist,
            onRemoveDuplicates = onRemoveDuplicates,
            onClearPlayed = onClearPlayed,
            onClearUpcoming = onClearUpcoming,
            onReshuffleUpcoming = onReshuffleUpcoming,
            onStopAfterSong = onStopAfterSong,
            onLoadSimilarSuggestions = onLoadSimilarSuggestions,
            onAddSimilarTracks = onAddSimilarTracks,
            listState = listState,
            showDragPill = false,
            fillAvailableHeight = false,
            onDismiss = onDismiss
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun QueueSheetOverlayContent(
    queue: List<QueueItem>,
    currentIndex: Int,
    canUndo: Boolean,
    sortOption: ListSortOption,
    onSortChange: (ListSortOption) -> Unit,
    onSelectIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onUndo: () -> Unit,
    onPlayNextItems: (List<QueueItem>) -> Unit = {},
    onAddToPlaylistItems: (List<QueueItem>) -> Unit = {},
    onSaveQueueAsPlaylist: (List<QueueItem>) -> Unit = onAddToPlaylistItems,
    onRemoveDuplicates: () -> Unit = {},
    onClearPlayed: () -> Unit = {},
    onClearUpcoming: () -> Unit = {},
    onReshuffleUpcoming: () -> Unit = {},
    onStopAfterSong: () -> Unit = {},
    onLoadSimilarSuggestions: (suspend () -> List<SimilarTrackRecommendation>)? = null,
    onAddSimilarTracks: (List<TrackEntity>, Boolean) -> Unit = { _, _ -> },
    listState: LazyListState = rememberLazyListState(),
    showDragPill: Boolean = true,
    fillAvailableHeight: Boolean = true,
    headerDragModifier: Modifier = Modifier,
    listNestedScrollModifier: Modifier = Modifier,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tokens = SonoraTheme.tokens
    val elementShapes = tokens.themeConfig.shapes
    val heavyWeight = sonoraHeavyWeight(tokens.themeConfig.fontPreset)
    val reduceMotion = tokens.motion.reduceMotion
    val artShape = remember(elementShapes) { elementShapes.listArtShape() }
    val cs = MaterialTheme.colorScheme
    val metadataConfig = LocalSongMetadataDisplayConfig.current
    val personalStates = LocalPersonalStatesByFp.current

    var localQueue by remember { mutableStateOf(queue) }
    var isDraggingAny by remember { mutableStateOf(false) }
    var draggedInstanceId by remember { mutableStateOf<Long?>(null) }
    var pendingExpectedOrderIds by remember { mutableStateOf<List<Long>?>(null) }
    val latestQueue by rememberUpdatedState(queue)
    val latestOnMoveItem by rememberUpdatedState(onMoveItem)
    val latestOnRemoveItem by rememberUpdatedState(onRemoveItem)
    val latestOnSelectIndex by rememberUpdatedState(onSelectIndex)
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showConfirmRemove by remember { mutableStateOf(false) }
    var queueLocked by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showSimilarSheet by remember { mutableStateOf(false) }
    var similarRecommendations by remember { mutableStateOf<List<SimilarTrackRecommendation>>(emptyList()) }
    var loadingSimilar by remember { mutableStateOf(false) }

    val activeInstanceId = queue.getOrNull(currentIndex)?.instanceId
    val isSelectionMode = selectedIds.isNotEmpty()
    val songsLeftCount = remember(localQueue, currentIndex) {
        (localQueue.size - currentIndex.coerceIn(0, localQueue.size)).coerceAtLeast(0)
    }
    val totalRemainingMs = remember(localQueue, currentIndex) {
        val start = currentIndex.coerceIn(0, localQueue.size)
        localQueue.drop(start).sumOf { it.durationMs.coerceAtLeast(0L) }
    }
    val finishTimeText = remember(totalRemainingMs) {
        if (totalRemainingMs <= 0L) ""
        else DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(System.currentTimeMillis() + totalRemainingMs))
    }
    // Precompute badge chips & subtitle lines once off row composition to eliminate animation-frame jank.
    val rowDisplayById = remember(localQueue, metadataConfig, personalStates) {
        localQueue.associate { qItem ->
            val pState = personalStates[qItem.fingerprint]
            qItem.instanceId to (
                metadataConfig.formatQueueNextToTitleBadges(qItem, pState) to
                    metadataConfig.formatQueueUnderTitleLine(qItem, pState)
                )
        }
    }

    LaunchedEffect(queue, isDraggingAny, pendingExpectedOrderIds) {
        val incomingIds = queue.map { it.instanceId }
        val expected = pendingExpectedOrderIds
        if (isDraggingAny) return@LaunchedEffect
        if (expected != null) {
            if (incomingIds == expected) {
                pendingExpectedOrderIds = null
                localQueue = queue
            }
            // Keep showing localQueue while the controller applies the move so nothing flashes back.
            return@LaunchedEffect
        }
        localQueue = queue
        val validIds = incomingIds.toHashSet()
        selectedIds = selectedIds.intersect(validIds)
    }

    // Safety fallback if controller rejects or drops a move command.
    LaunchedEffect(pendingExpectedOrderIds) {
        if (pendingExpectedOrderIds != null) {
            kotlinx.coroutines.delay(1_200L)
            if (pendingExpectedOrderIds != null) {
                pendingExpectedOrderIds = null
                localQueue = latestQueue
            }
        }
    }

    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        if (queueLocked) return@rememberReorderableLazyListState
        val mutable = localQueue.toMutableList()
        if (from.index !in mutable.indices || to.index !in mutable.indices || from.index == to.index) {
            return@rememberReorderableLazyListState
        }
        val moved = mutable.removeAt(from.index)
        if (draggedInstanceId == null) draggedInstanceId = moved.instanceId
        mutable.add(to.index, moved)
        localQueue = mutable
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (fillAvailableHeight) Modifier.fillMaxSize().navigationBarsPadding() else Modifier)
            .padding(horizontal = 16.dp)
            .padding(bottom = if (fillAvailableHeight) 12.dp else 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showDragPill) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(headerDragModifier)
                    .padding(top = 12.dp, bottom = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 40.dp, height = 4.dp)
                        .clip(CircleShape)
                        .background(cs.onSurfaceVariant.copy(alpha = 0.4f))
                )
            }
        }
        // Header: title, songs left, time left, expected finish time, Undo, Lock, More
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(headerDragModifier)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Queue",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontWeight = heavyWeight
                        ),
                        color = cs.onSurface
                    )
                    Text(
                        text = buildString {
                            append("$songsLeftCount left · ${formatDuration(totalRemainingMs)}")
                            if (finishTimeText.isNotBlank()) append(" · Finishes $finishTimeText")
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (canUndo) {
                        IconButton(onClick = onUndo) {
                            Icon(Icons.Rounded.Undo, contentDescription = "Undo last queue change")
                        }
                    }
                    IconButton(
                        onClick = { queueLocked = !queueLocked },
                        modifier = Modifier.testTag("queue_lock_toggle")
                    ) {
                        Icon(
                            imageVector = if (queueLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = if (queueLocked) "Unlock queue reorder" else "Lock queue reorder",
                            tint = if (queueLocked) cs.primary else cs.onSurfaceVariant
                        )
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("queue_overflow_button")
                        ) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Queue actions")
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Save queue as playlist") },
                                leadingIcon = { Icon(Icons.Rounded.PlaylistAdd, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    if (localQueue.isNotEmpty()) onSaveQueueAsPlaylist(localQueue)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Remove duplicates") },
                                leadingIcon = { Icon(Icons.Rounded.FilterNone, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onRemoveDuplicates()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Reshuffle upcoming") },
                                leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onReshuffleUpcoming()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear played") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onClearPlayed()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Clear upcoming") },
                                leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    onClearUpcoming()
                                }
                            )
                        }
                    }
                }
            }

            // Quick utility action strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onLoadSimilarSuggestions != null) {
                    AssistChip(
                        onClick = {
                            showSimilarSheet = true
                            loadingSimilar = true
                            scope.launch {
                                similarRecommendations = onLoadSimilarSuggestions()
                                loadingSimilar = false
                            }
                        },
                        label = { Text("Add more like this") },
                        leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        modifier = Modifier.testTag("queue_add_similar_chip")
                    )
                }
                AssistChip(
                    onClick = {
                        if (currentIndex in localQueue.indices) {
                            scope.launch { listState.animateScrollToItem(currentIndex) }
                        }
                    },
                    label = { Text("Jump to current") },
                    leadingIcon = { Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                AssistChip(
                    onClick = onReshuffleUpcoming,
                    label = { Text("Shuffle next") },
                    leadingIcon = { Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (fillAvailableHeight) Modifier.weight(1f)
                        else Modifier.heightIn(min = 260.dp, max = 520.dp)
                    )
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier)
                        .then(listNestedScrollModifier)
                        .sonoraListEdgeFade(
                            listState = listState,
                            topFadeHeight = 20.dp,
                            bottomFadeHeight = 36.dp
                        ),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(
                        items = localQueue,
                        key = { _, item -> item.instanceId },
                        contentType = { _, _ -> "queue_item" }
                    ) { index, item ->
                        val isCurrent = item.instanceId == activeInstanceId
                        val isSelected = item.instanceId in selectedIds
                        val precomputed = rowDisplayById[item.instanceId]
                        val nextBadges = precomputed?.first.orEmpty()
                        val underLine = precomputed?.second.orEmpty()
                        var rowMenuOpen by remember { mutableStateOf(false) }

                        ReorderableItem(
                            state = reorderState,
                            key = item.instanceId,
                            enabled = !isSelectionMode && !queueLocked
                        ) { isDragging ->
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    if (!isDraggingAny && !isSelectionMode && value == SwipeToDismissBoxValue.EndToStart) {
                                        val realIdx = latestQueue.indexOfFirst { it.instanceId == item.instanceId }
                                        if (realIdx >= 0) latestOnRemoveItem(realIdx)
                                        true
                                    } else {
                                        false
                                    }
                                }
                            )
                            val cardScale by animateFloatAsState(
                                targetValue = if (isDragging) 1.035f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "queue_drag_scale"
                            )
                            val rowShape = if (isCurrent && !isSelected) {
                                RoundedCornerShape(28.dp)
                            } else {
                                segmentedCardShape(index, localQueue.size, outerCorner = 24.dp, innerCorner = 8.dp)
                            }
                            val bgColor = when {
                                isDragging -> cs.secondaryContainer
                                isSelected -> cs.secondaryContainer
                                isCurrent -> cs.primaryContainer
                                else -> cs.surfaceContainer
                            }
                            val titleColor = when {
                                isSelected -> cs.onSecondaryContainer
                                isCurrent -> cs.onPrimaryContainer
                                else -> cs.onSurface
                            }
                            val subtitleColor = when {
                                isSelected -> cs.onSecondaryContainer.copy(alpha = 0.82f)
                                isCurrent -> cs.onPrimaryContainer.copy(alpha = 0.84f)
                                else -> cs.onSurfaceVariant
                            }
                            val badgeBg = when {
                                isSelected -> cs.primary.copy(alpha = 0.16f)
                                isCurrent -> cs.primary.copy(alpha = 0.22f)
                                else -> cs.surfaceContainerHighest
                            }

                            val swipeDispatcher = com.example.core.ui.LocalSonoraSwipeDispatcher.current
                            val useGlobalSwipe = swipeDispatcher.config.useGlobalInQueue
                            val rowSwipeWrapper: @Composable (@Composable () -> Unit) -> Unit = { inner ->
                                if (useGlobalSwipe) {
                                    com.example.core.ui.SonoraSwipeRowContainer(
                                        swipeRightAction = swipeDispatcher.config.swipeRight,
                                        swipeLeftAction = swipeDispatcher.config.swipeLeft,
                                        enabled = !isDraggingAny && !isSelectionMode && !queueLocked,
                                        shape = rowShape,
                                        onTriggerRight = {
                                            swipeDispatcher.onExecute(
                                                swipeDispatcher.config.swipeRight,
                                                item.toTrackEntityPlaceholder(),
                                                index,
                                                null
                                            )
                                        },
                                        onTriggerLeft = {
                                            swipeDispatcher.onExecute(
                                                swipeDispatcher.config.swipeLeft,
                                                item.toTrackEntityPlaceholder(),
                                                index,
                                                null
                                            )
                                        }
                                    ) {
                                        inner()
                                    }
                                } else {
                                    SwipeToDismissBox(
                                        state = dismissState,
                                        enableDismissFromStartToEnd = false,
                                        enableDismissFromEndToStart = !isDraggingAny && !isSelectionMode && !queueLocked,
                                        backgroundContent = {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .clip(rowShape)
                                                    .background(cs.errorContainer)
                                                    .padding(end = 20.dp),
                                                contentAlignment = Alignment.CenterEnd
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = cs.onErrorContainer)
                                            }
                                        }
                                    ) {
                                        inner()
                                    }
                                }
                            }
                            rowSwipeWrapper {
                                Surface(
                                    shape = rowShape,
                                    color = bgColor,
                                    border = when {
                                        isSelected -> BorderStroke(1.5.dp, cs.primary)
                                        isCurrent -> BorderStroke(1.dp, cs.primary.copy(alpha = 0.35f))
                                        else -> null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 76.dp)
                                        .zIndex(if (isDragging) 10f else 0f)
                                        .graphicsLayer {
                                            scaleX = cardScale
                                            scaleY = cardScale
                                        }
                                        .then(
                                            if (!isDraggingAny && !isDragging) {
                                                Modifier.animateItem(
                                                    placementSpec = spring(
                                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                                        stiffness = Spring.StiffnessMediumLow
                                                    )
                                                )
                                            } else Modifier
                                        )
                                        .clip(rowShape)
                                        .combinedClickable(
                                            enabled = !isDraggingAny,
                                            onClick = {
                                                if (isSelectionMode) {
                                                    selectedIds = if (isSelected) selectedIds - item.instanceId
                                                    else selectedIds + item.instanceId
                                                } else {
                                                    val realIdx = latestQueue.indexOfFirst { it.instanceId == item.instanceId }
                                                    if (realIdx >= 0) latestOnSelectIndex(realIdx)
                                                }
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                selectedIds = if (isSelected) selectedIds - item.instanceId
                                                else selectedIds + item.instanceId
                                            }
                                        )
                                        .testTag("queue_item_$index")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 4.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (!isSelectionMode) {
                                            if (!queueLocked) {
                                                IconButton(
                                                    onClick = {},
                                                    modifier = Modifier.draggableHandle(
                                                        onDragStarted = {
                                                            isDraggingAny = true
                                                            draggedInstanceId = item.instanceId
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        },
                                                        onDragStopped = {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            val movedId = draggedInstanceId ?: item.instanceId
                                                            draggedInstanceId = null
                                                            val currentLatest = latestQueue
                                                            val from = currentLatest.indexOfFirst { it.instanceId == movedId }
                                                            val to = localQueue.indexOfFirst { it.instanceId == movedId }
                                                            val expectedIds = localQueue.map { it.instanceId }
                                                            if (from in currentLatest.indices && to in localQueue.indices && from != to) {
                                                                pendingExpectedOrderIds = expectedIds
                                                                latestOnMoveItem(from, to)
                                                            }
                                                            isDraggingAny = false
                                                        }
                                                    )
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DragHandle,
                                                        contentDescription = "Reorder ${item.title}",
                                                        tint = if (isDragging) cs.onSecondaryContainer else cs.onSurfaceVariant
                                                    )
                                                }
                                            } else {
                                                Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Lock,
                                                        contentDescription = "Queue locked",
                                                        tint = cs.onSurfaceVariant.copy(alpha = 0.45f),
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            Box(
                                                modifier = Modifier.size(48.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(26.dp)
                                                        .clip(CircleShape)
                                                        .background(if (isSelected) cs.primary else cs.surfaceContainerHighest),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isSelected) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = "Selected",
                                                            tint = cs.onPrimary,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Box(modifier = Modifier.size(58.dp)) {
                                            SonoraArtwork(
                                                contentUri = item.contentUri,
                                                filePath = item.filePath,
                                                albumId = item.albumId,
                                                contentDescription = item.title,
                                                shape = artShape,
                                                iconSize = 24.dp,
                                                maxDecodePx = ArtworkDiskCache.THUMB_MAX_PX,
                                                songId = item.trackId,
                                                lastModifiedMs = item.lastModifiedMs,
                                                sizeBytes = item.sizeBytes,
                                                modifier = Modifier.matchParentSize()
                                            )
                                            if (isCurrent && !isSelected) {
                                                Box(
                                                    modifier = Modifier
                                                        .matchParentSize()
                                                        .clip(artShape)
                                                        .background(cs.primary.copy(alpha = 0.34f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.GraphicEq,
                                                        contentDescription = "Now playing",
                                                        tint = cs.onPrimary,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            if (isCurrent) {
                                                Text(
                                                    text = "NOW PLAYING",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.ExtraBold,
                                                        letterSpacing = 0.8.sp
                                                    ),
                                                    color = cs.primary
                                                )
                                            }
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(
                                                    text = item.title,
                                                    style = (if (isCurrent) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall).copy(
                                                        fontWeight = if (isCurrent) heavyWeight else FontWeight.Bold
                                                    ),
                                                    color = titleColor,
                                                    maxLines = if (isCurrent && !reduceMotion) 1 else 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier
                                                        .weight(1f, fill = nextBadges.isNotEmpty())
                                                        .then(
                                                            if (isCurrent && !reduceMotion) Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                                            else Modifier
                                                        )
                                                )
                                                nextBadges.take(2).forEach { badge ->
                                                    Surface(shape = RoundedCornerShape(8.dp), color = badgeBg) {
                                                        Text(
                                                            text = badge,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = titleColor,
                                                            maxLines = 1,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (underLine.isNotBlank()) {
                                                Text(
                                                    text = underLine,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = subtitleColor,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        Column(
                                            horizontalAlignment = Alignment.End,
                                            verticalArrangement = Arrangement.Center
                                        ) {
                                            if (item.durationMs > 0L) {
                                                Text(
                                                    text = formatDuration(item.durationMs),
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = subtitleColor,
                                                    modifier = Modifier.padding(end = if (isSelectionMode) 10.dp else 4.dp)
                                                )
                                            }
                                            if (!isSelectionMode) {
                                                val songActions = com.example.core.ui.LocalSonoraSongActions.current
                                                IconButton(
                                                    enabled = !isDraggingAny,
                                                    onClick = {
                                                        val fallbackTrack = com.example.core.library.data.db.TrackEntity(
                                                            id = item.trackId,
                                                            contentUri = item.contentUri,
                                                            mediaStoreId = item.trackId,
                                                            displayName = item.title,
                                                            title = item.title,
                                                            artist = item.artist,
                                                            albumArtist = "",
                                                            album = item.album,
                                                            albumId = item.albumId,
                                                            genre = "",
                                                            composer = "",
                                                            year = null,
                                                            trackNumber = null,
                                                            discNumber = null,
                                                            durationMs = item.durationMs,
                                                            sizeBytes = item.sizeBytes,
                                                            mimeType = "audio/*",
                                                            formatExtension = "",
                                                            bitrateKbps = item.bitrateKbps,
                                                            sampleRateHz = item.sampleRateHz,
                                                            bitDepth = null,
                                                            folderPath = item.filePath.substringBeforeLast('/', ""),
                                                            folderName = item.filePath.substringBeforeLast('/', "").substringAfterLast('/', ""),
                                                            filePath = item.filePath,
                                                            dateAddedEpochSec = 0L,
                                                            lastModifiedMs = item.lastModifiedMs,
                                                            fingerprint = item.fingerprint,
                                                            normalizedSearchText = ""
                                                        )
                                                        songActions.open(
                                                            com.example.core.ui.SongActionRequest(
                                                                track = fallbackTrack,
                                                                isFromQueue = true,
                                                                onRemoveFromQueue = {
                                                                    val realIdx = latestQueue.indexOfFirst { it.instanceId == item.instanceId }
                                                                    if (realIdx >= 0) latestOnRemoveItem(realIdx)
                                                                }
                                                            )
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("queue_item_menu_${item.instanceId}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.MoreVert,
                                                        contentDescription = "Queue item options",
                                                        tint = cs.onSurfaceVariant,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            SonoraSelectionActionBar(
                selectedCount = selectedIds.size,
                totalCount = localQueue.size,
                onClear = { selectedIds = emptySet() },
                onSelectAll = { selectedIds = localQueue.mapTo(HashSet()) { it.instanceId } },
                onPlayNow = {
                    val firstId = selectedIds.firstOrNull()
                    val idx = queue.indexOfFirst { it.instanceId == firstId }
                    if (idx >= 0) onSelectIndex(idx)
                    selectedIds = emptySet()
                },
                onPlayNext = {
                    val items = queue.filter { it.instanceId in selectedIds }
                    if (items.isNotEmpty()) onPlayNextItems(items)
                    selectedIds = emptySet()
                },
                onAddToPlaylist = {
                    val items = queue.filter { it.instanceId in selectedIds }
                    if (items.isNotEmpty()) onAddToPlaylistItems(items)
                    selectedIds = emptySet()
                },
                onShare = {
                    val items = queue.filter { it.instanceId in selectedIds }
                    if (items.isNotEmpty()) {
                        val text = items.take(25).mapIndexed { i, q ->
                            "${i + 1}. ${q.title}" + if (q.artist.isNotBlank()) " — ${q.artist}" else ""
                        }.joinToString("\n")
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        runCatching { context.startActivity(Intent.createChooser(intent, "Share queue songs")) }
                    }
                    selectedIds = emptySet()
                },
                onRemove = { showConfirmRemove = true },
                removeLabel = "Remove",
                useRootOverlay = false
            )
    }

    if (showConfirmRemove && selectedIds.isNotEmpty()) {
        ConfirmRemoveSongsDialog(
            title = "Remove ${selectedIds.size} from queue?",
            message = "These songs will be removed from the current play queue. Your library files are unaffected.",
            confirmLabel = "Remove",
            onConfirm = {
                val indicesDesc = queue.indices.filter { queue[it].instanceId in selectedIds }.sortedDescending()
                indicesDesc.forEach { onRemoveItem(it) }
                selectedIds = emptySet()
            },
            onDismiss = { showConfirmRemove = false }
        )
    }

    if (showSimilarSheet) {
        SimilarTracksPreviewSheet(
            recommendations = similarRecommendations,
            loading = loadingSimilar,
            onConfirm = { tracks, playNext ->
                onAddSimilarTracks(tracks, playNext)
                showSimilarSheet = false
            },
            onDismiss = { showSimilarSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SimilarTracksPreviewSheet(
    recommendations: List<SimilarTrackRecommendation>,
    loading: Boolean,
    onConfirm: (List<TrackEntity>, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var checkedFps by remember(recommendations) {
        mutableStateOf<Set<String>>(recommendations.mapTo(HashSet()) { it.track.fingerprint })
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "More songs like this",
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black)
            )
            when {
                loading -> {
                    Text(
                        "Scoring your library offline...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                recommendations.isEmpty() -> {
                    Text(
                        "No similar tracks outside your queue yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(recommendations, key = { _, r -> r.track.fingerprint }) { idx, rec ->
                            val isChecked = rec.track.fingerprint in checkedFps
                            Surface(
                                shape = segmentedCardShape(idx, recommendations.size, 18.dp, 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                onClick = {
                                    checkedFps = if (isChecked) checkedFps - rec.track.fingerprint
                                    else checkedFps + rec.track.fingerprint
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            checkedFps = if (checked) checkedFps + rec.track.fingerprint
                                            else checkedFps - rec.track.fingerprint
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(
                                            rec.track.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            rec.track.artist.ifBlank { "Unknown artist" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            rec.reasons.take(3).forEach { reason ->
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Text(
                                                        reason,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    val selectedTracks = recommendations.filter { it.track.fingerprint in checkedFps }.map { it.track }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            enabled = selectedTracks.isNotEmpty(),
                            onClick = { onConfirm(selectedTracks, true) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Play next (${selectedTracks.size})")
                        }
                        Button(
                            enabled = selectedTracks.isNotEmpty(),
                            onClick = { onConfirm(selectedTracks, false) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Add to end")
                        }
                    }
                }
            }
        }
    }
}
