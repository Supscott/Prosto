package com.jestk.browser.engine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.engine.adblock.CosmeticResources
import com.jestk.browser.engine.adblock.Decision
import com.jestk.browser.engine.adblock.FakeContentMatcher
import com.jestk.browser.engine.adblock.FakeEngineFactory
import com.jestk.browser.engine.adblock.MatchResult
import com.jestk.browser.engine.adblock.NativeBackend
import com.jestk.browser.engine.adblock.RequestType
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** A page that asks for blocking data while the engines still load (APP-618). */
@RunWith(RobolectricTestRunner::class)
class AdBlockerEngineFirstPageTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val webViewThreads = Executors.newFixedThreadPool(2)
    private val compile = CountDownLatch(1)

    private fun matcher() = FakeContentMatcher(
        blocked = mapOf("ads.example" to (MatchResult.BLOCK or MatchResult.MATCHED)),
        cosmeticByHost = mapOf("news.example" to CosmeticResources.EMPTY.copy(hideSelectors = listOf(".banner"))),
    )

    @Before
    fun setUp() {
        AdBlockerEngine.resetForTests()
        AdBlockerEngine.backend = NativeBackend(
            load = { true },
            version = { "first-page" },
            factory = FakeEngineFactory(beforeCompile = { compile.await(20, TimeUnit.SECONDS) }, newMatcher = ::matcher),
        )
    }

    @After
    fun tearDown() {
        compile.countDown()
        webViewThreads.shutdownNow()
        AdBlockerEngine.resetForTests()
    }

    private fun decide(): Decision =
        AdBlockerEngine.decide("https://ads.example/x.js", "https://news.example/", RequestType.SCRIPT, adsEnabled = true, trackersEnabled = true)

    private fun cosmetic() = AdBlockerEngine.cosmeticResources("https://news.example/", adsEnabled = true, trackersEnabled = true)

    @Test
    fun aRequestAndAFrame_waitForTheEnginesAndGetTheirRules() {
        AdBlockerEngine.initialize(context)
        val decision = webViewThreads.submit(Callable { decide() })
        val resources = webViewThreads.submit(Callable { cosmetic() })
        assertThrows(TimeoutException::class.java) { decision.get(200, TimeUnit.MILLISECONDS) }

        compile.countDown()

        assertThat(decision.get(10, TimeUnit.SECONDS).block).isTrue()
        assertThat(resources.get(10, TimeUnit.SECONDS).hideSelectors).containsExactly(".banner")
    }

    @Test
    fun enginesThatNeverCome_holdThePageOnlyForAWhile() {
        AdBlockerEngine.initialize(context)

        assertThat(webViewThreads.submit(Callable { decide() }).get(10, TimeUnit.SECONDS).block).isFalse()
        assertThat(compile.count).isEqualTo(1)
    }

    @Test
    fun theMainThread_neverWaits() {
        AdBlockerEngine.initialize(context)

        assertThat(cosmetic()).isEqualTo(CosmeticResources.EMPTY)
        assertThat(compile.count).isEqualTo(1)
    }
}
