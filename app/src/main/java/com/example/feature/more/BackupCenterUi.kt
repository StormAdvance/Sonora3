package com.example.feature.more

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.core.companion.BackupCategory
import com.example.core.companion.BackupRestoreMode
import com.example.core.companion.BackupScheduleCalculator
import com.example.core.companion.BackupScheduleUnit
import com.example.core.companion.BackupZipPreview
import com.example.core.library.data.prefs.SonoraSettings
import java.io.File
import java.text.DateFormat
import java.util.Date

/**
 * Single unified Backup & Restore center inside Settings -> Backup & Data.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BackupCenterPage(
    listState: LazyListState,
    settings: SonoraSettings,
    statusMessage: String?,
    onSelectBackupFolderPath: (String) -> Unit,
    onSetAutoBackupEnabled: (Boolean) -> Unit,
    onSetAutoBackupSchedule: (Int, BackupScheduleUnit) -> Unit,
    onSetAutoBackupKeepCount: (Int) -> Unit,
    onSetAutoBackupCategories: (Set<BackupCategory>) -> Unit,
    onCreateBackupNow: (Set<BackupCategory>) -> Unit,
    onPreviewBackupUri: (Uri, (BackupZipPreview?, File?) -> Unit) -> Unit,
    onPreviewLatestBackup: ((BackupZipPreview?, File?) -> Unit) -> Unit,
    onConfirmRestore: (File, Set<BackupCategory>, BackupRestoreMode, () -> Unit) -> Unit,
    onOpenStats: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val unit = BackupScheduleUnit.fromId(settings.autoBackupUnit)
    val autoCategories = remember(settings.autoBackupCategoriesCsv) {
        BackupCategory.parseCsv(settings.autoBackupCategoriesCsv)
    }
    var manualCategories by remember { mutableStateOf(BackupCategory.ALL_SET) }
    var showFolderPicker by remember { mutableStateOf(false) }
    var showAutoCatDialog by remember { mutableStateOf(false) }
    var intervalDraft by remember(settings.autoBackupInterval) { mutableStateOf(settings.autoBackupInterval.toString()) }
    var keepDraft by remember(settings.autoBackupKeepCount) { mutableStateOf(settings.autoBackupKeepCount.toString()) }

    var pendingPreview by remember { mutableStateOf<BackupZipPreview?>(null) }
    var pendingFile by remember { mutableStateOf<File?>(null) }
    var restoreCategories by remember { mutableStateOf(BackupCategory.ALL_SET) }
    var restoreMode by remember { mutableStateOf(BackupRestoreMode.MERGE) }
    var showReplaceConfirm by remember { mutableStateOf(false) }

    val openBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onPreviewBackupUri(uri) { preview, file ->
                if (preview != null && file != null) {
                    pendingPreview = preview
                    pendingFile = file
                    restoreCategories = preview.availableCategories
                    restoreMode = BackupRestoreMode.MERGE
                }
            }
        }
    }

    val folderDisplay = when {
        settings.backupFolderPath.isNotBlank() -> settings.backupFolderPath
        settings.backupFolderTreeUri.isNotBlank() -> "Migrated SAF backup folder"
        else -> "Not selected (default: Internal storage/Sonata/Backups)"
    }
    val hasFolder = settings.backupFolderPath.isNotBlank() || settings.backupFolderTreeUri.isNotBlank()
    val dateFmt = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }
    val lastText = if (settings.lastBackupMs > 0L) dateFmt.format(Date(settings.lastBackupMs)) else "Never"
    val nextDueText = if (settings.autoBackupEnabled && hasFolder) {
        val due = BackupScheduleCalculator.nextDueMs(settings.lastBackupMs, settings.autoBackupInterval, unit)
        dateFmt.format(Date(due))
    } else "Off"

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Status Card
        item(key = "bc_status") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Backup status", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text("Last backup: $lastText", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    Text("Next due: $nextDueText", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    if (settings.lastBackupError.isNotBlank()) {
                        Text(
                            "Last error: ${settings.lastBackupError}",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.error
                        )
                    }
                    statusMessage?.let {
                        Text(it, style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    }
                }
            }
        }

        // 2. Folder Card
        item(key = "bc_folder") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = cs.primary)
                        Column(Modifier.weight(1f)) {
                            Text("Backup folder", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            Text(folderDisplay, style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                        }
                    }
                    FilledTonalButton(
                        onClick = { showFolderPicker = true },
                        modifier = Modifier.fillMaxWidth().testTag("backup_choose_folder_btn")
                    ) {
                        Text("Choose folder")
                    }
                }
            }
        }

        // 3. Schedule Card
        item(key = "bc_schedule") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Automatic backups", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                "Runs in the background and keeps manual backups untouched.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = settings.autoBackupEnabled && hasFolder,
                            onCheckedChange = { enabled ->
                                if (enabled && !hasFolder) showFolderPicker = true
                                else onSetAutoBackupEnabled(enabled)
                            },
                            modifier = Modifier.testTag("backup_auto_switch")
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = intervalDraft,
                            onValueChange = { raw ->
                                intervalDraft = raw.filter(Char::isDigit).take(3)
                                val parsed = intervalDraft.toIntOrNull()
                                if (parsed != null && parsed in 1..365) {
                                    onSetAutoBackupSchedule(parsed, unit)
                                }
                            },
                            label = { Text("Every") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(96.dp)
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BackupScheduleUnit.entries.forEach { opt ->
                                FilterChip(
                                    selected = unit == opt,
                                    onClick = {
                                        val n = intervalDraft.toIntOrNull()?.coerceIn(1, 365) ?: settings.autoBackupInterval
                                        onSetAutoBackupSchedule(n, opt)
                                    },
                                    label = { Text(opt.label) }
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = keepDraft,
                            onValueChange = { raw ->
                                keepDraft = raw.filter(Char::isDigit).take(2)
                                val parsed = keepDraft.toIntOrNull()
                                if (parsed != null && parsed in 1..50) {
                                    onSetAutoBackupKeepCount(parsed)
                                }
                            },
                            label = { Text("Keep newest") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.width(124.dp)
                        )
                        TextButton(onClick = { showAutoCatDialog = true }) {
                            Text("Categories (${autoCategories.size}/${BackupCategory.entries.size})")
                        }
                    }
                }
            }
        }

        // 4. Manual Backup Card (10 categories + Select all)
        item(key = "bc_manual") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Create backup", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            manualCategories = if (manualCategories.size == BackupCategory.entries.size) emptySet()
                            else BackupCategory.ALL_SET
                        }) {
                            Text(if (manualCategories.size == BackupCategory.entries.size) "Clear all" else "Select all")
                        }
                    }
                    BackupCategory.entries.forEach { cat ->
                        val checked = cat in manualCategories
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    manualCategories = if (checked) manualCategories - cat else manualCategories + cat
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { c ->
                                    manualCategories = if (c) manualCategories + cat else manualCategories - cat
                                }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(cat.label, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
                                Text(cat.description, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
                            }
                        }
                    }
                    Button(
                        enabled = manualCategories.isNotEmpty(),
                        onClick = {
                            if (!hasFolder) showFolderPicker = true
                            else onCreateBackupNow(manualCategories)
                        },
                        modifier = Modifier.fillMaxWidth().testTag("backup_create_now_btn")
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Back up now (ZIP)")
                    }
                }
            }
        }

        // 5. Restore Card
        item(key = "bc_restore") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Restore", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                    Text(
                        "Supports new Sonata ZIP archives and legacy JSON backups. Creates a safety rollback copy before restoring.",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                    Button(
                        onClick = { openBackupLauncher.launch(arrayOf("application/zip", "application/json", "*/*")) },
                        modifier = Modifier.fillMaxWidth().testTag("backup_restore_file_btn")
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Restore from file")
                    }
                    OutlinedButton(
                        enabled = settings.backupFolderPath.isNotBlank(),
                        onClick = {
                            onPreviewLatestBackup { preview, file ->
                                if (preview != null && file != null) {
                                    pendingPreview = preview
                                    pendingFile = file
                                    restoreCategories = preview.availableCategories
                                    restoreMode = BackupRestoreMode.MERGE
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("backup_restore_latest_btn")
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Restore latest backup")
                    }
                }
            }
        }

        // 6. Stats Link Card
        item(key = "bc_stats_link") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = cs.surfaceContainerLow,
                onClick = onOpenStats,
                modifier = Modifier.fillMaxWidth().testTag("backup_open_stats_btn")
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.BarChart, contentDescription = null, tint = cs.primary)
                    Column(Modifier.weight(1f)) {
                        Text("Listening stats & recap", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                        Text("Heatmap, streaks, top artists, and CSV/JSON export", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showFolderPicker) {
        BackupFolderPickerSheet(
            initialPath = settings.backupFolderPath,
            onSelectFolder = { path ->
                onSelectBackupFolderPath(path)
                showFolderPicker = false
            },
            onDismiss = { showFolderPicker = false }
        )
    }

    if (showAutoCatDialog) {
        var draft by remember { mutableStateOf(autoCategories) }
        AlertDialog(
            onDismissRequest = { showAutoCatDialog = false },
            title = { Text("Automatic backup categories") },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    BackupCategory.entries.forEach { cat ->
                        val c = cat in draft
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                draft = if (c) draft - cat else draft + cat
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(checked = c, onCheckedChange = { on -> draft = if (on) draft + cat else draft - cat })
                            Text(cat.label, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = draft.isNotEmpty(), onClick = {
                    onSetAutoBackupCategories(draft)
                    showAutoCatDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAutoCatDialog = false }) { Text("Cancel") } }
        )
    }

    val preview = pendingPreview
    val fileToRestore = pendingFile
    if (preview != null && fileToRestore != null) {
        AlertDialog(
            onDismissRequest = { pendingPreview = null; pendingFile = null },
            title = { Text(if (preview.isLegacyJson) "Legacy JSON Backup" else "Backup Preview") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(preview.displayName, style = MaterialTheme.typography.labelMedium, color = cs.primary)
                    val dateStr = if (preview.manifest.createdAtMs > 0L) dateFmt.format(Date(preview.manifest.createdAtMs)) else "Unknown"
                    Text("Date: $dateStr · Schema v${preview.manifest.schemaVersion}", style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackupRestoreMode.entries.forEach { m ->
                            FilterChip(
                                selected = restoreMode == m,
                                onClick = { restoreMode = m },
                                label = { Text(m.label) }
                            )
                        }
                    }
                    Text(
                        if (restoreMode == BackupRestoreMode.MERGE) "Keeps existing records and avoids duplicates."
                        else "Replaces only the selected categories below.",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (restoreMode == BackupRestoreMode.REPLACE) cs.error else cs.onSurfaceVariant
                    )
                    preview.availableCategories.forEach { cat ->
                        val cnt = preview.manifest.counts[cat.id] ?: 0
                        val checked = cat in restoreCategories
                        Row(
                            modifier = Modifier.fillMaxWidth().clickable {
                                restoreCategories = if (checked) restoreCategories - cat else restoreCategories + cat
                            },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { c ->
                                    restoreCategories = if (c) restoreCategories + cat else restoreCategories - cat
                                }
                            )
                            Text("${cat.label} ($cnt)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = restoreCategories.isNotEmpty(),
                    onClick = {
                        if (restoreMode == BackupRestoreMode.REPLACE) {
                            showReplaceConfirm = true
                        } else {
                            onConfirmRestore(fileToRestore, restoreCategories, restoreMode) {
                                pendingPreview = null
                                pendingFile = null
                            }
                        }
                    }
                ) { Text("Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingPreview = null; pendingFile = null }) { Text("Cancel") }
            }
        )
    }

    if (showReplaceConfirm && fileToRestore != null) {
        AlertDialog(
            onDismissRequest = { showReplaceConfirm = false },
            title = { Text("Replace selected categories?") },
            text = { Text("Existing data in the selected categories will be replaced. A safety rollback backup is created first.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error),
                    onClick = {
                        showReplaceConfirm = false
                        onConfirmRestore(fileToRestore, restoreCategories, BackupRestoreMode.REPLACE) {
                            pendingPreview = null
                            pendingFile = null
                        }
                    }
                ) { Text("Replace") }
            },
            dismissButton = { TextButton(onClick = { showReplaceConfirm = false }) { Text("Cancel") } }
        )
    }
}
