package com.jestk.browser.ui.app

import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.WebViewStateStore

/** Destroying the WebView also stops its load; with the saved state gone nothing restores it. */
internal fun dropWebView(webViewPool: WebViewPool, tabId: String) {
    webViewPool.removeWebView(tabId, keepState = false)
    WebViewStateStore.delete(tabId)
}
