package com.jestk.browser.ui.navigation

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jestk.browser.ui.components.DockTabSize

/** Between the tabs of the strip. */
internal val TabSpacing = 4.dp

/** The "+" button pinned over the strip's end, with a tab spacing before it. */
internal val PinnedAddTabWidth = DockTabSize + TabSpacing

/**
 * Inactive circles kept in view around the active pill when the strip holds enough tabs (PRO-525):
 * three whole ones and half of a fourth, which is how the outer circle looks under the edge fade.
 */
internal const val VISIBLE_INACTIVE_TABS = 3.5f

/** The widest the active pill gets whatever the strip: extra room becomes inactive circles, not pill. */
internal val ActiveTabMaxWidth = 120.dp

/**
 * The widest the active pill gets in a strip [strip] wide: [shareOfStrip] of it, but no more than
 * [widthCap] and no more than what is left once the "+" button and the circles of the [inactiveItems]
 * other items (at most [VISIBLE_INACTIVE_TABS]) have their room, so a dock with few tabs keeps its full pill. It never goes
 * below [pillFloor] (favicon and close button, no title): on a narrow screen the circles give way, not the pill.
 */
internal fun activeTabMaxWidth(
    strip: Dp,
    shareOfStrip: Float,
    pillFloor: Dp,
    inactiveItems: Int,
    widthCap: Dp = ActiveTabMaxWidth,
): Dp {
    val share = strip * shareOfStrip
    val wanted = minOf(inactiveItems.toFloat(), VISIBLE_INACTIVE_TABS)
    val roomLeft = strip - PinnedAddTabWidth - (DockTabSize + TabSpacing) * wanted
    return minOf(share, roomLeft, widthCap).coerceAtLeast(minOf(pillFloor, share))
}

/** Inactive circles that fit around a pill of [pillWidth] in a strip [strip] wide, as a fraction. */
internal fun inactiveTabsAround(strip: Dp, pillWidth: Dp): Float =
    (strip - PinnedAddTabWidth - pillWidth) / (DockTabSize + TabSpacing)

/**
 * The active pill's width for a title [textWidth] wide: the text and [contentOverhead] around it,
 * at least [ActiveTabPillDefaults.MinWidth], at most what the strip allows. The address mode keeps its
 * share of the strip; the title mode follows [activeTabMaxWidth]. The Home title is fixed and short, so
 * [ActiveTabMaxWidth] never cuts it, and where the strip has no room for the whole of it the pill has no title
 * (APP-622). The real dock and the tutorial's mock dock both use this.
 */
internal fun activePillWidth(
    textWidth: Dp,
    strip: Dp,
    showAddress: Boolean,
    contentOverhead: Dp,
    inactiveItems: Int,
    isHome: Boolean,
    isInsecure: Boolean = false,
): Dp {
    val desired = contentOverhead + textWidth
    val max =
        if (isInsecure) {
            // A warning is not cut to keep the other tabs' circles in view: they give way and scroll.
            strip * ActiveTabPillDefaults.MaxStripShareWarning
        } else if (showAddress) {
            strip * ActiveTabPillDefaults.MaxStripShareAddress
        } else {
            activeTabMaxWidth(
                strip,
                ActiveTabPillDefaults.MaxStripShare,
                pillFloor = contentOverhead,
                inactiveItems = inactiveItems,
                widthCap = if (isHome) maxOf(ActiveTabMaxWidth, desired) else ActiveTabMaxWidth,
            )
        }
    val width = desired.coerceAtLeast(minOf(ActiveTabPillDefaults.MinWidth, max)).coerceAtMost(max)
    return if (isHome && width < desired) minOf(contentOverhead, max) else width
}
