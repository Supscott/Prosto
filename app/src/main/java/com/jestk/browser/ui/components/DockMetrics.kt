package com.jestk.browser.ui.components

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.Hint

// Sizes of the bottom dock. Whatever stands on the dock or above it derives from these.

/** The tonal capsule that holds the tab strip, search and menu. */
val DockCapsuleHeight = 64.dp

/** Between the capsule and the navigation bar inset. */
val DockBottomMargin = 4.dp

/** An inactive tab, a folder button, the "+" button and the width of a side button. */
val DockTabSize = 40.dp

/** The active tab's pill. */
val DockPillHeight = 48.dp

/** The capsule around the address bar's pill (the layouts with an address bar). */
val AddressBarCapsuleHeight = 56.dp

/** What the address bar takes from its screen edge, the system inset not included. */
val AddressBarAreaHeight = DockBottomMargin + AddressBarCapsuleHeight + 2.dp

/** From the navigation bar inset to where the page viewport ends, just above the capsule. */
val DockTopAboveNavBar = DockBottomMargin + DockCapsuleHeight + 2.dp

/** Between the capsule and the cards that open over it: the menus and the prompts. */
val DockCardGap = 10.dp

/** From the navigation bar inset to the bottom of such a card. */
val DockCardBottom = DockBottomMargin + DockCapsuleHeight + DockCardGap

/** From the navigation bar inset to the floating notification pills. */
val DockNoticeBottom = DockCardBottom + 12.dp

/**
 * Gap in pixels from the top of an element centred in the capsule to the bottom of a popup anchored
 * on it, so that popups of anchors of any height stand at [DockCardBottom].
 */
fun Density.dockPopupGapPx(anchorHeightPx: Int): Int =
    (DockCapsuleHeight.roundToPx() - anchorHeightPx) / 2 + DockCardGap.roundToPx()

/**
 * The swipe hint next to the dock on Home is still wanted. Not before the settings are read, or a user who
 * has learned the swipe would see it flash at cold start.
 */
fun BrowserSettings.isDockSwipeHintDue(): Boolean = isLoaded && !isDockSwipeLearned && hints.isShown(Hint.DOCK_SWIPE)

/** What the swipe hint takes above the dock: its line of text, its paddings and the gap to the dock. */
fun Density.dockSwipeHintRoom(): Dp = 16.sp.toDp() + 28.dp
