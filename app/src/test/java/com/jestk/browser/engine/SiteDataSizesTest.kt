package com.jestk.browser.engine

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.SiteDataSize
import com.jestk.browser.domain.model.SiteDataState
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Robolectric for `org.json`; the folders are laid out as Chromium WebView does it. */
@RunWith(RobolectricTestRunner::class)
class SiteDataSizesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val data get() = File(folder.root, "data")
    private val cache get() = File(folder.root, "cache")

    private fun write(
        path: String,
        bytes: Int,
    ) = File(folder.root, path).apply { parentFile!!.mkdirs() }.writeBytes(ByteArray(bytes))

    private fun sizes(
        vararg names: String,
        isPerWorkspace: Boolean = true,
    ) = readSiteDataSizes(data, cache, names.toList(), isPerWorkspace)

    private fun listProfiles() =
        File(data, "app_webview/pref_store").apply { parentFile!!.mkdirs() }.writeText(
            """{"profile":{"counter":2,"list":[{"name":"home","path":"Profile 1"},{"name":"work","path":"Profile 2"}]}}""",
        )

    @Test
    fun eachProfileIsMeasuredInItsOwnFolder() {
        listProfiles()
        write("data/app_webview/Profile 1/Cookies", 10)
        write("data/app_webview/Profile 1/Service Worker/CacheStorage/a", 5)
        write("cache/WebView/Profile 1/HTTP Cache/b", 100)
        write("data/app_webview/Profile 2/Cookies", 7)

        assertThat(sizes("home", "work", "never_used"))
            .containsExactly("home", SiteDataSize(15, 100), "work", SiteDataSize(7, 0), "never_used", SiteDataSize(0, 0))
    }

    @Test
    fun aSizeIsUnknownWithoutTheListOfProfiles() {
        write("data/app_webview/Profile 1/Cookies", 10)

        assertThat(sizes("home")).containsExactly("home", null)

        write("data/app_webview/pref_store", 3)

        assertThat(sizes("home")).containsExactly("home", null)
    }

    @Test
    fun withoutProfilesTheSharedStoreIsMeasured() {
        write("data/app_webview/Default/Cookies", 10)
        write("cache/WebView/Default/HTTP Cache/b", 100)

        assertThat(sizes(isPerWorkspace = false)).containsExactly(SiteDataState.SHARED, SiteDataSize(10, 100))
    }
}
