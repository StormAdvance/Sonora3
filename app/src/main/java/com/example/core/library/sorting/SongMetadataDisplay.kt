package com.example.core.library.sorting

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import com.example.core.audio.playback.QueueItem
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import org.json.JSONArray
import org.json.JSONObject
import java.text.DateFormat
import java.util.Date

/**
 * Configurable metadata fields for song rows and Now Playing information block (Part 5).
 */
enum class SongMetadataField(
    val id: String,
    val label: String,
    val shortExample: String
) {
    TITLE("title", "Title", "All The Way Up"),
    ARTIST("artist", "Artist", "Welshly Arms"),
    ALBUM("album", "Album", "No Place Is Home"),
    ALBUM_ARTIST("album_artist", "Album artist", "Welshly Arms"),
    GENRE("genre", "Genre", "Rock"),
    YEAR("year", "Year", "2018"),
    TRACK_NUMBER("track_number", "Track / disc #", "1-03"),
    COMPOSER("composer", "Composer", "Sam Getz"),
    DURATION("duration", "Duration", "3:53"),
    FORMAT_QUALITY("format_quality", "Format & quality", "FLAC · 96kHz"),
    FORMAT("format", "Format", "FLAC"),
    BITRATE("bitrate", "Bitrate", "1411 kbps"),
    SAMPLE_RATE("sample_rate", "Sample rate", "96 kHz"),
    FILE_SIZE("file_size", "File size", "42.3 MB"),
    FOLDER("folder", "Folder", "Music/Rock"),
    PLAY_COUNT("play_count", "Play count", "14 plays"),
    LAST_PLAYED("last_played", "Last played", "Today"),
    DATE_ADDED("date_added", "Date added", "Dec 2026"),
    TAGS("tags", "Tags", "Road Trip"),
    MOODS("moods", "Moods", "Energetic"),
    PERSONAL_NOTE("personal_note", "Personal note", "Great chorus"),
    RATING("rating", "Personal rating", "★ 4.5");

    companion object {
        fun fromId(id: String?): SongMetadataField? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

/**
 * User-configurable display order and placement for song card metadata tags.
 * Supports multiple tags in both slots with independent ordering.
 */
@Immutable
data class SongMetadataDisplayConfig(
    val nextToTitle: List<SongMetadataField> = emptyList(),
    val underTitle: List<SongMetadataField> = listOf(SongMetadataField.ARTIST, SongMetadataField.ALBUM)
) {
    fun toJson(): String = JSONObject().apply {
        put("nextToTitle", JSONArray(nextToTitle.map { it.id }))
        put("underTitle", JSONArray(underTitle.map { it.id }))
    }.toString()

    fun formatNextToTitleBadges(
        track: TrackEntity,
        personalState: TrackPersonalStateEntity? = null,
        suppressPlayCount: Boolean = false
    ): List<String> = nextToTitle.mapNotNull { field ->
        if (suppressPlayCount && field == SongMetadataField.PLAY_COUNT) null
        else formatField(field, track, personalState)
    }

    fun formatUnderTitleLine(
        track: TrackEntity,
        personalState: TrackPersonalStateEntity? = null,
        suppressPlayCount: Boolean = false
    ): String {
        val parts = underTitle.mapNotNull { field ->
            if (suppressPlayCount && field == SongMetadataField.PLAY_COUNT) null
            else formatField(field, track, personalState)
        }
        return parts.joinToString(" • ")
    }

    fun formatQueueNextToTitleBadges(
        item: QueueItem,
        personalState: TrackPersonalStateEntity? = null,
        genre: String = ""
    ): List<String> = nextToTitle.mapNotNull { field ->
        formatQueueField(field, item, personalState, genre)
    }

    fun formatQueueUnderTitleLine(
        item: QueueItem,
        personalState: TrackPersonalStateEntity? = null,
        genre: String = ""
    ): String {
        val parts = underTitle.mapNotNull { field ->
            formatQueueField(field, item, personalState, genre)
        }
        return parts.joinToString(" • ")
    }

    companion object {
        val Default = SongMetadataDisplayConfig()

        fun fromJson(raw: String?): SongMetadataDisplayConfig {
            if (raw.isNullOrBlank()) return Default
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return Default
            val nextArr = obj.optJSONArray("nextToTitle")
            val underArr = obj.optJSONArray("underTitle")
            val nextList = if (nextArr != null) {
                (0 until nextArr.length())
                    .mapNotNull { SongMetadataField.fromId(nextArr.optString(it)) }
                    .distinct()
            } else {
                Default.nextToTitle
            }
            val underList = if (underArr != null) {
                (0 until underArr.length())
                    .mapNotNull { SongMetadataField.fromId(underArr.optString(it)) }
                    .distinct()
            } else {
                Default.underTitle
            }
            return SongMetadataDisplayConfig(
                nextToTitle = nextList,
                underTitle = underList
            )
        }

        fun formatField(
            field: SongMetadataField,
            track: TrackEntity,
            personalState: TrackPersonalStateEntity? = null,
            tagsText: String? = null,
            moodsText: String? = null,
            noteText: String? = null
        ): String? = when (field) {
            SongMetadataField.TITLE -> track.title.ifBlank { track.displayName }.takeIf { it.isNotBlank() }
            SongMetadataField.ARTIST -> track.displayArtist.takeIf { it.isNotBlank() }
            SongMetadataField.ALBUM -> track.displayAlbum.takeIf { it.isNotBlank() }
            SongMetadataField.ALBUM_ARTIST -> track.albumArtist.trim().takeIf { it.isNotBlank() }
            SongMetadataField.YEAR -> track.year?.takeIf { it > 0 }?.toString()
            SongMetadataField.DURATION -> track.durationMs.takeIf { it > 0L }?.let(::formatCompactDuration)
            SongMetadataField.PLAY_COUNT -> {
                val count = personalState?.playCount ?: 0
                if (count == 1) "1 play" else "$count plays"
            }
            SongMetadataField.LAST_PLAYED -> personalState?.lastPlayedAtMs?.takeIf { it > 0L }?.let(::formatShortDate)
            SongMetadataField.DATE_ADDED -> track.dateAddedEpochSec.takeIf { it > 0L }?.let { formatShortDate(it * 1000L) }
            SongMetadataField.GENRE -> track.genre.trim().takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
            SongMetadataField.COMPOSER -> track.composer.trim().takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
            SongMetadataField.FORMAT_QUALITY -> buildFormatLabel(
                ext = track.formatExtension,
                bitDepth = track.bitDepth,
                sampleRateHz = track.sampleRateHz,
                bitrateKbps = track.bitrateKbps
            )
            SongMetadataField.FORMAT -> track.formatExtension.trim().uppercase().takeIf { it.isNotBlank() }
            SongMetadataField.BITRATE -> track.bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" }
            SongMetadataField.SAMPLE_RATE -> track.sampleRateHz?.takeIf { it > 0 }?.let(::formatSampleRate)
            SongMetadataField.FILE_SIZE -> track.sizeBytes.takeIf { it > 0L }?.let(::formatFileSizeMb)
            SongMetadataField.RATING -> {
                val halfStars = personalState?.ratingHalfStars ?: 0
                if (halfStars <= 0) null
                else {
                    val value = halfStars / 2f
                    if (halfStars % 2 == 0) "★ ${value.toInt()}" else "★ $value"
                }
            }
            SongMetadataField.TRACK_NUMBER -> formatTrackDisc(track.discNumber, track.trackNumber)
            SongMetadataField.FOLDER -> track.folderName.trim().takeIf { it.isNotBlank() }
            SongMetadataField.TAGS -> tagsText?.takeIf { it.isNotBlank() }
            SongMetadataField.MOODS -> moodsText?.takeIf { it.isNotBlank() }
            SongMetadataField.PERSONAL_NOTE -> noteText?.takeIf { it.isNotBlank() }
        }

        fun formatQueueField(
            field: SongMetadataField,
            item: QueueItem,
            personalState: TrackPersonalStateEntity? = null,
            genre: String = "",
            composer: String = "",
            albumArtist: String = "",
            trackNumber: Int? = null,
            discNumber: Int? = null,
            tagsText: String? = null,
            moodsText: String? = null,
            noteText: String? = null
        ): String? = when (field) {
            SongMetadataField.TITLE -> item.title.trim().takeIf { it.isNotBlank() }
            SongMetadataField.ARTIST -> item.artist.trim().ifBlank { "Unknown artist" }
            SongMetadataField.ALBUM -> item.album.trim().ifBlank { "Unknown album" }
            SongMetadataField.ALBUM_ARTIST -> albumArtist.trim().takeIf { it.isNotBlank() }
            SongMetadataField.YEAR -> item.year?.takeIf { it > 0 }?.toString()
            SongMetadataField.DURATION -> item.durationMs.takeIf { it > 0L }?.let(::formatCompactDuration)
            SongMetadataField.PLAY_COUNT -> {
                val count = personalState?.playCount ?: 0
                if (count == 1) "1 play" else "$count plays"
            }
            SongMetadataField.LAST_PLAYED -> personalState?.lastPlayedAtMs?.takeIf { it > 0L }?.let(::formatShortDate)
            SongMetadataField.DATE_ADDED -> item.dateAddedEpochSec.takeIf { it > 0L }?.let { formatShortDate(it * 1000L) }
            SongMetadataField.GENRE -> genre.trim().takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
            SongMetadataField.COMPOSER -> composer.trim().takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
            SongMetadataField.FORMAT_QUALITY -> buildFormatLabel(
                ext = item.formatExtension,
                bitDepth = null,
                sampleRateHz = item.sampleRateHz,
                bitrateKbps = item.bitrateKbps
            )
            SongMetadataField.FORMAT -> item.formatExtension.trim().uppercase().takeIf { it.isNotBlank() }
            SongMetadataField.BITRATE -> item.bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" }
            SongMetadataField.SAMPLE_RATE -> item.sampleRateHz?.takeIf { it > 0 }?.let(::formatSampleRate)
            SongMetadataField.FILE_SIZE -> item.sizeBytes.takeIf { it > 0L }?.let(::formatFileSizeMb)
            SongMetadataField.RATING -> {
                val halfStars = personalState?.ratingHalfStars ?: 0
                if (halfStars <= 0) null
                else {
                    val value = halfStars / 2f
                    if (halfStars % 2 == 0) "★ ${value.toInt()}" else "★ $value"
                }
            }
            SongMetadataField.TRACK_NUMBER -> formatTrackDisc(discNumber, trackNumber)
            SongMetadataField.FOLDER -> item.filePath.substringBeforeLast('/', "").substringAfterLast('/').takeIf { it.isNotBlank() }
            SongMetadataField.TAGS -> tagsText?.takeIf { it.isNotBlank() }
            SongMetadataField.MOODS -> moodsText?.takeIf { it.isNotBlank() }
            SongMetadataField.PERSONAL_NOTE -> noteText?.takeIf { it.isNotBlank() }
        }

        private fun formatTrackDisc(disc: Int?, track: Int?): String? {
            if (track == null || track <= 0) return null
            return if (disc != null && disc > 1) "$disc-${track.toString().padStart(2, '0')}" else "#$track"
        }

        private fun formatSampleRate(hz: Int): String =
            if (hz % 1000 == 0) "${hz / 1000} kHz" else "%.1f kHz".format(hz / 1000.0)

        private fun formatFileSizeMb(bytes: Long): String {
            val mb = bytes / (1024.0 * 1024.0)
            return if (mb >= 100.0) "%.0f MB".format(mb) else "%.1f MB".format(mb)
        }

        private fun formatShortDate(epochMs: Long): String = runCatching {
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(epochMs))
        }.getOrDefault("")

        private fun buildFormatLabel(
            ext: String,
            bitDepth: Int?,
            sampleRateHz: Int?,
            bitrateKbps: Int?
        ): String? {
            val cleanExt = ext.trim().uppercase()
            val parts = mutableListOf<String>()
            if (cleanExt.isNotBlank()) parts.add(cleanExt)
            if (bitDepth != null && bitDepth > 0) parts.add("${bitDepth}-bit")
            if (sampleRateHz != null && sampleRateHz > 0) {
                parts.add(formatSampleRate(sampleRateHz))
            } else if (bitrateKbps != null && bitrateKbps > 0) {
                parts.add("${bitrateKbps}k")
            }
            return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
        }

        private fun formatCompactDuration(ms: Long): String {
            val totalSec = (ms / 1000L).coerceAtLeast(0L)
            val mins = totalSec / 60L
            val secs = totalSec % 60L
            return if (mins >= 60L) {
                "%d:%02d:%02d".format(mins / 60L, mins % 60L, secs)
            } else {
                "%d:%02d".format(mins, secs)
            }
        }
    }
}

val LocalSongMetadataDisplayConfig = compositionLocalOf { SongMetadataDisplayConfig.Default }
val LocalPersonalStatesByFp = compositionLocalOf<Map<String, TrackPersonalStateEntity>> { emptyMap() }
