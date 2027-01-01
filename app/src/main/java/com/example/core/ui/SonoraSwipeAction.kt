package com.example.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAlt
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.SwipeAction
import com.example.core.library.data.prefs.SwipeActionsConfig
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Dispatcher provided at the app root so every [SonoraTrackRow] supports customizable
 * left/right swipe actions without wiring 15 lambdas through every screen.
 */
data class SonoraSwipeDispatcher(
    val config: SwipeActionsConfig = SwipeActionsConfig.Default,
    val onExecute: (action: SwipeAction, track: TrackEntity, indexInList: Int, contextList: List<TrackEntity>?) -> Unit = { _, _, _, _ -> }
)

val LocalSonoraSwipeDispatcher = compositionLocalOf { SonoraSwipeDispatcher() }

fun SwipeAction.icon(): ImageVector = when (this) {
    SwipeAction.NONE -> Icons.Rounded.MoreVert
    SwipeAction.PLAY_NEXT -> Icons.Rounded.PlaylistPlay
    SwipeAction.ADD_TO_QUEUE -> Icons.AutoMirrored.Rounded.QueueMusic
    SwipeAction.PLAY_NOW -> Icons.Rounded.PlayArrow
    SwipeAction.TOGGLE_FAVORITE -> Icons.Rounded.Favorite
    SwipeAction.ADD_TO_PLAYLIST -> Icons.AutoMirrored.Rounded.PlaylistAdd
    SwipeAction.ADD_TO_CANVAS -> Icons.Rounded.DashboardCustomize
    SwipeAction.EDIT_TAGS -> Icons.Rounded.Edit
    SwipeAction.NOTES_AND_MOOD -> Icons.Rounded.NoteAlt
    SwipeAction.RATE -> Icons.Rounded.Star
    SwipeAction.GO_TO_ALBUM -> Icons.Rounded.Album
    SwipeAction.GO_TO_ARTIST -> Icons.Rounded.Person
    SwipeAction.SHOW_DETAILS -> Icons.Rounded.Info
    SwipeAction.SHARE -> Icons.Rounded.Share
    SwipeAction.HIDE_FROM_LIBRARY -> Icons.Rounded.VisibilityOff
    SwipeAction.DELETE_FILE -> Icons.Rounded.DeleteOutline
    SwipeAction.OPEN_OPTIONS -> Icons.Rounded.MoreVert
}

@Composable
fun SwipeAction.backgroundTint(): Color {
    val cs = MaterialTheme.colorScheme
    return when (this) {
        SwipeAction.DELETE_FILE -> cs.errorContainer
        SwipeAction.HIDE_FROM_LIBRARY -> cs.tertiaryContainer
        SwipeAction.TOGGLE_FAVORITE -> cs.secondaryContainer
        SwipeAction.PLAY_NEXT, SwipeAction.ADD_TO_QUEUE, SwipeAction.PLAY_NOW -> cs.primaryContainer
        else -> cs.surfaceContainerHighest
    }
}

@Composable
fun SwipeAction.contentTint(): Color {
    val cs = MaterialTheme.colorScheme
    return when (this) {
        SwipeAction.DELETE_FILE -> cs.onErrorContainer
        SwipeAction.HIDE_FROM_LIBRARY -> cs.onTertiaryContainer
        SwipeAction.TOGGLE_FAVORITE -> cs.onSecondaryContainer
        SwipeAction.PLAY_NEXT, SwipeAction.ADD_TO_QUEUE, SwipeAction.PLAY_NOW -> cs.onPrimaryContainer
        else -> cs.onSurface
    }
}

/**
 * High-performance horizontal swipe container for song cards:
 * - Only intercepts horizontal drags (never fights vertical scrolling or system back edges).
 * - Triggers a single haptic tick when crossing the action threshold and scales icon/label up.
 * - Springs back after execution unless explicitly dismissed.
 */
