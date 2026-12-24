package com.jestk.browser.ui.viewmodel

/** The window without a dock that links of other apps and home-screen shortcuts open in (APP-650). */
sealed interface SimpleWindowUiEvent : TabUiEvent

/**
 * Opens [url] in such a window. [shortcutUrl] is set in a home-screen shortcut's own task: the bar stays
 * away while the page is on that address's site.
 */
data class OpenSimpleWindow(val url: String, val shortcutUrl: String? = null) : SimpleWindowUiEvent

/** The bar's close button: the window goes and the app it was opened from comes back. */
data object CloseSimpleWindow : SimpleWindowUiEvent

/** The page stays, as an ordinary tab of the browser and without a reload. */
data object KeepSimpleWindowAsTab : SimpleWindowUiEvent
