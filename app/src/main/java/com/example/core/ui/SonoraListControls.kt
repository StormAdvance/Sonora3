package com.example.core.ui

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.StarHalf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.db.ListPlaybackMemoryEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.sorting.ListFabConfig
import com.example.core.library.sorting.LocalListFabConfig
import com.example.core.library.sorting.subtitleLine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.util.Locale
import kotlin.random.Random

/**
 * Tracks whether [SonoraListFab] should be visible according to scroll direction
 * and [ListFabConfig.hideOnScrollDown].
 */
@Composable
fun rememberFabVisibleOnScroll(
    listState: LazyListState,
    config: ListFabConfig = LocalListFabConfig.current
): Boolean {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(listState, config.hideOnScrollDown) {
        if (!config.hideOnScrollDown) {
            visible = true
            return@LaunchedEffect
        }
        var lastIndex = listState.firstVisibleItemIndex
        var lastOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .distinctUntilChanged()
            .collect { (idx, off) ->
                if (idx == 0 && off < 24) {
                    visible = true
                } else if (idx > lastIndex || (idx == lastIndex && off > lastOffset + 24)) {
                    visible = false
                } else if (idx < lastIndex || (idx == lastIndex && off < lastOffset - 24)) {
                    visible = true
                }
                lastIndex = idx
                lastOffset = off
            }
    }
    return visible
}

/**
 * Weighted random picker for the "Surprise me" FAB action.
 * Favorites & high-rated tracks are favored; frequently skipped tracks get lower weight.
 */
fun pickWeightedSurpriseIndex(
    tracks: List<TrackEntity>,
    personalStatesByFp: Map<String, TrackPersonalStateEntity>,
    random: Random = Random.Default
): Int {
    if (tracks.isEmpty()) return -1
    if (tracks.size == 1) return 0
    val weights = DoubleArray(tracks.size) { i ->
        val st = personalStatesByFp[tracks[i].fingerprint]
        var w = 1.0
        if (st != null) {
            if (st.isFavorite) w += 2.5
            if (st.ratingHalfStars >= 8) w += 2.0
            else if (st.ratingHalfStars >= 6) w += 0.8
            if (st.skipCount > st.playCount + 2) w *= 0.35
        }
        w.coerceAtLeast(0.15)
    }
    val total = weights.sum()
    var r = random.nextDouble() * total
    for (i in weights.indices) {
        r -= weights[i]
        if (r <= 0.0) return i
    }
    return tracks.lastIndex
}

/**
 * Compact inline search bar used for "Search in list" FAB action across Part 6 & 9 screens.
 */
@Composable
fun InlineListSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search in this list…"
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = {
                if (query.isNotEmpty()) onQueryChange("") else onClose()
            }) {
                Icon(Icons.Rounded.Close, contentDescription = "Close search")
            }
        },
        singleLine = true,
        shape = CircleShape,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inline_list_search")
    )
}

/**
 * Small resume banner displayed on lists that have a persisted [ListPlaybackMemoryEntity] (Part 9).
 */
