package com.example

import com.example.core.audio.codec.FfmpegDecoderSupport
import com.example.core.audio.codec.FfmpegRuntimeStatus
import com.example.core.companion.BackupManager
import com.example.core.ui.SonoraNavRetapController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SonataEnhancementsTest {

    @Test
    fun navRetapController_handlesDeferredPendingScrollOnlyOnce() {
        val controller = SonoraNavRetapController()
        controller.requestScrollToTop("lib_songs", deferIfReturning = true)

        assertFalse(controller.consumePending("home"))
        assertTrue(controller.consumePending("lib_songs"))
        assertFalse(controller.consumePending("lib_songs"))
    }

    @Test
    fun ffmpegDecoderSupport_coversTargetFormatsAndHonorsRuntimeStatus() {
        val expectedFfmpegExtensions = listOf("alac", "ape", "wv", "mpc", "tta", "wma", "ac3", "eac3", "dts")
        expectedFfmpegExtensions.forEach { ext ->
            val entry = FfmpegDecoderSupport.formatMatrix.firstOrNull { it.extension == ext }
            assertNotNull("Missing format matrix entry for $ext", entry)
            assertTrue("Expected $ext to use FFmpeg", entry!!.requiresFfmpeg)
        }

        val inactiveStatus = FfmpegRuntimeStatus(
            isRendererPresent = true,
            isNativeLibraryLoaded = false,
            ffmpegVersion = null,
            supportedAbis = listOf("arm64-v8a"),
            detail = "inactive"
        )
        assertTrue(FfmpegDecoderSupport.isSupportedFormat("flac", inactiveStatus))
        assertFalse(FfmpegDecoderSupport.isSupportedFormat("ape", inactiveStatus))

        val activeStatus = inactiveStatus.copy(isNativeLibraryLoaded = true, ffmpegVersion = "6.1")
        assertTrue(FfmpegDecoderSupport.isSupportedFormat("alac", activeStatus))
        assertTrue(FfmpegDecoderSupport.isSupportedFormat("ac3", activeStatus))
        assertTrue(FfmpegDecoderSupport.isSupportedFormat("eac3", activeStatus))
        assertTrue(FfmpegDecoderSupport.isSupportedFormat("truehd", activeStatus))
        assertTrue(FfmpegDecoderSupport.isSupportedFormat("dts", activeStatus))
        // Honest mapping: Jellyfin 1.8.0+1 FfmpegLibrary.getCodecName() does not route these MIME types.
        assertFalse(FfmpegDecoderSupport.isSupportedFormat("ape", activeStatus))
        assertFalse(FfmpegDecoderSupport.isSupportedFormat("wv", activeStatus))
        assertFalse(FfmpegDecoderSupport.isSupportedFormat("mpc", activeStatus))
        assertFalse(FfmpegDecoderSupport.isSupportedFormat("tta", activeStatus))
        assertFalse(FfmpegDecoderSupport.isSupportedFormat("wma", activeStatus))
    }

    @Test
    fun ffmpegAudioRendererClass_isBundledOnClasspath() {
        FfmpegDecoderSupport.clearCacheForTest()
        val status = FfmpegDecoderSupport.detect(forceRefresh = true)
        assertTrue(
            "Expected Jellyfin Media3 FfmpegAudioRenderer class to be present on classpath",
            status.isRendererPresent
        )
    }

    @Test
    fun backupManager_acceptsBothSonataAndLegacySonoraHeaders() {
        val sonataPreview = BackupManager.preview("""{"app":"sonata","schemaVersion":3,"createdAtMs":100}""")
        val legacyPreview = BackupManager.preview("""{"app":"Sonora","schemaVersion":3,"createdAtMs":100}""")
        val invalidPreview = BackupManager.preview("""{"app":"OtherPlayer","schemaVersion":3}""")

        assertNotNull(sonataPreview)
        assertNotNull(legacyPreview)
        assertEquals(null, invalidPreview)
    }
}
