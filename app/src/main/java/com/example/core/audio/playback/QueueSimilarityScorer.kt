package com.example.core.audio.playback

import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import kotlin.math.abs
import kotlin.random.Random

data class SimilarTrackRecommendation(
    val track: TrackEntity,
    val score: Float,
    val reasons: List<String>
)

/**
 * Pure offline similarity scoring engine for "Add more songs like this" (Part 7).
 *
 * Weights (matching spec exactly):
 * - Same artist: +4
 * - Same album artist: +3
 * - Same genre: +3
 * - Each shared tag or mood: +2
 * - Year within 3 years: +2
 * - Same folder: +1
 * - High rating (>= 4 stars / 8 half-stars) or favorite: +2
 * - Skipped often (>= 3 skips and skips >= plays): -3
 * - Played in the last 2 hours: -4
 * - Small random noise: 0..1.5
 * - Max 2 songs per artist, returns top [limit] (default 10).
 */
object QueueSimilarityScorer {

    private const val TWO_HOURS_MS = 2L * 60L * 60L * 1000L

    fun scoreSimilarTracks(
        candidates: List<TrackEntity>,
        seedTracks: List<TrackEntity>,
        inQueueFingerprints: Set<String>,
        personalStates: Map<String, TrackPersonalStateEntity>,
        tagsByFp: Map<String, Set<Long>>,
        moodsByFp: Map<String, Set<Long>>,
        nowMs: Long = System.currentTimeMillis(),
        limit: Int = 10,
        maxPerArtist: Int = 2,
        random: Random = Random.Default
    ): List<SimilarTrackRecommendation> {
        if (candidates.isEmpty() || seedTracks.isEmpty()) return emptyList()

        val seedArtists = seedTracks.map { it.artist.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        val seedAlbumArtists = seedTracks.map { it.albumArtist.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        val seedGenres = seedTracks.map { it.genre.trim().lowercase() }.filter { it.isNotBlank() && it != "<unknown>" }.toSet()
        val seedFolders = seedTracks.map { it.folderPath.trim().lowercase() }.filter { it.isNotBlank() }.toSet()
        val seedYears = seedTracks.mapNotNull { it.year?.takeIf { y -> y > 0 } }
        val seedTags = seedTracks.flatMap { tagsByFp[it.fingerprint].orEmpty() }.toSet()
        val seedMoods = seedTracks.flatMap { moodsByFp[it.fingerprint].orEmpty() }.toSet()

        val scored = candidates.asSequence()
            .filter { it.fingerprint.isNotBlank() && it.fingerprint !in inQueueFingerprints }
            .map { track ->
                var score = 0f
                val reasons = mutableListOf<String>()

                val artistKey = track.artist.trim().lowercase()
                if (artistKey.isNotBlank() && artistKey in seedArtists) {
                    score += 4f
                    reasons.add("Same artist")
                }

                val albumArtistKey = track.albumArtist.trim().lowercase()
                if (albumArtistKey.isNotBlank() && albumArtistKey in seedAlbumArtists) {
                    score += 3f
                    if ("Same artist" !in reasons) reasons.add("Same album artist")
                }

                val genreKey = track.genre.trim().lowercase()
                if (genreKey.isNotBlank() && genreKey != "<unknown>" && genreKey in seedGenres) {
                    score += 3f
                    reasons.add("Same genre")
                }

                val sharedTagCount = tagsByFp[track.fingerprint].orEmpty().count { it in seedTags }
                if (sharedTagCount > 0) {
                    score += sharedTagCount * 2f
                    reasons.add(if (sharedTagCount == 1) "Shared tag" else "$sharedTagCount shared tags")
                }

                val sharedMoodCount = moodsByFp[track.fingerprint].orEmpty().count { it in seedMoods }
                if (sharedMoodCount > 0) {
                    score += sharedMoodCount * 2f
                    reasons.add(if (sharedMoodCount == 1) "Shared mood" else "$sharedMoodCount shared moods")
                }

                val trackYear = track.year?.takeIf { it > 0 }
                if (trackYear != null && seedYears.any { abs(it - trackYear) <= 3 }) {
                    score += 2f
                    reasons.add("Similar era")
                }

                val folderKey = track.folderPath.trim().lowercase()
                if (folderKey.isNotBlank() && folderKey in seedFolders) {
                    score += 1f
                    if (reasons.isEmpty()) reasons.add("Same folder")
                }

                val state = personalStates[track.fingerprint]
                if (state != null) {
                    if (state.isFavorite || state.ratingHalfStars >= 8) {
                        score += 2f
                        reasons.add(if (state.isFavorite) "Favorite" else "High rating")
                    }
                    if (state.skipCount >= 3 && state.skipCount >= state.playCount) {
                        score -= 3f
                    }
                    val lastPlayed = state.lastPlayedAtMs
                    if (lastPlayed != null && nowMs - lastPlayed in 0..TWO_HOURS_MS) {
                        score -= 4f
                    }
                }

                // Small random tie-breaking noise so suggestions stay fresh.
                score += random.nextFloat() * 1.5f

                SimilarTrackRecommendation(
                    track = track,
                    score = score,
                    reasons = reasons.ifEmpty { listOf("Fresh pick") }
                )
            }
            .sortedByDescending { it.score }
            .toList()

        val result = mutableListOf<SimilarTrackRecommendation>()
        val artistCounts = mutableMapOf<String, Int>()
        for (rec in scored) {
            if (result.size >= limit) break
            val artistKey = rec.track.artist.trim().lowercase().ifBlank { rec.track.fingerprint }
            val count = artistCounts[artistKey] ?: 0
            if (count >= maxPerArtist) continue
            artistCounts[artistKey] = count + 1
            result.add(rec)
        }
        return result
    }
}
