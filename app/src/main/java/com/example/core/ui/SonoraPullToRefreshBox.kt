package com.example.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalSonoraPlayerCovering

@Stable
data class SonoraLibraryRefreshController(
    val isRefreshing: Boolean = false,
    val onRefresh: () -> Unit = {}
)

val LocalSonoraLibraryRefresh = staticCompositionLocalOf { SonoraLibraryRefreshController() }

/**
 * Shared Material 3 pull-to-refresh wrapper used across Songs, Albums, Artists, Genres,
 * Folders, Favorites, Playlists, Home, and their detail pages.
 *
 * Uses [Modifier.pullToRefresh] with `enabled` so it cleanly yields to drag reordering,
 * modals, and the expanded player sheet without fighting nested scroll.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SonoraPullToRefreshBox(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isRefreshing: Boolean? = null,
    onRefresh: (() -> Unit)? = null,
    indicatorTopPadding: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val controller = LocalSonoraLibraryRefresh.current
    val playerCovering = LocalSonoraPlayerCovering.current
    val state = rememberPullToRefreshState()
    val effectiveRefreshing = isRefreshing ?: controller.isRefreshing
    val effectiveOnRefresh = onRefresh ?: controller.onRefresh
    val active = enabled && !playerCovering

    Box(
        modifier = modifier
            .fillMaxSize()
            .pullToRefresh(
                isRefreshing = effectiveRefreshing,
                state = state,
                enabled = active,
                onRefresh = effectiveOnRefresh
            )
    ) {
        content()
        PullToRefreshDefaults.Indicator(
            state = state,
            isRefreshing = effectiveRefreshing,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = indicatorTopPadding)
        )
    }
}
