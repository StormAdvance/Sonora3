package com.example.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SdStorage
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys

private fun SortField.icon(): ImageVector = when (this) {
    SortField.TITLE -> Icons.Rounded.SortByAlpha
    SortField.ARTIST -> Icons.Rounded.Person
    SortField.ALBUM -> Icons.Rounded.Album
    SortField.ALBUM_ARTIST -> Icons.Rounded.Person
    SortField.YEAR -> Icons.Rounded.CalendarMonth
    SortField.ARTIST_YEAR -> Icons.Rounded.Person
    SortField.GENRE -> Icons.Rounded.Category
    SortField.TRACK_NUMBER -> Icons.Rounded.FormatListNumbered
    SortField.DURATION -> Icons.Rounded.Timer
    SortField.DATE_ADDED -> Icons.Rounded.Schedule
    SortField.DATE_MODIFIED -> Icons.Rounded.Update
    SortField.PLAY_COUNT -> Icons.Rounded.PlayArrow
    SortField.LAST_PLAYED -> Icons.Rounded.History
    SortField.RATING -> Icons.Rounded.Star
    SortField.FILE_NAME -> Icons.Rounded.Description
    SortField.FOLDER -> Icons.Rounded.Folder
    SortField.FILE_SIZE -> Icons.Rounded.SdStorage
    SortField.BITRATE -> Icons.Rounded.GraphicEq
    SortField.TRACK_COUNT -> Icons.Rounded.QueueMusic
    SortField.CUSTOM -> Icons.Rounded.DragIndicator
}

/**
 * Universal Sort Pill button + scrollable, dp-anchored animated popup:
 * - Pinned Order (Ascending/Descending) toggle stays visible while scrolling options.
 * - Window-aware max height so long option sets (like Songs) never clip off screen.
 * - Smooth spring scale + fade enter AND exit (popup stays mounted until exit finishes).
 * - Subtle row stagger respecting `reduceMotion`.
 */
@Composable
fun SonoraSortPill(
    listKey: String,
    currentOption: ListSortOption,
    onSelectOption: (ListSortOption) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    var pillHeightPx by remember { mutableIntStateOf(0) }
    val popupState = remember { MutableTransitionState(false) }
    LaunchedEffect(expanded) {
        popupState.targetState = expanded
    }

    val density = LocalDensity.current
    val view = LocalView.current
    val motion = SonoraTheme.tokens.motion
    val arrowRotation by animateFloatAsState(
        targetValue = if (currentOption.ascending) 0f else 180f,
        animationSpec = motion.expressiveSpring(),
        label = "sort_arrow_rot"
    )
    val availableFields = remember(listKey) { SortListKeys.availableFieldsFor(listKey) }

    val windowHeightDp = remember(view.height, density) {
        if (view.height > 0) with(density) { view.height.toDp() } else 640.dp
    }
    val maxListHeightDp = (windowHeightDp * 0.58f).coerceIn(280.dp, 420.dp)
    val anchorGapPx = with(density) { 8.dp.roundToPx() }
    val popupOffsetY = (if (pillHeightPx > 0) pillHeightPx else with(density) { 44.dp.roundToPx() }) + anchorGapPx

    Box(modifier = modifier) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            onClick = { expanded = !expanded },
            modifier = Modifier
                .onGloballyPositioned { pillHeightPx = it.size.height }
                .testTag("sort_pill_$listKey")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = if (currentOption.ascending) "Ascending" else "Descending",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = arrowRotation }
                )
                Text(
                    text = currentOption.field.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1
                )
            }
        }

        if (popupState.currentState || popupState.targetState) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, popupOffsetY),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true)
            ) {
                val cs = MaterialTheme.colorScheme
                val enterFade = if (motion.reduceMotion) snap<Float>() else tween<Float>(150)
                val exitFade = if (motion.reduceMotion) snap<Float>() else tween<Float>(130)
                AnimatedVisibility(
                    visibleState = popupState,
                    enter = fadeIn(animationSpec = enterFade) + scaleIn(
                        initialScale = if (motion.reduceMotion) 1f else 0.90f,
                        transformOrigin = TransformOrigin(0.92f, 0f),
                        animationSpec = motion.snappySpring()
                    ),
                    exit = fadeOut(animationSpec = exitFade) + scaleOut(
                        targetScale = if (motion.reduceMotion) 1f else 0.92f,
                        transformOrigin = TransformOrigin(0.92f, 0f),
                        animationSpec = exitFade
                    )
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = cs.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            cs.outlineVariant.copy(alpha = 0.45f)
                        ),
                        shadowElevation = 0.dp,
                        tonalElevation = 0.dp,
                        modifier = Modifier
                            .width(276.dp)
                            .testTag("sort_popup_surface")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Pinned Order toggle (never scrolls away)
                            val dirArrowRot by animateFloatAsState(
                                targetValue = if (currentOption.ascending) 0f else 180f,
                                animationSpec = motion.expressiveSpring(),
                                label = "panel_dir_rot"
                            )
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = cs.primaryContainer,
                                onClick = {
                                    onSelectOption(currentOption.copy(ascending = !currentOption.ascending))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sort_direction_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "Order",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onPrimaryContainer.copy(alpha = 0.78f)
                                        )
                                        Text(
                                            text = if (currentOption.ascending) "Ascending" else "Descending",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = cs.onPrimaryContainer
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = cs.primary,
                                        modifier = Modifier.size(38.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowUpward,
                                                contentDescription = null,
                                                tint = cs.onPrimary,
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .graphicsLayer { rotationZ = dirArrowRot }
                                            )
                                        }
                                    }
                                }
                            }

                            // Scrollable options list with window-aware max height + edge fade
                            val optionsScroll = rememberScrollState()
                            val canScrollUp = optionsScroll.canScrollBackward
                            val canScrollDown = optionsScroll.canScrollForward
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = maxListHeightDp)
                                    .sonoraEdgeFade(
                                        topFadeHeight = 16.dp,
                                        bottomFadeHeight = 20.dp,
                                        showTopFade = { canScrollUp },
                                        showBottomFade = { canScrollDown }
                                    )
                                    .verticalScroll(optionsScroll),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                availableFields.forEachIndexed { idx, field ->
                                    val selected = field == currentOption.field
                                    val rowReveal by animateFloatAsState(
                                        targetValue = if (popupState.targetState) 1f else 0f,
                                        animationSpec = if (motion.reduceMotion) snap() else tween(
                                            durationMillis = 160,
                                            delayMillis = (idx.coerceAtMost(8) * 18)
                                        ),
                                        label = "sort_row_reveal_$idx"
                                    )
                                    Surface(
                                        shape = segmentedCardShape(idx, availableFields.size, outerCorner = 20.dp, innerCorner = 8.dp),
                                        color = if (selected) cs.secondaryContainer
                                        else cs.surfaceContainer,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                alpha = rowReveal
                                                translationY = (1f - rowReveal) * 10f
                                            }
                                            .clickable {
                                                onSelectOption(currentOption.copy(field = field))
                                                expanded = false
                                            }
                                            .testTag("sort_field_${field.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = field.icon(),
                                                contentDescription = null,
                                                tint = if (selected) cs.onSecondaryContainer
                                                else cs.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = field.label,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = if (selected) cs.onSecondaryContainer
                                                else cs.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                            RadioButton(
                                                selected = selected,
                                                onClick = {
                                                    onSelectOption(currentOption.copy(field = field))
                                                    expanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
