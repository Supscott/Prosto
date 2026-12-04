package com.jestk.browser.ui.viewmodel

/** The tab's page [failedUrl] could not be loaded; null once another load starts. */
data class OnLoadFailureChanged(
    val tabId: String,
    val failedUrl: String?,
) : PageUiEvent
