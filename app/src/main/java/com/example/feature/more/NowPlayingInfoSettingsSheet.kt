package com.example.feature.more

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.audio.playback.QueueItem
import com.example.core.designsystem.NowPlayingDesignId
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.sorting.InfoAlignment
import com.example.core.library.sorting.InfoTextSize
import com.example.core.library.sorting.NowPlayingInfoConfig
import com.example.core.library.sorting.NowPlayingInfoRowConfig
import com.example.core.library.sorting.RatingDisplayStyle
import com.example.feature.player.NowPlayingCallbacks
import com.example.feature.player.NowPlayingInfoBlock
import com.example.feature.player.NowPlayingMetaPreview
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Settings sheet for "Information on Now Playing" (Part 5).
 * Features live preview, visibility switches, reordering, per-field S/M/L text sizes,
 * global alignment, rating style selector, optional per-design override, and Reset to default.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NowPlayingInfoSettingsSheet(
    config: NowPlayingInfoConfig,
    onUpdateConfig: (NowPlayingInfoConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editingDesignId by remember { mutableStateOf<String?>(null) } // null = Global

    val activeRows = remember(config, editingDesignId) {
        val d = editingDesignId
        if (d == null) config.rows else config.perDesignOverrides[d] ?: config.rows
    }

    fun updateActiveRows(nextRows: List<NowPlayingInfoRowConfig>) {
        val d = editingDesignId
        val updated = if (d == null) {
            config.copy(rows = nextRows)
        } else {
            config.copy(perDesignOverrides = config.perDesignOverrides + (d to nextRows))
        }
        onUpdateConfig(updated)
    }

    val previewItem = remember {
        QueueItem(
            instanceId = -1L,
            trackId = -1L,
            contentUri = "",
            fingerprint = "preview",
            title = "All The Way Up",
            artist = "Welshly Arms",
            album = "No Place Is Home",
            albumId = null,
            filePath = "/Music/Rock/03_All_The_Way_Up.flac",
            formatExtension = "flac",
            durationMs = 233_000L,
            sampleRateHz = 96_000,
            bitrateKbps = 1411,
            year = 2018,
            dateAddedEpochSec = 1730000000L,
            lastModifiedMs = 1730000000L,
            sizeBytes = 44_300_000L
        )
    }
    val previewMeta = remember {
        NowPlayingMetaPreview(
            moods = listOf(MoodEntity(1, "Energetic")),
            tags = listOf(TagEntity(1, "Road Trip")),
            notes = listOf(NoteEntity(1, "track", "preview", "Big chorus energy"))
        )
    }
    val previewState = remember {
        TrackPersonalStateEntity(fingerprint = "preview", ratingHalfStars = 9, playCount = 14, lastPlayedAtMs = System.currentTimeMillis())
    }
    val noopCallbacks = remember {
        NowPlayingCallbacks({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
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
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Information on Now Playing",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black)
                )
                TextButton(
                    onClick = { onUpdateConfig(NowPlayingInfoConfig.Default) },
                    modifier = Modifier.testTag("np_info_reset_btn")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Reset")
                }
            }

            // Live preview box
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                NowPlayingInfoBlock(
                    item = previewItem,
                    meta = previewMeta,
                    cb = noopCallbacks,
                    designId = editingDesignId ?: NowPlayingDesignId.EXPRESSIVE.id,
                    config = config,
                    personalState = previewState,
                    genre = "Rock",
                    composer = "Sam Getz",
                    albumArtist = "Welshly Arms",
                    trackNumber = 3,
                    discNumber = 1,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                )
            }

            // Global alignment
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                InfoAlignment.entries.forEachIndexed { idx, align ->
                    SegmentedButton(
                        selected = config.alignment == align,
                        onClick = { onUpdateConfig(config.copy(alignment = align)) },
                        shape = SegmentedButtonDefaults.itemShape(idx, InfoAlignment.entries.size),
                        label = { Text("Align: ${align.label}") }
                    )
                }
            }

            // Rating display style
            Text("Rating style", style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                RatingDisplayStyle.entries.forEach { style ->
                    FilterChip(
                        selected = config.ratingStyle == style,
                        onClick = { onUpdateConfig(config.copy(ratingStyle = style)) },
                        label = { Text(style.label) }
                    )
                }
            }

            // Optional per-design override selector
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item(key = "global") {
                    FilterChip(
                        selected = editingDesignId == null,
                        onClick = { editingDesignId = null },
                        label = { Text("Global layout") }
                    )
                }
                items(NowPlayingDesignId.entries.size, key = { idx -> NowPlayingDesignId.entries[idx].id }) { idx ->
                    val design = NowPlayingDesignId.entries[idx]
                    FilterChip(
                        selected = editingDesignId == design.id,
                        onClick = { editingDesignId = design.id },
                        label = { Text(design.label) }
                    )
                }
            }

            val infoListState = rememberLazyListState()
            val infoReorderState = rememberReorderableLazyListState(infoListState) { from, to ->
                if (from.index in activeRows.indices && to.index in activeRows.indices) {
                    val next = activeRows.toMutableList()
                    val moved = next.removeAt(from.index)
                    next.add(to.index, moved)
                    updateActiveRows(next)
                }
            }
            LazyColumn(
                state = infoListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(activeRows, key = { _, r -> r.field.id }) { idx, row ->
                    ReorderableItem(infoReorderState, key = row.field.id) { isDragging ->
                        Surface(
                            shape = segmentedCardShape(idx, activeRows.size, 18.dp, 6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shadowElevation = if (isDragging) 6.dp else 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = {},
                                    modifier = Modifier.draggableHandle()
                                ) {
                                    Icon(
                                        Icons.Rounded.DragHandle,
                                        contentDescription = "Drag to reorder ${row.field.label}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = row.field.label,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        InfoTextSize.entries.forEach { sz ->
                                            FilterChip(
                                                selected = row.textSize == sz,
                                                onClick = {
                                                    val next = activeRows.toMutableList()
                                                    next[idx] = row.copy(textSize = sz)
                                                    updateActiveRows(next)
                                                },
                                                label = { Text(sz.label.take(1)) }
                                            )
                                        }
                                    }
                                }
                                Switch(
                                    checked = row.visible,
                                    onCheckedChange = { checked ->
                                        val next = activeRows.toMutableList()
                                        next[idx] = row.copy(visible = checked)
                                        updateActiveRows(next)
                                    }
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
