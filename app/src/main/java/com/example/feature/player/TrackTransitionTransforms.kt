package com.example.feature.player

import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.core.designsystem.TrackTransitionId
import kotlin.math.abs
import kotlin.random.Random

/**
 * Pool of concrete (non-RANDOM) track transition styles.
 */
val ConcreteTrackTransitions: List<TrackTransitionId> =
    TrackTransitionId.entries.filter { it != TrackTransitionId.RANDOM }

/**
 * Picks a random concrete transition style, never returning [previous] twice in a row
 * (unless the pool has only 1 entry).
 */
fun pickNextRandomTransition(
    previous: TrackTransitionId?,
    random: Random = Random.Default
): TrackTransitionId {
    val candidates = ConcreteTrackTransitions.filter { it != previous }
    val pool = candidates.ifEmpty { ConcreteTrackTransitions }
    return pool[random.nextInt(pool.size)]
}

/**
 * Resolves the transition style to run for a single track change.
 * When [configured] is [TrackTransitionId.RANDOM], picks a concrete style different from [previous].
 */
fun resolveTrackTransitionStyle(
    configured: TrackTransitionId,
    previous: TrackTransitionId?,
    random: Random = Random.Default
): TrackTransitionId {
    return if (configured == TrackTransitionId.RANDOM) {
        pickNextRandomTransition(previous, random)
    } else {
        configured
    }
}

/**
 * Single shared transform function used by both [QueueCoverPager] and [TrackTransitionLivePreview].
 *
 * @param style Concrete transition style (RANDOM falls back to SLIDE).
 * @param offset Normalized cover position: `0f` = centered, `+1f` = fully left, `-1f` = fully right.
 * @param isIncoming True for the entering cover, false for the exiting cover.
 * @param stageWidth Pixel width of the transition stage.
 * @param entranceScale Extra scale multiplier for sheet open/close entrance (1f for previews).
 */
fun GraphicsLayerScope.applyTrackTransition(
    style: TrackTransitionId,
    offset: Float,
    isIncoming: Boolean,
    stageWidth: Float,
    entranceScale: Float = 1f
) {
    val clamped = offset.coerceIn(-1f, 1f)
    val absOffset = abs(clamped)
    val w = size.width.coerceAtLeast(1f)
    val stage = stageWidth.coerceAtLeast(1f)

    // Always reset properties so reusing a layer after a style switch leaves no stale state.
    translationX = 0f
    translationY = 0f
    rotationX = 0f
    rotationY = 0f
    rotationZ = 0f
    transformOrigin = TransformOrigin.Center
    cameraDistance = 16f * density
    scaleX = entranceScale
    scaleY = entranceScale
    alpha = 1f

    if (absOffset < 0.001f) return

    when (style) {
        TrackTransitionId.SLIDE, TrackTransitionId.RANDOM -> {
            translationX = -clamped * stage
            val s = lerp(1f, 0.90f, absOffset) * entranceScale
            scaleX = s
            scaleY = s
            alpha = lerp(1f, 0.92f, absOffset)
        }

        TrackTransitionId.CUBE -> {
            // Pivot on the shared vertical edge between the two faces so they stay joined.
            transformOrigin = TransformOrigin(if (clamped >= 0f) 1f else 0f, 0.5f)
            translationX = -clamped * w
            rotationY = -clamped * 88f
            alpha = if (absOffset > 0.96f) 0f else lerp(1f, 0.55f, absOffset * absOffset)
        }

        TrackTransitionId.FLIP -> {
            // Flip in place; hide back face past 90 degrees.
            rotationY = clamped * 180f
            val s = lerp(1f, 0.92f, absOffset) * entranceScale
            scaleX = s
            scaleY = s
            alpha = if (absOffset > 0.5f) 0f else 1f
        }

        TrackTransitionId.SHAPE_MORPH -> {
            // Shrink to 0.6, rotate 45 degrees, and crossfade in place.
            val s = lerp(1f, 0.60f, absOffset) * entranceScale
            scaleX = s
            scaleY = s
            rotationZ = clamped * 45f
            alpha = (1f - absOffset).coerceIn(0f, 1f)
        }

        TrackTransitionId.ZOOM_THROUGH -> {
            // Outgoing grows to 1.3 and fades; incoming grows from 0.7.
            val s = if (!isIncoming) {
                lerp(1f, 1.30f, absOffset) * entranceScale
            } else {
                lerp(1f, 0.70f, absOffset) * entranceScale
            }
            scaleX = s
            scaleY = s
            alpha = (1f - absOffset).coerceIn(0f, 1f)
        }

        TrackTransitionId.CARD_TOSS -> {
            if (isIncoming) {
                // Incoming waits underneath and scales 0.85 -> 1 in place.
                val s = lerp(1f, 0.85f, absOffset) * entranceScale
                scaleX = s
                scaleY = s
                alpha = lerp(1f, 0.55f, absOffset)
            } else {
                // Outgoing flies sideways, rotates, and drops on top (zIndex handled by caller).
                translationX = -clamped * stage * 1.15f
                translationY = absOffset * 56.dp.toPx()
                rotationZ = -clamped * 24f
                val s = lerp(1f, 0.92f, absOffset) * entranceScale
                scaleX = s
                scaleY = s
                alpha = (1f - absOffset * 0.92f).coerceIn(0f, 1f)
            }
        }

        TrackTransitionId.VINYL_SWAP -> {
            // Outgoing spins 180 degrees and drops out; incoming spins in from above.
            val s = lerp(1f, 0.82f, absOffset) * entranceScale
            scaleX = s
            scaleY = s
            rotationZ = -clamped * 180f
            val travelY = stage * 0.48f
            translationY = if (!isIncoming) absOffset * travelY else -absOffset * travelY
            alpha = (1f - absOffset).coerceIn(0f, 1f)
        }

        TrackTransitionId.DISSOLVE -> {
            // Pure crossfade in place.
            alpha = (1f - absOffset).coerceIn(0f, 1f)
        }
    }
}
