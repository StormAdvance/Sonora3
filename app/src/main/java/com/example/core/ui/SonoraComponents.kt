package com.example.core.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.formatTrackNumberBadge
import com.example.core.designsystem.listArtShape
import com.example.core.designsystem.trackBadgeSafeInsetFraction
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.sorting.LocalPersonalStatesByFp
import com.example.core.library.sorting.LocalSongMetadataDisplayConfig
import com.example.core.library.sorting.subtitleLine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Runtime permission helpers for local music, album art, folder scanning, and notifications.
 */
object AudioPermissions {
    val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    val visualMediaPermissions: Array<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    fun hasAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED

    fun hasVisualMediaPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }

    fun hasAllFilesPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.os.Environment.isExternalStorageManager()
        } else {
            true
        }

    fun hasRequiredPermissions(context: Context): Boolean =
        hasAudioPermission(context) && hasVisualMediaPermission(context) && hasAllFilesPermission()

    fun hasNotificationPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun openAllFilesAccessSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }.onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return if (mins >= 60L) {
        val hrs = mins / 60L
        "%d:%02d:%02d".format(hrs, mins % 60L, secs)
    } else {
        "%d:%02d".format(mins, secs)
    }
}

/**
 * Expressive squish + haptic feedback modifier reacting immediately on press.
 */
