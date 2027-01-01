package com.example.core.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.example.core.library.data.prefs.LibraryDensityStep

/**
 * Pure helper converting a cumulative pinch zoom ratio into a density step delta.
 * Spread (> 1.24f) returns -1 (larger / fewer columns);
 * Pinch (< 0.80f) returns +1 (smaller / more columns);
 * otherwise returns 0.
 */
fun pinchZoomToDensityDelta(cumulativeZoom: Float): Int = when {
    cumulativeZoom >= 1.24f -> -1
    cumulativeZoom <= 0.80f -> 1
    else -> 0
}

/**
 * Two-finger pinch detector for library lists and grids.
 * Never intercepts or consumes single-finger scroll, swipe, tap, or selection gestures.
 * Observes pointers in [PointerEventPass.Initial] only when 2+ pointers are down.
 */
fun Modifier.sonoraPinchDensity(
    currentStep: LibraryDensityStep,
    enabled: Boolean = true,
    onStepChange: (LibraryDensityStep) -> Unit
): Modifier = composed {
    if (!enabled) return@composed this
    val haptic = LocalHapticFeedback.current
    val latestStep by rememberUpdatedState(currentStep)
    val latestOnChange by rememberUpdatedState(onStepChange)

    this.pointerInput(enabled) {
        awaitEachGesture {
            var cumulativeZoom = 1f
            var activeStep = latestStep
            var pinchStarted = false

            while (true) {
                val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                val pressedCount = event.changes.count { it.pressed }
                if (pressedCount == 0) {
                    break
                }
                if (pressedCount >= 2) {
                    if (!pinchStarted) {
                        pinchStarted = true
                        activeStep = latestStep
                        cumulativeZoom = 1f
                    }
                    val zoom = event.calculateZoom()
                    if (zoom != 1f && zoom.isFinite()) {
                        cumulativeZoom *= zoom
                        val delta = pinchZoomToDensityDelta(cumulativeZoom)
                        if (delta != 0) {
                            val next = if (delta < 0) activeStep.larger() else activeStep.smaller()
                            if (next != activeStep) {
                                activeStep = next
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                latestOnChange(next)
                            }
                            cumulativeZoom = 1f
                        }
                    }
                    // Consume only while 2+ fingers are actively pinching so list doesn't scroll/select
                    event.changes.forEach { if (it.pressed) it.consume() }
                } else if (pinchStarted) {
                    // One finger lifted during pinch; swallow remaining release so no stray click fires
                    event.changes.forEach { it.consume() }
                }
            }
        }
    }
}
