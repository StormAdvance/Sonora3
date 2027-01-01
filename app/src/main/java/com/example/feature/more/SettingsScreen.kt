package com.example.feature.more

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.core.companion.SonoraWidgetProvider
import com.example.core.crash.SonoraCrashHandler
import com.example.core.designsystem.FontPresetId
import com.example.core.designsystem.NowPlayingDesignId
import com.example.core.designsystem.ProgressBarStyleId
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.prefs.AudioPreferences
import com.example.core.library.data.prefs.HeadphoneBehavior
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.sorting.ListFabConfig
import com.example.core.library.sorting.NowPlayingInfoConfig
import com.example.core.library.sorting.SongMetadataDisplayConfig
import com.example.core.library.tags.MultiValueConfig
import com.example.core.ui.AudioPermissions
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * The 9 top-level Settings categories (Task 12).
 * Every option across Sonora lives inside exactly one of these pages.
 */
enum class SettingsCategory(
    val id: String,
    val title: String,
    val summary: String,
    val icon: ImageVector
) {
    APPEARANCE("appearance", "Appearance", "Theme, font size, corner glow, glass, colors & tabs", Icons.Rounded.Palette),
    NOW_PLAYING("now_playing", "Now Playing", "Designs, track info, progress bars & gestures", Icons.Rounded.PlayCircle),
    SOUND("sound", "Sound", "Equalizer, crossfade, ReplayGain & audio engine", Icons.Rounded.GraphicEq),
    LIBRARY("library", "Library", "Folders, refresh rules, cards, splitting & health", Icons.Rounded.LibraryMusic),
    PLAYBACK("playback", "Playback", "Gapless, resume, headphone unplug & play count", Icons.Rounded.Tune),
    LYRICS("lyrics", "Lyrics", "Preferred source and synced/normal style", Icons.Rounded.Lyrics),
    NOTIFICATIONS_WIDGETS("notifications_widgets", "Notifications and widgets", "Media controls notification & home widget", Icons.Rounded.Notifications),
    BACKUP_DATA("backup_data", "Backup and data", "Auto backup, export/restore & listening stats", Icons.Rounded.Backup),
    ABOUT("about", "About", "App tour, version & crash reports", Icons.Rounded.Info);

    companion object {
        fun fromId(id: String): SettingsCategory? = entries.firstOrNull { it.id == id }
    }
}

internal data class SettingsSearchEntry(
    val title: String,
    val keywords: String,
    val category: SettingsCategory,
    val itemKey: String
)

internal data class SettingsSearchTarget(
    val category: SettingsCategory,
    val sectionKey: String,
    val sectionIndex: Int
)

internal val SETTINGS_SEARCH_INDEX = listOf(
    SettingsSearchEntry("Theme", "light dark system mode appearance", SettingsCategory.APPEARANCE, "theme"),
    SettingsSearchEntry("Font size", "text size scale zoom 80 140 reset appearance", SettingsCategory.APPEARANCE, "font_size"),
    SettingsSearchEntry("Corner light glow", "bulb light glow intensity size breathing night appearance", SettingsCategory.APPEARANCE, "corner_glow"),
    SettingsSearchEntry("Glass & blur", "frosted liquid radius style appearance", SettingsCategory.APPEARANCE, "glass"),
    SettingsSearchEntry("Colors, backgrounds & transitions", "palette vibrant expressive motion appearance", SettingsCategory.APPEARANCE, "colors"),
    SettingsSearchEntry("Fonts", "typeface collection typography appearance", SettingsCategory.APPEARANCE, "fonts"),
    SettingsSearchEntry("Element shapes", "cookie circle squircle preset appearance", SettingsCategory.APPEARANCE, "shapes"),
    SettingsSearchEntry("Ambient effects", "particles density speed appearance", SettingsCategory.APPEARANCE, "ambient"),
    SettingsSearchEntry("List action button (FAB)", "floating button shuffle play all side", SettingsCategory.APPEARANCE, "fab"),
    SettingsSearchEntry("Edit tabs", "navigation bottom bar reorder hide show", SettingsCategory.APPEARANCE, "tabs"),
    SettingsSearchEntry("Now Playing designs", "vinyl cassette typography expressive layout", SettingsCategory.NOW_PLAYING, "np_designs"),
    SettingsSearchEntry("Information on Now Playing", "rows metadata alignment rating style", SettingsCategory.NOW_PLAYING, "np_info"),
    SettingsSearchEntry("Now Playing buttons", "customize bar reorder actions icons", SettingsCategory.NOW_PLAYING, "np_buttons"),
    SettingsSearchEntry("Progress bar styles", "seekbar waveform scrubber", SettingsCategory.NOW_PLAYING, "np_progress"),
    SettingsSearchEntry("Gestures", "tap double tap swipe cover", SettingsCategory.NOW_PLAYING, "np_gestures"),
    SettingsSearchEntry("Equalizer & audio engine", "eq presets smart preset preamp spatial reverb compressor usb bit-perfect replaygain speed pitch", SettingsCategory.SOUND, "audio_engine"),
    SettingsSearchEntry("Transitions & crossfade", "gapless crossfade dj filter fade only curve sleep fade", SettingsCategory.PLAYBACK, "transitions"),
    SettingsSearchEntry("Folders & filters", "music source include exclude scanner", SettingsCategory.LIBRARY, "folders"),
    SettingsSearchEntry("Refresh on startup", "incremental scan launch library", SettingsCategory.LIBRARY, "refresh_rules"),
    SettingsSearchEntry("Refresh when files change", "content observer auto watch library", SettingsCategory.LIBRARY, "refresh_rules"),
    SettingsSearchEntry("Song card info & tags", "badges beside under title metadata", SettingsCategory.LIBRARY, "card_info"),
    SettingsSearchEntry("Multi-value splitting", "separators exceptions artists genres", SettingsCategory.LIBRARY, "multi_value"),
    SettingsSearchEntry("Hide recordings & voice notes", "call logs recorder filter", SettingsCategory.LIBRARY, "filters"),
    SettingsSearchEntry("Hide short clips", "minimum duration seconds filter", SettingsCategory.LIBRARY, "filters"),
    SettingsSearchEntry("Hidden songs", "restore unhide library", SettingsCategory.LIBRARY, "hidden_songs"),
    SettingsSearchEntry("Rescan library", "refresh check storage added removed", SettingsCategory.LIBRARY, "rescan"),
    SettingsSearchEntry("Reindex library", "full rebuild metadata tags cache", SettingsCategory.LIBRARY, "reindex"),
    SettingsSearchEntry("Ignore shorter longer smaller larger", "scan filter duration size kb mb", SettingsCategory.LIBRARY, "scan_filters"),
    SettingsSearchEntry("Swipe actions", "swipe left right song card queue favorite", SettingsCategory.LIBRARY, "swipe_actions"),
    SettingsSearchEntry("Library health & duplicates", "compare duplicate copies tags", SettingsCategory.LIBRARY, "duplicates"),
    SettingsSearchEntry("Gapless playback", "seamless transition album tracks", SettingsCategory.PLAYBACK, "playback_toggles"),
    SettingsSearchEntry("Resume queue on restart", "restore last track position", SettingsCategory.PLAYBACK, "playback_toggles"),
    SettingsSearchEntry("Headphone unplug", "pause keep playing bluetooth", SettingsCategory.PLAYBACK, "headphone"),
    SettingsSearchEntry("Listen threshold", "count play seconds percent", SettingsCategory.PLAYBACK, "listen_threshold"),
    SettingsSearchEntry("Preferred lyrics source", "lrc embedded tags", SettingsCategory.LYRICS, "lyrics_source"),
    SettingsSearchEntry("Preferred lyrics style", "synced normal plain", SettingsCategory.LYRICS, "lyrics_style"),
    SettingsSearchEntry("Playback notifications", "system notification permission controls", SettingsCategory.NOTIFICATIONS_WIDGETS, "notifications"),
    SettingsSearchEntry("Home screen widget", "pin widget launcher controls", SettingsCategory.NOTIFICATIONS_WIDGETS, "widget"),
    SettingsSearchEntry("Backup folder", "saf automatic daily", SettingsCategory.BACKUP_DATA, "backup_folder"),
    SettingsSearchEntry("Automatic daily backup", "schedule newest 5", SettingsCategory.BACKUP_DATA, "auto_backup"),
    SettingsSearchEntry("Back up now", "export json manual", SettingsCategory.BACKUP_DATA, "backup_now"),
    SettingsSearchEntry("Restore from backup", "import json tags moods ratings", SettingsCategory.BACKUP_DATA, "restore_backup"),
    SettingsSearchEntry("Listening stats & backup", "recap cards heatmaps export", SettingsCategory.BACKUP_DATA, "stats_backup"),
    SettingsSearchEntry("Replay app tour", "onboarding walkthrough guide", SettingsCategory.ABOUT, "tour"),
    SettingsSearchEntry("About Sonata", "version crash report creator updates github", SettingsCategory.ABOUT, "about")
)

