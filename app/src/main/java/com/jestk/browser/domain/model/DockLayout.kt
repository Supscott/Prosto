package com.jestk.browser.domain.model

/**
 * Where the tab dock and the address bar sit (PRO-359). With an address bar every tab in the dock is
 * a circle and the bar sits on the edge opposite the dock; without one the active tab carries the
 * address. The entry order is the order of the picker in Settings.
 */
enum class DockLayout(
    val isDockAtTop: Boolean,
    val hasAddressBar: Boolean,
) {
    TAB_PILL(isDockAtTop = false, hasAddressBar = false),
    ADDRESS_TOP(isDockAtTop = false, hasAddressBar = true),
    DOCK_TOP(isDockAtTop = true, hasAddressBar = false),
    ADDRESS_BOTTOM(isDockAtTop = true, hasAddressBar = true),
    ;

    companion object {
        /** Narrower than this, a pill in the dock has no room to speak of for a title or an address (APP-647). */
        private const val NARROW_BELOW_DP = 412

        /** What a new install starts with on a screen whose smaller side is [smallestWidthDp]; 0 when unknown. */
        fun forNewInstall(smallestWidthDp: Int): DockLayout =
            if (smallestWidthDp in 1 until NARROW_BELOW_DP) ADDRESS_TOP else TAB_PILL
    }
}
