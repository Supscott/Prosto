package com.jestk.browser.ui.views

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.ui.app.DockChrome
import com.jestk.browser.ui.app.pageChrome
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** How long the dock takes to slide back in. */
private const val DOCK_RETURN_MS = 260

/**
 * Space between the system bars and the page viewport: [pageChrome], so the page starts and ends next
 * to the dock and the address bar. Zero while they are hidden, the keyboard is up or a video is fullscreen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun rememberPageViewportPadding(uiState: BrowserUiState): DockChrome {
    val isFullscreen = uiState.isFullscreenCustomView
    val target = when {
        isFullscreen -> DockChrome.None
        WindowInsets.isImeVisible -> DockChrome.None
        !uiState.isBottomBarVisible -> DockChrome.None
        else -> uiState.pageChrome()
    }
    // The top edge moves in one step, as each move costs the page a frame of scrolling (see
    // [HoldPageStill]): up as the dock starts to leave, down once the returning dock covers the strip.
    val top = animatedViewportEdge(target.top, snap(if (target.top > 0.dp) DOCK_RETURN_MS else 0), "WebViewTopPadding")
    val bottom = animatedViewportEdge(
        target.bottom,
        tween(durationMillis = DOCK_RETURN_MS, easing = FastOutSlowInEasing),
        "WebViewBottomPadding",
    )
    return if (isFullscreen) DockChrome.None else DockChrome(top, bottom)
}

@Composable
private fun animatedViewportEdge(target: Dp, spec: AnimationSpec<Dp>, label: String): Dp {
    val animated by animateDpAsState(targetValue = target, animationSpec = spec, label = label)
    return animated.coerceAtLeast(0.dp)
}

/** Keeps the page still on the screen while the top edge of its viewport moves with the dock. */
@Composable
internal fun HoldPageStill(top: Dp, webView: () -> NestedWebView?) {
    val topPx = with(LocalDensity.current) { top.roundToPx() }
    val last = remember { intArrayOf(topPx) }
    SideEffect {
        val moved = topPx - last[0]
        last[0] = topPx
        if (moved != 0) webView()?.followViewportTop(moved)
    }
}

/** The page viewport: the screen minus the system bars, the dock, the address bar and the keyboard. */
internal fun Modifier.pageViewportInsets(padding: DockChrome): Modifier = this
    .fillMaxSize()
    .statusBarsPadding()
    .padding(top = padding.top, bottom = padding.bottom)
    .navigationBarsPadding()
    .imePadding()
