package com.jestk.browser.domain.model

/** What a workspace sets for the pages of its tabs, incognito tabs and popups included; a tab may override it. */
data class WebPrefs(
    val javaScript: Boolean = true,
    val desktopUa: Boolean = false,
)
