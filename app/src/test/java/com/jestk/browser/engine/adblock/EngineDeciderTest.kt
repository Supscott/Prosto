package com.jestk.browser.engine.adblock

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.engine.AdBlockerEngine
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Requests of unknown type and exceptions across the two engines, through the network policy (APP-600). */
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
    ): NetworkVerdict {
        AdBlockerEngine.engineStore.swap(EngineSet(ads, privacy, rulesCount = 1))
        val headers = mapOf("Accept" to "*/*", "Referer" to "$PAGE/") + listOfNotNull(origin?.let { "Origin" to it })
        return NetworkBlockPolicy.evaluate(NetworkRequest(url, false, headers, method), "$PAGE/", adsEnabled = true, trackersEnabled = trackers)
    }

    private fun typed(vararg rules: Pair<RequestType, Int>, knowsExceptionCheck: Boolean = true) =
        FakeContentMatcher(typed = rules.associate { (type, flags) -> ("x.example" to type) to flags }, knowsExceptionCheck = knowsExceptionCheck)

    private fun assertBlocked(verdict: NetworkVerdict) = assertThat(verdict).isInstanceOf(NetworkVerdict.Block::class.java)
    private fun assertAllowed(verdict: NetworkVerdict) = assertThat(verdict).isEqualTo(NetworkVerdict.Allow)

    @Test
    fun aRuleForScriptsOrXhrOnly_blocksARequestThatCanBeOne() {
        assertBlocked(verdict(ads = typed(RequestType.SCRIPT to block)))
        assertBlocked(verdict(ads = typed(RequestType.SCRIPT to block), origin = null))
        assertBlocked(verdict(ads = typed(RequestType.XMLHTTPREQUEST to block)))
        assertBlocked(verdict(privacy = typed(RequestType.XMLHTTPREQUEST to block)))
    }

    @Test
    fun aCrossOriginRequestWithoutOrigin_isNotCheckedAsXhr() {
        assertAllowed(verdict(ads = typed(RequestType.XMLHTTPREQUEST to block), origin = null))
    }

    @Test
    fun aBeacon_isBlockedByAPingRule_andNeverCheckedAsAScript() {
        val ads = typed(RequestType.SCRIPT to block)

        assertAllowed(verdict(ads = ads, method = "POST"))
        assertThat(ads.calls.map { it.type }).containsExactly(RequestType.PING, RequestType.XMLHTTPREQUEST)
        assertBlocked(verdict(privacy = typed(RequestType.PING to block), method = "POST"))
    }

    @Test
    fun anExceptionForAnyPossibleType_winsInEitherEngine() {
        assertAllowed(verdict(ads = typed(RequestType.SCRIPT to block, RequestType.XMLHTTPREQUEST to exception)))
        assertAllowed(verdict(ads = typed(RequestType.XMLHTTPREQUEST to block, RequestType.SCRIPT to exception)))
        assertAllowed(verdict(ads = typed(RequestType.SCRIPT to (block or exception), RequestType.XMLHTTPREQUEST to block)))
        assertAllowed(verdict(privacy = typed(RequestType.SCRIPT to block), ads = typed(RequestType.XMLHTTPREQUEST to exception)))
    }

    @Test
    fun aRuleWithoutTypes_stillBlocksARequestOfUnknownType() {
        assertBlocked(verdict(ads = FakeContentMatcher(blocked = mapOf("x.example" to block))))
    }

    @Test
    fun aLibraryWithoutTheExceptionCheck_blocksWhatThePlainCheckBlocksAndNothingOnAGuess() {
        assertAllowed(verdict(ads = typed(RequestType.SCRIPT to block, knowsExceptionCheck = false)))
        assertBlocked(verdict(ads = FakeContentMatcher(blocked = mapOf("x.example" to block), knowsExceptionCheck = false)))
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
    fun aRequestOfKnownType_costsOneCheckPerEngine_andOneMoreWhenBlocked() {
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