@Composable
fun SonoraSwipeRowContainer(
    swipeRightAction: SwipeAction,
    swipeLeftAction: SwipeAction,
    enabled: Boolean,
    shape: Shape = RoundedCornerShape(16.dp),
    onTriggerRight: () -> Unit,
    onTriggerLeft: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val rightEnabled = enabled && swipeRightAction != SwipeAction.NONE
    val leftEnabled = enabled && swipeLeftAction != SwipeAction.NONE
    if (!rightEnabled && !leftEnabled) {
        Box(modifier = modifier) { content() }
        return
    }

    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val thresholdPx = with(density) { 84.dp.toPx() }
    val maxDragPx = with(density) { 128.dp.toPx() }
    val offsetX = remember { Animatable(0f) }
    var rawDragX by remember { mutableStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var crossed by remember { mutableStateOf(false) }
    var settleJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose {
            settleJob?.cancel()
            rawDragX = 0f
            isDragging = false
            crossed = false
        }
    }

    fun applyRubberBand(raw: Float, minEnabled: Boolean, maxEnabled: Boolean): Float {
        val clampedDir = when {
            raw > 0f && !maxEnabled -> 0f
            raw < 0f && !minEnabled -> 0f
            else -> raw
        }
        val mag = abs(clampedDir)
        if (mag <= thresholdPx) return clampedDir
        val excess = mag - thresholdPx
        val damped = thresholdPx + (maxDragPx - thresholdPx) * (1f - kotlin.math.exp(-excess / (thresholdPx * 0.9f)))
        return if (clampedDir >= 0f) damped.coerceAtMost(maxDragPx) else -damped.coerceAtMost(maxDragPx)
    }

    fun settleToRest() {
        isDragging = false
        crossed = false
        rawDragX = 0f
        settleJob?.cancel()
        settleJob = scope.launch {
            offsetX.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = 0.55f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            // Guarantee exact resting position after spring finishes
            if (offsetX.value != 0f) offsetX.snapTo(0f)
        }
    }

    val draggableState = rememberDraggableState { delta ->
        if (!isDragging) {
            settleJob?.cancel()
            isDragging = true
            rawDragX = offsetX.value
        }
        rawDragX += delta
        val damped = applyRubberBand(rawDragX, minEnabled = leftEnabled, maxEnabled = rightEnabled)
        val nowCrossed = abs(damped) >= thresholdPx
        if (nowCrossed && !crossed) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
        crossed = nowCrossed
        // Cancel any previous snap before issuing the latest one so nothing runs after onDragStopped
        settleJob?.cancel()
        settleJob = scope.launch {
            if (isDragging) {
                offsetX.snapTo(damped)
            }
        }
    }

    val cur = offsetX.value
    val activeAction = when {
        cur > 2f && rightEnabled -> swipeRightAction
        cur < -2f && leftEnabled -> swipeLeftAction
        else -> null
    }
    val progress = (abs(cur) / thresholdPx).coerceIn(0f, 1.25f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
    ) {
        if (activeAction != null) {
            val isRight = cur > 0f
            val bg = activeAction.backgroundTint()
            val fg = activeAction.contentTint()
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(bg)
                    .padding(horizontal = 20.dp),
                contentAlignment = if (isRight) Alignment.CenterStart else Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer {
                        val s = if (progress >= 1f) 1.12f else (0.86f + 0.14f * progress)
                        scaleX = s
                        scaleY = s
                        alpha = (progress * 1.15f).coerceIn(0f, 1f)
                    }
                ) {
                    if (!isRight) {
                        Text(
                            text = activeAction.shortLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = fg
                        )
                    }
                    Icon(
                        imageVector = activeAction.icon(),
                        contentDescription = activeAction.label,
                        tint = fg,
                        modifier = Modifier.size(22.dp)
                    )
                    if (isRight) {
                        Text(
                            text = activeAction.shortLabel,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = fg
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    onDragStarted = {
                        settleJob?.cancel()
                        isDragging = true
                        rawDragX = offsetX.value
                    },
                    onDragStopped = {
                        val finalOffset = if (isDragging) {
                            applyRubberBand(rawDragX, minEnabled = leftEnabled, maxEnabled = rightEnabled)
                        } else {
                            offsetX.value
                        }
                        val hitRight = rightEnabled && finalOffset >= thresholdPx
                        val hitLeft = leftEnabled && finalOffset <= -thresholdPx
                        if (hitRight) {
                            onTriggerRight()
                        } else if (hitLeft) {
                            onTriggerLeft()
                        }
                        settleToRest()
                    }
                )
        ) {
            content()
        }
    }
}
