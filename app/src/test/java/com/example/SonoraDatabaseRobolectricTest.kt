package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.library.data.db.ScanChangeType
import com.example.core.library.data.db.ScanReportEntity
import com.example.core.library.data.db.ScanReportItemEntity
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.search.TextNormalizer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SonoraDatabaseRobolectricTest {

    private lateinit var db: SonoraDatabase

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = SonoraDatabase.buildInMemory(context)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `fts4 searches accent-folded track titles accurately`() = runTest {
        val track = TrackEntity(
            contentUri = "content://media/external/audio/media/42",
            mediaStoreId = 42L,
            displayName = "Café Nocturne.flac",
            title = "Café Nocturne",
            artist = "René Clément",
            albumArtist = "René Clément",
            album = "Soirée",
            albumId = 1L,
            genre = "Jazz",
            composer = "",
            year = 1978,
            trackNumber = 1,
            discNumber = 1,
            durationMs = 240_000L,
            sizeBytes = 12_000_000L,
            mimeType = "audio/flac",
            formatExtension = "flac",
            bitrateKbps = 900,
            sampleRateHz = 44100,
            bitDepth = 16,
            folderPath = "Music/Jazz",
            folderName = "Jazz",
            filePath = "/Music/Jazz/Café Nocturne.flac",
            dateAddedEpochSec = 1000L,
            lastModifiedMs = 1000L,
            fingerprint = "fp_cafe_42",
            normalizedSearchText = TextNormalizer.normalize("Café Nocturne René Clément Soirée")
        )

        db.trackDao().upsertTracks(listOf(track))
        // User searches without accents
        val hits = db.trackDao().searchFts(TextNormalizer.toFtsQuery("cafe rene"))
        assertEquals(1, hits.size)
        assertEquals("Café Nocturne", hits.first().title)
    }

    @Test
    fun `personal state and scan report persist atomically`() = runTest {
        db.personalStateDao().upsert(
            TrackPersonalStateEntity(
                fingerprint = "fp_keep",
                ratingHalfStars = 9,
                isFavorite = true,
                playCount = 14
            )
        )
        val saved = db.personalStateDao().observeState("fp_keep").first()
        assertEquals(9, saved?.ratingHalfStars)
        assertTrue(saved?.isFavorite == true)

        val reportId = db.scanReportDao().saveReportWithItems(
            report = ScanReportEntity(
                startedAtMs = 1L,
                finishedAtMs = 2L,
                totalIndexed = 3,
                addedCount = 2,
                changedCount = 0,
                movedCount = 1,
                missingCount = 0,
                unreadableCount = 0,
                skippedThresholdCount = 0,
                skippedNoMediaCount = 0
            ),
            items = listOf(
                ScanReportItemEntity(
                    reportId = 0L,
                    changeType = ScanChangeType.MOVED.value,
                    title = "Track A",
                    path = "/Music/A.flac",
                    detail = "Preserved"
                )
            )
        )
        val items = db.scanReportDao().observeItemsForReport(reportId).first()
        assertEquals(1, items.size)
        assertEquals("Track A", items.first().title)
    }
}
