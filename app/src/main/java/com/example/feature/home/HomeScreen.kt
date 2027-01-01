package com.example.feature.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import java.util.Calendar
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.designsystem.LocalSonoraHazeState
import com.example.core.designsystem.SonoraAmbientParticles
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraListTopShadow
import com.example.core.designsystem.topShadowProgressProvider
import com.example.core.library.data.ScanStatus
import com.example.core.library.data.db.LibraryCounts
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.NavTab
import com.example.core.library.data.prefs.SonoraSettings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import com.example.core.companion.HomeDiscoveryHelpers
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import java.io.File
import androidx.compose.foundation.layout.width
import com.example.core.companion.ListeningStatsReport
import com.example.core.ui.AddToPlaylistSheet
import com.example.core.ui.SonoraEmptyState
import com.example.core.ui.SonoraSelectionActionBar
import com.example.core.ui.SonoraTrackRow
import com.example.core.ui.shareTracks
import com.example.core.ui.sonoraListEdgeFade
import com.example.core.ui.sonoraTabEntranceItem
import dev.chrisbanes.haze.hazeSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: SonoraSettings,
    counts: LibraryCounts,
    scanStatus: ScanStatus,
    recentlyAdded: List<TrackEntity>,
    allTracks: List<TrackEntity>,
    currentTrackId: Long?,
    bottomPadding: Dp,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onTriggerScan: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFolders: () -> Unit,
    onNavigateTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onSaveScroll: ((Int, Int) -> Unit)? = null,
    playlists: List<PlaylistSummary> = emptyList(),
    onAddTracksToPlaylist: (Long, List<TrackEntity>) -> Unit = { _, _ -> },
    onCreatePlaylistAndAdd: (String, List<TrackEntity>) -> Unit = { _, _ -> },
    moods: List<MoodEntity> = emptyList(),
    trackMoods: List<TrackMoodCrossRef> = emptyList(),
    tags: List<com.example.core.library.data.db.TagEntity> = emptyList(),
    trackTags: List<com.example.core.library.data.db.TrackTagCrossRef> = emptyList(),
    allNotes: List<NoteEntity> = emptyList(),
    personalStates: Map<String, TrackPersonalStateEntity> = emptyMap(),
    statsReport: ListeningStatsReport = ListeningStatsReport(),
    onReshuffleMixes: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {}
) {
    val context = LocalContext.current
    val hazeState = LocalSonoraHazeState.current
    var selectedTrackIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var pendingPlaylistTracks by remember { mutableStateOf<List<TrackEntity>?>(null) }
    var showMoodMixSheet by remember { mutableStateOf(false) }
    val playerCovering = com.example.core.designsystem.LocalSonoraPlayerCovering.current
    val isSelectionMode = selectedTrackIds.isNotEmpty()
    BackHandler(enabled = !playerCovering && isSelectionMode) { selectedTrackIds = emptySet() }
    val listState = androidx.compose.runtime.remember {
        androidx.compose.foundation.lazy.LazyListState(
            firstVisibleItemIndex = initialScrollIndex,
            firstVisibleItemScrollOffset = initialScrollOffset
        )
    }
    androidx.compose.runtime.DisposableEffect(listState) {
        onDispose {
            onSaveScroll?.invoke(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }
    val retapController = com.example.core.ui.LocalSonoraNavRetapController.current
    val reduceMotion = com.example.core.designsystem.SonoraTheme.tokens.motion.reduceMotion
    androidx.compose.runtime.LaunchedEffect(retapController, listState, reduceMotion) {
        if (retapController == null) return@LaunchedEffect
        with(com.example.core.ui.SonoraNavScroll) {
            if (retapController.consumePending("home")) {
                listState.smoothScrollToTopSmart(reduceMotion)
            }
            retapController.events.collect { key ->
                if (key == "home") {
                    listState.smoothScrollToTopSmart(reduceMotion)
                }
            }
        }
    }
    val timePreset = remember {
        HomeDiscoveryHelpers.timeOfDayPresetForHour(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))
    }
    val greeting = remember(timePreset) {
        val icon = when (timePreset) {
            HomeDiscoveryHelpers.TimeOfDayPreset.MORNING -> Icons.Rounded.WbSunny
            HomeDiscoveryHelpers.TimeOfDayPreset.AFTERNOON -> Icons.Rounded.WbTwilight
            HomeDiscoveryHelpers.TimeOfDayPreset.EVENING -> Icons.Rounded.NightsStay
            HomeDiscoveryHelpers.TimeOfDayPreset.LATE_NIGHT -> Icons.Rounded.Bedtime
        }
        Triple(timePreset.greeting, timePreset.subtitle, icon)
    }
    val onThisDayNotes = remember(allNotes) { HomeDiscoveryHelpers.findOnThisDayNotes(allNotes) }
    val todayEpochDay = remember { System.currentTimeMillis() / com.example.core.library.playlists.SmartPlaylistEngine.DAY_MS }
    val effectiveReshuffleSeed = if (settings.mixReshuffleEpochDay == todayEpochDay) settings.mixReshuffleSeed else 0
    var homeMixes by remember {
        mutableStateOf<List<com.example.core.library.playlists.SmartPlaylistEngine.HomeMix>>(emptyList())
    }
    androidx.compose.runtime.LaunchedEffect(
        allTracks,
        personalStates,
        moods,
        trackMoods,
        tags,
        trackTags,
        settings.firstLaunchEpochMs,
        settings.initialImportCutoffSec,
        todayEpochDay,
        effectiveReshuffleSeed
    ) {
        homeMixes = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            com.example.core.library.playlists.SmartPlaylistEngine.buildHomeMixes(
                tracks = allTracks,
                personalStates = personalStates,
                moods = moods,
                trackMoods = trackMoods,
                tags = tags,
                trackTags = trackTags,
                firstLaunchEpochMs = settings.firstLaunchEpochMs,
                initialImportCutoffSec = settings.initialImportCutoffSec,
                epochDay = todayEpochDay,
                reshuffleSeed = effectiveReshuffleSeed
            )
        }
    }
    val personalMixCount = remember(homeMixes) { homeMixes.count { !it.isDailyRandom } }

    val glowCollapseProvider: () -> Float = {
        val raw = if (listState.firstVisibleItemIndex > 0) 1f
        else (listState.firstVisibleItemScrollOffset / 240f).coerceIn(0f, 1f)
        raw
    }

    com.example.core.ui.SonoraPullToRefreshBox(
        modifier = modifier.fillMaxSize()
    ) {
        com.example.core.designsystem.SonoraTopLeftGlowBackdrop(
            collapseProgressProvider = glowCollapseProvider,
            modifier = Modifier.align(Alignment.TopStart)
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .sonoraListEdgeFade(listState)
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header row: Time-of-day greeting + Settings button
            item(key = "home_header", contentType = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sonoraTabEntranceItem(0)
                        .statusBarsPadding()
                        .widthIn(max = 720.dp)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = greeting.third,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = greeting.first,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontWeight = FontWeight.Black,
                                letterSpacing = (-0.8).sp
                            ),
                            color = com.example.core.designsystem.SonoraTheme.tokens.headerTitleColor,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (counts.trackCount == 0) greeting.second
                            else "${greeting.second} • ${counts.trackCount} tracks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onTriggerScan,
                            modifier = Modifier.testTag("home_rescan_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rescan library")
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_settings_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (scanStatus.isScanning && (scanStatus.isInitialIndex || scanStatus.isFullReindex)) {
                item(key = "home_scan_banner", contentType = "banner") {
                    val p = scanStatus.progress
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_scan_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (p != null && p.total > 0) {
                                    if (scanStatus.isFullReindex) "Reindexing ${p.scanned} / ${p.total}"
                                    else "Scanning your library ${p.scanned} / ${p.total}"
                                } else {
                                    if (scanStatus.isFullReindex) "Reindexing your library…"
                                    else "Scanning your library…"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            LinearProgressIndicator(
                                progress = {
                                    if (p != null && p.total > 0) (p.scanned.toFloat() / p.total.toFloat()).coerceIn(0f, 1f)
                                    else 0.35f
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (allTracks.isEmpty() && !scanStatus.isScanning) {
                item(key = "home_empty", contentType = "empty") {
                    SonoraEmptyState(
                        title = "Your library is empty",
                        subtitle = "Choose which folders hold your music and run a scan to get started.",
                        actionLabel = "Choose folders & scan",
                        onAction = onOpenFolders,
                        modifier = Modifier.padding(top = 24.dp)
                    )
                }
            } else {
                // Quick actions
                item(key = "home_quick_actions", contentType = "actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sonoraTabEntranceItem(1)
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (allTracks.isNotEmpty()) onPlayFromList(allTracks.shuffled(), 0)
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("home_shuffle_all")
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Shuffle all")
                        }
                        FilledTonalButton(
                            onClick = {
                                val mix = HomeDiscoveryHelpers.buildTimeOfDayMix(
                                    tracks = allTracks,
                                    moods = moods,
                                    trackMoods = trackMoods,
                                    personalStates = personalStates,
                                    preset = timePreset
                                )
                                if (mix.isNotEmpty()) onPlayFromList(mix, 0)
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("home_time_mix")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(timePreset.mixLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Discovery & studio shortcuts
                item(key = "home_discovery_chips", contentType = "chips") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .sonoraTabEntranceItem(2)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = { showMoodMixSheet = true },
                            leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(18.dp)) },
                            label = { Text("Mood mix") },
                            modifier = Modifier.testTag("home_chip_mood_mix")
                        )
                        FilterChip(
                            selected = false,
                            onClick = onOpenDuplicates,
                            leadingIcon = { Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(18.dp)) },
                            label = { Text("Duplicates") },
                            modifier = Modifier.testTag("home_chip_duplicates")
                        )
                    }
                }

                // On This Day song memory card
                if (onThisDayNotes.isNotEmpty()) {
                    val featured = onThisDayNotes.first()
                    val matchedTrack = allTracks.firstOrNull { it.fingerprint == featured.targetKey }
                    item(key = "home_on_this_day", contentType = "memory") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f),
                            onClick = {
                                if (matchedTrack != null) onPlayFromList(listOf(matchedTrack), 0)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (!featured.photoUri.isNullOrBlank()) {
                                    AsyncImage(
                                        model = File(featured.photoUri),
                                        contentDescription = "Memory photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "On this day",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        featured.body,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    matchedTrack?.let {
                                        Text(
                                            "${it.title} · ${it.artist}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.75f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Smart & Daily Mixes (Task 11)
                if (homeMixes.isNotEmpty()) {
                    item(key = "home_mixes_header", contentType = "section_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .sonoraTabEntranceItem(3)
                                .padding(start = 4.dp, top = 8.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Made for you",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            FilledTonalButton(
                                onClick = onReshuffleMixes,
                                modifier = Modifier.testTag("home_reshuffle_mixes_button")
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.size(6.dp))
                                Text("Reshuffle")
                            }
                        }
                    }

                    item(key = "home_mixes_grid", contentType = "mixes") {
                        val rows = if (homeMixes.size >= 2) 2 else 1
                        val gridHeight = if (rows == 2) 244.dp else 118.dp
                        LazyHorizontalGrid(
                            rows = GridCells.Fixed(rows),
                            modifier = Modifier
                                .fillMaxWidth()
                                .sonoraTabEntranceItem(4)
                                .height(gridHeight)
                                .testTag("home_mixes_grid"),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(end = 36.dp)
                        ) {
                            gridItems(
                                items = homeMixes,
                                key = { it.id },
                                contentType = { "mix_card" }
                            ) { mix ->
                                Surface(
                                    shape = RoundedCornerShape(22.dp),
                                    color = if (mix.isDailyRandom) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                                    else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                                    onClick = { onPlayFromList(mix.tracks, 0) },
                                    modifier = Modifier
                                        .width(214.dp)
                                        .testTag("home_mix_${mix.id}")
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(14.dp),
                                        verticalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = mix.title,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = if (mix.isDailyRandom) MaterialTheme.colorScheme.onTertiaryContainer
                                                else MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = mix.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = (if (mix.isDailyRandom) MaterialTheme.colorScheme.onTertiaryContainer
                                                else MaterialTheme.colorScheme.onSecondaryContainer).copy(alpha = 0.8f),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "${mix.tracks.size} songs",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (personalMixCount < 3) {
                        item(key = "home_mixes_hint", contentType = "hint") {
                            Text(
                                text = "Keep listening — more mixes unlock as you play, favorite, and tag 8+ songs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Full-width Stats & Recap section directly under Made for you
                item(key = "home_stats_recap_section", contentType = "stats_recap") {
                    HomeStatsRecapCard(
                        statsReport = statsReport,
                        onClick = onOpenStats,
                        modifier = Modifier
                            .fillMaxWidth()
                            .sonoraTabEntranceItem(5)
                            .padding(top = 8.dp)
                            .testTag("home_stats_recap_card")
                    )
                }

                if (recentlyAdded.isNotEmpty()) {
                    item(key = "home_recent_header", contentType = "section_header") {
                        Text(
                            text = "Recently added",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp)
                        )
                    }

                    val shown = recentlyAdded.take(12)
                    itemsIndexed(
                        items = shown,
                        key = { idx, t -> "home_recent_${t.id}_$idx" },
                        contentType = { _, _ -> "track_row" }
                    ) { idx, track ->
                        val isSelected = track.id in selectedTrackIds
                        SonoraTrackRow(
                            track = track,
                            index = idx,
                            count = shown.size,
                            modifier = Modifier.sonoraTabEntranceItem(6 + idx),
                            isPlaying = track.id == currentTrackId,
                            isSelectionMode = isSelectionMode,
                            isSelected = isSelected,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedTrackIds = if (isSelected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                } else {
                                    onPlayFromList(shown, idx)
                                }
                            },
                            onLongClick = {
                                selectedTrackIds = if (isSelected) selectedTrackIds - track.id else selectedTrackIds + track.id
                            },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) }
                        )
                    }
                }
            }
        }

        val shownRecent = remember(recentlyAdded) { recentlyAdded.take(12) }
        val selectedTracks = remember(shownRecent, selectedTrackIds) {
            shownRecent.filter { it.id in selectedTrackIds }
        }
        SonoraSelectionActionBar(
            selectedCount = selectedTrackIds.size,
            totalCount = shownRecent.size,
            onClear = { selectedTrackIds = emptySet() },
            onSelectAll = { selectedTrackIds = shownRecent.mapTo(HashSet()) { it.id } },
            onPlayNow = {
                if (selectedTracks.isNotEmpty()) onPlayFromList(selectedTracks, 0)
                selectedTrackIds = emptySet()
            },
            onPlayNext = {
                selectedTracks.asReversed().forEach { onPlayNext(it) }
                selectedTrackIds = emptySet()
            },
            onAddToQueue = {
                selectedTracks.forEach { onAddToQueue(it) }
                selectedTrackIds = emptySet()
            },
            onAddToPlaylist = {
                if (selectedTracks.isNotEmpty()) pendingPlaylistTracks = selectedTracks
            },
            onShare = {
                shareTracks(context, selectedTracks)
                selectedTrackIds = emptySet()
            },
            onRemove = null,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    val plTracks = pendingPlaylistTracks
    if (plTracks != null) {
        AddToPlaylistSheet(
            playlists = playlists.filter { !it.isSmart },
            songCount = plTracks.size,
            onPickPlaylist = { plId ->
                onAddTracksToPlaylist(plId, plTracks)
                pendingPlaylistTracks = null
                selectedTrackIds = emptySet()
            },
            onCreateAndAdd = { name ->
                onCreatePlaylistAndAdd(name, plTracks)
                pendingPlaylistTracks = null
                selectedTrackIds = emptySet()
            },
            onDismiss = { pendingPlaylistTracks = null }
        )
    }

    if (showMoodMixSheet) {
        MoodMixSheet(
            moods = moods,
            onBuildMix = { selectedMoodIds, energy ->
                val mix = HomeDiscoveryHelpers.buildMoodMix(
                    tracks = allTracks,
                    moodIds = selectedMoodIds,
                    trackMoods = trackMoods,
                    personalStates = personalStates,
                    targetEnergy = energy
                )
                if (mix.isNotEmpty()) onPlayFromList(mix, 0)
                showMoodMixSheet = false
            },
            onDismiss = { showMoodMixSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MoodMixSheet(
    moods: List<MoodEntity>,
    onBuildMix: (Set<Long>, Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMoodIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var targetEnergy by remember { mutableStateOf(60f) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Mood mix", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Pick moods you assigned to your songs and tune the energy level.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                moods.forEach { mood ->
                    val selected = mood.id in selectedMoodIds
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedMoodIds = if (selected) selectedMoodIds - mood.id else selectedMoodIds + mood.id
                        },
                        label = { Text(mood.name) }
                    )
                }
            }
            Column {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Energy", style = MaterialTheme.typography.titleSmall)
                    Text("${targetEnergy.toInt()}%", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
                Slider(
                    value = targetEnergy,
                    onValueChange = { targetEnergy = it },
                    valueRange = 0f..100f
                )
            }
            Button(
                onClick = { onBuildMix(selectedMoodIds, targetEnergy.toInt()) },
                modifier = Modifier.fillMaxWidth().testTag("mood_mix_play_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.size(6.dp))
                Text("Start mood mix")
            }
        }
    }
}

@Composable
private fun HomeStatsRecapCard(
    statsReport: ListeningStatsReport,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val totalMinutes = statsReport.totalListeningMs / 60_000L
    val timeLabel = when {
        totalMinutes >= 60 -> {
            val h = totalMinutes / 60
            val m = totalMinutes % 60
            if (m > 0) "${h}h ${m}m" else "${h}h"
        }
        totalMinutes > 0 -> "${totalMinutes}m"
        statsReport.totalPlays > 0 -> "< 1m"
        else -> "0m"
    }
    val topSong = statsReport.topTracks.firstOrNull()
    val topArtist = statsReport.topArtists.firstOrNull()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = SonoraExpressiveShapes.Cookie7Shape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.BarChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Stats & Recap",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (statsReport.totalPlays == 0) "No plays recorded yet"
                            else "${statsReport.totalPlays} plays all time",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Open Stats & Recap",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (statsReport.totalPlays == 0) {
                Text(
                    text = "Play a few songs to see your listening time, top song, and top artist here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HomeStatMiniBlock(
                        label = "Listening time",
                        value = timeLabel,
                        modifier = Modifier.weight(1f)
                    )
                    HomeStatMiniBlock(
                        label = "Top song",
                        value = topSong?.label ?: "—",
                        modifier = Modifier.weight(1.3f)
                    )
                    HomeStatMiniBlock(
                        label = "Top artist",
                        value = topArtist?.label ?: "—",
                        modifier = Modifier.weight(1.2f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeStatMiniBlock(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

