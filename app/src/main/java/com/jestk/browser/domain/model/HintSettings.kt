package com.jestk.browser.domain.model

/** The hints and suggestions the user can turn off (PRO-494). */
enum class Hint {
    /** "Swipe for menu and workspaces" next to the dock. */
    DOCK_SWIPE,

    /** The chip offering to group a site's tabs into a folder, or to add them to one. */
    TAB_GROUP,
    TUTORIAL_CARD,
    FEEDBACK_CARD,

    /** "Prosto was updated" on Home. */
    UPDATE_CARD,

    /** The passive "Open in app" banner; its own switch is [BrowserSettings.isOpenInAppsEnabled]. */
    OPEN_IN_APP,

    /** "Don't offer to open in the app?" */
    OPEN_IN_APP_QUESTION,

    /** "Pull down to exit full screen". */
    FULLSCREEN_EXIT,

    /** "Type what you're looking for, or a site name" above the search field of an empty Home. */
    HOME_SEARCH,

    /** Cards on Home that point out a feature, one a day. */
    FEATURE_TIPS,
}

data class HintSettings(
    /** The master switch: off hides every hint, while [off] keeps the separate choices. */
    val isEnabled: Boolean = true,
    val off: Set<Hint> = emptySet(),
) {
    fun isShown(hint: Hint): Boolean = isEnabled && hint !in off

    fun with(hint: Hint, shown: Boolean): HintSettings = copy(off = if (shown) off - hint else off + hint)
}
