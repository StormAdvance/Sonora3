package com.example.core.audio.playback

import kotlin.math.abs

/**
 * Holds a requested seek target as the displayed position until the player confirms
 * the seek via a position discontinuity AND reports a position within [toleranceMs],
 * or until [timeoutMs] expires.
 *
 * A newer seek immediately replaces any pending hold. Clearing on track change ensures
 * a stale seek target never leaks onto the next song.
 */
class SeekHoldTracker(
    private val toleranceMs: Long = DEFAULT_TOLERANCE_MS,
    private val timeoutMs: Long = DEFAULT_TIMEOUT_MS
) {
    var pendingTargetMs: Long? = null
        private set
    private var requestedAtMs: Long = 0L
    private var sawDiscontinuity: Boolean = false

    fun onSeekRequested(targetMs: Long, nowMs: Long) {
        pendingTargetMs = targetMs.coerceAtLeast(0L)
        requestedAtMs = nowMs
        sawDiscontinuity = false
    }

    fun onSeekDiscontinuity() {
        if (pendingTargetMs != null) {
            sawDiscontinuity = true
        }
    }

    fun clear() {
        pendingTargetMs = null
        requestedAtMs = 0L
        sawDiscontinuity = false
    }

    fun resolveDisplayPosition(reportedPosMs: Long, nowMs: Long): Long {
        val target = pendingTargetMs ?: return reportedPosMs
        if (nowMs - requestedAtMs >= timeoutMs) {
            clear()
            return reportedPosMs
        }
        if (sawDiscontinuity && abs(reportedPosMs - target) <= toleranceMs) {
            clear()
            return reportedPosMs
        }
        return target
    }

    companion object {
        const val DEFAULT_TOLERANCE_MS = 1_500L
        const val DEFAULT_TIMEOUT_MS = 2_000L
    }
}

/**
 * Pure helper for detecting whether the active track changed between player snapshots.
 * Always compares by [QueueItem.instanceId], NEVER by queue index, so reorders/adds/removes
 * do not falsely trigger track-change side effects (like STOP_AFTER_TRACK).
 */
data class TrackTransitionDecision(
    val trackChanged: Boolean,
    val moveForward: Boolean
)

fun evaluateTrackTransition(
    previousInstanceId: Long,
    previousIndex: Int,
    previousForward: Boolean,
    currentQueue: List<QueueItem>,
    currentIndex: Int
): TrackTransitionDecision {
    val activeId = currentQueue.getOrNull(currentIndex)?.instanceId ?: -1L
    if (previousInstanceId == -1L || activeId == -1L) {
        return TrackTransitionDecision(trackChanged = false, moveForward = previousForward)
    }
    if (previousInstanceId == activeId) {
        return TrackTransitionDecision(trackChanged = false, moveForward = previousForward)
    }
    val oldItemNewIndex = currentQueue.indexOfFirst { it.instanceId == previousInstanceId }
    val forward = when {
        oldItemNewIndex >= 0 -> currentIndex >= oldItemNewIndex
        previousIndex >= 0 -> currentIndex >= previousIndex
        else -> true
    }
    return TrackTransitionDecision(trackChanged = true, moveForward = forward)
}
