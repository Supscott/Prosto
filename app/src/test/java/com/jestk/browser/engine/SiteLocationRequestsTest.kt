package com.jestk.browser.engine

import android.webkit.GeolocationPermissions
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.SiteResource
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val SITE = "https://maps.example.com/"

@RunWith(RobolectricTestRunner::class)
class SiteLocationRequestsTest {
    private val asked = mutableListOf<SitePermissionRequest>()
    private val canceled = mutableListOf<SitePermissionRequest>()
    private val answers = mutableListOf<Triple<String, Boolean, Boolean>>()
    private val callback = GeolocationPermissions.Callback { origin, allow, retain -> answers += Triple(origin, allow, retain) }
    private val requests = SiteLocationRequests(onRequest = { asked += it }, onCanceled = { canceled += it })

    @Test
    fun callsWhileTheUserDecidesAreAnsweredTogether() {
        requests.onShowPrompt(SITE, callback)
        requests.onShowPrompt(SITE, callback)
        asked.single().grant(setOf(SiteResource.LOCATION))

        assertThat(answers).containsExactly(Triple(SITE, true, false), Triple(SITE, true, false))
        assertThat(asked.single().origin).isEqualTo("https://maps.example.com")
    }

    @Test
    fun anAllowedOriginIsNotAskedAgainUntilTheSiteIsLeft() {
        requests.onShowPrompt(SITE, callback)
        asked.single().grant(setOf(SiteResource.LOCATION))
        requests.onShowPrompt(SITE, callback)
        assertThat(asked).hasSize(1)

        requests.onDocumentStarted("${SITE}next")
        requests.onShowPrompt(SITE, callback)
        assertThat(asked).hasSize(1)

        requests.onDocumentStarted("https://other.example.com/")
        requests.onShowPrompt(SITE, callback)
        assertThat(asked).hasSize(2)
    }

    @Test
    fun aDenialIsAskedAgain() {
        requests.onShowPrompt(SITE, callback)
        asked.single().deny()
        requests.onShowPrompt(SITE, callback)

        assertThat(asked).hasSize(2)
        assertThat(answers).containsExactly(Triple(SITE, false, false))
    }

    @Test
    fun leavingTheSiteWithdrawsTheWaitingRequest() {
        requests.onShowPrompt(SITE, callback)
        requests.onDocumentStarted(SITE)
        assertThat(canceled).isEmpty()

        requests.onDocumentStarted("https://other.example.com/")

        assertThat(canceled).containsExactlyElementsIn(asked)
        assertThat(answers).isEmpty()
    }
}
