package com.jestk.browser.ui.views

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.engine.WebViewKeyboard
import com.jestk.browser.ui.app.DockChrome
import com.jestk.browser.ui.app.FindBarAreaHeight
import com.jestk.browser.ui.app.pageChrome
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** How long the dock takes to slide back in. */
private const val DOCK_RETURN_MS = 260

/**
 * Space between the system bars and the page viewport: [pageChrome], so the page starts and ends next
 * to the dock and the address bar. Zero while they are hidden or a video is fullscreen.
 * The keyboard slides over the page: the bottom edge stays where it was while the keyboard is up, so
 * nothing reflows, and WebView shrinks only the visible part as Chrome does ([WebViewKeyboard]). An older
 * WebView cannot, so there the page ends above the keyboard and reflows once.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun rememberPageViewportPadding(uiState: BrowserUiState): DockChrome {
    val isFullscreen = uiState.isFullscreenCustomView
    val density = LocalDensity.current
    val keyboardPx = WindowInsets.imeAnimationTarget.getBottom(density)
    val isKeyboardUp = keyboardPx > 0
    val context = LocalContext.current
    val webViewSeesKeyboard = remember { WebViewKeyboard.resizesVisualViewport(context) }
    val isFinding = uiState.findInPageTabId != null
    val target = when {
        isFullscreen -> DockChrome.None
        // The find bar stands under the page, over the keyboard or the navigation bar.
        isFinding -> DockChrome(top = 0.dp, bottom = FindBarAreaHeight)
        // The bar of a window without a dock only shrinks on a scrolled page.
        uiState.isSimpleWindow -> uiState.pageChrome()
        !uiState.isBottomBarVisible -> DockChrome.None
        else -> uiState.pageChrome()
    }
    // The top edge moves in one step, as each move costs the page a frame of scrolling (see
    // [HoldPageStill]): up as the dock starts to leave, down once the returning dock covers the strip.
    // A window without a dock takes both edges in the composition that makes it one. An animation, `snap`
    // too, applies a frame later: that frame had the gradient where the dock was, and stayed on screen
    // while the new page was built (APP-655).
    val isWindow = uiState.isSimpleWindow
    val slidTop = animatedViewportEdge(target.top, snap(if (target.top > 0.dp) DOCK_RETURN_MS else 0), "WebViewTopPadding")
    val slidBottom = animatedViewportEdge(
        target.bottom,
        tween(durationMillis = DOCK_RETURN_MS, easing = FastOutSlowInEasing),
        "WebViewBottomPadding",
    )
    val animatedTop = if (isWindow) target.top else slidTop
    val animatedBottom = if (isWindow) target.bottom else slidBottom
    val heldBottom = remember(isKeyboardUp) { animatedBottom }
    val keyboardBottom = with(density) { (keyboardPx - WindowInsets.navigationBars.getBottom(density)).toDp() }
    val bottom = when {
        isFinding -> target.bottom
        !isKeyboardUp -> animatedBottom
        webViewSeesKeyboard -> heldBottom
        else -> maxOf(heldBottom, keyboardBottom)
    }
    return if (isFullscreen) DockChrome.None else DockChrome(animatedTop, bottom)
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

/** The page viewport: the screen minus the system bars, the dock and the address bar. The keyboard overlays it. */
@Composable
internal fun pageViewportModifier(padding: DockChrome): Modifier =
    Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .padding(top = padding.top, bottom = padding.bottom)
        .navigationBarsPadding()
