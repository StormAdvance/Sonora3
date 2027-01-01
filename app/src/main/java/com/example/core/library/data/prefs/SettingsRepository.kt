package com.example.core.library.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.library.sorting.ListFabConfig
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.NowPlayingInfoConfig
import com.example.core.library.sorting.SongMetadataDisplayConfig
import com.example.core.library.sorting.SortListKeys
import com.example.core.library.tags.MultiValueConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sonoraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sonora_settings"
)

enum class MusicSourceMode(val id: String, val label: String) {
    ALL_DEVICE_MUSIC("all_device_music", "Scan all device music"),
    SELECTED_FOLDERS("selected_folders", "Select folders");

    companion object {
        fun fromId(id: String?): MusicSourceMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ALL_DEVICE_MUSIC
    }
}

enum class FolderFilterMode(val id: String, val label: String) {
    INCLUSIVE("inclusive", "Include selected folders"),
    EXCLUSIVE("exclusive", "Exclude selected folders");

    companion object {
        fun fromId(id: String?): FolderFilterMode =
            entries.firstOrNull { it.id == id } ?: EXCLUSIVE
    }
}

enum class HeadphoneBehavior(val id: String, val label: String) {
    PAUSE_ON_UNPLUG("pause_on_unplug", "Pause when unplugged"),
    IGNORE("ignore", "Keep playing");

    companion object {
        fun fromId(id: String?): HeadphoneBehavior =
            entries.firstOrNull { it.id == id } ?: PAUSE_ON_UNPLUG
    }
}

/**
 * Navigation tabs displayed inside the floating bottom bar.
 */
enum class NavTab(val id: String, val label: String) {
    HOME("HOME", "Home"),
    SONGS("SONGS", "Songs"),
    ALBUMS("ALBUMS", "Albums"),
    ARTISTS("ARTISTS", "Artists"),
    PLAYLISTS("PLAYLISTS", "Playlists"),
    LIKED("LIKED", "Liked"),
    GENRES("GENRES", "Genres"),
    FOLDERS("FOLDERS", "Folders"),
    CANVAS("CANVAS", "Canvas");

    companion object {
        val DEFAULT_ORDER: List<NavTab> = listOf(
            HOME, SONGS, ALBUMS, ARTISTS, PLAYLISTS, LIKED, GENRES, FOLDERS, CANVAS
        )
        val DEFAULT_VISIBLE: Set<String> = setOf(
            HOME.id, SONGS.id, ALBUMS.id, PLAYLISTS.id
        )

        fun fromId(id: String): NavTab? = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }

        fun parseOrder(raw: String?): List<NavTab> {
            val parsed = raw.orEmpty()
                .split(",")
                .mapNotNull { fromId(it.trim()) }
                .distinct()
            val missing = DEFAULT_ORDER.filterNot { it in parsed }
            return (parsed + missing).ifEmpty { DEFAULT_ORDER }
        }

        fun normalizeVisible(visible: Set<String>): Set<String> {
            val valid = visible.mapNotNull { fromId(it)?.id }.toSet()
            return if (valid.size >= 2) valid else DEFAULT_VISIBLE
        }
    }
}

data class ScanSettings(
    val musicSourceMode: MusicSourceMode = MusicSourceMode.ALL_DEVICE_MUSIC,
    val folderMode: FolderFilterMode = FolderFilterMode.EXCLUSIVE,
    val selectedFolders: Set<String> = emptySet(),
    val includedFolders: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
    val hideRecordings: Boolean = true,
    val hideShortClips: Boolean = true,
    val respectNoMedia: Boolean = true,
    val minDurationSeconds: Int = 15,
    val minFileSizeKb: Int = 64,
    val scanFilterConfig: ScanFilterConfig = ScanFilterConfig.Default,
    val lastScanEpochMs: Long = 0L
) {
    fun effectiveIncludedFolders(): Set<String> = when {
        musicSourceMode == MusicSourceMode.SELECTED_FOLDERS -> selectedFolders
        folderMode == FolderFilterMode.INCLUSIVE -> selectedFolders
        else -> emptySet()
    }

    fun effectiveExcludedFolders(): Set<String> = when {
        musicSourceMode == MusicSourceMode.ALL_DEVICE_MUSIC -> emptySet()
        musicSourceMode == MusicSourceMode.SELECTED_FOLDERS -> emptySet()
        else -> emptySet()
    }

    /**
     * Strict folder filter check shared between scanner diff and live playback queue pruning.
     * - [MusicSourceMode.ALL_DEVICE_MUSIC]: ALWAYS allows every audio folder on the device.
     * - [MusicSourceMode.SELECTED_FOLDERS]: canonicalizes both relative ("Music/SongRadar")
     *   and absolute ("/storage/emulated/0/Music/SongRadar", "/sdcard/Music/SongRadar/") paths
     *   so MediaStore and direct filesystem scans always match cleanly, including subfolders.
     *   Returns false when 0 folders are ticked (never falls back to scanning all).
     */
    fun isFolderPathAllowed(folderOrFilePath: String): Boolean {
        if (musicSourceMode == MusicSourceMode.ALL_DEVICE_MUSIC) return true
        if (selectedFolders.isEmpty()) return false
        val norm = canonicalRelativePath(folderOrFilePath)
        if (norm.isEmpty()) return false
        return selectedFolders.any { inc ->
            val incNorm = canonicalRelativePath(inc)
            incNorm.isNotEmpty() && (norm == incNorm || norm.startsWith("$incNorm/"))
        }
    }

    companion object {
        /**
         * Converts any Android storage path (`/storage/emulated/0/Music/Rock/`, `/sdcard/Music/Rock`,
         * `Music\Rock\`) into a canonical lowercase relative path (`music/rock`) for rock-solid matching.
         */
        fun canonicalRelativePath(raw: String): String {
            var p = raw.trim().replace('\\', '/')
            while (p.contains("//")) p = p.replace("//", "/")
            p = p.trimEnd('/')
            val lower = p.lowercase()
            val stripped = when {
                lower.startsWith("/storage/emulated/0/") -> p.substring("/storage/emulated/0/".length)
                lower == "/storage/emulated/0" -> ""
                lower.startsWith("/storage/emulated/legacy/") -> p.substring("/storage/emulated/legacy/".length)
                lower.startsWith("/sdcard/") -> p.substring("/sdcard/".length)
                lower == "/sdcard" -> ""
                lower.startsWith("/mnt/sdcard/") -> p.substring("/mnt/sdcard/".length)
                lower.startsWith("/storage/") -> {
                    val after = p.removePrefix("/storage/")
                    val slash = after.indexOf('/')
                    if (slash >= 0) after.substring(slash + 1) else ""
                }
                else -> p.trimStart('/')
            }
            return stripped.trim('/').lowercase()
        }

        /**
         * Display-friendly relative path preserving original casing (e.g. `Music/SongRadar`).
         */
        fun displayRelativePath(raw: String): String {
            var p = raw.trim().replace('\\', '/')
            while (p.contains("//")) p = p.replace("//", "/")
            p = p.trimEnd('/')
            val lower = p.lowercase()
            val stripped = when {
                lower.startsWith("/storage/emulated/0/") -> p.substring("/storage/emulated/0/".length)
                lower == "/storage/emulated/0" -> ""
                lower.startsWith("/storage/emulated/legacy/") -> p.substring("/storage/emulated/legacy/".length)
                lower.startsWith("/sdcard/") -> p.substring("/sdcard/".length)
                lower == "/sdcard" -> ""
                lower.startsWith("/mnt/sdcard/") -> p.substring("/mnt/sdcard/".length)
                lower.startsWith("/storage/") -> {
                    val after = p.removePrefix("/storage/")
                    val slash = after.indexOf('/')
                    if (slash >= 0) after.substring(slash + 1) else ""
                }
                else -> p.trimStart('/')
            }
            return stripped.trim('/').ifBlank { "Internal storage" }
        }
    }
}

