package com.example.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.core.designsystem.SonoraColorEngine
import com.example.core.designsystem.SonoraListTopShadow
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.SonoraTheme
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.library.data.db.ListPlaybackMemoryEntity
import com.example.core.library.sorting.FabSide
import com.example.core.library.sorting.ListFabAction
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.LocalListFabConfig
import com.example.core.library.sorting.LocalPersonalStatesByFp
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import com.example.core.library.tags.ArtistIndex
import com.example.core.library.tags.MultiValueConfig
import com.example.core.library.tags.MultiValueSplitter
import com.example.core.ui.AddToPlaylistSheet
import com.example.core.ui.ArtworkDiskCache
import com.example.core.ui.InlineListSearchBar
import com.example.core.ui.ListResumeChip
import com.example.core.ui.LocalArtworkCacheMap
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.SonoraBatchRateDialog
import com.example.core.ui.SonoraListFab
import com.example.core.ui.SonoraSelectionActionBar
import com.example.core.ui.SonoraSelectionInfoDialog
import com.example.core.ui.SonoraSortPill
import com.example.core.ui.formatDuration
import com.example.core.ui.pickWeightedSurpriseIndex
import com.example.core.ui.rememberFabVisibleOnScroll
import com.example.core.ui.shareTracks
import kotlinx.coroutines.launch
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

enum class EntityKind(val label: String) {
    ARTIST("Artist"),
    ALBUM("Album"),
    GENRE("Genre"),
    YEAR("Year"),
    COMPOSER("Composer"),
    MOOD("Mood"),
    FOLDER("Folder")
}

data class EntityPageTarget(
    val kind: EntityKind,
    val name: String
)

private val HERO_HEIGHT = 380.dp
private val COLLAPSED_BAR_HEIGHT = 64.dp

/**
 * Shared edge-to-edge detail screen for Artist, Album, Genre (and secondary entity kinds):
 * - 380dp parallax hero (half-speed scroll) under status bar collapsing into a 64dp top bar
 * - Scrim from transparent at 40% height to the page background at the bottom
 * - 40sp weight-900 title at bottom left (24dp padding, max 2 lines) + "N songs · duration" (+ year for albums)
 * - Buttons row: 56dp Play pill, 56dp Shuffle tonal pill, 48dp favorite circle
 * - Album: numbered 64dp song rows with duration and overflow menu
 * - Artist: horizontal 160dp Album cards (24dp corners, 8dp elevation) then Songs
 * - Genre: horizontal 96dp Artist circles, 2-column Albums grid, then Songs
 * - Songs sit in surfaceContainerLow with 28dp top corners
 * - Cards scale to 0.97 when pressed; cached images only; lazy lists; light & dark themes
 */
