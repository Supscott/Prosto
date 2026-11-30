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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import kotlin.math.roundToInt

private val PillLift = 2.dp
private val DockRowHeight = 54.dp
private val DockSnowRise = 10.dp
private val DockSnowBelow = 2.dp

/**
 * Snow behind the whole dock: a band across the full width, from [DockSnowRise] above the dock row
 * down to the bottom of the screen (the row's 2.dp bottom padding plus the navigation bar inset).
 * Put it first in the Box that holds the dock row and give it `Modifier.align(Alignment.TopStart)`:
 * it reports no height of its own, so it neither grows the dock nor takes input, and the capsule,
 * the search button and the menu button are drawn over it. Flakes show in the gaps between them and
 * through the translucent capsule. Redrawn at ~20 fps on the app-wide [LocalFestiveClock]: it stays
 * on screen while the user reads, and every redraw re-composites the window over the WebView.
 */
@Composable
fun FestiveDockSnow(modifier: Modifier = Modifier) {
    if (!LocalFestiveState.current.visible) return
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
        )
    }
}

/**
 * Lifts the active pill 2.dp while the theme is visible, so the garland under it fits between the
 * pill and the capsule's bottom edge; the lift follows the fade. Put it first in the pill's chain.
 */
@Composable
fun Modifier.festivePillLift(): Modifier {
    if (!LocalFestiveState.current.visible) return this
    val fade = LocalFestiveFade.current
    return offset { IntOffset(0, -(PillLift.toPx() * fade.value).roundToInt()) }
}

/**
 * Denser snow for the home page: put it below the content, above the background. It reads the
 * app-wide [LocalFestiveClock], the same tick as the dock, so it adds no clock of its own. A
 * miniature ([isPreview]: the tab and workspace overviews) shows one static frame.
 */
@Composable
fun FestiveHomeSnow(modifier: Modifier = Modifier, isPreview: Boolean = false) {
    if (!LocalFestiveState.current.visible) return
    SnowfallLayer(
        modifier,
        config = SnowfallConfig.Home,
        isDark = LocalIsDarkTheme.current,
        frozenTimeMillis = if (isPreview) 0L else null,
    )
}

/**
 * Snow cap on top of the element while the New Year theme is visible. Put it outermost in the
 * element's chain, and leave [capHeight] free above the element.
 */
@Composable
fun Modifier.festiveSnowCap(
    cornerRadius: Dp = 0.dp,
    capHeight: Dp = 6.dp,
    seed: Int = 0,
): Modifier =
    if (LocalFestiveState.current.visible) {
        snowCap(LocalIsDarkTheme.current, cornerRadius, capHeight, seed, LocalFestiveFade.current)
    } else {
        this
    }
