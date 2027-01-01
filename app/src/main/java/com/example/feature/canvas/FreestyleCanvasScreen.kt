package com.example.feature.canvas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.GroupWork
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.library.data.db.CanvasBoardEntity
import com.example.core.library.data.db.CanvasItemEntity
import com.example.core.library.data.db.CanvasItemType
import com.example.core.library.data.db.CanvasSizePreset
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.PlaylistEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.ui.CanvasAddRequest
import com.example.core.ui.SonoraArtwork
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Freestyle Canvas: unlimited pan/zoom board for arranging songs, collections, notes, and groups.
 * - Viewport culling keeps 300+ item boards responsive.
 * - Missing song files stay dimmed as "Unavailable" and automatically reconnect when restored.
 * - Persists boards, items, positions, colors, z-order, groups, and viewport/zoom in Room v8.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FreestyleCanvasScreen(
    boards: List<CanvasBoardEntity>,
    activeBoardId: Long,
    items: List<CanvasItemEntity>,
    tracks: List<TrackEntity>,
    playlists: List<PlaylistEntity>,
    moods: List<MoodEntity>,
    tags: List<TagEntity>,
    bottomPadding: Dp,
    onSelectBoard: (Long) -> Unit,
    onCreateBoard: (String) -> Unit,
    onRenameBoard: (CanvasBoardEntity, String) -> Unit,
    onDeleteBoard: (CanvasBoardEntity) -> Unit,
    onReorderBoards: (Int, Int) -> Unit,
    onSaveViewport: (Long, Float, Float, Float) -> Unit,
    onSaveItems: (Long, List<CanvasItemEntity>) -> Unit,
    onAddRequests: (Long, List<CanvasAddRequest>, Float, Float, Float) -> Unit,
    onOpenItem: (CanvasItemEntity) -> Unit,
    onPlayCollection: (CanvasItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val activeBoard = remember(boards, activeBoardId) {
        boards.firstOrNull { it.id == activeBoardId } ?: boards.firstOrNull()
    }
    val trackByFp = remember(tracks) { tracks.associateBy { it.fingerprint } }

    var viewportX by remember(activeBoard?.id) { mutableFloatStateOf(activeBoard?.viewportX ?: 0f) }
    var viewportY by remember(activeBoard?.id) { mutableFloatStateOf(activeBoard?.viewportY ?: 0f) }
    var zoom by remember(activeBoard?.id) { mutableFloatStateOf((activeBoard?.viewportZoom ?: 1f).coerceIn(CanvasGeometry.MIN_ZOOM, CanvasGeometry.MAX_ZOOM)) }

    var localItems by remember(activeBoard?.id) { mutableStateOf(items) }
    LaunchedEffect(items) { localItems = items }

    val undoStack = remember(activeBoard?.id) { CanvasUndoStack<List<CanvasItemEntity>>(maxDepth = 30) }
    var snapToGrid by remember { mutableStateOf(true) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedIds by remember(activeBoard?.id) { mutableStateOf<Set<Long>>(emptySet()) }
    var actionItem by remember { mutableStateOf<CanvasItemEntity?>(null) }
    var showBoardManager by remember { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var addDialogInitialTab by remember { mutableStateOf(CanvasItemType.SONG) }
    var fabExpanded by remember { mutableStateOf(false) }
    BackHandler(enabled = fabExpanded) { fabExpanded = false }
    var guides by remember { mutableStateOf<List<AlignmentGuide>>(emptyList()) }
    var boardWidthDp by remember { mutableFloatStateOf(380f) }
    var boardHeightDp by remember { mutableFloatStateOf(620f) }

    val latestBoardId by rememberUpdatedState(activeBoard?.id ?: 0L)
    val latestViewportX by rememberUpdatedState(viewportX)
    val latestViewportY by rememberUpdatedState(viewportY)
    val latestZoom by rememberUpdatedState(zoom)
    val latestLocalItems by rememberUpdatedState(localItems)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && latestBoardId > 0L) {
                onSaveViewport(latestBoardId, latestViewportX, latestViewportY, latestZoom)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            if (latestBoardId > 0L) {
                onSaveViewport(latestBoardId, latestViewportX, latestViewportY, latestZoom)
            }
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun commitItems(updated: List<CanvasItemEntity>, pushUndo: Boolean = true) {
        val bid = activeBoard?.id ?: return
        if (pushUndo) undoStack.pushSnapshot(localItems)
        localItems = updated
        onSaveItems(bid, updated)
    }

    val searchLower = searchQuery.trim().lowercase()
    val groups = remember(localItems) { localItems.filter { it.itemType == CanvasItemType.GROUP.id } }

    val visibleItems by remember(localItems, viewportX, viewportY, zoom, boardWidthDp, boardHeightDp) {
        derivedStateOf {
            localItems
                .filter {
                    CanvasGeometry.isVisibleInViewport(
                        item = it,
                        viewportX = viewportX,
                        viewportY = viewportY,
                        zoom = zoom,
                        screenWidthDp = boardWidthDp,
                        screenHeightDp = boardHeightDp
                    )
                }
                .sortedWith(
                    compareBy<CanvasItemEntity>(
                        { if (it.itemType == CanvasItemType.GROUP.id) 0 else 1 },
                        { it.zIndex },
                        { it.id }
                    )
                )
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("freestyle_canvas_screen")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top board switcher + quick tools
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    boards.forEach { board ->
                        val selected = board.id == activeBoard?.id
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectBoard(board.id) },
                            label = { Text(board.name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { showBoardManager = true },
                        leadingIcon = { Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Boards") }
                    )
                }
            }

            // Canvas utility toolbar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IconButton(
                    enabled = undoStack.canUndo,
                    onClick = {
                        undoStack.undo(localItems)?.let { prev ->
                            localItems = prev
                            activeBoard?.id?.let { onSaveItems(it, prev) }
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Undo, contentDescription = "Undo canvas change")
                }
                IconButton(
                    enabled = undoStack.canRedo,
                    onClick = {
                        undoStack.redo(localItems)?.let { next ->
                            localItems = next
                            activeBoard?.id?.let { onSaveItems(it, next) }
                        }
                    }
                ) {
                    Icon(Icons.Rounded.Redo, contentDescription = "Redo canvas change")
                }
                IconButton(onClick = { snapToGrid = !snapToGrid }) {
                    Icon(
                        Icons.Rounded.GridOn,
                        contentDescription = if (snapToGrid) "Disable snap to grid" else "Enable snap to grid",
                        tint = if (snapToGrid) cs.primary else cs.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showSearch = !showSearch; if (!showSearch) searchQuery = "" }) {
                    Icon(
                        Icons.Rounded.Search,
                        contentDescription = "Search board",
                        tint = if (showSearch) cs.primary else cs.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = {
                        val fit = CanvasGeometry.fitAllBounds(localItems, boardWidthDp, boardHeightDp)
                        viewportX = fit.viewportX
                        viewportY = fit.viewportY
                        zoom = fit.zoom
                        activeBoard?.id?.let { onSaveViewport(it, viewportX, viewportY, zoom) }
                    }
                ) {
                    Icon(Icons.Rounded.FitScreen, contentDescription = "Fit all cards")
                }
                IconButton(
                    onClick = {
                        viewportX = 0f
                        viewportY = 0f
                        zoom = 1f
                        activeBoard?.id?.let { onSaveViewport(it, 0f, 0f, 1f) }
                    }
                ) {
                    Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Reset view")
                }
                Spacer(modifier = Modifier.weight(1f))
                if (selectedIds.isNotEmpty()) {
                    FilledTonalIconButton(
                        onClick = {
                            val remaining = localItems.filterNot { it.id in selectedIds }
                            commitItems(remaining)
                            selectedIds = emptySet()
                        }
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Remove selected cards")
                    }
                    IconButton(onClick = { selectedIds = emptySet() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                    }
                }
            }

            if (showSearch) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search cards on this board") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        val hit = localItems.firstOrNull {
                            searchLower.isNotEmpty() && (
                                it.title.lowercase().contains(searchLower) ||
                                    it.subtitle.lowercase().contains(searchLower) ||
                                    it.noteText.lowercase().contains(searchLower)
                                )
                        }
                        if (hit != null) {
                            IconButton(
                                onClick = {
                                    viewportX = boardWidthDp * 0.5f - (hit.posX + hit.widthDp * 0.5f) * zoom
                                    viewportY = boardHeightDp * 0.5f - (hit.posY + hit.heightDp * 0.5f) * zoom
                                }
                            ) {
                                Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "Jump to match")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            // Infinite Pan/Zoom Surface
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    .background(cs.surfaceContainerLowest)
                    .pointerInput(activeBoard?.id) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            val oldZoom = zoom
                            val nextZoom = (oldZoom * gestureZoom).coerceIn(CanvasGeometry.MIN_ZOOM, CanvasGeometry.MAX_ZOOM)
                            val panXDp = with(density) { pan.x.toDp().value }
                            val panYDp = with(density) { pan.y.toDp().value }
                            viewportX += panXDp
                            viewportY += panYDp
                            zoom = nextZoom
                        }
                    }
            ) {
                boardWidthDp = maxWidth.value
                boardHeightDp = maxHeight.value
                val dotColor = cs.onSurface.copy(alpha = 0.08f)
                val guideColor = cs.primary

                // Background dot grid + alignment guides
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stepPx = (CanvasGeometry.GRID_STEP_DP * zoom).dp.toPx().coerceAtLeast(12f)
                    val offsetX = ((viewportX * zoom).dp.toPx() % stepPx + stepPx) % stepPx
                    val offsetY = ((viewportY * zoom).dp.toPx() % stepPx + stepPx) % stepPx
                    var x = offsetX
                    while (x < size.width) {
                        var y = offsetY
                        while (y < size.height) {
                            drawCircle(dotColor, radius = 1.5.dp.toPx(), center = Offset(x, y))
                            y += stepPx
                        }
                        x += stepPx
                    }
                    guides.forEach { g ->
                        if (g.isVertical) {
                            val px = (viewportX + g.position * zoom).dp.toPx()
                            drawLine(guideColor, Offset(px, 0f), Offset(px, size.height), strokeWidth = 1.5.dp.toPx())
                        } else {
                            val py = (viewportY + g.position * zoom).dp.toPx()
                            drawLine(guideColor, Offset(0f, py), Offset(size.width, py), strokeWidth = 1.5.dp.toPx())
                        }
                    }
                }

                if (localItems.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.DashboardCustomize,
                            contentDescription = null,
                            tint = cs.primary,
                            modifier = Modifier.size(48.dp)
                        )
                        Text("Your Freestyle Canvas", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "Arrange songs, albums, playlists, moods, notes, and groups freely. Long-press any card to drag it.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { addDialogInitialTab = CanvasItemType.SONG; showAddDialog = true }) {
                                Text("Add song")
                            }
                            FilledTonalButton(onClick = { addDialogInitialTab = CanvasItemType.NOTE; showAddDialog = true }) {
                                Text("Add note")
                            }
                            FilledTonalButton(onClick = { addDialogInitialTab = CanvasItemType.GROUP; showAddDialog = true }) {
                                Text("Add group")
                            }
                        }
                    }
                }

                // Render only visible cards (viewport culling)
                visibleItems.forEach { item ->
                    val type = CanvasItemType.fromId(item.itemType)
                    val matchedTrack = if (type == CanvasItemType.SONG) trackByFp[item.stableRef] else null
                    val isUnavailable = type == CanvasItemType.SONG && matchedTrack == null
                    val isSelected = item.id in selectedIds
                    val isSearchMatch = searchLower.isNotEmpty() && (
                        item.title.lowercase().contains(searchLower) ||
                            item.subtitle.lowercase().contains(searchLower) ||
                            item.noteText.lowercase().contains(searchLower)
                        )

                    val screenX = with(density) { (viewportX + item.posX * zoom).dp.roundToPx() }
                    val screenY = with(density) { (viewportY + item.posY * zoom).dp.roundToPx() }

                    CanvasCard(
                        item = item,
                        type = type,
                        isUnavailable = isUnavailable,
                        isSelected = isSelected,
                        isSearchMatch = isSearchMatch,
                        zoom = zoom,
                        modifier = Modifier
                            .offset { IntOffset(screenX, screenY) }
                            .zIndex(if (type == CanvasItemType.GROUP) 0f else 1f + item.zIndex * 0.01f)
                            .width((item.widthDp * zoom).dp)
                            .height((item.heightDp * zoom).dp)
                            .semantics {
                                customActions = listOf(
                                    CustomAccessibilityAction("Move right") {
                                        commitItems(localItems.map { if (it.id == item.id) it.copy(posX = it.posX + 24f) else it }); true
                                    },
                                    CustomAccessibilityAction("Move left") {
                                        commitItems(localItems.map { if (it.id == item.id) it.copy(posX = it.posX - 24f) else it }); true
                                    },
                                    CustomAccessibilityAction("Move up") {
                                        commitItems(localItems.map { if (it.id == item.id) it.copy(posY = it.posY - 24f) else it }); true
                                    },
                                    CustomAccessibilityAction("Move down") {
                                        commitItems(localItems.map { if (it.id == item.id) it.copy(posY = it.posY + 24f) else it }); true
                                    },
                                    CustomAccessibilityAction("Remove from canvas") {
                                        commitItems(localItems.filterNot { it.id == item.id }); true
                                    }
                                )
                            }
                            .pointerInput(item.id, snapToGrid, selectedIds) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        undoStack.pushSnapshot(localItems)
                                    },
                                    onDragCancel = {
                                        guides = emptyList()
                                    },
                                    onDragEnd = {
                                        guides = emptyList()
                                        val snapped = localItems.map { cur ->
                                            if (cur.id == item.id || cur.id in selectedIds || (type == CanvasItemType.GROUP && cur.groupId == item.id)) {
                                                cur.copy(
                                                    posX = CanvasGeometry.snapToGrid(cur.posX, snapToGrid),
                                                    posY = CanvasGeometry.snapToGrid(cur.posY, snapToGrid)
                                                )
                                            } else cur
                                        }
                                        localItems = snapped
                                        activeBoard?.id?.let { onSaveItems(it, snapped) }
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        val dxDp = with(density) { dragAmount.x.toDp().value } / zoom
                                        val dyDp = with(density) { dragAmount.y.toDp().value } / zoom
                                        // Gentle edge auto-pan when dragging close to viewport borders
                                        val posXScreen = viewportX + (item.posX + dxDp) * zoom
                                        val posYScreen = viewportY + (item.posY + dyDp) * zoom
                                        if (posXScreen < 24f) viewportX += 6f
                                        if (posXScreen > boardWidthDp - 96f) viewportX -= 6f
                                        if (posYScreen < 24f) viewportY += 6f
                                        if (posYScreen > boardHeightDp - 120f) viewportY -= 6f

                                        val movingIds = buildSet {
                                            add(item.id)
                                            if (item.id in selectedIds) addAll(selectedIds)
                                            if (type == CanvasItemType.GROUP) {
                                                localItems.filter { it.groupId == item.id }.forEach { add(it.id) }
                                            }
                                        }
                                        val nextList = localItems.map { cur ->
                                            if (cur.id in movingIds) {
                                                cur.copy(posX = cur.posX + dxDp, posY = cur.posY + dyDp)
                                            } else cur
                                        }
                                        localItems = nextList
                                        val movedPrimary = nextList.firstOrNull { it.id == item.id }
                                        guides = if (movedPrimary != null) {
                                            CanvasGeometry.findAlignmentGuides(
                                                dragged = movedPrimary,
                                                others = nextList.filterNot { it.id in movingIds }
                                            )
                                        } else emptyList()
                                    }
                                )
                            }
                            .combinedClickable(
                                onClick = {
                                    if (selectedIds.isNotEmpty()) {
                                        selectedIds = if (isSelected) selectedIds - item.id else selectedIds + item.id
                                    } else if (type == CanvasItemType.NOTE || type == CanvasItemType.GROUP) {
                                        actionItem = item
                                    } else if (!isUnavailable) {
                                        onOpenItem(item)
                                    }
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    actionItem = item
                                }
                            )
                    ) {
                        if (type.isCollection && !isUnavailable) {
                            IconButton(
                                onClick = { onPlayCollection(item) },
                                modifier = Modifier.align(Alignment.BottomEnd)
                            ) {
                                Surface(shape = CircleShape, color = cs.primary, modifier = Modifier.size(30.dp)) {
                                    Icon(
                                        Icons.Rounded.PlayArrow,
                                        contentDescription = "Play ${item.title}",
                                        tint = cs.onPrimary,
                                        modifier = Modifier.padding(4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Outside-tap scrim while expandable FAB menu is open
        AnimatedVisibility(
            visible = fabExpanded,
            enter = fadeIn(spring()),
            exit = fadeOut(spring()),
            modifier = Modifier.fillMaxSize().zIndex(40f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.28f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { fabExpanded = false }
                    )
            )
        }

        // Expandable M3 FAB menu with 5 labelled items: Song, Album, Playlist, Note, More
        val fabItems = remember {
            listOf(
                Triple("Song", Icons.Rounded.MusicNote, CanvasItemType.SONG),
                Triple("Album", Icons.Rounded.Album, CanvasItemType.ALBUM),
                Triple("Playlist", Icons.Rounded.PlaylistPlay, CanvasItemType.PLAYLIST),
                Triple("Note", Icons.Rounded.StickyNote2, CanvasItemType.NOTE),
                Triple("More", Icons.Rounded.DashboardCustomize, CanvasItemType.GROUP)
            )
        }
        val fabRotation by animateFloatAsState(
            targetValue = if (fabExpanded) 45f else 0f,
            animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
            label = "canvas_fab_rot"
        )
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = bottomPadding + 16.dp)
                .zIndex(50f)
        ) {
            AnimatedVisibility(
                visible = fabExpanded,
                enter = fadeIn(spring()) + scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = 0.68f)),
                exit = fadeOut(spring()) + scaleOut(targetScale = 0.85f)
            ) {
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    fabItems.forEach { (label, icon, targetType) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .clickable {
                                    fabExpanded = false
                                    addDialogInitialTab = targetType
                                    showAddDialog = true
                                }
                                .testTag("canvas_fab_item_${label.lowercase()}")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = cs.surfaceContainerHigh,
                                shadowElevation = 3.dp
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = cs.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                            SmallFloatingActionButton(
                                onClick = {
                                    fabExpanded = false
                                    addDialogInitialTab = targetType
                                    showAddDialog = true
                                },
                                containerColor = cs.secondaryContainer,
                                contentColor = cs.onSecondaryContainer
                            ) {
                                Icon(icon, contentDescription = "Add $label")
                            }
                        }
                    }
                }
            }
            FloatingActionButton(
                onClick = { fabExpanded = !fabExpanded },
                modifier = Modifier.testTag("canvas_add_fab")
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = if (fabExpanded) "Close add menu" else "Add item to canvas",
                    modifier = Modifier.graphicsLayer { rotationZ = fabRotation }
                )
            }
        }
    }

    if (showBoardManager) {
        CanvasBoardManagerDialog(
            boards = boards,
            activeBoardId = activeBoard?.id ?: 0L,
            onSelect = onSelectBoard,
            onCreate = onCreateBoard,
            onRename = onRenameBoard,
            onDelete = onDeleteBoard,
            onReorder = onReorderBoards,
            onDismiss = { showBoardManager = false }
        )
    }

    if (showAddDialog && activeBoard != null) {
        CanvasAddItemsDialog(
            initialTab = addDialogInitialTab,
            tracks = tracks,
            playlists = playlists,
            moods = moods,
            tags = tags,
            onAddRequests = { reqs ->
                onAddRequests(activeBoard.id, reqs, viewportX, viewportY, zoom)
            },
            onDismiss = { showAddDialog = false }
        )
    }

    actionItem?.let { target ->
        CanvasCardActionSheet(
            item = target,
            groups = groups,
            onResize = { preset ->
                commitItems(localItems.map {
                    if (it.id == target.id) it.copy(
                        sizePreset = preset.id,
                        widthDp = preset.defaultWidthDp,
                        heightDp = preset.defaultHeightDp
                    ) else it
                })
                actionItem = localItems.firstOrNull { it.id == target.id }
            },
            onColorChange = { argb ->
                commitItems(localItems.map { if (it.id == target.id) it.copy(colorArgb = argb) else it })
                actionItem = localItems.firstOrNull { it.id == target.id }
            },
            onBringToFront = {
                val maxZ = localItems.maxOfOrNull { it.zIndex } ?: 0
                commitItems(localItems.map { if (it.id == target.id) it.copy(zIndex = maxZ + 1) else it })
            },
            onSendToBack = {
                val minZ = localItems.minOfOrNull { it.zIndex } ?: 0
                commitItems(localItems.map { if (it.id == target.id) it.copy(zIndex = minZ - 1) else it })
            },
            onDuplicate = {
                val dup = target.copy(
                    id = 0L,
                    posX = target.posX + 24f,
                    posY = target.posY + 24f,
                    zIndex = (localItems.maxOfOrNull { it.zIndex } ?: 0) + 1
                )
                commitItems(localItems + dup)
            },
            onAssignGroup = { gid ->
                commitItems(localItems.map { if (it.id == target.id) it.copy(groupId = gid) else it })
                actionItem = localItems.firstOrNull { it.id == target.id }
            },
            onUpdateNote = { title, body ->
                commitItems(localItems.map { if (it.id == target.id) it.copy(title = title, noteText = body) else it })
            },
            onRemove = {
                commitItems(localItems.filterNot { it.id == target.id })
            },
            onDismiss = { actionItem = null }
        )
    }
}

