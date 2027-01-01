package com.example.feature.player

import android.graphics.Bitmap
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.StarHalf
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Slider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.companion.HomeDiscoveryHelpers
import com.example.core.companion.ShareCardRenderer
import com.example.core.designsystem.GlassSurface
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.SavedAbLoopEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import com.example.core.library.tags.TagLibHelper
import com.example.core.library.tags.TagLibSongDetails
import com.example.core.ui.ArtworkDiskCache
import com.example.core.ui.LocalArtworkCacheMap
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.formatDuration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun SonoraRepeatMode.icon(): ImageVector = when (this) {
    SonoraRepeatMode.OFF -> Icons.Rounded.Repeat
    SonoraRepeatMode.ALL -> Icons.Rounded.Repeat
    SonoraRepeatMode.ONE -> Icons.Rounded.RepeatOne
    SonoraRepeatMode.REPEAT_N -> Icons.Rounded.Replay
    SonoraRepeatMode.STOP_AFTER_TRACK -> Icons.Rounded.StopCircle
    SonoraRepeatMode.STOP_AFTER_QUEUE -> Icons.Rounded.PlaylistPlay
}

private fun formatDateTime(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "Never"
    val fmt = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())
    return fmt.format(Date(epochMs))
}

private fun formatTotalListen(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

/**
 * Centered spring scale-in Track Stats Popup showing play count, first played,
 * last played, total listening time, and every timestamped play event from Room.
 */
@Composable
fun TrackStatsPopup(
    item: QueueItem,
    stats: TrackPlayStatsSummary,
    events: List<PlayEventEntity>,
    onDismiss: () -> Unit
) {
    val transitionState = remember { androidx.compose.animation.core.MutableTransitionState(false) }.apply {
        targetState = true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visibleState = transitionState,
            enter = androidx.compose.animation.fadeIn(
                animationSpec = androidx.compose.animation.core.tween(160)
            ) + androidx.compose.animation.scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = 480f)
            ),
            exit = androidx.compose.animation.fadeOut(
                animationSpec = androidx.compose.animation.core.tween(120)
            ) + androidx.compose.animation.scaleOut(
                targetScale = 0.90f,
                animationSpec = androidx.compose.animation.core.tween(120)
            )
        ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            ),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 580.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Track statistics",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close stats")
                    }
                }

                // 2x2 summary grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatTile("Plays", stats.playCount.toString(), Modifier.weight(1f))
                    StatTile("Listening time", formatTotalListen(stats.totalListenMs), Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatTile("First played", formatDateTime(stats.firstPlayedAtMs), Modifier.weight(1f))
                    StatTile("Last played", formatDateTime(stats.lastPlayedAtMs), Modifier.weight(1f))
                }

                Text(
                    text = "Play history (counted at 50% or 4 min)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                if (events.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "No completed plays logged yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(events, key = { _, e -> e.id }) { idx, event ->
                            Surface(
                                shape = segmentedCardShape(idx, events.size, 18.dp, 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatDateTime(event.playedAtMs),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatDuration(event.durationPlayedMs),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = SonoraMonoFont),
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
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.76f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Long-press Repeat Mode picker offering all 6 modes + stepper for Repeat N times.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepeatModeSheet(
    currentMode: SonoraRepeatMode,
    repeatNCount: Int,
    repeatRemaining: Int,
    onSelectMode: (SonoraRepeatMode) -> Unit,
    onChangeN: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Repeat & stop mode",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            SonoraRepeatMode.entries.forEachIndexed { idx, mode ->
                val selected = mode == currentMode
                Surface(
                    shape = segmentedCardShape(idx, SonoraRepeatMode.entries.size, 22.dp, 8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { onSelectMode(mode) },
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
                            imageVector = mode.icon(),
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (mode == SonoraRepeatMode.REPEAT_N && selected) {
                                Text(
                                    text = "$repeatRemaining remaining of $repeatNCount",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                )
                            }
                        }
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Stepper for N times
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Repeat count (N)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { onChangeN((repeatNCount - 1).coerceAtLeast(2)) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease repeat count")
                        }
                        Text(
                            text = repeatNCount.toString(),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = SonoraMonoFont),
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        IconButton(onClick = { onChangeN((repeatNCount + 1).coerceAtMost(99)) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase repeat count")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Organize Sheet: timestamped bookmarks (jump on tap), tags, notes, moods,
 * half-star rating, A-B loop, sleep timer, and JSON backup shortcut.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizeTrackSheet(
    item: QueueItem,
    playback: PlaybackUiState,
    rating: Float,
    bookmarks: List<BookmarkEntity>,
    allTags: List<TagEntity>,
    assignedTagIds: Set<Long>,
    allMoods: List<MoodEntity>,
    assignedMoodIds: Set<Long>,
    notes: List<NoteEntity>,
    onSetRating: (Float) -> Unit,
    onAddBookmark: (Long, String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleTag: (Long) -> Unit,
    onCreateTag: (String) -> Unit,
    onToggleMood: (Long) -> Unit,
    onAddNote: (String, Long?) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoop: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenBackup: () -> Unit,
    onDismiss: () -> Unit,
    savedAbLoops: List<SavedAbLoopEntity> = emptyList(),
    onSaveAbLoop: (label: String, startMs: Long, endMs: Long, speed: Float) -> Unit = { _, _, _, _ -> },
    onApplyAbLoop: (SavedAbLoopEntity) -> Unit = {},
    onDeleteAbLoop: (Long) -> Unit = {},
    trimStartMs: Long = 0L,
    trimEndMs: Long = 0L,
    onSetTrimPoints: (startMs: Long, endMs: Long) -> Unit = { _, _ -> },
    lastPositionMs: Long = 0L,
    lyricSnippet: String? = null,
    onAddNoteWithPhoto: (body: String, timestampMs: Long?, photoUri: String?) -> Unit = { b, ts, _ -> onAddNote(b, ts) }
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bookmarkLabel by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var tagInput by remember { mutableStateOf("") }
    var pendingNotePhotoPath by remember { mutableStateOf<String?>(null) }
    var loopLabel by remember { mutableStateOf("") }
    var loopSpeed by remember { mutableStateOf(1.0f) }
    var showQuoteDialog by remember { mutableStateOf(false) }
    var quoteText by remember { mutableStateOf(lyricSnippet?.takeIf { it.isNotBlank() } ?: notes.firstOrNull()?.body.orEmpty()) }
    var quoteCoverBitmap by remember(item.trackId) { mutableStateOf<Bitmap?>(null) }
    val artworkCacheEntry = LocalArtworkCacheMap.current[item.trackId]
    val accentArgb = MaterialTheme.colorScheme.primary.toArgb()

    LaunchedEffect(showQuoteDialog, item.trackId, artworkCacheEntry?.coverPath, artworkCacheEntry?.thumbPath) {
        if (showQuoteDialog) {
            quoteCoverBitmap = withContext(Dispatchers.IO) {
                ShareCardRenderer.loadTrackCoverBitmap(
                    context = context,
                    coverPath = artworkCacheEntry?.coverPath,
                    thumbPath = artworkCacheEntry?.thumbPath,
                    contentUri = item.contentUri,
                    filePath = item.filePath,
                    maxDim = 640
                )
            }
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingNotePhotoPath = ShareCardRenderer.savePickedPhotoToInternal(context, uri)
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Organize",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Half-star rating
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Rating", style = MaterialTheme.typography.titleSmall)
                        Text("${String.format(Locale.US, "%.1f", rating)} / 5.0", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        for (star in 1..5) {
                            val icon = when {
                                rating >= star -> Icons.Rounded.Star
                                rating >= star - 0.5f -> Icons.Rounded.StarHalf
                                else -> Icons.Rounded.StarBorder
                            }
                            IconButton(
                                onClick = {
                                    val next = when {
                                        rating == star.toFloat() -> star - 0.5f
                                        rating == star - 0.5f -> 0f
                                        else -> star.toFloat()
                                    }
                                    onSetRating(next)
                                }
                            ) {
                                Icon(icon, contentDescription = "Rate $star stars", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                            }
                        }
                    }
                }
            }

            // Smart Resume for long tracks (>10 min)
            if (HomeDiscoveryHelpers.shouldOfferLongTrackResume(playback.durationMs, lastPositionMs)) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                    onClick = { onSeekTo(lastPositionMs) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Column(Modifier.weight(1f)) {
                            Text("Smart resume", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            Text("Jump back to ${formatDuration(lastPositionMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f))
                        }
                    }
                }
            }

            // Copy JSON Backup quick button
            FilledTonalButton(
                onClick = { onDismiss(); onOpenBackup() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Copy JSON Backup")
            }

            // Timestamped Bookmarks (jump on tap)
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bookmarks (${formatDuration(playback.positionMs)})", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bookmarkLabel,
                            onValueChange = { bookmarkLabel = it },
                            placeholder = { Text("Chorus, solo, quote...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            onAddBookmark(playback.positionMs, bookmarkLabel.ifBlank { "Bookmark" })
                            bookmarkLabel = ""
                        }) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save bookmark")
                        }
                    }
                    bookmarks.forEach { bm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeekTo(bm.positionMs) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatDuration(bm.positionMs),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = SonoraMonoFont),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = bm.note,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bookmark", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Moods
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Moods", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    allMoods.forEach { mood ->
                        FilterChip(
                            selected = mood.id in assignedMoodIds,
                            onClick = { onToggleMood(mood.id) },
                            label = { Text(mood.name) }
                        )
                    }
                }
            }

            // Tags
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tags", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { tagInput = it },
                        placeholder = { Text("Add tag") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(onClick = {
                        if (tagInput.isNotBlank()) {
                            onCreateTag(tagInput.trim())
                            tagInput = ""
                        }
                    }) { Text("Add") }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    allTags.forEach { tag ->
                        FilterChip(
                            selected = tag.id in assignedTagIds,
                            onClick = { onToggleTag(tag.id) },
                            label = { Text(tag.name) }
                        )
                    }
                }
            }

            // Timestamped Notes & Song Memories (optional photo via zero-permission PickVisualMedia)
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Memories & notes", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            placeholder = { Text("Note at ${formatDuration(playback.positionMs)}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                pickPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                        ) {
                            Icon(
                                Icons.Rounded.AddPhotoAlternate,
                                contentDescription = "Attach memory photo",
                                tint = if (pendingNotePhotoPath != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(onClick = {
                            if (noteInput.isNotBlank() || pendingNotePhotoPath != null) {
                                onAddNoteWithPhoto(
                                    noteInput.trim().ifBlank { "Memory photo" },
                                    playback.positionMs,
                                    pendingNotePhotoPath
                                )
                                noteInput = ""
                                pendingNotePhotoPath = null
                            }
                        }) { Text("Save") }
                    }
                    pendingNotePhotoPath?.let { path ->
                        Text("Photo attached — tap Save to keep", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        AsyncImage(
                            model = File(path),
                            contentDescription = "Pending memory photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(12.dp))
                        )
                    }
                    notes.forEach { note ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = note.timestampMs != null) {
                                    note.timestampMs?.let(onSeekTo)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!note.photoUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = File(note.photoUri),
                                    contentDescription = "Memory photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                note.timestampMs?.let {
                                    Text(formatDuration(it), style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont), color = MaterialTheme.colorScheme.primary)
                                }
                                Text(note.body, style = MaterialTheme.typography.bodyMedium)
                            }
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQuoteDialog) {
        Dialog(onDismissRequest = { showQuoteDialog = false }) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Share quote card", style = MaterialTheme.typography.titleLarge)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val previewBmp = quoteCoverBitmap
                        if (previewBmp != null) {
                            Image(
                                bitmap = previewBmp.asImageBitmap(),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.FormatQuote,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    OutlinedTextField(
                        value = quoteText,
                        onValueChange = { quoteText = it },
                        label = { Text("Lyric or memory line") },
                        minLines = 2,
                        maxLines = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = { showQuoteDialog = false }) { Text("Cancel") }
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            val bmp = ShareCardRenderer.renderQuoteCard(
                                title = item.title,
                                artist = item.artist,
                                quote = quoteText.ifBlank { item.title },
                                coverBitmap = quoteCoverBitmap,
                                accentColorInt = accentArgb
                            )
                            ShareCardRenderer.shareBitmapAsPng(
                                context = context,
                                bitmap = bmp,
                                fileName = "sonora_quote_${item.trackId}.png",
                                chooserTitle = "Share quote card"
                            )
                            showQuoteDialog = false
                        }) { Text("Share PNG") }
                    }
                }
            }
        }
    }
}

