package com.example.core.companion

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class AppUpdateAsset(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

data class AppUpdateRelease(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkAsset: AppUpdateAsset?,
    val checksumsAsset: AppUpdateAsset?
)

sealed interface AppUpdateCheckResult {
    data class UpdateAvailable(val release: AppUpdateRelease) : AppUpdateCheckResult
    data class UpToDate(val currentVersion: String) : AppUpdateCheckResult
    data object SilentFailure : AppUpdateCheckResult
    data class ManualError(val message: String) : AppUpdateCheckResult
}

sealed interface AppUpdateDownloadState {
    data object Idle : AppUpdateDownloadState
    data class Downloading(val progress: Float, val receivedBytes: Long, val totalBytes: Long) : AppUpdateDownloadState
    data object Verifying : AppUpdateDownloadState
    data class ReadyToInstall(val apkFile: File) : AppUpdateDownloadState
    data class NeedsInstallPermission(val apkFile: File) : AppUpdateDownloadState
    data class Failed(val message: String) : AppUpdateDownloadState
}

/**
 * Self-contained GitHub Releases updater (no third-party networking dependencies).
 * Checks https://api.github.com/repos/StormAdvance/Sonata/releases/latest at most once/day
 * on launch, verifies SHA-256 against checksums.sha256, and installs via FileProvider.
 */
object AppUpdateManager {
    const val REPO_HTML_URL = "https://github.com/StormAdvance/Sonata"
    const val LATEST_RELEASE_API = "https://api.github.com/repos/StormAdvance/Sonata/releases/latest"
    const val ONE_DAY_MS = 24L * 60L * 60L * 1000L

    fun shouldRunAutoCheck(autoCheckEnabled: Boolean, lastCheckMs: Long, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!autoCheckEnabled) return false
        return (nowMs - lastCheckMs) >= ONE_DAY_MS
    }

    /**
     * Parses a version string such as "v1.2.3", "1.2.3-beta", or "1.0" into numeric segments.
     */
    fun parseVersionSegments(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
        if (cleaned.isBlank()) return listOf(0)
        return cleaned.split('.').map { part ->
            part.filter(Char::isDigit).toIntOrNull() ?: 0
        }.ifEmpty { listOf(0) }
    }

    /**
     * Returns true iff [candidate] is strictly newer than [current] using numeric segment comparison.
     */
    fun isNewerVersion(candidate: String, current: String): Boolean {
        val c = parseVersionSegments(candidate)
        val cur = parseVersionSegments(current)
        val maxLen = maxOf(c.size, cur.size)
        for (i in 0 until maxLen) {
            val cv = c.getOrElse(i) { 0 }
            val rv = cur.getOrElse(i) { 0 }
            if (cv != rv) return cv > rv
        }
        return false
    }

    /**
     * Selects the best matching APK asset for the device's [supportedAbis].
     * Matches `arm64-v8a` and `armeabi-v7a` naming used by `release.yml`.
     */
    fun selectBestApkAsset(
        assets: List<AppUpdateAsset>,
        supportedAbis: Array<String> = Build.SUPPORTED_ABIS ?: emptyArray()
    ): AppUpdateAsset? {
        val apks = assets.filter { it.name.endsWith(".apk", ignoreCase = true) }
        if (apks.isEmpty()) return null
        for (abi in supportedAbis) {
            val lower = abi.lowercase()
            apks.firstOrNull { it.name.lowercase().contains(lower) }?.let { return it }
            if (lower == "arm64-v8a") {
                apks.firstOrNull { it.name.lowercase().contains("arm64") }?.let { return it }
            } else if (lower == "armeabi-v7a") {
                apks.firstOrNull { it.name.lowercase().contains("arm32") }?.let { return it }
            }
        }
        return apks.firstOrNull { it.name.lowercase().contains("universal") }
    }

    /**
     * Parses a `checksums.sha256` file content and returns the expected lowercase hex SHA-256
     * digest for [fileName], or null if not found.
     */
    fun parseExpectedSha256(checksumsText: String, fileName: String): String? {
        val target = fileName.trim()
        for (rawLine in checksumsText.lineSequence()) {
            val line = rawLine.trim()
            if (line.isBlank()) continue
            val parts = line.split(Regex("\\s+"), limit = 2)
            if (parts.size < 2) continue
            val hash = parts[0].lowercase()
            val name = parts[1].trimStart('*').substringAfterLast('/')
            if (name.equals(target, ignoreCase = true) && hash.length == 64 && hash.all { it in "0123456789abcdef" }) {
                return hash
            }
        }
        return null
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun checkLatestRelease(
        currentVersionName: String = BuildConfig.VERSION_NAME,
        skippedVersion: String = "",
        isManual: Boolean = false
    ): AppUpdateCheckResult = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "Sonata-Android/${currentVersionName}")
            }
            val code = conn.responseCode
            if (code == 403 || code == 429 || code == 404 || code !in 200..299) {
                return@withContext if (isManual) {
                    AppUpdateCheckResult.ManualError(
                        when (code) {
                            403, 429 -> "GitHub rate limit reached. Try again later."
                            404 -> "No published releases found yet."
                            else -> "Could not check updates (HTTP $code)."
                        }
                    )
                } else {
                    AppUpdateCheckResult.SilentFailure
                }
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val tagName = json.optString("tag_name").trim()
            if (tagName.isBlank()) {
                return@withContext if (isManual) AppUpdateCheckResult.UpToDate(currentVersionName)
                else AppUpdateCheckResult.SilentFailure
            }
            val verName = tagName.removePrefix("v").removePrefix("V").trim()
            if (!isNewerVersion(verName, currentVersionName)) {
                return@withContext AppUpdateCheckResult.UpToDate(currentVersionName)
            }
            if (!isManual && skippedVersion.isNotBlank() &&
                (skippedVersion.equals(tagName, ignoreCase = true) || skippedVersion.equals(verName, ignoreCase = true))
            ) {
                return@withContext AppUpdateCheckResult.SilentFailure
            }
            val assetsArr = json.optJSONArray("assets")
            val assets = buildList {
                if (assetsArr != null) {
                    for (i in 0 until assetsArr.length()) {
                        val o = assetsArr.optJSONObject(i) ?: continue
                        val name = o.optString("name").trim()
                        val url = o.optString("browser_download_url").trim()
                        val size = o.optLong("size", 0L)
                        if (name.isNotBlank() && url.startsWith("https://")) {
                            add(AppUpdateAsset(name, url, size))
                        }
                    }
                }
            }
            val release = AppUpdateRelease(
                tagName = tagName,
                versionName = verName,
                releaseNotes = json.optString("body").trim(),
                htmlUrl = json.optString("html_url").trim().ifBlank { "$REPO_HTML_URL/releases/latest" },
                apkAsset = selectBestApkAsset(assets),
                checksumsAsset = assets.firstOrNull { it.name.equals("checksums.sha256", ignoreCase = true) }
            )
            AppUpdateCheckResult.UpdateAvailable(release)
        } catch (t: Throwable) {
            if (isManual) {
                AppUpdateCheckResult.ManualError(t.localizedMessage ?: "No internet connection.")
            } else {
                AppUpdateCheckResult.SilentFailure
            }
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadAndVerifyApk(
        context: Context,
        release: AppUpdateRelease,
        onProgress: (AppUpdateDownloadState) -> Unit
    ): AppUpdateDownloadState = withContext(Dispatchers.IO) {
        val asset = release.apkAsset
            ?: return@withContext AppUpdateDownloadState.Failed("No compatible APK for your device architecture.")
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean old update files
        updatesDir.listFiles()?.forEach { old -> if (old.name != asset.name) runCatching { old.delete() } }
        val targetFile = File(updatesDir, asset.name)
        val tmpFile = File(updatesDir, "${asset.name}.part")

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(asset.downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 30_000
                setRequestProperty("User-Agent", "Sonata-Android/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext AppUpdateDownloadState.Failed("Download failed (HTTP $code).")
            }
            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: asset.sizeBytes
            var received = 0L
            conn.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var lastReport = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        received += read
                        val now = System.currentTimeMillis()
                        if (now - lastReport >= 120L || (totalBytes > 0L && received >= totalBytes)) {
                            lastReport = now
                            val frac = if (totalBytes > 0L) (received.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
                            onProgress(AppUpdateDownloadState.Downloading(frac, received, totalBytes))
                        }
                    }
                    output.fd.sync()
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }

            // SHA-256 verification if checksums.sha256 is present in the release
            val checksumAsset = release.checksumsAsset
            if (checksumAsset != null) {
                onProgress(AppUpdateDownloadState.Verifying)
                val checksumText = downloadText(checksumAsset.downloadUrl)
                val expected = checksumText?.let { parseExpectedSha256(it, asset.name) }
                if (expected == null) {
                    targetFile.delete()
                    return@withContext AppUpdateDownloadState.Failed("Could not verify APK checksum.")
                }
                val actual = computeFileSha256(targetFile)
                if (!actual.equals(expected, ignoreCase = true)) {
                    targetFile.delete()
                    return@withContext AppUpdateDownloadState.Failed("Downloaded file checksum mismatch. Please retry.")
                }
            }

            val canInstall = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else true
            if (canInstall) {
                AppUpdateDownloadState.ReadyToInstall(targetFile)
            } else {
                AppUpdateDownloadState.NeedsInstallPermission(targetFile)
            }
        } catch (t: Throwable) {
            runCatching { tmpFile.delete() }
            AppUpdateDownloadState.Failed(t.localizedMessage ?: "Download interrupted.")
        } finally {
            conn?.disconnect()
        }
    }

    private fun downloadText(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", "Sonata-Android/${BuildConfig.VERSION_NAME}")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Boolean {
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun openInstallUnknownAppsSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                val intent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            }
        }
    }

    fun openReleasePage(context: Context, url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }
}

