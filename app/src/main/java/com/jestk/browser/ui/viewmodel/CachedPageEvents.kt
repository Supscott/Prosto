package com.jestk.browser.ui.viewmodel

/** The restored tab [tabId] shows [url] as the HTTP cache had it. */
data class OnRestoredFromCache(val tabId: String, val url: String) : PageUiEvent

/** The user swiped the cached copy notice of [tabId] away. */
data class DismissCachedPageNotice(val tabId: String) : PageUiEvent
