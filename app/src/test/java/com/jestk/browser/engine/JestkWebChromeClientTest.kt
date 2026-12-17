package com.jestk.browser.engine

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class JestkWebChromeClientTest {

    @Test
    fun onShowCustomView_twoArgs_reportsFullscreenUntilHidden() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testView = View(context)
        var receivedView: View? = null
        var isFullscreenState = false
        var videoPlayingState = false

        val client = JestkWebChromeClient(
            tabId = "tab-1",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { view, isFullscreen ->
                receivedView = view
                isFullscreenState = isFullscreen
            },
            onVideoPlayingStateChanged = { isPlaying ->
                videoPlayingState = isPlaying
            }
        )

        var hiddenCallbackCalled = false
        val callback = WebChromeClient.CustomViewCallback { hiddenCallbackCalled = true }

        client.onShowCustomView(testView, callback)

        assertThat(client.isCustomViewShowing()).isTrue()
        assertThat(isFullscreenState).isTrue()
        assertThat(receivedView).isSameInstanceAs(testView)
        assertThat(testView.keepScreenOn).isTrue()
        assertThat(videoPlayingState).isTrue()

        // Hide custom view
        client.onHideCustomView()

        assertThat(client.isCustomViewShowing()).isFalse()
        assertThat(isFullscreenState).isFalse()
        assertThat(receivedView).isNull()
        assertThat(testView.keepScreenOn).isFalse()
        assertThat(hiddenCallbackCalled).isTrue()
        assertThat(videoPlayingState).isFalse()
    }

    @Test
    fun onShowCustomView_threeArgs_showsTheViewLikeTwoArgs() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val testView = View(context)
        var receivedView: View? = null

        val client = JestkWebChromeClient(
            tabId = "tab-1",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { view, _ -> receivedView = view },
            onVideoPlayingStateChanged = { }
        )

        val callback = WebChromeClient.CustomViewCallback { }

        @Suppress("DEPRECATION")
        client.onShowCustomView(testView, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, callback)

        assertThat(client.isCustomViewShowing()).isTrue()
        assertThat(receivedView).isSameInstanceAs(testView)
    }

    @Test
    fun onShowCustomView_duplicateView_rejectsSecondCallAndPreservesFirstCustomView() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view1 = View(context)
        val view2 = View(context)
        var callback1Called = false
        var callback2Called = false
        var lastReceivedView: View? = null

        val client = JestkWebChromeClient(
            tabId = "tab-1",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { view, _ -> lastReceivedView = view },
            onVideoPlayingStateChanged = { }
        )

        client.onShowCustomView(view1) { callback1Called = true }
        assertThat(client.isCustomViewShowing()).isTrue()
        assertThat(lastReceivedView).isSameInstanceAs(view1)

        // Calling onShowCustomView with a different view while already showing should dismiss the second callback and keep the first view
        client.onShowCustomView(view2) { callback2Called = true }

        assertThat(callback1Called).isFalse()
        assertThat(callback2Called).isTrue()
        assertThat(client.isCustomViewShowing()).isTrue()
        assertThat(lastReceivedView).isSameInstanceAs(view1)
    }

    @Test
    fun onShowCustomView_sameView_doesNotTriggerHideCustomView() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view1 = View(context)
        var callback1Called = false

        val client = JestkWebChromeClient(
            tabId = "tab-1",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { _, _ -> },
            onVideoPlayingStateChanged = { }
        )

        client.onShowCustomView(view1) { callback1Called = true }
        assertThat(client.isCustomViewShowing()).isTrue()

        // Calling onShowCustomView with the same view instance should not trigger hidden callback
        client.onShowCustomView(view1) { }

        assertThat(callback1Called).isFalse()
        assertThat(client.isCustomViewShowing()).isTrue()
    }

    @Test
    fun onShowCustomView_keepsScreenOnAndSetsShowing() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = View(context)

        val client = JestkWebChromeClient(
            tabId = "tab-1",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { _, _ -> },
            onVideoPlayingStateChanged = { },
        )

        client.onShowCustomView(view) { }
        assertThat(client.isCustomViewShowing()).isTrue()
        assertThat(view.keepScreenOn).isTrue()
    }

    @Test
    fun onShowCustomView_sameView_preservesActiveCustomView() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val view = View(context)

        val client = JestkWebChromeClient(
            tabId = "tab-1",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { _, _ -> },
            onVideoPlayingStateChanged = { },
        )

        client.onShowCustomView(view) { }
        assertThat(client.isCustomViewShowing()).isTrue()

        // Calling onShowCustomView with the same view should keep custom view active
        client.onShowCustomView(view) { }
        assertThat(client.isCustomViewShowing()).isTrue()
    }

    @Test
    fun onShowFileChooser_defaultNullCallback_returnsFalse() {
        val client = JestkWebChromeClient(
            tabId = "tab-1",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { _, _ -> },
            onVideoPlayingStateChanged = { }
        )

        val result = client.onShowFileChooser(null, null, null)
        assertThat(result).isFalse()
    }

    @Test
    fun onShowFileChooser_delegatesToCallbackAndReturnsTrue() {
        var callbackReceived: ValueCallback<Array<Uri>>? = null
        var paramsReceived: WebChromeClient.FileChooserParams? = null
        var callbackInvoked = false

        val testCallback = ValueCallback<Array<Uri>> { }
        val testParams = object : WebChromeClient.FileChooserParams() {
            override fun getMode(): Int = MODE_OPEN
            override fun getAcceptTypes(): Array<String> = arrayOf("image/*")
            override fun isCaptureEnabled(): Boolean = false
            override fun getTitle(): CharSequence = "Choose"
            override fun getFilenameHint(): String? = null
            override fun createIntent(): Intent = Intent(Intent.ACTION_GET_CONTENT)
        }

        val client = JestkWebChromeClient(
            tabId = "tab-1",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { _, _ -> },
            onVideoPlayingStateChanged = { },
            onShowFileChooser = { callback, params ->
                callbackInvoked = true
                callbackReceived = callback
                paramsReceived = params
                true
            }
        )

        val result = client.onShowFileChooser(null, testCallback, testParams)

        assertThat(callbackInvoked).isTrue()
        assertThat(result).isTrue()
        assertThat(callbackReceived).isSameInstanceAs(testCallback)
        assertThat(paramsReceived).isSameInstanceAs(testParams)
    }

    @Test
    fun onShowFileChooser_whenCallbackReturnsFalse_returnsFalse() {
        val client = JestkWebChromeClient(
            tabId = "tab-1",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { _, _ -> },
            onVideoPlayingStateChanged = { },
            onShowFileChooser = { _, _ -> false }
        )

        val result = client.onShowFileChooser(null, null, null)
        assertThat(result).isFalse()
    }

    @Test
    fun onReceivedIcon_invokesCallbackWithTabIdIconAndPageUrl() {
        var receivedTabId: String? = null
        var receivedIcon: Bitmap? = null
        var receivedUrl: String? = null

        val client = JestkWebChromeClient(
            tabId = "tab-icon-1",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { _, _ -> },
            onVideoPlayingStateChanged = { },
            onFaviconReceived = { tabId, icon, pageUrl ->
                receivedTabId = tabId
                receivedIcon = icon
                receivedUrl = pageUrl
            }
        )

        val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webView = NestedWebView(context).apply {
            loadedUrl = "https://example.com/test"
        }

        client.onReceivedIcon(webView, bitmap)

        assertThat(receivedTabId).isEqualTo("tab-icon-1")
        assertThat(receivedIcon).isSameInstanceAs(bitmap)
        assertThat(receivedUrl).isEqualTo("https://example.com/test")
    }

    @Test
    fun onCreateWindow_delegatesToCallbackAndReturnsResult() {
        var createCalled = false
        val client = JestkWebChromeClient(
            tabId = "tab-popup",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { _, _ -> },
            onVideoPlayingStateChanged = { },
            onCreateWindowRequest = { _, _, _, _ ->
                createCalled = true
                true
            }
        )

        val result = client.onCreateWindow(null, false, true, null)
        assertThat(result).isTrue()
        assertThat(createCalled).isTrue()
    }

    @Test
    fun onCloseWindow_notifiesCallbackWithTabId() {
        var closedId: String? = null
        val client = JestkWebChromeClient(
            tabId = "tab-to-close",
            onProgressChanged = { _, _ -> },
            onTitleReceived = { _, _ -> },
            onFullscreenCustomViewChanged = { _, _ -> },
            onVideoPlayingStateChanged = { },
            onCloseWindowRequest = { closedId = it }
        )

        client.onCloseWindow(null)
        assertThat(closedId).isEqualTo("tab-to-close")
    }

    @Test
    fun handleCreateWindow_bindsTransportAndReturnsTrue() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webViewPool = WebViewPool(context)
        val transport = android.webkit.WebView(context).WebViewTransport()

        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val message = handler.obtainMessage()
        message.obj = transport

        var popupTabId: String? = null
        val handled = WindowTransportHandler.handleCreateWindow(
            resultMsg = message,
            context = context,
            webViewPool = webViewPool,
            onPopupOpened = { popupTabId = it }
        )
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(2000))

        assertThat(handled).isTrue()
        assertThat(popupTabId).isNotNull()
        assertThat(transport.webView).isNotNull()
        assertThat(webViewPool.getWebView(popupTabId!!)).isSameInstanceAs(transport.webView)
    }

    @Test
    fun handleCreateWindow_whenMessageNullOrNotTransport_returnsFalse() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webViewPool = WebViewPool(context)

        assertThat(WindowTransportHandler.handleCreateWindow(null, context, webViewPool) {}).isFalse()

        val invalidMessage = android.os.Message.obtain()
        invalidMessage.obj = "not a transport"
        assertThat(WindowTransportHandler.handleCreateWindow(invalidMessage, context, webViewPool) {}).isFalse()
    }

    @Test
    fun handleCreateWindow_inheritsProfileNameAndSetsOpenerProperties() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webViewPool = WebViewPool(context)
        val transport = android.webkit.WebView(context).WebViewTransport()

        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val message = handler.obtainMessage()
        message.obj = transport

        var popupTabId: String? = null
        val handled = WindowTransportHandler.handleCreateWindow(
            resultMsg = message,
            context = context,
            webViewPool = webViewPool,
            openerUrl = "https://m.youtube.com/watch?v=123",
            profileName = "work_profile",
            isUserGesture = true,
            onPopupOpened = { popupTabId = it }
        )
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(2000))

        assertThat(handled).isTrue()
        assertThat(popupTabId).isNotNull()
        assertThat(webViewPool.getProfileForTab(popupTabId!!)).isEqualTo("work_profile")

        val newWv = transport.webView as? NestedWebView
        assertThat(newWv).isNotNull()
        assertThat(newWv?.tag).isEqualTo(popupTabId)
        assertThat(newWv?.openerUrl).isEqualTo("https://m.youtube.com/watch?v=123")
        assertThat(newWv?.hasOpenerUserGesture).isTrue()
    }

    @Test
    fun handleCreateWindow_whenMessageTargetNull_returnsFalseGracefully() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val webViewPool = WebViewPool(context)
        val transport = android.webkit.WebView(context).WebViewTransport()

        val message = android.os.Message.obtain() // target is null
        message.obj = transport

        var popupOpened = false
        val handled = WindowTransportHandler.handleCreateWindow(
            resultMsg = message,
            context = context,
            webViewPool = webViewPool,
            openerUrl = "https://example.com",
            onPopupOpened = { popupOpened = true }
        )

        assertThat(handled).isFalse()
        assertThat(popupOpened).isFalse()
    }
}
