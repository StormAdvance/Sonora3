package com.example.core.companion

import android.content.Context
import android.os.Environment
import com.example.core.designsystem.ThemeConfig
import com.example.core.library.data.db.AlarmEntity
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.CanvasBoardEntity
import com.example.core.library.data.db.CanvasItemEntity
import com.example.core.library.data.db.EqPresetEntity
import com.example.core.library.data.db.ListCustomOrderEntity
import com.example.core.library.data.db.ListPlaybackMemoryEntity
import com.example.core.library.data.db.LyricsEntity
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.PlaybackQueueItemEntity
import com.example.core.library.data.db.PlaybackSnapshotEntity
import com.example.core.library.data.db.PlaylistEntity
import com.example.core.library.data.db.PlaylistFolderEntity
import com.example.core.library.data.db.PlaylistMetaEntity
import com.example.core.library.data.db.PlaylistTrackCrossRef
import com.example.core.library.data.db.RecentSearchEntity
import com.example.core.library.data.db.SavedAbLoopEntity
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.TagEditHistoryEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.TrackTagCrossRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Streaming ZIP backup & restore engine for Sonata.
 *
 * Excluded rebuildable caches / secrets / audio files:
 *  - tracks, tracks_fts, track_art_cache, track_artist_relations, track_genre_relations,
 *    track_loudness, scan_reports, scan_report_items, scrobble_queue (never exported)
 */
object BackupZipManager {
    const val FILE_PREFIX = "sonata-backup-"
    const val FILE_SUFFIX_ZIP = ".zip"
    const val LEGACY_PREFIX = "sonora-backup-"
    const val LEGACY_SUFFIX_JSON = ".json"
    const val MANIFEST_ENTRY = "manifest.json"
    const val MEDIA_PREFIX = "media/"
    const val ROOM_SCHEMA_VERSION = 8

