package com.jestk.browser.ui.views

import android.content.Context
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.OnRendererGone
import kotlinx.coroutines.test.TestScope
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RendererGoneBindingTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `a crash in fullscreen leaves fullscreen and reports the tab before the pool forgets it`() {
        val pool = WebViewPool(context)
        val events = mutableListOf<BrowserUiEvent>()
        var wasPooledWhenReported = false
        val webView = pool.getOrCreateWebView("a", context)
        val deps = WebViewClientDeps(
            webViewPool = pool,
            uiState = { BrowserUiState(activeTabId = "a", tabs = listOf(Tab(id = "a", url = "https://video.example/"))) },
            onEvent = {
                events += it
                if (it is OnRendererGone) wasPooledWhenReported = pool.isTabLoaded("a")
            },
            isDark = { false },
            shouldInterceptForCleanPlayer = { false },
            scope = TestScope(),
        )
        bindWebViewClients(webView, "a", deps)
        webView.webChromeClient!!.onShowCustomView(View(context), null)
        events.clear()

        assertThat(webView.webViewClient.onRenderProcessGone(webView, null)).isTrue()

        assertThat(events).containsExactly(
            BrowserUiEvent.SetFullscreenCustomView(null, false),
            BrowserUiEvent.SetVideoPlaying(false),
            OnRendererGone("a"),
        ).inOrder()
        assertThat(wasPooledWhenReported).isTrue()
        assertThat(pool.isTabLoaded("a")).isFalse()
    }
}
