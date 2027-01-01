package com.example.core.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Snapshot passed down during tab switches so only items already visible within
 * the first frame window of a switch stagger in — items composed later while
 * scrolling always appear immediately at rest.
 */
@Stable
data class TabEntranceState(
    val epoch: Int = 0,
    val switchStartElapsedMs: Long = 0L,
    val reduceMotion: Boolean = false
)

val LocalSonoraTabEntranceState = compositionLocalOf { TabEntranceState() }

private const val INITIAL_VISIBLE_WINDOW_MS = 180L
private const val STAGGER_STEP_MS = 25L
private const val MAX_STAGGER_DELAY_MS = 200L

/**
 * Shared modifier for top-to-bottom staggered tab entrance:
 * - 24dp upward rise, fade 0->1, scale 0.94->1.0
 * - ~25ms stagger per item, total sequence under 400ms
 * - Spring overshoot (~0.6 damping) when motion is enabled; plain fade under reduceMotion
 * - Reads animation progress strictly in graphicsLayer (zero per-frame recomposition)
 */
@Composable
fun Modifier.sonoraTabEntranceItem(
    index: Int,
    state: TabEntranceState = LocalSonoraTabEntranceState.current
): Modifier {
    if (state.epoch == 0) return this
    val shouldAnimate = remember(state.epoch) {
        val elapsed = SystemClock.elapsedRealtime() - state.switchStartElapsedMs
        elapsed in 0L..INITIAL_VISIBLE_WINDOW_MS
    }
    if (!shouldAnimate) return this

    val density = LocalDensity.current
    val risePx = remember(density) { with(density) { 24.dp.toPx() } }
    val progress = remember(state.epoch) { Animatable(0f) }

    LaunchedEffect(state.epoch) {
        val delayMs = if (state.reduceMotion) 0L
        else (index.coerceAtLeast(0) * STAGGER_STEP_MS).coerceAtMost(MAX_STAGGER_DELAY_MS)
        if (delayMs > 0L) delay(delayMs)
        if (state.reduceMotion) {
            progress.animateTo(1f, animationSpec = tween(durationMillis = 150))
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 420f)
            )
        }
    }

    return this.graphicsLayer {
        val p = progress.value
        alpha = p.coerceIn(0f, 1f)
        if (!state.reduceMotion) {
            translationY = (1f - p) * risePx
            val sc = 0.94f + 0.06f * p
            scaleX = sc
            scaleY = sc
        }
    }
}