@Composable
private fun CanvasCard(
    item: CanvasItemEntity,
    type: CanvasItemType,
    isUnavailable: Boolean,
    isSelected: Boolean,
    isSearchMatch: Boolean,
    zoom: Float,
    modifier: Modifier = Modifier,
    trailingOverlay: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {}
) {
    val cs = MaterialTheme.colorScheme
    val bgColor = when {
        type == CanvasItemType.GROUP -> (item.colorArgb?.let { Color(it.toInt()) } ?: cs.surfaceContainerHigh).copy(alpha = 0.28f)
        item.colorArgb != null -> Color(item.colorArgb.toInt())
        else -> cs.surfaceContainerHigh
    }
    val fgColor = if (item.colorArgb != null && type != CanvasItemType.GROUP) Color.White else cs.onSurface
    val subColor = if (item.colorArgb != null && type != CanvasItemType.GROUP) Color.White.copy(alpha = 0.8f) else cs.onSurfaceVariant
    val border = when {
        isSelected -> BorderStroke(2.5.dp, cs.primary)
        isSearchMatch -> BorderStroke(2.5.dp, cs.tertiary)
        type == CanvasItemType.GROUP -> BorderStroke(1.5.dp, cs.outline.copy(alpha = 0.65f))
        else -> BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.4f))
    }
    val icon: ImageVector = when (type) {
        CanvasItemType.SONG -> Icons.Rounded.MusicNote
        CanvasItemType.ALBUM -> Icons.Rounded.Album
        CanvasItemType.ARTIST -> Icons.Rounded.Person
        CanvasItemType.PLAYLIST, CanvasItemType.SMART_PLAYLIST -> Icons.Rounded.PlaylistPlay
        CanvasItemType.GENRE -> Icons.Rounded.Label
        CanvasItemType.FOLDER -> Icons.Rounded.Folder
        CanvasItemType.MOOD -> Icons.Rounded.Mood
        CanvasItemType.TAG -> Icons.Rounded.Label
        CanvasItemType.NOTE -> Icons.Rounded.StickyNote2
        CanvasItemType.GROUP -> Icons.Rounded.GroupWork
    }

    Surface(
        shape = RoundedCornerShape(if (type == CanvasItemType.GROUP) 22.dp else 16.dp),
        color = bgColor,
        border = border,
        shadowElevation = if (type == CanvasItemType.GROUP) 0.dp else 3.dp,
        modifier = modifier.alpha(if (isUnavailable) 0.52f else 1f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (type == CanvasItemType.GROUP) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(icon, contentDescription = null, tint = cs.primary, modifier = Modifier.size(16.dp))
                    Text(item.title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = cs.onSurface, maxLines = 1)
                }
            } else if (type == CanvasItemType.NOTE) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(item.title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = fgColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (item.noteText.isNotBlank()) {
                        Text(item.noteText, style = MaterialTheme.typography.bodySmall, color = subColor, maxLines = 4, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!item.artUri.isNullOrBlank() || !item.artFilePath.isNullOrBlank() || (item.artAlbumId ?: 0L) > 0L) {
                        SonoraArtwork(
                            contentUri = item.artUri,
                            filePath = item.artFilePath,
                            albumId = item.artAlbumId,
                            contentDescription = item.title,
                            shape = RoundedCornerShape(10.dp),
                            maxDecodePx = 160,
                            modifier = Modifier.size((44f * zoom.coerceIn(0.6f, 1.3f)).dp)
                        )
                    } else {
                        Surface(shape = RoundedCornerShape(10.dp), color = cs.primaryContainer.copy(alpha = 0.7f), modifier = Modifier.size((40f * zoom.coerceIn(0.6f, 1.3f)).dp)) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(icon, contentDescription = null, tint = cs.onPrimaryContainer, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.title, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = fgColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        if (isUnavailable) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = cs.error, modifier = Modifier.size(12.dp))
                                Text("Unavailable", style = MaterialTheme.typography.labelSmall, color = cs.error, maxLines = 1)
                            }
                        } else if (item.subtitle.isNotBlank()) {
                            Text(item.subtitle, style = MaterialTheme.typography.labelSmall, color = subColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
            trailingOverlay()
        }
    }
}
