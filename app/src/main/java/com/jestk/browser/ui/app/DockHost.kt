package com.jestk.browser.ui.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.DockBottomMargin
import com.jestk.browser.ui.navigation.AddressBar
import com.jestk.browser.ui.navigation.UnifiedBottomBar
import com.jestk.browser.ui.overlays.WorkspaceSwitcherState
import com.jestk.browser.ui.theme.DockTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState

/** How far a hidden dock or bar sits past its screen edge. */
private val HiddenOffset = 120.dp

private data class ChromeSlide(val offset: Dp, val alpha: Float)

@Composable
private fun rememberChromeSlide(isShown: Boolean, isFullscreen: Boolean): ChromeSlide {
    val offset by animateDpAsState(
        targetValue = if (isShown) 0.dp else HiddenOffset,
        animationSpec = tween(durationMillis = if (isShown) 260 else 220, easing = FastOutSlowInEasing),
        label = "DockSlide",
    )
    val alpha by animateFloatAsState(
        targetValue = if (isShown) 1f else 0f,
        animationSpec = tween(durationMillis = if (isShown) 220 else 180, easing = FastOutSlowInEasing),
        label = "DockAlpha",
    )
    // A video going fullscreen takes the screen at once.
    return if (isFullscreen) ChromeSlide(HiddenOffset, 0f) else ChromeSlide(offset, alpha)
}

/** Slides the element off [towardsTop]'s edge; it also fades out while the screen shrinks into the carousel. */
private fun Modifier.chromeSlide(
    slide: ChromeSlide,
    towardsTop: Boolean,
    workspaceSwitcher: WorkspaceSwitcherState,
): Modifier = graphicsLayer {
    translationY = if (towardsTop) -slide.offset.toPx() else slide.offset.toPx()
    val switcherFade = (1f - workspaceSwitcher.progress.value * 3f).coerceIn(0f, 1f)
    alpha = slide.alpha * switcherFade
}

/** The dock and, in the layouts that have one, the address bar. */
@Composable
internal fun BoxScope.DockHost(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    isShown: Boolean,
    workspaceSwitcher: WorkspaceSwitcherState,
    pagePressCount: () -> Int,
) {
    val slide = rememberChromeSlide(isShown, uiState.isFullscreenCustomView)
    if (slide.alpha <= 0f) return
    val dockAtTop = uiState.settings.dockLayout.isDockAtTop
    // An incognito tab gets the dark violet dock whatever the app theme is.
    DockTheme(isIncognito = uiState.activeTab?.isIncognito == true) {
        // Before the dock: the dock's menu opens over the bar. Home has none.
        if (uiState.settings.dockLayout.hasAddressBar && !uiState.isHome) {
            val edge =
                if (dockAtTop) {
                    Modifier.navigationBarsPadding().padding(bottom = DockBottomMargin)
                } else {
                    Modifier.statusBarsPadding().padding(top = DockBottomMargin)
                }
            AddressBar(
                uiState = uiState,
                onEvent = onEvent,
                modifier =
                    Modifier
                        .align(if (dockAtTop) Alignment.BottomCenter else Alignment.TopCenter)
                        .chromeSlide(slide, towardsTop = !dockAtTop, workspaceSwitcher)
                        .then(edge),
            )
        }
        UnifiedBottomBar(
            uiState = uiState,
            onEvent = onEvent,
            workspaceSwitcher = workspaceSwitcher,
            pagePressCount = pagePressCount,
            modifier =
                Modifier
                    .align(if (dockAtTop) Alignment.TopCenter else Alignment.BottomCenter)
                    .chromeSlide(slide, towardsTop = dockAtTop, workspaceSwitcher),
        )
    }
}
