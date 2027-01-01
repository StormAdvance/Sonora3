package com.example.feature.player

import kotlin.math.abs

/**
 * Pure, unit-testable state machine for smooth seeking without jump-back flashes.
 *
 * When a user taps or finishes dragging the seek bar, ExoPlayer takes ~50–400ms to seek
 * asynchronously and emit the new position. Holding the committed target fraction until
 * playback catches up (within [catchUpTolerance]) or [holdTimeoutMs] expires prevents
 * the thumb and timestamp from jumping back to the pre-seek position.
 */
data class SeekBarState(
    val isDragging: Boolean = false,
    val dragFraction: Float = 0f,
    val pendingFraction: Float? = null,
    val pendingStartedAtMs: Long = 0L,
    val trackKey: Any? = null
) {
    fun onTrackChanged(newTrackKey: Any?): SeekBarState {
        if (newTrackKey == trackKey) return this
        return SeekBarState(trackKey = newTrackKey)
    }

    fun onDragStart(fraction: Float): SeekBarState = copy(
        isDragging = true,
        dragFraction = fraction.coerceIn(0f, 1f),
        pendingFraction = null,
        pendingStartedAtMs = 0L
    )

    fun onDragMove(fraction: Float): SeekBarState = copy(
        isDragging = true,
        dragFraction = fraction.coerceIn(0f, 1f)
    )

    fun onCommitSeek(fraction: Float, nowMs: Long): SeekBarState = copy(
        isDragging = false,
        dragFraction = fraction.coerceIn(0f, 1f),
        pendingFraction = fraction.coerceIn(0f, 1f),
        pendingStartedAtMs = nowMs
    )

    fun onDragCancel(): SeekBarState = copy(
        isDragging = false,
        pendingFraction = null,
        pendingStartedAtMs = 0L
    )

    /**
     * Clears the pending hold if playback has caught up to the target or timed out.
     */
    fun reconcileWithPlayback(
        playbackFraction: Float,
        nowMs: Long,
        catchUpTolerance: Float = DEFAULT_CATCH_UP_TOLERANCE,
        holdTimeoutMs: Long = DEFAULT_HOLD_TIMEOUT_MS
    ): SeekBarState {
        val pending = pendingFraction ?: return this
        val clamped = playbackFraction.coerceIn(0f, 1f)
        val caughtUp = abs(clamped - pending) <= catchUpTolerance
        val timedOut = (nowMs - pendingStartedAtMs) >= holdTimeoutMs
        return if (caughtUp || timedOut) {
            copy(pendingFraction = null, pendingStartedAtMs = 0L)
        } else {
            this
        }
    }

    fun resolveFraction(
        playbackFraction: Float,
        nowMs: Long,
        catchUpTolerance: Float = DEFAULT_CATCH_UP_TOLERANCE,
        holdTimeoutMs: Long = DEFAULT_HOLD_TIMEOUT_MS
    ): Float {
        if (isDragging) return dragFraction.coerceIn(0f, 1f)
        val pending = pendingFraction
        if (pending != null) {
            val clamped = playbackFraction.coerceIn(0f, 1f)
            val caughtUp = abs(clamped - pending) <= catchUpTolerance
            val timedOut = (nowMs - pendingStartedAtMs) >= holdTimeoutMs
            if (!caughtUp && !timedOut) return pending.coerceIn(0f, 1f)
        }
        return playbackFraction.coerceIn(0f, 1f)
    }

    companion object {
        const val DEFAULT_CATCH_UP_TOLERANCE = 0.025f
        const val DEFAULT_HOLD_TIMEOUT_MS = 1_200L
    }
}
