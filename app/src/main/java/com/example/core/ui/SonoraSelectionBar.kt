package com.example.core.ui

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity

/**
 * Snapshot of the active multi-select pill bar hoisted to the app root so that
 * enter/exit animations survive when `selectedCount` drops to 0 and never get cut off.
 */
@Immutable
data class SonoraSelectionBarData(
    val ownerId: Any,
    val selectedCount: Int,
    val totalCount: Int,
    val onClear: () -> Unit,
    val onSelectAll: () -> Unit,
    val onPlayNow: (() -> Unit)? = null,
    val onPlayNext: (() -> Unit)? = null,
    val onAddToQueue: (() -> Unit)? = null,
    val onAddToPlaylist: (() -> Unit)? = null,
    val onAddToCanvas: (() -> Unit)? = null,
    val onToggleFavorite: (() -> Unit)? = null,
    val favoriteLabel: String = "Favorite",
    val isAllFavorited: Boolean = false,
    val onEditTags: (() -> Unit)? = null,
    val onShare: (() -> Unit)? = null,
    val onRemove: (() -> Unit)? = null,
    val removeLabel: String = "Remove",
    val onInvertSelection: (() -> Unit)? = null,
    val onRateSelected: (() -> Unit)? = null,
    val onShowInfo: (() -> Unit)? = null,
    val onMergePlaylists: (() -> Unit)? = null,
    val onDeleteFromDevice: (() -> Unit)? = null
)

@Stable
class SonoraSelectionHostState {
    var visible by mutableStateOf(false)
        private set
    var data by mutableStateOf<SonoraSelectionBarData?>(null)
        private set

    fun update(next: SonoraSelectionBarData) {
        if (next.selectedCount > 0) {
            data = next
            visible = true
        } else if (data?.ownerId == next.ownerId) {
            // Keep last `data` so exit animation renders the previous count/actions cleanly.
            visible = false
        }
    }

    fun release(ownerId: Any) {
        if (data?.ownerId == ownerId) {
            visible = false
        }
    }

    fun forceClear() {
        data?.onClear?.invoke()
        visible = false
    }
}

val LocalSonoraSelectionHostState = compositionLocalOf<SonoraSelectionHostState?> { null }

/**
 * Legacy slot preserved for binary/source compatibility with any screen referencing it.
 */
val LocalSonoraSelectionOverlaySlot = compositionLocalOf<MutableState<(@Composable () -> Unit)?>?> { null }

/**
 * Root-hosted floating 64dp multi-select pill bar replacing the bottom bar with:
 * - Enter: slide up from below + scale 0.85 -> 1 + fade, spring(dampingRatio = 0.65f, stiffness = 400f)
 * - Exit: reverse in 200ms
 * - Animated count number rolling up/down on change
 * - Contents: Close, "N selected", Play next, Add to playlist, Share, More
 */
@Composable
fun SonoraSelectionBarOverlayHost(
    hostState: SonoraSelectionHostState,
    modifier: Modifier = Modifier
) {
    val activeData = hostState.data
    AnimatedVisibility(
        visible = hostState.visible && activeData != null,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f)
        ) + scaleIn(
            initialScale = 0.85f,
            animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f)
        ) + fadeIn(
            animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f)
        ),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = 200)
        ) + scaleOut(
            targetScale = 0.85f,
            animationSpec = tween(durationMillis = 200)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 200)
        ),
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .zIndex(95f)
    ) {
        if (activeData != null) {
            SonoraSelectionPillContent(data = activeData)
        }
    }
}

/**
 * Publishes multi-select state to the app root [SonoraSelectionBarOverlayHost] (replacing the bottom bar)
 * when hosted inside the main shell, or renders inline with the exact same animation inside modal sheets.
 */
