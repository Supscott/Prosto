package com.jestk.browser.ui.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.DockBottomMargin
import com.jestk.browser.ui.navigation.AddressBar
import com.jestk.browser.ui.navigation.DockSheetState
import com.jestk.browser.ui.navigation.TabPreviewAnchor
import com.jestk.browser.ui.navigation.TabPreviewRow
import com.jestk.browser.ui.navigation.rememberDockSheetState
import com.jestk.browser.ui.navigation.UnifiedBottomBar
import com.jestk.browser.ui.overlays.WorkspaceSwitcherState
import com.jestk.browser.ui.theme.DockTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SetDockOptions
import com.jestk.browser.ui.viewmodel.SetPreviewsOffNotice

/** How far a hidden dock or bar sits past its screen edge. */
private val HiddenOffset = 120.dp

/**
 * Where the dock and the address bar are in their slide. Read only in layout and drawing, so the
 * slide itself recomposes nothing.
 */
@Stable
private class ChromeSlide(
    private val offset: State<Dp>,
    private val alpha: State<Float>,
    private val isGoneAtOnce: State<Boolean>,
) {
    // A video going fullscreen and a window without a dock take the screen at once.
    val currentOffset: Dp get() = if (isGoneAtOnce.value) HiddenOffset else offset.value
    val currentAlpha: Float get() = if (isGoneAtOnce.value) 0f else alpha.value
    val isVisible: Boolean by derivedStateOf { currentAlpha > 0f }
}

/** The dock's slide in and out. The page's lower edge (`PageViewportInsets`) and the notice pills move with it. */
internal fun <T> dockSlideSpec(isShown: Boolean): TweenSpec<T> =
    tween(durationMillis = if (isShown) 260 else 220, easing = FastOutSlowInEasing)

@Composable
private fun rememberChromeSlide(isShown: Boolean, isGoneAtOnce: Boolean): ChromeSlide {
    val offset = animateDpAsState(
        targetValue = if (isShown) 0.dp else HiddenOffset,
        animationSpec = dockSlideSpec(isShown),
        label = "DockSlide",
    )
    val alpha = animateFloatAsState(
        targetValue = if (isShown) 1f else 0f,
        animationSpec = tween(durationMillis = if (isShown) 220 else 180, easing = FastOutSlowInEasing),
        label = "DockAlpha",
    )
    val gone = rememberUpdatedState(isGoneAtOnce)
    return remember { ChromeSlide(offset, alpha, gone) }
}

/**
 * Slides the element off [towardsTop]'s edge; it also fades out while the screen shrinks into the carousel.
 * A hidden element stays composed, so its return costs no frame (PRO-479), but is not placed: it draws
 * nothing, takes no touch and is not in the accessibility tree.
 */
private fun Modifier.chromeSlide(
    slide: ChromeSlide,
    towardsTop: Boolean,
    workspaceSwitcher: WorkspaceSwitcherState,
): Modifier = this
    .layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) {
            if (slide.isVisible) placeable.place(0, 0)
        }
    }
    .graphicsLayer {
        val offset = slide.currentOffset.toPx()
        translationY = if (towardsTop) -offset else offset
        alpha = slide.currentAlpha * switcherFade(workspaceSwitcher)
    }

/** The dock is gone in the first third of the way to the workspaces. */
private fun switcherFade(switcher: WorkspaceSwitcherState): Float = (1f - switcher.progress.value * 3f).coerceIn(0f, 1f)

/** The dock and, in the layouts that have one, the address bar. */
@Composable
internal fun BoxScope.DockHost(
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
    isShown: Boolean,
    workspaceSwitcher: WorkspaceSwitcherState,
    pagePressCount: () -> Int,
    sheet: DockSheetState = rememberDockSheetState(),
    /** True as the dock starts to leave its place, while the page is still uncovered; false once it is back. */
    onRaisedChange: (Boolean) -> Unit = {},
) {
    val slide = rememberChromeSlide(isShown, uiState.isFullscreenCustomView || uiState.isSimpleWindow)
    val dockAtTop = uiState.settings.dockLayout.isDockAtTop
    val stripState = rememberLazyListState()
    val previewAnchor = remember { TabPreviewAnchor() }
    val currentOnRaisedChange by rememberUpdatedState(onRaisedChange)
    LaunchedEffect(sheet) {
        snapshotFlow { sheet.isDragging || sheet.isRaised }.collect { currentOnRaisedChange(it) }
    }
    // An incognito tab gets the dark violet dock whatever the app theme is.
    DockTheme(isIncognito = uiState.activeTab?.isIncognito == true) {
        // Before the dock: the dock's context menus open over the bar. Home has none.
        if (uiState.settings.dockLayout.hasAddressBar && !uiState.isHomeDrawn) {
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
        Box(Modifier.fillMaxSize()) {
            UnifiedBottomBar(
                uiState = uiState,
                onEvent = onEvent,
                sheet = sheet,
                stripState = stripState,
                previewAnchor = previewAnchor,
                pagePressCount = pagePressCount,
                modifier =
                    Modifier
                        .align(if (dockAtTop) Alignment.TopCenter else Alignment.BottomCenter)
                        .chromeSlide(slide, towardsTop = dockAtTop, workspaceSwitcher)
                        .zIndex(1f),
            )
            // After the dock: the strip is laid out first, so the cards never lag a frame behind a scroll; drawn over it.
            val dockOptions = uiState.settings.dockOptions
            if (dockOptions.showPreviews) {
                TabPreviewRow(
                    uiState.tabs,
                    uiState.folders,
                    uiState.activeTabId,
                    sheet,
                    stripState,
                    previewAnchor,
                    atTop = dockAtTop,
                    modifier =
                        Modifier
                            .zIndex(2f)
                            // The cards stay through the pull, so they leave with the dock as the workspaces open.
                            .graphicsLayer {
                                compositingStrategy = CompositingStrategy.ModulateAlpha
                                alpha = switcherFade(workspaceSwitcher)
                            },
                    onEvent = onEvent,
                    onTurnOff = {
                        onEvent(SetDockOptions(dockOptions.copy(showPreviews = false)))
                        onEvent(SetPreviewsOffNotice(true))
                    },
                )
            }
        }
    }
}
