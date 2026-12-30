package com.example.core.library.scanner

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.core.library.data.db.TrackArtCacheEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.ui.AlbumArtResolver
import com.example.core.ui.ArtworkDiskCache
import com.example.core.ui.ExtractedPaletteInts
import com.example.di.WorkerEntryPoint
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Background WorkManager job that builds a 256px WebP thumbnail, a 1080px WebP cover,
 * and Room-persisted Palette colors for every active song.
 *
 * - Processes priority tracks (queue + currently visible songs) first.
 * - Uses bounded parallel decoding and batched Room writes for fast indexing without UI jank.
 * - Reuses Palette swatches ONLY when a track's decoded artwork pixel hash matches exactly.
 * - Skips tracks whose cached lastModifiedMs + sizeBytes already match and whose files exist.
 * - Cleans up cache rows & WebP files for removed/missing songs.
 */
class ArtworkCacheWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val db = runCatching {
            EntryPointAccessors.fromApplication(applicationContext, WorkerEntryPoint::class.java)
                .database()
        }.getOrNull() ?: return@withContext Result.failure()

        try {
            val trackDao = db.trackDao()
            val artDao = db.artCacheDao()

            // Remove DB entries for songs no longer active.
            artDao.deleteMissingTracks()

            val activeTracks = trackDao.getActiveTracksSnapshot()
            val existingById = artDao.getAllSnapshot().associateBy { it.trackId }

            // Reorder so queue & visible songs are processed first.
            val priorityIds = inputData.getLongArray(KEY_PRIORITY_IDS)?.toList().orEmpty()
            val orderedTracks = orderTracksByPriority(activeTracks, priorityIds)

            // Build work list containing only new or changed tracks (or missing files).
            val toProcess = orderedTracks.filter { track ->
                val cached = existingById[track.id] ?: return@filter true
                if (!cached.matchesFile(track.lastModifiedMs, track.sizeBytes)) return@filter true
                if (!cached.hasArt) return@filter false
                val thumbExists = cached.thumbPath.isNotBlank() && File(cached.thumbPath).exists()
                val coverExists = cached.coverPath.isNotBlank() && File(cached.coverPath).exists()
                !(thumbExists && coverExists)
            }

            val total = toProcess.size
            val processed = AtomicInteger(0)

            if (total > 0) {
                setProgress(
                    workDataOf(
                        KEY_PROCESSED to 0,
                        KEY_TOTAL to total,
                        KEY_ACTIVE to true
                    )
                )
            }

            val parallelism = (Runtime.getRuntime().availableProcessors() / 2).coerceIn(2, 4)
            val semaphore = Semaphore(parallelism)
            val paletteByHash = ConcurrentHashMap<Long, ExtractedPaletteInts>()

            val batchSize = 16
            for (chunk in toProcess.chunked(batchSize)) {
                if (isStopped) break
                val batchEntries = coroutineScope {
                    chunk.map { track ->
                        async(Dispatchers.IO) {
                            semaphore.withPermit {
                                if (isStopped) return@withPermit null
                                val oldEntry = existingById[track.id]
                                val bitmap = AlbumArtResolver.loadBitmapDirect(
                                    context = applicationContext,
                                    contentUri = track.contentUri,
                                    filePath = track.filePath,
                                    albumId = track.albumId,
                                    maxSizePx = ArtworkDiskCache.COVER_MAX_PX,
                                    skipThumbnailCache = true
                                )
                                val now = System.currentTimeMillis()
                                if (bitmap == null) {
                                    oldEntry?.let { ArtworkDiskCache.deletePaths(it.thumbPath, it.coverPath) }
                                    TrackArtCacheEntity(
                                        trackId = track.id,
                                        lastModifiedMs = track.lastModifiedMs,
                                        sizeBytes = track.sizeBytes,
                                        hasArt = false,
                                        thumbPath = "",
                                        coverPath = "",
                                        updatedAtMs = now
                                    )
                                } else {
                                    try {
                                        val written = ArtworkDiskCache.writeThumbAndCover(
                                            context = applicationContext,
                                            trackId = track.id,
                                            lastModifiedMs = track.lastModifiedMs,
                                            sizeBytes = track.sizeBytes,
                                            source = bitmap
                                        )
                                        if (written != null) {
                                            val (thumbPath, coverPath) = written
                                            if (oldEntry != null && (oldEntry.thumbPath != thumbPath || oldEntry.coverPath != coverPath)) {
                                                ArtworkDiskCache.deletePaths(oldEntry.thumbPath, oldEntry.coverPath)
                                            }
                                            val paletteBmp = ArtworkDiskCache.scaleToMaxPx(bitmap, 128)
                                            val contentHash = fastBitmapContentHash(paletteBmp)
                                            val pal = paletteByHash.getOrPut(contentHash) {
                                                ArtworkDiskCache.extractPaletteInts(paletteBmp)
                                            }
                                            if (paletteBmp !== bitmap) {
                                                runCatching { if (!paletteBmp.isRecycled) paletteBmp.recycle() }
                                            }
                                            TrackArtCacheEntity(
                                                trackId = track.id,
                                                lastModifiedMs = track.lastModifiedMs,
                                                sizeBytes = track.sizeBytes,
                                                hasArt = true,
                                                thumbPath = thumbPath,
                                                coverPath = coverPath,
                                                dominantArgb = pal.dominantArgb,
                                                vibrantArgb = pal.vibrantArgb,
                                                lightVibrantArgb = pal.lightVibrantArgb,
                                                darkVibrantArgb = pal.darkVibrantArgb,
                                                mutedArgb = pal.mutedArgb,
                                                darkMutedArgb = pal.darkMutedArgb,
                                                lightMutedArgb = pal.lightMutedArgb,
                                                updatedAtMs = now
                                            )
                                        } else {
                                            TrackArtCacheEntity(
                                                trackId = track.id,
                                                lastModifiedMs = track.lastModifiedMs,
                                                sizeBytes = track.sizeBytes,
                                                hasArt = false,
                                                thumbPath = "",
                                                coverPath = "",
                                                updatedAtMs = now
                                            )
                                        }
                                    } finally {
                                        runCatching { if (!bitmap.isRecycled) bitmap.recycle() }
                                    }
                                }
                            }
                        }
                    }.awaitAll().filterNotNull()
                }

                if (batchEntries.isNotEmpty()) {
                    artDao.upsertAll(batchEntries)
                    val done = processed.addAndGet(batchEntries.size)
                    setProgress(
                        workDataOf(
                            KEY_PROCESSED to done,
                            KEY_TOTAL to total,
                            KEY_ACTIVE to (done < total)
                        )
                    )
                }
            }

            // Recompute final valid paths and sweep orphaned WebP files.
            if (!isStopped) {
                val finalPaths = artDao.getAllSnapshot()
                    .filter { it.hasArt }
                    .flatMap { listOf(it.thumbPath, it.coverPath) }
                    .filter { it.isNotBlank() }
                    .toSet()
                ArtworkDiskCache.cleanupOrphanedFiles(applicationContext, finalPaths)
            }

            val finalProcessed = processed.get()
            Result.success(
                workDataOf(
                    KEY_PROCESSED to finalProcessed,
                    KEY_TOTAL to total,
                    KEY_ACTIVE to false
                )
            )
        } catch (e: Exception) {
            Result.retry()
        }
    }

    private fun fastBitmapContentHash(bmp: android.graphics.Bitmap): Long {
        val w = bmp.width
        val h = bmp.height
        if (w <= 0 || h <= 0) return 0L
        var hash = -3750763034362895579L // FNV-1a 64-bit offset basis
        val stepX = (w / 12).coerceAtLeast(1)
        val stepY = (h / 12).coerceAtLeast(1)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                hash = (hash xor bmp.getPixel(x, y).toLong()) * 1099511628211L
                x += stepX
            }
            y += stepY
        }
        hash = (hash xor ((w.toLong() shl 16) or h.toLong())) * 1099511628211L
        return hash
    }

    companion object {
        const val UNIQUE_WORK_NAME = "sonora_artwork_cache_builder"
        const val KEY_PRIORITY_IDS = "priority_track_ids"
        const val KEY_PROCESSED = "processed"
        const val KEY_TOTAL = "total"
        const val KEY_ACTIVE = "active"

        /**
         * Places tracks whose IDs are in [priorityIds] first (preserving priority order),
         * followed by the remaining tracks.
         */
        fun orderTracksByPriority(
            tracks: List<TrackEntity>,
            priorityIds: List<Long>
        ): List<TrackEntity> {
            if (priorityIds.isEmpty()) return tracks
            val byId = tracks.associateBy { it.id }
            val result = ArrayList<TrackEntity>(tracks.size)
            val seen = HashSet<Long>(priorityIds.size * 2)
            for (id in priorityIds) {
                val t = byId[id] ?: continue
                if (seen.add(id)) result.add(t)
            }
            for (t in tracks) {
                if (seen.add(t.id)) result.add(t)
            }
            return result
        }

        fun enqueue(
            context: Context,
            priorityTrackIds: LongArray = longArrayOf(),
            replace: Boolean = false
        ) {
            val request = OneTimeWorkRequestBuilder<ArtworkCacheWorker>()
                .setInputData(workDataOf(KEY_PRIORITY_IDS to priorityTrackIds))
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                request
            )
        }
    }
}