@Composable
fun Modifier.squishyPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = SonoraTheme.tokens.motion.effectivePressScale
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val motion = SonoraTheme.tokens.motion
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = motion.expressiveSpring(),
        label = "squish_scale"
    )
    LaunchedEffect(pressed) {
        if (pressed && !motion.reduceMotion) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Single unified M3 Expressive song card used across the entire app:
 * - Zero per-frame corner-radius animation: fixed idle/active shapes cross-fade cleanly via a
 *   single alpha float inside `drawBehind` (~220 ms, no bounce).
 * - Supports optional track number bubble, leading slot (drag handle), trailing slot,
 *   outsideTrailingSlot (e.g. Most Played count badge outside the card surface),
 *   and customizable left/right swipe actions.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SonoraTrackRow(
    track: TrackEntity,
    index: Int,
    count: Int,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onLocate: (() -> Unit)? = null,
    onEditTags: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    isFavorite: Boolean = false,
    onOpenActions: (() -> Unit)? = null,
    trackNumber: Int? = null,
    showDurationTrailing: Boolean = false,
    leadingSlot: (@Composable () -> Unit)? = null,
    trailingSlot: (@Composable () -> Unit)? = null,
    outsideTrailingSlot: (@Composable () -> Unit)? = null,
    suppressPlayCountBadge: Boolean = false,
    artCacheOnly: Boolean = false,
    enableSwipe: Boolean = true,
    swipeContextList: List<TrackEntity>? = null,
    rowTestTag: String = "track_row_${track.id}",
    menuTestTag: String = "track_menu_${track.id}"
) {
    val interactionSource = remember { MutableInteractionSource() }
    val motion = SonoraTheme.tokens.motion
    val haptic = LocalHapticFeedback.current
    val swipeDispatcher = LocalSonoraSwipeDispatcher.current

    val idleTop = if (index == 0) 24.dp else 6.dp
    val idleBottom = if (index == count - 1) 24.dp else 6.dp
    val idleShape = remember(idleTop, idleBottom) {
        RoundedCornerShape(
            topStart = idleTop,
            topEnd = idleTop,
            bottomStart = idleBottom,
            bottomEnd = idleBottom
        )
    }
    val activeShape = remember { RoundedCornerShape(28.dp) }
    val isHighlighted = isPlaying || isSelected
    val fadeSpec = if (motion.reduceMotion) snap<Float>() else tween<Float>(220, easing = FastOutSlowInEasing)
    val activeProgress by animateFloatAsState(
        targetValue = if (isHighlighted) 1f else 0f,
        animationSpec = fadeSpec,
        label = "row_state_fade"
    )
    val targetShape = if (isHighlighted) activeShape else idleShape

    val cs = MaterialTheme.colorScheme
    val idleBg = cs.surfaceContainer.copy(alpha = 0.88f)
    val activeBg = if (isSelected) cs.secondaryContainer else cs.primaryContainer
    val titleColor = lerp(cs.onSurface, if (isSelected) cs.onSecondaryContainer else cs.onPrimaryContainer, activeProgress)
    val subtitleColor = lerp(
        cs.onSurfaceVariant,
        if (isSelected) cs.onSecondaryContainer.copy(alpha = 0.78f) else cs.onPrimaryContainer.copy(alpha = 0.80f),
        activeProgress
    )

    val rowBody: @Composable (Modifier) -> Unit = { bodyMod ->
        Box(
            modifier = bodyMod
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .squishyPress(interactionSource, pressedScale = 0.985f)
                .drawBehind {
                    val p = activeProgress
                    if (p <= 0.001f) {
                        val outline = idleShape.createOutline(size, layoutDirection, this)
                        drawOutline(outline, color = idleBg)
                    } else if (p >= 0.999f) {
                        val outline = activeShape.createOutline(size, layoutDirection, this)
                        drawOutline(outline, color = activeBg)
                    } else {
                        val idleOutline = idleShape.createOutline(size, layoutDirection, this)
                        drawOutline(idleOutline, color = idleBg, alpha = 1f - p)
                        val activeOutline = activeShape.createOutline(size, layoutDirection, this)
                        drawOutline(activeOutline, color = activeBg, alpha = p)
                    }
                }
                .clip(targetShape)
                .combinedClickable(
                    interactionSource = interactionSource,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onClick,
                    onLongClick = onLongClick?.let { longAction ->
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            longAction()
                        }
                    }
                )
                .then(
                    if (isSelected) Modifier.border(1.5.dp, cs.primary, targetShape)
                    else Modifier
                )
                .testTag(rowTestTag)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (leadingSlot != null) 4.dp else 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (leadingSlot != null) 8.dp else 12.dp)
            ) {
                if (leadingSlot != null) {
                    leadingSlot()
                }
                val artShapes = SonoraTheme.tokens.themeConfig.shapes
                val listArtShape = remember(artShapes) { artShapes.listArtShape() }
                val badgeLabel = remember(trackNumber) { formatTrackNumberBadge(trackNumber) }
                val (safeX, safeY) = remember(artShapes) { trackBadgeSafeInsetFraction(artShapes.resolved().listArt) }
                Box(modifier = Modifier.size(56.dp)) {
                    SonoraArtwork(
                        contentUri = track.contentUri,
                        filePath = track.filePath,
                        albumId = track.albumId,
                        contentDescription = track.title,
                        shape = listArtShape,
                        iconSize = 22.dp,
                        maxDecodePx = 168,
                        songId = track.id,
                        lastModifiedMs = track.lastModifiedMs,
                        sizeBytes = track.sizeBytes,
                        cacheOnly = artCacheOnly,
                        modifier = Modifier.matchParentSize()
                    )
                    if (badgeLabel != null && !isSelected) {
                        BoxWithConstraints(modifier = Modifier.matchParentSize()) {
                            val padStart = maxWidth * safeX
                            val padTop = maxHeight * safeY
                            Surface(
                                shape = CircleShape,
                                color = if (isPlaying) cs.primary else cs.inverseSurface.copy(alpha = 0.88f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = padStart, top = padTop)
                                    .testTag("track_number_bubble_${track.id}")
                            ) {
                                Text(
                                    text = badgeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = SonoraMonoFont,
                                        fontSize = MaterialTheme.typography.labelSmall.fontSize * 0.82f,
                                        lineHeight = MaterialTheme.typography.labelSmall.lineHeight * 0.82f
                                    ),
                                    color = if (isPlaying) cs.onPrimary else cs.inverseOnSurface,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(listArtShape)
                            .background(cs.primary.copy(alpha = 0.76f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = cs.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            val metadataConfig = LocalSongMetadataDisplayConfig.current
            val personalStates = LocalPersonalStatesByFp.current
            val personalState = personalStates[track.fingerprint]
            val nextBadges = remember(metadataConfig, suppressPlayCountBadge, track.id, track.year, track.album, track.artist, track.genre, track.durationMs, track.trackNumber, track.folderName, track.formatExtension, track.sampleRateHz, track.bitrateKbps, track.bitDepth, personalState) {
                metadataConfig.formatNextToTitleBadges(track, personalState, suppressPlayCount = suppressPlayCountBadge)
            }
            val underLine = remember(metadataConfig, suppressPlayCountBadge, track.id, track.year, track.album, track.artist, track.genre, track.durationMs, track.trackNumber, track.folderName, track.formatExtension, track.sampleRateHz, track.bitrateKbps, track.bitDepth, personalState) {
                metadataConfig.formatUnderTitleLine(track, personalState, suppressPlayCount = suppressPlayCountBadge)
            }
            val badgeBg = when {
                isSelected -> cs.primary.copy(alpha = 0.16f)
                isPlaying -> cs.primary.copy(alpha = 0.20f)
                else -> cs.surfaceContainerHighest.copy(alpha = 0.90f)
            }
            val badgeFg = when {
                isSelected -> cs.onSecondaryContainer
                isPlaying -> cs.onPrimaryContainer
                else -> cs.onSurfaceVariant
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
                        text = track.title.ifBlank { track.displayName },
                        style = MaterialTheme.typography.titleMedium,
                        color = titleColor,
                        maxLines = if (isPlaying && !motion.reduceMotion) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = nextBadges.isNotEmpty())
                            .then(
                                if (isPlaying && !motion.reduceMotion) Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                                else Modifier
                            )
                    )
                    if (nextBadges.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            nextBadges.take(3).forEach { badge ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = badgeBg
                                ) {
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeFg,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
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
                                color = badgeBg
                            ) {
                                Text(
                                    text = badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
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
                        color = subtitleColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (trailingSlot != null) {
                trailingSlot()
            } else if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) cs.primary else Color.Transparent)
                            .border(
                                width = 2.dp,
                                color = if (isSelected) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.6f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = cs.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                if (showDurationTrailing) {
                    Text(
                        text = formatDuration(track.durationMs),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = SonoraMonoFont),
                        color = subtitleColor,
                        maxLines = 1
                    )
                }
                val songActions = LocalSonoraSongActions.current
                IconButton(
                    onClick = {
                        onOpenActions?.invoke() ?: songActions.open(SongActionRequest(track = track))
                    },
                    modifier = Modifier.testTag(menuTestTag)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (isPlaying) cs.primary.copy(alpha = 0.18f)
                                else cs.surfaceContainerHighest.copy(alpha = 0.85f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Track options",
                            tint = if (isPlaying) cs.onPrimaryContainer else cs.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            }
        }
    }

    val swipeEnabled = enableSwipe && !isSelectionMode && leadingSlot == null
    if (outsideTrailingSlot != null) {
        Row(
            modifier = modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SonoraSwipeRowContainer(
                swipeRightAction = swipeDispatcher.config.swipeRight,
                swipeLeftAction = swipeDispatcher.config.swipeLeft,
                enabled = swipeEnabled,
                shape = targetShape,
                onTriggerRight = {
                    swipeDispatcher.onExecute(swipeDispatcher.config.swipeRight, track, index, swipeContextList)
                },
                onTriggerLeft = {
                    swipeDispatcher.onExecute(swipeDispatcher.config.swipeLeft, track, index, swipeContextList)
                },
                modifier = Modifier.weight(1f)
            ) {
                rowBody(Modifier)
            }
            outsideTrailingSlot()
        }
    } else {
        SonoraSwipeRowContainer(
            swipeRightAction = swipeDispatcher.config.swipeRight,
            swipeLeftAction = swipeDispatcher.config.swipeLeft,
            enabled = swipeEnabled,
            shape = targetShape,
            onTriggerRight = {
                swipeDispatcher.onExecute(swipeDispatcher.config.swipeRight, track, index, swipeContextList)
            },
            onTriggerLeft = {
                swipeDispatcher.onExecute(swipeDispatcher.config.swipeLeft, track, index, swipeContextList)
            },
            modifier = modifier
        ) {
            rowBody(Modifier)
        }
    }
}

/**
 * Small play-count badge rendered beside a [SonoraTrackRow] (outside the card surface)
 * strictly on Most Played lists (Item 1.3).
 */
@Composable
fun MostPlayedCountBadge(
    playCount: Int,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = cs.primaryContainer.copy(alpha = 0.85f),
        modifier = modifier
            .heightIn(min = 36.dp)
            .testTag("most_played_count_badge")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = playCount.toString(),
                style = MaterialTheme.typography.labelLarge.copy(fontFamily = SonoraMonoFont),
                color = cs.onPrimaryContainer,
                maxLines = 1
            )
            Text(
                text = if (playCount == 1) "play" else "plays",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onPrimaryContainer.copy(alpha = 0.78f),
                maxLines = 1
            )
        }
    }
}

/**
 * Draggable fast scroller displaying a live letter bubble while dragging.
 */
@Composable
fun SonoraFastScroller(
    listState: LazyListState,
    itemCount: Int,
    labelProvider: (Int) -> String,
    modifier: Modifier = Modifier
) {
    if (itemCount < 18) return
    val scope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }

    val currentFraction = if (isDragging) dragFraction else {
        (listState.firstVisibleItemIndex.toFloat() / (itemCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    val activeIdx = (currentFraction * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
    val bubbleText = remember(activeIdx, itemCount) {
        labelProvider(activeIdx).trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(36.dp)
            .pointerInput(itemCount) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val frac = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        dragFraction = frac
                        val idx = (frac * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
                        scope.launch { listState.scrollToItem(idx) }
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        dragFraction = frac
                        val idx = (frac * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
                        scope.launch { listState.scrollToItem(idx) }
                    }
                )
            }
    ) {
        val trackHeightPx = constraints.maxHeight.coerceAtLeast(1)
        val thumbOffsetY = ((trackHeightPx - 96) * currentFraction).roundToInt().coerceAtLeast(0)

        // Subtle thumb pill
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 4.dp)
                .offset { IntOffset(0, thumbOffsetY) }
                .width(if (isDragging) 10.dp else 6.dp)
                .height(36.dp)
                .clip(CircleShape)
                .background(
                    if (isDragging) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
        )

        if (isDragging) {
            Surface(
                shape = SonoraExpressiveShapes.Cookie7Shape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(-130, (thumbOffsetY - 24).coerceAtLeast(0)) }
                    .size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = bubbleText,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun SonoraEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(SonoraExpressiveShapes.Cookie9Shape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(38.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(modifier = Modifier.height(6.dp))
            action()
        }
    }
}

@Composable
fun SonoraEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector = androidx.compose.material.icons.Icons.Rounded.LibraryMusic
) {
    SonoraEmptyState(
        icon = icon,
        title = title,
        body = subtitle,
        modifier = modifier,
        action = if (actionLabel != null && onAction != null) {
            {
                androidx.compose.material3.Button(
                    onClick = onAction,
                    shape = CircleShape
                ) {
                    Text(actionLabel)
                }
            }
        } else null
    )
}

object FormatUtils {
    fun formatDuration(ms: Long): String = com.example.core.ui.formatDuration(ms)
}

@Composable
fun VinylSonicEmblem(size: Dp = 104.dp, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        drawCircle(color = container, radius = r)
        drawCircle(color = primary.copy(alpha = 0.25f), radius = r * 0.80f, style = Stroke(width = 2.5f))
        drawCircle(color = primary.copy(alpha = 0.35f), radius = r * 0.62f, style = Stroke(width = 2f))
        drawCircle(color = primary, radius = r * 0.34f)
        drawCircle(color = tertiary, radius = r * 0.12f)
    }
}
