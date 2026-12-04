package com.jestk.browser.ui.viewmodel

/**
 * The tab's page [failedUrl] could not be loaded; null once another load starts. [errorCode] is the
 * `WebViewClient.ERROR_*` of a network failure, null for a rejected certificate.
 */
data class OnLoadFailureChanged(
    val tabId: String,
    val failedUrl: String?,
    val errorCode: Int? = null,
) : PageUiEvent

/** A new document of the tab is visible. A failed load reports this only after its failure. */
data class OnPageCommitted(val tabId: String, val url: String) : PageUiEvent
