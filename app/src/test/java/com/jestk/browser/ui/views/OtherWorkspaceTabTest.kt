package com.jestk.browser.ui.views

import android.content.Context
import android.os.Message
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.openTab
import com.jestk.browser.ui.viewmodel.openTabIds
import kotlinx.coroutines.test.TestScope
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Tabs of a workspace off screen keep their WebView, but reach nothing in the one on screen. */
@RunWith(RobolectricTestRunner::class)
class OtherWorkspaceTabTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val shown = Tab(id = "shown", url = "https://shown.example/", workspaceId = "work")
    private val elsewhere = Tab(id = "elsewhere", url = "https://elsewhere.example/", workspaceId = "home")
    private val state = BrowserUiState(activeWorkspaceId = "work", tabs = listOf(shown), allTabs = listOf(elsewhere, shown))
    private val events = mutableListOf<BrowserUiEvent>()

    @Test
    fun `tabs of every workspace keep their WebView`() {
        assertThat(state.openTabIds()).containsExactly("shown", "elsewhere")
        // A new tab is listed before the flow of all tabs has it.
        assertThat(state.copy(allTabs = listOf(elsewhere)).openTabIds()).containsExactly("shown", "elsewhere")
    }

    @Test
    fun `a tab of another workspace is still found`() {
        assertThat(state.openTab("elsewhere")).isEqualTo(elsewhere)
    }

    @Test
    fun `it cannot close itself or open a window`() {
        val webView = bound(elsewhere.id)

        webView.webChromeClient!!.onCloseWindow(webView)
        val created = webView.webChromeClient!!.onCreateWindow(webView, false, true, Message.obtain())

        assertThat(created).isFalse()
        assertThat(events).isEmpty()
    }

    @Test
    fun `a tab on screen still closes itself`() {
        val webView = bound(shown.id)

        webView.webChromeClient!!.onCloseWindow(webView)

        assertThat(events).containsExactly(BrowserUiEvent.CloseTab(shown.id))
    }

    private fun bound(tabId: String): WebView {
        val pool = WebViewPool(context)
        val webView = pool.getOrCreateWebView(tabId, context)
        val deps = WebViewClientDeps(
            webViewPool = pool,
            uiState = { state },
            onEvent = { events += it },
            isDark = { false },
            shouldInterceptForCleanPlayer = { false },
            scope = TestScope(),
        )
        bindWebViewClients(webView, tabId, deps)
        return webView
    }
}
