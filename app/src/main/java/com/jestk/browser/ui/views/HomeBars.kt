package com.jestk.browser.ui.views

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp

/** The room Home leaves for the system's status and navigation bars. */
internal data class HomeBars(val top: Dp, val bottom: Dp)

/** Set by a miniature of Home, whose scale makes the insets of the window wrong; null for Home itself. */
internal val LocalHomeBars = compositionLocalOf<HomeBars?> { null }

@Composable
internal fun homeBars(): HomeBars = LocalHomeBars.current ?: windowHomeBars()

/** The bars of the window, at the density of the caller. */
@Composable
internal fun windowHomeBars(): HomeBars =
    HomeBars(
        top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
        bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
    )
