package com.jestk.browser.domain.model

/**
 * Target destination where the insecure HTTP navigation is intended to take place.
 */
enum class InsecureNavigationTarget {
    ACTIVE_TAB,
    NEW_TAB,
    BACKGROUND_TAB
}

/**
 * Domain representation of a warning prompt before navigating to an insecure cleartext HTTP site.
 */
data class InsecureHttpPrompt(
    val url: String,
    val tabId: String? = null,
    val target: InsecureNavigationTarget = InsecureNavigationTarget.ACTIVE_TAB,
    /** False when the page navigated by itself (a script redirect), not after a user's tap. */
    val hasGesture: Boolean = true,
    /** A link from another app: Back on the tab it opens returns there. */
    val openedByExternalApp: Boolean = false,
    /** The link was to open in a window without the dock. */
    val simpleWindow: SimpleWindow? = null,
)
