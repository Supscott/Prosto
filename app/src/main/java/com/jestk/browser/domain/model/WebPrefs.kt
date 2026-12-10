package com.jestk.browser.domain.model

/** What a workspace sets for the pages of all its tabs, incognito tabs and popups included. */
data class WebPrefs(
    val javaScript: Boolean = true,
    val desktopUa: Boolean = false,
)
