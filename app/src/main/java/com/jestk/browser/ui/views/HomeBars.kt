package com.jestk.browser.ui.views

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The room Home leaves for the system's status and navigation bars. [left] and [right] are for a landscape
 * phone: a three-button navigation bar or a display cutout takes a side there.
 */
internal data class HomeBars(val top: Dp, val bottom: Dp, val left: Dp = 0.dp, val right: Dp = 0.dp)

/** Set by a miniature of Home, whose scale makes the insets of the window wrong; null for Home itself. */
internal val LocalHomeBars = compositionLocalOf<HomeBars?> { null }

@Composable
internal fun homeBars(): HomeBars = LocalHomeBars.current ?: windowHomeBars()

/** The bars of the window, at the density of the caller. */
@Composable
internal fun windowHomeBars(): HomeBars {
    val sides = WindowInsets.navigationBars.union(WindowInsets.displayCutout).asPaddingValues()
    val direction = LocalLayoutDirection.current
    return HomeBars(
        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
        left = sides.calculateLeftPadding(direction),
        right = sides.calculateRightPadding(direction),
    )
}
