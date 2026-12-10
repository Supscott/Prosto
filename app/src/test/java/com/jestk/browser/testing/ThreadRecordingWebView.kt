package com.jestk.browser.testing

import android.content.Context
import android.os.Bundle
import android.os.Looper
import android.webkit.WebBackForwardList
import android.webkit.WebView
import java.util.Collections

/**
 * Records the WebView methods called on it, and apart those called off the main thread, where a
 * real WebView throws "A WebView method was called on thread".
 */
class ThreadRecordingWebView(context: Context) : WebView(context) {
    val calls: MutableList<String> = Collections.synchronizedList(mutableListOf<String>())
    val offMainCalls: MutableList<String> = Collections.synchronizedList(mutableListOf<String>())

    private fun record(name: String) {
        // Null while the superclass constructor runs.
        @Suppress("SENSELESS_COMPARISON")
        if (calls == null) return
        calls.add(name)
        if (Looper.myLooper() != Looper.getMainLooper()) offMainCalls.add(name)
    }

    override fun getUrl(): String {
        record("getUrl")
        return "https://example.com/"
    }

    override fun getTitle(): String {
        record("getTitle")
        return "Example"
    }

    override fun canGoBack(): Boolean = false.also { record("canGoBack") }
    override fun canGoForward(): Boolean = false.also { record("canGoForward") }
    override fun copyBackForwardList(): WebBackForwardList = super.copyBackForwardList().also { record("copyBackForwardList") }
    override fun saveState(outState: Bundle): WebBackForwardList? = null.also { record("saveState") }
    override fun onResume() = record("onResume")
    override fun onPause() = record("onPause")
    override fun stopLoading() = record("stopLoading")
    override fun loadUrl(url: String) = record("loadUrl")
    override fun clearHistory() = record("clearHistory")
    override fun clearCache(includeDiskFiles: Boolean) = record("clearCache")
    override fun destroy() = record("destroy")
}
