package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.companion.BackupCategory
import com.example.core.companion.BackupManager
import com.example.core.companion.BackupRestoreMode
import com.example.core.companion.BackupScheduleCalculator
import com.example.core.companion.BackupScheduleUnit
import com.example.core.companion.BackupZipManager
import com.example.core.designsystem.ThemeConfig
import com.example.core.library.data.db.CanvasBoardEntity
import com.example.core.library.data.db.CanvasItemEntity
import com.example.core.library.data.db.PlaylistEntity
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.TrackPersonalStateEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupZipAndScheduleTest {

    @Test
    fun `path traversal guard rejects dangerous zip entry names`() {
        assertTrue(BackupZipManager.isSafeZipEntryPath("manifest.json"))
        assertTrue(BackupZipManager.isSafeZipEntryPath("media/pl_cover_1.jpg"))
        assertFalse(BackupZipManager.isSafeZipEntryPath("../evil.json"))
        assertFalse(BackupZipManager.isSafeZipEntryPath("media/../../etc/passwd"))
        assertFalse(BackupZipManager.isSafeZipEntryPath("/absolute/path.json"))
        assertFalse(BackupZipManager.isSafeZipEntryPath("media\\windows.json"))
    }

    @Test
    fun `corrupt or traversal zip fails integrity check`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val badZip = File(context.cacheDir, "bad_traversal_${System.currentTimeMillis()}.zip")
        try {
            ZipOutputStream(badZip.outputStream()).use { zos ->
                zos.putNextEntry(ZipEntry("../evil.txt"))
                zos.write("nope".toByteArray())
                zos.closeEntry()
            }
            assertFalse(BackupZipManager.verifyZipIntegrity(badZip))
        } finally {
            badZip.delete()
        }
    }

    @Test
    fun `calendar schedule math handles days weeks and months accurately`() {
        val jan31 = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 31, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val nextMonth = BackupScheduleCalculator.nextDueMs(jan31, 1, BackupScheduleUnit.MONTHS, jan31)
        val cal = Calendar.getInstance().apply { timeInMillis = nextMonth }
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))

        val nextWeek = BackupScheduleCalculator.nextDueMs(jan31, 2, BackupScheduleUnit.WEEKS, jan31)
        assertTrue(BackupScheduleCalculator.isBackupDue(jan31, 2, BackupScheduleUnit.WEEKS, nextWeek))
        assertFalse(BackupScheduleCalculator.isBackupDue(jan31, 2, BackupScheduleUnit.WEEKS, nextWeek - 60_000L))
    }

    @Test
    fun `pruning deletes only oldest auto backups and never touches manual files`() {
        val records = listOf(
            BackupScheduleCalculator.BackupFileRecord("manual-old.zip", 100L, isAutoBackup = false),
            BackupScheduleCalculator.BackupFileRecord("auto-1.zip", 1000L, isAutoBackup = true),
            BackupScheduleCalculator.BackupFileRecord("auto-2.zip", 2000L, isAutoBackup = true),
            BackupScheduleCalculator.BackupFileRecord("auto-3.zip", 3000L, isAutoBackup = true),
            BackupScheduleCalculator.BackupFileRecord("auto-4.zip", 4000L, isAutoBackup = true)
        )
        val pruned = BackupScheduleCalculator.selectAutoBackupsToPrune(records, keepCount = 2)
        assertEquals(listOf("auto-2.zip", "auto-1.zip"), pruned)
        assertFalse("manual-old.zip" in pruned)
    }

    @Test
    fun `zip backup roundtrip supports single category restore and merge deduplication`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db1 = SonoraDatabase.buildInMemory(context)
        val db2 = SonoraDatabase.buildInMemory(context)
        val zipFile = File(context.cacheDir, "test_sonata_backup_${System.currentTimeMillis()}.zip")
        try {
            db1.personalStateDao().upsert(
                TrackPersonalStateEntity(fingerprint = "fp_alpha", ratingHalfStars = 9, isFavorite = true, playCount = 7)
            )
            db1.playlistDao().insertPlaylist(PlaylistEntity(name = "Road Trip", description = "Fun"))
            val bId = db1.canvasDao().insertBoard(CanvasBoardEntity(name = "Mood Board"))
            db1.canvasDao().insertItem(
                CanvasItemEntity(boardId = bId, itemType = "note", title = "Vibe", noteText = "Late night")
            )

            val manifest = BackupZipManager.exportToZipFile(
                outputFile = zipFile,
                database = db1,
                categories = setOf(BackupCategory.RATINGS_FAVORITES, BackupCategory.PLAYLISTS, BackupCategory.CANVAS),
                themeConfig = ThemeConfig(),
                appSettings = null,
                isAuto = false
            )
            assertEquals(8, manifest.schemaVersion)
            assertTrue(BackupZipManager.verifyZipIntegrity(zipFile))

            // Restore ONLY Canvas into db2
            val resCanvas = BackupZipManager.restoreFromZipFile(
                context = context,
                zipFile = zipFile,
                database = db2,
                categoriesToRestore = setOf(BackupCategory.CANVAS),
                mode = BackupRestoreMode.MERGE,
                currentTheme = ThemeConfig(),
                currentAppSettings = null,
                onApplySettings = { _, _ -> }
            )
            assertTrue(resCanvas.success)
            assertEquals(1, db2.canvasDao().getAllBoards().size)
            assertEquals(1, db2.canvasDao().getAllItems().size)
            assertTrue(db2.phaseDao().getAllPlaylistsSnapshot().isEmpty())

            // Restore Playlists twice in MERGE mode -> no duplicate playlist created
            repeat(2) {
                val res = BackupZipManager.restoreFromZipFile(
                    context = context,
                    zipFile = zipFile,
                    database = db2,
                    categoriesToRestore = setOf(BackupCategory.PLAYLISTS),
                    mode = BackupRestoreMode.MERGE,
                    currentTheme = ThemeConfig(),
                    currentAppSettings = null,
                    onApplySettings = { _, _ -> }
                )
                assertTrue(res.success)
            }
            assertEquals(1, db2.phaseDao().getAllPlaylistsSnapshot().size)
        } finally {
            db1.close()
            db2.close()
            zipFile.delete()
        }
    }

    @Test
    fun `legacy single file json backup remains previewable and restorable`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val src = SonoraDatabase.buildInMemory(context)
        val dst = SonoraDatabase.buildInMemory(context)
        val legacyFile = File(context.cacheDir, "sonora-backup-legacy.json")
        try {
            src.personalStateDao().upsert(TrackPersonalStateEntity(fingerprint = "fp_legacy", ratingHalfStars = 10, isFavorite = true))
            val json = BackupManager.exportJson(src, ThemeConfig())
            legacyFile.writeText(json, Charsets.UTF_8)

            val preview = BackupZipManager.previewFile(legacyFile)
            assertNotNull(preview)
            assertTrue(preview!!.isLegacyJson)

            BackupManager.restore(json, dst)
            val restored = dst.personalStateDao().observeAllStates().first()
            assertEquals(1, restored.size)
            assertEquals(10, restored.first().ratingHalfStars)
        } finally {
            src.close()
            dst.close()
            legacyFile.delete()
        }
    }
}