/**
 * Clean Song Info sheet showing a compact header, a single Audio card
 * (codec/format chip + 2-column grid of populated technical fields),
 * and a single-line file path with copy-on-tap.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongInfoTagLibSheet(
    item: QueueItem,
    genre: String,
    composer: String,
    assignedMoodNames: List<String>,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenYear: (Int) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenComposer: (String) -> Unit,
    onOpenMood: (String) -> Unit,
    onDismiss: () -> Unit,
    bitDepth: Int? = null
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var details by remember(item.contentUri) { mutableStateOf<TagLibSongDetails?>(null) }
    var isLoading by remember(item.contentUri) { mutableStateOf(true) }

    LaunchedEffect(item.contentUri) {
        isLoading = true
        val loaded = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            TagLibHelper.readDetails(context, item.contentUri, item.formatExtension)
        }
        details = loaded
        isLoading = false
    }

    val d = details
    val formatLabel = remember(d?.mimeType, item.formatExtension) {
        val ext = item.formatExtension.trim().uppercase()
        when {
            ext.isNotBlank() -> ext
            !d?.mimeType.isNullOrBlank() -> d?.mimeType!!.substringAfter('/').uppercase()
            else -> ""
        }
    }

    val gridEntries = remember(d, item, bitDepth) {
        buildList {
            val sr = d?.sampleRateHz ?: item.sampleRateHz
            if (sr != null && sr > 0) {
                val srStr = if (sr % 1000 == 0) "${sr / 1000} kHz"
                else String.format(Locale.US, "%.1f kHz", sr / 1000f)
                add("Sample rate" to srStr)
            }
            if (bitDepth != null && bitDepth > 0) {
                add("Bit depth" to "$bitDepth-bit")
            }
            val br = d?.bitrateKbps ?: item.bitrateKbps
            if (br != null && br > 0) {
                add("Bitrate" to "$br kbps")
            }
            val ch = d?.channels
            if (ch != null && ch > 0) {
                val chLabel = when (ch) {
                    1 -> "Mono"
                    2 -> "Stereo"
                    else -> "$ch ch"
                }
                add("Channels" to chLabel)
            }
            val durMs = d?.durationSec?.takeIf { it > 0 }?.let { it * 1000L } ?: item.durationMs
            if (durMs > 0L) {
                add("Duration" to formatDuration(durMs))
            }
            val sizeBytes = d?.fileSizeBytes ?: item.sizeBytes.takeIf { it > 0L }
            if (sizeBytes != null && sizeBytes > 0L) {
                add("File size" to String.format(Locale.US, "%.2f MB", sizeBytes / (1024f * 1024f)))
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Song info",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Compact header: artwork + title + artist · album
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SonoraArtwork(
                    songId = item.trackId,
                    contentUri = item.contentUri,
                    albumId = item.albumId,
                    filePath = item.filePath,
                    lastModifiedMs = item.lastModifiedMs,
                    contentDescription = item.title,
                    maxDecodePx = ArtworkDiskCache.THUMB_MAX_PX,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.title.ifBlank { "Untitled" },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val subtitle = listOfNotNull(
                        item.artist.takeIf { it.isNotBlank() },
                        item.album.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Single Audio card with fixed min-height to prevent sheet height jumps while reading TagLib
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 148.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Audio",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (formatLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = formatLabel,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = SonoraMonoFont,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (isLoading && gridEntries.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Text(
                                text = "Reading audio details...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (gridEntries.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            gridEntries.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    pair.forEach { (label, value) ->
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = value,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontFamily = SonoraMonoFont,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Single-line file path below the card with copy-on-tap
            if (item.filePath.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.65f),
                    onClick = {
                        clipboard.setText(AnnotatedString(item.filePath))
                        android.widget.Toast.makeText(context, "Path copied", android.widget.Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = item.filePath,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = SonoraMonoFont),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.MiddleEllipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy file path",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
