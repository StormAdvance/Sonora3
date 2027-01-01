package com.example.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.audio.playback.SonoraShuffleMode
import com.example.core.companion.ShareCardRenderer
import com.example.core.designsystem.NowPlayingDesignId
import com.example.core.library.data.prefs.NowPlayingBarAction
import com.example.core.library.data.prefs.NowPlayingButtonsConfig
import com.example.core.ui.ArtworkDiskCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

enum class NowPlayingButtonBarStyle {
    EXPRESSIVE,
    UTILITY
}

fun NowPlayingBarAction.iconVector(playback: PlaybackUiState): ImageVector = when (this) {
    NowPlayingBarAction.STATS -> Icons.Rounded.BarChart
    NowPlayingBarAction.FAVORITE -> if (playback.isCurrentFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder
    NowPlayingBarAction.ORGANIZE -> Icons.Rounded.BookmarkBorder
    NowPlayingBarAction.LYRICS -> Icons.Rounded.Lyrics
    NowPlayingBarAction.QUEUE -> Icons.Rounded.QueueMusic
    NowPlayingBarAction.SHUFFLE -> Icons.Rounded.Shuffle
    NowPlayingBarAction.REPEAT -> playback.repeatMode.icon()
    NowPlayingBarAction.SLEEP_TIMER -> Icons.Rounded.Bedtime
    NowPlayingBarAction.AB_LOOP -> Icons.Rounded.Loop
    NowPlayingBarAction.QUOTE_CARD -> Icons.Rounded.FormatQuote
    NowPlayingBarAction.EQUALIZER -> Icons.Rounded.Equalizer
    NowPlayingBarAction.ADD_TO_PLAYLIST -> Icons.Rounded.PlaylistAdd
    NowPlayingBarAction.ADD_TO_CANVAS -> Icons.Rounded.DashboardCustomize
    NowPlayingBarAction.BOOKMARK -> Icons.Rounded.BookmarkAdd
    NowPlayingBarAction.SONG_INFO -> Icons.Rounded.Info
    NowPlayingBarAction.SHARE -> Icons.Rounded.Share
    NowPlayingBarAction.PLAYBACK_SPEED -> Icons.Rounded.Speed
}

private fun NowPlayingBarAction.isActionActive(
    playback: PlaybackUiState,
    hasLyrics: Boolean,
    metaIsEmpty: Boolean
): Boolean = when (this) {
    NowPlayingBarAction.FAVORITE -> playback.isCurrentFavorite
    NowPlayingBarAction.LYRICS -> hasLyrics
    NowPlayingBarAction.ORGANIZE -> !metaIsEmpty
    NowPlayingBarAction.SHUFFLE -> playback.shuffleMode != SonoraShuffleMode.OFF
    NowPlayingBarAction.REPEAT -> playback.repeatMode != SonoraRepeatMode.OFF
    NowPlayingBarAction.SLEEP_TIMER -> playback.sleepTimer.isActive
    NowPlayingBarAction.AB_LOOP -> playback.isAbLoopActive || playback.loopStartMs != null
    else -> false
}

private fun NowPlayingBarAction.invokeAction(cb: NowPlayingCallbacks) {
    when (this) {
        NowPlayingBarAction.STATS -> cb.onOpenStats()
        NowPlayingBarAction.FAVORITE -> cb.onToggleFavorite()
        NowPlayingBarAction.ORGANIZE -> cb.onOpenOrganize()
        NowPlayingBarAction.LYRICS -> cb.onOpenLyrics()
        NowPlayingBarAction.QUEUE -> cb.onOpenQueue()
        NowPlayingBarAction.SHUFFLE -> cb.onCycleShuffle()
        NowPlayingBarAction.REPEAT -> cb.onCycleRepeat()
        NowPlayingBarAction.SLEEP_TIMER -> cb.onOpenSleepTimer()
        NowPlayingBarAction.AB_LOOP -> cb.onCycleAbLoop()
        NowPlayingBarAction.QUOTE_CARD -> cb.onOpenQuoteCard()
        NowPlayingBarAction.EQUALIZER -> cb.onOpenEqualizer()
        NowPlayingBarAction.ADD_TO_PLAYLIST -> cb.onAddToPlaylist()
        NowPlayingBarAction.ADD_TO_CANVAS -> cb.onAddToCanvas()
        NowPlayingBarAction.BOOKMARK -> cb.onAddQuickBookmark()
        NowPlayingBarAction.SONG_INFO -> cb.onOpenSongInfo()
        NowPlayingBarAction.SHARE -> cb.onShareTrack()
        NowPlayingBarAction.PLAYBACK_SPEED -> cb.onOpenPlaybackSpeed()
    }
}

/**
 * Shared customizable Now Playing button bar for ALL 8 designs.
 * - Normal mode: renders 1..5 active buttons (or empty on GESTURE_ONLY until customized)
 *   with live active states, shuffle Random/Smart long-press menu, and repeat mode long-press.
 * - Long-pressing the bar (or opening Settings → Now Playing → Buttons) enters REAL
 *   in-place edit mode right on the Now Playing screen: drag-and-drop reorder live,
 *   tap unused actions below to add, tap × to remove, toggle Global vs This design only,
 *   reset to global / reset to default, and tap Done.
 */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NowPlayingCustomizableButtonBar(
    design: NowPlayingDesignId,
    playback: PlaybackUiState,
    hasLyrics: Boolean,
    metaIsEmpty: Boolean,
    cb: NowPlayingCallbacks,
    style: NowPlayingButtonBarStyle,
    modifier: Modifier = Modifier,
    activePillBg: Color = MaterialTheme.colorScheme.primaryContainer,
    inactivePillBg: Color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
    activeTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    inactiveTint: Color = MaterialTheme.colorScheme.onSurface
) {
    val stageCtx = LocalNowPlayingStageContext.current
    val haptic = LocalHapticFeedback.current
    val cs = MaterialTheme.colorScheme
    val config = stageCtx.buttonsConfig
    val isEditing = stageCtx.isEditingButtons
    val allowEmpty = design == NowPlayingDesignId.GESTURE_ONLY
    val actions = config.actionsFor(design)

    var editThisDesignOnly by remember(isEditing, design) {
        mutableStateOf(config.hasOverride(design) || design == NowPlayingDesignId.GESTURE_ONLY)
    }
    var draftActions by remember(isEditing, editThisDesignOnly, design) {
        mutableStateOf(
            if (editThisDesignOnly) config.actionsFor(design)
            else config.globalActions
        )
    }
    var isDragging by remember { mutableStateOf(false) }

    LaunchedEffect(config, isEditing, editThisDesignOnly, design) {
        if (!isDragging && isEditing) {
            draftActions = if (editThisDesignOnly) config.actionsFor(design) else config.globalActions
        }
    }

    val commitDraft: (List<NowPlayingBarAction>) -> Unit = { updated ->
        val nextCfg = if (editThisDesignOnly) {
            config.withDesignOverride(design, updated)
        } else {
            config.withGlobal(updated)
        }
        stageCtx.onUpdateButtonsConfig(nextCfg)
    }

    if (isEditing) {
        BackHandler { stageCtx.onExitEditButtonsMode() }
    }

    if (!isEditing && actions.isEmpty()) {
        // GESTURE_ONLY stays completely clean until the user adds buttons via Settings → Now Playing → Buttons
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (!isEditing) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("np_button_bar"),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                actions.forEachIndexed { idx, action ->
                    val isActive = action.isActionActive(playback, hasLyrics, metaIsEmpty)
                    val isFav = action == NowPlayingBarAction.FAVORITE && playback.isCurrentFavorite
                    val isLyricsActive = action == NowPlayingBarAction.LYRICS && hasLyrics
                    val inter = remember { MutableInteractionSource() }
                    var showShuffleMenu by remember { mutableStateOf(false) }
                    val cornerOuter = if (style == NowPlayingButtonBarStyle.EXPRESSIVE) 28.dp else 24.dp
                    val cornerInner = if (style == NowPlayingButtonBarStyle.EXPRESSIVE) 9.dp else 8.dp
                    val shape = RoundedCornerShape(
                        topStart = if (idx == 0) cornerOuter else cornerInner,
                        bottomStart = if (idx == 0) cornerOuter else cornerInner,
                        topEnd = if (idx == actions.lastIndex) cornerOuter else cornerInner,
                        bottomEnd = if (idx == actions.lastIndex) cornerOuter else cornerInner
                    )
                    val bg = when {
                        isFav -> cs.errorContainer
                        isLyricsActive -> cs.primaryContainer
                        isActive -> activePillBg
                        else -> inactivePillBg
                    }
                    val tint = when {
                        isFav -> cs.onErrorContainer
                        isLyricsActive -> cs.onPrimaryContainer
                        isActive -> activeTint
                        else -> inactiveTint
                    }
                    val btnHeight = if (style == NowPlayingButtonBarStyle.EXPRESSIVE) 58.dp else 54.dp

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(btnHeight)
                            .instantBouncyPress(inter, 0.86f)
                            .clip(shape)
                            .background(bg)
                            .combinedClickable(
                                interactionSource = inter,
                                indication = androidx.compose.material3.ripple(bounded = true),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    action.invokeAction(cb)
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    when (action) {
                                        NowPlayingBarAction.SHUFFLE -> showShuffleMenu = true
                                        NowPlayingBarAction.REPEAT -> cb.onLongPressRepeat()
                                        else -> stageCtx.onEnterEditButtonsMode()
                                    }
                                }
                            )
                            .testTag("np_action_${action.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = action.iconVector(playback),
                            contentDescription = when (action) {
                                NowPlayingBarAction.SHUFFLE -> "Shuffle: ${playback.shuffleMode.label}"
                                NowPlayingBarAction.REPEAT -> "Repeat: ${playback.repeatMode.label}"
                                else -> action.label
                            },
                            tint = tint,
                            modifier = Modifier.size(if (style == NowPlayingButtonBarStyle.EXPRESSIVE) 25.dp else 24.dp)
                        )
                        if (action == NowPlayingBarAction.REPEAT && playback.repeatMode == SonoraRepeatMode.REPEAT_N) {
                            val fs = com.example.core.designsystem.LocalSonoraFontScale.current
                            Text(
                                text = playback.repeatRemaining.toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (9f * fs).sp
                                ),
                                color = cs.primary,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp)
                            )
                        }
                        if (action == NowPlayingBarAction.SLEEP_TIMER && playback.sleepTimer.isActive) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(cs.primary)
                            )
                        }
                        if (action == NowPlayingBarAction.SHUFFLE) {
                            ShuffleModeDropdownMenu(
                                expanded = showShuffleMenu,
                                currentMode = playback.shuffleMode,
                                onSelectMode = { mode ->
                                    showShuffleMenu = false
                                    cb.onSetShuffleMode(mode)
                                },
                                onCustomizeBar = {
                                    showShuffleMenu = false
                                    stageCtx.onEnterEditButtonsMode()
                                },
                                onDismiss = { showShuffleMenu = false }
                            )
                        }
                    }
                }
            }
        } else {
            // LIVE IN-PLACE EDIT MODE directly on the actual Now Playing button bar
            val rowState = rememberLazyListState()
            val reorderState = rememberReorderableLazyListState(rowState) { from, to ->
                val fromIdx = from.index
                val toIdx = to.index
                if (fromIdx in draftActions.indices && toIdx in draftActions.indices && fromIdx != toIdx) {
                    draftActions = draftActions.toMutableList().apply {
                        add(toIdx, removeAt(fromIdx))
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surfaceContainerHigh.copy(alpha = 0.94f),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, cs.primary.copy(alpha = 0.55f), RoundedCornerShape(24.dp))
                    .testTag("np_button_bar_editor")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Edit buttons (${draftActions.size}/${NowPlayingBarAction.MAX_BAR_ACTIONS})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = cs.onSurface
                            )
                            Text(
                                "Drag to reorder · tap × to remove · tap below to add",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                commitDraft(draftActions)
                                stageCtx.onExitEditButtonsMode()
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("np_buttons_done_button")
                        ) {
                            Text("Done")
                        }
                    }

                    // Active bar with live drag-and-drop
                    if (draftActions.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth().height(56.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "Empty bar — tap actions below to add up to 5",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        LazyRow(
                            state = rowState,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth().height(64.dp)
                        ) {
                            itemsIndexed(
                                items = draftActions,
                                key = { _, a -> "edit_btn_${a.id}" }
                            ) { _, action ->
                                ReorderableItem(reorderState, key = "edit_btn_${action.id}") { dragging ->
                                    val minAllowed = if (allowEmpty && editThisDesignOnly) 0 else NowPlayingBarAction.MIN_BAR_ACTIONS
                                    val canRemove = draftActions.size > minAllowed
                                    Box(modifier = Modifier.width(68.dp).height(62.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (dragging) cs.primaryContainer else cs.surfaceContainerLowest,
                                            shadowElevation = if (dragging) 6.dp else 1.dp,
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .fillMaxWidth()
                                                .height(54.dp)
                                                .draggableHandle(
                                                    onDragStarted = {
                                                        isDragging = true
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    },
                                                    onDragStopped = {
                                                        isDragging = false
                                                        commitDraft(draftActions)
                                                    }
                                                )
                                        ) {
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                                modifier = Modifier.padding(horizontal = 4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = action.iconVector(playback),
                                                    contentDescription = "Reorder ${action.label}",
                                                    tint = if (dragging) cs.onPrimaryContainer else cs.onSurface,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = action.shortLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (canRemove) {
                                            Surface(
                                                shape = CircleShape,
                                                color = cs.errorContainer,
                                                onClick = {
                                                    val next = draftActions.filterNot { it == action }
                                                    draftActions = next
                                                    commitDraft(next)
                                                },
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(24.dp)
                                                    .testTag("np_btn_remove_${action.id}")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        Icons.Rounded.Close,
                                                        contentDescription = "Remove ${action.label}",
                                                        tint = cs.onErrorContainer,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Scope switch: Global vs This design only
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !editThisDesignOnly,
                            onClick = {
                                editThisDesignOnly = false
                                draftActions = config.globalActions
                            },
                            label = { Text("Global") }
                        )
                        FilterChip(
                            selected = editThisDesignOnly,
                            onClick = {
                                editThisDesignOnly = true
                                draftActions = config.actionsFor(design)
                            },
                            label = { Text("This design (${design.label})") }
                        )
                    }

                    // Unused actions tray (all remaining actions from the 17-action registry)
                    val unused = remember(draftActions) {
                        NowPlayingBarAction.entries.filterNot { it in draftActions }
                    }
                    AnimatedVisibility(
                        visible = unused.isNotEmpty(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (draftActions.size >= NowPlayingBarAction.MAX_BAR_ACTIONS) {
                                    "Remove a button above to add another"
                                } else {
                                    "Add button (${unused.size} available)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                unused.forEach { action ->
                                    val canAdd = draftActions.size < NowPlayingBarAction.MAX_BAR_ACTIONS
                                    AssistChip(
                                        enabled = canAdd,
                                        onClick = {
                                            val next = (draftActions + action).take(NowPlayingBarAction.MAX_BAR_ACTIONS)
                                            draftActions = next
                                            commitDraft(next)
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = action.iconVector(playback),
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text(action.shortLabel, maxLines = 1) },
                                        modifier = Modifier.testTag("np_btn_add_${action.id}")
                                    )
                                }
                            }
                        }
                    }

                    // Reset actions row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        if (editThisDesignOnly && config.hasOverride(design)) {
                            TextButton(onClick = {
                                val nextCfg = config.resetDesignToGlobal(design)
                                stageCtx.onUpdateButtonsConfig(nextCfg)
                                draftActions = nextCfg.actionsFor(design)
                            }) {
                                Text("Reset to global")
                            }
                        }
                        TextButton(onClick = {
                            val nextCfg = if (editThisDesignOnly) {
                                config.resetDesignToDefault(design)
                            } else {
                                config.withGlobal(NowPlayingButtonsConfig.DEFAULT_GLOBAL_ACTIONS)
                            }
                            stageCtx.onUpdateButtonsConfig(nextCfg)
                            draftActions = if (editThisDesignOnly) nextCfg.actionsFor(design) else nextCfg.globalActions
                        }) {
                            Text("Reset to default")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShuffleModeDropdownMenu(
    expanded: Boolean,
    currentMode: SonoraShuffleMode,
    onSelectMode: (SonoraShuffleMode) -> Unit,
    onDismiss: () -> Unit,
    onCustomizeBar: (() -> Unit)? = null
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text(if (currentMode == SonoraShuffleMode.RANDOM) "Random shuffle ✓" else "Random shuffle") },
            onClick = { onSelectMode(SonoraShuffleMode.RANDOM) }
        )
        DropdownMenuItem(
            text = { Text(if (currentMode == SonoraShuffleMode.SMART) "Smart shuffle ✓" else "Smart shuffle") },
            onClick = { onSelectMode(SonoraShuffleMode.SMART) }
        )
        if (currentMode != SonoraShuffleMode.OFF) {
            DropdownMenuItem(
                text = { Text("Turn shuffle off") },
                onClick = { onSelectMode(SonoraShuffleMode.OFF) }
            )
        }
        if (onCustomizeBar != null) {
            DropdownMenuItem(
                text = { Text("Customize buttons") },
                onClick = onCustomizeBar
            )
        }
    }
}

@Composable
fun NowPlayingQuoteCardDialog(
    item: QueueItem,
    initialQuote: String?,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var quoteText by remember(item.instanceId) { mutableStateOf(initialQuote?.take(220) ?: "") }
    val accentArgb = MaterialTheme.colorScheme.primary.toArgb()
    var coverBitmap by remember(item.trackId) { mutableStateOf<android.graphics.Bitmap?>(null) }
    val artworkCacheEntry = com.example.core.ui.LocalArtworkCacheMap.current[item.trackId]
    LaunchedEffect(item.trackId, artworkCacheEntry?.coverPath, artworkCacheEntry?.thumbPath, item.contentUri, item.filePath) {
        coverBitmap = withContext(Dispatchers.IO) {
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
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Share quote card", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                Text("${item.title} · ${item.artist}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                OutlinedTextField(
                    value = quoteText,
                    onValueChange = { quoteText = it },
                    label = { Text("Lyric or memory line") },
                    minLines = 2,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Spacer(Modifier.width(8.dp))
                    Button(onClick = {
                        val bmp = ShareCardRenderer.renderQuoteCard(
                            title = item.title,
                            artist = item.artist,
                            quote = quoteText.ifBlank { item.title },
                            coverBitmap = coverBitmap,
                            accentColorInt = accentArgb
                        )
                        ShareCardRenderer.shareBitmapAsPng(
                            context = context,
                            bitmap = bmp,
                            fileName = "sonata_quote_${item.trackId}.png",
                            chooserTitle = "Share quote card"
                        )
                        onDismiss()
                    }) { Text("Share PNG") }
                }
            }
        }
    }
}

@Composable
fun NowPlayingSpeedDialog(
    initialSpeed: Float,
    initialPitchSemitones: Float,
    initialLinkSpeedPitch: Boolean,
    onApply: (speed: Float, pitchSemitones: Float, link: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var speed by remember { mutableFloatStateOf(initialSpeed.coerceIn(0.25f, 4.0f)) }
    var pitch by remember { mutableFloatStateOf(initialPitchSemitones.coerceIn(-12f, 12f)) }
    var link by remember { mutableStateOf(initialLinkSpeedPitch) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Playback speed") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Speed: ${"%.2f".format(speed)}x", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = speed,
                    onValueChange = {
                        speed = it
                        onApply(speed, pitch, link)
                    },
                    valueRange = 0.5f..2.0f
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Link speed & pitch", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(
                        checked = link,
                        onCheckedChange = {
                            link = it
                            onApply(speed, pitch, link)
                        }
                    )
                }
                if (!link) {
                    Text("Pitch: ${"%+.1f".format(pitch)} semitones", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = pitch,
                        onValueChange = {
                            pitch = it
                            onApply(speed, pitch, false)
                        },
                        valueRange = -12f..12f
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
        dismissButton = {
            TextButton(onClick = {
                speed = 1f
                pitch = 0f
                onApply(1f, 0f, link)
            }) { Text("Reset") }
        }
    )
}