/**
 * Exhaustive map from every [SettingsSearchEntry.itemKey] to a concrete category + LazyColumn section.
 * Verified by unit test to guarantee no search result is ever a dead link.
 */
internal val SETTINGS_SEARCH_TARGETS: Map<String, SettingsSearchTarget> = mapOf(
    "theme" to SettingsSearchTarget(SettingsCategory.APPEARANCE, "theme_font", 0),
    "font_size" to SettingsSearchTarget(SettingsCategory.APPEARANCE, "theme_font", 0),
    "corner_glow" to SettingsSearchTarget(SettingsCategory.APPEARANCE, "corner_glow", 1),
    "glass" to SettingsSearchTarget(SettingsCategory.APPEARANCE, "style_studio", 2),
    "colors" to SettingsSearchTarget(SettingsCategory.APPEARANCE, "style_studio", 2),
    "fonts" to SettingsSearchTarget(SettingsCategory.APPEARANCE, "style_studio", 2),
    "shapes" to SettingsSearchTarget(SettingsCategory.APPEARANCE, "style_studio", 2),
    "ambient" to SettingsSearchTarget(SettingsCategory.APPEARANCE, "style_studio", 2),
    "fab" to SettingsSearchTarget(SettingsCategory.APPEARANCE, "style_studio", 2),
    "tabs" to SettingsSearchTarget(SettingsCategory.APPEARANCE, "style_studio", 2),
    "np_designs" to SettingsSearchTarget(SettingsCategory.NOW_PLAYING, "np_group", 0),
    "np_info" to SettingsSearchTarget(SettingsCategory.NOW_PLAYING, "np_group", 0),
    "np_buttons" to SettingsSearchTarget(SettingsCategory.NOW_PLAYING, "np_group", 0),
    "np_progress" to SettingsSearchTarget(SettingsCategory.NOW_PLAYING, "np_group", 0),
    "np_gestures" to SettingsSearchTarget(SettingsCategory.NOW_PLAYING, "np_group", 0),
    "audio_engine" to SettingsSearchTarget(SettingsCategory.SOUND, "sound_group", 0),
    "refresh_rules" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_refresh", 0),
    "rescan" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_refresh", 0),
    "reindex" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_refresh", 0),
    "scan_filters" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_scan_filters", 1),
    "filters" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_scan_filters", 1),
    "swipe_actions" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_swipe_actions", 2),
    "folders" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_sources", 3),
    "card_info" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_sources", 3),
    "multi_value" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_sources", 3),
    "hidden_songs" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_sources", 3),
    "duplicates" to SettingsSearchTarget(SettingsCategory.LIBRARY, "lib_health", 4),
    "playback_toggles" to SettingsSearchTarget(SettingsCategory.PLAYBACK, "playback_group", 0),
    "headphone" to SettingsSearchTarget(SettingsCategory.PLAYBACK, "playback_group", 0),
    "listen_threshold" to SettingsSearchTarget(SettingsCategory.PLAYBACK, "playback_group", 0),
    "transitions" to SettingsSearchTarget(SettingsCategory.PLAYBACK, "playback_transitions", 1),
    "lyrics_source" to SettingsSearchTarget(SettingsCategory.LYRICS, "lyrics_group", 0),
    "lyrics_style" to SettingsSearchTarget(SettingsCategory.LYRICS, "lyrics_group", 0),
    "notifications" to SettingsSearchTarget(SettingsCategory.NOTIFICATIONS_WIDGETS, "notif_widget_group", 0),
    "widget" to SettingsSearchTarget(SettingsCategory.NOTIFICATIONS_WIDGETS, "notif_widget_group", 0),
    "backup_folder" to SettingsSearchTarget(SettingsCategory.BACKUP_DATA, "backup_group", 0),
    "auto_backup" to SettingsSearchTarget(SettingsCategory.BACKUP_DATA, "backup_group", 0),
    "backup_now" to SettingsSearchTarget(SettingsCategory.BACKUP_DATA, "backup_group", 0),
    "restore_backup" to SettingsSearchTarget(SettingsCategory.BACKUP_DATA, "backup_group", 0),
    "stats_backup" to SettingsSearchTarget(SettingsCategory.BACKUP_DATA, "stats_group", 1),
    "tour" to SettingsSearchTarget(SettingsCategory.ABOUT, "about_group", 0),
    "about" to SettingsSearchTarget(SettingsCategory.ABOUT, "about_group", 0)
)

