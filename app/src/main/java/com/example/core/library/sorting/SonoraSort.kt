package com.example.core.library.sorting

import com.example.core.audio.playback.QueueItem
import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.FolderSummary
import com.example.core.library.data.db.GroupSummary
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity

enum class SortField(val id: String, val label: String) {
    TITLE("title", "Title"),
    ARTIST("artist", "Artist"),
    ALBUM("album", "Album"),
    ALBUM_ARTIST("album_artist", "Album artist"),
    YEAR("year", "Year"),
    ARTIST_YEAR("artist_year", "Artist & Year"),
    GENRE("genre", "Genre"),
    TRACK_NUMBER("track_number", "Track number"),
    DURATION("duration", "Duration"),
    DATE_ADDED("date_added", "Date added"),
    DATE_MODIFIED("date_modified", "Date modified"),
    PLAY_COUNT("play_count", "Play count"),
    LAST_PLAYED("last_played", "Last played"),
    RATING("rating", "Rating"),
    FILE_NAME("file_name", "File name"),
    FOLDER("folder", "Folder"),
    FILE_SIZE("file_size", "File size"),
    BITRATE("bitrate", "Bitrate"),
    TRACK_COUNT("track_count", "Song count"),
    CUSTOM("custom", "Custom order");

    companion object {
        fun fromId(id: String?): SortField =
            entries.firstOrNull { it.id == id } ?: TITLE
    }
}

data class ListSortOption(
    val field: SortField = SortField.TITLE,
    val ascending: Boolean = true
) {
    fun encode(): String = "${field.id}:${if (ascending) "asc" else "desc"}"

    companion object {
        fun decode(raw: String?, default: ListSortOption = ListSortOption()): ListSortOption {
            if (raw.isNullOrBlank()) return default
            val parts = raw.split(":")
            val field = SortField.fromId(parts.getOrNull(0))
            val asc = when (parts.getOrNull(1)) {
                "desc" -> false
                "asc" -> true
                else -> default.ascending
            }
            return ListSortOption(field, asc)
        }
    }
}

/**
 * Stable DataStore list keys so every screen remembers its own sort field and direction independently.
 */
object SortListKeys {
    const val SONGS = "songs"
    const val ALBUMS = "albums"
    const val ARTISTS = "artists"
    const val GENRES = "genres"
    const val FOLDERS = "folders"
    const val PLAYLISTS = "playlists"
    const val LIKED = "liked"
    const val SEARCH = "search"
    const val QUEUE = "queue"
    fun playlist(id: Long): String = "playlist:$id"
    fun album(name: String): String = "album:$name"
    fun artist(name: String): String = "artist:$name"
    fun genre(name: String): String = "genre:$name"
    fun folder(path: String): String = "folder:$path"
    fun systemCollection(id: String): String = "sys:$id"

    private val allTrackFieldsWithoutCustom = listOf(
        SortField.TITLE,
        SortField.ARTIST,
        SortField.ALBUM,
        SortField.ALBUM_ARTIST,
        SortField.YEAR,
        SortField.ARTIST_YEAR,
        SortField.GENRE,
        SortField.TRACK_NUMBER,
        SortField.DURATION,
        SortField.DATE_ADDED,
        SortField.DATE_MODIFIED,
        SortField.PLAY_COUNT,
        SortField.LAST_PLAYED,
        SortField.RATING,
        SortField.FILE_NAME,
        SortField.FOLDER,
        SortField.FILE_SIZE,
        SortField.BITRATE
    )

    private val allTrackFieldsWithCustom = listOf(SortField.CUSTOM) + allTrackFieldsWithoutCustom

    /**
     * Ensures main Songs tab NEVER uses Custom order (falls back to Title if previously saved).
     */
    fun sanitizeOption(listKey: String, option: ListSortOption): ListSortOption {
        val allowed = availableFieldsFor(listKey)
        if (option.field in allowed) return option
        return if (listKey == SONGS && option.field == SortField.CUSTOM) {
            ListSortOption(SortField.TITLE, option.ascending)
        } else {
            defaultOptionFor(listKey)
        }
    }

    fun availableFieldsFor(listKey: String): List<SortField> = when {
        listKey == SONGS -> allTrackFieldsWithoutCustom
        listKey == QUEUE ||
            listKey == LIKED ||
            listKey.startsWith("playlist:") ||
            listKey.startsWith("album:") ||
            listKey.startsWith("artist:") ||
            listKey.startsWith("genre:") ||
            listKey.startsWith("folder:") ||
            listKey.startsWith("sys:") -> allTrackFieldsWithCustom
        listKey == ALBUMS -> listOf(
            SortField.TITLE,
            SortField.ARTIST,
            SortField.YEAR,
            SortField.ARTIST_YEAR,
            SortField.TRACK_COUNT,
            SortField.DURATION
        )
        listKey == PLAYLISTS -> listOf(
            SortField.CUSTOM,
            SortField.TITLE,
            SortField.TRACK_COUNT,
            SortField.DATE_ADDED,
            SortField.DATE_MODIFIED
        )
        listKey == ARTISTS || listKey == GENRES || listKey == FOLDERS -> listOf(
            SortField.TITLE,
            SortField.TRACK_COUNT
        )
        else -> allTrackFieldsWithCustom
    }