@Composable
fun AppUpdateDialog(
    release: AppUpdateRelease,
    downloadState: AppUpdateDownloadState,
    onUpdate: () -> Unit,
    onSkipVersion: () -> Unit,
    onDismiss: () -> Unit,
    onOpenReleasePage: () -> Unit,
    onGrantInstallPermission: () -> Unit,
    onInstallReady: (File) -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            if (downloadState !is AppUpdateDownloadState.Downloading && downloadState !is AppUpdateDownloadState.Verifying) {
                onDismiss()
            }
        },
        title = {
            Text(
                text = "Update available: ${release.tagName}",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (release.releaseNotes.isNotBlank()) {
                    Text(
                        text = release.releaseNotes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = "A newer version of Sonata is ready to install.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                when (downloadState) {
                    is AppUpdateDownloadState.Downloading -> {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { downloadState.progress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        val pct = (downloadState.progress * 100f).toInt()
                        val mbDone = downloadState.receivedBytes / (1024f * 1024f)
                        val mbTotal = downloadState.totalBytes / (1024f * 1024f)
                        val text = if (downloadState.totalBytes > 0L) {
                            String.format(java.util.Locale.US, "Downloading %d%% (%.1f / %.1f MB)", pct, mbDone, mbTotal)
                        } else {
                            String.format(java.util.Locale.US, "Downloading %.1f MB...", mbDone)
                        }
                        Text(text, style = MaterialTheme.typography.labelMedium)
                    }
                    AppUpdateDownloadState.Verifying -> {
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text("Verifying SHA-256 checksum...", style = MaterialTheme.typography.labelMedium)
                    }
                    is AppUpdateDownloadState.NeedsInstallPermission -> {
                        Text(
                            "Allow Sonata to install unknown apps, then return here to finish installing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    is AppUpdateDownloadState.Failed -> {
                        Text(
                            downloadState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    else -> Unit
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                is AppUpdateDownloadState.Idle -> {
                    if (release.apkAsset != null) {
                        Button(onClick = onUpdate) { Text("Update") }
                    } else {
                        Button(onClick = onOpenReleasePage) { Text("Open release page") }
                    }
                }
                is AppUpdateDownloadState.ReadyToInstall -> {
                    Button(onClick = { onInstallReady(downloadState.apkFile) }) { Text("Install") }
                }
                is AppUpdateDownloadState.NeedsInstallPermission -> {
                    Button(onClick = onGrantInstallPermission) { Text("Allow install") }
                }
                is AppUpdateDownloadState.Failed -> {
                    Button(onClick = onOpenReleasePage) { Text("Open release page") }
                }
                else -> {}
            }
        },
        dismissButton = {
            if (downloadState is AppUpdateDownloadState.Idle) {
                androidx.compose.foundation.layout.Row {
                    TextButton(onClick = onSkipVersion) { Text("Skip") }
                    TextButton(onClick = onDismiss) { Text("Later") }
                }
            } else if (downloadState !is AppUpdateDownloadState.Downloading && downloadState !is AppUpdateDownloadState.Verifying) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        }
    )
}
