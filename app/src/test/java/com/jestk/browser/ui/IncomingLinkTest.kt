package com.jestk.browser.ui

import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.OpenSimpleWindow
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Which links get the window without a dock (APP-650). */
@RunWith(RobolectricTestRunner::class)
class IncomingLinkTest {
    private val url = "https://example.com/"

    private fun view() = Intent(Intent.ACTION_VIEW, Uri.parse(url))

    @Test
    fun aCustomTabIntentAsAnAppBuildsItAsksForAWindow() {
        val intent = CustomTabsIntent.Builder().build().intent

        assertThat(incomingLinkEvent(intent, url, openedByExternalApp = true)).isEqualTo(OpenSimpleWindow(url))
    }

    @Test
    fun aPlainLinkIsAnOrdinaryTab() {
        assertThat(incomingLinkEvent(view(), url, openedByExternalApp = true))
            .isEqualTo(BrowserUiEvent.OpenNewTab(url, openedByExternalApp = true))
    }

    @Test
    fun aHomeScreenShortcutAsksForAWindow() {
        val intent = view().putExtra(EXTRA_SITE_SHORTCUT, true)

        assertThat(incomingLinkEvent(intent, url, openedByExternalApp = true))
            .isEqualTo(OpenSimpleWindow(url, fromShortcut = true))
    }

    @Test
    fun ourOwnLinksStayTabs() {
        val intent = CustomTabsIntent.Builder().build().intent

        assertThat(incomingLinkEvent(intent, url, openedByExternalApp = false))
            .isEqualTo(BrowserUiEvent.OpenNewTab(url, openedByExternalApp = false))
    }
}
