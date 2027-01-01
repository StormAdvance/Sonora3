package com.example.core.companion

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.prefs.SettingsRepository
import com.example.core.library.data.prefs.SonoraSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.TimeUnit

/**
 * Periodic WorkManager worker checking whether a scheduled Sonata ZIP backup is due.
 * - Uses calendar math for days/weeks/months via [BackupScheduleCalculator].
 * - Writes `sonata-backup-YYYY-MM-DD-HHmmss.zip` into the direct folder path (preferred)
 *   or legacy SAF tree URI (preserved for migrating users).
 * - Prunes only auto backups (`manifest.isAuto == true`); never removes manual or unrelated files.
 */
class AutoBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val settingsRepo = SettingsRepository(applicationContext)
        val settings = settingsRepo.settingsFlow.first()
        if (!settings.autoBackupEnabled) return Result.success()
        val hasFolder = settings.backupFolderPath.isNotBlank() || settings.backupFolderTreeUri.isNotBlank()
        if (!hasFolder) return Result.success()

        val unit = BackupScheduleUnit.fromId(settings.autoBackupUnit)
        val now = System.currentTimeMillis()
        if (!BackupScheduleCalculator.isBackupDue(settings.lastBackupMs, settings.autoBackupInterval, unit, now)) {
            return Result.success()
        }

        val db = SonoraDatabase.build(applicationContext)
        return try {
            val cats = BackupCategory.parseCsv(settings.autoBackupCategoriesCsv)
            val ok = if (settings.backupFolderPath.isNotBlank()) {
                writeZipBackupToFolder(
                    database = db,
                    settingsRepo = settingsRepo,
                    settings = settings,
                    folder = File(settings.backupFolderPath),
                    categories = cats,
                    isAuto = true,
                    keepAutoCount = settings.autoBackupKeepCount
                ) != null
            } else {
                writeBackupToSafFolder(
                    context = applicationContext,
                    database = db,
                    settingsRepo = settingsRepo,
                    treeUriString = settings.backupFolderTreeUri,
                    categories = cats,
                    isAuto = true,
                    keepAutoCount = settings.autoBackupKeepCount
                ) != null
            }
            if (ok) Result.success() else Result.retry()
        } catch (t: Throwable) {
            settingsRepo.setLastBackupError(t.message ?: "Automatic backup failed")
            Result.retry()
        } finally {
            db.close()
        }
    }

    companion object {
        private const val WORK_NAME = "sonora_auto_backup"

        fun schedule(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context.applicationContext)
            if (!enabled) {
                wm.cancelUniqueWork(WORK_NAME)
                return
            }
            // Daily periodic check survives reboot/Doze; calendar math enforces days/weeks/months.
            val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(12, TimeUnit.HOURS)
                .build()
            wm.enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun buildAppSettingsSnapshot(settings: SonoraSettings): BackupAppSettings =
            BackupAppSettings(
                refreshOnStartup = settings.refreshOnStartup,
                refreshOnFileChange = settings.refreshOnFileChange,
                fontScalePercent = settings.fontScalePercent,
                glowEnabled = settings.glowEnabled,
                glowIntensity = settings.glowIntensity,
                glowSize = settings.glowSize,
                glowBreathing = settings.glowBreathing,
                glowWarmNightLight = settings.glowWarmNightLight,
                firstLaunchEpochMs = settings.firstLaunchEpochMs,
                initialImportCutoffSec = settings.initialImportCutoffSec,
                mixReshuffleSeed = settings.mixReshuffleSeed,
                mixReshuffleEpochDay = settings.mixReshuffleEpochDay,
                hiddenTrackFingerprints = settings.hiddenTrackFingerprints,
                scanFilterConfigJson = settings.scanSettings.scanFilterConfig.toJson(),
                swipeActionsConfigJson = settings.swipeActions.toJson(),
                nowPlayingButtonsConfigJson = settings.nowPlayingButtonsConfig.toJson(),
                libraryDensityByTabJson = com.example.core.library.data.prefs.LibraryDensityStep.encodeMap(settings.libraryDensityByTab),
                smartEqPresetEnabled = settings.smartEqPresetEnabled,
                smartEqFallbackPresetId = settings.smartEqFallbackPresetId,
                autoCheckUpdatesEnabled = settings.autoCheckUpdatesEnabled
            )

        suspend fun writeZipBackupToFolder(
            database: SonoraDatabase,
            settingsRepo: SettingsRepository,
            settings: SonoraSettings,
            folder: File,
            categories: Set<BackupCategory>,
            isAuto: Boolean,
            keepAutoCount: Int = 5
        ): File? = withContext(Dispatchers.IO) {
            runCatching {
                if (!folder.exists() && !folder.mkdirs()) {
                    error("Cannot create backup folder: ${folder.absolutePath}")
                }
                val fileName = BackupZipManager.formatBackupFileName()
                val dest = File(folder, fileName)
                BackupZipManager.exportToZipFile(
                    outputFile = dest,
                    database = database,
                    categories = categories,
                    themeConfig = settings.themeConfig,
                    appSettings = buildAppSettingsSnapshot(settings),
                    isAuto = isAuto
                )
                if (isAuto) pruneAutoBackupsInFolder(folder, keepAutoCount)
                settingsRepo.setLastBackupMs(System.currentTimeMillis())
                dest
            }.onFailure { err ->
                settingsRepo.setLastBackupError(err.message ?: "Backup write failed")
            }.getOrNull()
        }

        private fun pruneAutoBackupsInFolder(folder: File, keepCount: Int) {
            val files = folder.listFiles() ?: return
            val records = files.mapNotNull { f ->
                if (!f.isFile || !f.name.startsWith(BackupZipManager.FILE_PREFIX) || !f.name.endsWith(BackupZipManager.FILE_SUFFIX_ZIP)) {
                    return@mapNotNull null
                }
                val manifest = BackupZipManager.readManifestFromZip(f) ?: return@mapNotNull null
                BackupScheduleCalculator.BackupFileRecord(
                    key = f.absolutePath,
                    modifiedMs = if (manifest.createdAtMs > 0L) manifest.createdAtMs else f.lastModified(),
                    isAutoBackup = manifest.isAuto
                )
            }
            val toDelete = BackupScheduleCalculator.selectAutoBackupsToPrune(records, keepCount)
            toDelete.forEach { path -> runCatching { File(path).delete() } }
        }

        suspend fun writeBackupToSafFolder(
            context: Context,
            database: SonoraDatabase,
            settingsRepo: SettingsRepository,
            treeUriString: String,
            categories: Set<BackupCategory> = BackupCategory.ALL_SET,
            isAuto: Boolean = false,
            keepAutoCount: Int = 5
        ): String? = withContext(Dispatchers.IO) {
            if (treeUriString.isBlank()) return@withContext null
            val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return@withContext null
            val resolver = context.contentResolver
            val settings = settingsRepo.settingsFlow.first()
            val fileName = BackupZipManager.formatBackupFileName()
            val tempLocal = File(context.cacheDir, fileName)
            try {
                BackupZipManager.exportToZipFile(
                    outputFile = tempLocal,
                    database = database,
                    categories = categories,
                    themeConfig = settings.themeConfig,
                    appSettings = buildAppSettingsSnapshot(settings),
                    isAuto = isAuto
                )
                val parentDocId = runCatching {
                    DocumentsContract.getTreeDocumentId(treeUri)
                }.getOrNull() ?: return@withContext null
                val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, parentDocId)
                val createdUri = runCatching {
                    DocumentsContract.createDocument(resolver, parentDocUri, "application/zip", fileName)
                }.getOrNull() ?: return@withContext null

                val wrote = runCatching {
                    resolver.openOutputStream(createdUri, "w")?.use { out ->
                        FileInputStream(tempLocal).use { fis -> fis.copyTo(out) }
                        out.flush()
                    } ?: error("Cannot open backup output stream")
                    true
                }.getOrDefault(false)

                if (!wrote) {
                    runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
                    settingsRepo.setLastBackupError("Could not write backup to selected SAF folder")
                    return@withContext null
                }

                if (isAuto) pruneSafAutoBackups(resolver, treeUri, parentDocId, keepAutoCount)
                settingsRepo.setLastBackupMs(System.currentTimeMillis())
                fileName
            } catch (t: Throwable) {
                settingsRepo.setLastBackupError(t.message ?: "SAF backup failed")
                null
            } finally {
                tempLocal.delete()
            }
        }

        private fun pruneSafAutoBackups(
            resolver: android.content.ContentResolver,
            treeUri: Uri,
            parentDocId: String,
            keepCount: Int
        ) {
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )
            val records = mutableListOf<BackupScheduleCalculator.BackupFileRecord>()
            runCatching {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    while (cursor.moveToNext()) {
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else null
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                        val mod = if (modIdx >= 0) cursor.getLong(modIdx) else 0L
                        if (!docId.isNullOrBlank() && name != null &&
                            name.startsWith(BackupZipManager.FILE_PREFIX) && name.endsWith(BackupZipManager.FILE_SUFFIX_ZIP)
                        ) {
                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            val manifest = resolver.openInputStream(docUri)?.use { BackupZipManager.readManifestFromStream(it) }
                            if (manifest != null) {
                                records.add(
                                    BackupScheduleCalculator.BackupFileRecord(
                                        key = docId,
                                        modifiedMs = if (manifest.createdAtMs > 0L) manifest.createdAtMs else mod,
                                        isAutoBackup = manifest.isAuto
                                    )
                                )
                            }
                        }
                    }
                }
            }
            BackupScheduleCalculator.selectAutoBackupsToPrune(records, keepCount).forEach { docId ->
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                runCatching { DocumentsContract.deleteDocument(resolver, docUri) }
            }
        }
    }
}
