package com.jestk.browser.ui.festive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.LocalIsDarkTheme

private val DockRowHeight = 54.dp
private val DockSnowRise = 10.dp
private val DockSnowBelow = 2.dp

/**
 * Snow behind the whole dock: a band across the full width, from [DockSnowRise] above the dock row
 * down to the bottom of the screen (the row's 2.dp bottom padding plus the navigation bar inset).
 * Put it first in the Box that holds the dock row and give it `Modifier.align(Alignment.TopStart)`:
 * it reports no height of its own, so it neither grows the dock nor takes input, and the capsule,
 * the search button and the menu button are drawn over it. Flakes show in the gaps between them and
 * through the translucent capsule. Redrawn at ~20 fps on the dock's shared clock: it stays on
 * screen while the user reads, and every redraw re-composites the window over the WebView.
 */
@Composable
fun FestiveDockSnow(modifier: Modifier = Modifier) {
    if (!LocalFestiveState.current.active) return
    val navigationBars = WindowInsets.navigationBars
    Box(
        modifier.layout { measurable, constraints ->
            val rise = DockSnowRise.roundToPx()
            val width = constraints.maxWidth
            val height = rise + DockRowHeight.roundToPx() + DockSnowBelow.roundToPx() + navigationBars.getBottom(this)
            val placeable = measurable.measure(Constraints.fixed(width, height))
            layout(width, 0) { placeable.place(0, -rise) }
        },
    ) {
        SnowfallLayer(
            config = SnowfallConfig.Dock,
            isDark = LocalIsDarkTheme.current,
            sharedClock = LocalFestiveDockClock.current,
        )
    }
}

/**
 * Lifts the active pill 2.dp while the theme is active, so the garland under it fits between the
 * pill and the capsule's bottom edge. Put it first in the pill's chain.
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