@Composable
fun ListResumeChip(
    memory: ListPlaybackMemoryEntity,
    trackTitle: String,
    onResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        onClick = onResume,
        modifier = modifier.testTag("list_resume_chip")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Restore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Resume: $trackTitle · ${formatDuration(memory.positionMs)}",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Searchable multi-select sheet to add songs to a manual playlist (Part 6).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonoraAddSongsPickerSheet(
    allTracks: List<TrackEntity>,
    existingFingerprints: Set<String>,
    title: String = "Add songs",
    onConfirm: (List<TrackEntity>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val filtered = remember(allTracks, query, existingFingerprints) {
        val q = query.trim().lowercase()
        allTracks.filter { t ->
            t.fingerprint !in existingFingerprints && (
                q.isEmpty() ||
                    t.title.lowercase().contains(q) ||
                    t.artist.lowercase().contains(q) ||
                    t.album.lowercase().contains(q)
                )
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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black)
                )
                Button(
                    enabled = selectedIds.isNotEmpty(),
                    onClick = {
                        val chosen = allTracks.filter { it.id in selectedIds }
                        onConfirm(chosen)
                        onDismiss()
                    },
                    modifier = Modifier.testTag("add_songs_picker_confirm")
                ) {
                    Text("Add (${selectedIds.size})")
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter by title, artist, album…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear filter")
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(filtered, key = { _, t -> "pick_${t.id}" }) { idx, track ->
                    val checked = track.id in selectedIds
                    Surface(
                        shape = segmentedCardShape(idx, filtered.size, 18.dp, 6.dp),
                        color = if (checked) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer,
                        onClick = {
                            selectedIds = if (checked) selectedIds - track.id else selectedIds + track.id
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedIds = if (isChecked) selectedIds + track.id else selectedIds - track.id
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    track.subtitleLine,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                formatDuration(track.durationMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Reusable batch half-star rating dialog for Part 6 multi-select.
 */
@Composable
fun SonoraBatchRateDialog(
    songCount: Int,
    onApplyHalfStars: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var halfStars by remember { mutableIntStateOf(8) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rate $songCount ${if (songCount == 1) "song" else "songs"}") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = String.format(Locale.US, "%.1f / 5.0", halfStars / 2f),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.Center) {
                    for (star in 1..5) {
                        val icon = when {
                            halfStars >= star * 2 -> Icons.Rounded.Star
                            halfStars == star * 2 - 1 -> Icons.Rounded.StarHalf
                            else -> Icons.Rounded.StarBorder
                        }
                        IconButton(onClick = {
                            halfStars = when {
                                halfStars == star * 2 -> star * 2 - 1
                                halfStars == star * 2 - 1 -> 0
                                else -> star * 2
                            }
                        }) {
                            Icon(
                                icon,
                                contentDescription = "Rate $star stars",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onApplyHalfStars(halfStars)
                onDismiss()
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Reusable summary dialog for Part 6 "Show selection info".
 */
@Composable
fun SonoraSelectionInfoDialog(
    tracks: List<TrackEntity>,
    onDismiss: () -> Unit
) {
    val totalMs = remember(tracks) { tracks.sumOf { it.durationMs } }
    val totalBytes = remember(tracks) { tracks.sumOf { it.sizeBytes } }
    val avgBitrate = remember(tracks) {
        val br = tracks.mapNotNull { it.bitrateKbps?.takeIf { b -> b > 0 } }
        if (br.isEmpty()) null else br.average().toInt()
    }
    val formats = remember(tracks) {
        tracks.groupingBy { it.formatExtension.uppercase().ifBlank { "AUDIO" } }
            .eachCount()
            .entries.sortedByDescending { it.value }
            .joinToString(", ") { "${it.key} (${it.value})" }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Selection info") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Songs: ${tracks.size}", style = MaterialTheme.typography.bodyMedium)
                Text("Total duration: ${formatDuration(totalMs)}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    String.format(Locale.US, "Total size: %.2f MB", totalBytes / (1024.0 * 1024.0)),
                    style = MaterialTheme.typography.bodyMedium
                )
                avgBitrate?.let {
                    Text("Average bitrate: $it kbps", style = MaterialTheme.typography.bodyMedium)
                }
                if (formats.isNotBlank()) {
                    Text("Formats: $formats", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

/**
 * Zero-permission MediaStore system confirmation delete launcher (Android 11+).
 * Falls back gracefully with a callback message on older APIs.
 */
@Composable
fun rememberMediaStoreDeleteRequester(
    onResult: (deleted: Boolean, count: Int) -> Unit
): (List<TrackEntity>) -> Unit {
    val context = LocalContext.current
    var pendingCount by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        onResult(result.resultCode == Activity.RESULT_OK, pendingCount)
    }

    return remember(context, launcher) {
        { tracks: List<TrackEntity> ->
            val uris = tracks.mapNotNull { runCatching { Uri.parse(it.contentUri) }.getOrNull() }
                .filter { it.scheme == "content" }
            if (uris.isEmpty()) {
                onResult(false, 0)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    pendingCount = uris.size
                    val pi = MediaStore.createDeleteRequest(context.contentResolver, uris)
                    launcher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
                }.onFailure {
                    onResult(false, 0)
                }
            } else {
                // On API < 30 without broad storage perms, report gracefully.
                onResult(false, 0)
            }
        }
    }
}
