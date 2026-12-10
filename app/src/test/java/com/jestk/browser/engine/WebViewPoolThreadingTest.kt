package com.jestk.browser.engine

import android.content.Context
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.testing.ThreadRecordingWebView
import com.jestk.browser.ui.views.resumeAttachedTabView
import com.jestk.browser.ui.views.safePause
import com.jestk.browser.ui.views.safeResume
import com.jestk.browser.ui.views.showOnlyTabView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
class WebViewPoolThreadingTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val pool = WebViewPool(context)
    private val container = FrameLayout(context)

    private fun pooled(tabId: String) = ThreadRecordingWebView(context).also { pool.pool[tabId] = it }

    private fun idleMain() = shadowOf(Looper.getMainLooper()).idle()

    private fun ThreadRecordingWebView.resumes() = calls.count { it == "onResume" }

    /** What a tab switch does: the activation, then the tab container's update. */
    private fun switchTo(tabId: String, view: ThreadRecordingWebView) {
        pool.onTabActivated(tabId)
        idleMain()
        if (view.parent !== container) {
            container.addView(view)
            resumeAttachedTabView(view) { view.safeResume() }
        }
        showOnlyTabView(
            container, view, isHome = false,
            pause = { (it as ThreadRecordingWebView).safePause() },
            resume = { (it as ThreadRecordingWebView).safeResume() },
        )
    }

    @Test
    fun removeWebViewFromABackgroundThreadTouchesTheWebViewOnMainOnly() {
        val view = pooled("t")

        thread { pool.removeWebView("t") }.join()
        idleMain()

        assertThat(view.offMainCalls).isEmpty()
        assertThat(view.calls).containsAtLeast("saveState", "stopLoading", "loadUrl", "destroy")
        assertThat(pool.getWebView("t")).isNull()
    }

    @Test
    fun switchingToAHiddenTabResumesItOnce() {
        val first = pooled("a")
        val second = pooled("b")
        switchTo("a", first)
        switchTo("b", second)
        first.calls.clear()

        switchTo("a", first)

        assertThat(first.resumes()).isEqualTo(1)
    }

    @Test
    fun aHiddenTabAddedBackToTheContainerResumesOnce() {
        // A workspace switch takes the other workspace's hidden views out of the container.
        val view = pooled("a").apply { visibility = View.GONE }

        switchTo("a", view)

        assertThat(view.resumes()).isEqualTo(1)
    }

    @Test
    fun aNewTabResumesOnce() {
        val view = pooled("a")

        switchTo("a", view)

        assertThat(view.resumes()).isEqualTo(1)
    }

    @Test
    fun aHiddenTabThatStartsPlayingMediaIsStillResumed() {
        val view = pooled("a").apply { visibility = View.GONE }

        pool.setMediaPlaying("a", true)
        idleMain()

        assertThat(view.resumes()).isEqualTo(1)
    }
}