data class AudioPreferences(
    val gaplessEnabled: Boolean = true,
    val resumeOnRestart: Boolean = true,
    val headphoneBehavior: HeadphoneBehavior = HeadphoneBehavior.PAUSE_ON_UNPLUG,
    val crossfadeMs: Int = 0,
    val crossfadeCurve: String = "equal_power",
    val replayGainMode: String = "smart",
    val resamplerQuality: String = "high",
    val ditherEnabled: Boolean = false,
    val ditherBits: Int = 16,
    val usbBitPerfectEnabled: Boolean = false,
    val speed: Float = 1.0f,
    val pitchSemitones: Float = 0.0f,
    val linkSpeedAndPitch: Boolean = false,
    val dspStateJson: String = "",
    val transitionMode: String = "gapless", // "gapless", "crossfade", "dj_filter", "fade_only"
    val fadeOnPlayPauseSeek: Boolean = true,
    val fadeDurationMs: Int = 350,
    val sleepFadeSec: Int = 15,
    val listenThresholdMode: String = "either", // "either", "seconds", "percent"
    val listenThresholdSeconds: Int = 30,
    val listenThresholdPercent: Int = 50
)

data class CompanionPreferences(
    val privateSession: Boolean = false,
    val onlineLookupEnabled: Boolean = false,
    val lyricsOnlineEnabled: Boolean = false,
    val scrobbleEnabled: Boolean = false,
    val scrobbleService: String = "listenbrainz",
    val scrobbleEndpoint: String = "",
    val libraryTabOrder: String = NavTab.DEFAULT_ORDER.joinToString(",") { it.id },
    val hiddenLibraryTabs: Set<String> = emptySet(),
    val sortByTab: Map<String, String> = emptyMap(),
    val lectureModeEnabled: Boolean = false,
    val autoMixEnabled: Boolean = false
)

