package com.example

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.core.companion.BackupManager
import com.example.core.designsystem.ThemeConfig
import com.example.core.library.data.db.ListCustomOrderEntity
import com.example.core.library.data.db.ListPlaybackMemoryEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.SavedAbLoopEntity
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.SonoraV7Migrations
import com.example.core.library.data.db.TrackPersonalStateEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SonoraMigration6To7AndBackupTest {

    @Test
    fun `MIGRATION_6_7 preserves existing notes and creates all v7 tables and columns`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_migration_6_7.db"
        context.deleteDatabase(dbName)

        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(6) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `notes` (" +
                                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                                "`targetType` TEXT NOT NULL, " +
                                "`targetKey` TEXT NOT NULL, " +
                                "`body` TEXT NOT NULL, " +
                                "`timestampMs` INTEGER, " +
                                "`createdAtMs` INTEGER NOT NULL)"
                        )
                        db.execSQL(
                            "INSERT INTO `notes` (targetType, targetKey, body, timestampMs, createdAtMs) " +
                                "VALUES ('track', 'fp_existing', 'Keep me', 12000, 1700000000000)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        val db = helper.writableDatabase
        SonoraV7Migrations.MIGRATION_6_7.migrate(db)

        // Existing note row preserved and new photoUri column defaults to null.
        db.query("SELECT targetKey, body, photoUri FROM notes WHERE targetKey = 'fp_existing'").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("fp_existing", cursor.getString(0))
            assertEquals("Keep me", cursor.getString(1))
            assertTrue(cursor.isNull(2))
        }

        // Insert into all three new tables.
        db.execSQL(
            "INSERT INTO list_playback_memory (contextKey, songFingerprint, positionMs, updatedAtMs) " +
                "VALUES ('songs', 'fp_existing', 45000, 1700000001000)"
        )
        db.execSQL(
            "INSERT INTO saved_ab_loops (fingerprint, label, startMs, endMs, speed, createdAtMs) " +
                "VALUES ('fp_existing', 'Solo', 10000, 25000, 0.75, 1700000002000)"
        )
        db.execSQL(
            "INSERT INTO list_custom_order (listKey, itemKey, position) " +
                "VALUES ('album:Test', 'fp_existing', 0)"
        )

        db.query("SELECT COUNT(*) FROM list_playback_memory").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(1, c.getInt(0))
        }
        db.query("SELECT speed FROM saved_ab_loops WHERE label = 'Solo'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals(0.75f, c.getFloat(0), 0.001f)
        }
        db.query("SELECT itemKey FROM list_custom_order WHERE listKey = 'album:Test'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("fp_existing", c.getString(0))
        }

        helper.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `BackupManager v3 round-trips notes photoUri, trim points, loops, orders, and list memory`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceDb = SonoraDatabase.buildInMemory(context)
        val destDb = SonoraDatabase.buildInMemory(context)
        try {
            sourceDb.personalStateDao().upsert(
                TrackPersonalStateEntity(
                    fingerprint = "fp_1",
                    ratingHalfStars = 9,
                    isFavorite = true,
                    playCount = 12,
                    lastPlayedAtMs = 1_700_000_000_000L,
                    trimStartMs = 3_000L,
                    trimEndMs = 180_000L
                )
            )
            sourceDb.phaseDao().insertNote(
                NoteEntity(
                    targetType = "track",
                    targetKey = "fp_1",
                    body = "Vinyl night",
                    photoUri = "file:///data/user/0/com.example/files/note_photos/sample.jpg",
                    createdAtMs = 1_700_000_000_000L
                )
            )
            sourceDb.v7FeaturesDao().insertAbLoop(
                SavedAbLoopEntity(
                    fingerprint = "fp_1",
                    label = "Bridge",
                    startMs = 60_000L,
                    endMs = 85_000L,
                    speed = 0.8f,
                    createdAtMs = 1_700_000_001_000L
                )
            )
            sourceDb.v7FeaturesDao().upsertCustomOrder(
                listOf(ListCustomOrderEntity("artist:Queen", "fp_1", 0))
            )
            sourceDb.v7FeaturesDao().upsertListMemory(
                ListPlaybackMemoryEntity("songs", "fp_1", 42_000L, 1_700_000_002_000L)
            )

            val json = BackupManager.exportJson(sourceDb, ThemeConfig())
            val preview = BackupManager.preview(json)
            assertNotNull(preview)
            assertEquals(BackupManager.SCHEMA_VERSION, preview!!.schemaVersion)
            assertEquals(1, preview.notesCount)
            assertEquals(1, preview.abLoopsCount)
            assertEquals(1, preview.customOrdersCount)
            assertEquals(1, preview.listMemoriesCount)

            val restoredTheme = BackupManager.restore(json, destDb)
            assertNotNull(restoredTheme)

            val state = destDb.personalStateDao().observeState("fp_1").first()
            assertEquals(3_000L, state?.trimStartMs)
            assertEquals(180_000L, state?.trimEndMs)
            assertEquals(1_700_000_000_000L, state?.lastPlayedAtMs)

            val notes = destDb.phaseDao().getAllNotesSnapshot()
            assertEquals(1, notes.size)
            assertEquals("file:///data/user/0/com.example/files/note_photos/sample.jpg", notes.first().photoUri)

            val loops = destDb.v7FeaturesDao().getAllAbLoopsSnapshot()
            assertEquals(1, loops.size)
            assertEquals("Bridge", loops.first().label)
            assertEquals(0.8f, loops.first().speed, 0.001f)

            val orders = destDb.v7FeaturesDao().getCustomOrderSnapshot("artist:Queen")
            assertEquals(1, orders.size)
            assertEquals("fp_1", orders.first().itemKey)

            val mem = destDb.v7FeaturesDao().getListMemory("songs")
            assertEquals(42_000L, mem?.positionMs)
        } finally {
            sourceDb.close()
            destDb.close()
        }
    }

    @Test
    fun `BackupManager restores minimal v1 JSON without theme or v7 tables`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = SonoraDatabase.buildInMemory(context)
        try {
            val legacyJson = """
                {
                  "app": "Sonora",
                  "schemaVersion": 1,
                  "personal": [{"fp": "fp_old", "rating": 8, "fav": true, "plays": 5}]
                }
            """.trimIndent()
            val preview = BackupManager.preview(legacyJson)
            assertNotNull(preview)
            assertEquals(1, preview!!.schemaVersion)
            assertEquals(false, preview.hasTheme)
            assertEquals(0, preview.abLoopsCount)

            val theme = BackupManager.restore(legacyJson, db)
            assertNull(theme)
            val state = db.personalStateDao().observeState("fp_old").first()
            assertEquals(8, state?.ratingHalfStars)
            assertTrue(state?.isFavorite == true)
        } finally {
            db.close()
        }
    }

    @Test
    fun `ShareCardRenderer renderQuoteCard draws real non-square cover bitmap without distortion`() {
        val cover = android.graphics.Bitmap.createBitmap(200, 100, android.graphics.Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.RED)
        }
        val landscapeBounds = com.example.core.companion.ShareCardRenderer.computeCenterCropBounds(200, 100)
        assertEquals(listOf(50, 0, 150, 100), landscapeBounds)
        val portraitBounds = com.example.core.companion.ShareCardRenderer.computeCenterCropBounds(100, 200)
        assertEquals(listOf(0, 50, 100, 150), portraitBounds)

        val card = com.example.core.companion.ShareCardRenderer.renderQuoteCard(
            title = "Test Song",
            artist = "Test Artist",
            quote = "A memorable line",
            coverBitmap = cover,
            accentColorInt = android.graphics.Color.BLUE
        )
        assertEquals(1080, card.width)
        assertEquals(1350, card.height)
        assertEquals(android.graphics.Bitmap.Config.ARGB_8888, card.config)
        cover.recycle()
        card.recycle()
    }

    @Test
    fun `list_custom_order persists non-playlist order and appends newly added tracks`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = SonoraDatabase.buildInMemory(context)
        try {
            val key = com.example.core.library.sorting.SortListKeys.LIKED
            db.v7FeaturesDao().upsertCustomOrder(
                listOf(
                    ListCustomOrderEntity(key, "fp_c", 0),
                    ListCustomOrderEntity(key, "fp_a", 1)
                )
            )
            val savedKeys = db.v7FeaturesDao().observeCustomOrder(key).first().map { it.itemKey }
            assertEquals(listOf("fp_c", "fp_a"), savedKeys)

            fun mkTrack(id: Long, fp: String) = com.example.core.library.data.db.TrackEntity(
                id = id,
                contentUri = "content://media/$id",
                mediaStoreId = id,
                displayName = "$fp.flac",
                title = fp,
                artist = "Art",
                albumArtist = "Art",
                album = "Alb",
                albumId = 1L,
                genre = "Rock",
                composer = "",
                year = 2024,
                trackNumber = id.toInt(),
                discNumber = 1,
                durationMs = 180_000L,
                sizeBytes = 1000L,
                mimeType = "audio/flac",
                formatExtension = "flac",
                bitrateKbps = 900,
                sampleRateHz = 44100,
                bitDepth = 16,
                folderPath = "Music",
                folderName = "Music",
                filePath = "/Music/$fp.flac",
                dateAddedEpochSec = 100L,
                lastModifiedMs = 100L,
                fingerprint = fp,
                normalizedSearchText = fp
            )

            val sorted = com.example.core.library.sorting.SonoraSorter.sortTracks(
                tracks = listOf(mkTrack(1, "fp_a"), mkTrack(2, "fp_new"), mkTrack(3, "fp_c")),
                option = com.example.core.library.sorting.ListSortOption(
                    com.example.core.library.sorting.SortField.CUSTOM,
                    ascending = true
                ),
                customOrderKeys = savedKeys
            )
            assertEquals(listOf("fp_c", "fp_a", "fp_new"), sorted.map { it.fingerprint })
        } finally {
            db.close()
        }
    }

    @Test
    fun `BackupAppSettings round-trips all new settings and hiddenTrackFingerprints`() {
        val original = com.example.core.companion.BackupAppSettings(
            refreshOnStartup = false,
            refreshOnFileChange = false,
            fontScalePercent = 125,
            glowEnabled = false,
            glowIntensity = 1.2f,
            glowSize = 1.35f,
            glowBreathing = false,
            glowWarmNightLight = true,
            firstLaunchEpochMs = 1_700_000_000_000L,
            initialImportCutoffSec = 1_700_000_100L,
            mixReshuffleSeed = 7,
            mixReshuffleEpochDay = 20_000L,
            hiddenTrackFingerprints = setOf("fp_hidden_1", "fp_hidden_2")
        )
        val roundTripped = com.example.core.companion.BackupAppSettings.fromJson(original.toJson())
        assertNotNull(roundTripped)
        assertEquals(original, roundTripped)
    }
}
