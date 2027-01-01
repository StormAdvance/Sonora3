package com.example.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.library.sorting.FabSide
import com.example.core.library.sorting.ListFabAction
import com.example.core.library.sorting.ListFabConfig
import com.example.core.library.sorting.LocalListFabConfig

private fun ListFabAction.icon(): ImageVector = when (this) {
    ListFabAction.PLAY_ALL -> Icons.Rounded.PlayArrow
    ListFabAction.SHUFFLE_ALL -> Icons.Rounded.Shuffle
    ListFabAction.SURPRISE_ME -> Icons.Rounded.AutoAwesome
    ListFabAction.GO_TO_CURRENT -> Icons.Rounded.MyLocation
    ListFabAction.RESUME_LIST -> Icons.Rounded.Restore
    ListFabAction.PLAY_FAVORITES -> Icons.Rounded.Favorite
    ListFabAction.ADD_SONGS -> Icons.Rounded.Add
    ListFabAction.SEARCH_IN_LIST -> Icons.Rounded.Search
    ListFabAction.SORT -> Icons.AutoMirrored.Rounded.Sort
    ListFabAction.SCROLL_TOP -> Icons.Rounded.KeyboardArrowUp
    ListFabAction.SCROLL_BOTTOM -> Icons.Rounded.KeyboardArrowDown
}

/**
 * Configurable floating action button shared across all Part 6 lists (Part 9).
 * - Tap runs the configured default action.
 * - Long-press expands the user-ordered menu of enabled actions.
 * - Honors hide, left/right side, size (S/M/L), and scroll-down visibility.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SonoraListFab(
    visibleByScroll: Boolean,
    onAction: (ListFabAction) -> Unit,
    modifier: Modifier = Modifier,
    config: ListFabConfig = LocalListFabConfig.current,
    availableActions: Set<ListFabAction> = ListFabAction.entries.toSet()
) {
    if (!config.visible) return
    val haptic = LocalHapticFeedback.current
    var expanded by remember { mutableStateOf(false) }
    val primaryAction = if (config.defaultAction in availableActions) {
        config.defaultAction
    } else {
        availableActions.firstOrNull() ?: ListFabAction.PLAY_ALL
    }
    val menuActions = remember(config.enabledActions, availableActions) {
        config.enabledActions.filter { it in availableActions && it != primaryAction }
    }
    val alignEnd = config.side == FabSide.END

    AnimatedVisibility(
        visible = visibleByScroll,
        enter = fadeIn() + scaleIn(initialScale = 0.8f),
        exit = fadeOut() + scaleOut(targetScale = 0.8f),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(visible = expanded && menuActions.isNotEmpty()) {
                Column(
                    horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    menuActions.forEach { action ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shadowElevation = 4.dp,
                            onClick = {
                                expanded = false
                                onAction(action)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = action.icon(),
                                    contentDescription = action.label,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = action.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(config.sizeMode.sizeDp.dp.coerceAtLeast(48.dp))
                    .combinedClickable(
                        onClick = {
                            if (expanded) expanded = false else onAction(primaryAction)
                        },
                        onLongClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (menuActions.isNotEmpty()) expanded = !expanded
                        }
                    )
                    .testTag("list_fab_primary")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = primaryAction.icon(),
                        contentDescription = primaryAction.label,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}
