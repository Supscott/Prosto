package com.jestk.browser.engine.adblock

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.engine.AdBlockerEngine
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Requests whose type WebView does not name, and exceptions across the two engines, through the network policy (APP-600). */
@RunWith(RobolectricTestRunner::class)
class EngineDeciderTest {
    private val block = MatchResult.BLOCK or MatchResult.MATCHED
    private val exception = MatchResult.EXCEPTION

    @After
    fun tearDown() {
        AdBlockerEngine.engineStore.swap(null)
    }

    private fun verdict(
        ads: FakeContentMatcher = FakeContentMatcher(),
        privacy: FakeContentMatcher = FakeContentMatcher(),
        url: String = URL,
        method: String = "GET",
        origin: String? = PAGE,
        trackers: Boolean = true,
        isPage: Boolean = false,
    ): NetworkVerdict {
        AdBlockerEngine.engineStore.swap(EngineSet(ads, privacy, rulesCount = 1))
        val headers = mapOf("Accept" to "*/*", "Referer" to "$PAGE/") + listOfNotNull(origin?.let { "Origin" to it })
        val request = NetworkRequest(url, isPage, headers, method)
        return NetworkBlockPolicy.evaluate(request, "$PAGE/", adsEnabled = true, trackersEnabled = trackers)
    }

    private fun typed(vararg rules: Pair<RequestType, Int>) =
        FakeContentMatcher(typed = rules.associate { (type, flags) -> ("x.example" to type) to flags })

    private fun assertBlocked(verdict: NetworkVerdict) = assertThat(verdict).isInstanceOf(NetworkVerdict.Block::class.java)
    private fun assertAllowed(verdict: NetworkVerdict) = assertThat(verdict).isEqualTo(NetworkVerdict.Allow)

    @Test
    fun aRuleForOneType_blocksARequestThatLooksLikeIt() {
        assertBlocked(verdict(ads = typed(RequestType.SCRIPT to block), origin = null))
        assertBlocked(verdict(ads = typed(RequestType.XMLHTTPREQUEST to block)))
        assertBlocked(verdict(privacy = typed(RequestType.XMLHTTPREQUEST to block), method = "POST"))
    }

    /** `$method=post`: every question to the engines names the method (APP-612). */
    @Test
    fun aRuleForOneMethod_leavesOtherMethodsAlone() {
        fun rule(flags: Int = block) = FakeContentMatcher(blocked = mapOf("x.example" to flags), onlyMethod = "POST")
        val redirecting = FakeContentMatcher(
            blocked = mapOf("x.example" to (block or MatchResult.REDIRECT)),
            redirects = mapOf("x.example" to "data:text/plain;base64,AAAA"),
            onlyMethod = "POST",
        )

        assertBlocked(verdict(ads = rule(), method = "POST"))
        assertBlocked(verdict(privacy = rule(), method = "POST"))
        assertAllowed(verdict(ads = rule(), privacy = rule(), method = "GET"))
        assertAllowed(verdict(ads = rule(), privacy = rule(), method = "HEAD"))
        assertAllowed(verdict(ads = rule(exception), privacy = rule(), method = "POST"))
        assertThat(verdict(ads = redirecting, method = "POST")).isInstanceOf(NetworkVerdict.Redirect::class.java)
        assertThat(verdict(ads = rule(), method = "POST", isPage = true)).isEqualTo(NetworkVerdict.BlockDocument(URL))
        assertAllowed(verdict(ads = rule(), method = "GET", isPage = true))
    }

    /** The lists block everything of one type on some sites, or all third-party pings everywhere. */
    @Test
    fun aRuleForAnotherType_leavesTheRequestAlone() {
        assertAllowed(verdict(ads = typed(RequestType.XMLHTTPREQUEST to block), origin = null))
        assertAllowed(verdict(ads = typed(RequestType.SCRIPT to block)))
        assertAllowed(verdict(privacy = typed(RequestType.PING to block, RequestType.SCRIPT to block), method = "POST"))
    }

    @Test
    fun aRuleWithoutTypes_blocksARequestOfUnknownType() {
        assertBlocked(verdict(ads = FakeContentMatcher(blocked = mapOf("x.example" to block))))
    }

    @Test
    fun anExceptionInOneEngine_cancelsABlockOfTheOther() {
        // Publishing a set closes the one before it, so every verdict gets new fakes.
        fun blocking() = typed(RequestType.SCRIPT to block)
        fun excepting() = typed(RequestType.SCRIPT to exception)

        assertBlocked(verdict(privacy = blocking(), url = SCRIPT_URL))
        assertBlocked(verdict(ads = blocking(), url = SCRIPT_URL))
        assertAllowed(verdict(privacy = blocking(), ads = excepting(), url = SCRIPT_URL))
        assertAllowed(verdict(ads = blocking(), privacy = excepting(), url = SCRIPT_URL))
        assertAllowed(verdict(ads = blocking(), privacy = typed(RequestType.SCRIPT to (block or exception)), url = SCRIPT_URL))
        // An engine that is switched off has no say.
        assertBlocked(verdict(ads = blocking(), privacy = excepting(), url = SCRIPT_URL, trackers = false))
    }

    @Test
    fun anImportantRule_beatsTheExceptionOfTheOtherEngine() {
        fun important() = typed(RequestType.SCRIPT to (block or MatchResult.IMPORTANT))
        val excepting = typed(RequestType.SCRIPT to exception)

        assertBlocked(verdict(ads = important(), privacy = typed(RequestType.SCRIPT to exception), url = SCRIPT_URL))
        assertBlocked(verdict(privacy = important(), ads = excepting, url = SCRIPT_URL))
        assertThat(excepting.calls).isEmpty()
    }

    @Test
    fun aRequestCostsOneCheckPerEngine_andOneMoreWhenBlocked() {
        fun checks(ads: FakeContentMatcher, privacy: FakeContentMatcher): Int {
            verdict(ads = ads, privacy = privacy, url = SCRIPT_URL)
            return ads.calls.size + privacy.calls.size
        }

        assertThat(checks(FakeContentMatcher(), FakeContentMatcher())).isEqualTo(2)
        assertThat(checks(typed(RequestType.SCRIPT to block), FakeContentMatcher())).isEqualTo(3)
        assertThat(checks(FakeContentMatcher(), typed(RequestType.SCRIPT to block))).isEqualTo(2)
    }

    private companion object {
        const val PAGE = "https://news.example"
        const val URL = "https://x.example/run"
        const val SCRIPT_URL = "https://x.example/run.js"
    }
}
