package com.example.feature.companion

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.companion.LoadedLyricsResult
import com.example.core.companion.LrcParser
import com.example.core.companion.LyricLine
import com.example.core.companion.LyricWord
import com.example.core.companion.LyricsBundle
import com.example.core.companion.LyricsLoader
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.sonoraAmbientBackground
import com.example.core.library.data.db.LyricsEntity
import com.example.core.ui.FormatUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LyricsScreen(
    title: String,
    artist: String,
    positionMs: Long,
    savedLyrics: LyricsEntity?,
    onSaveLyrics: (lrc: String, translation: String, transliteration: String, offsetMs: Long, isRtl: Boolean) -> Unit,
    onSeekTo: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentUri: String = "",
    filePath: String = "",
    preferLrcOverEmbedded: Boolean = true,
    preferSyncedLyrics: Boolean = true,
    positionMsProvider: (() -> Long)? = null,
    enableBackHandler: Boolean = true,
    onModeChanged: (Int) -> Unit = {}
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Read, 1 = Edit, 2 = Sync Tapper
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    LaunchedEffect(mode) { onModeChanged(mode) }

    BackHandler(enabled = enableBackHandler || mode != 0 || searchOpen) {
        when {
            searchOpen -> {
                searchOpen = false
                searchQuery = ""
            }
            mode != 0 -> mode = 0
            else -> onBack()
        }
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    val reduceMotion = SonoraTheme.tokens.motion.reduceMotion
    val cs = MaterialTheme.colorScheme

    var showOverflowMenu by remember { mutableStateOf(false) }
    var preferSyncedView by remember(preferSyncedLyrics, contentUri, filePath) {
        mutableStateOf(preferSyncedLyrics)
    }
    var loadedBundle by remember { mutableStateOf<LyricsBundle?>(null) }
    var lrcDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.lrcContent.orEmpty()) }
    var transDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.translationContent.orEmpty()) }
    var trlitDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.transliterationContent.orEmpty()) }
    var offsetMs by remember(savedLyrics) { mutableLongStateOf(savedLyrics?.offsetMs ?: 0L) }
    var isRtl by remember(savedLyrics) { mutableStateOf(savedLyrics?.isRtl ?: false) }

    // Manual scroll pause state (4 s timeout before autoscroll resumes).
    var autoScrollPaused by remember { mutableStateOf(false) }
    var manualScrollTicket by remember { mutableIntStateOf(0) }

    LaunchedEffect(manualScrollTicket) {
        if (manualScrollTicket > 0) {
            autoScrollPaused = true
            delay(4000L)
            autoScrollPaused = false
        }
    }

    val manualScrollDetector = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && abs(available.y) > 0.5f) {
                    manualScrollTicket++
                }
                return Offset.Zero
            }
        }
    }

    LaunchedEffect(
        contentUri,
        filePath,
        title,
        savedLyrics?.fingerprint,
        preferLrcOverEmbedded,
        preferSyncedLyrics
    ) {
        val bundle = LyricsLoader.loadBundleForTrack(
            context = context,
            contentUriString = contentUri,
            filePath = filePath,
            title = title,
            preferLrcOverEmbedded = preferLrcOverEmbedded
        )
        loadedBundle = bundle

        val savedText = savedLyrics?.lrcContent.orEmpty()
        val savedIsSynced = LyricsLoader.hasSyncedTimestamps(savedText)
        val effectiveSyncedResult = when {
            savedIsSynced -> LoadedLyricsResult(savedText, "Saved")
            else -> bundle.synced
        }
        val effectivePlainResult = when {
            savedText.isNotBlank() && !savedIsSynced -> LoadedLyricsResult(savedText, "Saved")
            bundle.plain != null -> bundle.plain
            savedText.isNotBlank() -> {
                val stripped = savedText.lineSequence()
                    .map { it.replace(Regex("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?]"), "").trim() }
                    .filter { it.isNotEmpty() && !it.matches(Regex("^\\[[a-zA-Z]+:.*]$")) }
                    .joinToString("\n")
                if (stripped.isNotBlank()) LoadedLyricsResult(stripped, "Saved") else null
            }
            else -> null
        }

        val chosen = if (preferSyncedLyrics) {
            effectiveSyncedResult ?: effectivePlainResult
        } else {
            effectivePlainResult ?: effectiveSyncedResult
        }

        if (chosen != null && chosen.content.isNotBlank()) {
            lrcDraft = chosen.content
            isRtl = savedLyrics?.isRtl ?: LrcParser.isMostlyRtl(chosen.content)
            preferSyncedView = if (preferSyncedLyrics) {
                effectiveSyncedResult != null
            } else {
                effectivePlainResult == null && effectiveSyncedResult != null
            }
        }
    }

    val effectiveSynced = remember(savedLyrics, loadedBundle) {
        val savedSynced = savedLyrics?.lrcContent?.takeIf { LyricsLoader.hasSyncedTimestamps(it) }
        savedSynced?.let { LoadedLyricsResult(it, "Saved") } ?: loadedBundle?.synced
    }
    val effectivePlain = remember(savedLyrics, loadedBundle) {
        val savedPlain = savedLyrics?.lrcContent?.takeIf { it.isNotBlank() && !LyricsLoader.hasSyncedTimestamps(it) }
        when {
            savedPlain != null -> LoadedLyricsResult(savedPlain, "Saved")
            loadedBundle?.plain != null -> loadedBundle?.plain
            savedLyrics?.lrcContent?.isNotBlank() == true -> {
                val stripped = savedLyrics.lrcContent.lineSequence()
                    .map { it.replace(Regex("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?]"), "").trim() }
                    .filter { it.isNotEmpty() && !it.matches(Regex("^\\[[a-zA-Z]+:.*]$")) }
                    .joinToString("\n")
                if (stripped.isNotBlank()) LoadedLyricsResult(stripped, "Saved") else null
            }
            else -> null
        }
    }

    val parsed = remember(lrcDraft, transDraft, trlitDraft, offsetMs) {
        LrcParser.parseDetailed(lrcDraft, transDraft, trlitDraft, offsetMs)
    }
    val parsedLines = parsed.lines
    val autoRtl = remember(parsed.isRtl, isRtl) { isRtl || parsed.isRtl }
    val activeIdx = remember(parsedLines, positionMs) {
        LrcParser.activeLineIndex(parsedLines, positionMs)
    }
    val isSyncedMode = preferSyncedView && parsed.isSynced

    val visibleEntries by remember(parsedLines, searchQuery) {
        derivedStateOf {
            val q = searchQuery.trim()
            if (q.isEmpty()) parsedLines.mapIndexed { idx, line -> idx to line }
            else parsedLines.mapIndexed { idx, line -> idx to line }
                .filter { (_, line) ->
                    line.text.contains(q, ignoreCase = true) ||
                        line.translation.contains(q, ignoreCase = true) ||
                        line.transliteration.contains(q, ignoreCase = true)
                }
        }
    }

    var syncLines by remember(lrcDraft) {
        mutableStateOf(
            parsedLines.ifEmpty {
                lrcDraft.lines().filter { it.isNotBlank() }.map { LyricLine(0L, it.trim(), isSynced = false) }
            }
        )
    }
    var syncCursor by remember { mutableIntStateOf(0) }

    val importLrc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = LyricsLoader.readUriWithCharsetDetection(context, uri)
                if (loaded != null) {
                    lrcDraft = loaded.content
                    isRtl = LrcParser.isMostlyRtl(loaded.content)
                    preferSyncedView = LyricsLoader.hasSyncedTimestamps(loaded.content)
                    mode = 0
                }
            }
        }
    }

    val scrollToActiveLine: suspend (Int) -> Unit = { viewportPx ->
        if (activeIdx in parsedLines.indices && searchQuery.isBlank()) {
            val targetOffsetPx = (viewportPx * 0.35f).toInt()
            val visibleInfo = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == activeIdx }
            if (visibleInfo != null) {
                val delta = (visibleInfo.offset - targetOffsetPx).toFloat()
                if (abs(delta) > 4f) {
                    if (reduceMotion) {
                        listState.scrollToItem(activeIdx, -targetOffsetPx)
                    } else {
                        listState.animateScrollBy(
                            value = delta,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 260f)
                        )
                    }
                }
            } else {
                if (reduceMotion) {
                    listState.scrollToItem(activeIdx, -targetOffsetPx)
                } else {
                    listState.animateScrollToItem(activeIdx, -targetOffsetPx)
                }
            }
        }
    }

    val effectivePosProvider: () -> Long = remember(positionMsProvider, positionMs) {
        positionMsProvider ?: { positionMs }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .sonoraAmbientBackground(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            when {
                                searchOpen -> {
                                    searchOpen = false
                                    searchQuery = ""
                                }
                                mode != 0 -> mode = 0
                                else -> onBack()
                            }
                        },
                        modifier = Modifier.testTag("lyrics_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = title.ifBlank { stringResource(R.string.lyrics_title) },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (artist.isNotBlank()) {
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    if (mode == 0 && parsedLines.isNotEmpty()) {
                        IconButton(
                            onClick = {
                                if (searchOpen) {
                                    searchOpen = false
                                    searchQuery = ""
                                } else {
                                    searchOpen = true
                                }
                            },
                            modifier = Modifier.testTag("lyrics_search_button")
                        ) {
                            Icon(
                                imageVector = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                                contentDescription = stringResource(
                                    if (searchOpen) R.string.lyrics_close_search else R.string.lyrics_search_cd
                                )
                            )
                        }
                    }
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("lyrics_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.lyrics_more_options)
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            shape = RoundedCornerShape(20.dp),
                            containerColor = cs.surfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.lyrics_edit)) },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    mode = 1
                                },
                                modifier = Modifier.testTag("lyrics_menu_edit")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.lyrics_sync)) },
                                leadingIcon = { Icon(Icons.Rounded.TouchApp, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    mode = 2
                                    syncCursor = 0
                                    syncLines = parsedLines.ifEmpty {
                                        lrcDraft.lines().filter { it.isNotBlank() }
                                            .map { LyricLine(0L, it.trim(), isSynced = false) }
                                    }
                                },
                                modifier = Modifier.testTag("lyrics_menu_sync")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.lyrics_rtl)) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.FormatAlignRight, contentDescription = null)
                                },
                                trailingIcon = {
                                    Switch(
                                        checked = autoRtl,
                                        onCheckedChange = { isRtl = it }
                                    )
                                },
                                onClick = { isRtl = !isRtl },
                                modifier = Modifier.testTag("lyrics_menu_rtl")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.lyrics_load_file)) },
                                leadingIcon = { Icon(Icons.Rounded.FileOpen, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    importLrc.launch(arrayOf("text/*", "*/*"))
                                },
                                modifier = Modifier.testTag("lyrics_menu_load")
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.lyrics_share)) },
                                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    val excerpt = parsedLines.getOrNull(activeIdx)?.text
                                        ?: parsedLines.take(3).joinToString("\n") { it.text }
                                    val shareText = "$excerpt\n\n— $title · $artist"
                                    context.startActivity(
                                        Intent.createChooser(
                                            Intent(Intent.ACTION_SEND)
                                                .setType("text/plain")
                                                .putExtra(Intent.EXTRA_TEXT, shareText),
                                            context.getString(R.string.lyrics_share)
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("lyrics_menu_share")
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedVisibility(visible = searchOpen && mode == 0) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.lyrics_search_hint)) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.search_clear))
                            }
                        }
                    } else null,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 6.dp)
                        .testTag("lyrics_search_input")
                )
            }

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
            ) {
                val viewportHeightPx = with(density) { maxHeight.roundToPx() }.coerceAtLeast(1)

                LaunchedEffect(activeIdx, mode, isSyncedMode, autoScrollPaused, viewportHeightPx, searchQuery) {
                    if (mode == 0 && isSyncedMode && !autoScrollPaused && activeIdx >= 0 && searchQuery.isBlank()) {
                        scrollToActiveLine(viewportHeightPx)
                    }
                }

                when (mode) {
                    0 -> {
                        val dir = if (autoRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                        CompositionLocalProvider(LocalLayoutDirection provides dir) {
                            if (parsedLines.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 24.dp, vertical = 32.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lyrics,
                                            contentDescription = null,
                                            tint = cs.onSurfaceVariant.copy(alpha = 0.7f),
                                            modifier = Modifier.size(64.dp)
                                        )
                                        Text(
                                            text = stringResource(R.string.lyrics_empty),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = cs.onSurface,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = { importLrc.launch(arrayOf("text/*", "*/*")) },
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("lyrics_empty_load_file")
                                        ) {
                                            Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(stringResource(R.string.lyrics_load_file))
                                        }
                                    }
                                }
                            } else if (visibleEntries.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.lyrics_no_matches),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = cs.onSurfaceVariant
                                    )
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .nestedScroll(manualScrollDetector),
                                    contentPadding = PaddingValues(
                                        start = 24.dp,
                                        end = 24.dp,
                                        top = (maxHeight * 0.14f).coerceAtLeast(24.dp),
                                        bottom = 160.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(if (isSyncedMode) 22.dp else 12.dp)
                                ) {
                                    itemsIndexed(
                                        items = visibleEntries,
                                        key = { _, (origIdx, line) -> "${origIdx}_${line.timeMs}" }
                                    ) { _, (origIdx, line) ->
                                        val active = isSyncedMode && origIdx == activeIdx
                                        val distance = if (activeIdx >= 0) abs(origIdx - activeIdx) else 1
                                        val targetAlpha = when {
                                            !isSyncedMode -> 0.94f
                                            active -> 1f
                                            distance == 1 -> 0.56f
                                            distance == 2 -> 0.36f
                                            else -> 0.22f
                                        }
                                        val scaleTarget = if (active && !reduceMotion) 1.08f else 1f
                                        val scale by animateFloatAsState(
                                            targetValue = scaleTarget,
                                            animationSpec = if (reduceMotion) tween(0) else spring(
                                                dampingRatio = 0.72f,
                                                stiffness = 300f
                                            ),
                                            label = "lyric_line_scale"
                                        )
                                        val lineAlpha by animateFloatAsState(
                                            targetValue = targetAlpha,
                                            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 220),
                                            label = "lyric_line_alpha"
                                        )
                                        val glowAlpha by animateFloatAsState(
                                            targetValue = if (active) 1f else 0f,
                                            animationSpec = tween(durationMillis = if (reduceMotion) 0 else 260),
                                            label = "lyric_line_glow"
                                        )
                                        val accentColor = cs.primary
                                        val origin = remember(autoRtl) {
                                            TransformOrigin(if (autoRtl) 1f else 0f, 0.5f)
                                        }

                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .graphicsLayer {
                                                    scaleX = scale
                                                    scaleY = scale
                                                    transformOrigin = origin
                                                    alpha = lineAlpha
                                                }
                                                .then(
                                                    if (isSyncedMode) {
                                                        Modifier.drawBehind {
                                                            if (glowAlpha > 0.01f) {
                                                                val padX = 12.dp.toPx()
                                                                val padY = 6.dp.toPx()
                                                                drawRoundRect(
                                                                    brush = Brush.horizontalGradient(
                                                                        colors = listOf(
                                                                            accentColor.copy(alpha = 0.18f * glowAlpha),
                                                                            accentColor.copy(alpha = 0.05f * glowAlpha),
                                                                            Color.Transparent
                                                                        )
                                                                    ),
                                                                    topLeft = Offset(-padX, -padY),
                                                                    size = size.copy(
                                                                        width = size.width + padX * 2f,
                                                                        height = size.height + padY * 2f
                                                                    ),
                                                                    cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                                                                )
                                                            }
                                                        }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .then(
                                                    if (line.isSynced && isSyncedMode) {
                                                        Modifier
                                                            .semantics { role = Role.Button }
                                                            .clickable {
                                                                onSeekTo(line.timeMs)
                                                                autoScrollPaused = false
                                                                if (searchOpen) {
                                                                    searchOpen = false
                                                                    searchQuery = ""
                                                                }
                                                            }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .padding(vertical = 4.dp),
                                            horizontalAlignment = Alignment.Start
                                        ) {
                                            if (isSyncedMode && active && line.words.isNotEmpty()) {
                                                // Word-by-word animation; strictly split by words so Arabic shaping stays intact.
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    line.words.forEach { word ->
                                                        AnimatedLyricWord(
                                                            word = word,
                                                            positionMsProvider = effectivePosProvider,
                                                            accentColor = accentColor,
                                                            reduceMotion = reduceMotion
                                                        )
                                                    }
                                                }
                                            } else {
                                                Text(
                                                    text = line.text,
                                                    style = if (isSyncedMode) {
                                                        MaterialTheme.typography.headlineSmall.copy(
                                                            fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold
                                                        )
                                                    } else {
                                                        MaterialTheme.typography.bodyLarge
                                                    },
                                                    color = if (active) cs.onSurface else cs.onSurface,
                                                    textAlign = TextAlign.Start
                                                )
                                            }
                                            if (line.transliteration.isNotBlank()) {
                                                Text(
                                                    text = line.transliteration,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.tertiary,
                                                    textAlign = TextAlign.Start,
                                                    modifier = Modifier.padding(top = 4.dp)
                                                )
                                            }
                                            if (line.translation.isNotBlank()) {
                                                Text(
                                                    text = line.translation,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = cs.onSurfaceVariant,
                                                    textAlign = TextAlign.Start,
                                                    modifier = Modifier.padding(top = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Floating "Resume" chip when user manually scrolled during synced playback.
                        androidx.compose.animation.AnimatedVisibility(
                            visible = autoScrollPaused && isSyncedMode && activeIdx >= 0 && searchQuery.isBlank(),
                            enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.88f),
                            exit = fadeOut(tween(180)) + scaleOut(targetScale = 0.88f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 102.dp)
                        ) {
                            Surface(
                                onClick = {
                                    autoScrollPaused = false
                                    scope.launch { scrollToActiveLine(viewportHeightPx) }
                                },
                                shape = CircleShape,
                                color = cs.primaryContainer,
                                contentColor = cs.onPrimaryContainer,
                                shadowElevation = 6.dp,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("lyrics_resume_scroll_chip")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = stringResource(R.string.lyrics_resume_scroll),
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                            }
                        }

                        // Floating bottom switcher pill: centered, 24dp above nav bar
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 24.dp)
                        ) {
                            FloatingLyricsModeBar(
                                isSyncedSelected = preferSyncedView,
                                onSelectSynced = {
                                    preferSyncedView = true
                                    effectiveSynced?.let {
                                        lrcDraft = it.content
                                        isRtl = LrcParser.isMostlyRtl(it.content)
                                    }
                                },
                                onSelectNormal = {
                                    preferSyncedView = false
                                    effectivePlain?.let {
                                        lrcDraft = it.content
                                        isRtl = LrcParser.isMostlyRtl(it.content)
                                    }
                                }
                            )
                        }
                    }

                    1 -> LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            OutlinedTextField(
                                value = lrcDraft,
                                onValueChange = { lrcDraft = it },
                                label = { Text("Lyrics / LRC timestamps") },
                                minLines = 7,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = transDraft,
                                onValueChange = { transDraft = it },
                                label = { Text("Translation LRC (optional)") },
                                minLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = trlitDraft,
                                onValueChange = { trlitDraft = it },
                                label = { Text("Transliteration LRC (optional)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            Button(
                                onClick = {
                                    onSaveLyrics(lrcDraft, transDraft, trlitDraft, offsetMs, isRtl)
                                    preferSyncedView = LyricsLoader.hasSyncedTimestamps(lrcDraft)
                                    mode = 0
                                },
                                shape = CircleShape,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag("lyrics_save_button")
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.lyrics_save))
                            }
                        }
                    }

                    2 -> Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Playing @ ${FormatUtils.formatDuration(positionMs)} · Tap Stamp as each line starts",
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary
                        )
                        val curLine = syncLines.getOrNull(syncCursor)
                        Surface(
                            color = cs.surfaceContainerHigh,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = curLine?.text ?: "All lines stamped. Save below.",
                                style = MaterialTheme.typography.headlineSmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(24.dp)
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    if (curLine != null) {
                                        val m = syncLines.toMutableList()
                                        m[syncCursor] = curLine.copy(timeMs = effectivePosProvider(), isSynced = true)
                                        syncLines = m
                                        syncCursor++
                                    }
                                },
                                enabled = curLine != null,
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 52.dp)
                            ) { Text("Stamp line") }
                            OutlinedButton(
                                onClick = { if (syncCursor > 0) syncCursor-- },
                                shape = CircleShape,
                                modifier = Modifier.heightIn(min = 52.dp)
                            ) { Text("Prev") }
                        }
                        Button(
                            onClick = {
                                val formatted = LrcParser.formatLrc(syncLines)
                                lrcDraft = formatted
                                onSaveLyrics(formatted, transDraft, trlitDraft, 0L, isRtl)
                                offsetMs = 0L
                                preferSyncedView = true
                                mode = 0
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                        ) { Text(stringResource(R.string.lyrics_save_synced)) }
                    }
                }
            }
        }
    }
}

