package com.example

import com.example.feature.player.SeekBarState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeekBarStateTest {

    @Test
    fun `drag overrides playback fraction until committed`() {
        var state = SeekBarState(trackKey = 1L)
        state = state.onDragStart(0.40f)
        assertTrue(state.isDragging)
        assertEquals(0.40f, state.resolveFraction(playbackFraction = 0.10f, nowMs = 100L), 0.0001f)

        state = state.onDragMove(1.25f) // clamps to 1.0
        assertEquals(1.0f, state.resolveFraction(playbackFraction = 0.10f, nowMs = 150L), 0.0001f)

        state = state.onDragMove(-0.20f) // clamps to 0.0
        assertEquals(0.0f, state.resolveFraction(playbackFraction = 0.50f, nowMs = 200L), 0.0001f)
    }

    @Test
    fun `tap or commit holds target until playback catches up without jumping back`() {
        var state = SeekBarState(trackKey = 10L)
        state = state.onCommitSeek(0.75f, nowMs = 1_000L)
        assertFalse(state.isDragging)
        assertNotNull(state.pendingFraction)

        // ExoPlayer still reporting old position 0.20f -> thumb stays locked at 0.75f
        assertEquals(0.75f, state.resolveFraction(playbackFraction = 0.20f, nowMs = 1_200L), 0.0001f)
        state = state.reconcileWithPlayback(playbackFraction = 0.20f, nowMs = 1_200L)
        assertEquals(0.75f, state.pendingFraction)

        // ExoPlayer catches up within tolerance (0.73f vs 0.75f) -> releases lock smoothly
        state = state.reconcileWithPlayback(playbackFraction = 0.73f, nowMs = 1_350L)
        assertNull(state.pendingFraction)
        assertEquals(0.73f, state.resolveFraction(playbackFraction = 0.73f, nowMs = 1_350L), 0.0001f)
    }

    @Test
    fun `pending hold clears after timeout even if playback stalled`() {
        var state = SeekBarState(trackKey = 5L).onCommitSeek(0.80f, nowMs = 2_000L)
        assertEquals(0.80f, state.resolveFraction(playbackFraction = 0.10f, nowMs = 2_900L), 0.0001f)

        // Timeout (default 1200ms) reached -> clears pendingFraction and follows playback
        val afterTimeout = state.reconcileWithPlayback(playbackFraction = 0.10f, nowMs = 3_250L)
        assertNull(afterTimeout.pendingFraction)
        assertEquals(0.10f, afterTimeout.resolveFraction(playbackFraction = 0.10f, nowMs = 3_250L), 0.0001f)
    }

    @Test
    fun `track change immediately snaps away pending seek and drag state`() {
        var state = SeekBarState(trackKey = 1L)
            .onDragStart(0.65f)
            .onCommitSeek(0.65f, nowMs = 500L)

        // Same track keeps pending state
        val sameTrack = state.onTrackChanged(1L)
        assertEquals(0.65f, sameTrack.pendingFraction)

        // New track resets cleanly to 0.05f playback position
        val nextTrack = state.onTrackChanged(2L)
        assertFalse(nextTrack.isDragging)
        assertNull(nextTrack.pendingFraction)
        assertEquals(0.05f, nextTrack.resolveFraction(playbackFraction = 0.05f, nowMs = 550L), 0.0001f)
    }

    @Test
    fun `drag cancel returns cleanly to live playback position`() {
        var state = SeekBarState(trackKey = 3L).onDragStart(0.90f)
        state = state.onDragCancel()
        assertFalse(state.isDragging)
        assertNull(state.pendingFraction)
        assertEquals(0.32f, state.resolveFraction(playbackFraction = 0.32f, nowMs = 100L), 0.0001f)
    }
}
