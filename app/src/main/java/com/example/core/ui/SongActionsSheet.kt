package com.example.core.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Filter1
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.CanvasItemType
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Context passed when opening the unified [SongActionsSheet] from any 3-dot button in Sonora.
 */
data class SongActionRequest(
    val track: TrackEntity,
    val contextList: List<TrackEntity> = listOf(track),
    val indexInContext: Int = 0,
    val playlistName: String? = null,
    val onRemoveFromPlaylist: (() -> Unit)? = null,
    val isFromQueue: Boolean = false,
    val onRemoveFromQueue: (() -> Unit)? = null,
    val currentPositionMs: Long = 0L
)

@Stable
data class SongActionsController(
    val open: (SongActionRequest) -> Unit = {}
)

val LocalSonoraSongActions = staticCompositionLocalOf { SongActionsController() }

/**
 * Single reusable Material 3 Expressive song actions bottom sheet for every 3-dot button across
 * Songs, Home, Search, Album/Artist/Genre/Folder detail, Playlists, and Queue.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SongActionsSheet(
    request: SongActionRequest,
    personalState: TrackPersonalStateEntity?,
    allTags: List<TagEntity>,
    assignedTagIds: Set<Long>,
    allMoods: List<MoodEntity>,
    assignedMoodIds: Set<Long>,
    statsFlow: Flow<TrackPlayStatsSummary>,
    notesFlow: Flow<List<NoteEntity>>,
    bookmarksFlow: Flow<List<BookmarkEntity>>,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayOnlyThis: () -> Unit,
    onShuffleFromHere: () -> Unit,
    onStartMix: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onToggleFavorite: (Boolean) -> Unit,
    onSetRatingHalfStars: (Int) -> Unit,
    onToggleTag: (Long, Boolean) -> Unit,
    onToggleMood: (Long, Boolean) -> Unit,
    onAddNote: (String) -> Unit,
    onAddBookmark: (Long, String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbumArtist: (String) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onOpenLyrics: () -> Unit,
    onEditMetadata: () -> Unit,
    onReplaceCover: (Uri) -> Unit,
    onRescanFile: () -> Unit,
    onHideFromLibrary: () -> Unit,
    onDeleteConfirmed: (List<TrackEntity>) -> Unit,
    onFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val canvasActions = LocalSonoraCanvasActions.current
    val track = request.track
    val isFav = personalState?.isFavorite == true
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showDetails by remember(track.id) { mutableStateOf(false) }
    var showRating by remember(track.id) { mutableStateOf(false) }
    var showTagsMoods by remember(track.id) { mutableStateOf(false) }
    var showNoteDialog by remember(track.id) { mutableStateOf(false) }
    var showBookmarksDialog by remember(track.id) { mutableStateOf(false) }
    var showDeleteConfirm by remember(track.id) { mutableStateOf(false) }

    val stats by statsFlow.collectAsStateWithLifecycle(initialValue = TrackPlayStatsSummary())
    val notes by notesFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val bookmarks by bookmarksFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    // Zero-permission Android Photo Picker for changing song cover art.
    val pickCoverLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onReplaceCover(uri)
            onDismiss()
        }
    }

    val deleteRequester = rememberMediaStoreDeleteRequester { deleted, _ ->
        if (deleted) {
            onDeleteConfirmed(listOf(track))
            onFeedback("Deleted \"${track.title}\"")
        } else {
            onFeedback("Could not delete file")
        }
        onDismiss()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp)
                .testTag("song_actions_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: cover, title, artist
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SonoraArtwork(
                    contentUri = track.contentUri,
                    filePath = track.filePath,
                    albumId = track.albumId,
                    contentDescription = track.title,
                    shape = RoundedCornerShape(16.dp),
                    iconSize = 24.dp,
                    maxDecodePx = ArtworkDiskCache.THUMB_MAX_PX,
                    songId = track.id,
                    lastModifiedMs = track.lastModifiedMs,
                    sizeBytes = track.sizeBytes,
                    modifier = Modifier.size(56.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title.ifBlank { track.displayName },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist.ifBlank { "Unknown artist" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (track.album.isNotBlank()) {
                        Text(
                            text = track.album,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

            // 1. Play
            ActionGroup("Play", listOfNotNull(
                SongMenuItem(Icons.Rounded.PlayArrow, "Play now", "song_action_play_now") { onDismiss(); onPlayNow() },
                SongMenuItem(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next", "song_action_play_next") { onDismiss(); onPlayNext() },
                SongMenuItem(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue", "song_action_add_queue") { onDismiss(); onAddToQueue() },
                SongMenuItem(Icons.Rounded.Filter1, "Play only this song", "song_action_play_only") { onDismiss(); onPlayOnlyThis() },
                SongMenuItem(Icons.Rounded.Shuffle, "Shuffle from here", "song_action_shuffle_here") { onDismiss(); onShuffleFromHere() },
                SongMenuItem(Icons.Rounded.AutoAwesome, "Start a mix from this song", "song_action_start_mix") { onDismiss(); onStartMix() }
            ))

            // 2. Organize
            val ratingLabel = personalState?.ratingHalfStars?.takeIf { it > 0 }?.let {
                "Rating (${String.format(Locale.US, "%.1f", it / 2f)}★)"
            } ?: "Rating"
            ActionGroup("Organize", listOf(
                SongMenuItem(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", "song_action_add_playlist") { onDismiss(); onAddToPlaylist() },
                SongMenuItem(Icons.Rounded.DashboardCustomize, "Add to Freestyle Canvas", "song_action_add_canvas") {
                    canvasActions.addItem(
                        CanvasAddRequest(
                            type = CanvasItemType.SONG,
                            stableRef = track.fingerprint,
                            title = track.title.ifBlank { track.displayName },
                            subtitle = track.artist.ifBlank { "Unknown artist" },
                            artUri = track.contentUri,
                            artFilePath = track.filePath,
                            artAlbumId = track.albumId
                        )
                    )
                    onDismiss()
                },
                SongMenuItem(
                    if (isFav) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    if (isFav) "Remove from favorites" else "Add to favorites",
                    "song_action_favorite",
                    tint = if (isFav) MaterialTheme.colorScheme.error else null
                ) { onToggleFavorite(!isFav); onDismiss() },
                SongMenuItem(Icons.Rounded.Star, ratingLabel, "song_action_rating") { showRating = true },
                SongMenuItem(Icons.Rounded.Style, "Tags & moods", "song_action_tags_moods") { showTagsMoods = true },
                SongMenuItem(Icons.Rounded.NoteAdd, "Note (${notes.size})", "song_action_note") { showNoteDialog = true },
                SongMenuItem(Icons.Rounded.Bookmarks, "Bookmarks (${bookmarks.size})", "song_action_bookmarks") { showBookmarksDialog = true }
            ))

            // 3. Go to (context-aware: only non-blank metadata entries)
            val goToItems = listOfNotNull(
                track.album.takeIf { it.isNotBlank() }?.let { album ->
                    SongMenuItem(Icons.Rounded.Album, "Go to album", "song_action_goto_album") { onDismiss(); onOpenAlbum(album) }
                },
                track.artist.takeIf { it.isNotBlank() }?.let { artist ->
                    SongMenuItem(Icons.Rounded.Person, "Go to artist(s)", "song_action_goto_artist") { onDismiss(); onOpenArtist(artist) }
                },
                track.albumArtist.takeIf { it.isNotBlank() && !it.equals(track.artist, ignoreCase = true) }?.let { aa ->
                    SongMenuItem(Icons.Rounded.Group, "Go to album artist", "song_action_goto_album_artist") { onDismiss(); onOpenAlbumArtist(aa) }
                },
                track.genre.takeIf { it.isNotBlank() }?.let { genre ->
                    SongMenuItem(Icons.Rounded.Category, "Go to genre", "song_action_goto_genre") { onDismiss(); onOpenGenre(genre) }
                },
                track.folderPath.takeIf { it.isNotBlank() }?.let { folder ->
                    SongMenuItem(Icons.Rounded.FolderOpen, "Go to folder", "song_action_goto_folder") { onDismiss(); onOpenFolder(folder) }
                },
                SongMenuItem(Icons.Rounded.Lyrics, "Lyrics", "song_action_goto_lyrics") { onDismiss(); onOpenLyrics() }
            )
            if (goToItems.isNotEmpty()) {
                ActionGroup("Go to", goToItems)
            }

            // 4. Info and edit
            ActionGroup("Info and edit", listOf(
                SongMenuItem(Icons.Rounded.Info, "Details", "song_action_details") { showDetails = true },
                SongMenuItem(Icons.Rounded.Edit, "Edit metadata", "song_action_edit_meta") { onDismiss(); onEditMetadata() },
                SongMenuItem(Icons.Rounded.Image, "Change cover", "song_action_change_cover") {
                    pickCoverLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                SongMenuItem(Icons.Rounded.Lyrics, "Edit lyrics", "song_action_edit_lyrics") { onDismiss(); onOpenLyrics() }
            ))

            // 5. Share and system
            ActionGroup("Share and system", listOf(
                SongMenuItem(Icons.Rounded.Share, "Share file", "song_action_share") {
                    shareTracks(context, listOf(track))
                    onDismiss()
                },
                SongMenuItem(Icons.Rounded.NotificationsActive, "Set as ringtone", "song_action_ringtone") {
                    setTrackAsRingtone(context, track, onFeedback)
                    onDismiss()
                },
                SongMenuItem(Icons.Rounded.Refresh, "Rescan file", "song_action_rescan") {
                    onRescanFile()
                    onDismiss()
                }
            ))

            // 6. Remove (context-aware)
            val removeItems = buildList {
                request.onRemoveFromPlaylist?.let { rem ->
                    val label = request.playlistName?.let { "Remove from \"$it\"" } ?: "Remove from this playlist"
                    add(SongMenuItem(Icons.Rounded.RemoveCircleOutline, label, "song_action_remove_playlist") {
                        onDismiss(); rem()
                    })
                }
                if (request.isFromQueue) {
                    request.onRemoveFromQueue?.let { rem ->
                        add(SongMenuItem(Icons.Rounded.RemoveCircleOutline, "Remove from queue", "song_action_remove_queue") {
                            onDismiss(); rem()
                        })
                    }
                }
                add(SongMenuItem(Icons.Rounded.VisibilityOff, "Hide from library", "song_action_hide") {
                    onHideFromLibrary()
                    onDismiss()
                })
                add(SongMenuItem(
                    Icons.Rounded.DeleteForever,
                    "Delete from device",
                    "song_action_delete",
                    tint = MaterialTheme.colorScheme.error
                ) { showDeleteConfirm = true })
            }
            ActionGroup("Remove", removeItems)
        }
    }

    if (showDetails) {
        val lastPlayedText = stats.lastPlayedAtMs?.takeIf { it > 0L }?.let {
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(it))
        } ?: "Never"
        val sizeMb = String.format(Locale.US, "%.2f MB", track.sizeBytes / (1024.0 * 1024.0))
        val bitrate = track.bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" } ?: "Unknown"
        val sampleRate = track.sampleRateHz?.takeIf { it > 0 }?.let {
            String.format(Locale.US, "%.1f kHz", it / 1000.0)
        } ?: "Unknown"
        AlertDialog(
            onDismissRequest = { showDetails = false },
            title = { Text("Song details", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DetailLine("Path", track.filePath.ifBlank { track.contentUri })
                    DetailLine("Format", track.formatExtension.uppercase(Locale.US).ifBlank { track.mimeType })
                    DetailLine("Bitrate", bitrate)
                    DetailLine("Sample rate", sampleRate)
                    DetailLine("Size", sizeMb)
                    DetailLine("Play count", stats.playCount.toString())
                    DetailLine("Last played", lastPlayedText)
                }
            },
            confirmButton = {
                TextButton(onClick = { showDetails = false }) { Text("Close") }
            }
        )
    }

    if (showRating) {
        var sliderVal by remember(personalState?.ratingHalfStars) {
            mutableIntStateOf((personalState?.ratingHalfStars ?: 0).coerceIn(0, 10))
        }
        AlertDialog(
            onDismissRequest = { showRating = false },
            title = { Text("Rate song", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (sliderVal == 0) "Not rated" else "${String.format(Locale.US, "%.1f", sliderVal / 2f)} / 5.0 stars",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Slider(
                        value = sliderVal.toFloat(),
                        onValueChange = { sliderVal = it.roundToInt() },
                        valueRange = 0f..10f,
                        steps = 9
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSetRatingHalfStars(sliderVal)
                    showRating = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRating = false }) { Text("Cancel") }
            }
        )
    }

    if (showTagsMoods) {
        AlertDialog(
            onDismissRequest = { showTagsMoods = false },
            title = { Text("Tags & moods", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Tags", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (allTags.isEmpty()) {
                        Text("No tags yet. Create tags from the organizer.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            allTags.forEach { tag ->
                                val active = tag.id in assignedTagIds
                                FilterChip(
                                    selected = active,
                                    onClick = { onToggleTag(tag.id, active) },
                                    label = { Text(tag.name) }
                                )
                            }
                        }
                    }
                    Text("Moods", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (allMoods.isEmpty()) {
                        Text("No moods yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            allMoods.forEach { mood ->
                                val active = mood.id in assignedMoodIds
                                FilterChip(
                                    selected = active,
                                    onClick = { onToggleMood(mood.id, active) },
                                    label = { Text(mood.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTagsMoods = false }) { Text("Done") }
            }
        )
    }

    if (showNoteDialog) {
        var noteText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text("Song notes", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Add a note") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (notes.isNotEmpty()) {
                        HorizontalDivider()
                        notes.forEach { n ->
                            Text(n.body, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (noteText.isNotBlank()) {
                            onAddNote(noteText.trim())
                            noteText = ""
                        }
                        showNoteDialog = false
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) { Text("Close") }
            }
        )
    }

    if (showBookmarksDialog) {
        var labelText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBookmarksDialog = false },
            title = { Text("Bookmarks", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it },
                        label = { Text("Label for ${formatMmSs(request.currentPositionMs)}") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (bookmarks.isNotEmpty()) {
                        HorizontalDivider()
                        bookmarks.forEach { b ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(b.note.ifBlank { "Bookmark" }, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text(formatMmSs(b.positionMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddBookmark(request.currentPositionMs.coerceAtLeast(0L), labelText.trim().ifBlank { "Bookmark" })
                        showBookmarksDialog = false
                    }
                ) {
                    Icon(Icons.Rounded.BookmarkAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showBookmarksDialog = false }) { Text("Close") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete from device?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This will permanently remove \"${track.title}\" from your device after Android confirmation.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        deleteRequester(listOf(track))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

private data class SongMenuItem(
    val icon: ImageVector,
    val label: String,
    val testTag: String,
    val tint: Color? = null,
    val onClick: () -> Unit
)

@Composable
private fun ActionGroup(
    title: String,
    items: List<SongMenuItem>
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, top = 4.dp, bottom = 2.dp)
        )
        items.forEachIndexed { idx, item ->
            val iconTint = item.tint ?: MaterialTheme.colorScheme.onSurfaceVariant
            val textTint = item.tint ?: MaterialTheme.colorScheme.onSurface
            Surface(
                shape = segmentedCardShape(idx, items.size, outerCorner = 18.dp, innerCorner = 6.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                onClick = item.onClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(item.testTag)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = textTint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun formatMmSs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", min, sec)
}

private fun setTrackAsRingtone(
    context: Context,
    track: TrackEntity,
    onFeedback: (String) -> Unit
) {
    if (!Settings.System.canWrite(context)) {
        runCatching {
            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
        onFeedback("Allow modify system settings to set ringtone")
        return
    }
    val ok = runCatching {
        val uri = Uri.parse(track.contentUri)
        context.contentResolver.update(
            uri,
            ContentValues().apply { put(MediaStore.Audio.Media.IS_RINGTONE, true) },
            null,
            null
        )
        RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, uri)
    }.isSuccess
    onFeedback(if (ok) "Ringtone updated" else "Could not set ringtone")
}
