package com.example.core.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Reusable viewport alpha mask (offscreen layer + `BlendMode.DstIn` gradient) so scrolling cards
 * fade gently at the top and bottom without painting solid opaque strips over headers or glows.
 *
 * Fade smoothly disappears when already at the very top (no top fade) or very bottom (no bottom fade).
 */
fun Modifier.sonoraEdgeFade(
    topFadeHeight: Dp = 36.dp,
    bottomFadeHeight: Dp = 72.dp,
    showTopFade: () -> Boolean = { true },
    showBottomFade: () -> Boolean = { true }
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val h = size.height
        if (h <= 1f) return@drawWithContent

        val topPx = topFadeHeight.toPx().coerceIn(0f, h * 0.45f)
        val bottomPx = bottomFadeHeight.toPx().coerceIn(0f, h * 0.45f)
        val drawTop = showTopFade() && topPx > 1f
        val drawBottom = showBottomFade() && bottomPx > 1f

        if (drawTop) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = topPx
                ),
                size = androidx.compose.ui.geometry.Size(size.width, topPx),
                blendMode = BlendMode.DstIn
            )
        }
        if (drawBottom) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startY = h - bottomPx,
                    endY = h
                ),
                topLeft = androidx.compose.ui.geometry.Offset(0f, h - bottomPx),
                size = androidx.compose.ui.geometry.Size(size.width, bottomPx),
                blendMode = BlendMode.DstIn
            )
        }
    }

@Composable
fun Modifier.sonoraListEdgeFade(
    listState: LazyListState,
    topFadeHeight: Dp = 32.dp,
    bottomFadeHeight: Dp = 84.dp
): Modifier {
    val canScrollBack by remember(listState) {
        derivedStateOf { listState.canScrollBackward }
    }
    val canScrollForward by remember(listState) {
        derivedStateOf { listState.canScrollForward }
    }
    return this.sonoraEdgeFade(
        topFadeHeight = topFadeHeight,
        bottomFadeHeight = bottomFadeHeight,
        showTopFade = { canScrollBack },
        showBottomFade = { canScrollForward }
    )
}

@Composable
fun Modifier.sonoraGridEdgeFade(
    gridState: LazyGridState,
    topFadeHeight: Dp = 32.dp,
    bottomFadeHeight: Dp = 84.dp
): Modifier {
    val canScrollBack by remember(gridState) {
        derivedStateOf { gridState.canScrollBackward }
    }
    val canScrollForward by remember(gridState) {
        derivedStateOf { gridState.canScrollForward }
    }
    return this.sonoraEdgeFade(
        topFadeHeight = topFadeHeight,
        bottomFadeHeight = bottomFadeHeight,
        showTopFade = { canScrollBack },
        showBottomFade = { canScrollForward }
    )
}