/**
 * Task 12 redesigned Settings screen:
 * - Main page shows ONLY the 9 large category buttons (+ search box).
 * - Rotation-safe back stack preserves exact previous page & scroll position.
 * - Every existing and newly added option appears exactly once.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: SonoraSettings,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetParticlesEnabled: (Boolean) -> Unit,
    onSetHideRecordings: (Boolean) -> Unit,
    onSetHideShortClips: (Boolean) -> Unit,
    onSetGaplessEnabled: (Boolean) -> Unit,
    onSetResumeOnRestart: (Boolean) -> Unit,
    onSetHeadphoneBehavior: (HeadphoneBehavior) -> Unit,
    onRescanLibrary: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    onOpenEditTabs: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
    onUpdateThemeConfig: ((ThemeConfig) -> ThemeConfig) -> Unit = {},
    onUpdateMultiValueConfig: (MultiValueConfig) -> Unit = {},
    onUpdateSongMetadataDisplay: (SongMetadataDisplayConfig) -> Unit = {},
    backupStatusMessage: String? = null,
    onSelectBackupFolder: (String) -> Unit = {},
    onSetAutoBackupEnabled: (Boolean) -> Unit = {},
    onRunBackupNow: () -> Unit = {},
    onRestoreBackupUri: (Uri) -> Unit = {},
    onUpdateAudioPreferences: ((AudioPreferences) -> AudioPreferences) -> Unit = {},
    onSetPreferLrcOverEmbedded: (Boolean) -> Unit = {},
    onSetPreferSyncedLyrics: (Boolean) -> Unit = {},
    onReplayTour: () -> Unit = {},
    onUpdateNowPlayingInfoConfig: (NowPlayingInfoConfig) -> Unit = {},
    onUpdateListFabConfig: (ListFabConfig) -> Unit = {},
    onOpenStatsBackup: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {},
    onSetRefreshOnStartup: (Boolean) -> Unit = {},
    onSetRefreshOnFileChange: (Boolean) -> Unit = {},
    onSetFontScalePercent: (Int) -> Unit = {},
    onSetGlowEnabled: (Boolean) -> Unit = {},
    onSetGlowIntensity: (Float) -> Unit = {},
    onSetGlowSize: (Float) -> Unit = {},
    onSetGlowBreathing: (Boolean) -> Unit = {},
    onSetGlowWarmNightLight: (Boolean) -> Unit = {},
    onUnhideAllTracks: () -> Unit = {},
    onReindexLibrary: () -> Unit = {},
    onSetScanFilterConfig: (com.example.core.library.data.prefs.ScanFilterConfig) -> Unit = {},
    onUpdateSwipeActions: ((com.example.core.library.data.prefs.SwipeActionsConfig) -> com.example.core.library.data.prefs.SwipeActionsConfig) -> Unit = {},
    initialCategoryId: String? = null,
    onConsumeInitialCategory: () -> Unit = {},
    onOpenNowPlayingButtons: () -> Unit = {},
    onSelectBackupFolderPath: (String) -> Unit = {},
    onSetAutoBackupSchedule: (Int, com.example.core.companion.BackupScheduleUnit) -> Unit = { _, _ -> },
    onSetAutoBackupKeepCount: (Int) -> Unit = {},
    onSetAutoBackupCategories: (Set<com.example.core.companion.BackupCategory>) -> Unit = {},
    onCreateZipBackupNow: (Set<com.example.core.companion.BackupCategory>) -> Unit = {},
    onPreviewBackupUri: (Uri, (com.example.core.companion.BackupZipPreview?, java.io.File?) -> Unit) -> Unit = { _, cb -> cb(null, null) },
    onPreviewLatestBackup: ((com.example.core.companion.BackupZipPreview?, java.io.File?) -> Unit) -> Unit = { cb -> cb(null, null) },
    onConfirmRestoreBackupFile: (java.io.File, Set<com.example.core.companion.BackupCategory>, com.example.core.companion.BackupRestoreMode, () -> Unit) -> Unit = { _, _, _, done -> done() }
) {
    // Rotation-safe back stack: ["root"] or ["root", "appearance"], etc.
    var pageStack by rememberSaveable(
        stateSaver = listSaver<List<String>, String>(
            save = { it },
            restore = { saved -> if (saved.isEmpty()) listOf("root") else saved }
        )
    ) {
        mutableStateOf(
            if (initialCategoryId != null) listOf("root", initialCategoryId) else listOf("root")
        )
    }

    val currentPageId = pageStack.lastOrNull() ?: "root"
    val currentCategory = SettingsCategory.fromId(currentPageId)
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var highlightKey by rememberSaveable { mutableStateOf<String?>(null) }

    // Remember scroll index & offset per page across navigation and rotation.
    val scrollPositions = rememberSaveable(
        stateSaver = listSaver<MutableMap<String, String>, String>(
            save = { map -> map.entries.map { "${it.key}:${it.value}" } },
            restore = { list ->
                mutableStateMapOf<String, String>().apply {
                    list.forEach { entry ->
                        val k = entry.substringBefore(':')
                        val v = entry.substringAfter(':', "0,0")
                        if (k.isNotBlank()) put(k, v)
                    }
                }
            }
        )
    ) { mutableStateOf(mutableStateMapOf()) }

    // Consume one-time initialCategoryId so future visits always open the Settings root.
    LaunchedEffect(initialCategoryId) {
        if (initialCategoryId != null) {
            android.util.Log.d("SonoraSettingsNav", "initialCategoryId=$initialCategoryId consumed")
            if (pageStack.lastOrNull() != initialCategoryId) {
                pageStack = listOf("root", initialCategoryId)
            }
            onConsumeInitialCategory()
        }
    }

    // Brief input shield on entry prevents stray double-taps from clicking through onto rows (e.g. Lyrics).
    var blockEntryTouches by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(240L)
        blockEntryTouches = false
    }

    val pushCategory: (SettingsCategory, String?) -> Unit = { cat, targetKey ->
        android.util.Log.d("SonoraSettingsNav", "pushCategory=${cat.id} targetKey=$targetKey from=$currentPageId")
        highlightKey = targetKey
        if (pageStack.lastOrNull() != cat.id) {
            pageStack = pageStack + cat.id
        }
    }
    val popPage: () -> Unit = {
        highlightKey = null
        if (pageStack.size > 1) {
            pageStack = pageStack.dropLast(1)
        } else {
            onBack()
        }
    }

    // Only Back on the main Settings page leaves Settings.
    BackHandler(onBack = popPage)

    val context = LocalContext.current
    val hasCrashLog = remember { SonoraCrashHandler.readPendingCrashLog(context) != null }
    var showGlassSheet by remember { mutableStateOf(false) }
    var showColorsSheet by remember { mutableStateOf(false) }
    var showFontsSheet by remember { mutableStateOf(false) }
    var showShapesSheet by remember { mutableStateOf(false) }
    var showNowPlayingSheet by remember { mutableStateOf(false) }
    var showNowPlayingInfoSheet by remember { mutableStateOf(false) }
    var showListFabSheet by remember { mutableStateOf(false) }
    var showAmbientSheet by remember { mutableStateOf(false) }
    var showProgressBarsSheet by remember { mutableStateOf(false) }
    var showGesturesSheet by remember { mutableStateOf(false) }
    var showMultiValueSheet by remember { mutableStateOf(false) }
    var showSongMetadataSheet by remember { mutableStateOf(false) }

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onSelectBackupFolder(uri.toString())
        }
    }
    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreBackupUri(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = currentCategory?.title ?: "Settings",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = popPage, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            AnimatedContent(
                targetState = currentPageId,
                transitionSpec = {
                    val forward = targetState != "root" && initialState == "root"
                    if (forward) {
                        (fadeIn() + slideInHorizontally { it / 8 }) togetherWith (fadeOut() + slideOutHorizontally { -it / 10 })
                    } else {
                        (fadeIn() + slideInHorizontally { -it / 10 }) togetherWith (fadeOut() + slideOutHorizontally { it / 8 })
                    }
                },
                label = "settings_page_transition"
            ) { pageId ->
                val savedPos = scrollPositions.value[pageId] ?: "0,0"
                val initialIndex = savedPos.substringBefore(',').toIntOrNull() ?: 0
                val initialOffset = savedPos.substringAfter(',', "0").toIntOrNull() ?: 0
                val listState: LazyListState = rememberLazyListState(initialIndex, initialOffset)

                LaunchedEffect(pageId, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
                    scrollPositions.value[pageId] = "${listState.firstVisibleItemIndex},${listState.firstVisibleItemScrollOffset}"
                }

                // Scroll target section into view and pulse highlight for ~1.5s when arriving from Search
                LaunchedEffect(pageId, highlightKey) {
                    val key = highlightKey ?: return@LaunchedEffect
                    val target = SETTINGS_SEARCH_TARGETS[key] ?: return@LaunchedEffect
                    if (target.category.id == pageId) {
                        kotlinx.coroutines.delay(120L)
                        runCatching { listState.animateScrollToItem(target.sectionIndex) }
                        kotlinx.coroutines.delay(1500L)
                        if (highlightKey == key) highlightKey = null
                    }
                }

                when (SettingsCategory.fromId(pageId)) {
                    null -> SettingsMainPage(
                        listState = listState,
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        onOpenCategory = { cat -> pushCategory(cat, null) },
                        onJumpToResult = { entry ->
                            searchQuery = ""
                            pushCategory(entry.category, entry.itemKey)
                        }
                    )

                    SettingsCategory.APPEARANCE -> AppearanceSettingsPage(
                        listState = listState,
                        settings = settings,
                        highlightKey = highlightKey,
                        onSetThemeMode = onSetThemeMode,
                        onSetFontScalePercent = onSetFontScalePercent,
                        onSetGlowEnabled = onSetGlowEnabled,
                        onSetGlowIntensity = onSetGlowIntensity,
                        onSetGlowSize = onSetGlowSize,
                        onSetGlowBreathing = onSetGlowBreathing,
                        onSetGlowWarmNightLight = onSetGlowWarmNightLight,
                        onOpenGlass = { showGlassSheet = true },
                        onOpenColors = { showColorsSheet = true },
                        onOpenFonts = { showFontsSheet = true },
                        onOpenShapes = { showShapesSheet = true },
                        onOpenAmbient = { showAmbientSheet = true },
                        onOpenListFab = { showListFabSheet = true },
                        onOpenEditTabs = onOpenEditTabs
                    )

                    SettingsCategory.NOW_PLAYING -> NowPlayingSettingsPage(
                        listState = listState,
                        settings = settings,
                        highlightKey = highlightKey,
                        onOpenDesigns = { showNowPlayingSheet = true },
                        onOpenInfo = { showNowPlayingInfoSheet = true },
                        onOpenButtons = onOpenNowPlayingButtons,
                        onOpenProgressBars = { showProgressBarsSheet = true },
                        onOpenGestures = { showGesturesSheet = true }
                    )

                    SettingsCategory.SOUND -> SoundSettingsPage(
                        listState = listState,
                        onOpenAudioEngine = onOpenAudioEngine
                    )

                    SettingsCategory.LIBRARY -> LibrarySettingsPage(
                        listState = listState,
                        settings = settings,
                        onOpenFolders = onOpenFolders,
                        onOpenCardInfo = { showSongMetadataSheet = true },
                        onOpenMultiValue = { showMultiValueSheet = true },
                        onSetRefreshOnStartup = onSetRefreshOnStartup,
                        onSetRefreshOnFileChange = onSetRefreshOnFileChange,
                        onSetHideRecordings = onSetHideRecordings,
                        onSetHideShortClips = onSetHideShortClips,
                        onUnhideAllTracks = onUnhideAllTracks,
                        onRescanLibrary = onRescanLibrary,
                        onReindexLibrary = onReindexLibrary,
                        onSetScanFilterConfig = onSetScanFilterConfig,
                        onUpdateSwipeActions = onUpdateSwipeActions,
                        onOpenDuplicates = onOpenDuplicates
                    )

                    SettingsCategory.PLAYBACK -> PlaybackSettingsPage(
                        listState = listState,
                        settings = settings,
                        highlightKey = highlightKey,
                        onSetGaplessEnabled = onSetGaplessEnabled,
                        onSetResumeOnRestart = onSetResumeOnRestart,
                        onSetHeadphoneBehavior = onSetHeadphoneBehavior,
                        onUpdateAudioPreferences = onUpdateAudioPreferences
                    )

                    SettingsCategory.LYRICS -> LyricsSettingsPage(
                        listState = listState,
                        settings = settings,
                        onSetPreferLrcOverEmbedded = onSetPreferLrcOverEmbedded,
                        onSetPreferSyncedLyrics = onSetPreferSyncedLyrics
                    )

                    SettingsCategory.NOTIFICATIONS_WIDGETS -> NotificationsWidgetsSettingsPage(
                        listState = listState
                    )

                    SettingsCategory.BACKUP_DATA -> BackupCenterPage(
                        listState = listState,
                        settings = settings,
                        statusMessage = backupStatusMessage,
                        onSelectBackupFolderPath = onSelectBackupFolderPath,
                        onSetAutoBackupEnabled = onSetAutoBackupEnabled,
                        onSetAutoBackupSchedule = onSetAutoBackupSchedule,
                        onSetAutoBackupKeepCount = onSetAutoBackupKeepCount,
                        onSetAutoBackupCategories = onSetAutoBackupCategories,
                        onCreateBackupNow = onCreateZipBackupNow,
                        onPreviewBackupUri = onPreviewBackupUri,
                        onPreviewLatestBackup = onPreviewLatestBackup,
                        onConfirmRestore = onConfirmRestoreBackupFile,
                        onOpenStats = onOpenStatsBackup
                    )

                    SettingsCategory.ABOUT -> AboutSettingsPage(
                        listState = listState,
                        hasCrashLog = hasCrashLog,
                        onReplayTour = onReplayTour,
                        onOpenAbout = onOpenAbout
                    )
                }
            }
            if (blockEntryTouches) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                )
            }
        }
    }

    if (showGlassSheet) {
        GlassStudioSheet(
            current = settings.themeConfig.glass,
            onUpdate = { g -> onUpdateThemeConfig { it.copy(glass = g) } },
            onDismiss = { showGlassSheet = false }
        )
    }
    if (showColorsSheet) {
        ColorsAndMotionStudioSheet(
            config = settings.themeConfig,
            onUpdate = onUpdateThemeConfig,
            onDismiss = { showColorsSheet = false }
        )
    }
    if (showFontsSheet) {
        FontsStudioSheet(
            current = settings.themeConfig.fontPreset,
            onSelect = { f -> onUpdateThemeConfig { it.copy(fontPreset = f) } },
            onDismiss = { showFontsSheet = false }
        )
    }
    if (showShapesSheet) {
        ShapesStudioSheet(
            current = settings.themeConfig.shapes,
            onUpdate = { s -> onUpdateThemeConfig { it.copy(shapes = s) } },
            onDismiss = { showShapesSheet = false }
        )
    }
    if (showNowPlayingSheet) {
        NowPlayingDesignsSheet(
            current = settings.themeConfig.nowPlayingDesign,
            onSelect = { d -> onUpdateThemeConfig { it.copy(nowPlayingDesign = d) } },
            onDismiss = { showNowPlayingSheet = false }
        )
    }
    if (showAmbientSheet) {
        AmbientEffectsStudioSheet(
            enabled = settings.particlesEnabled,
            config = settings.themeConfig,
            onToggleEnabled = onSetParticlesEnabled,
            onUpdate = onUpdateThemeConfig,
            onDismiss = { showAmbientSheet = false }
        )
    }
    if (showProgressBarsSheet) {
        ProgressBarStylesSheet(
            current = settings.themeConfig.progressBarStyle,
            onSelect = { style -> onUpdateThemeConfig { it.copy(progressBarStyle = style) } },
            onDismiss = { showProgressBarsSheet = false }
        )
    }
    if (showGesturesSheet) {
        GesturesSettingsSheet(
            current = settings.themeConfig.gestures,
            onUpdate = { g -> onUpdateThemeConfig { it.copy(gestures = g) } },
            onDismiss = { showGesturesSheet = false }
        )
    }
    if (showMultiValueSheet) {
        MultiValueSplittingSheet(
            config = settings.multiValueConfig,
            onUpdate = onUpdateMultiValueConfig,
            onRescan = onRescanLibrary,
            onDismiss = { showMultiValueSheet = false }
        )
    }
    if (showSongMetadataSheet) {
        SongMetadataStudioSheet(
            config = settings.songMetadataDisplay,
            onUpdateConfig = onUpdateSongMetadataDisplay,
            onDismiss = { showSongMetadataSheet = false }
        )
    }
    if (showNowPlayingInfoSheet) {
        NowPlayingInfoSettingsSheet(
            config = settings.nowPlayingInfoConfig,
            onUpdateConfig = onUpdateNowPlayingInfoConfig,
            onDismiss = { showNowPlayingInfoSheet = false }
        )
    }
    if (showListFabSheet) {
        ListFabSettingsSheet(
            config = settings.listFabConfig,
            onUpdateConfig = onUpdateListFabConfig,
            onDismiss = { showListFabSheet = false }
        )
    }
}

@Composable
private fun SettingsMainPage(
    listState: LazyListState,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenCategory: (SettingsCategory) -> Unit,
    onJumpToResult: (SettingsSearchEntry) -> Unit
) {
    val q = searchQuery.trim().lowercase(Locale.getDefault())
    val matches = remember(q) {
        if (q.isEmpty()) emptyList()
        else SETTINGS_SEARCH_INDEX.filter {
            it.title.lowercase(Locale.getDefault()).contains(q) ||
                it.keywords.contains(q) ||
                it.category.title.lowercase(Locale.getDefault()).contains(q)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 680.dp)
            .testTag("settings_main_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "settings_search_bar") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search settings") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp)
                    .testTag("settings_search_input")
            )
        }

        if (q.isNotEmpty()) {
            if (matches.isEmpty()) {
                item(key = "search_empty") {
                    Text(
                        text = "No matching settings",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            } else {
                items(matches.size, key = { idx -> "sr_${matches[idx].category.id}_${matches[idx].itemKey}_${matches[idx].title}" }) { idx ->
                    val entry = matches[idx]
                    SettingsActionRow(
                        title = entry.title,
                        subtitle = entry.category.title,
                        icon = entry.category.icon,
                        index = idx,
                        count = matches.size,
                        onClick = { onJumpToResult(entry) },
                        testTag = "settings_search_result_$idx"
                    )
                }
            }
        } else {
            items(SettingsCategory.entries.size, key = { idx -> "cat_${SettingsCategory.entries[idx].id}" }) { idx ->
                val cat = SettingsCategory.entries[idx]
                Surface(
                    shape = segmentedCardShape(idx, SettingsCategory.entries.size, outerCorner = 26.dp, innerCorner = 10.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    onClick = { onOpenCategory(cat) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_cat_${cat.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = cat.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = cat.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppearanceSettingsPage(
    listState: LazyListState,
    settings: SonoraSettings,
    highlightKey: String?,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetFontScalePercent: (Int) -> Unit,
    onSetGlowEnabled: (Boolean) -> Unit,
    onSetGlowIntensity: (Float) -> Unit,
    onSetGlowSize: (Float) -> Unit,
    onSetGlowBreathing: (Boolean) -> Unit,
    onSetGlowWarmNightLight: (Boolean) -> Unit,
    onOpenGlass: () -> Unit,
    onOpenColors: () -> Unit,
    onOpenFonts: () -> Unit,
    onOpenShapes: () -> Unit,
    onOpenAmbient: () -> Unit,
    onOpenListFab: () -> Unit,
    onOpenEditTabs: () -> Unit
) {
    val tc = settings.themeConfig
    var draftFontPercent by remember(settings.fontScalePercent) {
        mutableFloatStateOf(settings.fontScalePercent.toFloat())
    }
    var draftGlowIntensity by remember(settings.glowIntensity) {
        mutableFloatStateOf(settings.glowIntensity)
    }
    var draftGlowSize by remember(settings.glowSize) {
        mutableFloatStateOf(settings.glowSize)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "theme_font") {
            SettingsSection("Theme & text size") {
                Surface(
                    shape = segmentedCardShape(0, 2, outerCorner = 24.dp, innerCorner = 8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Theme", style = MaterialTheme.typography.titleMedium)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val modes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
                            modes.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = settings.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                                    label = { Text(mode.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("settings_theme_${mode.id}")
                                )
                            }
                        }
                    }
                }
                // Task 6: Font size 80%–140% in 5% steps, live preview, Reset, save on release.
                Surface(
                    shape = segmentedCardShape(1, 2, outerCorner = 24.dp, innerCorner = 8.dp),
                    color = if (highlightKey == "font_size") MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val snapped = ((draftFontPercent / 5f).roundToInt() * 5).coerceIn(80, 140)
                    val previewScale = snapped / 100f
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.FormatSize, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Font size ($snapped%)", style = MaterialTheme.typography.titleMedium)
                            }
                            TextButton(
                                onClick = {
                                    draftFontPercent = 100f
                                    onSetFontScalePercent(100)
                                },
                                modifier = Modifier.testTag("settings_font_scale_reset")
                            ) { Text("Reset") }
                        }
                        Slider(
                            value = draftFontPercent,
                            onValueChange = { draftFontPercent = it },
                            onValueChangeFinished = { onSetFontScalePercent(snapped) },
                            valueRange = 80f..140f,
                            steps = 11,
                            modifier = Modifier.testTag("settings_font_scale_slider")
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Live preview · Midnight Echoes",
                                    fontSize = (16f * previewScale).sp,
                                    lineHeight = (22f * previewScale).sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Layered on top of your system font size.",
                                    fontSize = (13f * previewScale).sp,
                                    lineHeight = (18f * previewScale).sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "corner_glow") {
            SettingsSection("Corner light glow") {
                SettingsSwitchRow(
                    title = "Top-left light glow",
                    subtitle = "Soft unseen bulb light tinted by the playing song",
                    checked = settings.glowEnabled,
                    onCheckedChange = onSetGlowEnabled,
                    index = 0,
                    count = 5,
                    testTag = "settings_glow_enabled"
                )
                Surface(
                    shape = segmentedCardShape(1, 5, outerCorner = 24.dp, innerCorner = 8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Intensity (${(draftGlowIntensity * 100).roundToInt()}%)", style = MaterialTheme.typography.titleMedium)
                        Slider(
                            value = draftGlowIntensity,
                            onValueChange = { draftGlowIntensity = it },
                            onValueChangeFinished = { onSetGlowIntensity(draftGlowIntensity) },
                            valueRange = 0.2f..1.4f,
                            enabled = settings.glowEnabled,
                            modifier = Modifier.testTag("settings_glow_intensity")
                        )
                    }
                }
                Surface(
                    shape = segmentedCardShape(2, 5, outerCorner = 24.dp, innerCorner = 8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Size (${(draftGlowSize * 100).roundToInt()}%)", style = MaterialTheme.typography.titleMedium)
                        Slider(
                            value = draftGlowSize,
                            onValueChange = { draftGlowSize = it },
                            onValueChangeFinished = { onSetGlowSize(draftGlowSize) },
                            valueRange = 0.6f..1.6f,
                            enabled = settings.glowEnabled,
                            modifier = Modifier.testTag("settings_glow_size")
                        )
                    }
                }
                SettingsSwitchRow(
                    title = "Gentle breathing",
                    subtitle = "Slow ±3% pulse while music is playing",
                    checked = settings.glowBreathing,
                    onCheckedChange = onSetGlowBreathing,
                    index = 3,
                    count = 5,
                    testTag = "settings_glow_breathing"
                )
                SettingsSwitchRow(
                    title = "Warmer night light",
                    subtitle = "Shift the corner light slightly warmer after dark",
                    checked = settings.glowWarmNightLight,
                    onCheckedChange = onSetGlowWarmNightLight,
                    index = 4,
                    count = 5,
                    testTag = "settings_glow_warm"
                )
            }
        }

        item(key = "style_studio") {
            SettingsSection("Style & layout") {
                SettingsActionRow(
                    title = "Glass & blur",
                    subtitle = "${tc.glass.style.label} • ${tc.glass.radiusDp.toInt()}dp radius",
                    icon = Icons.Rounded.BlurOn,
                    index = 0,
                    count = 7,
                    onClick = onOpenGlass,
                    testTag = "settings_glass_row"
                )
                SettingsActionRow(
                    title = "Colors, backgrounds & transitions",
                    subtitle = "${tc.paletteChoice.label} • ${tc.backgroundStyle.label} • ${tc.trackTransition.label}",
                    icon = Icons.Rounded.Palette,
                    index = 1,
                    count = 7,
                    onClick = onOpenColors,
                    testTag = "settings_colors_row"
                )
                SettingsActionRow(
                    title = "Fonts (${FontPresetId.entries.size} collections)",
                    subtitle = tc.fontPreset.label,
                    icon = Icons.Rounded.FontDownload,
                    index = 2,
                    count = 7,
                    onClick = onOpenFonts,
                    testTag = "settings_fonts_row"
                )
                SettingsActionRow(
                    title = "Element shapes",
                    subtitle = "${tc.shapes.preset.label} • 24 shapes · 10 mixed presets",
                    icon = Icons.Rounded.AutoAwesome,
                    index = 3,
                    count = 7,
                    onClick = onOpenShapes,
                    testTag = "settings_shapes_row"
                )
                SettingsActionRow(
                    title = "Ambient effects (14)",
                    subtitle = if (settings.particlesEnabled) {
                        "${tc.ambientEffect.label} • ${(tc.ambientDensity * 100).toInt()}% density • ${"%.1f".format(tc.ambientSpeed)}×"
                    } else "Off • Tap to preview & enable",
                    icon = Icons.Rounded.Lightbulb,
                    index = 4,
                    count = 7,
                    onClick = onOpenAmbient,
                    testTag = "settings_ambient_effects_row"
                )
                SettingsActionRow(
                    title = "List action button (FAB)",
                    subtitle = if (settings.listFabConfig.visible) "${settings.listFabConfig.defaultAction.label} • ${settings.listFabConfig.side.label}" else "Hidden",
                    icon = Icons.Rounded.TouchApp,
                    index = 5,
                    count = 7,
                    onClick = onOpenListFab,
                    testTag = "settings_list_fab_row"
                )
                SettingsActionRow(
                    title = "Edit tabs",
                    subtitle = "Reorder and show or hide bottom bar tabs",
                    icon = Icons.Rounded.ViewCarousel,
                    index = 6,
                    count = 7,
                    onClick = onOpenEditTabs,
                    testTag = "settings_edit_tabs_row"
                )
            }
        }
    }
}

@Composable
private fun NowPlayingSettingsPage(
    listState: LazyListState,
    settings: SonoraSettings,
    highlightKey: String? = null,
    onOpenDesigns: () -> Unit,
    onOpenInfo: () -> Unit,
    onOpenButtons: () -> Unit,
    onOpenProgressBars: () -> Unit,
    onOpenGestures: () -> Unit
) {
    val tc = settings.themeConfig
    val barCount = settings.nowPlayingButtonsConfig.actionsFor(tc.nowPlayingDesign).size
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "np_group") {
            SettingsSection("Player look & controls") {
                SettingsActionRow(
                    title = "Now Playing designs (${NowPlayingDesignId.entries.size})",
                    subtitle = tc.nowPlayingDesign.label,
                    icon = Icons.Rounded.PlayCircle,
                    index = 0,
                    count = 5,
                    highlighted = highlightKey == "np_designs",
                    onClick = onOpenDesigns,
                    testTag = "settings_np_design_row"
                )
                SettingsActionRow(
                    title = "Information on Now Playing",
                    subtitle = "${settings.nowPlayingInfoConfig.rows.count { it.visible }} fields • ${settings.nowPlayingInfoConfig.alignment.label} • ${settings.nowPlayingInfoConfig.ratingStyle.label}",
                    icon = Icons.Rounded.Info,
                    index = 1,
                    count = 5,
                    highlighted = highlightKey == "np_info",
                    onClick = onOpenInfo,
                    testTag = "settings_np_info_row"
                )
                SettingsActionRow(
                    title = "Buttons",
                    subtitle = "$barCount active on ${tc.nowPlayingDesign.label} • Edit live on Now Playing",
                    icon = Icons.Rounded.Tune,
                    index = 2,
                    count = 5,
                    highlighted = highlightKey == "np_buttons",
                    onClick = onOpenButtons,
                    testTag = "settings_np_buttons_row"
                )
                SettingsActionRow(
                    title = "Progress bar styles (${ProgressBarStyleId.entries.size})",
                    subtitle = "${tc.progressBarStyle.label} • Applies to all Now Playing designs",
                    icon = Icons.Rounded.LinearScale,
                    index = 3,
                    count = 5,
                    highlighted = highlightKey == "np_progress",
                    onClick = onOpenProgressBars,
                    testTag = "settings_progress_bars_row"
                )
                SettingsActionRow(
                    title = "Gestures",
                    subtitle = "Tap: ${tc.gestures.singleTap.label} • Double: ${tc.gestures.doubleTap.label}",
                    icon = Icons.Rounded.TouchApp,
                    index = 4,
                    count = 5,
                    highlighted = highlightKey == "np_gestures",
                    onClick = onOpenGestures,
                    testTag = "settings_gestures_row"
                )
            }
        }
    }
}

@Composable
private fun SoundSettingsPage(
    listState: LazyListState,
    onOpenAudioEngine: () -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "sound_group") {
            SettingsSection("Audio processing") {
                SettingsActionRow(
                    title = "Equalizer, transitions & audio engine",
                    subtitle = "EQ, crossfade, DJ filter fade, ReplayGain, USB & speed",
                    icon = Icons.Rounded.GraphicEq,
                    index = 0,
                    count = 1,
                    onClick = onOpenAudioEngine,
                    testTag = "settings_audio_engine_row"
                )
            }
        }
    }
}

@Composable
private fun LibrarySettingsPage(
    listState: LazyListState,
    settings: SonoraSettings,
    onOpenFolders: () -> Unit,
    onOpenCardInfo: () -> Unit,
    onOpenMultiValue: () -> Unit,
    onSetRefreshOnStartup: (Boolean) -> Unit,
    onSetRefreshOnFileChange: (Boolean) -> Unit,
    onSetHideRecordings: (Boolean) -> Unit,
    onSetHideShortClips: (Boolean) -> Unit,
    onUnhideAllTracks: () -> Unit,
    onRescanLibrary: () -> Unit,
    onReindexLibrary: () -> Unit,
    onSetScanFilterConfig: (com.example.core.library.data.prefs.ScanFilterConfig) -> Unit,
    onUpdateSwipeActions: ((com.example.core.library.data.prefs.SwipeActionsConfig) -> com.example.core.library.data.prefs.SwipeActionsConfig) -> Unit,
    onOpenDuplicates: () -> Unit
) {
    val hiddenCount = settings.hiddenTrackFingerprints.size
    val filters = settings.scanSettings.scanFilterConfig
    val swipeCfg = settings.swipeActions
    var confirmReindex by remember { mutableStateOf(false) }
    var editingSwipeSide by remember { mutableStateOf<String?>(null) } // "right" or "left"

    if (confirmReindex) {
        AlertDialog(
            onDismissRequest = { confirmReindex = false },
            title = { Text("Reindex entire library?") },
            text = {
                Text("This rebuilds metadata, artist/genre indexes, and art caches from scratch. Your favorites, ratings, tags, moods, notes, playlists, and play history will be kept.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmReindex = false
                        onReindexLibrary()
                    },
                    modifier = Modifier.testTag("confirm_reindex_button")
                ) {
                    Text("Reindex")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReindex = false }) { Text("Cancel") }
            }
        )
    }

    editingSwipeSide?.let { side ->
        val isRight = side == "right"
        val current = if (isRight) swipeCfg.swipeRight else swipeCfg.swipeLeft
        AlertDialog(
            onDismissRequest = { editingSwipeSide = null },
            title = { Text(if (isRight) "Swipe right action" else "Swipe left action") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    com.example.core.library.data.prefs.SwipeAction.entries.forEach { action ->
                        val selected = action == current
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onUpdateSwipeActions { cfg ->
                                        if (isRight) cfg.copy(swipeRight = action) else cfg.copy(swipeLeft = action)
                                    }
                                    editingSwipeSide = null
                                }
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("swipe_picker_${side}_${action.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Text(
                                text = action.label,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingSwipeSide = null }) { Text("Close") }
            }
        )
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "lib_refresh") {
            SettingsSection("Refresh & reindex") {
                SettingsSwitchRow(
                    title = "Refresh on startup",
                    subtitle = "Run an incremental check after the first frame",
                    checked = settings.refreshOnStartup,
                    onCheckedChange = onSetRefreshOnStartup,
                    index = 0,
                    count = 4,
                    testTag = "settings_refresh_startup"
                )
                SettingsSwitchRow(
                    title = "Refresh when files change",
                    subtitle = "Watch MediaStore (3s debounce) and chosen folders on resume",
                    checked = settings.refreshOnFileChange,
                    onCheckedChange = onSetRefreshOnFileChange,
                    index = 1,
                    count = 4,
                    testTag = "settings_refresh_file_change"
                )
                SettingsActionRow(
                    title = "Refresh library",
                    subtitle = "Quick incremental check for added or removed tracks",
                    icon = Icons.Rounded.Refresh,
                    index = 2,
                    count = 4,
                    onClick = onRescanLibrary,
                    testTag = "settings_rescan_row"
                )
                SettingsActionRow(
                    title = "Reindex library",
                    subtitle = "Full rebuild of metadata & indexes (keeps user data)",
                    icon = Icons.Rounded.Refresh,
                    index = 3,
                    count = 4,
                    onClick = { confirmReindex = true },
                    testTag = "settings_reindex_row"
                )
            }
        }
        item(key = "lib_scan_filters") {
            SettingsSection("Scan filters") {
                ScanFilterStepperRow(
                    title = "Ignore shorter than",
                    enabled = filters.ignoreShorterEnabled,
                    valueLabel = "${filters.ignoreShorterSeconds}s",
                    canDecrease = filters.ignoreShorterSeconds > 5,
                    canIncrease = !filters.ignoreLongerEnabled || filters.ignoreShorterSeconds + 5 < filters.ignoreLongerSeconds,
                    onToggle = { onSetScanFilterConfig(filters.copy(ignoreShorterEnabled = it)) },
                    onDecrease = { onSetScanFilterConfig(filters.copy(ignoreShorterSeconds = (filters.ignoreShorterSeconds - 5).coerceAtLeast(1))) },
                    onIncrease = {
                        val next = filters.ignoreShorterSeconds + 5
                        val updated = filters.copy(ignoreShorterSeconds = next)
                        if (updated.isDurationRangeValid) onSetScanFilterConfig(updated)
                    },
                    index = 0,
                    count = 4,
                    testTag = "filter_ignore_shorter"
                )
                ScanFilterStepperRow(
                    title = "Ignore longer than",
                    enabled = filters.ignoreLongerEnabled,
                    valueLabel = "${filters.ignoreLongerSeconds / 60}m",
                    canDecrease = filters.ignoreLongerSeconds > 60 && (!filters.ignoreShorterEnabled || filters.ignoreLongerSeconds - 60 > filters.ignoreShorterSeconds),
                    canIncrease = filters.ignoreLongerSeconds < 86_400,
                    onToggle = {
                        val updated = filters.copy(
                            ignoreLongerEnabled = it,
                            ignoreLongerSeconds = if (it && filters.ignoreLongerSeconds <= filters.ignoreShorterSeconds) filters.ignoreShorterSeconds + 60 else filters.ignoreLongerSeconds
                        )
                        onSetScanFilterConfig(updated)
                    },
                    onDecrease = {
                        val next = (filters.ignoreLongerSeconds - 60).coerceAtLeast(60)
                        val updated = filters.copy(ignoreLongerSeconds = next)
                        if (updated.isDurationRangeValid) onSetScanFilterConfig(updated)
                    },
                    onIncrease = { onSetScanFilterConfig(filters.copy(ignoreLongerSeconds = (filters.ignoreLongerSeconds + 60).coerceAtMost(86_400))) },
                    index = 1,
                    count = 4,
                    testTag = "filter_ignore_longer"
                )
                ScanFilterStepperRow(
                    title = "Ignore smaller than",
                    enabled = filters.ignoreSmallerEnabled,
                    valueLabel = if (filters.ignoreSmallerKb >= 1024) "${filters.ignoreSmallerKb / 1024} MB" else "${filters.ignoreSmallerKb} KB",
                    canDecrease = filters.ignoreSmallerKb > 16,
                    canIncrease = !filters.ignoreLargerEnabled || (filters.ignoreSmallerKb + 64).toLong() * 1024L < filters.ignoreLargerMb.toLong() * 1024L * 1024L,
                    onToggle = { onSetScanFilterConfig(filters.copy(ignoreSmallerEnabled = it)) },
                    onDecrease = { onSetScanFilterConfig(filters.copy(ignoreSmallerKb = (filters.ignoreSmallerKb - 64).coerceAtLeast(16))) },
                    onIncrease = {
                        val updated = filters.copy(ignoreSmallerKb = filters.ignoreSmallerKb + 64)
                        if (updated.isSizeRangeValid) onSetScanFilterConfig(updated)
                    },
                    index = 2,
                    count = 4,
                    testTag = "filter_ignore_smaller"
                )
                ScanFilterStepperRow(
                    title = "Ignore larger than",
                    enabled = filters.ignoreLargerEnabled,
                    valueLabel = if (filters.ignoreLargerMb >= 1024) "${filters.ignoreLargerMb / 1024} GB" else "${filters.ignoreLargerMb} MB",
                    canDecrease = filters.ignoreLargerMb > 10 && (!filters.ignoreSmallerEnabled || (filters.ignoreLargerMb - 50).toLong() * 1024L * 1024L > filters.ignoreSmallerKb.toLong() * 1024L),
                    canIncrease = filters.ignoreLargerMb < 10_240,
                    onToggle = {
                        val updated = filters.copy(
                            ignoreLargerEnabled = it,
                            ignoreLargerMb = if (it && filters.ignoreLargerMb.toLong() * 1024L <= filters.ignoreSmallerKb.toLong()) ((filters.ignoreSmallerKb / 1024) + 10).coerceAtLeast(50) else filters.ignoreLargerMb
                        )
                        onSetScanFilterConfig(updated)
                    },
                    onDecrease = {
                        val next = (filters.ignoreLargerMb - 50).coerceAtLeast(10)
                        val updated = filters.copy(ignoreLargerMb = next)
                        if (updated.isSizeRangeValid) onSetScanFilterConfig(updated)
                    },
                    onIncrease = { onSetScanFilterConfig(filters.copy(ignoreLargerMb = (filters.ignoreLargerMb + 50).coerceAtMost(10_240))) },
                    index = 3,
                    count = 4,
                    testTag = "filter_ignore_larger"
                )
            }
        }
        item(key = "lib_swipe_actions") {
            SettingsSection("Song card swipe actions") {
                SettingsActionRow(
                    title = "Swipe right",
                    subtitle = swipeCfg.swipeRight.label,
                    icon = Icons.Rounded.Tune,
                    index = 0,
                    count = 3,
                    onClick = { editingSwipeSide = "right" },
                    testTag = "settings_swipe_right_row"
                )
                SettingsActionRow(
                    title = "Swipe left",
                    subtitle = swipeCfg.swipeLeft.label,
                    icon = Icons.Rounded.Tune,
                    index = 1,
                    count = 3,
                    onClick = { editingSwipeSide = "left" },
                    testTag = "settings_swipe_left_row"
                )
                SettingsSwitchRow(
                    title = "Use global actions in queue",
                    subtitle = "Off keeps default swipe-to-remove inside the queue",
                    checked = swipeCfg.useGlobalInQueue,
                    onCheckedChange = { enabled -> onUpdateSwipeActions { it.copy(useGlobalInQueue = enabled) } },
                    index = 2,
                    count = 3,
                    testTag = "settings_swipe_queue_global"
                )
            }
        }
        item(key = "lib_sources") {
            val count = if (hiddenCount > 0) 5 else 4
            SettingsSection("Folders & metadata") {
                SettingsActionRow(
                    title = "Folders & filters",
                    subtitle = "${settings.scanSettings.folderMode.label} • ${settings.scanSettings.selectedFolders.size} selected",
                    icon = Icons.Rounded.Folder,
                    index = 0,
                    count = count,
                    onClick = onOpenFolders,
                    testTag = "settings_folders_row"
                )
                SettingsActionRow(
                    title = "Song card info & tags",
                    subtitle = "${settings.songMetadataDisplay.nextToTitle.size} beside title • ${settings.songMetadataDisplay.underTitle.size} under title",
                    icon = Icons.Rounded.Label,
                    index = 1,
                    count = count,
                    onClick = onOpenCardInfo,
                    testTag = "settings_song_metadata_row"
                )
                SettingsActionRow(
                    title = "Multi-value splitting",
                    subtitle = if (settings.multiValueConfig.enabled) "${settings.multiValueConfig.separators.size} separators • ${settings.multiValueConfig.exceptions.size} exceptions" else "Disabled",
                    icon = Icons.Rounded.Tune,
                    index = 2,
                    count = count,
                    onClick = onOpenMultiValue,
                    testTag = "settings_multivalue_row"
                )
                SettingsSwitchRow(
                    title = "Hide recordings & voice notes",
                    subtitle = "Skip call logs and voice recorder folders",
                    checked = settings.scanSettings.hideRecordings,
                    onCheckedChange = onSetHideRecordings,
                    index = 3,
                    count = count
                )
                if (hiddenCount > 0) {
                    SettingsActionRow(
                        title = "Restore hidden songs ($hiddenCount)",
                        subtitle = "Show songs previously hidden from the library",
                        icon = Icons.Rounded.VisibilityOff,
                        index = 4,
                        count = count,
                        onClick = onUnhideAllTracks,
                        testTag = "settings_restore_hidden_row"
                    )
                }
            }
        }
        item(key = "lib_health") {
            SettingsSection("Maintenance") {
                SettingsActionRow(
                    title = "Library health & duplicates",
                    subtitle = "Compare duplicate copies side-by-side safely",
                    icon = Icons.Rounded.Tune,
                    index = 0,
                    count = 1,
                    onClick = onOpenDuplicates,
                    testTag = "settings_duplicates_row"
                )
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun PlaybackSettingsPage(
    listState: LazyListState,
    settings: SonoraSettings,
    highlightKey: String? = null,
    onSetGaplessEnabled: (Boolean) -> Unit,
    onSetResumeOnRestart: (Boolean) -> Unit,
    onSetHeadphoneBehavior: (HeadphoneBehavior) -> Unit,
    onUpdateAudioPreferences: ((AudioPreferences) -> AudioPreferences) -> Unit
) {
    val ap = settings.audioPreferences
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "playback_group") {
            SettingsSection("Queue & behavior") {
                SettingsSwitchRow(
                    title = "Gapless playback",
                    subtitle = "Seamless transitions between album tracks",
                    checked = ap.gaplessEnabled,
                    onCheckedChange = onSetGaplessEnabled,
                    index = 0,
                    count = 4
                )
                SettingsSwitchRow(
                    title = "Resume queue on restart",
                    subtitle = "Restore last track and playback position",
                    checked = ap.resumeOnRestart,
                    onCheckedChange = onSetResumeOnRestart,
                    index = 1,
                    count = 4
                )
                Surface(
                    shape = segmentedCardShape(2, 4, outerCorner = 24.dp, innerCorner = 8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Headphone unplug", style = MaterialTheme.typography.titleMedium)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            HeadphoneBehavior.entries.forEachIndexed { idx, behavior ->
                                SegmentedButton(
                                    selected = ap.headphoneBehavior == behavior,
                                    onClick = { onSetHeadphoneBehavior(behavior) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, HeadphoneBehavior.entries.size),
                                    label = { Text(if (behavior == HeadphoneBehavior.PAUSE_ON_UNPLUG) "Pause" else "Keep playing", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                )
                            }
                        }
                    }
                }
                Surface(
                    shape = segmentedCardShape(3, 4, outerCorner = 24.dp, innerCorner = 8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Listen threshold (count a play)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Seeking never counts toward listened time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val modes = listOf("either" to "Either", "seconds" to "Seconds", "percent" to "Percent")
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            modes.forEachIndexed { idx, (id, label) ->
                                SegmentedButton(
                                    selected = ap.listenThresholdMode == id,
                                    onClick = { onUpdateAudioPreferences { it.copy(listenThresholdMode = id) } },
                                    shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                                    label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("settings_listen_mode_$id")
                                )
                            }
                        }
                        if (ap.listenThresholdMode != "percent") {
                            Text("After ${ap.listenThresholdSeconds} seconds", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = ap.listenThresholdSeconds.toFloat(),
                                onValueChange = { s -> onUpdateAudioPreferences { it.copy(listenThresholdSeconds = s.toInt()) } },
                                valueRange = 5f..300f,
                                modifier = Modifier.testTag("settings_listen_seconds_slider")
                            )
                        }
                        if (ap.listenThresholdMode != "seconds") {
                            Text("After ${ap.listenThresholdPercent}% of song", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = ap.listenThresholdPercent.toFloat(),
                                onValueChange = { p -> onUpdateAudioPreferences { it.copy(listenThresholdPercent = p.toInt()) } },
                                valueRange = 10f..100f,
                                modifier = Modifier.testTag("settings_listen_percent_slider")
                            )
                        }
                    }
                }
            }
        }

        // Task 13: Track transitions moved here from Equalizer tab
        item(key = "playback_transitions") {
            val isHighlighted = highlightKey == "transitions"
            SettingsSection("Transitions") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (isHighlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Transition mode", style = MaterialTheme.typography.titleMedium)
                        val modes = listOf(
                            "gapless" to "Gapless",
                            "crossfade" to "Crossfade",
                            "dj_filter" to "DJ Filter Fade",
                            "fade_only" to "Fade Only"
                        )
                        androidx.compose.foundation.layout.FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            modes.forEach { (id, label) ->
                                androidx.compose.material3.FilterChip(
                                    selected = ap.transitionMode == id,
                                    onClick = {
                                        onUpdateAudioPreferences { prefs ->
                                            when (id) {
                                                "gapless" -> prefs.copy(transitionMode = id, gaplessEnabled = true, crossfadeMs = 0)
                                                "crossfade", "dj_filter" -> prefs.copy(
                                                    transitionMode = id,
                                                    crossfadeMs = prefs.crossfadeMs.coerceAtLeast(3000)
                                                )
                                                else -> prefs.copy(transitionMode = id, fadeOnPlayPauseSeek = true)
                                            }
                                        }
                                        onSetGaplessEnabled(id == "gapless")
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("settings_transition_$id")
                                )
                            }
                        }
                        if (ap.transitionMode == "crossfade" || ap.transitionMode == "dj_filter") {
                            val xfSec = (ap.crossfadeMs / 1000f).coerceIn(1f, 12f)
                            Text("Crossfade duration: ${"%.1f".format(xfSec)}s", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = xfSec,
                                onValueChange = { s ->
                                    onUpdateAudioPreferences {
                                        it.copy(crossfadeMs = (s * 1000f).toInt().coerceIn(1000, 12000))
                                    }
                                },
                                valueRange = 1f..12f,
                                modifier = Modifier.testTag("settings_crossfade_slider")
                            )
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Fade on play, pause & seek", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Smooth volume ramp (${ap.fadeDurationMs} ms)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = ap.fadeOnPlayPauseSeek,
                                onCheckedChange = { on -> onUpdateAudioPreferences { it.copy(fadeOnPlayPauseSeek = on) } },
                                modifier = Modifier.testTag("settings_fade_pps_switch")
                            )
                        }
                        Text("Fade duration: ${ap.fadeDurationMs} ms", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = ap.fadeDurationMs.toFloat(),
                            onValueChange = { ms -> onUpdateAudioPreferences { it.copy(fadeDurationMs = ms.toInt()) } },
                            valueRange = 100f..2000f,
                            modifier = Modifier.testTag("settings_fade_duration_slider")
                        )
                        Text("Fade & crossfade curve", style = MaterialTheme.typography.labelSmall)
                        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("equal_power", "linear", "exp").forEach { curve ->
                                androidx.compose.material3.FilterChip(
                                    selected = ap.crossfadeCurve == curve,
                                    onClick = { onUpdateAudioPreferences { it.copy(crossfadeCurve = curve) } },
                                    label = { Text(curve.replace("_", " ")) }
                                )
                            }
                        }
                        Text("Fade to sleep: ${ap.sleepFadeSec}s", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = ap.sleepFadeSec.toFloat(),
                            onValueChange = { s -> onUpdateAudioPreferences { it.copy(sleepFadeSec = s.toInt()) } },
                            valueRange = 5f..60f,
                            modifier = Modifier.testTag("settings_sleep_fade_slider")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsSettingsPage(
    listState: LazyListState,
    settings: SonoraSettings,
    onSetPreferLrcOverEmbedded: (Boolean) -> Unit,
    onSetPreferSyncedLyrics: (Boolean) -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "lyrics_group") {
            SettingsSection("Sources & style") {
                Surface(
                    shape = segmentedCardShape(0, 2, outerCorner = 24.dp, innerCorner = 8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Preferred lyrics source", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Choose which source opens first when both .lrc files and embedded tags exist.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = settings.preferLrcOverEmbedded,
                                onClick = { onSetPreferLrcOverEmbedded(true) },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                                label = { Text(".lrc files") },
                                modifier = Modifier.testTag("settings_lyrics_prefer_lrc")
                            )
                            SegmentedButton(
                                selected = !settings.preferLrcOverEmbedded,
                                onClick = { onSetPreferLrcOverEmbedded(false) },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                                label = { Text("Embedded tags") },
                                modifier = Modifier.testTag("settings_lyrics_prefer_embedded")
                            )
                        }
                    }
                }
                Surface(
                    shape = segmentedCardShape(1, 2, outerCorner = 24.dp, innerCorner = 8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Preferred lyrics style", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Automatically falls back to the other style if unavailable.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = settings.preferSyncedLyrics,
                                onClick = { onSetPreferSyncedLyrics(true) },
                                shape = SegmentedButtonDefaults.itemShape(0, 2),
                                label = { Text("Synced") },
                                modifier = Modifier.testTag("settings_lyrics_style_synced")
                            )
                            SegmentedButton(
                                selected = !settings.preferSyncedLyrics,
                                onClick = { onSetPreferSyncedLyrics(false) },
                                shape = SegmentedButtonDefaults.itemShape(1, 2),
                                label = { Text("Normal") },
                                modifier = Modifier.testTag("settings_lyrics_style_normal")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationsWidgetsSettingsPage(
    listState: LazyListState
) {
    val context = LocalContext.current
    val notifAllowed = remember { AudioPermissions.hasNotificationPermission(context) }
    var widgetMessage by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "notif_widget_group") {
            SettingsSection("System integration") {
                SettingsActionRow(
                    title = "Playback notifications",
                    subtitle = if (notifAllowed) "Allowed • Media3 controls active while playing" else "Off • Tap to open Android notification settings",
                    icon = Icons.Rounded.Notifications,
                    index = 0,
                    count = 2,
                    onClick = {
                        runCatching {
                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                            } else {
                                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                            }
                            context.startActivity(intent)
                        }
                    },
                    testTag = "settings_notifications_row"
                )
                SettingsActionRow(
                    title = "Home screen widget",
                    subtitle = widgetMessage ?: "Pin the Sonata playback widget to your home screen",
                    icon = Icons.Rounded.Widgets,
                    index = 1,
                    count = 2,
                    onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            val mgr = AppWidgetManager.getInstance(context)
                            val provider = ComponentName(context, SonoraWidgetProvider::class.java)
                            val ok = runCatching {
                                mgr.isRequestPinAppWidgetSupported && mgr.requestPinAppWidget(provider, null, null)
                            }.getOrDefault(false)
                            widgetMessage = if (ok) "Follow your launcher prompt to place the widget"
                            else "Add the Sonata widget from your launcher's widget picker"
                        } else {
                            widgetMessage = "Add the Sonata widget from your launcher's widget picker"
                        }
                    },
                    testTag = "settings_widget_row"
                )
            }
        }
    }
}

@Composable
private fun BackupDataSettingsPage(
    listState: LazyListState,
    settings: SonoraSettings,
    backupStatusMessage: String?,
    onPickFolder: () -> Unit,
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onRunBackupNow: () -> Unit,
    onRestoreBackup: () -> Unit,
    onOpenStatsBackup: () -> Unit
) {
    val hasFolder = settings.backupFolderTreeUri.isNotBlank()
    val lastBackupText = if (settings.lastBackupMs > 0L) {
        "Last backup: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(settings.lastBackupMs))}"
    } else if (hasFolder) {
        "Folder ready • No backup written yet"
    } else {
        "Pick a folder for automatic daily backups"
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "backup_group") {
            SettingsSection("Automatic & manual backups") {
                SettingsActionRow(
                    title = "Backup folder",
                    subtitle = if (hasFolder) "SAF folder connected • Tap to change" else "Choose a folder to save automatic backups",
                    icon = Icons.Rounded.Folder,
                    index = 0,
                    count = 4,
                    onClick = onPickFolder,
                    testTag = "settings_backup_folder_row"
                )
                SettingsSwitchRow(
                    title = "Automatic daily backup",
                    subtitle = if (hasFolder) "Saves newest 5 backups automatically" else "Select a backup folder first",
                    checked = settings.autoBackupEnabled && hasFolder,
                    onCheckedChange = { checked ->
                        if (checked && !hasFolder) onPickFolder()
                        else onSetAutoBackupEnabled(checked)
                    },
                    index = 1,
                    count = 4
                )
                SettingsActionRow(
                    title = "Back up now",
                    subtitle = backupStatusMessage ?: lastBackupText,
                    icon = Icons.Rounded.Backup,
                    index = 2,
                    count = 4,
                    onClick = onRunBackupNow,
                    testTag = "settings_backup_now_row"
                )
                SettingsActionRow(
                    title = "Restore from backup",
                    subtitle = "Restore tags, moods, notes, bookmarks, ratings & settings",
                    icon = Icons.Rounded.Restore,
                    index = 3,
                    count = 4,
                    onClick = onRestoreBackup,
                    testTag = "settings_restore_backup_row"
                )
            }
        }
        item(key = "stats_group") {
            SettingsSection("Data & insights") {
                SettingsActionRow(
                    title = "Listening stats & backup",
                    subtitle = "Recap cards, heatmaps, and full JSON export/restore",
                    icon = Icons.Rounded.Backup,
                    index = 0,
                    count = 1,
                    onClick = onOpenStatsBackup,
                    testTag = "settings_stats_backup_row"
                )
            }
        }
    }
}

@Composable
private fun AboutSettingsPage(
    listState: LazyListState,
    hasCrashLog: Boolean,
    onReplayTour: () -> Unit,
    onOpenAbout: () -> Unit
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item(key = "about_group") {
            SettingsSection("Sonata") {
                SettingsActionRow(
                    title = "Replay app tour",
                    subtitle = "Walk through gestures, designs, lyrics & folders",
                    icon = Icons.Rounded.AutoAwesome,
                    index = 0,
                    count = 2,
                    onClick = onReplayTour,
                    testTag = "settings_replay_tour_row"
                )
                SettingsActionRow(
                    title = "About Sonata",
                    subtitle = if (hasCrashLog) "Version ${BuildConfig.VERSION_NAME} • Crash report saved"
                    else "Version ${BuildConfig.VERSION_NAME} • Offline-first",
                    icon = if (hasCrashLog) Icons.Rounded.BugReport else Icons.Rounded.Info,
                    index = 1,
                    count = 2,
                    onClick = onOpenAbout,
                    testTag = "settings_about_row"
                )
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
        )
        content()
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    testTag: String,
    highlighted: Boolean = false
) {
    Surface(
        shape = segmentedCardShape(index, count, outerCorner = 24.dp, innerCorner = 8.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
        else MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int,
    testTag: String? = null
) {
    Surface(
        shape = segmentedCardShape(index, count, outerCorner = 24.dp, innerCorner = 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.size(8.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
            )
        }
    }
}

@Composable
private fun ScanFilterStepperRow(
    title: String,
    enabled: Boolean,
    valueLabel: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onToggle: (Boolean) -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    index: Int,
    count: Int,
    testTag: String
) {
    Surface(
        shape = segmentedCardShape(index, count, outerCorner = 24.dp, innerCorner = 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.size(8.dp))
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("${testTag}_toggle")
                )
            }
            if (enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Threshold",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onDecrease,
                            enabled = canDecrease,
                            modifier = Modifier.testTag("${testTag}_minus")
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease $title")
                        }
                        Text(
                            text = valueLabel,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.widthIn(min = 52.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        IconButton(
                            onClick = onIncrease,
                            enabled = canIncrease,
                            modifier = Modifier.testTag("${testTag}_plus")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase $title")
                        }
                    }
                }
            }
        }
    }
}