@Composable
fun EntityDetailScreen(
    target: EntityPageTarget,
    allTracks: List<TrackEntity>,
    multiValueConfig: MultiValueConfig,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    artistIndex: ArtistIndex = ArtistIndex.Empty,
    playlists: List<PlaylistSummary> = emptyList(),
    favoriteFps: Set<String> = emptySet(),
    currentTrackId: Long? = null,
    bottomPadding: Dp = 180.dp,
    onOpenGenre: ((String) -> Unit)? = null,
    onPlayNext: ((TrackEntity) -> Unit)? = null,
    onAddToQueue: ((TrackEntity) -> Unit)? = null,
    onPlayNextBatch: ((List<TrackEntity>) -> Unit)? = null,
    onAddToQueueBatch: ((List<TrackEntity>) -> Unit)? = null,
    onToggleFavorite: ((TrackEntity) -> Unit)? = null,
    onToggleFavoriteBatch: ((List<TrackEntity>, Boolean) -> Unit)? = null,
    onAddTracksToPlaylist: ((Long, List<TrackEntity>) -> Unit)? = null,
    onCreatePlaylistAndAdd: ((String, List<TrackEntity>) -> Unit)? = null,
    onOpenTagEditor: ((List<TrackEntity>) -> Unit)? = null,
    sortOption: ListSortOption? = null,
    onSetSort: ((String, ListSortOption) -> Unit)? = null,
    listMemory: ListPlaybackMemoryEntity? = null,
    onPlayTracksWithContext: ((List<TrackEntity>, Int, String?, Long) -> Unit)? = null,
    onRateTracksBatch: ((List<TrackEntity>, Int) -> Unit)? = null,
    customOrderKeys: List<String> = emptyList(),
    onSaveCustomOrder: ((String, List<String>) -> Unit)? = null,
    isReorderUnlocked: Boolean = true,
    onToggleReorderLock: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val tokens = SonoraTheme.tokens
    val cs = MaterialTheme.colorScheme
    val cacheMap = LocalArtworkCacheMap.current
    val fabConfig = LocalListFabConfig.current
    val personalStatesByFp = LocalPersonalStatesByFp.current
    val pageBg = tokens.flatBackgroundColor

    val entityListKey = remember(target) {
        when (target.kind) {
            EntityKind.ALBUM -> SortListKeys.album(target.name)
            EntityKind.ARTIST -> SortListKeys.artist(target.name)
            EntityKind.GENRE -> SortListKeys.genre(target.name)
            EntityKind.FOLDER -> SortListKeys.folder(target.name)
            else -> "${target.kind.name.lowercase()}:${target.name.trim()}"
        }
    }
    var localSort by remember(entityListKey) {
        mutableStateOf(
            if (target.kind == EntityKind.ALBUM) ListSortOption(SortField.TRACK_NUMBER, true)
            else ListSortOption(SortField.DATE_ADDED, false)
        )
    }
    val effectiveSort = sortOption ?: localSort
    val applySort: (ListSortOption) -> Unit = { next ->
        localSort = next
        onSetSort?.invoke(entityListKey, next)
    }
    val playWithCtx: (List<TrackEntity>, Int, Long) -> Unit = { list, idx, startMs ->
        if (onPlayTracksWithContext != null) onPlayTracksWithContext(list, idx, entityListKey, startMs)
        else onPlayTracks(list, idx)
    }

    var selectedIds by remember(target) { mutableStateOf<Set<Long>>(emptySet()) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var inlineSearchOpen by remember(target) { mutableStateOf(false) }
    var inlineSearchQuery by remember(target) { mutableStateOf("") }
    var showBatchRateDialog by remember { mutableStateOf(false) }
    var showSelectionInfoDialog by remember { mutableStateOf(false) }

    val playerCovering = com.example.core.designsystem.LocalSonoraPlayerCovering.current
    BackHandler(enabled = !playerCovering) {
        when {
            selectedIds.isNotEmpty() -> selectedIds = emptySet()
            inlineSearchOpen -> {
                inlineSearchOpen = false
                inlineSearchQuery = ""
            }
            else -> onBack()
        }
    }

    val listState = rememberLazyListState()
    val heroHeightPx = with(density) { HERO_HEIGHT.toPx() }
    val collapseThresholdPx = with(density) { (HERO_HEIGHT - COLLAPSED_BAR_HEIGHT).toPx() }.coerceAtLeast(1f)

    // Scroll offset read inside derivedStateOf / graphicsLayer for smooth half-speed parallax.
    val scrollOffsetPxProvider: () -> Float = remember(listState, heroHeightPx) {
        {
            if (listState.firstVisibleItemIndex == 0) {
                listState.firstVisibleItemScrollOffset.toFloat()
            } else {
                heroHeightPx + 1f
            }
        }
    }
    val collapseProgress by remember(collapseThresholdPx) {
        derivedStateOf { (scrollOffsetPxProvider() / collapseThresholdPx).coerceIn(0f, 1f) }
    }

    val artistEntry = remember(target, artistIndex, multiValueConfig) {
        if (target.kind == EntityKind.ARTIST) artistIndex.lookup(target.name, multiValueConfig) else null
    }

    val matchedTracks = remember(target, artistEntry, artistIndex, allTracks, multiValueConfig) {
        (if (target.kind == EntityKind.ARTIST && artistEntry != null) {
            artistEntry.tracks
        } else {
            when (target.kind) {
                EntityKind.GENRE -> artistIndex.lookupGenre(target.name, multiValueConfig)
                EntityKind.COMPOSER -> artistIndex.lookupComposer(target.name, multiValueConfig)
                EntityKind.YEAR -> artistIndex.lookupYear(target.name)
                EntityKind.ALBUM -> artistIndex.lookupAlbum(target.name)
                else -> null
            }
        }) ?: run {
            val rawName = target.name.trim()
            val needle = rawName.lowercase()
            val isUnknown = rawName.isEmpty() ||
                rawName.equals("Unknown", ignoreCase = true) ||
                rawName.equals("Unknown artist", ignoreCase = true) ||
                rawName.equals("Unknown album", ignoreCase = true)
            allTracks.filter { track ->
                when (target.kind) {
                    EntityKind.ARTIST -> if (isUnknown) {
                        track.artist.isBlank() && track.albumArtist.isBlank()
                    } else {
                        MultiValueSplitter.split(track.artist, multiValueConfig)
                            .any { it.equals(rawName, ignoreCase = true) } ||
                            MultiValueSplitter.split(track.albumArtist, multiValueConfig)
                                .any { it.equals(rawName, ignoreCase = true) } ||
                            track.artist.trim().lowercase() == needle
                    }
                    EntityKind.ALBUM -> if (isUnknown) {
                        track.album.isBlank()
                    } else {
                        track.album.trim().equals(rawName, ignoreCase = true)
                    }
                    EntityKind.GENRE -> if (isUnknown) {
                        track.genre.isBlank()
                    } else {
                        MultiValueSplitter.split(track.genre, multiValueConfig)
                            .any { it.equals(rawName, ignoreCase = true) } ||
                            track.genre.trim().lowercase() == needle
                    }
                    EntityKind.YEAR -> if (isUnknown) {
                        track.year == null || track.year <= 0
                    } else {
                        track.year?.toString() == rawName
                    }
                    EntityKind.COMPOSER -> if (isUnknown) {
                        track.composer.isBlank()
                    } else {
                        MultiValueSplitter.split(track.composer, multiValueConfig)
                            .any { it.equals(rawName, ignoreCase = true) } ||
                            track.composer.trim().lowercase() == needle
                    }
                    EntityKind.MOOD -> true
                    EntityKind.FOLDER -> {
                        val normTarget = rawName.trimEnd('/').lowercase()
                        val trackDir = track.filePath.substringBeforeLast('/', missingDelimiterValue = "").trimEnd('/').lowercase()
                        val relDir = track.folderPath.trimEnd('/').lowercase()
                        normTarget.isNotEmpty() && (trackDir == normTarget || relDir == normTarget || trackDir.endsWith("/$normTarget"))
                    }
                }
            }
        }
    }

    val sortedTracks = remember(matchedTracks, effectiveSort, inlineSearchQuery, personalStatesByFp, customOrderKeys) {
        val sorted = SonoraSorter.sortTracks(matchedTracks, effectiveSort, personalStatesByFp, customOrderKeys)
        val q = inlineSearchQuery.trim().lowercase()
        if (q.isEmpty()) sorted
        else sorted.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }
    val haptic = LocalHapticFeedback.current
    val isCustomOrder = effectiveSort.field == SortField.CUSTOM && onSaveCustomOrder != null
    val canReorder = isCustomOrder && isReorderUnlocked && inlineSearchQuery.isBlank() && selectedIds.isEmpty() && sortedTracks.size > 1
    var localReorderTracks by remember(entityListKey) { mutableStateOf(sortedTracks) }
    var isDraggingTrack by remember(entityListKey) { mutableStateOf(false) }
    LaunchedEffect(sortedTracks, isDraggingTrack) {
        if (!isDraggingTrack) {
            localReorderTracks = sortedTracks
        }
    }
    val displayedTracks = if (canReorder) localReorderTracks else sortedTracks
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        if (canReorder) {
            val fromIdx = localReorderTracks.indexOfFirst { "ent_tr_${it.id}" == from.key }
            val toIdx = localReorderTracks.indexOfFirst { "ent_tr_${it.id}" == to.key }
            if (fromIdx in localReorderTracks.indices && toIdx in localReorderTracks.indices && fromIdx != toIdx) {
                localReorderTracks = localReorderTracks.toMutableList().apply {
                    add(toIdx, removeAt(fromIdx))
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    val albums = remember(artistEntry, matchedTracks) {
        if (artistEntry != null) {
            artistEntry.albums.map { it.albumName to it.tracks }
                .sortedByDescending { (_, list) ->
                    list.maxOfOrNull { it.year ?: 0 } ?: 0
                }
        } else {
            matchedTracks
                .filter { it.album.isNotBlank() }
                .groupBy { ArtistIndex.normalizeKey(it.album) }
                .values
                .map { list ->
                    val sorted = list.sortedWith(
                        compareBy<TrackEntity> { it.discNumber ?: 1 }
                            .thenBy { it.trackNumber ?: 9999 }
                            .thenBy { it.title.lowercase() }
                    )
                    sorted.first().album.trim() to sorted
                }
                .sortedByDescending { (_, list) -> list.maxOfOrNull { it.year ?: 0 } ?: 0 }
        }
    }

    // Artists belonging to this Genre (for Genre 96dp horizontal circle strip)
    val genreArtists = remember(target.kind, matchedTracks, multiValueConfig) {
        if (target.kind != EntityKind.GENRE) emptyList()
        else {
            val map = LinkedHashMap<String, Pair<String, MutableList<TrackEntity>>>()
            for (t in matchedTracks) {
                val names = MultiValueSplitter.split(t.artist, multiValueConfig)
                    .ifEmpty { listOf(t.artist.ifBlank { "Unknown artist" }) }
                for (name in names) {
                    val key = ArtistIndex.normalizeKey(name)
                    map.getOrPut(key) { name to mutableListOf() }.second.add(t)
                }
            }
            map.values
                .sortedByDescending { it.second.size }
                .map { (name, list) ->
                    val newest = list.maxByOrNull { it.year ?: 0 } ?: list.first()
                    Triple(name, list.size, newest)
                }
        }
    }

    // Pick cached hero track(s) strictly according to entity kind:
    // Album -> its cover; Artist -> newest album cover; Genre -> up to 4 distinct album covers for 2x2 collage.
    fun hasCachedArt(t: TrackEntity): Boolean = ArtistIndex.hasCachedTrackArt(t, cacheMap)

    val singleHeroTrack: TrackEntity? = remember(target.kind, albums, artistEntry, matchedTracks, cacheMap) {
        when (target.kind) {
            EntityKind.ALBUM -> matchedTracks.firstOrNull(::hasCachedArt)
            EntityKind.ARTIST -> ArtistIndex.resolveArtistArtTrack(
                artistEntry = artistEntry,
                fallbackTracks = matchedTracks,
                cacheMap = cacheMap
            )
            EntityKind.GENRE -> null
            else -> matchedTracks.sortedByDescending { it.dateAddedEpochSec }.firstOrNull(::hasCachedArt)
        }
    }

    val collageHeroTracks: List<TrackEntity> = remember(target.kind, albums, matchedTracks, cacheMap) {
        if (target.kind == EntityKind.GENRE) {
            val fromAlbums = albums.mapNotNull { (_, list) -> list.firstOrNull(::hasCachedArt) }
            val distinct = fromAlbums.distinctBy { it.albumId ?: it.album.lowercase() }
            distinct.take(4).ifEmpty {
                matchedTracks.filter(::hasCachedArt).distinctBy { it.albumId ?: it.id }.take(4)
            }
        } else {
            emptyList()
        }
    }

    val albumYear = remember(target.kind, matchedTracks) {
        if (target.kind == EntityKind.ALBUM) {
            matchedTracks.mapNotNull { it.year?.takeIf { y -> y in 1901..2099 } }.maxOrNull()
        } else null
    }

    val totalDurationMs = remember(artistEntry, matchedTracks) {
        artistEntry?.totalDurationMs ?: matchedTracks.sumOf { it.durationMs }
    }
    val subtitleText = remember(matchedTracks.size, totalDurationMs, albumYear) {
        buildString {
            append("${matchedTracks.size} ${if (matchedTracks.size == 1) "song" else "songs"}")
            append(" · ")
            append(formatDuration(totalDurationMs))
            if (albumYear != null) {
                append(" · ")
                append(albumYear)
            }
        }
    }

    val displayTitle = (artistEntry?.displayName ?: target.name.trim())
        .ifBlank { "Unknown ${target.kind.label.lowercase()}" }

    val fallbackIcon: ImageVector = when (target.kind) {
        EntityKind.ALBUM -> Icons.Rounded.Album
        EntityKind.ARTIST -> Icons.Rounded.Person
        EntityKind.GENRE -> Icons.Rounded.Category
        EntityKind.YEAR -> Icons.Rounded.CalendarToday
        EntityKind.COMPOSER -> Icons.Rounded.MusicNote
        EntityKind.MOOD -> Icons.Rounded.Mood
        EntityKind.FOLDER -> Icons.Rounded.Folder
    }

    val tonalHeroBg = remember(tokens.accentSeedColor, tokens.isDark) {
        SonoraColorEngine.toneColor(
            accent = tokens.accentSeedColor,
            tone = if (tokens.isDark) 26f else 82f,
            chromaScale = 0.72f
        )
    }

    val isEntityFavorited = remember(matchedTracks, favoriteFps) {
        matchedTracks.isNotEmpty() && matchedTracks.all { it.fingerprint in favoriteFps }
    }

    val selectedTracks = remember(selectedIds, sortedTracks) {
        sortedTracks.filter { it.id in selectedIds }
    }
    val isSelectionMode = selectedIds.isNotEmpty()
    val allSelectedFav = selectedTracks.isNotEmpty() && selectedTracks.all { it.fingerprint in favoriteFps }

    val albumGridRows = remember(target.kind, albums) {
        if (target.kind == EntityKind.GENRE) albums.chunked(2) else emptyList()
    }

    com.example.core.ui.SonoraPullToRefreshBox(
        enabled = !isDraggingTrack,
        indicatorTopPadding = COLLAPSED_BAR_HEIGHT,
        modifier = modifier
            .fillMaxSize()
            .background(pageBg)
    ) {
        // 1. Half-speed parallax hero layer — edge to edge under the status bar.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(HERO_HEIGHT)
                .graphicsLayer {
                    val scrollPx = scrollOffsetPxProvider()
                    translationY = -scrollPx * 0.5f
                }
                .background(tonalHeroBg)
                .testTag("entity_hero_container")
        ) {
            when {
                target.kind == EntityKind.GENRE && collageHeroTracks.isNotEmpty() -> {
                    GenreHeroCollage(
                        tracks = collageHeroTracks,
                        contentDescription = displayTitle,
                        tonalFallback = tonalHeroBg,
                        icon = fallbackIcon
                    )
                }
                singleHeroTrack != null -> {
                    SonoraArtwork(
                        contentUri = singleHeroTrack.contentUri,
                        filePath = singleHeroTrack.filePath,
                        albumId = singleHeroTrack.albumId,
                        contentDescription = displayTitle,
                        shape = RectangleShape,
                        songId = singleHeroTrack.id,
                        lastModifiedMs = singleHeroTrack.lastModifiedMs,
                        sizeBytes = singleHeroTrack.sizeBytes,
                        maxDecodePx = ArtworkDiskCache.COVER_MAX_PX,
                        skipThumbnailCache = true,
                        cacheOnly = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = fallbackIcon,
                            contentDescription = displayTitle,
                            tint = tokens.headerTitleColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(96.dp)
                        )
                    }
                }
            }

            // Scrim from transparent at 40% height to the page background at the bottom.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.40f to Color.Transparent,
                            1.0f to pageBg
                        )
                    )
            )

            // Bottom-left hero title (40sp weight 900, 24dp padding, max 2 lines) & subtitle.
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.8).sp
                    ),
                    color = cs.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("entity_hero_title")
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = SonoraMonoFont,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("entity_hero_subtitle")
                )
            }
        }

        // 2. Main scrollable lazy content flowing over the half-speed parallax hero.
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("entity_detail_list"),
            contentPadding = PaddingValues(bottom = bottomPadding)
        ) {
            // Transparent window revealing the 380dp edge-to-edge hero behind.
            item(key = "entity_hero_spacer") {
                Spacer(modifier = Modifier.fillMaxWidth().height(HERO_HEIGHT))
            }

            // Action buttons row: large Play pill 56dp, Shuffle tonal pill, 48dp favorite circle.
            item(key = "entity_actions_row") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pageBg)
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        enabled = sortedTracks.isNotEmpty(),
                        onClick = { playWithCtx(sortedTracks, 0, 0L) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("entity_play_btn")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Play",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                    FilledTonalButton(
                        enabled = sortedTracks.isNotEmpty(),
                        onClick = { playWithCtx(sortedTracks.shuffled(), 0, 0L) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 18.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(56.dp)
                            .testTag("entity_shuffle_btn")
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Shuffle",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1
                        )
                    }
                    val favBg by animateColorAsState(
                        targetValue = if (isEntityFavorited) cs.primaryContainer else cs.surfaceContainerHigh,
                        label = "entity_fav_bg"
                    )
                    val favFg by animateColorAsState(
                        targetValue = if (isEntityFavorited) cs.primary else cs.onSurfaceVariant,
                        label = "entity_fav_fg"
                    )
                    Surface(
                        shape = CircleShape,
                        color = favBg,
                        onClick = {
                            if (matchedTracks.isNotEmpty()) {
                                if (onToggleFavoriteBatch != null) {
                                    onToggleFavoriteBatch(matchedTracks, !isEntityFavorited)
                                } else {
                                    matchedTracks.forEach { onToggleFavorite?.invoke(it) }
                                }
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("entity_favorite_btn")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isEntityFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = if (isEntityFavorited) "Remove from favorites" else "Add to favorites",
                                tint = favFg,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                }
            }

            // ARTIST: "Albums" horizontal cards 160dp, 24dp corners, 8dp elevation.
            if (target.kind == EntityKind.ARTIST && albums.isNotEmpty()) {
                item(key = "artist_albums_header") {
                    Text(
                        text = "Albums",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                        color = cs.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pageBg)
                            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 10.dp)
                    )
                }
                item(key = "artist_albums_carousel") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pageBg),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = albums,
                            key = { idx, pair -> "artist_alb_${idx}_${pair.first.lowercase()}" }
                        ) { _, (albumName, tracks) ->
                            val artTrack = tracks.firstOrNull(::hasCachedArt) ?: tracks.first()
                            val year = tracks.mapNotNull { it.year?.takeIf { y -> y in 1901..2099 } }.maxOrNull()
                            PressScaleAlbumCard(
                                title = albumName,
                                subtitle = year?.toString() ?: "${tracks.size} songs",
                                artTrack = artTrack,
                                width = 160.dp,
                                onClick = { onOpenAlbum(albumName) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.fillMaxWidth().height(16.dp).background(pageBg))
                }
            }

            // GENRE: "Artists" 96dp circles, then "Albums" 2-column grid.
            if (target.kind == EntityKind.GENRE && genreArtists.isNotEmpty()) {
                item(key = "genre_artists_header") {
                    Text(
                        text = "Artists",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                        color = cs.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pageBg)
                            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 10.dp)
                    )
                }
                item(key = "genre_artists_carousel") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pageBg),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = genreArtists,
                            key = { idx, entry -> "genre_art_${idx}_${entry.first.lowercase()}" }
                        ) { _, (artistName, _, artTrack) ->
                            PressScaleArtistCircle(
                                name = artistName,
                                artTrack = artTrack.takeIf(::hasCachedArt),
                                onClick = { onOpenArtist(artistName) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.fillMaxWidth().height(12.dp).background(pageBg))
                }
            }

            if (target.kind == EntityKind.GENRE && albumGridRows.isNotEmpty()) {
                item(key = "genre_albums_header") {
                    Text(
                        text = "Albums",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                        color = cs.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pageBg)
                            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 10.dp)
                    )
                }
                itemsIndexed(
                    items = albumGridRows,
                    key = { idx, row -> "genre_alb_row_${idx}_${row.first().first.lowercase()}" }
                ) { _, pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pageBg)
                            .padding(horizontal = 24.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { (albumName, tracks) ->
                            val artTrack = tracks.firstOrNull(::hasCachedArt) ?: tracks.first()
                            val year = tracks.mapNotNull { it.year?.takeIf { y -> y in 1901..2099 } }.maxOrNull()
                            PressScaleAlbumCard(
                                title = albumName,
                                subtitle = year?.toString() ?: "${tracks.size} songs",
                                artTrack = artTrack,
                                width = null,
                                onClick = { onOpenAlbum(albumName) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
                item(key = "genre_albums_spacer") {
                    Spacer(modifier = Modifier.fillMaxWidth().height(14.dp).background(pageBg))
                }
            }

            // Secondary kinds (Year, Composer, Mood, Folder) also reuse the horizontal albums row.
            if (target.kind !in setOf(EntityKind.ALBUM, EntityKind.ARTIST, EntityKind.GENRE) && albums.isNotEmpty()) {
                item(key = "other_albums_header") {
                    Text(
                        text = "Albums",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                        color = cs.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pageBg)
                            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 10.dp)
                    )
                }
                item(key = "other_albums_carousel") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(pageBg),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(
                            items = albums,
                            key = { idx, pair -> "other_alb_${idx}_${pair.first.lowercase()}" }
                        ) { _, (albumName, tracks) ->
                            val artTrack = tracks.firstOrNull(::hasCachedArt) ?: tracks.first()
                            PressScaleAlbumCard(
                                title = albumName,
                                subtitle = "${tracks.size} songs",
                                artTrack = artTrack,
                                width = 160.dp,
                                onClick = { onOpenAlbum(albumName) }
                            )
                        }
                    }
                    Spacer(modifier = Modifier.fillMaxWidth().height(16.dp).background(pageBg))
                }
            }

            // SONGS SHEET: sits in surfaceContainerLow with 28dp top corners.
            item(key = "entity_songs_sheet_top") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(pageBg)
                        .padding(top = 6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                        color = cs.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("entity_songs_container")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 24.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Songs",
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                                        color = cs.onSurface
                                    )
                                    Text(
                                        text = if (isSelectionMode) "${selectedTracks.size} selected" else "${sortedTracks.size} songs",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont),
                                        color = cs.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (isCustomOrder && onToggleReorderLock != null) {
                                        IconButton(
                                            onClick = onToggleReorderLock,
                                            modifier = Modifier.testTag("entity_reorder_lock")
                                        ) {
                                            Icon(
                                                imageVector = if (isReorderUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                                contentDescription = if (isReorderUnlocked) "Lock custom order" else "Unlock to drag reorder",
                                                tint = if (isReorderUnlocked) cs.primary else cs.onSurfaceVariant
                                            )
                                        }
                                    }
                                    SonoraSortPill(
                                        listKey = entityListKey,
                                        currentOption = effectiveSort,
                                        onSelectOption = applySort
                                    )
                                }
                            }
                            listMemory?.let { mem ->
                                val memTrack = matchedTracks.firstOrNull { it.fingerprint == mem.songFingerprint }
                                if (memTrack != null) {
                                    ListResumeChip(
                                        memory = mem,
                                        trackTitle = memTrack.title,
                                        onResume = {
                                            val idx = sortedTracks.indexOfFirst { it.fingerprint == mem.songFingerprint }
                                            if (idx >= 0) playWithCtx(sortedTracks, idx, mem.positionMs)
                                        },
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (inlineSearchOpen) {
                                InlineListSearchBar(
                                    query = inlineSearchQuery,
                                    onQueryChange = { inlineSearchQuery = it },
                                    onClose = {
                                        inlineSearchOpen = false
                                        inlineSearchQuery = ""
                                    },
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (sortedTracks.isEmpty()) {
                item(key = "entity_empty_songs") {
                    Surface(
                        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
                        color = cs.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No matching songs found in your library.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 24.dp)
                        )
                    }
                }
            } else {
                val isAlbumView = target.kind == EntityKind.ALBUM
                val distinctDiscs = if (!isAlbumView) emptySet()
                    else displayedTracks.mapNotNull { it.discNumber?.takeIf { d -> d > 0 } }.toSet()
                val showDiscHeaders = isAlbumView && distinctDiscs.size >= 2

                itemsIndexed(
                    items = displayedTracks,
                    key = { _, t -> "ent_tr_${t.id}" },
                    contentType = { _, _ -> "entity_track_row" }
                ) { idx, track ->
                    val isSelected = track.id in selectedIds
                    val isFav = track.fingerprint in favoriteFps
                    val isLast = idx == displayedTracks.lastIndex
                    val isAlbumRow = isAlbumView
                    val discNumber = track.discNumber?.takeIf { it > 0 } ?: 1
                    val prevDiscNumber = if (idx > 0) (displayedTracks[idx - 1].discNumber?.takeIf { it > 0 } ?: 1) else -1
                    val showThisDiscHeader = showDiscHeaders && discNumber != prevDiscNumber
                    val metaTrackNumber = if (isAlbumRow) track.trackNumber?.takeIf { it > 0 } else null

                    if (showThisDiscHeader) {
                        Surface(
                            color = cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Disc $discNumber",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                                    color = cs.primary
                                )
                                HorizontalDivider(
                                    color = cs.outlineVariant.copy(alpha = 0.35f),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    if (canReorder) {
                        ReorderableItem(reorderState, key = "ent_tr_${track.id}") { isDragging ->
                            Surface(
                                shape = if (isLast) RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp) else RectangleShape,
                                color = if (isDragging) cs.primaryContainer else cs.surfaceContainerLow,
                                onClick = { playWithCtx(displayedTracks, idx, 0L) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(64.dp)
                                            .padding(start = 6.dp, end = 20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        IconButton(
                                            onClick = {},
                                            modifier = Modifier.draggableHandle(
                                                onDragStarted = {
                                                    isDraggingTrack = true
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                },
                                                onDragStopped = {
                                                    isDraggingTrack = false
                                                    onSaveCustomOrder?.invoke(
                                                        entityListKey,
                                                        localReorderTracks.map { it.fingerprint }
                                                    )
                                                }
                                            )
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DragHandle,
                                                contentDescription = "Reorder ${track.title}",
                                                tint = if (isDragging) cs.onPrimaryContainer else cs.onSurfaceVariant
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = track.title.ifBlank { track.displayName },
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (isDragging) cs.onPrimaryContainer else cs.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = track.artist.ifBlank { "Unknown artist" },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isDragging) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = formatDuration(track.durationMs),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = SonoraMonoFont),
                                            color = if (isDragging) cs.onPrimaryContainer.copy(alpha = 0.8f) else cs.onSurfaceVariant
                                        )
                                    }
                                    if (!isLast) {
                                        HorizontalDivider(
                                            color = cs.outlineVariant.copy(alpha = 0.25f),
                                            modifier = Modifier.padding(start = 60.dp, end = 24.dp)
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.height(10.dp))
                                    }
                                }
                            }
                        }
                    } else {
                        Surface(
                            shape = if (isLast) RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp) else RectangleShape,
                            color = if (isSelected) cs.secondaryContainer else cs.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                EntitySongRow(
                                    track = track,
                                    trackNumber = metaTrackNumber,
                                    contextList = displayedTracks,
                                    indexInContext = idx,
                                    isPlaying = track.id == currentTrackId,
                                    isSelected = isSelected,
                                    isFavorite = isFav,
                                    isSelectionMode = isSelectionMode,
                                    onClick = {
                                        if (isSelectionMode) {
                                            selectedIds = if (isSelected) selectedIds - track.id else selectedIds + track.id
                                        } else {
                                            playWithCtx(displayedTracks, idx, 0L)
                                        }
                                    },
                                    onLongClick = {
                                        selectedIds = if (isSelected) selectedIds - track.id else selectedIds + track.id
                                    },
                                    onPlayNext = onPlayNext?.let { fn -> { fn(track) } },
                                    onAddToQueue = onAddToQueue?.let { fn -> { fn(track) } },
                                    onToggleFavorite = onToggleFavorite?.let { fn -> { fn(track) } },
                                    onEditTags = onOpenTagEditor?.let { fn -> { fn(listOf(track)) } }
                                )
                                if (!isLast) {
                                    HorizontalDivider(
                                        color = cs.outlineVariant.copy(alpha = 0.25f),
                                        modifier = Modifier.padding(start = 76.dp, end = 24.dp)
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(10.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Collapsing 64dp top bar (plus status bar inset) with back and name.
        val barBgAlpha = collapseProgress
        Surface(
            color = pageBg.copy(alpha = barBgAlpha),
            shadowElevation = if (collapseProgress > 0.92f) 2.dp else 0.dp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(20f)
                .testTag("entity_collapsing_top_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(COLLAPSED_BAR_HEIGHT)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = pageBg.copy(alpha = (1f - collapseProgress) * 0.55f),
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = { if (isSelectionMode) selectedIds = emptySet() else onBack() },
                        modifier = Modifier.testTag("entity_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = cs.onBackground
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = displayTitle,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
                    color = cs.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = ((collapseProgress - 0.5f) / 0.5f).coerceIn(0f, 1f) }
                        .then(
                            if (!SonoraTheme.tokens.motion.reduceMotion) Modifier.basicMarquee(iterations = Int.MAX_VALUE)
                            else Modifier
                        )
                        .testTag("entity_collapsed_title")
                )
            }
        }

        val fabVisibleByScroll = rememberFabVisibleOnScroll(listState, fabConfig)
        if (!isSelectionMode && sortedTracks.isNotEmpty()) {
            SonoraListFab(
                visibleByScroll = fabVisibleByScroll,
                config = fabConfig,
                availableActions = buildSet {
                    add(ListFabAction.PLAY_ALL)
                    add(ListFabAction.SHUFFLE_ALL)
                    add(ListFabAction.SURPRISE_ME)
                    add(ListFabAction.GO_TO_CURRENT)
                    if (listMemory != null) add(ListFabAction.RESUME_LIST)
                    add(ListFabAction.PLAY_FAVORITES)
                    add(ListFabAction.SEARCH_IN_LIST)
                    add(ListFabAction.SCROLL_TOP)
                    add(ListFabAction.SCROLL_BOTTOM)
                },
                onAction = { action ->
                    when (action) {
                        ListFabAction.PLAY_ALL -> playWithCtx(sortedTracks, 0, 0L)
                        ListFabAction.SHUFFLE_ALL -> playWithCtx(sortedTracks.shuffled(), 0, 0L)
                        ListFabAction.SURPRISE_ME -> {
                            val idx = pickWeightedSurpriseIndex(sortedTracks, personalStatesByFp)
                            if (idx >= 0) playWithCtx(sortedTracks, idx, 0L)
                        }
                        ListFabAction.GO_TO_CURRENT -> {
                            val idx = sortedTracks.indexOfFirst { it.id == currentTrackId }
                            if (idx >= 0) scope.launch { listState.animateScrollToItem(idx + 3) }
                        }
                        ListFabAction.RESUME_LIST -> {
                            val mem = listMemory
                            if (mem != null) {
                                val idx = sortedTracks.indexOfFirst { it.fingerprint == mem.songFingerprint }
                                if (idx >= 0) playWithCtx(sortedTracks, idx, mem.positionMs)
                            }
                        }
                        ListFabAction.PLAY_FAVORITES -> {
                            val favs = sortedTracks.filter { it.fingerprint in favoriteFps }
                            if (favs.isNotEmpty()) playWithCtx(favs, 0, 0L)
                        }
                        ListFabAction.SEARCH_IN_LIST -> inlineSearchOpen = !inlineSearchOpen
                        ListFabAction.SCROLL_TOP -> scope.launch { listState.animateScrollToItem(0) }
                        ListFabAction.SCROLL_BOTTOM -> scope.launch { listState.animateScrollToItem(sortedTracks.size + 3) }
                        else -> Unit
                    }
                },
                modifier = Modifier
                    .align(if (fabConfig.side == FabSide.END) Alignment.BottomEnd else Alignment.BottomStart)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = bottomPadding + 8.dp)
                    .zIndex(30f)
            )
        }

        // Multi-select pill (hoisted to root overlay replacing bottom bar with spring enter / 200ms exit).
        SonoraSelectionActionBar(
            selectedCount = selectedTracks.size,
            totalCount = sortedTracks.size,
            onClear = { selectedIds = emptySet() },
            onSelectAll = { selectedIds = sortedTracks.mapTo(HashSet()) { it.id } },
            onPlayNow = {
                if (selectedTracks.isNotEmpty()) playWithCtx(selectedTracks, 0, 0L)
                selectedIds = emptySet()
            },
            onPlayNext = onPlayNextBatch?.let { fn ->
                {
                    fn(selectedTracks)
                    selectedIds = emptySet()
                }
            },
            onAddToQueue = onAddToQueueBatch?.let { fn ->
                {
                    fn(selectedTracks)
                    selectedIds = emptySet()
                }
            },
            onAddToPlaylist = if (onAddTracksToPlaylist != null || onCreatePlaylistAndAdd != null) {
                { showAddToPlaylist = true }
            } else null,
            onToggleFavorite = onToggleFavoriteBatch?.let { fn ->
                {
                    fn(selectedTracks, !allSelectedFav)
                    selectedIds = emptySet()
                }
            },
            favoriteLabel = if (allSelectedFav) "Unlike" else "Like",
            isAllFavorited = allSelectedFav,
            onEditTags = onOpenTagEditor?.let { fn ->
                {
                    fn(selectedTracks)
                    selectedIds = emptySet()
                }
            },
            onShare = {
                shareTracks(context, selectedTracks)
                selectedIds = emptySet()
            },
            onInvertSelection = {
                val allIds = sortedTracks.mapTo(HashSet()) { it.id }
                selectedIds = allIds - selectedIds
            },
            onRateSelected = if (onRateTracksBatch != null && selectedTracks.isNotEmpty()) {
                { showBatchRateDialog = true }
            } else null,
            onShowInfo = if (selectedTracks.isNotEmpty()) {
                { showSelectionInfoDialog = true }
            } else null
        )
    }

    if (showBatchRateDialog && onRateTracksBatch != null) {
        SonoraBatchRateDialog(
            songCount = selectedTracks.size,
            onApplyHalfStars = { hs ->
                onRateTracksBatch(selectedTracks, hs)
                selectedIds = emptySet()
            },
            onDismiss = { showBatchRateDialog = false }
        )
    }

    if (showSelectionInfoDialog) {
        SonoraSelectionInfoDialog(
            tracks = selectedTracks,
            onDismiss = { showSelectionInfoDialog = false }
        )
    }

    if (showAddToPlaylist && selectedTracks.isNotEmpty()) {
        AddToPlaylistSheet(
            playlists = playlists,
            songCount = selectedTracks.size,
            onPickPlaylist = { pid ->
                onAddTracksToPlaylist?.invoke(pid, selectedTracks)
                selectedIds = emptySet()
            },
            onCreateAndAdd = { name ->
                onCreatePlaylistAndAdd?.invoke(name, selectedTracks)
                selectedIds = emptySet()
            },
            onDismiss = { showAddToPlaylist = false }
        )
    }
}

@Composable
private fun GenreHeroCollage(
    tracks: List<TrackEntity>,
    contentDescription: String,
    tonalFallback: Color,
    icon: ImageVector
) {
    Column(modifier = Modifier.fillMaxSize()) {
        val topLeft = tracks.getOrNull(0)
        val topRight = tracks.getOrNull(1)
        val bottomLeft = tracks.getOrNull(2)
        val bottomRight = tracks.getOrNull(3)

        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CollageCell(topLeft, contentDescription, tonalFallback, icon, Modifier.weight(1f).fillMaxHeight())
            CollageCell(topRight ?: topLeft, null, tonalFallback, icon, Modifier.weight(1f).fillMaxHeight())
        }
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            CollageCell(bottomLeft ?: topRight ?: topLeft, null, tonalFallback, icon, Modifier.weight(1f).fillMaxHeight())
            CollageCell(bottomRight ?: bottomLeft ?: topLeft, null, tonalFallback, icon, Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun CollageCell(
    track: TrackEntity?,
    contentDescription: String?,
    tonalFallback: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    if (track == null) {
        Box(
            modifier = modifier.background(tonalFallback),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = contentDescription, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(48.dp))
        }
    } else {
        SonoraArtwork(
            contentUri = track.contentUri,
            filePath = track.filePath,
            albumId = track.albumId,
            contentDescription = contentDescription,
            shape = RectangleShape,
            songId = track.id,
            lastModifiedMs = track.lastModifiedMs,
            sizeBytes = track.sizeBytes,
            maxDecodePx = ArtworkDiskCache.COVER_MAX_PX / 2,
            cacheOnly = true,
            modifier = modifier
        )
    }
}

@Composable
private fun PressScaleAlbumCard(
    title: String,
    subtitle: String,
    artTrack: TrackEntity,
    width: Dp?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "album_card_press_scale"
    )
    val cardShape = RoundedCornerShape(24.dp)

    Surface(
        shape = cardShape,
        color = cs.surfaceContainer,
        shadowElevation = 8.dp,
        interactionSource = interactionSource,
        onClick = onClick,
        modifier = modifier
            .then(if (width != null) Modifier.width(width) else Modifier.fillMaxWidth())
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .testTag("entity_album_card_${title.lowercase().replace(' ', '_')}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SonoraArtwork(
                contentUri = artTrack.contentUri,
                filePath = artTrack.filePath,
                albumId = artTrack.albumId,
                contentDescription = title,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                songId = artTrack.id,
                lastModifiedMs = artTrack.lastModifiedMs,
                sizeBytes = artTrack.sizeBytes,
                maxDecodePx = ArtworkDiskCache.THUMB_MAX_PX,
                cacheOnly = true,
                iconSize = 36.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            )
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = cs.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = SonoraMonoFont),
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PressScaleArtistCircle(
    name: String,
    artTrack: TrackEntity?,
    onClick: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "artist_circle_press_scale"
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(96.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .padding(vertical = 4.dp)
            .testTag("entity_artist_circle_${name.lowercase().replace(' ', '_')}")
    ) {
        if (artTrack != null) {
            SonoraArtwork(
                contentUri = artTrack.contentUri,
                filePath = artTrack.filePath,
                albumId = artTrack.albumId,
                contentDescription = name,
                shape = CircleShape,
                songId = artTrack.id,
                lastModifiedMs = artTrack.lastModifiedMs,
                sizeBytes = artTrack.sizeBytes,
                maxDecodePx = ArtworkDiskCache.THUMB_MAX_PX,
                cacheOnly = true,
                iconSize = 34.dp,
                modifier = Modifier.size(96.dp)
            )
        } else {
            Surface(
                shape = CircleShape,
                color = cs.secondaryContainer,
                modifier = Modifier.size(96.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = name,
                        tint = cs.onSecondaryContainer,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }
        Text(
            text = name,
            style = MaterialTheme.typography.labelLarge,
            color = cs.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EntitySongRow(
    track: TrackEntity,
    trackNumber: Int?,
    contextList: List<TrackEntity>,
    indexInContext: Int,
    isPlaying: Boolean,
    isSelected: Boolean,
    isFavorite: Boolean,
    isSelectionMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlayNext: (() -> Unit)?,
    onAddToQueue: (() -> Unit)?,
    onToggleFavorite: (() -> Unit)?,
    onEditTags: (() -> Unit)?
) {
    val cs = MaterialTheme.colorScheme
    val haptic = LocalHapticFeedback.current
    val artShapes = SonoraTheme.tokens.themeConfig.shapes
    val artChoice = remember(artShapes) { artShapes.resolved().listArt }
    val thumbShape = remember(artChoice) { com.example.core.designsystem.SonoraExpressiveShapes.shapeFor(artChoice) }
    val (safeX, safeY) = remember(artChoice) { com.example.core.designsystem.trackBadgeSafeInsetFraction(artChoice) }
    val badgeLabel = remember(trackNumber) { com.example.core.designsystem.formatTrackNumberBadge(trackNumber) }
    val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val thumbSize = (48f * fontScale.coerceIn(0.9f, 1.25f)).dp
    val songActions = com.example.core.ui.LocalSonoraSongActions.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .combinedClickable(
                onClick = onClick,
                onLongClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongClick()
                }
            )
            .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            .testTag("entity_track_row_${track.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cached song thumbnail clipped to the user's chosen art shape with optional shape-safe track bubble.
        Box(
            modifier = Modifier
                .size(thumbSize)
                .clip(thumbShape)
        ) {
            SonoraArtwork(
                contentUri = track.contentUri,
                filePath = track.filePath,
                albumId = track.albumId,
                contentDescription = track.title,
                shape = thumbShape,
                songId = track.id,
                lastModifiedMs = track.lastModifiedMs,
                sizeBytes = track.sizeBytes,
                maxDecodePx = ArtworkDiskCache.THUMB_MAX_PX,
                cacheOnly = true,
                iconSize = 20.dp,
                modifier = Modifier.fillMaxSize()
            )
            if (badgeLabel != null && !isSelected) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val padStart = maxWidth * safeX
                    val padTop = maxHeight * safeY
                    Surface(
                        shape = androidx.compose.foundation.shape.CircleShape,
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
                                fontWeight = FontWeight.ExtraBold,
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
                        .fillMaxSize()
                        .clip(thumbShape)
                        .background(cs.primary.copy(alpha = 0.78f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = cs.onPrimary, modifier = Modifier.size(22.dp))
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = track.title.ifBlank { track.displayName },
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.SemiBold
                ),
                color = if (isPlaying) cs.primary else cs.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = track.artist.ifBlank { "Unknown artist" },
                style = MaterialTheme.typography.bodySmall,
                color = cs.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = formatDuration(track.durationMs),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = SonoraMonoFont),
            color = cs.onSurfaceVariant,
            maxLines = 1
        )

        if (!isSelectionMode) {
            IconButton(
                onClick = {
                    songActions.open(
                        com.example.core.ui.SongActionRequest(
                            track = track,
                            contextList = contextList,
                            indexInContext = indexInContext
                        )
                    )
                },
                modifier = Modifier.testTag("entity_track_menu_${track.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.MoreVert,
                    contentDescription = "Track options",
                    tint = cs.onSurfaceVariant
                )
            }
        }
    }
}