@Composable
fun SonoraSelectionActionBar(
    selectedCount: Int,
    totalCount: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onPlayNow: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onAddToCanvas: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    favoriteLabel: String = "Favorite",
    isAllFavorited: Boolean = false,
    onEditTags: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String = "Remove",
    onInvertSelection: (() -> Unit)? = null,
    onRateSelected: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null,
    onMergePlaylists: (() -> Unit)? = null,
    onDeleteFromDevice: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    useRootOverlay: Boolean = true
) {
    val ownerId = remember { Any() }
    val hostState = if (useRootOverlay) LocalSonoraSelectionHostState.current else null
    val barData = SonoraSelectionBarData(
        ownerId = ownerId,
        selectedCount = selectedCount,
        totalCount = totalCount,
        onClear = onClear,
        onSelectAll = onSelectAll,
        onPlayNow = onPlayNow,
        onPlayNext = onPlayNext,
        onAddToQueue = onAddToQueue,
        onAddToPlaylist = onAddToPlaylist,
        onAddToCanvas = onAddToCanvas,
        onToggleFavorite = onToggleFavorite,
        favoriteLabel = favoriteLabel,
        isAllFavorited = isAllFavorited,
        onEditTags = onEditTags,
        onShare = onShare,
        onRemove = onRemove,
        removeLabel = removeLabel,
        onInvertSelection = onInvertSelection,
        onRateSelected = onRateSelected,
        onShowInfo = onShowInfo,
        onMergePlaylists = onMergePlaylists,
        onDeleteFromDevice = onDeleteFromDevice
    )

    if (hostState != null) {
        SideEffect {
            hostState.update(barData)
        }
        DisposableEffect(hostState, ownerId) {
            onDispose {
                hostState.release(ownerId)
            }
        }
    } else {
        AnimatedVisibility(
            visible = selectedCount > 0,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f)
            ) + scaleIn(
                initialScale = 0.85f,
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f)
            ) + fadeIn(
                animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f)
            ),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = tween(durationMillis = 200)
            ) + scaleOut(
                targetScale = 0.85f,
                animationSpec = tween(durationMillis = 200)
            ) + fadeOut(
                animationSpec = tween(durationMillis = 200)
            ),
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .zIndex(80f)
        ) {
            SonoraSelectionPillContent(data = barData)
        }
    }
}

