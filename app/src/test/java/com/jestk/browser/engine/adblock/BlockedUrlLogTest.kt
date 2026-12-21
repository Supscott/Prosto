package com.jestk.browser.engine.adblock

import android.net.Uri
import android.webkit.WebResourceRequest
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.engine.AdBlockerEngine
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the page may hide: the record of blocked URLs, how the network hook fills it, and the bridge that answers from it. */
@RunWith(RobolectricTestRunner::class)
class BlockedUrlLogTest {
    private val log = BlockedUrlLog(capacity = 3)

    @Before
    fun setUp() {
        val ads = FakeContentMatcher(blocked = mapOf("ads.example" to (MatchResult.BLOCK or MatchResult.MATCHED)))
        AdBlockerEngine.engineStore.swap(EngineSet(ads, FakeContentMatcher(), rulesCount = 1))
    }

    @After
    fun tearDown() {
        AdBlockerEngine.engineStore.swap(null)
        BlockedUrlLog.serviceWorkers.note(AD, isBlocked = false)
    }

    @Test
    fun remembersTheLatestAnswerForAUrl() {
        assertThat(AD in log).isFalse()
        log.note(AD, isBlocked = true)
        assertThat(AD in log).isTrue()
        assertThat("$AD?other" in log).isFalse()

        log.note(AD, isBlocked = false)
        assertThat(AD in log).isFalse()
    }

    @Test
    fun ignoresTheFragmentAndTheUpgradeToHttps() {
        log.note("https://ads.example/x?a=1", isBlocked = true)

        assertThat("http://ads.example/x?a=1#top" in log).isTrue()
    }

    @Test
    fun dropsTheOldestUrlFirst() {
        log.note("https://ads.example/1", isBlocked = true)
        log.note("https://ads.example/2", isBlocked = true)
        log.note("https://ads.example/1", isBlocked = true)
        log.note("https://ads.example/3", isBlocked = true)
        log.note("https://ads.example/4", isBlocked = true)

        assertThat((1..4).map { "https://ads.example/$it" in log }).containsExactly(true, false, true, true).inOrder()
    }

    @Test
    fun networkHook_notesBlocksAndForgetsAllowedUrls() {
        var ads = true
        val interceptor = NetworkRequestInterceptor(adsEnabled = { ads }, trackersEnabled = { true })
        fun load(url: String) = interceptor.intercept(request(url), "https://news.example/", blockedUrls = log)

        load(AD)
        load("https://news.example/photo.jpg")
        assertThat(AD in log).isTrue()
        assertThat("https://news.example/photo.jpg" in log).isFalse()

        ads = false
        load(AD)
        assertThat(AD in log).isFalse()
    }

    @Test
    fun aUrlAServiceWorkerBlocked_isForgottenOnceATabMayLoadIt() {
        BlockedUrlLog.serviceWorkers.note(AD, isBlocked = true)

        NetworkRequestInterceptor(adsEnabled = { false }, trackersEnabled = { false }).intercept(request(AD), "https://other.example/")

        assertThat(AD in BlockedUrlLog.serviceWorkers).isFalse()
    }

    private fun bridge(
        ads: Boolean = true,
        trackers: Boolean = true,
        allowlisted: Boolean = false,
    ) = ContentBlockingBridge(
        isEnabledProvider = { ads },
        isTrackersEnabledProvider = { trackers },
        isSiteAllowlisted = { allowlisted },
        wasBlocked = { it == AD },
    )

    @Test
    fun bridge_answersOneCharacterPerAddress() {
        assertThat(bridge().blocked(PAGE, "https://news.example/a\n$AD\n\n$AD")).isEqualTo("0101")
        // One hidden element that now shows a data: image: an answer, not "blocking is off".
        assertThat(bridge().blocked(PAGE, "")).isEqualTo("0")
    }

    @Test
    fun bridge_answersWhileAdsOrTrackersAreBlocked() {
        assertThat(bridge(ads = false).blocked(PAGE, AD)).isEqualTo("1")
        assertThat(bridge(trackers = false).blocked(PAGE, AD)).isEqualTo("1")
    }

    @Test
    fun bridge_saysNothingWhereBlockingIsOff() {
        assertThat(bridge(ads = false, trackers = false).blocked(PAGE, AD)).isEmpty()
        assertThat(bridge(allowlisted = true).blocked(PAGE, AD)).isEmpty()
        assertThat(bridge().blocked("https://challenges.cloudflare.com/turnstile", AD)).isEmpty()
        assertThat(bridge().blocked("about:blank", AD)).isEmpty()
        assertThat(bridge().blocked(null, AD)).isEmpty()
        assertThat(bridge().blocked(PAGE, null)).isEmpty()
    }

    @Test
    fun bridge_capsAHugeQuestion() {
        val answer = bridge().blocked(PAGE, List(1_200) { AD }.joinToString("\n"))

        assertThat(answer).isEqualTo("1".repeat(1_000) + "0".repeat(200))
    }

    private fun request(url: String) = object : WebResourceRequest {
        override fun getUrl(): Uri = Uri.parse(url)
        override fun isForMainFrame() = false
        override fun isRedirect() = false
        override fun hasGesture() = false
        override fun getMethod() = "GET"
        override fun getRequestHeaders(): Map<String, String> = mapOf("Accept" to "image/avif,image/webp,*/*;q=0.8")
    }

    private companion object {
        const val PAGE = "https://news.example/story"
        const val AD = "https://ads.example/banner"
    }
}
