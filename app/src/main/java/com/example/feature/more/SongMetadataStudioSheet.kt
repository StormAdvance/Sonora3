package com.example.feature.more

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.listArtShape
import com.example.core.designsystem.segmentedCardShape
import com.example.core.designsystem.sonoraHeavyWeight
import com.example.core.library.sorting.SongMetadataDisplayConfig
import com.example.core.library.sorting.SongMetadataField
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Interactive studio sheet allowing users to pick and reorder any combination
 * of 10 metadata tags shown next to and under song titles on library and queue cards.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun SongMetadataStudioSheet(
    config: SongMetadataDisplayConfig,
    onUpdateConfig: (SongMetadataDisplayConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val cs = MaterialTheme.colorScheme
    val heavyWeight = sonoraHeavyWeight(SonoraTheme.tokens.themeConfig.fontPreset)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        modifier = Modifier.testTag("song_metadata_studio_sheet")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Song Card Info",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = heavyWeight),
                            color = cs.onSurface
                        )
                        Text(
                            text = "Choose & reorder up to 10 tags next to or under song titles",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = { onUpdateConfig(SongMetadataDisplayConfig.Default) },
                        modifier = Modifier.testTag("metadata_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = "Reset defaults",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }

            // Live preview song card
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "LIVE PREVIEW",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = cs.primary,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    MetadataPreviewCard(config = config)
                }
            }

            // Quick presets
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Quick presets",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = config == SongMetadataDisplayConfig.Default,
                            onClick = { onUpdateConfig(SongMetadataDisplayConfig.Default) },
                            label = { Text("Classic") },
                            modifier = Modifier.testTag("metadata_preset_classic")
                        )
                        val audiophilePreset = SongMetadataDisplayConfig(
                            nextToTitle = listOf(SongMetadataField.FORMAT_QUALITY, SongMetadataField.DURATION),
                            underTitle = listOf(SongMetadataField.ARTIST, SongMetadataField.ALBUM, SongMetadataField.YEAR)
                        )
                        FilterChip(
                            selected = config == audiophilePreset,
                            onClick = { onUpdateConfig(audiophilePreset) },
                            label = { Text("Audiophile") },
                            modifier = Modifier.testTag("metadata_preset_audiophile")
                        )
                        val statsPreset = SongMetadataDisplayConfig(
                            nextToTitle = listOf(SongMetadataField.RATING, SongMetadataField.YEAR),
                            underTitle = listOf(SongMetadataField.ARTIST, SongMetadataField.GENRE, SongMetadataField.PLAY_COUNT)
                        )
                        FilterChip(
                            selected = config == statsPreset,
                            onClick = { onUpdateConfig(statsPreset) },
                            label = { Text("Stats & rating") },
                            modifier = Modifier.testTag("metadata_preset_stats")
                        )
                        val minimalPreset = SongMetadataDisplayConfig(
                            nextToTitle = listOf(SongMetadataField.DURATION),
                            underTitle = listOf(SongMetadataField.ARTIST)
                        )
                        FilterChip(
                            selected = config == minimalPreset,
                            onClick = { onUpdateConfig(minimalPreset) },
                            label = { Text("Minimal") },
                            modifier = Modifier.testTag("metadata_preset_minimal")
                        )
                    }
                }
            }

            // Slot 1: Next to title
            item {
                MetadataSlotEditor(
                    title = "Next to song title",
                    subtitle = "Compact badges beside the title (in order)",
                    selectedFields = config.nextToTitle,
                    slotKey = "next",
                    onToggleField = { field ->
                        val updated = if (field in config.nextToTitle) {
                            config.nextToTitle - field
                        } else {
                            config.nextToTitle + field
                        }
                        onUpdateConfig(config.copy(nextToTitle = updated))
                    },
                    onMoveField = { index, delta ->
                        val target = (index + delta).coerceIn(0, config.nextToTitle.lastIndex)
                        if (target != index) {
                            val list = config.nextToTitle.toMutableList()
                            val item = list.removeAt(index)
                            list.add(target, item)
                            onUpdateConfig(config.copy(nextToTitle = list))
                        }
                    }
                )
            }

            // Slot 2: Under title
            item {
                MetadataSlotEditor(
                    title = "Under song title",
                    subtitle = "Supporting info line separated by bullets (in order)",
                    selectedFields = config.underTitle,
                    slotKey = "under",
                    onToggleField = { field ->
                        val updated = if (field in config.underTitle) {
                            config.underTitle - field
                        } else {
                            config.underTitle + field
                        }
                        onUpdateConfig(config.copy(underTitle = updated))
                    },
                    onMoveField = { index, delta ->
                        val target = (index + delta).coerceIn(0, config.underTitle.lastIndex)
                        if (target != index) {
                            val list = config.underTitle.toMutableList()
                            val item = list.removeAt(index)
                            list.add(target, item)
                            onUpdateConfig(config.copy(underTitle = list))
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetadataPreviewCard(config: SongMetadataDisplayConfig) {
    val cs = MaterialTheme.colorScheme
    val artShape = SonoraTheme.tokens.themeConfig.shapes.listArtShape()
    val nextBadges = config.nextToTitle.map { it.shortExample }
    val underLine = config.underTitle.joinToString(" • ") { it.shortExample }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.primaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .testTag("metadata_preview_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(artShape)
                    .background(cs.primary.copy(alpha = 0.25f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LibraryMusic,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "All The Way Up",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = cs.onPrimaryContainer,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = nextBadges.isNotEmpty())
                    )
                    nextBadges.take(3).forEach { badge ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = cs.primary.copy(alpha = 0.20f)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onPrimaryContainer,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (nextBadges.size > 3) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        nextBadges.drop(3).forEach { badge ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = cs.primary.copy(alpha = 0.20f)
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onPrimaryContainer,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
                if (underLine.isNotBlank()) {
                    Text(
                        text = underLine,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cs.onPrimaryContainer.copy(alpha = 0.80f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    Text(
                        text = "(Subtitle hidden)",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onPrimaryContainer.copy(alpha = 0.45f)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(cs.primary.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = null,
                    tint = cs.onPrimaryContainer,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetadataSlotEditor(
    title: String,
    subtitle: String,
    selectedFields: List<SongMetadataField>,
    slotKey: String,
    onToggleField: (SongMetadataField) -> Unit,
    onMoveField: (index: Int, delta: Int) -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cs.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }

            if (selectedFields.isNotEmpty()) {
                val fieldListState = rememberLazyListState()
                val fieldReorderState = rememberReorderableLazyListState(fieldListState) { from, to ->
                    val delta = to.index - from.index
                    if (delta != 0) onMoveField(from.index, delta)
                }
                val listHeight = (selectedFields.size * 58 + (selectedFields.size - 1) * 4).coerceAtMost(340).dp
                LazyColumn(
                    state = fieldListState,
                    userScrollEnabled = false,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp, max = listHeight),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(selectedFields, key = { _, f -> f.id }) { idx, field ->
                        ReorderableItem(fieldReorderState, key = field.id) { isDragging ->
                            Surface(
                                shape = segmentedCardShape(idx, selectedFields.size, outerCorner = 18.dp, innerCorner = 6.dp),
                                color = cs.secondaryContainer,
                                shadowElevation = if (isDragging) 6.dp else 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("metadata_order_${slotKey}_${field.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 4.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {},
                                        modifier = Modifier.draggableHandle().testTag("metadata_drag_${slotKey}_${field.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DragHandle,
                                            contentDescription = "Drag to reorder ${field.label}",
                                            tint = cs.onSecondaryContainer.copy(alpha = 0.72f)
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = cs.primary,
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${idx + 1}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                color = cs.onPrimary
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = field.label,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = cs.onSecondaryContainer,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = field.shortExample,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSecondaryContainer.copy(alpha = 0.72f),
                                            maxLines = 1
                                        )
                                    }
                                    IconButton(
                                        onClick = { onToggleField(field) },
                                        modifier = Modifier.testTag("metadata_remove_${slotKey}_${field.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove ${field.label}"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "None selected — tap a tag below to add it here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }

            val unselected = SongMetadataField.entries.filterNot { it in selectedFields }
            if (unselected.isNotEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Add tags (${SongMetadataField.entries.size} available)",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    unselected.forEach { field ->
                        FilterChip(
                            selected = false,
                            onClick = { onToggleField(field) },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(field.label) },
                            modifier = Modifier.testTag("metadata_add_${slotKey}_${field.id}")
                        )
                    }
                }
            }
        }
    }
}