    fun defaultOptionFor(listKey: String): ListSortOption = when {
        listKey == QUEUE || listKey == PLAYLISTS || listKey.startsWith("playlist:") -> ListSortOption(SortField.CUSTOM, true)
        listKey.startsWith("album:") -> ListSortOption(SortField.TRACK_NUMBER, true)
        listKey == "sys:recently_added" -> ListSortOption(SortField.DATE_ADDED, false)
        listKey.startsWith("sys:") && listKey != "sys:favorites" -> ListSortOption(SortField.CUSTOM, true)
        listKey == ALBUMS -> ListSortOption(SortField.TITLE, true)
        listKey == SONGS -> ListSortOption(SortField.TITLE, true)
        else -> ListSortOption(SortField.TITLE, true)
    }
}

object SonoraSorter {

    fun sortTracks(
        tracks: List<TrackEntity>,
        option: ListSortOption,
        personalStates: Map<String, TrackPersonalStateEntity> = emptyMap(),
        customOrderKeys: List<String> = emptyList()
    ): List<TrackEntity> {
        if (tracks.size <= 1) return tracks
        if (option.field == SortField.CUSTOM) {
            if (customOrderKeys.isEmpty()) return tracks
            val rank = customOrderKeys.withIndex().associate { (i, key) -> key to i }
            val ordered = tracks.sortedWith(
                compareBy<TrackEntity> { rank[it.fingerprint] ?: Int.MAX_VALUE }
            )
            return if (option.ascending) ordered else ordered.reversed()
        }
        val comparator: Comparator<TrackEntity> = when (option.field) {
            SortField.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.ARTIST -> compareBy<TrackEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.displayArtist }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy { it.discNumber ?: 1 }
                .thenBy { it.trackNumber ?: Int.MAX_VALUE }
            SortField.ALBUM -> compareBy<TrackEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy { it.discNumber ?: 1 }
                .thenBy { it.trackNumber ?: Int.MAX_VALUE }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.ALBUM_ARTIST -> compareBy<TrackEntity, String>(String.CASE_INSENSITIVE_ORDER) {
                it.albumArtist.ifBlank { it.displayArtist }
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy { it.trackNumber ?: Int.MAX_VALUE }
            SortField.YEAR -> compareBy<TrackEntity> { it.year ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy { it.trackNumber ?: Int.MAX_VALUE }
            SortField.ARTIST_YEAR -> compareBy<TrackEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.displayArtist }
                .thenBy { it.year ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy { it.trackNumber ?: Int.MAX_VALUE }
            SortField.GENRE -> compareBy<TrackEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.genre }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.TRACK_NUMBER -> compareBy<TrackEntity> { it.discNumber ?: 1 }
                .thenBy { it.trackNumber ?: Int.MAX_VALUE }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DURATION -> compareBy<TrackEntity> { it.durationMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DATE_ADDED -> compareBy<TrackEntity> { it.dateAddedEpochSec }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DATE_MODIFIED -> compareBy<TrackEntity> { it.lastModifiedMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.PLAY_COUNT -> compareBy<TrackEntity> { personalStates[it.fingerprint]?.playCount ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.LAST_PLAYED -> compareBy<TrackEntity> { personalStates[it.fingerprint]?.lastPlayedAtMs ?: 0L }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.RATING -> compareBy<TrackEntity> { personalStates[it.fingerprint]?.ratingHalfStars ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.FILE_NAME -> compareBy<TrackEntity, String>(String.CASE_INSENSITIVE_ORDER) {
                it.displayName.ifBlank { it.filePath.substringAfterLast('/') }
            }
            SortField.FOLDER -> compareBy<TrackEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.folderName }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.FILE_SIZE -> compareBy<TrackEntity> { it.sizeBytes }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.BITRATE -> compareBy<TrackEntity> { it.bitrateKbps ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.TRACK_COUNT, SortField.CUSTOM -> return tracks
        }
        return tracks.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortQueueItems(items: List<QueueItem>, option: ListSortOption): List<QueueItem> {
        if (option.field == SortField.CUSTOM || items.size <= 1) return items
        val comparator: Comparator<QueueItem> = when (option.field) {
            SortField.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.ARTIST, SortField.ALBUM_ARTIST -> compareBy<QueueItem, String>(String.CASE_INSENSITIVE_ORDER) {
                it.artist.ifBlank { "Unknown artist" }
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.ALBUM -> compareBy<QueueItem, String>(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.YEAR -> compareBy<QueueItem> { it.year ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SortField.ARTIST_YEAR -> compareBy<QueueItem, String>(String.CASE_INSENSITIVE_ORDER) {
                it.artist.ifBlank { "Unknown artist" }
            }.thenBy { it.year ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DURATION -> compareBy<QueueItem> { it.durationMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DATE_ADDED -> compareBy<QueueItem> { it.dateAddedEpochSec }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DATE_MODIFIED -> compareBy<QueueItem> { it.lastModifiedMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.FILE_NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.filePath.substringAfterLast('/') }
            SortField.FOLDER -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.filePath.substringBeforeLast('/') }
            SortField.FILE_SIZE -> compareBy { it.sizeBytes }
            SortField.BITRATE -> compareBy { it.bitrateKbps ?: 0 }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
        }
        return items.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortAlbums(albums: List<AlbumSummary>, option: ListSortOption): List<AlbumSummary> {
        if (albums.size <= 1) return albums
        val comparator: Comparator<AlbumSummary> = when (option.field) {
            SortField.ARTIST -> compareBy<AlbumSummary, String>(String.CASE_INSENSITIVE_ORDER) {
                it.albumArtist.ifBlank { "Unknown artist" }
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SortField.YEAR -> compareBy<AlbumSummary> { it.maxYear ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SortField.ARTIST_YEAR -> compareBy<AlbumSummary, String>(String.CASE_INSENSITIVE_ORDER) {
                it.albumArtist.ifBlank { "Unknown artist" }
            }.thenBy { it.maxYear ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SortField.TRACK_COUNT -> compareBy<AlbumSummary> { it.trackCount }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SortField.DURATION -> compareBy<AlbumSummary> { it.totalDurationMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.album }
        }
        return albums.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortArtists(artists: List<ArtistSummary>, option: ListSortOption): List<ArtistSummary> {
        if (artists.size <= 1) return artists
        val comparator: Comparator<ArtistSummary> = when (option.field) {
            SortField.TRACK_COUNT -> compareBy<ArtistSummary> { it.trackCount }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name.ifBlank { "Unknown artist" } }
        }
        return artists.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortGroups(groups: List<GroupSummary>, option: ListSortOption): List<GroupSummary> {
        if (groups.size <= 1) return groups
        val comparator: Comparator<GroupSummary> = when (option.field) {
            SortField.TRACK_COUNT -> compareBy<GroupSummary> { it.trackCount }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        return groups.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortFolders(folders: List<FolderSummary>, option: ListSortOption): List<FolderSummary> {
        if (folders.size <= 1) return folders
        val comparator: Comparator<FolderSummary> = when (option.field) {
            SortField.TRACK_COUNT -> compareBy<FolderSummary> { it.trackCount }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.folderName }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.folderName }
        }
        return folders.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortPlaylists(
        playlists: List<PlaylistSummary>,
        option: ListSortOption,
        customOrderIds: List<Long> = emptyList(),
        resolvedCounts: Map<Long, Int> = emptyMap()
    ): List<PlaylistSummary> {
        if (playlists.size <= 1) return playlists
        if (option.field == SortField.CUSTOM) {
            if (customOrderIds.isEmpty()) return playlists
            val rank = customOrderIds.withIndex().associate { (i, id) -> id to i }
            return playlists.sortedWith(
                compareBy<PlaylistSummary> { rank[it.id] ?: Int.MAX_VALUE }
                    .thenByDescending { it.isPinned }
                    .thenByDescending { it.updatedAtMs }
            )
        }
        val comparator: Comparator<PlaylistSummary> = when (option.field) {
            SortField.TRACK_COUNT -> compareBy<PlaylistSummary> { resolvedCounts[it.id] ?: it.trackCount }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.DATE_ADDED -> compareBy<PlaylistSummary> { it.createdAtMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.DATE_MODIFIED -> compareBy<PlaylistSummary> { it.updatedAtMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        return playlists.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }
}

val TrackEntity.displayArtist: String
    get() = artist.takeIf { it.isNotBlank() && !it.all(Char::isDigit) && !it.equals("<unknown>", true) }
        ?: "Unknown artist"

val TrackEntity.displayAlbum: String
    get() = album.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
        ?: "Unknown album"

val TrackEntity.subtitleLine: String
    get() = "$displayArtist • $displayAlbum"