@Composable
private fun SonoraSelectionPillContent(
    data: SonoraSelectionBarData,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    var moreExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = CircleShape,
        color = cs.surfaceContainerHighest,
        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.45f)),
        shadowElevation = 6.dp,
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .testTag("selection_action_bar")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left group: Close + animated "N selected"
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = data.onClear,
                    modifier = Modifier.testTag("selection_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        tint = cs.onSurface
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AnimatedContent(
                        targetState = data.selectedCount,
                        transitionSpec = {
                            if (targetState >= initialState) {
                                (slideInVertically { it } + fadeIn(tween(140))) togetherWith
                                    (slideOutVertically { -it } + fadeOut(tween(120)))
                            } else {
                                (slideInVertically { -it } + fadeIn(tween(140))) togetherWith
                                    (slideOutVertically { it } + fadeOut(tween(120)))
                            }
                        },
                        label = "selection_count_anim"
                    ) { count ->
                        Text(
                            text = "$count",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                            color = cs.onSurface,
                            maxLines = 1,
                            modifier = Modifier.testTag("selection_count_number")
                        )
                    }
                    Text(
                        text = "selected",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right group: Play next, Add to playlist, Share, More
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    enabled = data.onPlayNext != null,
                    onClick = { data.onPlayNext?.invoke() },
                    modifier = Modifier.testTag("sel_play_next")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QueuePlayNext,
                        contentDescription = "Play next",
                        tint = if (data.onPlayNext != null) cs.onSurface else cs.onSurface.copy(alpha = 0.38f)
                    )
                }
                IconButton(
                    enabled = data.onAddToPlaylist != null,
                    onClick = { data.onAddToPlaylist?.invoke() },
                    modifier = Modifier.testTag("sel_add_playlist")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = "Add to playlist",
                        tint = if (data.onAddToPlaylist != null) cs.onSurface else cs.onSurface.copy(alpha = 0.38f)
                    )
                }
                IconButton(
                    enabled = data.onShare != null,
                    onClick = { data.onShare?.invoke() },
                    modifier = Modifier.testTag("sel_share")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share",
                        tint = if (data.onShare != null) cs.onSurface else cs.onSurface.copy(alpha = 0.38f)
                    )
                }
                Box {
                    IconButton(
                        onClick = { moreExpanded = true },
                        modifier = Modifier.testTag("sel_more")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More actions",
                            tint = cs.onSurface
                        )
                    }
                    DropdownMenu(
                        expanded = moreExpanded,
                        onDismissRequest = { moreExpanded = false }
                    ) {
                        val allSelected = data.selectedCount >= data.totalCount && data.totalCount > 0
                        DropdownMenuItem(
                            text = { Text(if (allSelected) "Clear selection" else "Select all (${data.totalCount})") },
                            leadingIcon = { Icon(Icons.Rounded.SelectAll, contentDescription = null) },
                            onClick = {
                                moreExpanded = false
                                if (allSelected) data.onClear() else data.onSelectAll()
                            },
                            modifier = Modifier.testTag("selection_select_all_button")
                        )
                        data.onPlayNow?.let { fn ->
                            DropdownMenuItem(
                                text = { Text("Play now") },
                                leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_play_now")
                            )
                        }
                        data.onAddToQueue?.let { fn ->
                            DropdownMenuItem(
                                text = { Text("Add to queue") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_add_queue")
                            )
                        }
                        data.onAddToCanvas?.let { fn ->
                            DropdownMenuItem(
                                text = { Text("Add to Freestyle Canvas") },
                                leadingIcon = { Icon(Icons.Rounded.DashboardCustomize, contentDescription = null) },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_add_canvas")
                            )
                        }
                        data.onToggleFavorite?.let { fn ->
                            DropdownMenuItem(
                                text = { Text(data.favoriteLabel) },
                                leadingIcon = {
                                    Icon(
                                        if (data.isAllFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = null
                                    )
                                },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_toggle_fav")
                            )
                        }
                        data.onEditTags?.let { fn ->
                            DropdownMenuItem(
                                text = { Text("Edit tags") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_edit_tags")
                            )
                        }
                        data.onInvertSelection?.let { fn ->
                            DropdownMenuItem(
                                text = { Text("Invert selection") },
                                leadingIcon = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_invert")
                            )
                        }
                        data.onRateSelected?.let { fn ->
                            DropdownMenuItem(
                                text = { Text("Rate selected") },
                                leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null) },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_rate")
                            )
                        }
                        data.onMergePlaylists?.let { fn ->
                            DropdownMenuItem(
                                text = { Text("Merge into playlist") },
                                leadingIcon = { Icon(Icons.Rounded.MergeType, contentDescription = null) },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_merge_playlists")
                            )
                        }
                        data.onShowInfo?.let { fn ->
                            DropdownMenuItem(
                                text = { Text("Show selection info") },
                                leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_info")
                            )
                        }
                        data.onRemove?.let { fn ->
                            DropdownMenuItem(
                                text = { Text(data.removeLabel, color = cs.error) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = cs.error) },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_remove")
                            )
                        }
                        data.onDeleteFromDevice?.let { fn ->
                            DropdownMenuItem(
                                text = { Text("Delete from device", color = cs.error) },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = cs.error) },
                                onClick = { moreExpanded = false; fn() },
                                modifier = Modifier.testTag("sel_delete_device")
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable sheet allowing users to pick an existing playlist OR create a brand new one
 * and add the selected songs immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    playlists: List<PlaylistSummary>,
    songCount: Int,
    onPickPlaylist: (Long) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newName by remember { mutableStateOf("") }
    val manualPlaylists = remember(playlists) { playlists.filter { !it.isSmart } }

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
                text = "Add $songCount ${if (songCount == 1) "song" else "songs"} to playlist",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New playlist name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("add_to_pl_new_input")
                )
                FilledTonalButton(
                    enabled = newName.isNotBlank(),
                    onClick = {
                        onCreateAndAdd(newName.trim())
                        onDismiss()
                    },
                    modifier = Modifier.heightIn(min = 52.dp).testTag("add_to_pl_create_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Create")
                }
            }

            if (manualPlaylists.isEmpty()) {
                Text(
                    text = "No manual playlists yet — create one above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(manualPlaylists, key = { _, p -> p.id }) { idx, pl ->
                        Surface(
                            shape = segmentedCardShape(idx, manualPlaylists.size, 20.dp, 6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            onClick = {
                                onPickPlaylist(pl.id)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pl.name,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pl.trackCount} tracks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

/**
 * Confirmation dialog for removing selected songs from a playlist, queue, or hiding them.
 */
@Composable
fun ConfirmRemoveSongsDialog(
    title: String,
    message: String,
    confirmLabel: String = "Remove",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                onClick = {
                    onConfirm()
                    onDismiss()
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

fun shareTracks(context: Context, tracks: List<TrackEntity>) {
    if (tracks.isEmpty()) return
    val text = buildString {
        if (tracks.size == 1) {
            val t = tracks.first()
            append(t.title.ifBlank { t.displayName })
            if (t.artist.isNotBlank()) append(" — ${t.artist}")
            if (t.album.isNotBlank()) append(" (${t.album})")
        } else {
            append("${tracks.size} songs from Sonata:\n")
            tracks.take(25).forEachIndexed { idx, t ->
                append("${idx + 1}. ${t.title.ifBlank { t.displayName }}")
                if (t.artist.isNotBlank()) append(" — ${t.artist}")
                append("\n")
            }
            if (tracks.size > 25) append("...and ${tracks.size - 25} more")
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text.trim())
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share songs"))
    }
}
