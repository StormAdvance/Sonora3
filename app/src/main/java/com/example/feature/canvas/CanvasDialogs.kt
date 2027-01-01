package com.example.feature.canvas

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlipToBack
import androidx.compose.material.icons.rounded.FlipToFront
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.library.data.db.CanvasBoardEntity
import com.example.core.library.data.db.CanvasItemEntity
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import com.example.core.library.data.db.CanvasItemType
import com.example.core.library.data.db.CanvasSizePreset
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.PlaylistEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.ui.CanvasAddRequest

val CanvasColorSwatches: List<Pair<String, Long?>> = listOf(
    "Default" to null,
    "Ocean" to 0xFF1F4E79L,
    "Teal" to 0xFF1A5E63L,
    "Sage" to 0xFF2E5E4EL,
    "Amber" to 0xFF7A5218L,
    "Coral" to 0xFF7E3A3AL,
    "Berry" to 0xFF6B2D5CL,
    "Indigo" to 0xFF393E75L,
    "Slate" to 0xFF3F4A59L
)

@Composable
fun CanvasBoardManagerDialog(
    boards: List<CanvasBoardEntity>,
    activeBoardId: Long,
    onSelect: (Long) -> Unit,
    onCreate: (String) -> Unit,
    onRename: (CanvasBoardEntity, String) -> Unit,
    onDelete: (CanvasBoardEntity) -> Unit,
    onReorder: (Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var editingBoard by remember { mutableStateOf<CanvasBoardEntity?>(null) }
    var editDraft by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage boards") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("New board name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        enabled = newName.isNotBlank(),
                        onClick = {
                            onCreate(newName.trim())
                            newName = ""
                        }
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Create board")
                    }
                }
                val boardListState = rememberLazyListState()
                val boardReorderState = rememberReorderableLazyListState(boardListState) { from, to ->
                    onReorder(from.index, to.index)
                }
                LazyColumn(
                    state = boardListState,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    itemsIndexed(boards, key = { _, b -> b.id }) { _, board ->
                        ReorderableItem(boardReorderState, key = board.id) { isDragging ->
                            val isActive = board.id == activeBoardId
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isActive) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                                shadowElevation = if (isDragging) 6.dp else 0.dp,
                                onClick = { onSelect(board.id); onDismiss() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 4.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {},
                                        modifier = Modifier.draggableHandle()
                                    ) {
                                        Icon(
                                            Icons.Rounded.DragHandle,
                                            contentDescription = "Drag to reorder ${board.name}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Text(
                                        board.name,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(onClick = { editingBoard = board; editDraft = board.name }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Rename board", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        enabled = boards.size > 1,
                                        onClick = { onDelete(board) }
                                    ) {
                                        Icon(Icons.Rounded.Delete, contentDescription = "Delete board", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )

    editingBoard?.let { board ->
        AlertDialog(
            onDismissRequest = { editingBoard = null },
            title = { Text("Rename board") },
            text = {
                OutlinedTextField(
                    value = editDraft,
                    onValueChange = { editDraft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = editDraft.isNotBlank(),
                    onClick = {
                        onRename(board, editDraft.trim())
                        editingBoard = null
                    }
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingBoard = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun CanvasAddItemsDialog(
    initialTab: CanvasItemType = CanvasItemType.SONG,
    tracks: List<TrackEntity>,
    playlists: List<PlaylistEntity>,
    moods: List<MoodEntity>,
    tags: List<TagEntity>,
    onAddRequests: (List<CanvasAddRequest>) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedType by remember { mutableStateOf(initialTab) }
    var query by remember { mutableStateOf("") }
    var checkedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }

    val availableTabs = listOf(
        CanvasItemType.SONG,
        CanvasItemType.ALBUM,
        CanvasItemType.ARTIST,
        CanvasItemType.PLAYLIST,
        CanvasItemType.GENRE,
        CanvasItemType.FOLDER,
        CanvasItemType.MOOD,
        CanvasItemType.TAG,
        CanvasItemType.NOTE,
        CanvasItemType.GROUP
    )

    val q = query.trim().lowercase()
    val candidates: List<CanvasAddRequest> = remember(selectedType, q, tracks, playlists, moods, tags) {
        when (selectedType) {
            CanvasItemType.SONG -> tracks
                .filter { q.isEmpty() || it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) }
                .take(80)
                .map {
                    CanvasAddRequest(
                        type = CanvasItemType.SONG,
                        stableRef = it.fingerprint,
                        title = it.title,
                        subtitle = it.artist.ifBlank { "Unknown artist" },
                        artUri = it.contentUri,
                        artFilePath = it.filePath,
                        artAlbumId = it.albumId
                    )
                }
            CanvasItemType.ALBUM -> tracks
                .groupBy { it.album.trim() }
                .filter { it.key.isNotBlank() && (q.isEmpty() || it.key.lowercase().contains(q)) }
                .entries
                .sortedBy { it.key.lowercase() }
                .take(80)
                .map { (album, list) ->
                    val first = list.first()
                    CanvasAddRequest(
                        type = CanvasItemType.ALBUM,
                        stableRef = album,
                        title = album,
                        subtitle = "${list.size} songs",
                        artUri = first.contentUri,
                        artFilePath = first.filePath,
                        artAlbumId = first.albumId
                    )
                }
            CanvasItemType.ARTIST -> tracks
                .groupBy { it.artist.trim() }
                .filter { it.key.isNotBlank() && (q.isEmpty() || it.key.lowercase().contains(q)) }
                .entries
                .sortedBy { it.key.lowercase() }
                .take(80)
                .map { (artist, list) ->
                    val first = list.first()
                    CanvasAddRequest(
                        type = CanvasItemType.ARTIST,
                        stableRef = artist,
                        title = artist,
                        subtitle = "${list.size} songs",
                        artUri = first.contentUri,
                        artFilePath = first.filePath,
                        artAlbumId = first.albumId
                    )
                }
            CanvasItemType.PLAYLIST, CanvasItemType.SMART_PLAYLIST -> playlists
                .filter { q.isEmpty() || it.name.lowercase().contains(q) }
                .map {
                    CanvasAddRequest(
                        type = if (it.isSmart) CanvasItemType.SMART_PLAYLIST else CanvasItemType.PLAYLIST,
                        stableRef = it.id.toString(),
                        title = it.name,
                        subtitle = if (it.isSmart) "Smart playlist" else "Playlist"
                    )
                }
            CanvasItemType.GENRE -> tracks
                .groupBy { it.genre.trim() }
                .filter { it.key.isNotBlank() && (q.isEmpty() || it.key.lowercase().contains(q)) }
                .entries
                .sortedBy { it.key.lowercase() }
                .map { (genre, list) ->
                    CanvasAddRequest(
                        type = CanvasItemType.GENRE,
                        stableRef = genre,
                        title = genre,
                        subtitle = "${list.size} songs"
                    )
                }
            CanvasItemType.FOLDER -> tracks
                .groupBy { it.folderPath }
                .filter { it.key.isNotBlank() && (q.isEmpty() || it.key.lowercase().contains(q)) }
                .entries
                .sortedBy { it.key.lowercase() }
                .map { (path, list) ->
                    CanvasAddRequest(
                        type = CanvasItemType.FOLDER,
                        stableRef = path,
                        title = path.substringAfterLast('/').ifBlank { path },
                        subtitle = "${list.size} songs"
                    )
                }
            CanvasItemType.MOOD -> moods
                .filter { q.isEmpty() || it.name.lowercase().contains(q) }
                .map {
                    CanvasAddRequest(
                        type = CanvasItemType.MOOD,
                        stableRef = it.name,
                        title = it.name,
                        subtitle = "Mood"
                    )
                }
            CanvasItemType.TAG -> tags
                .filter { q.isEmpty() || it.name.lowercase().contains(q) }
                .map {
                    CanvasAddRequest(
                        type = CanvasItemType.TAG,
                        stableRef = it.name,
                        title = it.name,
                        subtitle = "Tag"
                    )
                }
            CanvasItemType.NOTE, CanvasItemType.GROUP -> emptyList()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to canvas") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    availableTabs.forEach { t ->
                        FilterChip(
                            selected = selectedType == t,
                            onClick = { selectedType = t; checkedKeys = emptySet(); query = "" },
                            label = { Text(t.label) }
                        )
                    }
                }
                if (selectedType == CanvasItemType.NOTE || selectedType == CanvasItemType.GROUP) {
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        label = { Text(if (selectedType == CanvasItemType.GROUP) "Group name" else "Note title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (selectedType == CanvasItemType.NOTE) {
                        OutlinedTextField(
                            value = noteBody,
                            onValueChange = { noteBody = it },
                            label = { Text("Note text") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        placeholder = { Text("Search ${selectedType.label.lowercase()}s") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(candidates, key = { "${it.type.id}:${it.stableRef}" }) { req ->
                            val key = "${req.type.id}:${req.stableRef}"
                            val checked = key in checkedKeys
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (checked) MaterialTheme.colorScheme.secondaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                                onClick = {
                                    checkedKeys = if (checked) checkedKeys - key else checkedKeys + key
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { c ->
                                            checkedKeys = if (c) checkedKeys + key else checkedKeys - key
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        if (req.subtitle.isNotBlank()) {
                                            Text(req.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = when (selectedType) {
                    CanvasItemType.NOTE -> noteTitle.isNotBlank() || noteBody.isNotBlank()
                    CanvasItemType.GROUP -> noteTitle.isNotBlank()
                    else -> checkedKeys.isNotEmpty()
                },
                onClick = {
                    val toAdd = when (selectedType) {
                        CanvasItemType.NOTE -> listOf(
                            CanvasAddRequest(
                                type = CanvasItemType.NOTE,
                                stableRef = "",
                                title = noteTitle.trim().ifBlank { "Note" },
                                noteText = noteBody.trim()
                            )
                        )
                        CanvasItemType.GROUP -> listOf(
                            CanvasAddRequest(
                                type = CanvasItemType.GROUP,
                                stableRef = "",
                                title = noteTitle.trim().ifBlank { "Group" }
                            )
                        )
                        else -> candidates.filter { "${it.type.id}:${it.stableRef}" in checkedKeys }
                    }
                    onAddRequests(toAdd)
                    onDismiss()
                }
            ) {
                Text(
                    when (selectedType) {
                        CanvasItemType.NOTE -> "Add note"
                        CanvasItemType.GROUP -> "Add group"
                        else -> "Add (${checkedKeys.size})"
                    }
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CanvasCardActionSheet(
    item: CanvasItemEntity,
    groups: List<CanvasItemEntity>,
    onResize: (CanvasSizePreset) -> Unit,
    onColorChange: (Long?) -> Unit,
    onBringToFront: () -> Unit,
    onSendToBack: () -> Unit,
    onDuplicate: () -> Unit,
    onAssignGroup: (Long?) -> Unit,
    onUpdateNote: (String, String) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit
) {
    val type = CanvasItemType.fromId(item.itemType)
    var editTitle by remember(item.id) { mutableStateOf(item.title) }
    var editBody by remember(item.id) { mutableStateOf(item.noteText) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(item.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)

            if (type == CanvasItemType.NOTE || type == CanvasItemType.GROUP) {
                OutlinedTextField(
                    value = editTitle,
                    onValueChange = { editTitle = it },
                    label = { Text(if (type == CanvasItemType.GROUP) "Group name" else "Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (type == CanvasItemType.NOTE) {
                    OutlinedTextField(
                        value = editBody,
                        onValueChange = { editBody = it },
                        label = { Text("Note") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Button(onClick = { onUpdateNote(editTitle.trim().ifBlank { item.title }, editBody); onDismiss() }) {
                    Text("Save text")
                }
            }

            if (type != CanvasItemType.GROUP) {
                Text("Size", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CanvasSizePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = item.sizePreset == preset.id,
                            onClick = { onResize(preset) },
                            label = { Text(preset.label) }
                        )
                    }
                }
            }

            Text("Color", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CanvasColorSwatches.forEach { (label, argb) ->
                    val isSelected = item.colorArgb == argb
                    val swatchColor = argb?.let { Color(it.toInt()) } ?: MaterialTheme.colorScheme.surfaceContainerHigh
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .border(
                                width = if (isSelected) 3.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                            .clickable { onColorChange(argb) },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = "$label selected",
                                tint = if (argb != null) Color.White else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (type != CanvasItemType.GROUP && groups.isNotEmpty()) {
                Text("Group", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = item.groupId == null,
                        onClick = { onAssignGroup(null) },
                        label = { Text("None") }
                    )
                    groups.forEach { g ->
                        FilterChip(
                            selected = item.groupId == g.id,
                            onClick = { onAssignGroup(g.id) },
                            leadingIcon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp)) },
                            label = { Text(g.title, maxLines = 1) }
                        )
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = false,
                    onClick = { onBringToFront(); onDismiss() },
                    leadingIcon = { Icon(Icons.Rounded.FlipToFront, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Front") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onSendToBack(); onDismiss() },
                    leadingIcon = { Icon(Icons.Rounded.FlipToBack, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Back") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onDuplicate(); onDismiss() },
                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    label = { Text("Duplicate") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onRemove(); onDismiss() },
                    leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error) },
                    label = { Text("Remove", color = MaterialTheme.colorScheme.error) }
                )
            }
        }
    }
}
