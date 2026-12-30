package com.example.core.audio.codec

import android.os.Build

/**
 * Runtime detection and codec matrix for the integrated Media3 FFmpeg audio decoder extension
 * (`org.jellyfin.media3:media3-ffmpeg-decoder`, providing `androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer`
 * and native `libffmpegJNI.so` libraries).
 */
data class CodecSupportEntry(
    val extension: String,
    val label: String,
    val mimeType: String,
    val builtInSupported: Boolean,
    val requiresFfmpeg: Boolean,
    val mappedByMedia3Ffmpeg: Boolean = true
)

data class FfmpegRuntimeStatus(
    val isRendererPresent: Boolean,
    val isNativeLibraryLoaded: Boolean,
    val ffmpegVersion: String?,
    val supportedAbis: List<String>,
    val targetFfmpegAbis: List<String> = listOf("arm64-v8a", "armeabi-v7a"),
    val availableFfmpegCodecs: List<String> = emptyList(),
    val detail: String
) {
    val isFullyActive: Boolean get() = isRendererPresent && isNativeLibraryLoaded
}

object FfmpegDecoderSupport {

    const val FFMPEG_RENDERER_CLASS = "androidx.media3.decoder.ffmpeg.FfmpegAudioRenderer"
    private const val FFMPEG_LIBRARY_CLASS = "androidx.media3.decoder.ffmpeg.FfmpegLibrary"

    val formatMatrix: List<CodecSupportEntry> = listOf(
        CodecSupportEntry("mp3", "MP3", "audio/mpeg", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("flac", "FLAC", "audio/flac", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("wav", "WAV / PCM", "audio/raw", builtInSupported = true, requiresFfmpeg = false, mappedByMedia3Ffmpeg = false),
        CodecSupportEntry("m4a", "AAC / M4A", "audio/mp4a-latm", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("ogg", "Ogg Vorbis", "audio/vorbis", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("opus", "Opus", "audio/opus", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("amr", "AMR", "audio/3gpp", builtInSupported = true, requiresFfmpeg = false),
        CodecSupportEntry("alac", "ALAC", "audio/alac", builtInSupported = false, requiresFfmpeg = true, mappedByMedia3Ffmpeg = true),
        CodecSupportEntry("ac3", "AC-3", "audio/ac3", builtInSupported = false, requiresFfmpeg = true, mappedByMedia3Ffmpeg = true),
        CodecSupportEntry("eac3", "E-AC-3", "audio/eac3", builtInSupported = false, requiresFfmpeg = true, mappedByMedia3Ffmpeg = true),
        CodecSupportEntry("truehd", "TrueHD", "audio/true-hd", builtInSupported = false, requiresFfmpeg = true, mappedByMedia3Ffmpeg = true),
        CodecSupportEntry("dts", "DTS / DTS-HD", "audio/vnd.dts", builtInSupported = false, requiresFfmpeg = true, mappedByMedia3Ffmpeg = true),
        // Present in native libffmpegJNI.so strings for some codecs, but NOT mapped by Jellyfin FfmpegLibrary.getCodecName(mimeType) in 1.8.0+1:
        CodecSupportEntry("ape", "Monkey's Audio (APE)", "audio/ape", builtInSupported = false, requiresFfmpeg = true, mappedByMedia3Ffmpeg = false),
        CodecSupportEntry("wv", "WavPack (WV)", "audio/wv", builtInSupported = false, requiresFfmpeg = true, mappedByMedia3Ffmpeg = false),
        CodecSupportEntry("mpc", "Musepack (MPC)", "audio/musepack", builtInSupported = false, requiresFfmpeg = true, mappedByMedia3Ffmpeg = false),
        CodecSupportEntry("tta", "True Audio (TTA)", "audio/tta", builtInSupported = false, requiresFfmpeg = true, mappedByMedia3Ffmpeg = false),
        CodecSupportEntry("wma", "WMA", "audio/x-ms-wma", builtInSupported = false, requiresFfmpeg = true, mappedByMedia3Ffmpeg = false)
    )

    @Volatile
    private var cachedStatus: FfmpegRuntimeStatus? = null

    fun detect(forceRefresh: Boolean = false): FfmpegRuntimeStatus {
        if (!forceRefresh) cachedStatus?.let { return it }

        val abis = runCatching { Build.SUPPORTED_ABIS?.toList().orEmpty() }.getOrDefault(emptyList())
        val rendererPresent = runCatching {
            Class.forName(FFMPEG_RENDERER_CLASS)
            true
        }.getOrDefault(false)

        val ffmpegLibClass = runCatching { Class.forName(FFMPEG_LIBRARY_CLASS) }.getOrNull()
        val libraryReportsAvailable = runCatching {
            ffmpegLibClass?.getMethod("isAvailable")?.invoke(null) as? Boolean ?: false
        }.getOrDefault(false)

        val nativeLoaded = libraryReportsAvailable || if (rendererPresent) {
            runCatching {
                System.loadLibrary("ffmpegJNI")
                true
            }.getOrDefault(false)
        } else false

        val version = if (nativeLoaded) {
            runCatching {
                ffmpegLibClass?.getMethod("getVersion")?.invoke(null) as? String
            }.getOrNull()
        } else null

        val supportedFfmpegCodecs = if (nativeLoaded && ffmpegLibClass != null) {
            val supportsMethod = runCatching {
                ffmpegLibClass.getMethod("supportsFormat", String::class.java)
            }.getOrNull()
            if (supportsMethod != null) {
                formatMatrix
                    .filter { it.requiresFfmpeg && it.mappedByMedia3Ffmpeg }
                    .filter { entry ->
                        runCatching { supportsMethod.invoke(null, entry.mimeType) as? Boolean ?: false }
                            .getOrDefault(false)
                    }
                    .map { it.label }
            } else {
                emptyList()
            }
        } else {
            emptyList()
        }

        val detail = when {
            rendererPresent && nativeLoaded -> {
                val verPart = version?.let { " $it" }.orEmpty()
                val abiPart = if (abis.isNotEmpty()) " (${abis.joinToString()})" else ""
                val codecPart = if (supportedFfmpegCodecs.isNotEmpty()) {
                    " · Routed via FFmpeg: ${supportedFfmpegCodecs.joinToString()}"
                } else ""
                "Media3 FFmpeg decoder$verPart active$abiPart$codecPart"
            }
            rendererPresent ->
                "FFmpeg renderer class integrated, but native libffmpegJNI.so could not load on this ABI/runtime."
            else ->
                "FFmpeg decoder extension unavailable; using Android/Media3 built-in decoders."
        }

        return FfmpegRuntimeStatus(
            isRendererPresent = rendererPresent,
            isNativeLibraryLoaded = nativeLoaded,
            ffmpegVersion = version,
            supportedAbis = abis,
            availableFfmpegCodecs = supportedFfmpegCodecs,
            detail = detail
        ).also {
            cachedStatus = it
        }
    }

    fun isBuiltInFormat(extension: String): Boolean =
        formatMatrix.firstOrNull { it.extension.equals(extension, ignoreCase = true) }?.builtInSupported == true

    fun isSupportedFormat(extension: String, status: FfmpegRuntimeStatus = detect()): Boolean {
        val entry = formatMatrix.firstOrNull { it.extension.equals(extension, ignoreCase = true) } ?: return false
        return entry.builtInSupported || (entry.requiresFfmpeg && entry.mappedByMedia3Ffmpeg && status.isFullyActive)
    }

    internal fun clearCacheForTest() {
        cachedStatus = null
    }
}

