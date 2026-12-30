package com.example.core.companion

import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import java.util.Calendar

/**
 * Pure JVM-testable helpers powering Part 12 offline discovery features:
 * - Song memories ("On this day")
 * - Smart resume for long tracks (>10 min)
 * - Forgotten favorites (fav or >=4 stars, unplayed 60+ days)
 * - Mood mix builder
 * - Time-of-day matching quick mix
 */
object HomeDiscoveryHelpers {
    const val LONG_TRACK_RESUME_THRESHOLD_MS = 10L * 60_000L
    const val FORGOTTEN_DAYS = 60L
    private const val DAY_MS = 86_400_000L

    fun shouldOfferLongTrackResume(durationMs: Long, lastPositionMs: Long): Boolean {
        if (durationMs < LONG_TRACK_RESUME_THRESHOLD_MS) return false
        return lastPositionMs in 5_000L until (durationMs - 10_000L)
    }

    /**
     * Notes written on the same calendar month/day in earlier years.
     */
    fun findOnThisDayNotes(
        notes: List<NoteEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<NoteEntity> {
        if (notes.isEmpty()) return emptyList()
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val targetMonth = nowCal.get(Calendar.MONTH)
        val targetDay = nowCal.get(Calendar.DAY_OF_MONTH)
        val currentYear = nowCal.get(Calendar.YEAR)
        val noteCal = Calendar.getInstance()
        return notes.filter { note ->
            noteCal.timeInMillis = note.createdAtMs
            noteCal.get(Calendar.YEAR) < currentYear &&
                noteCal.get(Calendar.MONTH) == targetMonth &&
                noteCal.get(Calendar.DAY_OF_MONTH) == targetDay
        }.sortedByDescending { it.createdAtMs }
    }

    /**
     * Favorite tracks played 3+ times that haven't been played in [minDaysUnplayed] days,
     * after the app has been used for at least 30 days.
     */
    fun findForgottenFavorites(
        tracks: List<TrackEntity>,
        personalStates: Map<String, TrackPersonalStateEntity>,
        nowMs: Long = System.currentTimeMillis(),
        minDaysUnplayed: Long = FORGOTTEN_DAYS,
        firstLaunchEpochMs: Long = 0L,
        minAppDays: Long = 30L
    ): List<TrackEntity> {
        if (tracks.isEmpty()) return emptyList()
        if (minAppDays > 0L) {
            if (firstLaunchEpochMs <= 0L || (nowMs - firstLaunchEpochMs) < minAppDays * DAY_MS) {
                return emptyList()
            }
        }
        val cutoffMs = nowMs - minDaysUnplayed * DAY_MS
        return tracks.filter { track ->
            val st = personalStates[track.fingerprint] ?: return@filter false
            if (!st.isFavorite) return@filter false
            if (st.playCount < 3) return@filter false
            val lastPlayed = st.lastPlayedAtMs
            lastPlayed != null && lastPlayed > 0L && lastPlayed <= cutoffMs
        }.sortedBy { track ->
            personalStates[track.fingerprint]?.lastPlayedAtMs ?: Long.MAX_VALUE
        }
    }

    /**
     * Builds a mood mix queue from the user's own assigned moods and intensity slider (0..100).
     */
    fun buildMoodMix(
        tracks: List<TrackEntity>,
        moodIds: Set<Long>,
        trackMoods: List<TrackMoodCrossRef>,
        personalStates: Map<String, TrackPersonalStateEntity>,
        targetEnergy: Int = 60,
        limit: Int = 40
    ): List<TrackEntity> {
        if (tracks.isEmpty()) return emptyList()
        val matchingRefs = if (moodIds.isEmpty()) {
            trackMoods
        } else {
            trackMoods.filter { it.moodId in moodIds }
        }
        val intensityByFp = matchingRefs
            .groupBy { it.fingerprint }
            .mapValues { (_, list) -> list.maxOfOrNull { it.intensity } ?: 50 }

        val candidates = if (moodIds.isNotEmpty() && intensityByFp.isNotEmpty()) {
            tracks.filter { it.fingerprint in intensityByFp }
        } else {
            tracks
        }

        return candidates.sortedByDescending { track ->
            val intensity = intensityByFp[track.fingerprint] ?: 50
            val energyScore = 100 - kotlin.math.abs(intensity - targetEnergy.coerceIn(0, 100))
            val st = personalStates[track.fingerprint]
            val favBonus = if (st?.isFavorite == true) 20 else 0
            val ratingBonus = (st?.ratingHalfStars ?: 0) * 2
            energyScore + favBonus + ratingBonus
        }.take(limit)
    }

    enum class TimeOfDayPreset(
        val greeting: String,
        val subtitle: String,
        val mixLabel: String,
        val preferredMoodNames: Set<String>
    ) {
        MORNING(
            greeting = "Good morning",
            subtitle = "Fresh tracks for your day",
            mixLabel = "Morning mix",
            preferredMoodNames = setOf("energetic", "focus")
        ),
        AFTERNOON(
            greeting = "Good afternoon",
            subtitle = "Keep the rhythm going",
            mixLabel = "Focus mix",
            preferredMoodNames = setOf("focus", "energetic")
        ),
        EVENING(
            greeting = "Good evening",
            subtitle = "Time to unwind with your music",
            mixLabel = "Evening mix",
            preferredMoodNames = setOf("calm", "nostalgic")
        ),
        LATE_NIGHT(
            greeting = "Late night listening",
            subtitle = "Calm tunes for quiet hours",
            mixLabel = "Night mix",
            preferredMoodNames = setOf("late night", "calm", "melancholic")
        )
    }

    fun timeOfDayPresetForHour(hourOfDay: Int): TimeOfDayPreset = when (hourOfDay) {
        in 5..11 -> TimeOfDayPreset.MORNING
        in 12..16 -> TimeOfDayPreset.AFTERNOON
        in 17..21 -> TimeOfDayPreset.EVENING
        else -> TimeOfDayPreset.LATE_NIGHT
    }

    fun buildTimeOfDayMix(
        tracks: List<TrackEntity>,
        moods: List<MoodEntity>,
        trackMoods: List<TrackMoodCrossRef>,
        personalStates: Map<String, TrackPersonalStateEntity>,
        preset: TimeOfDayPreset,
        limit: Int = 30
    ): List<TrackEntity> {
        if (tracks.isEmpty()) return emptyList()
        val matchedMoodIds = moods
            .filter { it.name.lowercase() in preset.preferredMoodNames }
            .mapTo(HashSet()) { it.id }
        val moodMatches = if (matchedMoodIds.isNotEmpty()) {
            buildMoodMix(tracks, matchedMoodIds, trackMoods, personalStates, targetEnergy = 65, limit = limit)
        } else emptyList()
        if (moodMatches.size >= 5) return moodMatches
        val existingFps = moodMatches.mapTo(HashSet()) { it.fingerprint }
        val remainder = tracks.filter { it.fingerprint !in existingFps }.shuffled().take(limit - moodMatches.size)
        return moodMatches + remainder
    }
}
