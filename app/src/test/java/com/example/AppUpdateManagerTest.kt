package com.example

import com.example.core.companion.AppUpdateAsset
import com.example.core.companion.AppUpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateManagerTest {

    @Test
    fun parseVersionSegments_andNumericCompare() {
        assertEquals(listOf(1, 2, 3), AppUpdateManager.parseVersionSegments("v1.2.3"))
        assertEquals(listOf(2, 0, 10), AppUpdateManager.parseVersionSegments("2.0.10-rc1"))
        assertTrue(AppUpdateManager.isNewerVersion("v1.2.10", "1.2.9"))
        assertTrue(AppUpdateManager.isNewerVersion("v2.0.0", "1.99.99"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.2.3", "1.2.3"))
        assertFalse(AppUpdateManager.isNewerVersion("v1.2.2", "1.2.3"))
    }

    @Test
    fun selectBestApkAsset_prefersExactAbiThenUniversal() {
        val arm64 = AppUpdateAsset("sonata-arm64-v8a.apk", "https://example.com/arm64.apk", 10L)
        val arm32 = AppUpdateAsset("sonata-armeabi-v7a.apk", "https://example.com/arm32.apk", 9L)
        val universal = AppUpdateAsset("sonata-universal.apk", "https://example.com/u.apk", 15L)

        assertEquals(arm64, AppUpdateManager.selectBestApkAsset(listOf(arm32, arm64, universal), arrayOf("arm64-v8a")))
        assertEquals(arm32, AppUpdateManager.selectBestApkAsset(listOf(arm32, arm64, universal), arrayOf("armeabi-v7a")))
        assertEquals(universal, AppUpdateManager.selectBestApkAsset(listOf(arm32, universal), arrayOf("x86_64")))
        assertNull(AppUpdateManager.selectBestApkAsset(emptyList(), arrayOf("arm64-v8a")))
    }

    @Test
    fun parseExpectedSha256_extractsMatchingDigest() {
        val hash = "a".repeat(64)
        val text = """
            ${"b".repeat(64)}  sonata-armeabi-v7a.apk
            $hash *sonata-arm64-v8a.apk
        """.trimIndent()
        assertEquals(hash, AppUpdateManager.parseExpectedSha256(text, "sonata-arm64-v8a.apk"))
        assertNull(AppUpdateManager.parseExpectedSha256(text, "missing.apk"))
    }

    @Test
    fun shouldRunAutoCheck_enforcesDailyCooldownAndToggle() {
        val now = 10_000_000_000L
        assertFalse(AppUpdateManager.shouldRunAutoCheck(false, 0L, now))
        assertTrue(AppUpdateManager.shouldRunAutoCheck(true, 0L, now))
        assertFalse(AppUpdateManager.shouldRunAutoCheck(true, now - AppUpdateManager.ONE_DAY_MS + 1_000L, now))
        assertTrue(AppUpdateManager.shouldRunAutoCheck(true, now - AppUpdateManager.ONE_DAY_MS, now))
    }
}
