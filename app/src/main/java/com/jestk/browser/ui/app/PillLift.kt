package com.jestk.browser.ui.app

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.navigation.ASPECT
import com.jestk.browser.ui.navigation.DockSheetState
import com.jestk.browser.ui.navigation.PreviewWidth

/** Added to the gap over a raised dock, whose panel reaches past the capsule. */
private val RaisedGap = 8.dp

/**
 * How far the notification pills stand above their place while the dock is raised for its menu: over
 * the dock, and over the tab previews that come out of it when they are on.
 */
internal fun Density.pillLiftPx(sheet: DockSheetState, showPreviews: Boolean): Float {
    val lift = sheet.liftPx
    val cards = if (showPreviews) sheet.menuFraction * PreviewWidth.toPx() * ASPECT else 0f
    return lift + lift.coerceAtMost(RaisedGap.toPx()) + cards
}
