package com.jestk.browser.ui.navigation

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockOptions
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
            insecureTitle = "Not secure",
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

    @Test
    fun aPillThatIsNotActiveKeepsItsOwnTitleAndDomain() {
        val newTab = state.copy(activeTabId = "b", currentUrl = "https://example.com/", pageTitle = "Example Domain")

        val own = resolve(newTab, isActive = false)
        val active = resolve(newTab, isActive = true)

        assertThat(own.domain).isEqualTo("wrong.host.badssl.com")
        assertThat(active.domain).isEqualTo("example.com")
        assertThat(active.title).isEqualTo("Example Domain")
    }

    @Test
    fun inAddressModeTheCertificateWarningKeepsItsTitle() {
        val addressMode = BrowserSettings(dockOptions = DockOptions(showAddress = true))

        assertThat(resolve(withError.copy(settings = addressMode)).title).isEqualTo("Connection is not secure")
        assertThat(resolve(state.copy(settings = addressMode)).title).isEqualTo("wrong.host.badssl.com/?c=1")
        assertThat(resolve(state.copy(settings = addressMode)).titleHostLength).isEqualTo("wrong.host.badssl.com".length)
        assertThat(resolve(state).titleHostLength).isEqualTo(0)
    }

    @Test
    fun aPlainHttpPageIsTitledNotSecureOverItsDomain() {
        val http = "http://bank.example/login"
        val page = state.copy(currentUrl = http, pageTitle = "Bank login")
        val addressMode = page.copy(settings = BrowserSettings(dockOptions = DockOptions(showAddress = true)))

        for (uiState in listOf(page, addressMode)) {
            val info = resolve(uiState)

            assertThat(info).isEqualTo(TabDisplayInfo(title = "Not secure", url = http, domain = "bank.example", isInsecure = true))
        }
        assertThat(resolve(page, isHome = true).isInsecure).isFalse()
        assertThat(resolve(state).isInsecure).isFalse()
    }
}
