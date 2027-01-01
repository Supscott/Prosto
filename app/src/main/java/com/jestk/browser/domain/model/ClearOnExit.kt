package com.jestk.browser.domain.model

/** What is deleted once the app was closed: cookies with the other site data, and the history. */
data class ClearOnExit(
    val siteData: Boolean = false,
    val history: Boolean = false,
)