    fun formatBackupFileName(timestampMs: Long = System.currentTimeMillis()): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd-HHmmss", Locale.US).format(Date(timestampMs))
        return "$FILE_PREFIX$stamp$FILE_SUFFIX_ZIP"
    }

    /** Rejects absolute paths, backslashes, and path-traversal segments (`..`). */
    fun isSafeZipEntryPath(entryName: String): Boolean {
        if (entryName.isBlank()) return false
        if (entryName.startsWith("/") || entryName.startsWith("\\")) return false
        if (entryName.contains('\\')) return false
        val parts = entryName.split('/')
        return parts.none { it == ".." || it.contains('\u0000') }
    }

    fun sha256Hex(bytes: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        val digest = md.digest(bytes)
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) sb.append(String.format(Locale.US, "%02x", b))
        return sb.toString()
    }

    fun defaultSonataRoot(): File =
        File(Environment.getExternalStorageDirectory(), "Sonata")

    fun defaultBackupsFolder(): File =
        File(defaultSonataRoot(), "Backups")

    /** Creates `Internal storage/Sonata/` and `Internal storage/Sonata/Backups/` when allowed. */
    fun ensureDefaultFolders(): Pair<File, File>? = runCatching {
        val root = defaultSonataRoot()
        val backups = defaultBackupsFolder()
        if (!root.exists() && !root.mkdirs()) return null
        if (!backups.exists() && !backups.mkdirs()) return null
        if (!backups.canWrite()) return null
        root to backups
    }.getOrNull()

    fun findLatestBackupInFolder(folder: File): File? {
        if (!folder.exists() || !folder.isDirectory) return null
        val files = folder.listFiles() ?: return null
        return files
            .filter { f ->
                f.isFile && (
                    (f.name.startsWith(FILE_PREFIX) && f.name.endsWith(FILE_SUFFIX_ZIP)) ||
                        (f.name.startsWith(LEGACY_PREFIX) && f.name.endsWith(LEGACY_SUFFIX_JSON))
                    )
            }
            .maxByOrNull { it.lastModified() }
    }

    fun readManifestFromZip(zipFile: File): BackupManifest? = runCatching {
        FileInputStream(zipFile).use { fis -> readManifestFromStream(fis) }
    }.getOrNull()

    fun readManifestFromStream(input: InputStream): BackupManifest? = runCatching {
        ZipInputStream(BufferedInputStream(input)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!isSafeZipEntryPath(entry.name)) return null
                if (entry.name == MANIFEST_ENTRY) {
                    val bytes = readBoundedBytes(zis, maxBytes = 2 * 1024 * 1024)
                    return parseManifest(JSONObject(bytes.toString(Charsets.UTF_8)))
                }
                entry = zis.nextEntry
            }
            null
        }
    }.getOrNull()

    suspend fun exportToZipFile(
        outputFile: File,
        database: SonoraDatabase,
        categories: Set<BackupCategory>,
        themeConfig: ThemeConfig,
        appSettings: BackupAppSettings?,
        appVersion: String = "1.0",
        isAuto: Boolean = false
    ): BackupManifest = withContext(Dispatchers.IO) {
        val selected = categories.ifEmpty { BackupCategory.ALL_SET }
        outputFile.parentFile?.mkdirs()
        val tempFile = File(outputFile.parentFile, "${outputFile.name}.tmp")
        if (tempFile.exists()) tempFile.delete()

        val checksums = LinkedHashMap<String, String>()
        val counts = LinkedHashMap<String, Int>()
        val mediaFiles = LinkedHashMap<String, File>() // zipPath -> localFile
        val now = System.currentTimeMillis()

        try {
            ZipOutputStream(BufferedOutputStream(FileOutputStream(tempFile))).use { zos ->
                fun writeJsonEntry(name: String, json: String, count: Int, category: BackupCategory) {
                    val bytes = json.toByteArray(Charsets.UTF_8)
                    checksums[name] = sha256Hex(bytes)
                    counts[category.id] = count
                    zos.putNextEntry(ZipEntry(name))
                    zos.write(bytes)
                    zos.closeEntry()
                }

                if (BackupCategory.APP_SETTINGS in selected) {
                    val obj = JSONObject().apply {
                        put("theme", JSONObject(themeConfig.toJson()))
                        if (appSettings != null) put("appSettings", appSettings.toJson())
                    }
                    writeJsonEntry(BackupCategory.APP_SETTINGS.entryFile, obj.toString(), 1, BackupCategory.APP_SETTINGS)
                }

                if (BackupCategory.STATS_HISTORY in selected) {
                    val events = database.phaseDao().getPlayEventsSnapshot()
                    val arr = JSONArray()
                    events.forEach { ev ->
                        arr.put(JSONObject().apply {
                            put("fp", ev.fingerprint)
                            put("title", ev.title)
                            put("artist", ev.artist)
                            put("album", ev.album)
                            put("genre", ev.genre)
                            put("fmt", ev.formatExtension)
                            put("dur", ev.durationPlayedMs)
                            put("at", ev.playedAtMs)
                        })
                    }
                    writeJsonEntry(BackupCategory.STATS_HISTORY.entryFile, arr.toString(), events.size, BackupCategory.STATS_HISTORY)
                }

                if (BackupCategory.RATINGS_FAVORITES in selected) {
                    val states = database.personalStateDao().observeAllStates().first()
                    val arr = JSONArray()
                    states.forEach { p ->
                        if (p.ratingHalfStars > 0 || p.isFavorite || p.playCount > 0 || p.skipCount > 0) {
                            arr.put(JSONObject().apply {
                                put("fp", p.fingerprint)
                                put("rating", p.ratingHalfStars)
                                put("fav", p.isFavorite)
                                put("plays", p.playCount)
                                put("skips", p.skipCount)
                                put("lastPos", p.lastPositionMs)
                                put("lastPlayedAt", p.lastPlayedAtMs ?: 0L)
                            })
                        }
                    }
                    writeJsonEntry(BackupCategory.RATINGS_FAVORITES.entryFile, arr.toString(), arr.length(), BackupCategory.RATINGS_FAVORITES)
                }

                if (BackupCategory.PLAYLISTS in selected) {
                    val playlists = database.phaseDao().getAllPlaylistsSnapshot()
                    val plTracks = database.phaseDao().getAllPlaylistTracksSnapshot().groupBy { it.playlistId }
                    val folders = database.phaseDao().observePlaylistFolders().first()
                    val metas = database.phaseDao().observePlaylistMeta().first()
                    val obj = JSONObject().apply {
                        put("folders", JSONArray().apply {
                            folders.forEach { f ->
                                put(JSONObject().apply {
                                    put("id", f.id)
                                    put("name", f.name)
                                    put("createdAtMs", f.createdAtMs)
                                })
                            }
                        })
                        put("playlists", JSONArray().apply {
                            val metaByPl = metas.associateBy { it.playlistId }
                            playlists.forEach { pl ->
                                val meta = metaByPl[pl.id]
                                var coverEntry: String? = null
                                meta?.coverUri?.takeIf { it.startsWith("/") }?.let { path ->
                                    val f = File(path)
                                    if (f.exists() && f.isFile && f.length() in 1..(15 * 1024 * 1024)) {
                                        val zipPath = "${MEDIA_PREFIX}pl_cover_${pl.id}_${f.name.replace(Regex("[^A-Za-z0-9._-]"), "_")}"
                                        mediaFiles[zipPath] = f
                                        coverEntry = zipPath
                                    }
                                }
                                put(JSONObject().apply {
                                    put("name", pl.name)
                                    put("desc", pl.description)
                                    put("smart", pl.isSmart)
                                    pl.smartRuleJson?.let { put("rule", it) }
                                    put("pinned", pl.isPinned)
                                    put("createdAtMs", pl.createdAtMs)
                                    put("updatedAtMs", pl.updatedAtMs)
                                    if (meta != null) {
                                        meta.folderId?.let { put("folderId", it) }
                                        meta.coverUri?.let { put("coverUri", it) }
                                        put("coverColorArgb", meta.coverColorArgb)
                                        put("sortMode", meta.sortMode)
                                        coverEntry?.let { put("coverZipEntry", it) }
                                    }
                                    put("tracks", JSONArray().apply {
                                        plTracks[pl.id].orEmpty().sortedBy { it.position }.forEach { put(it.fingerprint) }
                                    })
                                })
                            }
                        })
                    }
                    writeJsonEntry(BackupCategory.PLAYLISTS.entryFile, obj.toString(), playlists.size, BackupCategory.PLAYLISTS)
                }

                if (BackupCategory.TAGS_MOODS_NOTES in selected) {
                    val tags = database.tagAndMoodDao().observeTags().first()
                    val trackTags = database.phaseDao().getAllTrackTagsSnapshot()
                    val moods = database.tagAndMoodDao().observeMoods().first()
                    val trackMoods = database.phaseDao().getAllTrackMoodsSnapshot()
                    val notes = database.phaseDao().getAllNotesSnapshot()
                    val tagNameById = tags.associateBy({ it.id }, { it.name })
                    val moodNameById = moods.associateBy({ it.id }, { it.name })
                    val obj = JSONObject().apply {
                        put("tags", JSONArray().apply {
                            tags.forEach { t ->
                                put(JSONObject().apply {
                                    put("name", t.name)
                                    put("group", t.groupName)
                                    put("color", t.colorArgb)
                                })
                            }
                        })
                        put("trackTags", JSONArray().apply {
                            trackTags.forEach { ref ->
                                val name = tagNameById[ref.tagId] ?: return@forEach
                                put(JSONObject().apply { put("fp", ref.fingerprint); put("tag", name) })
                            }
                        })
                        put("moods", JSONArray().apply {
                            moods.forEach { m ->
                                put(JSONObject().apply {
                                    put("name", m.name)
                                    put("icon", m.iconKey)
                                    put("color", m.colorArgb)
                                    put("builtIn", m.isBuiltIn)
                                })
                            }
                        })
                        put("trackMoods", JSONArray().apply {
                            trackMoods.forEach { ref ->
                                val name = moodNameById[ref.moodId] ?: return@forEach
                                put(JSONObject().apply {
                                    put("fp", ref.fingerprint)
                                    put("mood", name)
                                    put("intensity", ref.intensity)
                                })
                            }
                        })
                        put("notes", JSONArray().apply {
                            notes.forEachIndexed { idx, n ->
                                var photoEntry: String? = null
                                n.photoUri?.takeIf { it.startsWith("/") }?.let { path ->
                                    val f = File(path)
                                    if (f.exists() && f.isFile && f.length() in 1..(15 * 1024 * 1024)) {
                                        val zipPath = "${MEDIA_PREFIX}note_${idx}_${f.name.replace(Regex("[^A-Za-z0-9._-]"), "_")}"
                                        mediaFiles[zipPath] = f
                                        photoEntry = zipPath
                                    }
                                }
                                put(JSONObject().apply {
                                    put("type", n.targetType)
                                    put("key", n.targetKey)
                                    put("body", n.body)
                                    n.timestampMs?.let { put("ts", it) }
                                    n.photoUri?.let { put("photoUri", it) }
                                    photoEntry?.let { put("photoZipEntry", it) }
                                    put("created", n.createdAtMs)
                                })
                            }
                        })
                    }
                    writeJsonEntry(
                        BackupCategory.TAGS_MOODS_NOTES.entryFile,
                        obj.toString(),
                        tags.size + moods.size + notes.size,
                        BackupCategory.TAGS_MOODS_NOTES
                    )
                }

                if (BackupCategory.CUSTOM_ORDERS_MEMORY in selected) {
                    val orders = database.v7FeaturesDao().observeAllCustomOrders().first()
                    val memories = database.v7FeaturesDao().observeAllListMemories().first()
                    val obj = JSONObject().apply {
                        put("orders", JSONArray().apply {
                            orders.forEach { co ->
                                put(JSONObject().apply {
                                    put("listKey", co.listKey)
                                    put("itemKey", co.itemKey)
                                    put("pos", co.position)
                                })
                            }
                        })
                        put("memories", JSONArray().apply {
                            memories.forEach { lm ->
                                put(JSONObject().apply {
                                    put("contextKey", lm.contextKey)
                                    put("fp", lm.songFingerprint)
                                    put("pos", lm.positionMs)
                                    put("updated", lm.updatedAtMs)
                                })
                            }
                        })
                    }
                    writeJsonEntry(
                        BackupCategory.CUSTOM_ORDERS_MEMORY.entryFile,
                        obj.toString(),
                        orders.size + memories.size,
                        BackupCategory.CUSTOM_ORDERS_MEMORY
                    )
                }

                if (BackupCategory.CANVAS in selected) {
                    val boards = database.canvasDao().getAllBoards()
                    val items = database.canvasDao().getAllItems()
                    val obj = JSONObject().apply {
                        put("boards", JSONArray().apply {
                            boards.forEach { b ->
                                put(JSONObject().apply {
                                    put("id", b.id)
                                    put("name", b.name)
                                    put("sortOrder", b.sortOrder)
                                    put("viewportX", b.viewportX.toDouble())
                                    put("viewportY", b.viewportY.toDouble())
                                    put("viewportZoom", b.viewportZoom.toDouble())
                                    put("createdAtMs", b.createdAtMs)
                                    put("updatedAtMs", b.updatedAtMs)
                                })
                            }
                        })
                        put("items", JSONArray().apply {
                            items.forEach { it ->
                                put(JSONObject().apply {
                                    put("id", it.id)
                                    put("boardId", it.boardId)
                                    put("itemType", it.itemType)
                                    put("stableRef", it.stableRef)
                                    put("title", it.title)
                                    put("subtitle", it.subtitle)
                                    put("posX", it.posX.toDouble())
                                    put("posY", it.posY.toDouble())
                                    put("widthDp", it.widthDp.toDouble())
                                    put("heightDp", it.heightDp.toDouble())
                                    put("sizePreset", it.sizePreset)
                                    it.colorArgb?.let { c -> put("colorArgb", c) }
                                    put("zIndex", it.zIndex)
                                    it.groupId?.let { g -> put("groupId", g) }
                                    put("noteText", it.noteText)
                                    it.artUri?.let { u -> put("artUri", u) }
                                    it.artFilePath?.let { p -> put("artFilePath", p) }
                                    it.artAlbumId?.let { a -> put("artAlbumId", a) }
                                    put("createdAtMs", it.createdAtMs)
                                    put("updatedAtMs", it.updatedAtMs)
                                })
                            }
                        })
                    }
                    writeJsonEntry(BackupCategory.CANVAS.entryFile, obj.toString(), boards.size + items.size, BackupCategory.CANVAS)
                }

                if (BackupCategory.LYRICS in selected) {
                    val lyrics = database.phaseDao().getAllLyricsSnapshot()
                    val arr = JSONArray()
                    lyrics.forEach { ly ->
                        arr.put(JSONObject().apply {
                            put("fp", ly.fingerprint)
                            put("lrc", ly.lrcContent)
                            put("trans", ly.translationContent)
                            put("trlit", ly.transliterationContent)
                            put("offset", ly.offsetMs)
                            put("rtl", ly.isRtl)
                        })
                    }
                    writeJsonEntry(BackupCategory.LYRICS.entryFile, arr.toString(), lyrics.size, BackupCategory.LYRICS)
                }

                if (BackupCategory.BOOKMARKS_LOOPS in selected) {
                    val bookmarks = database.phaseDao().getAllBookmarksSnapshot()
                    val loops = database.v7FeaturesDao().getAllAbLoopsSnapshot()
                    val obj = JSONObject().apply {
                        put("bookmarks", JSONArray().apply {
                            bookmarks.forEach { b ->
                                put(JSONObject().apply {
                                    put("fp", b.fingerprint)
                                    put("pos", b.positionMs)
                                    put("note", b.note)
                                    put("created", b.createdAtMs)
                                })
                            }
                        })
                        put("loops", JSONArray().apply {
                            loops.forEach { lp ->
                                put(JSONObject().apply {
                                    put("fp", lp.fingerprint)
                                    put("label", lp.label)
                                    put("startMs", lp.startMs)
                                    put("endMs", lp.endMs)
                                    put("speed", lp.speed.toDouble())
                                    put("created", lp.createdAtMs)
                                })
                            }
                        })
                    }
                    writeJsonEntry(
                        BackupCategory.BOOKMARKS_LOOPS.entryFile,
                        obj.toString(),
                        bookmarks.size + loops.size,
                        BackupCategory.BOOKMARKS_LOOPS
                    )
                }

                if (BackupCategory.OTHER in selected) {
                    val alarms = database.phaseDao().observeAlarms().first()
                    val eqPresets = database.phaseDao().getAllEqPresetsSnapshot()
                    val searches = database.phaseDao().observeRecentSearches().first()
                    val queueItems = database.queueDao().getQueueSnapshot()
                    val snapshot = database.queueDao().getSnapshot()
                    val tagHistory = database.phaseDao().observeTagEditHistory().first()
                    val states = database.personalStateDao().observeAllStates().first()
                    val obj = JSONObject().apply {
                        put("alarms", JSONArray().apply {
                            alarms.forEach { a ->
                                put(JSONObject().apply {
                                    put("label", a.label)
                                    put("hour", a.hour)
                                    put("minute", a.minute)
                                    a.playlistId?.let { put("playlistId", it) }
                                    put("enabled", a.enabled)
                                    put("gradualFadeSec", a.gradualFadeSec)
                                })
                            }
                        })
                        put("eqPresets", JSONArray().apply {
                            eqPresets.forEach { eq ->
                                put(JSONObject().apply {
                                    put("name", eq.name)
                                    put("json", eq.presetJson)
                                    put("assignType", eq.assignType)
                                    put("assignKey", eq.assignKey)
                                })
                            }
                        })
                        put("recentSearches", JSONArray().apply {
                            searches.forEach { s ->
                                put(JSONObject().apply {
                                    put("query", s.query)
                                    put("isSaved", s.isSaved)
                                    put("updatedAtMs", s.updatedAtMs)
                                })
                            }
                        })
                        put("perTrackAudio", JSONArray().apply {
                            states.forEach { p ->
                                if (p.perTrackSpeed != 1f || p.perTrackVolumeOffsetDb != 0f || p.trimStartMs > 0L || p.trimEndMs > 0L) {
                                    put(JSONObject().apply {
                                        put("fp", p.fingerprint)
                                        put("speed", p.perTrackSpeed.toDouble())
                                        put("volDb", p.perTrackVolumeOffsetDb.toDouble())
                                        put("trimStart", p.trimStartMs)
                                        put("trimEnd", p.trimEndMs)
                                    })
                                }
                            }
                        })
                        put("queueItems", JSONArray().apply {
                            queueItems.forEach { q ->
                                put(JSONObject().apply {
                                    put("position", q.position)
                                    put("instanceId", q.instanceId)
                                    put("trackId", q.trackId)
                                    put("contentUri", q.contentUri)
                                    put("fingerprint", q.fingerprint)
                                    put("title", q.title)
                                    put("artist", q.artist)
                                    put("album", q.album)
                                    put("albumId", q.albumId ?: -1L)
                                    put("filePath", q.filePath)
                                    put("formatExtension", q.formatExtension)
                                    put("durationMs", q.durationMs)
                                    q.sampleRateHz?.let { put("sampleRateHz", it) }
                                    q.bitrateKbps?.let { put("bitrateKbps", it) }
                                })
                            }
                        })
                        if (snapshot != null) {
                            put("queueSnapshot", JSONObject().apply {
                                put("currentQueueIndex", snapshot.currentQueueIndex)
                                put("positionMs", snapshot.positionMs)
                                put("shuffleMode", snapshot.shuffleMode)
                                put("repeatMode", snapshot.repeatMode)
                            })
                        }
                        put("tagEditHistory", JSONArray().apply {
                            tagHistory.forEach { h ->
                                put(JSONObject().apply {
                                    put("batchId", h.batchId)
                                    put("trackId", h.trackId)
                                    put("fingerprint", h.fingerprint)
                                    put("prevTitle", h.prevTitle)
                                    put("prevArtist", h.prevArtist)
                                    put("prevAlbumArtist", h.prevAlbumArtist)
                                    put("prevAlbum", h.prevAlbum)
                                    put("prevGenre", h.prevGenre)
                                    put("prevComposer", h.prevComposer)
                                    h.prevYear?.let { put("prevYear", it) }
                                    h.prevTrackNumber?.let { put("prevTrackNumber", it) }
                                    h.prevDiscNumber?.let { put("prevDiscNumber", it) }
                                    put("editedAtMs", h.editedAtMs)
                                })
                            }
                        })
                    }
                    val count = alarms.size + eqPresets.size + searches.size + queueItems.size + tagHistory.size
                    writeJsonEntry(BackupCategory.OTHER.entryFile, obj.toString(), count, BackupCategory.OTHER)
                }

                // Stream media files (cover art & note photos)
                for ((zipPath, file) in mediaFiles) {
                    if (!isSafeZipEntryPath(zipPath) || !file.exists()) continue
                    val md = MessageDigest.getInstance("SHA-256")
                    zos.putNextEntry(ZipEntry(zipPath))
                    FileInputStream(file).use { fis ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val r = fis.read(buf)
                            if (r <= 0) break
                            md.update(buf, 0, r)
                            zos.write(buf, 0, r)
                        }
                    }
                    zos.closeEntry()
                    val digest = md.digest()
                    val sb = StringBuilder(digest.size * 2)
                    for (b in digest) sb.append(String.format(Locale.US, "%02x", b))
                    checksums[zipPath] = sb.toString()
                }

                val manifest = BackupManifest(
                    formatVersion = 2,
                    app = "sonata",
                    appVersion = appVersion,
                    schemaVersion = ROOM_SCHEMA_VERSION,
                    createdAtMs = now,
                    isAuto = isAuto,
                    categories = selected.map { it.id },
                    counts = counts,
                    checksums = checksums
                )
                val manifestBytes = manifestToJson(manifest).toString(2).toByteArray(Charsets.UTF_8)
                zos.putNextEntry(ZipEntry(MANIFEST_ENTRY))
                zos.write(manifestBytes)
                zos.closeEntry()
            }

            // Verify temp ZIP before replacing destination
            val verified = verifyZipIntegrity(tempFile)
            if (!verified) {
                tempFile.delete()
                error("Backup archive verification failed")
            }
            if (outputFile.exists()) outputFile.delete()
            if (!tempFile.renameTo(outputFile)) {
                tempFile.copyTo(outputFile, overwrite = true)
                tempFile.delete()
            }
            readManifestFromZip(outputFile) ?: error("Manifest unreadable after write")
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    fun verifyZipIntegrity(zipFile: File): Boolean = runCatching {
        var manifest: BackupManifest? = null
        val actualHashes = HashMap<String, String>()
        ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!isSafeZipEntryPath(entry.name)) return false
                if (!entry.isDirectory) {
                    val md = MessageDigest.getInstance("SHA-256")
                    val buf = ByteArray(16 * 1024)
                    val capture = if (entry.name == MANIFEST_ENTRY) ByteArrayOutputStream() else null
                    while (true) {
                        val r = zis.read(buf)
                        if (r <= 0) break
                        md.update(buf, 0, r)
                        capture?.write(buf, 0, r)
                    }
                    if (capture != null) {
                        manifest = parseManifest(JSONObject(capture.toString("UTF-8")))
                    } else {
                        val digest = md.digest()
                        val sb = StringBuilder(digest.size * 2)
                        for (b in digest) sb.append(String.format(Locale.US, "%02x", b))
                        actualHashes[entry.name] = sb.toString()
                    }
                }
                entry = zis.nextEntry
            }
        }
        val m = manifest ?: return false
        for ((name, expected) in m.checksums) {
            if (actualHashes[name] != expected) return false
        }
        true
    }.getOrDefault(false)

    fun previewFile(file: File): BackupZipPreview? {
        if (!file.exists() || !file.isFile) return null
        if (file.name.endsWith(".json", ignoreCase = true)) {
            val raw = runCatching { file.readText(Charsets.UTF_8) }.getOrNull() ?: return null
            val legacy = BackupManager.preview(raw) ?: return null
            return BackupZipPreview(
                displayName = file.name,
                isLegacyJson = true,
                manifest = BackupManifest(
                    formatVersion = 1,
                    app = "sonata",
                    schemaVersion = legacy.schemaVersion,
                    createdAtMs = legacy.createdAtMs,
                    isAuto = false,
                    categories = BackupCategory.entries.map { it.id },
                    counts = mapOf(
                        BackupCategory.RATINGS_FAVORITES.id to legacy.ratingsCount,
                        BackupCategory.TAGS_MOODS_NOTES.id to (legacy.tagsCount + legacy.notesCount),
                        BackupCategory.PLAYLISTS.id to legacy.playlistsCount,
                        BackupCategory.LYRICS.id to legacy.lyricsCount,
                        BackupCategory.STATS_HISTORY.id to legacy.playEventsCount,
                        BackupCategory.BOOKMARKS_LOOPS.id to legacy.abLoopsCount,
                        BackupCategory.CUSTOM_ORDERS_MEMORY.id to (legacy.customOrdersCount + legacy.listMemoriesCount),
                        BackupCategory.OTHER.id to legacy.eqPresetsCount
                    )
                ),
                availableCategories = BackupCategory.ALL_SET
            )
        }
        val manifest = readManifestFromZip(file) ?: return null
        val cats = manifest.categories.mapNotNull { BackupCategory.fromId(it) }.toSet()
        if (cats.isEmpty()) return null
        return BackupZipPreview(
            displayName = file.name,
            isLegacyJson = false,
            manifest = manifest,
            availableCategories = cats
        )
    }

    suspend fun restoreFromZipFile(
        context: Context,
        zipFile: File,
        database: SonoraDatabase,
        categoriesToRestore: Set<BackupCategory>,
        mode: BackupRestoreMode,
        currentTheme: ThemeConfig,
        currentAppSettings: BackupAppSettings?,
        onApplySettings: (ThemeConfig?, BackupAppSettings?) -> Unit
    ): BackupRestoreResult = withContext(Dispatchers.IO) {
        if (!verifyZipIntegrity(zipFile)) {
            return@withContext BackupRestoreResult(
                success = false,
                mode = mode,
                restoredCategories = emptySet(),
                errorMessage = "Backup archive failed integrity or safety verification."
            )
        }
        val selected = categoriesToRestore.ifEmpty {
            return@withContext BackupRestoreResult(false, mode, emptySet(), errorMessage = "No categories selected.")
        }

        // Create safety rollback backup before modifying DB
        val safetyFile = File(context.cacheDir, "sonata_safety_rollback_${System.currentTimeMillis()}.zip")
        val safetyOk = runCatching {
            exportToZipFile(safetyFile, database, selected, currentTheme, currentAppSettings, isAuto = false)
            true
        }.getOrDefault(false)

        val entriesMap = HashMap<String, ByteArray>()
        val extractedMedia = HashMap<String, String>()
        val mediaOutDir = File(context.filesDir, "restored_backup_media").apply { mkdirs() }
        val mediaOutCanonical = mediaOutDir.canonicalPath

        try {
            ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!isSafeZipEntryPath(entry.name)) {
                        error("Unsafe path in backup archive: ${entry.name}")
                    }
                    if (!entry.isDirectory) {
                        if (entry.name.startsWith(MEDIA_PREFIX)) {
                            val cleanName = entry.name.removePrefix(MEDIA_PREFIX).replace(Regex("[^A-Za-z0-9._-]"), "_")
                            val dest = File(mediaOutDir, cleanName)
                            if (!dest.canonicalPath.startsWith(mediaOutCanonical)) {
                                error("Media extraction escaped destination directory")
                            }
                            FileOutputStream(dest).use { fos -> zis.copyTo(fos) }
                            extractedMedia[entry.name] = dest.absolutePath
                        } else if (entry.name != MANIFEST_ENTRY) {
                            entriesMap[entry.name] = readBoundedBytes(zis, maxBytes = 64 * 1024 * 1024)
                        }
                    }
                    entry = zis.nextEntry
                }
            }

            var totalCount = 0
            var restoredTheme: ThemeConfig? = null
            var restoredAppSettings: BackupAppSettings? = null

            if (BackupCategory.APP_SETTINGS in selected) {
                entriesMap[BackupCategory.APP_SETTINGS.entryFile]?.let { bytes ->
                    val obj = JSONObject(bytes.toString(Charsets.UTF_8))
                    restoredTheme = obj.optJSONObject("theme")?.let { ThemeConfig.fromJson(it.toString()) }
                    restoredAppSettings = BackupAppSettings.fromJson(obj.optJSONObject("appSettings"))
                    totalCount++
                }
            }

            if (BackupCategory.STATS_HISTORY in selected) {
                entriesMap[BackupCategory.STATS_HISTORY.entryFile]?.let { bytes ->
                    val arr = JSONArray(bytes.toString(Charsets.UTF_8))
                    if (mode == BackupRestoreMode.REPLACE) database.phaseDao().clearPlayEvents()
                    val existingKeys = if (mode == BackupRestoreMode.MERGE) {
                        database.phaseDao().getPlayEventsSnapshot()
                            .mapTo(HashSet()) { "${it.fingerprint}|${it.playedAtMs}" }
                    } else emptySet()
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val fp = item.optString("fp")
                        val at = item.optLong("at", 0L)
                        if (mode == BackupRestoreMode.MERGE && "$fp|$at" in existingKeys) continue
                        database.phaseDao().insertPlayEvent(
                            PlayEventEntity(
                                fingerprint = fp,
                                title = item.optString("title"),
                                artist = item.optString("artist"),
                                album = item.optString("album"),
                                genre = item.optString("genre"),
                                formatExtension = item.optString("fmt"),
                                durationPlayedMs = item.optLong("dur", 0L),
                                playedAtMs = if (at > 0L) at else System.currentTimeMillis()
                            )
                        )
                        totalCount++
                    }
                }
            }

            if (BackupCategory.RATINGS_FAVORITES in selected) {
                entriesMap[BackupCategory.RATINGS_FAVORITES.entryFile]?.let { bytes ->
                    val arr = JSONArray(bytes.toString(Charsets.UTF_8))
                    val existing = database.personalStateDao().observeAllStates().first().associateBy { it.fingerprint }
                    if (mode == BackupRestoreMode.REPLACE) {
                        existing.values.forEach { st ->
                            database.personalStateDao().upsert(st.copy(ratingHalfStars = 0, isFavorite = false))
                        }
                    }
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val fp = item.optString("fp")
                        if (fp.isBlank()) continue
                        val prev = existing[fp]
                        database.personalStateDao().upsert(
                            TrackPersonalStateEntity(
                                fingerprint = fp,
                                ratingHalfStars = item.optInt("rating", prev?.ratingHalfStars ?: 0),
                                isFavorite = item.optBoolean("fav", prev?.isFavorite ?: false),
                                playCount = maxOf(item.optInt("plays", 0), prev?.playCount ?: 0),
                                skipCount = maxOf(item.optInt("skips", 0), prev?.skipCount ?: 0),
                                lastPlayedAtMs = item.optLong("lastPlayedAt", 0L).takeIf { it > 0L } ?: prev?.lastPlayedAtMs,
                                lastPositionMs = item.optLong("lastPos", prev?.lastPositionMs ?: 0L),
                                perTrackSpeed = prev?.perTrackSpeed ?: 1f,
                                perTrackVolumeOffsetDb = prev?.perTrackVolumeOffsetDb ?: 0f,
                                trimStartMs = prev?.trimStartMs ?: 0L,
                                trimEndMs = prev?.trimEndMs ?: 0L
                            )
                        )
                        totalCount++
                    }
                }
            }

            if (BackupCategory.PLAYLISTS in selected) {
                entriesMap[BackupCategory.PLAYLISTS.entryFile]?.let { bytes ->
                    val obj = JSONObject(bytes.toString(Charsets.UTF_8))
                    if (mode == BackupRestoreMode.REPLACE) {
                        database.phaseDao().getAllPlaylistsSnapshot().forEach { pl ->
                            database.playlistDao().deletePlaylist(pl.id)
                        }
                    }
                    val folderIdMap = HashMap<Long, Long>()
                    val fArr = obj.optJSONArray("folders") ?: JSONArray()
                    val existingFolders = database.phaseDao().observePlaylistFolders().first()
                    for (i in 0 until fArr.length()) {
                        val f = fArr.optJSONObject(i) ?: continue
                        val oldId = f.optLong("id", 0L)
                        val name = f.optString("name").trim()
                        if (name.isBlank()) continue
                        val existing = existingFolders.firstOrNull { it.name.equals(name, ignoreCase = true) }
                        val newId = if (mode == BackupRestoreMode.MERGE && existing != null) {
                            existing.id
                        } else {
                            database.phaseDao().insertPlaylistFolder(
                                PlaylistFolderEntity(
                                    name = name,
                                    createdAtMs = f.optLong("createdAtMs", System.currentTimeMillis())
                                )
                            )
                        }
                        if (oldId > 0L) folderIdMap[oldId] = newId
                    }
                    val existingByName = database.phaseDao().getAllPlaylistsSnapshot()
                        .associateBy { it.name.trim().lowercase() }
                    val pArr = obj.optJSONArray("playlists") ?: JSONArray()
                    for (i in 0 until pArr.length()) {
                        val item = pArr.optJSONObject(i) ?: continue
                        val name = item.optString("name", "Imported").trim()
                        if (mode == BackupRestoreMode.MERGE && name.lowercase() in existingByName) continue
                        val plId = database.playlistDao().insertPlaylist(
                            PlaylistEntity(
                                name = name,
                                description = item.optString("desc", ""),
                                isSmart = item.optBoolean("smart", false),
                                smartRuleJson = if (item.has("rule")) item.optString("rule") else null,
                                isPinned = item.optBoolean("pinned", false),
                                createdAtMs = item.optLong("createdAtMs", System.currentTimeMillis()),
                                updatedAtMs = item.optLong("updatedAtMs", System.currentTimeMillis())
                            )
                        )
                        val refs = item.optJSONArray("tracks") ?: JSONArray()
                        val list = buildList {
                            for (j in 0 until refs.length()) {
                                val fp = refs.optString(j)
                                if (fp.isNotBlank()) add(PlaylistTrackCrossRef(plId, j, fp))
                            }
                        }
                        if (list.isNotEmpty()) database.phaseDao().insertPlaylistTracks(list)
                        val zipCover = item.optString("coverZipEntry").takeIf { it.isNotBlank() }
                        val coverUri = zipCover?.let { extractedMedia[it] }
                            ?: item.optString("coverUri").takeIf { it.isNotBlank() }
                        val mappedFolder = if (item.has("folderId")) folderIdMap[item.optLong("folderId")] else null
                        if (coverUri != null || mappedFolder != null || item.has("coverColorArgb") || item.has("sortMode")) {
                            database.phaseDao().upsertPlaylistMeta(
                                PlaylistMetaEntity(
                                    playlistId = plId,
                                    folderId = mappedFolder,
                                    coverUri = coverUri,
                                    coverColorArgb = item.optLong("coverColorArgb", 0xFFFF9B66),
                                    sortMode = item.optString("sortMode", "manual")
                                )
                            )
                        }
                        totalCount++
                    }
                }
            }

            if (BackupCategory.TAGS_MOODS_NOTES in selected) {
                entriesMap[BackupCategory.TAGS_MOODS_NOTES.entryFile]?.let { bytes ->
                    val obj = JSONObject(bytes.toString(Charsets.UTF_8))
                    val tArr = obj.optJSONArray("tags") ?: JSONArray()
                    val existingTags = database.tagAndMoodDao().observeTags().first().mapTo(HashSet()) { it.name.lowercase() }
                    for (i in 0 until tArr.length()) {
                        val item = tArr.optJSONObject(i) ?: continue
                        val name = item.optString("name").trim()
                        if (name.isEmpty() || (mode == BackupRestoreMode.MERGE && name.lowercase() in existingTags)) continue
                        database.tagAndMoodDao().insertTag(
                            TagEntity(name = name, groupName = item.optString("group", "General"), colorArgb = item.optLong("color", 0xFFFF9B66))
                        )
                        totalCount++
                    }
                    val tagIdByName = database.tagAndMoodDao().observeTags().first().associateBy({ it.name.lowercase() }, { it.id })
                    val ttArr = obj.optJSONArray("trackTags") ?: JSONArray()
                    for (i in 0 until ttArr.length()) {
                        val item = ttArr.optJSONObject(i) ?: continue
                        val fp = item.optString("fp")
                        val tagId = tagIdByName[item.optString("tag").lowercase()] ?: continue
                        if (fp.isNotBlank()) database.phaseDao().insertTrackTag(TrackTagCrossRef(fp, tagId))
                    }
                    val mArr = obj.optJSONArray("moods") ?: JSONArray()
                    val existingMoods = database.tagAndMoodDao().observeMoods().first().mapTo(HashSet()) { it.name.lowercase() }
                    for (i in 0 until mArr.length()) {
                        val item = mArr.optJSONObject(i) ?: continue
                        val name = item.optString("name").trim()
                        if (name.isEmpty() || name.lowercase() in existingMoods) continue
                        database.phaseDao().insertMood(
                            MoodEntity(
                                name = name,
                                iconKey = item.optString("icon", "bolt"),
                                colorArgb = item.optLong("color", 0xFFFF9B66),
                                isBuiltIn = item.optBoolean("builtIn", false)
                            )
                        )
                        totalCount++
                    }
                    val moodIdByName = database.tagAndMoodDao().observeMoods().first().associateBy({ it.name.lowercase() }, { it.id })
                    val tmArr = obj.optJSONArray("trackMoods") ?: JSONArray()
                    for (i in 0 until tmArr.length()) {
                        val item = tmArr.optJSONObject(i) ?: continue
                        val fp = item.optString("fp")
                        val moodId = moodIdByName[item.optString("mood").lowercase()] ?: continue
                        if (fp.isNotBlank()) database.phaseDao().upsertTrackMood(TrackMoodCrossRef(fp, moodId, item.optInt("intensity", 75)))
                    }
                    val existingNotes = database.phaseDao().getAllNotesSnapshot()
                        .mapTo(HashSet()) { "${it.targetType}|${it.targetKey}|${it.body}|${it.createdAtMs}" }
                    val nArr = obj.optJSONArray("notes") ?: JSONArray()
                    for (i in 0 until nArr.length()) {
                        val item = nArr.optJSONObject(i) ?: continue
                        val type = item.optString("type", "track")
                        val key = item.optString("key")
                        val body = item.optString("body")
                        val created = item.optLong("created", System.currentTimeMillis())
                        if (mode == BackupRestoreMode.MERGE && "$type|$key|$body|$created" in existingNotes) continue
                        val zipPhoto = item.optString("photoZipEntry").takeIf { it.isNotBlank() }
                        val photoUri = zipPhoto?.let { extractedMedia[it] } ?: item.optString("photoUri").takeIf { it.isNotBlank() }
                        database.phaseDao().insertNote(
                            NoteEntity(
                                targetType = type,
                                targetKey = key,
                                body = body,
                                timestampMs = if (item.has("ts")) item.optLong("ts") else null,
                                createdAtMs = created,
                                photoUri = photoUri
                            )
                        )
                        totalCount++
                    }
                }
            }

            if (BackupCategory.CUSTOM_ORDERS_MEMORY in selected) {
                entriesMap[BackupCategory.CUSTOM_ORDERS_MEMORY.entryFile]?.let { bytes ->
                    val obj = JSONObject(bytes.toString(Charsets.UTF_8))
                    val oArr = obj.optJSONArray("orders") ?: JSONArray()
                    val orders = buildList {
                        for (i in 0 until oArr.length()) {
                            val item = oArr.optJSONObject(i) ?: continue
                            val lk = item.optString("listKey")
                            val ik = item.optString("itemKey")
                            if (lk.isNotBlank() && ik.isNotBlank()) {
                                add(ListCustomOrderEntity(lk, ik, item.optInt("pos", i)))
                            }
                        }
                    }
                    if (orders.isNotEmpty()) {
                        database.v7FeaturesDao().upsertCustomOrder(orders)
                        totalCount += orders.size
                    }
                    val mArr = obj.optJSONArray("memories") ?: JSONArray()
                    for (i in 0 until mArr.length()) {
                        val item = mArr.optJSONObject(i) ?: continue
                        val ck = item.optString("contextKey")
                        val fp = item.optString("fp")
                        if (ck.isNotBlank() && fp.isNotBlank()) {
                            database.v7FeaturesDao().upsertListMemory(
                                ListPlaybackMemoryEntity(ck, fp, item.optLong("pos", 0L), item.optLong("updated", System.currentTimeMillis()))
                            )
                            totalCount++
                        }
                    }
                }
            }

            if (BackupCategory.CANVAS in selected) {
                entriesMap[BackupCategory.CANVAS.entryFile]?.let { bytes ->
                    val obj = JSONObject(bytes.toString(Charsets.UTF_8))
                    val bArr = obj.optJSONArray("boards") ?: JSONArray()
                    val iArr = obj.optJSONArray("items") ?: JSONArray()
                    val boards = buildList {
                        for (i in 0 until bArr.length()) {
                            val b = bArr.optJSONObject(i) ?: continue
                            add(
                                CanvasBoardEntity(
                                    id = if (mode == BackupRestoreMode.REPLACE) b.optLong("id", 0L) else 0L,
                                    name = b.optString("name", "Imported Board"),
                                    sortOrder = b.optInt("sortOrder", i),
                                    viewportX = b.optDouble("viewportX", 0.0).toFloat(),
                                    viewportY = b.optDouble("viewportY", 0.0).toFloat(),
                                    viewportZoom = b.optDouble("viewportZoom", 1.0).toFloat().coerceIn(0.25f, 3f),
                                    createdAtMs = b.optLong("createdAtMs", System.currentTimeMillis()),
                                    updatedAtMs = b.optLong("updatedAtMs", System.currentTimeMillis())
                                )
                            )
                        }
                    }
                    val items = buildList {
                        for (i in 0 until iArr.length()) {
                            val it = iArr.optJSONObject(i) ?: continue
                            add(
                                CanvasItemEntity(
                                    id = if (mode == BackupRestoreMode.REPLACE) it.optLong("id", 0L) else 0L,
                                    boardId = it.optLong("boardId", 0L),
                                    itemType = it.optString("itemType", "note"),
                                    stableRef = it.optString("stableRef"),
                                    title = it.optString("title"),
                                    subtitle = it.optString("subtitle"),
                                    posX = it.optDouble("posX", 0.0).toFloat(),
                                    posY = it.optDouble("posY", 0.0).toFloat(),
                                    widthDp = it.optDouble("widthDp", 184.0).toFloat(),
                                    heightDp = it.optDouble("heightDp", 112.0).toFloat(),
                                    sizePreset = it.optString("sizePreset", "M"),
                                    colorArgb = if (it.has("colorArgb")) it.optLong("colorArgb") else null,
                                    zIndex = it.optInt("zIndex", 0),
                                    groupId = if (it.has("groupId")) it.optLong("groupId") else null,
                                    noteText = it.optString("noteText"),
                                    artUri = it.optString("artUri").takeIf { s -> s.isNotBlank() },
                                    artFilePath = it.optString("artFilePath").takeIf { s -> s.isNotBlank() },
                                    artAlbumId = if (it.has("artAlbumId")) it.optLong("artAlbumId") else null,
                                    createdAtMs = it.optLong("createdAtMs", System.currentTimeMillis()),
                                    updatedAtMs = it.optLong("updatedAtMs", System.currentTimeMillis())
                                )
                            )
                        }
                    }
                    if (mode == BackupRestoreMode.REPLACE) {
                        database.canvasDao().replaceAll(boards, items)
                    } else {
                        val oldIds = ArrayList<Long>()
                        for (i in 0 until bArr.length()) oldIds.add(bArr.optJSONObject(i)?.optLong("id", 0L) ?: 0L)
                        val existingBoards = database.canvasDao().getAllBoards()
                        val boardIdMap = HashMap<Long, Long>()
                        boards.forEachIndexed { idx, b ->
                            val existing = existingBoards.firstOrNull { it.name.equals(b.name, ignoreCase = true) }
                            val newId = existing?.id ?: database.canvasDao().insertBoard(b)
                            if (idx in oldIds.indices) boardIdMap[oldIds[idx]] = newId
                        }
                        val existingItems = database.canvasDao().getAllItems()
                            .mapTo(HashSet()) { "${it.boardId}|${it.itemType}|${it.stableRef}|${it.title}" }
                        val mappedItems = items.mapNotNull { it ->
                            val targetBoard = boardIdMap[it.boardId] ?: return@mapNotNull null
                            if ("$targetBoard|${it.itemType}|${it.stableRef}|${it.title}" in existingItems) return@mapNotNull null
                            it.copy(boardId = targetBoard, groupId = null)
                        }
                        if (mappedItems.isNotEmpty()) database.canvasDao().insertItems(mappedItems)
                    }
                    totalCount += boards.size + items.size
                }
            }

            if (BackupCategory.LYRICS in selected) {
                entriesMap[BackupCategory.LYRICS.entryFile]?.let { bytes ->
                    val arr = JSONArray(bytes.toString(Charsets.UTF_8))
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i) ?: continue
                        val fp = item.optString("fp")
                        if (fp.isBlank()) continue
                        database.phaseDao().upsertLyrics(
                            LyricsEntity(
                                fingerprint = fp,
                                lrcContent = item.optString("lrc"),
                                translationContent = item.optString("trans"),
                                transliterationContent = item.optString("trlit"),
                                offsetMs = item.optLong("offset", 0L),
                                isRtl = item.optBoolean("rtl", false)
                            )
                        )
                        totalCount++
                    }
                }
            }

            if (BackupCategory.BOOKMARKS_LOOPS in selected) {
                entriesMap[BackupCategory.BOOKMARKS_LOOPS.entryFile]?.let { bytes ->
                    val obj = JSONObject(bytes.toString(Charsets.UTF_8))
                    val existingBm = database.phaseDao().getAllBookmarksSnapshot()
                        .mapTo(HashSet()) { "${it.fingerprint}|${it.positionMs}|${it.note}" }
                    val bmArr = obj.optJSONArray("bookmarks") ?: JSONArray()
                    for (i in 0 until bmArr.length()) {
                        val item = bmArr.optJSONObject(i) ?: continue
                        val fp = item.optString("fp")
                        val pos = item.optLong("pos", 0L)
                        val note = item.optString("note", "Bookmark")
                        if (fp.isBlank() || (mode == BackupRestoreMode.MERGE && "$fp|$pos|$note" in existingBm)) continue
                        database.phaseDao().insertBookmark(BookmarkEntity(fingerprint = fp, positionMs = pos, note = note, createdAtMs = item.optLong("created", System.currentTimeMillis())))
                        totalCount++
                    }
                    val existingLp = database.v7FeaturesDao().getAllAbLoopsSnapshot()
                        .mapTo(HashSet()) { "${it.fingerprint}|${it.startMs}|${it.endMs}" }
                    val lpArr = obj.optJSONArray("loops") ?: JSONArray()
                    for (i in 0 until lpArr.length()) {
                        val item = lpArr.optJSONObject(i) ?: continue
                        val fp = item.optString("fp")
                        val s = item.optLong("startMs", 0L)
                        val e = item.optLong("endMs", 0L)
                        if (fp.isBlank() || (mode == BackupRestoreMode.MERGE && "$fp|$s|$e" in existingLp)) continue
                        database.v7FeaturesDao().insertAbLoop(
                            SavedAbLoopEntity(
                                fingerprint = fp,
                                label = item.optString("label", "Loop"),
                                startMs = s,
                                endMs = e,
                                speed = item.optDouble("speed", 1.0).toFloat().coerceIn(0.25f, 3f),
                                createdAtMs = item.optLong("created", System.currentTimeMillis())
                            )
                        )
                        totalCount++
                    }
                }
            }

            if (BackupCategory.OTHER in selected) {
                entriesMap[BackupCategory.OTHER.entryFile]?.let { bytes ->
                    val obj = JSONObject(bytes.toString(Charsets.UTF_8))
                    val eqArr = obj.optJSONArray("eqPresets") ?: JSONArray()
                    for (i in 0 until eqArr.length()) {
                        val eq = eqArr.optJSONObject(i) ?: continue
                        database.phaseDao().upsertEqPreset(
                            EqPresetEntity(
                                name = eq.optString("name", "Preset"),
                                presetJson = eq.optString("json", "{}"),
                                assignType = eq.optString("assignType", "none"),
                                assignKey = eq.optString("assignKey", "")
                            )
                        )
                        totalCount++
                    }
                    val sArr = obj.optJSONArray("recentSearches") ?: JSONArray()
                    for (i in 0 until sArr.length()) {
                        val s = sArr.optJSONObject(i) ?: continue
                        val q = s.optString("query")
                        if (q.isNotBlank()) {
                            database.phaseDao().upsertRecentSearch(
                                RecentSearchEntity(
                                    query = q,
                                    isSaved = s.optBoolean("isSaved", false),
                                    updatedAtMs = s.optLong("updatedAtMs", System.currentTimeMillis())
                                )
                            )
                        }
                    }
                    val aArr = obj.optJSONArray("alarms") ?: JSONArray()
                    val existingAlarms = database.phaseDao().observeAlarms().first()
                        .mapTo(HashSet()) { "${it.label}|${it.hour}|${it.minute}|${it.playlistId ?: -1L}" }
                    for (i in 0 until aArr.length()) {
                        val a = aArr.optJSONObject(i) ?: continue
                        val label = a.optString("label", "Alarm")
                        val h = a.optInt("hour", 7)
                        val m = a.optInt("minute", 0)
                        val playlistId = if (a.has("playlistId")) a.optLong("playlistId").takeIf { it > 0L } else null
                        if (mode == BackupRestoreMode.MERGE && "$label|$h|$m|${playlistId ?: -1L}" in existingAlarms) continue
                        database.phaseDao().upsertAlarm(
                            AlarmEntity(
                                label = label,
                                hour = h,
                                minute = m,
                                playlistId = playlistId,
                                enabled = a.optBoolean("enabled", false),
                                gradualFadeSec = a.optInt("gradualFadeSec", 30)
                            )
                        )
                        totalCount++
                    }
                    val ptArr = obj.optJSONArray("perTrackAudio") ?: JSONArray()
                    val existingStates = database.personalStateDao().observeAllStates().first().associateBy { it.fingerprint }
                    for (i in 0 until ptArr.length()) {
                        val pt = ptArr.optJSONObject(i) ?: continue
                        val fp = pt.optString("fp")
                        if (fp.isBlank()) continue
                        val prev = existingStates[fp] ?: TrackPersonalStateEntity(fingerprint = fp)
                        database.personalStateDao().upsert(
                            prev.copy(
                                perTrackSpeed = pt.optDouble("speed", 1.0).toFloat(),
                                perTrackVolumeOffsetDb = pt.optDouble("volDb", 0.0).toFloat(),
                                trimStartMs = pt.optLong("trimStart", 0L),
                                trimEndMs = pt.optLong("trimEnd", 0L)
                            )
                        )
                    }
                    val qArr = obj.optJSONArray("queueItems") ?: JSONArray()
                    if (qArr.length() > 0 && mode == BackupRestoreMode.REPLACE) {
                        val qItems = buildList {
                            for (i in 0 until qArr.length()) {
                                val q = qArr.optJSONObject(i) ?: continue
                                add(
                                    PlaybackQueueItemEntity(
                                        position = q.optInt("position", i),
                                        instanceId = q.optLong("instanceId", i.toLong()),
                                        trackId = q.optLong("trackId", 0L),
                                        contentUri = q.optString("contentUri"),
                                        fingerprint = q.optString("fingerprint"),
                                        title = q.optString("title"),
                                        artist = q.optString("artist"),
                                        album = q.optString("album"),
                                        albumId = q.optLong("albumId", -1L).takeIf { it >= 0L },
                                        filePath = q.optString("filePath"),
                                        formatExtension = q.optString("formatExtension"),
                                        durationMs = q.optLong("durationMs", 0L),
                                        sampleRateHz = if (q.has("sampleRateHz")) q.optInt("sampleRateHz") else null,
                                        bitrateKbps = if (q.has("bitrateKbps")) q.optInt("bitrateKbps") else null
                                    )
                                )
                            }
                        }
                        val snap = obj.optJSONObject("queueSnapshot")?.let { sn ->
                            PlaybackSnapshotEntity(
                                id = 1,
                                currentQueueIndex = sn.optInt("currentQueueIndex", 0),
                                positionMs = sn.optLong("positionMs", 0L),
                                shuffleMode = sn.optString("shuffleMode", "off"),
                                repeatMode = sn.optString("repeatMode", "off")
                            )
                        } ?: PlaybackSnapshotEntity()
                        database.queueDao().replaceQueue(qItems)
                        database.queueDao().saveSnapshot(snap)
                        totalCount += qItems.size
                    }
                    val hArr = obj.optJSONArray("tagEditHistory") ?: JSONArray()
                    if (hArr.length() > 0) {
                        val existingHistory = database.phaseDao().observeTagEditHistory().first()
                            .mapTo(HashSet()) { "${it.batchId}|${it.trackId}|${it.editedAtMs}" }
                        val toInsert = buildList {
                            for (i in 0 until hArr.length()) {
                                val h = hArr.optJSONObject(i) ?: continue
                                val batchId = h.optLong("batchId", 0L)
                                val trackId = h.optLong("trackId", 0L)
                                val editedAtMs = h.optLong("editedAtMs", System.currentTimeMillis())
                                if (mode == BackupRestoreMode.MERGE && "$batchId|$trackId|$editedAtMs" in existingHistory) continue
                                add(
                                    TagEditHistoryEntity(
                                        batchId = batchId,
                                        trackId = trackId,
                                        fingerprint = h.optString("fingerprint"),
                                        prevTitle = h.optString("prevTitle"),
                                        prevArtist = h.optString("prevArtist"),
                                        prevAlbumArtist = h.optString("prevAlbumArtist"),
                                        prevAlbum = h.optString("prevAlbum"),
                                        prevGenre = h.optString("prevGenre"),
                                        prevComposer = h.optString("prevComposer"),
                                        prevYear = if (h.has("prevYear")) h.optInt("prevYear") else null,
                                        prevTrackNumber = if (h.has("prevTrackNumber")) h.optInt("prevTrackNumber") else null,
                                        prevDiscNumber = if (h.has("prevDiscNumber")) h.optInt("prevDiscNumber") else null,
                                        editedAtMs = editedAtMs
                                    )
                                )
                            }
                        }
                        if (toInsert.isNotEmpty()) {
                            database.phaseDao().insertTagEditHistory(toInsert)
                            totalCount += toInsert.size
                        }
                    }
                }
            }

            if (BackupCategory.APP_SETTINGS in selected && (restoredTheme != null || restoredAppSettings != null)) {
                onApplySettings(restoredTheme, restoredAppSettings)
            }
            safetyFile.delete()
            BackupRestoreResult(
                success = true,
                mode = mode,
                restoredCategories = selected,
                totalItemsRestored = totalCount
            )
        } catch (t: Throwable) {
            var rolledBack = false
            if (safetyOk && safetyFile.exists()) {
                rolledBack = runCatching {
                    restoreFromZipFile(
                        context = context,
                        zipFile = safetyFile,
                        database = database,
                        categoriesToRestore = selected,
                        mode = BackupRestoreMode.REPLACE,
                        currentTheme = currentTheme,
                        currentAppSettings = currentAppSettings,
                        onApplySettings = onApplySettings
                    ).success
                }.getOrDefault(false)
            }
            safetyFile.delete()
            BackupRestoreResult(
                success = false,
                mode = mode,
                restoredCategories = emptySet(),
                rolledBack = rolledBack,
                errorMessage = t.message ?: "Restore failed"
            )
        }
    }

    private fun manifestToJson(m: BackupManifest): JSONObject = JSONObject().apply {
        put("formatVersion", m.formatVersion)
        put("app", m.app)
        put("appVersion", m.appVersion)
        put("schemaVersion", m.schemaVersion)
        put("createdAtMs", m.createdAtMs)
        put("isAuto", m.isAuto)
        put("categories", JSONArray(m.categories))
        put("counts", JSONObject().apply { m.counts.forEach { (k, v) -> put(k, v) } })
        put("checksums", JSONObject().apply { m.checksums.forEach { (k, v) -> put(k, v) } })
    }

    private fun parseManifest(o: JSONObject): BackupManifest? {
        val app = o.optString("app")
        if (!app.equals("sonata", ignoreCase = true) && !app.equals("sonora", ignoreCase = true)) return null
        val catsArr = o.optJSONArray("categories") ?: JSONArray()
        val cats = buildList { for (i in 0 until catsArr.length()) catsArr.optString(i).takeIf { it.isNotBlank() }?.let(::add) }
        val countsObj = o.optJSONObject("counts") ?: JSONObject()
        val counts = buildMap { countsObj.keys().forEach { k -> put(k, countsObj.optInt(k, 0)) } }
        val hashesObj = o.optJSONObject("checksums") ?: JSONObject()
        val hashes = buildMap { hashesObj.keys().forEach { k -> put(k, hashesObj.optString(k, "")) } }
        return BackupManifest(
            formatVersion = o.optInt("formatVersion", 2),
            app = app,
            appVersion = o.optString("appVersion", "1.0"),
            schemaVersion = o.optInt("schemaVersion", ROOM_SCHEMA_VERSION),
            createdAtMs = o.optLong("createdAtMs", 0L),
            isAuto = o.optBoolean("isAuto", false),
            categories = cats,
            counts = counts,
            checksums = hashes
        )
    }

    private fun readBoundedBytes(input: InputStream, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val r = input.read(buf)
            if (r <= 0) break
            total += r
            if (total > maxBytes) error("Backup entry exceeds safe size limit")
            out.write(buf, 0, r)
        }
        return out.toByteArray()
    }
}
