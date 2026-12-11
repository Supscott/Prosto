package com.jestk.browser.domain.model

/**
 * Where the tab dock and the address bar sit (PRO-359). With an address bar every tab in the dock is
 * a circle and the bar sits on the edge opposite the dock; without one the active tab carries the
 * address. The entry order is the order of the picker in Settings.
 */
enum class DockLayout(
    val hasAddressBar: Boolean,
) {
    TAB_PILL(hasAddressBar = false),
    ADDRESS_TOP(hasAddressBar = true),
}
