package com.jestk.browser.ui.app

import android.app.Activity
import android.webkit.WebView
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.WebViewStateStore
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The WebView drop behind the NavigationCommandEffect branch, used by Back to Home (PRO-361). */
@RunWith(RobolectricTestRunner::class)
class DropWebViewCommandTest {
    private val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
    private val pool = WebViewPool(activity)

    @After
    fun teardown() {
        pool.clearAll()
        WebViewStateStore.deleteAll()
    }

    @Test
    fun theWebViewIsDestroyedAndTheNextOneIsFresh() {
        val old: WebView = pool.getOrCreateWebView("t", activity)
        WebViewStateStore.markReloadPending("t")

        dropWebView(pool, "t")

        assertThat(pool.getWebView("t")).isNull()
        assertThat(shadowOf(old).wasDestroyCalled()).isTrue()
        assertThat(pool.awaitingFirstPaintTabIds.value).doesNotContain("t")
        // The mark goes only with the saved state.
        assertThat(WebViewStateStore.takeReloadPending("t")).isFalse()
        assertThat(pool.getOrCreateWebView("t", activity)).isNotSameInstanceAs(old)
    }
}
