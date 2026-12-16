package com.jestk.browser.engine

import android.app.Activity
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class WebViewSiteDataTest {
    private val pool = WebViewPool(ApplicationProvider.getApplicationContext())
    private val cacheViews = mutableListOf<WebView>()
    private val assigned = mutableListOf<String>()
    private val askedStores = mutableListOf<String?>()
    private var profileExists = true

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        CookieManager.getInstance().setCookie("https://a.com", "session=1")
        pool.profileApplier = { _, name -> assigned += name }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun siteData(isMultiProfile: Boolean): WebViewSiteData {
        pool.isMultiProfileSupported = { isMultiProfile }
        return WebViewSiteData(
            pool,
            newWebView = { WebView(ApplicationProvider.getApplicationContext()).also { cacheViews += it } },
            storeOf = { name ->
                askedStores += name
                SiteStore(CookieManager.getInstance(), WebStorage.getInstance()).takeIf { profileExists }
            },
        )
    }

    private fun openTab(tabId: String): WebView {
        val activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        return pool.getOrCreateWebView(tabId, activity).also { it.loadUrl("https://a.com/") }
    }

    @Test
    fun clearingTheCacheLeavesCookiesAndPagesAlone() =
        runTest {
            val data = siteData(isMultiProfile = true)
            val tab = openTab("t1")

            data.clear("work", siteData = false, cache = true, tabIds = listOf("t1"))

            val cacheView = shadowOf(cacheViews.single())
            assertThat(cacheView.wasClearCacheCalled()).isTrue()
            assertThat(cacheView.didClearCacheIncludeDiskFiles()).isTrue()
            assertThat(cacheView.wasDestroyCalled()).isTrue()
            assertThat(assigned).contains("work")
            assertThat(CookieManager.getInstance().getCookie("https://a.com")).isEqualTo("session=1")
            assertThat(shadowOf(tab).reloadInvocations).isEqualTo(0)
        }

    @Test
    fun clearingSiteDataRemovesCookiesAndReloadsTheOpenPages() =
        runTest {
            val data = siteData(isMultiProfile = false)
            val tab = openTab("t1")

            data.clear("", siteData = true, cache = false, tabIds = listOf("t1", "unloaded"))

            assertThat(askedStores).containsExactly(null)
            assertThat(CookieManager.getInstance().getCookie("https://a.com")).isNull()
            assertThat(shadowOf(tab).reloadInvocations).isEqualTo(1)
            assertThat(pool.getWebView("t1")).isSameInstanceAs(tab)
            assertThat(WebViewStateStore.takeReloadPending("unloaded")).isTrue()
            assertThat(cacheViews).isEmpty()
        }

    @Test
    fun aProfileThatWasNeverMadeIsLeftAlone() =
        runTest {
            profileExists = false
            val data = siteData(isMultiProfile = true)

            data.clear("new", siteData = true, cache = true, tabIds = emptyList())

            assertThat(askedStores).containsExactly("new")
            assertThat(cacheViews).isEmpty()
        }
}
