package com.jestk.browser.ui.views

import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.engine.NetworkPath
import com.jestk.browser.engine.STALE_ADDRESS_MS
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CertificateError
import com.jestk.browser.ui.viewmodel.ReloadTab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowNetworkCapabilities

private const val BAD_URL = "https://wrong.host.badssl.com/"

/** A failed certificate is tried again on another network, and only there (PRO-554). */
@RunWith(RobolectricTestRunner::class)
class CertificateErrorReloadTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<BrowserUiEvent>()
    private val home: Network = ShadowNetwork.newInstance(100)
    private val mobile: Network = ShadowNetwork.newInstance(101)

    private fun path(network: Network, isValidated: Boolean = true) = NetworkPath(network.networkHandle, isValidated)

    private fun stateFailedOn(network: NetworkPath?) = BrowserUiState(
        tabs = listOf(Tab(id = "a", url = BAD_URL)),
        activeTabId = "a",
        currentUrl = BAD_URL,
        activeOverlay = OverlayType.NONE,
        certificateErrorsByTab = mapOf("a" to CertificateError(BAD_URL, pageUnderneath = null, network = network, failedAtMs = failedAtMs)),
    )

    private var failedAtMs = SystemClock.elapsedRealtime()
    private var state by mutableStateOf(BrowserUiState())

    private fun showScreenFailedOn(network: NetworkPath?) {
        state = stateFailedOn(network)
        composeRule.setContent { CertificateErrorLayer(state, onEvent = { events.add(it) }) }
        composeRule.waitForIdle()
    }

    private fun use(network: Network, isValidated: Boolean = true, privateDns: String? = null) {
        val capabilities = ShadowNetworkCapabilities.newInstance()
        if (isValidated) shadowOf(capabilities).addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val links = LinkProperties()
        if (privateDns != null) {
            LinkProperties::class.java.getMethod("setPrivateDnsServerName", String::class.java).invoke(links, privateDns)
        }
        val manager = composeRule.activity.getSystemService(ConnectivityManager::class.java)
        val callbacks = shadowOf(manager).networkCallbacks
        assertThat(callbacks).isNotEmpty()
        callbacks.toList().forEach {
            it.onAvailable(network)
            it.onCapabilitiesChanged(network, capabilities)
            it.onLinkPropertiesChanged(network, links)
        }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
    }

    @Test
    fun anotherNetworkReloadsOnceAndAFailureThereDoesNotLoop() {
        showScreenFailedOn(path(home))
        use(home)
        assertThat(events).isEmpty()

        use(mobile)
        assertThat(events).containsExactly(ReloadTab("a"))

        state = stateFailedOn(path(mobile))
        use(mobile)
        assertThat(events).hasSize(1)
    }

    @Test
    fun aSecondTryComesWhenTheOldNetworksAddressIsGone() {
        showScreenFailedOn(path(home))
        use(mobile)
        assertThat(events).hasSize(1)

        composeRule.mainClock.advanceTimeBy(STALE_ADDRESS_MS)
        assertThat(events).containsExactly(ReloadTab("a"), ReloadTab("a"))

        composeRule.mainClock.advanceTimeBy(3 * STALE_ADDRESS_MS)
        assertThat(events).hasSize(2)
    }

    @Test
    fun anOldFailureNeedsOnlyOneTry() {
        failedAtMs -= STALE_ADDRESS_MS
        showScreenFailedOn(path(home))
        use(mobile)
        composeRule.mainClock.advanceTimeBy(2 * STALE_ADDRESS_MS)
        assertThat(events).containsExactly(ReloadTab("a"))
    }

    @Test
    fun signInOnTheSameNetworkReloads() {
        showScreenFailedOn(path(home, isValidated = false))
        use(home, isValidated = false)
        assertThat(events).isEmpty()

        use(home)
        assertThat(events).containsExactly(ReloadTab("a"))
    }

    @Test
    fun privateDnsReloadsOnceTheNetworkWorksWithIt() {
        showScreenFailedOn(path(home))
        use(home, isValidated = false, privateDns = "dns.google")
        assertThat(events).isEmpty()

        use(home, privateDns = "dns.google")
        assertThat(events).containsExactly(ReloadTab("a"))
    }

    @Test
    fun anUnknownNetworkNeverReloads() {
        showScreenFailedOn(null)
        use(mobile)
        assertThat(events).isEmpty()
    }
}
