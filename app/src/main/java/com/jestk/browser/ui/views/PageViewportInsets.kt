package com.jestk.browser.ui.views

import com.jestk.browser.ui.components.DockTopAboveNavBar
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.viewmodel.BrowserUiState

/**
 * Space under the page viewport: [DockTopAboveNavBar], so the page ends just above the dock. Zero
 * while the dock is hidden, the keyboard is up or a video is fullscreen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun rememberPageViewportBottomPadding(uiState: BrowserUiState): Dp {
    val isFullscreen = uiState.isFullscreenCustomView
    val target = when {
        isFullscreen -> 0.dp
        WindowInsets.isImeVisible -> 0.dp
        !uiState.isBottomBarVisible -> 0.dp
        else -> DockTopAboveNavBar
    }
    val animated by animateDpAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "WebViewBottomPadding",
    )
    return if (isFullscreen) 0.dp else animated
}

/** The page viewport: the screen minus the status bar, the dock strip, the navigation bar and the keyboard. */
internal fun Modifier.pageViewportInsets(bottomPadding: Dp): Modifier = this
    .fillMaxSize()
    .statusBarsPadding()
    .padding(bottom = bottomPadding)
    .navigationBarsPadding()
    .imePadding()