data class SonoraSettings(
    val onboardingCompleted: Boolean = false,
    val advancedMode: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val particlesEnabled: Boolean = true,
    val tabOrder: List<NavTab> = NavTab.DEFAULT_ORDER,
    val visibleTabs: Set<String> = NavTab.DEFAULT_VISIBLE,
    val sortByList: Map<String, ListSortOption> = emptyMap(),
    val themeConfig: ThemeConfig = ThemeConfig(),
    val multiValueConfig: MultiValueConfig = MultiValueConfig(),
    val perOutputDspProfilesJson: String = "",
    val lyricsFolderTreeUri: String = "",
    val backupFolderTreeUri: String = "",
    val backupFolderPath: String = "",
    val autoBackupEnabled: Boolean = false,
    val autoBackupInterval: Int = 1,
    val autoBackupUnit: String = "days",
    val autoBackupKeepCount: Int = 5,
    val autoBackupCategoriesCsv: String = "",
    val lastBackupMs: Long = 0L,
    val lastBackupError: String = "",
    val homeTabId: String = NavTab.HOME.id,
    val preferLrcOverEmbedded: Boolean = true,
    val preferSyncedLyrics: Boolean = true,
    val playlistOrderIds: List<Long> = emptyList(),
    val playlistCoverUris: Map<Long, String> = emptyMap(),
    val playlistReorderUnlocked: Boolean = false,
    val hasSeenTour: Boolean = false,
    val scanSettings: ScanSettings = ScanSettings(),
    val audioPreferences: AudioPreferences = AudioPreferences(),
    val companion: CompanionPreferences = CompanionPreferences(),
    val songMetadataDisplay: SongMetadataDisplayConfig = SongMetadataDisplayConfig.Default,
    val nowPlayingInfoConfig: NowPlayingInfoConfig = NowPlayingInfoConfig.Default,
    val listFabConfig: ListFabConfig = ListFabConfig.Default,
    val customOrderUnlockedLists: Set<String> = emptySet(),
    val libraryViewMode: String = "list",
    val librarySortField: String = "title",
    // Task 1: Library refresh switches (both default on)
    val refreshOnStartup: Boolean = true,
    val refreshOnFileChange: Boolean = true,
    // Task 6: App font scale (80..140%, step 5%)
    val fontScalePercent: Int = 100,
    // Task 10: Realistic corner light bulb glow settings
    val glowEnabled: Boolean = true,
    val glowIntensity: Float = 0.85f,
    val glowSize: Float = 1.0f,
    val glowBreathing: Boolean = true,
    val glowWarmNightLight: Boolean = false,
    // Task 11: Smart mixes install/import tracking and daily reshuffle state
    val firstLaunchEpochMs: Long = 0L,
    val initialImportCutoffSec: Long = 0L,
    val mixReshuffleSeed: Int = 0,
    val mixReshuffleEpochDay: Long = 0L,
    // Task 7: Songs hidden from library (matched by audio fingerprint)
    val hiddenTrackFingerprints: Set<String> = emptySet(),
    // Part 1 Phase 3.2: Customizable song card swipe actions
    val swipeActions: SwipeActionsConfig = SwipeActionsConfig.Default,
    // Fixes & Features: customizable Now Playing bar, per-tab pinch density, Smart EQ preset, in-app updates
    val nowPlayingButtonsConfig: NowPlayingButtonsConfig = NowPlayingButtonsConfig.Default,
    val libraryDensityByTab: Map<String, LibraryDensityStep> = emptyMap(),
    val smartEqPresetEnabled: Boolean = false,
    val smartEqFallbackPresetId: String = "flat",
    val autoCheckUpdatesEnabled: Boolean = true,
    val lastUpdateCheckMs: Long = 0L,
    val skippedUpdateVersion: String = ""
) {
    fun densityForTab(tabId: String): LibraryDensityStep =
        libraryDensityByTab[tabId.uppercase()] ?: LibraryDensityStep.defaultForTab(tabId)
    fun effectiveHomeTab(): NavTab {
        val visible = visibleOrderedTabs()
        return visible.firstOrNull { it.id.equals(homeTabId, ignoreCase = true) } ?: visible.first()
    }
    fun sortOptionFor(listKey: String): ListSortOption {
        val raw = sortByList[listKey] ?: SortListKeys.defaultOptionFor(listKey)
        return SortListKeys.sanitizeOption(listKey, raw)
    }

    fun isCustomOrderUnlocked(listKey: String): Boolean = listKey in customOrderUnlockedLists

    fun visibleOrderedTabs(): List<NavTab> {
        val visible = tabOrder.filter { it.id in visibleTabs }
        return if (visible.size >= 2) visible else NavTab.DEFAULT_ORDER.filter { it.id in NavTab.DEFAULT_VISIBLE }
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_CONFIG_JSON = stringPreferencesKey("theme_config_json")
        val MULTI_VALUE_JSON = stringPreferencesKey("multi_value_config_json")
        val SONG_METADATA_CONFIG_JSON = stringPreferencesKey("song_metadata_config_json")
        val NOW_PLAYING_INFO_JSON = stringPreferencesKey("now_playing_info_config_json")
        val LIST_FAB_CONFIG_JSON = stringPreferencesKey("list_fab_config_json")
        val CUSTOM_ORDER_UNLOCKED_LISTS = stringSetPreferencesKey("custom_order_unlocked_lists")
        val PER_OUTPUT_DSP_JSON = stringPreferencesKey("per_output_dsp_profiles_json")
        val LYRICS_FOLDER_URI = stringPreferencesKey("lyrics_folder_tree_uri")
        val BACKUP_FOLDER_URI = stringPreferencesKey("backup_folder_tree_uri")
        val BACKUP_FOLDER_PATH = stringPreferencesKey("backup_folder_path")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val AUTO_BACKUP_INTERVAL = intPreferencesKey("auto_backup_interval")
        val AUTO_BACKUP_UNIT = stringPreferencesKey("auto_backup_unit")
        val AUTO_BACKUP_KEEP_COUNT = intPreferencesKey("auto_backup_keep_count")
        val AUTO_BACKUP_CATEGORIES_CSV = stringPreferencesKey("auto_backup_categories_csv")
        val LAST_BACKUP_MS = longPreferencesKey("last_backup_ms")
        val LAST_BACKUP_ERROR = stringPreferencesKey("last_backup_error")
        val PARTICLES_ENABLED = booleanPreferencesKey("particles_enabled")

        // Phase 5 Navigation tabs
        val NAV_TAB_ORDER = stringPreferencesKey("nav_tab_order")
        val NAV_VISIBLE_TABS = stringSetPreferencesKey("nav_visible_tabs")
        val HOME_TAB_ID = stringPreferencesKey("home_tab_id")
        val PREFER_LRC_OVER_EMBEDDED = booleanPreferencesKey("prefer_lrc_over_embedded")
        val PREFER_SYNCED_LYRICS = booleanPreferencesKey("prefer_synced_lyrics")
        val PLAYLIST_ORDER_IDS = stringPreferencesKey("playlist_order_ids")
        val PLAYLIST_COVER_URIS = stringPreferencesKey("playlist_cover_uris")
        val PLAYLIST_REORDER_UNLOCKED = booleanPreferencesKey("playlist_reorder_unlocked")
        val HAS_SEEN_TOUR = booleanPreferencesKey("has_seen_tour")

        // Phase 7 Per-list sorting ("listKey=field:asc;listKey2=field:desc")
        val SORT_BY_LIST = stringPreferencesKey("sort_by_list")

        // Phase 8 Folder & library filter settings
        val MUSIC_SOURCE_MODE = stringPreferencesKey("music_source_mode")
        val FOLDER_MODE = stringPreferencesKey("folder_mode")
        val SELECTED_FOLDERS = stringSetPreferencesKey("selected_folders")
        val INCLUDED_FOLDERS = stringSetPreferencesKey("included_folders")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val HIDE_RECORDINGS = booleanPreferencesKey("hide_recordings")
        val HIDE_SHORT_CLIPS = booleanPreferencesKey("hide_short_clips")
        val RESPECT_NOMEDIA = booleanPreferencesKey("respect_nomedia")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val MIN_FILE_SIZE_KB = intPreferencesKey("min_file_size_kb")
        val LAST_SCAN_MS = longPreferencesKey("last_scan_ms")

        // Playback preferences
        val GAPLESS = booleanPreferencesKey("audio_gapless")
        val RESUME_ON_RESTART = booleanPreferencesKey("audio_resume_on_restart")
        val HEADPHONE_BEHAVIOR = stringPreferencesKey("audio_headphone_behavior")
        val CROSSFADE_MS = intPreferencesKey("audio_crossfade_ms")
        val CROSSFADE_CURVE = stringPreferencesKey("audio_crossfade_curve")
        val REPLAYGAIN_MODE = stringPreferencesKey("audio_replaygain_mode")
        val RESAMPLER_QUALITY = stringPreferencesKey("audio_resampler_quality")
        val DITHER_ENABLED = booleanPreferencesKey("audio_dither_enabled")
        val DITHER_BITS = intPreferencesKey("audio_dither_bits")
        val USB_BIT_PERFECT = booleanPreferencesKey("audio_usb_bit_perfect")
        val SPEED = floatPreferencesKey("audio_speed")
        val PITCH_SEMI = floatPreferencesKey("audio_pitch_semi")
        val LINK_SPEED_PITCH = booleanPreferencesKey("audio_link_speed_pitch")
        val DSP_STATE_JSON = stringPreferencesKey("audio_dsp_state_json")
        val TRANSITION_MODE = stringPreferencesKey("audio_transition_mode")
        val FADE_ON_PLAY_PAUSE_SEEK = booleanPreferencesKey("audio_fade_on_play_pause_seek")
        val FADE_DURATION_MS = intPreferencesKey("audio_fade_duration_ms")
        val SLEEP_FADE_SEC = intPreferencesKey("audio_sleep_fade_sec")
        val LISTEN_THRESHOLD_MODE = stringPreferencesKey("listen_threshold_mode")
        val LISTEN_THRESHOLD_SECONDS = intPreferencesKey("listen_threshold_seconds")
        val LISTEN_THRESHOLD_PERCENT = intPreferencesKey("listen_threshold_percent")

        // Legacy view keys preserved for seamless upgrades
        val LIBRARY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val LIBRARY_SORT_FIELD = stringPreferencesKey("library_sort_field")
        val SORT_BY_TAB = stringPreferencesKey("sort_by_tab")
        val PRIVATE_SESSION = booleanPreferencesKey("private_session")
        val SCROBBLE_ENABLED = booleanPreferencesKey("scrobble_enabled")
        val SCROBBLE_SERVICE = stringPreferencesKey("scrobble_service")
        val SCROBBLE_ENDPOINT = stringPreferencesKey("scrobble_endpoint")
        val LECTURE_MODE = booleanPreferencesKey("lecture_mode")
        val AUTO_MIX = booleanPreferencesKey("auto_mix")

        // Task 1: Library refresh
        val REFRESH_ON_STARTUP = booleanPreferencesKey("refresh_on_startup")
        val REFRESH_ON_FILE_CHANGE = booleanPreferencesKey("refresh_on_file_change")

        // Task 6: Font scale
        val FONT_SCALE_PERCENT = intPreferencesKey("font_scale_percent")

        // Task 10: Light bulb glow
        val GLOW_ENABLED = booleanPreferencesKey("glow_enabled")
        val GLOW_INTENSITY = floatPreferencesKey("glow_intensity")
        val GLOW_SIZE = floatPreferencesKey("glow_size")
        val GLOW_BREATHING = booleanPreferencesKey("glow_breathing")
        val GLOW_WARM_NIGHT = booleanPreferencesKey("glow_warm_night")

        // Task 11: Smart mixes
        val FIRST_LAUNCH_EPOCH_MS = longPreferencesKey("first_launch_epoch_ms")
        val INITIAL_IMPORT_CUTOFF_SEC = longPreferencesKey("initial_import_cutoff_sec")
        val MIX_RESHUFFLE_SEED = intPreferencesKey("mix_reshuffle_seed")
        val MIX_RESHUFFLE_EPOCH_DAY = longPreferencesKey("mix_reshuffle_epoch_day")

        // Task 7: Hidden songs
        val HIDDEN_TRACK_FPS = stringSetPreferencesKey("hidden_track_fingerprints")
        // Part 1 Phase 2.4 & 3.2: Independent scan filters & swipe actions
        val SCAN_FILTER_JSON = stringPreferencesKey("scan_filter_config_json")
        val SWIPE_ACTIONS_JSON = stringPreferencesKey("swipe_actions_config_json")
        // Fixes & Features keys
        val NOW_PLAYING_BUTTONS_JSON = stringPreferencesKey("now_playing_buttons_config_json")
        val LIBRARY_DENSITY_BY_TAB_JSON = stringPreferencesKey("library_density_by_tab_json")
        val SMART_EQ_ENABLED = booleanPreferencesKey("smart_eq_preset_enabled")
        val SMART_EQ_FALLBACK_PRESET = stringPreferencesKey("smart_eq_fallback_preset_id")
        val AUTO_CHECK_UPDATES = booleanPreferencesKey("auto_check_updates_enabled")
        val LAST_UPDATE_CHECK_MS = longPreferencesKey("last_update_check_ms")
        val SKIPPED_UPDATE_VERSION = stringPreferencesKey("skipped_update_version")
    }

    val settingsFlow: Flow<SonoraSettings> = context.sonoraDataStore.data.map { prefs ->
        val themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE])
        val particles = prefs[Keys.PARTICLES_ENABLED] ?: true
        val tabOrder = NavTab.parseOrder(prefs[Keys.NAV_TAB_ORDER])
        val visibleTabs = NavTab.normalizeVisible(prefs[Keys.NAV_VISIBLE_TABS] ?: NavTab.DEFAULT_VISIBLE)
        val sortByList = decodeSortMap(prefs[Keys.SORT_BY_LIST])

        val rawThemeJson = prefs[Keys.THEME_CONFIG_JSON]
        val themeConfig = if (!rawThemeJson.isNullOrBlank()) {
            ThemeConfig.fromJson(rawThemeJson).copy(themeMode = themeMode, particlesEnabled = particles)
        } else {
            ThemeConfig(themeMode = themeMode, particlesEnabled = particles)
        }
        com.example.core.debug.SonoraTransitionProbe.logStyleLoaded(
            trackTransition = themeConfig.trackTransition,
            appReduceMotion = themeConfig.reduceMotion,
            source = "DataStore"
        )
        val multiValue = MultiValueConfig.fromJson(prefs[Keys.MULTI_VALUE_JSON])

        SonoraSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            advancedMode = false,
            themeMode = themeMode,
            particlesEnabled = particles,
            tabOrder = tabOrder,
            visibleTabs = visibleTabs,
            sortByList = sortByList,
            themeConfig = themeConfig,
            multiValueConfig = multiValue,
            perOutputDspProfilesJson = prefs[Keys.PER_OUTPUT_DSP_JSON] ?: "",
            lyricsFolderTreeUri = prefs[Keys.LYRICS_FOLDER_URI] ?: "",
            backupFolderTreeUri = prefs[Keys.BACKUP_FOLDER_URI] ?: "",
            backupFolderPath = prefs[Keys.BACKUP_FOLDER_PATH] ?: "",
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            autoBackupInterval = (prefs[Keys.AUTO_BACKUP_INTERVAL] ?: 1).coerceIn(1, 365),
            autoBackupUnit = prefs[Keys.AUTO_BACKUP_UNIT] ?: "days",
            autoBackupKeepCount = (prefs[Keys.AUTO_BACKUP_KEEP_COUNT] ?: 5).coerceIn(1, 50),
            autoBackupCategoriesCsv = prefs[Keys.AUTO_BACKUP_CATEGORIES_CSV] ?: "",
            lastBackupMs = prefs[Keys.LAST_BACKUP_MS] ?: 0L,
            lastBackupError = prefs[Keys.LAST_BACKUP_ERROR] ?: "",
            homeTabId = prefs[Keys.HOME_TAB_ID] ?: NavTab.HOME.id,
            preferLrcOverEmbedded = prefs[Keys.PREFER_LRC_OVER_EMBEDDED] ?: true,
            preferSyncedLyrics = prefs[Keys.PREFER_SYNCED_LYRICS] ?: true,
            playlistOrderIds = decodeLongList(prefs[Keys.PLAYLIST_ORDER_IDS]),
            playlistCoverUris = decodePlaylistCoverMap(prefs[Keys.PLAYLIST_COVER_URIS]),
            playlistReorderUnlocked = prefs[Keys.PLAYLIST_REORDER_UNLOCKED] ?: false,
            hasSeenTour = prefs[Keys.HAS_SEEN_TOUR] ?: false,
            scanSettings = readScanSettings(prefs),
            audioPreferences = readAudioPreferences(prefs),
            companion = readCompanionPreferences(prefs),
            songMetadataDisplay = SongMetadataDisplayConfig.fromJson(prefs[Keys.SONG_METADATA_CONFIG_JSON]),
            nowPlayingInfoConfig = NowPlayingInfoConfig.fromJson(prefs[Keys.NOW_PLAYING_INFO_JSON]),
            listFabConfig = ListFabConfig.fromJson(prefs[Keys.LIST_FAB_CONFIG_JSON]),
            customOrderUnlockedLists = prefs[Keys.CUSTOM_ORDER_UNLOCKED_LISTS] ?: emptySet(),
            libraryViewMode = prefs[Keys.LIBRARY_VIEW_MODE] ?: "list",
            librarySortField = prefs[Keys.LIBRARY_SORT_FIELD] ?: "title",
            refreshOnStartup = prefs[Keys.REFRESH_ON_STARTUP] ?: true,
            refreshOnFileChange = prefs[Keys.REFRESH_ON_FILE_CHANGE] ?: true,
            fontScalePercent = (prefs[Keys.FONT_SCALE_PERCENT] ?: 100).coerceIn(80, 140),
            glowEnabled = prefs[Keys.GLOW_ENABLED] ?: true,
            glowIntensity = (prefs[Keys.GLOW_INTENSITY] ?: 0.85f).coerceIn(0.2f, 1.4f),
            glowSize = (prefs[Keys.GLOW_SIZE] ?: 1.0f).coerceIn(0.6f, 1.6f),
            glowBreathing = prefs[Keys.GLOW_BREATHING] ?: true,
            glowWarmNightLight = prefs[Keys.GLOW_WARM_NIGHT] ?: false,
            firstLaunchEpochMs = prefs[Keys.FIRST_LAUNCH_EPOCH_MS] ?: 0L,
            initialImportCutoffSec = prefs[Keys.INITIAL_IMPORT_CUTOFF_SEC] ?: 0L,
            mixReshuffleSeed = prefs[Keys.MIX_RESHUFFLE_SEED] ?: 0,
            mixReshuffleEpochDay = prefs[Keys.MIX_RESHUFFLE_EPOCH_DAY] ?: 0L,
            hiddenTrackFingerprints = prefs[Keys.HIDDEN_TRACK_FPS] ?: emptySet(),
            swipeActions = SwipeActionsConfig.fromJson(prefs[Keys.SWIPE_ACTIONS_JSON]),
            nowPlayingButtonsConfig = NowPlayingButtonsConfig.fromJson(prefs[Keys.NOW_PLAYING_BUTTONS_JSON]),
            libraryDensityByTab = LibraryDensityStep.decodeMap(prefs[Keys.LIBRARY_DENSITY_BY_TAB_JSON]),
            smartEqPresetEnabled = prefs[Keys.SMART_EQ_ENABLED] ?: false,
            smartEqFallbackPresetId = prefs[Keys.SMART_EQ_FALLBACK_PRESET] ?: "flat",
            autoCheckUpdatesEnabled = prefs[Keys.AUTO_CHECK_UPDATES] ?: true,
            lastUpdateCheckMs = prefs[Keys.LAST_UPDATE_CHECK_MS] ?: 0L,
            skippedUpdateVersion = prefs[Keys.SKIPPED_UPDATE_VERSION] ?: ""
        )
    }

    private fun readScanSettings(prefs: Preferences): ScanSettings {
        val legacyIncluded = prefs[Keys.INCLUDED_FOLDERS] ?: emptySet()
        val legacyExcluded = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet()
        val rawMode = prefs[Keys.FOLDER_MODE]
        val mode = if (rawMode != null) {
            FolderFilterMode.fromId(rawMode)
        } else if (legacyIncluded.isNotEmpty()) {
            FolderFilterMode.INCLUSIVE
        } else {
            FolderFilterMode.EXCLUSIVE
        }
        val selected = prefs[Keys.SELECTED_FOLDERS]
            ?: if (mode == FolderFilterMode.INCLUSIVE) legacyIncluded else legacyExcluded

        val legacyMinDur = prefs[Keys.MIN_DURATION_SEC] ?: 15
        val legacyMinKb = prefs[Keys.MIN_FILE_SIZE_KB] ?: 64
        val legacyHideShort = prefs[Keys.HIDE_SHORT_CLIPS] ?: true
        val filterConfig = ScanFilterConfig.fromJson(
            raw = prefs[Keys.SCAN_FILTER_JSON],
            legacyMinDurationSec = if (legacyHideShort) legacyMinDur else 0,
            legacyMinSizeBytes = if (legacyHideShort && legacyMinKb > 0) legacyMinKb.toLong() * 1024L else 0L
        )
        return ScanSettings(
            musicSourceMode = MusicSourceMode.fromId(prefs[Keys.MUSIC_SOURCE_MODE]),
            folderMode = mode,
            selectedFolders = selected,
            includedFolders = if (mode == FolderFilterMode.INCLUSIVE) selected else emptySet(),
            excludedFolders = if (mode == FolderFilterMode.EXCLUSIVE) selected else emptySet(),
            hideRecordings = prefs[Keys.HIDE_RECORDINGS] ?: true,
            hideShortClips = filterConfig.ignoreShorterEnabled || filterConfig.ignoreSmallerEnabled,
            respectNoMedia = prefs[Keys.RESPECT_NOMEDIA] ?: true,
            minDurationSeconds = filterConfig.ignoreShorterSeconds,
            minFileSizeKb = filterConfig.ignoreSmallerKb,
            scanFilterConfig = filterConfig,
            lastScanEpochMs = prefs[Keys.LAST_SCAN_MS] ?: 0L
        )
    }

    private fun readAudioPreferences(prefs: Preferences): AudioPreferences = AudioPreferences(
        gaplessEnabled = prefs[Keys.GAPLESS] ?: true,
        resumeOnRestart = prefs[Keys.RESUME_ON_RESTART] ?: true,
        headphoneBehavior = HeadphoneBehavior.fromId(prefs[Keys.HEADPHONE_BEHAVIOR]),
        crossfadeMs = prefs[Keys.CROSSFADE_MS] ?: 0,
        crossfadeCurve = prefs[Keys.CROSSFADE_CURVE] ?: "equal_power",
        replayGainMode = prefs[Keys.REPLAYGAIN_MODE] ?: "smart",
        resamplerQuality = prefs[Keys.RESAMPLER_QUALITY] ?: "high",
        ditherEnabled = prefs[Keys.DITHER_ENABLED] ?: false,
        ditherBits = prefs[Keys.DITHER_BITS] ?: 16,
        usbBitPerfectEnabled = prefs[Keys.USB_BIT_PERFECT] ?: false,
        speed = prefs[Keys.SPEED] ?: 1.0f,
        pitchSemitones = prefs[Keys.PITCH_SEMI] ?: 0.0f,
        linkSpeedAndPitch = prefs[Keys.LINK_SPEED_PITCH] ?: false,
        dspStateJson = prefs[Keys.DSP_STATE_JSON] ?: "",
        transitionMode = prefs[Keys.TRANSITION_MODE] ?: if ((prefs[Keys.CROSSFADE_MS] ?: 0) > 0) "crossfade" else "gapless",
        fadeOnPlayPauseSeek = prefs[Keys.FADE_ON_PLAY_PAUSE_SEEK] ?: true,
        fadeDurationMs = (prefs[Keys.FADE_DURATION_MS] ?: 350).coerceIn(100, 2000),
        sleepFadeSec = (prefs[Keys.SLEEP_FADE_SEC] ?: 15).coerceIn(5, 60),
        listenThresholdMode = prefs[Keys.LISTEN_THRESHOLD_MODE] ?: "either",
        listenThresholdSeconds = (prefs[Keys.LISTEN_THRESHOLD_SECONDS] ?: 30).coerceIn(5, 300),
        listenThresholdPercent = (prefs[Keys.LISTEN_THRESHOLD_PERCENT] ?: 50).coerceIn(10, 100)
    )

    private fun readCompanionPreferences(prefs: Preferences): CompanionPreferences = CompanionPreferences(
        privateSession = prefs[Keys.PRIVATE_SESSION] ?: false,
        scrobbleEnabled = prefs[Keys.SCROBBLE_ENABLED] ?: false,
        scrobbleService = prefs[Keys.SCROBBLE_SERVICE] ?: "listenbrainz",
        scrobbleEndpoint = prefs[Keys.SCROBBLE_ENDPOINT] ?: "",
        sortByTab = emptyMap(),
        lectureModeEnabled = prefs[Keys.LECTURE_MODE] ?: false,
        autoMixEnabled = prefs[Keys.AUTO_MIX] ?: false
    )

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.sonoraDataStore.edit { it[Keys.ONBOARDING_DONE] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.sonoraDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setParticlesEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.PARTICLES_ENABLED] = enabled }
    }

    suspend fun saveNavTabs(order: List<NavTab>, visibleIds: Set<String>) {
        val cleanVisible = NavTab.normalizeVisible(visibleIds)
        val cleanOrder = (order.distinct() + NavTab.DEFAULT_ORDER.filterNot { it in order })
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.NAV_TAB_ORDER] = cleanOrder.joinToString(",") { it.id }
            prefs[Keys.NAV_VISIBLE_TABS] = cleanVisible
            val curHome = prefs[Keys.HOME_TAB_ID] ?: NavTab.HOME.id
            if (curHome !in cleanVisible) {
                prefs[Keys.HOME_TAB_ID] = cleanOrder.firstOrNull { it.id in cleanVisible }?.id ?: NavTab.HOME.id
            }
        }
    }

    suspend fun setHomeTabId(tabId: String) {
        val valid = NavTab.fromId(tabId)?.id ?: return
        context.sonoraDataStore.edit { prefs ->
            val visible = NavTab.normalizeVisible(prefs[Keys.NAV_VISIBLE_TABS] ?: NavTab.DEFAULT_VISIBLE)
            if (valid in visible) {
                prefs[Keys.HOME_TAB_ID] = valid
            }
        }
    }

    suspend fun setPreferLrcOverEmbedded(preferLrc: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.PREFER_LRC_OVER_EMBEDDED] = preferLrc
        }
    }

    suspend fun setPreferSyncedLyrics(preferSynced: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.PREFER_SYNCED_LYRICS] = preferSynced
        }
    }

    suspend fun setPlaylistOrderIds(ids: List<Long>) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.PLAYLIST_ORDER_IDS] = ids.distinct().joinToString(",")
        }
    }

    suspend fun setPlaylistCoverUri(playlistId: Long, uri: String?) {
        context.sonoraDataStore.edit { prefs ->
            val map = decodePlaylistCoverMap(prefs[Keys.PLAYLIST_COVER_URIS]).toMutableMap()
            if (uri.isNullOrBlank()) map.remove(playlistId) else map[playlistId] = uri
            prefs[Keys.PLAYLIST_COVER_URIS] = encodePlaylistCoverMap(map)
        }
    }

    suspend fun setPlaylistReorderUnlocked(unlocked: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.PLAYLIST_REORDER_UNLOCKED] = unlocked
        }
    }

    suspend fun setHasSeenTour(seen: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_TOUR] = seen
        }
    }

    suspend fun setSortForList(listKey: String, option: ListSortOption) {
        context.sonoraDataStore.edit { prefs ->
            val current = decodeSortMap(prefs[Keys.SORT_BY_LIST]).toMutableMap()
            current[listKey] = option
            prefs[Keys.SORT_BY_LIST] = encodeSortMap(current)
        }
    }

    suspend fun updateScanSettings(transform: (ScanSettings) -> ScanSettings) {
        context.sonoraDataStore.edit { prefs ->
            val updated = transform(readScanSettings(prefs))
            prefs[Keys.MUSIC_SOURCE_MODE] = updated.musicSourceMode.id
            prefs[Keys.FOLDER_MODE] = updated.folderMode.id
            prefs[Keys.SELECTED_FOLDERS] = updated.selectedFolders
            prefs[Keys.INCLUDED_FOLDERS] = updated.effectiveIncludedFolders()
            prefs[Keys.EXCLUDED_FOLDERS] = updated.effectiveExcludedFolders()
            prefs[Keys.HIDE_RECORDINGS] = updated.hideRecordings
            prefs[Keys.HIDE_SHORT_CLIPS] = updated.scanFilterConfig.ignoreShorterEnabled || updated.scanFilterConfig.ignoreSmallerEnabled
            prefs[Keys.RESPECT_NOMEDIA] = updated.respectNoMedia
            prefs[Keys.MIN_DURATION_SEC] = updated.scanFilterConfig.ignoreShorterSeconds
            prefs[Keys.MIN_FILE_SIZE_KB] = updated.scanFilterConfig.ignoreSmallerKb
            prefs[Keys.SCAN_FILTER_JSON] = updated.scanFilterConfig.toJson()
            prefs[Keys.LAST_SCAN_MS] = updated.lastScanEpochMs
        }
    }

    suspend fun setSwipeActions(config: SwipeActionsConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.SWIPE_ACTIONS_JSON] = config.toJson()
        }
    }

    suspend fun updateSwipeActions(transform: (SwipeActionsConfig) -> SwipeActionsConfig) {
        context.sonoraDataStore.edit { prefs ->
            val current = SwipeActionsConfig.fromJson(prefs[Keys.SWIPE_ACTIONS_JSON])
            prefs[Keys.SWIPE_ACTIONS_JSON] = transform(current).toJson()
        }
    }

    suspend fun updateAudioPreferences(transform: (AudioPreferences) -> AudioPreferences) {
        context.sonoraDataStore.edit { prefs ->
            val updated = transform(readAudioPreferences(prefs))
            prefs[Keys.GAPLESS] = updated.gaplessEnabled
            prefs[Keys.RESUME_ON_RESTART] = updated.resumeOnRestart
            prefs[Keys.HEADPHONE_BEHAVIOR] = updated.headphoneBehavior.id
            prefs[Keys.CROSSFADE_MS] = updated.crossfadeMs
            prefs[Keys.CROSSFADE_CURVE] = updated.crossfadeCurve
            prefs[Keys.REPLAYGAIN_MODE] = updated.replayGainMode
            prefs[Keys.RESAMPLER_QUALITY] = updated.resamplerQuality
            prefs[Keys.DITHER_ENABLED] = updated.ditherEnabled
            prefs[Keys.DITHER_BITS] = updated.ditherBits
            prefs[Keys.USB_BIT_PERFECT] = updated.usbBitPerfectEnabled
            prefs[Keys.SPEED] = updated.speed
            prefs[Keys.PITCH_SEMI] = updated.pitchSemitones
            prefs[Keys.LINK_SPEED_PITCH] = updated.linkSpeedAndPitch
            prefs[Keys.DSP_STATE_JSON] = updated.dspStateJson
            prefs[Keys.TRANSITION_MODE] = updated.transitionMode
            prefs[Keys.FADE_ON_PLAY_PAUSE_SEEK] = updated.fadeOnPlayPauseSeek
            prefs[Keys.FADE_DURATION_MS] = updated.fadeDurationMs.coerceIn(100, 2000)
            prefs[Keys.SLEEP_FADE_SEC] = updated.sleepFadeSec.coerceIn(5, 60)
            prefs[Keys.LISTEN_THRESHOLD_MODE] = updated.listenThresholdMode
            prefs[Keys.LISTEN_THRESHOLD_SECONDS] = updated.listenThresholdSeconds.coerceIn(5, 300)
            prefs[Keys.LISTEN_THRESHOLD_PERCENT] = updated.listenThresholdPercent.coerceIn(10, 100)
        }
    }

    suspend fun updateThemeConfig(transform: (ThemeConfig) -> ThemeConfig) {
        context.sonoraDataStore.edit { prefs ->
            val raw = prefs[Keys.THEME_CONFIG_JSON]
            val current = if (!raw.isNullOrBlank()) {
                ThemeConfig.fromJson(raw).copy(
                    themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
                    particlesEnabled = prefs[Keys.PARTICLES_ENABLED] ?: true
                )
            } else {
                ThemeConfig(
                    themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
                    particlesEnabled = prefs[Keys.PARTICLES_ENABLED] ?: true
                )
            }
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.id
            prefs[Keys.PARTICLES_ENABLED] = updated.particlesEnabled
            prefs[Keys.THEME_CONFIG_JSON] = updated.toJson()
        }
    }

    suspend fun updateMultiValueConfig(transform: (MultiValueConfig) -> MultiValueConfig) {
        context.sonoraDataStore.edit { prefs ->
            val current = MultiValueConfig.fromJson(prefs[Keys.MULTI_VALUE_JSON])
            prefs[Keys.MULTI_VALUE_JSON] = transform(current).toJson()
        }
    }

    suspend fun setSongMetadataDisplay(config: SongMetadataDisplayConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.SONG_METADATA_CONFIG_JSON] = config.toJson()
        }
    }

    suspend fun setNowPlayingInfoConfig(config: NowPlayingInfoConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.NOW_PLAYING_INFO_JSON] = config.toJson()
        }
    }

    suspend fun setListFabConfig(config: ListFabConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.LIST_FAB_CONFIG_JSON] = config.toJson()
        }
    }

    suspend fun setCustomOrderUnlocked(listKey: String, unlocked: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            val current = prefs[Keys.CUSTOM_ORDER_UNLOCKED_LISTS] ?: emptySet()
            prefs[Keys.CUSTOM_ORDER_UNLOCKED_LISTS] = if (unlocked) current + listKey else current - listKey
        }
    }

    suspend fun setPerOutputDspProfilesJson(json: String) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.PER_OUTPUT_DSP_JSON] = json
        }
    }

    suspend fun setLyricsFolderTreeUri(uri: String) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.LYRICS_FOLDER_URI] = uri
        }
    }

    suspend fun setBackupFolderTreeUri(uri: String) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.BACKUP_FOLDER_URI] = uri
        }
    }

    suspend fun setBackupFolderPath(path: String) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.BACKUP_FOLDER_PATH] = path
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun setAutoBackupSchedule(interval: Int, unit: String) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_INTERVAL] = interval.coerceIn(1, 365)
            prefs[Keys.AUTO_BACKUP_UNIT] = unit
        }
    }

    suspend fun setAutoBackupKeepCount(count: Int) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_KEEP_COUNT] = count.coerceIn(1, 50)
        }
    }

    suspend fun setAutoBackupCategoriesCsv(csv: String) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_CATEGORIES_CSV] = csv
        }
    }

    suspend fun setLastBackupMs(epochMs: Long) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_MS] = epochMs
            prefs[Keys.LAST_BACKUP_ERROR] = ""
        }
    }

    suspend fun setLastBackupError(error: String) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_ERROR] = error
        }
    }

    suspend fun updateCompanion(transform: (CompanionPreferences) -> CompanionPreferences) {
        context.sonoraDataStore.edit { prefs ->
            val updated = transform(readCompanionPreferences(prefs))
            prefs[Keys.PRIVATE_SESSION] = updated.privateSession
            prefs[Keys.SCROBBLE_ENABLED] = updated.scrobbleEnabled
            prefs[Keys.SCROBBLE_SERVICE] = updated.scrobbleService
            prefs[Keys.SCROBBLE_ENDPOINT] = updated.scrobbleEndpoint
            prefs[Keys.LECTURE_MODE] = updated.lectureModeEnabled
            prefs[Keys.AUTO_MIX] = updated.autoMixEnabled
        }
    }

    suspend fun setRefreshOnStartup(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.REFRESH_ON_STARTUP] = enabled }
    }

    suspend fun setRefreshOnFileChange(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.REFRESH_ON_FILE_CHANGE] = enabled }
    }

    suspend fun setFontScalePercent(percent: Int) {
        val snapped = ((percent.coerceIn(80, 140) + 2) / 5) * 5
        context.sonoraDataStore.edit { it[Keys.FONT_SCALE_PERCENT] = snapped.coerceIn(80, 140) }
    }

    suspend fun setGlowEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.GLOW_ENABLED] = enabled }
    }

    suspend fun setGlowIntensity(intensity: Float) {
        context.sonoraDataStore.edit { it[Keys.GLOW_INTENSITY] = intensity.coerceIn(0.2f, 1.4f) }
    }

    suspend fun setGlowSize(size: Float) {
        context.sonoraDataStore.edit { it[Keys.GLOW_SIZE] = size.coerceIn(0.6f, 1.6f) }
    }

    suspend fun setGlowBreathing(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.GLOW_BREATHING] = enabled }
    }

    suspend fun setGlowWarmNightLight(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.GLOW_WARM_NIGHT] = enabled }
    }

    suspend fun ensureFirstLaunchEpochMs(nowMs: Long = System.currentTimeMillis()) {
        context.sonoraDataStore.edit { prefs ->
            if ((prefs[Keys.FIRST_LAUNCH_EPOCH_MS] ?: 0L) <= 0L) {
                prefs[Keys.FIRST_LAUNCH_EPOCH_MS] = nowMs
            }
        }
    }

    suspend fun setFirstLaunchEpochMsIfUnset(epochMs: Long) {
        if (epochMs <= 0L) return
        context.sonoraDataStore.edit { prefs ->
            if ((prefs[Keys.FIRST_LAUNCH_EPOCH_MS] ?: 0L) <= 0L) {
                prefs[Keys.FIRST_LAUNCH_EPOCH_MS] = epochMs
            }
        }
    }

    suspend fun setInitialImportCutoffSecIfUnset(cutoffSec: Long) {
        if (cutoffSec <= 0L) return
        context.sonoraDataStore.edit { prefs ->
            if ((prefs[Keys.INITIAL_IMPORT_CUTOFF_SEC] ?: 0L) <= 0L) {
                prefs[Keys.INITIAL_IMPORT_CUTOFF_SEC] = cutoffSec
            }
        }
    }

    suspend fun bumpMixReshuffleSeed(epochDay: Long) {
        context.sonoraDataStore.edit { prefs ->
            val prevDay = prefs[Keys.MIX_RESHUFFLE_EPOCH_DAY] ?: 0L
            val prevSeed = if (prevDay == epochDay) prefs[Keys.MIX_RESHUFFLE_SEED] ?: 0 else 0
            prefs[Keys.MIX_RESHUFFLE_EPOCH_DAY] = epochDay
            prefs[Keys.MIX_RESHUFFLE_SEED] = prevSeed + 1
        }
    }

    suspend fun setNowPlayingButtonsConfig(config: NowPlayingButtonsConfig) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.NOW_PLAYING_BUTTONS_JSON] = config.toJson()
        }
    }

    suspend fun setLibraryDensityForTab(tabId: String, step: LibraryDensityStep) {
        val key = tabId.uppercase()
        context.sonoraDataStore.edit { prefs ->
            val map = LibraryDensityStep.decodeMap(prefs[Keys.LIBRARY_DENSITY_BY_TAB_JSON]).toMutableMap()
            map[key] = step
            prefs[Keys.LIBRARY_DENSITY_BY_TAB_JSON] = LibraryDensityStep.encodeMap(map)
        }
    }

    suspend fun setSmartEqPresetEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.SMART_EQ_ENABLED] = enabled }
    }

    suspend fun setSmartEqFallbackPresetId(presetId: String) {
        context.sonoraDataStore.edit { it[Keys.SMART_EQ_FALLBACK_PRESET] = presetId }
    }

    suspend fun setAutoCheckUpdatesEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.AUTO_CHECK_UPDATES] = enabled }
    }

    suspend fun setLastUpdateCheckMs(epochMs: Long) {
        context.sonoraDataStore.edit { it[Keys.LAST_UPDATE_CHECK_MS] = epochMs }
    }

    suspend fun setSkippedUpdateVersion(version: String) {
        context.sonoraDataStore.edit { it[Keys.SKIPPED_UPDATE_VERSION] = version }
    }

    suspend fun restoreAppSettings(
        refreshOnStartup: Boolean,
        refreshOnFileChange: Boolean,
        fontScalePercent: Int,
        glowEnabled: Boolean,
        glowIntensity: Float,
        glowSize: Float,
        glowBreathing: Boolean,
        glowWarmNightLight: Boolean,
        firstLaunchEpochMs: Long,
        initialImportCutoffSec: Long,
        mixReshuffleSeed: Int,
        mixReshuffleEpochDay: Long,
        hiddenTrackFingerprints: Set<String> = emptySet(),
        scanFilterConfigJson: String = "",
        swipeActionsConfigJson: String = "",
        nowPlayingButtonsConfigJson: String = "",
        libraryDensityByTabJson: String = "",
        smartEqPresetEnabled: Boolean = false,
        smartEqFallbackPresetId: String = "flat",
        autoCheckUpdatesEnabled: Boolean = true
    ) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.REFRESH_ON_STARTUP] = refreshOnStartup
            prefs[Keys.REFRESH_ON_FILE_CHANGE] = refreshOnFileChange
            prefs[Keys.FONT_SCALE_PERCENT] = fontScalePercent.coerceIn(80, 140)
            prefs[Keys.GLOW_ENABLED] = glowEnabled
            prefs[Keys.GLOW_INTENSITY] = glowIntensity.coerceIn(0.2f, 1.4f)
            prefs[Keys.GLOW_SIZE] = glowSize.coerceIn(0.6f, 1.6f)
            prefs[Keys.GLOW_BREATHING] = glowBreathing
            prefs[Keys.GLOW_WARM_NIGHT] = glowWarmNightLight
            if (firstLaunchEpochMs > 0L) prefs[Keys.FIRST_LAUNCH_EPOCH_MS] = firstLaunchEpochMs
            if (initialImportCutoffSec > 0L) prefs[Keys.INITIAL_IMPORT_CUTOFF_SEC] = initialImportCutoffSec
            prefs[Keys.MIX_RESHUFFLE_SEED] = mixReshuffleSeed
            prefs[Keys.MIX_RESHUFFLE_EPOCH_DAY] = mixReshuffleEpochDay
            prefs[Keys.HIDDEN_TRACK_FPS] = hiddenTrackFingerprints
            if (scanFilterConfigJson.isNotBlank()) {
                prefs[Keys.SCAN_FILTER_JSON] = scanFilterConfigJson
            }
            if (swipeActionsConfigJson.isNotBlank()) {
                prefs[Keys.SWIPE_ACTIONS_JSON] = swipeActionsConfigJson
            }
            if (nowPlayingButtonsConfigJson.isNotBlank()) {
                prefs[Keys.NOW_PLAYING_BUTTONS_JSON] = nowPlayingButtonsConfigJson
            }
            if (libraryDensityByTabJson.isNotBlank()) {
                prefs[Keys.LIBRARY_DENSITY_BY_TAB_JSON] = libraryDensityByTabJson
            }
            prefs[Keys.SMART_EQ_ENABLED] = smartEqPresetEnabled
            prefs[Keys.SMART_EQ_FALLBACK_PRESET] = smartEqFallbackPresetId.ifBlank { "flat" }
            prefs[Keys.AUTO_CHECK_UPDATES] = autoCheckUpdatesEnabled
        }
    }

    suspend fun hideTrackFingerprint(fingerprint: String) {
        if (fingerprint.isBlank()) return
        context.sonoraDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_TRACK_FPS] ?: emptySet()
            prefs[Keys.HIDDEN_TRACK_FPS] = current + fingerprint
        }
    }

    suspend fun unhideTrackFingerprint(fingerprint: String) {
        context.sonoraDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_TRACK_FPS] ?: emptySet()
            prefs[Keys.HIDDEN_TRACK_FPS] = current - fingerprint
        }
    }

    suspend fun clearHiddenTrackFingerprints() {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.HIDDEN_TRACK_FPS] = emptySet()
        }
    }

    suspend fun resetScanSettings() {
        context.sonoraDataStore.edit { prefs ->
            listOf(
                Keys.FOLDER_MODE, Keys.SELECTED_FOLDERS, Keys.INCLUDED_FOLDERS,
                Keys.EXCLUDED_FOLDERS, Keys.HIDE_RECORDINGS, Keys.HIDE_SHORT_CLIPS,
                Keys.RESPECT_NOMEDIA, Keys.MIN_DURATION_SEC, Keys.MIN_FILE_SIZE_KB
            ).forEach { prefs.remove(it) }
        }
    }

    companion object {
        internal fun encodeSortMap(map: Map<String, ListSortOption>): String =
            map.entries.joinToString(";") { (k, v) -> "$k=${v.encode()}" }

        internal fun decodeSortMap(raw: String?): Map<String, ListSortOption> {
            if (raw.isNullOrBlank()) return emptyMap()
            return raw.split(";")
                .mapNotNull { entry ->
                    val idx = entry.indexOf('=')
                    if (idx <= 0 || idx >= entry.lastIndex) return@mapNotNull null
                    val key = entry.substring(0, idx)
                    val value = entry.substring(idx + 1)
                    key to ListSortOption.decode(value, SortListKeys.defaultOptionFor(key))
                }
                .toMap()
        }

        internal fun decodeLongList(raw: String?): List<Long> =
            raw.orEmpty().split(",").mapNotNull { it.trim().toLongOrNull() }.distinct()

        internal fun encodePlaylistCoverMap(map: Map<Long, String>): String =
            map.entries.joinToString("\n") { (id, uri) -> "$id\t$uri" }

        internal fun decodePlaylistCoverMap(raw: String?): Map<Long, String> {
            if (raw.isNullOrBlank()) return emptyMap()
            return raw.lineSequence()
                .mapNotNull { line ->
                    val tab = line.indexOf('\t')
                    if (tab <= 0 || tab >= line.lastIndex) return@mapNotNull null
                    val id = line.substring(0, tab).toLongOrNull() ?: return@mapNotNull null
                    val uri = line.substring(tab + 1).takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    id to uri
                }
                .toMap()
        }
    }
}
