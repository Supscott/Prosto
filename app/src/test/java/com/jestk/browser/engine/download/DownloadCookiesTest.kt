package com.jestk.browser.engine.download

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.Request
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** PRO-514: a download carries the cookies of the WebView profile of the tab it came from. */
@RunWith(RobolectricTestRunner::class)
class DownloadCookiesTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private val context: Context = ApplicationProvider.getApplicationContext()

    private class FakeStore(var cookies: String? = null) : DownloadCookieStore {
        val saved = mutableListOf<String>()
        override fun cookiesFor(url: String): String? = cookies
        override fun save(url: String, setCookie: String) {
            saved += setCookie
        }
    }

    @Test
    fun cookiesFollowEveryHopAndSetCookieIsKept() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setResponseCode(302).addHeader("Location", "/b").addHeader("Set-Cookie", "hop=1; Path=/"))
            server.enqueue(MockResponse().setBody("ok"))
            val store = FakeStore("sid=abc")

            val request = Request.Builder().url(server.url("/a")).tag(DownloadCookies::class.java, DownloadCookies(store)).build()
            createDownloadHttpClient().newCall(request).execute().use { assertThat(it.body!!.string()).isEqualTo("ok") }

            assertThat(server.takeRequest().getHeader("Cookie")).isEqualTo("sid=abc")
            assertThat(server.takeRequest().getHeader("Cookie")).isEqualTo("sid=abc")
            assertThat(store.saved).containsExactly("hop=1; Path=/")
        }
    }

    @Test
    fun noStoreSendsNoCookies() {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("ok"))
            val request = Request.Builder().url(server.url("/a")).tag(DownloadCookies::class.java, DownloadCookies(null)).build()

            createDownloadHttpClient().newCall(request).execute().close()

            assertThat(server.takeRequest().getHeader("Cookie")).isNull()
        }
    }

    @Test
    fun aDownloadReadsTheCookiesOfItsTabsProfile() = runBlocking {
        MockWebServer().use { server ->
            server.enqueue(MockResponse().setBody("secret"))
            val repository = FakeDownloadRepository()
            val manager = HoriDownloadManager(context, repository, Dispatchers.IO)
            val stores = mapOf("workspace-1" to FakeStore("sid=one"), "workspace-2" to FakeStore("sid=two"))
            val asked = mutableListOf<String?>()
            manager.cookieStoreFor = { profile -> asked += profile; stores[profile] }
            val target = File(tempFolder.root, "file.bin")
            val id = repository.recordDownload(
                url = server.url("/file.bin").toString(),
                fileName = target.name,
                filePath = target.absolutePath,
                mimeType = null,
                contentLength = 6,
                profileName = "workspace-2",
            )

            manager.performDownload(id, onProgress = {}, onComplete = {}, onError = { _, _ -> })
            val deadline = System.currentTimeMillis() + 5_000
            while (repository.getDownloadById(id)!!.status != DownloadStatus.COMPLETED) {
                check(System.currentTimeMillis() < deadline) { "Timed out" }
                Thread.sleep(10)
            }

            assertThat(asked).containsExactly("workspace-2")
            assertThat(server.takeRequest().getHeader("Cookie")).isEqualTo("sid=two")
        }
    }
}
