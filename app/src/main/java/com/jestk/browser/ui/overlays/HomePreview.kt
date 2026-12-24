package com.jestk.browser.ui.overlays

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.tabs.homePhoto
import com.jestk.browser.ui.viewmodel.tabs.tabOfWorkspace
import com.jestk.browser.ui.views.HomeScreen
import com.jestk.browser.ui.views.LocalHomeBars
import com.jestk.browser.ui.views.windowHomeBars

/**
 * Builds a home-page-scoped copy of [uiState] for [workspaceId]:
 * per-workspace favorites and frequent sites, current-url cleared (no active page), the photo its Home
 * opens with (APP-616), workspace resolved through [BrowserUiState.workspaces].
 *
 * The active workspace returns [uiState] unchanged.
 */
internal fun BrowserUiState.homePreviewState(workspaceId: String): BrowserUiState {
    if (workspaceId == activeWorkspaceId) return this
    val data = workspaceHomeData[workspaceId]
    val tab = tabOfWorkspace(workspaceId)
    val tabId = tab?.id.orEmpty()
    val photo = workspaces.find { it.id == workspaceId }?.homePhoto(homeWallpapers[tabId])
    return copy(
        activeWorkspaceId = workspaceId,
        tabs = listOfNotNull(tab),
        activeTabId = tabId,
        homeWallpapers = if (photo == null) emptyMap() else mapOf(tabId to photo),
        favorites = data?.favorites ?: emptyList(),
        frequentSites = data?.frequentSites ?: emptyList(),
        currentUrl = "",
    )
}

/**
 * Live render of the real [HomeScreen] with a shrunken density so it fills the slot edge-to-edge —
 * a screenshot-like preview of the workspace's home page.
 *
 * Content is fully inert for pointer events: the caller is expected to wrap this
 * in its own clickable, which consumes input before children.
 */
@Composable
fun HomePreview(
    uiState: BrowserUiState,
    workspaceId: String,
    modifier: Modifier = Modifier.fillMaxSize(),
    /** Left out at the top of the screen, in screen px. */
    cropTop: Float = 0f,
) {
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp.dp
    val screenHeightDp = configuration.screenHeightDp.dp
    val screenWidthPx = with(LocalDensity.current) { screenWidthDp.toPx() }

    val previewState = remember(
        workspaceId,
        uiState.workspaceHomeData,
        uiState.settings,
        uiState.activeWorkspaceId,
        uiState.currentUrl,
        uiState.isDefaultBrowser,
        uiState.isFeedbackCardVisible,
        uiState.installedVersion,
        uiState.downloads,
        uiState.showDownloadSnackbar,
        uiState.blockedAdsCount,
        uiState.blockedTrackersCount,
        uiState.workspaces,
        uiState.favorites,
        uiState.frequentSites,
        uiState.homeWallpapers,
        uiState.activeTabId,
        uiState.allTabs,
    ) { uiState.homePreviewState(workspaceId) }

    // The real bars, although the caller may already have kept clear of them: Home leaves room for them (APP-615).
    val bars = windowHomeBars()

    BoxWithConstraints(
        modifier = modifier.clipToBounds(),
        contentAlignment = Alignment.TopStart,
    ) {
        val baseDensity = LocalDensity.current
        // Render the home page at its natural phone size but with a shrunken density —
        // everything shrinks proportionally like a smaller device: edge-to-edge fill,
        // no distortion, no letterboxing.
        val fitScale = constraints.maxWidth.toFloat() / screenWidthPx
        CompositionLocalProvider(
            LocalDensity provides Density(baseDensity.density * fitScale, baseDensity.fontScale),
            LocalHomeBars provides bars,
        ) {
            // On wide screens the scaled screen is shorter than the slot, so the page grows to fill it.
            val cropTopPx = cropTop * fitScale
            val slotHeightDp = if (constraints.hasBoundedHeight) {
                with(LocalDensity.current) { (constraints.maxHeight + cropTopPx).toDp() }
            } else {
                screenHeightDp
            }
            // Top-aligned: on screens taller than the slot the bottom is cropped, never the top.
            // A bare requiredSize larger than the slot would be centred and cut off the header.
            Box(
                modifier = Modifier
                    .wrapContentSize(Alignment.TopStart, unbounded = true)
                    .offset { IntOffset(0, -cropTopPx.roundToInt()) }
                    .size(screenWidthDp, maxOf(screenHeightDp, slotHeightDp))
                    .testTag("home_preview_page"),
            ) {
                HomeScreen(
                    uiState = previewState,
                    onEvent = {},
                    isPreview = true,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        // Inert shield: a pointer-input node on top stops hit-testing from reaching HomeScreen's
        // controls without consuming events, so the caller's tap/long-press still fires.
        Box(Modifier.fillMaxSize().pointerInput(Unit) {})
    }
}
