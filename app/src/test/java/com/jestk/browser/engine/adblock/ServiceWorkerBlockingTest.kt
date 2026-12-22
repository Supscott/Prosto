package com.jestk.browser.engine.adblock

import android.net.Uri
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.ServiceWorkerWebSettings
import android.webkit.WebResourceRequest
import androidx.webkit.Profile
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.SiteAllowlistEntry
import com.jestk.browser.engine.AdBlockerEngine
import java.lang.reflect.Proxy
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ServiceWorkerBlockingTest {
    private val matcher = FakeContentMatcher(blocked = mapOf("ads.example" to (MatchResult.BLOCK or MatchResult.MATCHED)))

    private class FakeController : ServiceWorkerController() {
        val clients = mutableListOf<ServiceWorkerClient?>()
        override fun getServiceWorkerWebSettings(): ServiceWorkerWebSettings = throw UnsupportedOperationException()
        override fun setServiceWorkerClient(client: ServiceWorkerClient?) {
            clients += client
        }
    }

    @Before
    fun setUp() {
        ServiceWorkerBlocking.resetForTest()
        setHooks()
        AdBlockerEngine.engineStore.swap(EngineSet(matcher, FakeContentMatcher(), rulesCount = 1))
    }

    @After
    fun tearDown() {
        ServiceWorkerBlocking.resetForTest()
        AdBlockerEngine.engineStore.swap(null)
    }

    private fun setHooks(ads: () -> Boolean = { true }, workspaceIds: (String) -> List<String> = { listOf(it) }) {
        ServiceWorkerBlocking.hooks = ServiceWorkerBlocking.Hooks(ads, trackersEnabled = { true }, workspaceIds)
    }

    private fun profile(name: String, controller: ServiceWorkerController) = Proxy.newProxyInstance(
        Profile::class.java.classLoader,
        arrayOf(Profile::class.java),
    ) { _, method, _ ->
        when (method.name) {
            "getName" -> name
            "getServiceWorkerController" -> controller
            else -> throw UnsupportedOperationException(method.name)
        }
    } as Profile

    private fun request(url: String, referer: String? = null, accept: String = "*/*") = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame() = false
        override fun isRedirect() = false
        override fun hasGesture() = false
        override fun getMethod() = "GET"
        override fun getRequestHeaders(): Map<String, String> =
            mapOf("Accept" to accept) + (referer?.let { mapOf("Referer" to it) } ?: emptyMap())
    }

    @Test
    fun everyProfileGetsItsClientOnce() {
        val personal = FakeController()
        val work = FakeController()

        ServiceWorkerBlocking.attach(profile("personal", personal))
        ServiceWorkerBlocking.attach(profile("work", work))
        ServiceWorkerBlocking.attach(profile("work", work))

        assertThat(personal.clients).hasSize(1)
        assertThat(work.clients).hasSize(1)
    }

    @Test
    fun clientRunsThePolicyWithTheRefererAsSource() {
        val client = ServiceWorkerBlocking.client("personal")

        val blocked = client.shouldInterceptRequest(request("https://ads.example/x.js", referer = "https://pwa.example/sw.js"))
        val allowed = client.shouldInterceptRequest(request("https://pwa.example/app.js"))

        assertThat(blocked).isNotNull()
        assertThat(allowed).isNull()
        assertThat(matcher.calls.first().sourceUrl).isEqualTo("https://pwa.example/sw.js")
    }

    @Test
    fun clientReadsTheTogglesWhenARequestArrives() {
        var ads = true
        setHooks(ads = { ads })
        val client = ServiceWorkerBlocking.client("personal")

        ads = false

        assertThat(client.shouldInterceptRequest(request("https://ads.example/x.js"))).isNull()
    }

    @Test
    fun blockingSwitchedOffInOneWorkspaceHoldsForItsWorkersOnly() {
        // Not the shared list: view models of other tests may still write to it.
        val allowlist = SiteAllowlist().apply { update(listOf(SiteAllowlistEntry(host = "pwa.example", workspaceId = "work"))) }
        val ad = request("https://ads.example/x.js", referer = "https://pwa.example/sw.js")

        assertThat(ServiceWorkerBlocking.client("work", allowlist).shouldInterceptRequest(ad)).isNull()
        assertThat(ServiceWorkerBlocking.client("personal", allowlist).shouldInterceptRequest(ad)).isNotNull()
    }

    @Test
    fun aNavigationThatPassesTheWorkerOfItsSiteIsNotBlocked() {
        val page = request("https://ads.example/", referer = "https://news.example/", accept = "text/html,application/xhtml+xml")

        assertThat(ServiceWorkerBlocking.client("personal").shouldInterceptRequest(page)).isNull()
    }

    @Test
    fun requestsLoadUntilTheSettingsAreKnown() {
        ServiceWorkerBlocking.hooks = null

        assertThat(ServiceWorkerBlocking.client("personal").shouldInterceptRequest(request("https://ads.example/x.js"))).isNull()
    }
}
