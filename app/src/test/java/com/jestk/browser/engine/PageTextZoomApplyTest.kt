package com.jestk.browser.engine

import android.app.Activity
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class PageTextZoomApplyTest {
    private val pool = WebViewPool(ApplicationProvider.getApplicationContext())

    private fun activity() = Robolectric.buildActivity(Activity::class.java).setup().get()

    @Test
    fun openTabsAndLaterOnesTakeTheSize() {
        val activity = activity()
        val open = pool.getOrCreateWebView("open", activity)

        pool.updateTextZoom(150)
        val later = pool.getOrCreateWebView("later", activity)

        assertThat(open.settings.textZoom).isEqualTo(150)
        assertThat(later.settings.textZoom).isEqualTo(150)

        pool.updateTextZoom(100)

        assertThat(open.settings.textZoom).isEqualTo(100)
    }

    @Test
    fun theSystemFontScaleStaysPartOfTheSize() {
        RuntimeEnvironment.setFontScale(1.15f)
        val webView = pool.getOrCreateWebView("tab", activity())

        pool.updateTextZoom(100)
        assertThat(webView.settings.textZoom).isEqualTo(115)

        pool.updateTextZoom(200)
        assertThat(webView.settings.textZoom).isEqualTo(230)
    }
}
