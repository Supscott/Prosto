package com.jestk.browser.ui.viewmodel

import com.jestk.browser.engine.PageUnderneath

/** A navigation to an app link loaded nothing; [page] is what the tab's WebView still shows. */
data class OnAppLinkCancelled(val tabId: String, val page: PageUnderneath?) : PageUiEvent