/**
 * Renders a single whole word (preserving Arabic shaping/ligatures) with per-word opacity,
 * subtle scale, and accent glow driven strictly in graphicsLayer / drawBehind phase.
 */
@Composable
private fun AnimatedLyricWord(
    word: LyricWord,
    positionMsProvider: () -> Long,
    accentColor: Color,
    reduceMotion: Boolean
) {
    val cs = MaterialTheme.colorScheme
    Text(
        text = word.text,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
        color = cs.onSurface,
        modifier = Modifier
            .graphicsLayer {
                if (reduceMotion) {
                    alpha = 1f
                    scaleX = 1f
                    scaleY = 1f
                } else {
                    val pos = positionMsProvider()
                    val dur = (word.endMs - word.startMs).coerceAtLeast(1L)
                    val progress = ((pos - word.startMs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    val isActive = pos in word.startMs..word.endMs
                    alpha = when {
                        pos < word.startMs -> 0.42f
                        pos > word.endMs -> 1f
                        else -> 0.42f + 0.58f * progress
                    }
                    val wordScale = if (isActive) {
                        val pulse = kotlin.math.sin(progress * Math.PI).toFloat().coerceIn(0f, 1f)
                        1f + 0.06f * pulse
                    } else 1f
                    scaleX = wordScale
                    scaleY = wordScale
                }
            }
            .drawBehind {
                if (!reduceMotion) {
                    val pos = positionMsProvider()
                    if (pos in word.startMs..word.endMs) {
                        val dur = (word.endMs - word.startMs).coerceAtLeast(1L)
                        val progress = ((pos - word.startMs).toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                        val glowStrength = kotlin.math.sin(progress * Math.PI).toFloat().coerceIn(0f, 1f)
                        val padX = 5.dp.toPx()
                        val padY = 2.dp.toPx()
                        drawRoundRect(
                            color = accentColor.copy(alpha = 0.28f * glowStrength),
                            topLeft = Offset(-padX, -padY),
                            size = size.copy(width = size.width + padX * 2f, height = size.height + padY * 2f),
                            cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                        )
                    }
                }
            }
    )
}

@Composable
private fun FloatingLyricsModeBar(
    isSyncedSelected: Boolean,
    onSelectSynced: () -> Unit,
    onSelectNormal: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        shape = CircleShape,
        color = cs.surfaceContainerHigh,
        shadowElevation = 6.dp,
        tonalElevation = 6.dp,
        modifier = Modifier
            .width(280.dp)
            .height(64.dp)
            .testTag("lyrics_floating_mode_bar")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp)
        ) {
            val pillWidth = maxWidth / 2
            val indicatorOffset by animateDpAsState(
                targetValue = if (isSyncedSelected) 0.dp else pillWidth,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "lyrics_mode_indicator"
            )

            Surface(
                shape = CircleShape,
                color = cs.primary,
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(pillWidth)
                    .fillMaxHeight()
            ) {}

            Row(modifier = Modifier.fillMaxSize()) {
                val syncedTextColor by animateColorAsState(
                    targetValue = if (isSyncedSelected) cs.onPrimary else cs.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "synced_label_color"
                )
                val normalTextColor by animateColorAsState(
                    targetValue = if (!isSyncedSelected) cs.onPrimary else cs.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "normal_label_color"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelectSynced() }
                        .testTag("lyrics_tab_synced"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_synced),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = syncedTextColor
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelectNormal() }
                        .testTag("lyrics_tab_normal"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.lyrics_normal),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = normalTextColor
                    )
                }
            }
        }
    }
}
