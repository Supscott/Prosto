package com.jestk.browser.ui.festive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import com.jestk.browser.ui.theme.ProstoShapes

/**
 * Sparse snow inside the dock capsule, drawn above the capsule surface and below the tabs. Fills
 * its parent (the capsule box). Redrawn at ~20 fps on the dock's shared clock: it stays on screen
 * while the user reads, and every redraw re-composites the window over the WebView.
 */
@Composable
fun FestiveDockSnow(modifier: Modifier = Modifier) {
    if (!LocalFestiveState.current.active) return
    Box(modifier.fillMaxSize().clip(ProstoShapes.Dock)) {
        SnowfallLayer(
            config = SnowfallConfig.Dock,
            isDark = LocalIsDarkTheme.current,
            sharedClock = LocalFestiveDockClock.current,
        )
    }
}

/**
 * Lifts the active pill 2.dp while the theme is active, so the [GarlandHeight] garland under it fits
 * between the pill and the capsule's bottom edge. Put it first in the pill's chain.
 */
@Composable
fun Modifier.festivePillLift(): Modifier = if (LocalFestiveState.current.active) offset(y = (-2).dp) else this

/**
 * Denser snow for the home page: put it below the content, above the background. Its own clock
 * runs at ~20 fps only while this composable is in the composition, so the caller must leave it
 * out when the home page is not on screen. A miniature ([isPreview]: the tab and workspace
 * overviews) shows one static frame and starts no clock.
 */
@Composable
fun FestiveHomeSnow(modifier: Modifier = Modifier, isPreview: Boolean = false) {
    if (!LocalFestiveState.current.active) return
    SnowfallLayer(
        modifier,
        config = SnowfallConfig.Home,
        isDark = LocalIsDarkTheme.current,
        frozenTimeMillis = if (isPreview) 0L else null,
        frameIntervalMillis = DOCK_FRAME_INTERVAL_MILLIS,
    )
}

/**
 * Snow cap on top of the element while the New Year theme is active. Put it outermost in the
 * element's chain, and leave [capHeight] free above the element.
 */
@Composable
fun Modifier.festiveSnowCap(
    cornerRadius: Dp = 0.dp,
    capHeight: Dp = 6.dp,
    seed: Int = 0,
): Modifier =
    if (LocalFestiveState.current.active) {
        snowCap(LocalIsDarkTheme.current, cornerRadius, capHeight, seed)
    } else {
        this
    }
