package com.jestk.browser.ui.viewmodel

/** The renderer of the tab's WebView died: the page crashed or the system took its memory. */
data class OnRendererGone(val tabId: String) : PageUiEvent
