package com.jestk.browser.ui.navigation

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CertificateError
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TabDisplayInfoTest {
    private val bad = "https://wrong.host.badssl.com/?c=1"
    private val tab = Tab(id = "a", title = bad, url = bad, isActive = true)
    private val state = BrowserUiState(tabs = listOf(tab), activeTabId = "a", currentUrl = bad, pageTitle = bad)
    private val withError = state.copy(certificateErrorsByTab = mapOf("a" to CertificateError(bad, pageUnderneath = null)))

    private fun resolve(uiState: BrowserUiState, isActive: Boolean = true, isHome: Boolean = false) =
        resolveTabDisplayInfo(
            tab = tab,
            isActive = isActive,
            isHome = isHome,
            uiState = uiState,
            homeTitle = "Home",
            fallbackTitle = "Prosto",
            certificateTitle = "Connection is not secure",
        )

    @Test
    fun certificateErrorShowsTheHeadingAndTheFailedHost() {
        for (isActive in listOf(true, false)) {
            val info = resolve(withError, isActive = isActive)

            assertThat(info.title).isEqualTo("Connection is not secure")
            assertThat(info.domain).isEqualTo("wrong.host.badssl.com")
            assertThat(info.url).isEqualTo(bad)
            assertThat(info.isCertificateError).isTrue()
        }
    }

    @Test
    fun withoutAnErrorAnAddressTitleIsShownAsItsHost() {
        val info = resolve(state)

        assertThat(info).isEqualTo(TabDisplayInfo(title = "wrong.host.badssl.com", url = bad, domain = "wrong.host.badssl.com"))
    }

    @Test
    fun homeDrawnOverTheErrorKeepsTheHomeTitle() {
        val info = resolve(withError, isHome = true)

        assertThat(info.title).isEqualTo("Home")
        assertThat(info.domain).isEmpty()
        assertThat(info.isCertificateError).isFalse()
    }
}
