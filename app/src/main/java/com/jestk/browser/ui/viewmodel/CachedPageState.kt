package com.jestk.browser.ui.viewmodel

/** The tab on screen whose page is an old copy from the cache, or null. Another address in the tab ends it. */
val BrowserUiState.cachedPageTabId: String?
    get() {
        val tab = activeTab ?: return null
        val cached = cachedPageUrls[tab.id] ?: return null
        return tab.id.takeIf { cached == currentUrl.ifEmpty { tab.url } && !isHome && !isPageErrorShown }
    }
