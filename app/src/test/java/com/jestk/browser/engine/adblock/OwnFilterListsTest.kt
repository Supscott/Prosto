package com.jestk.browser.engine.adblock

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** APP-637: filter lists the user adds by their address. */
@RunWith(RobolectricTestRunner::class)
class OwnFilterListsTest {
    private lateinit var context: Context
    private lateinit var server: MockWebServer
    private val bodies = mutableMapOf<String, String>()
    private val served = java.util.Collections.synchronizedList(mutableListOf<String>())
    private var missingRequests = 0

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "adblock").deleteRecursively()
        prefs().edit().clear().commit()
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val body = bodies[request.path] ?: return MockResponse().setResponseCode(404)
                    val etag = "\"${body.hashCode()}\""
                    val isKnown = request.getHeader("If-None-Match") == etag
                    served += "${request.path} ${if (isKnown) 304 else 200}"
                    return if (isKnown) MockResponse().setResponseCode(304) else MockResponse().setBody(body).setHeader("ETag", etag)
                }
            }
            start()
        }
        bodies["/ads.txt"] = list("ads.example")
        bodies["/track.txt"] = list("track.example")
        bodies["/mine.txt"] = "[Adblock Plus 2.0]\n! Title:  My list \n||mine.example^\n"
        bodies["/other.txt"] = list("other.example")
        bodies["/bad.txt"] = list("clean.example")
    }

    @After
    fun tearDown() = server.shutdown()

    private fun prefs() = context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE)

    private fun list(host: String) = "[Adblock Plus 2.0]\n||$host^\n"

    private fun url(path: String) = server.url(path).toString()

    /** The app after a start: what an earlier one stored is still there. */
    private inner class App(factory: EngineFactory = ListTextEngineFactory()) {
        val store = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = factory))
        val dir = File(context.filesDir, "adblock/lists")
        val controller = FilterListController(
            context = context,
            catalog = FilterListCatalog(
                listOf("ads" to "ads", "track" to "privacy").map { (id, engine) ->
                    ListEntry(id, listOf(engine), ProtectionPreset.STANDARD, url("/$id.txt"))
                },
            ),
            updater = FilterListUpdater(OkHttpClient(), dir, requireHttps = false, maxOwnBytes = 1000),
            storeProvider = { store },
            prefs = prefs(),
            smoke = SmokeCheck(listOf("https://ads.example/a.js"), listOf("https://track.example/t.js"), listOf("https://clean.example/x.png")),
            requestMissing = { missingRequests++ },
        ).also { it.attach(store) }

        fun lists() = controller.state.value.ownLists

        fun blocks(host: String) =
            store.current()!!.ads.check("https://$host/a.js", "https://site.test/", RequestType.SCRIPT).shouldBlock

        fun storedOwn() = dir.list().orEmpty().filter { it.startsWith("own-") }

        suspend fun add(vararg paths: String) {
            paths.forEach { controller.addOwnList(url(it)) }
            controller.refresh()
        }
    }

    @Test
    fun anAddedListIsPendingUntilARefresh_thenBlocksAndHasItsOwnTitle() = runBlocking<Unit> {
        val app = App()
        app.controller.addOwnList(url("/mine.txt"))
        assertThat(app.lists().single().isPending).isTrue()

        assertThat(app.controller.refresh()).isTrue()

        assertThat(app.blocks("mine.example")).isTrue()
        assertThat(app.blocks("ads.example")).isTrue()
        assertThat(app.lists().single().title).isEqualTo("My list")
        assertThat(app.lists().single().isPending).isFalse()
        assertThat(app.lists().single().problem).isNull()
    }

    @Test
    fun aListThatBreaksBlockingIsLeftOut_andTheOthersStay() = runBlocking<Unit> {
        val app = App()
        app.add("/mine.txt", "/bad.txt", "/other.txt")

        assertThat(app.lists().map { it.problem }).containsExactly(null, FilterListProblem.BREAKS_BLOCKING, null).inOrder()
        assertThat(app.blocks("mine.example")).isTrue()
        assertThat(app.blocks("other.example")).isTrue()
        assertThat(app.blocks("clean.example")).isFalse()
        assertThat(app.controller.state.value.lastError).isNull()

        app.controller.refresh()
        assertThat(app.lists()[1].problem).isEqualTo(FilterListProblem.BREAKS_BLOCKING)

        bodies["/bad.txt"] = list("fixed.example")
        app.controller.refresh()
        assertThat(app.lists()[1].problem).isNull()
        assertThat(app.blocks("fixed.example")).isTrue()
    }

    @Test
    fun aBrokenListOfTheCatalogIsNotBlamedOnTheUsersList() = runBlocking<Unit> {
        val app = App()
        app.add("/mine.txt")
        bodies["/ads.txt"] = list("clean.example")

        assertThat(app.controller.refresh()).isFalse()

        assertThat(app.lists().single().problem).isNull()
        assertThat(app.blocks("ads.example")).isTrue()
        assertThat(app.blocks("mine.example")).isTrue()
    }

    @Test
    fun aListThatDoesNotDownloadSaysWhy_andTheUpdateStillSucceeds() = runBlocking<Unit> {
        bodies["/page.txt"] = "<!DOCTYPE html><html></html>"
        bodies["/huge.txt"] = "! big\n" + "||x.example^\n".repeat(100)
        val app = App()
        app.controller.addOwnList(url("/gone.txt"))
        app.controller.addOwnList(url("/page.txt"))
        app.controller.addOwnList(url("/huge.txt"))

        assertThat(app.controller.refreshOutcome()).isEqualTo(RefreshOutcome.OK)

        assertThat(app.lists().map { it.problem })
            .containsExactly(FilterListProblem.DOWNLOAD, FilterListProblem.NOT_A_LIST, FilterListProblem.TOO_LARGE).inOrder()
        assertThat(app.controller.state.value.lastError).isNull()
        assertThat(app.blocks("ads.example")).isTrue()
    }

    @Test
    fun aListTurnedOffOrRemovedStopsBlockingAndItsFilesAreDeleted() = runBlocking<Unit> {
        val app = App()
        app.add("/mine.txt", "/other.txt")

        app.controller.setOwnList(app.lists()[0].id, false)
        assertThat(app.blocks("mine.example")).isFalse()
        assertThat(app.blocks("other.example")).isTrue()
        assertThat(app.lists()).hasSize(2)

        app.controller.removeOwnList(app.lists()[1].id)
        assertThat(app.blocks("other.example")).isFalse()
        assertThat(app.blocks("ads.example")).isTrue()
        assertThat(app.lists()).hasSize(1)
        assertThat(app.storedOwn()).isEmpty()
    }

    @Test
    fun theSameAddressIsAddedOnce_andTurnsTheListOn() = runBlocking<Unit> {
        val app = App()
        app.add("/mine.txt")
        app.controller.setOwnList(app.lists().single().id, false)

        app.controller.addOwnList(url("/mine.txt"))

        assertThat(app.lists().single().isOn).isTrue()
    }

    @Test
    fun aRestartUsesTheListsThatWereChecked_andAsksForThoseThatWereNot() = runBlocking<Unit> {
        App().add("/mine.txt", "/bad.txt")

        val second = App()
        second.store.swap(second.store.load(context))
        assertThat(second.blocks("mine.example")).isTrue()
        assertThat(second.blocks("clean.example")).isFalse()
        assertThat(missingRequests).isEqualTo(0)

        second.controller.addOwnList(url("/other.txt"))
        val third = App()
        third.store.swap(third.store.load(context))
        assertThat(third.blocks("other.example")).isFalse()
        assertThat(missingRequests).isEqualTo(1)

        third.controller.refreshStale()
        assertThat(third.blocks("other.example")).isTrue()
    }

    @Test
    fun aStartThatCannotBuildWithTheUsersListStartsWithoutIt() = runBlocking<Unit> {
        App().add("/mine.txt")
        File(context.filesDir, "adblock").listFiles().orEmpty().filter { it.name.endsWith(".bin") }.forEach { it.delete() }
        val app = App(FailingWithOwnLists())

        app.store.swap(app.store.load(context))

        assertThat(app.blocks("ads.example")).isTrue()
        assertThat(app.blocks("mine.example")).isFalse()
    }

    private class FailingWithOwnLists(private val inner: EngineFactory = ListTextEngineFactory()) : EngineFactory {
        override fun compile(lists: List<ListFile>, resourcesJson: String?): CompiledEngine? {
            if (lists.any { it.file.name.startsWith("own-") }) throw OutOfMemoryError("compile")
            return inner.compile(lists, resourcesJson)
        }

        override fun restore(blob: File, resourcesJson: String?): ContentMatcher? = inner.restore(blob, resourcesJson)
    }

    @Test
    fun anOwnListIsNeverTrusted() = runBlocking<Unit> {
        val trust = mutableMapOf<String, Boolean>()
        val inner = ListTextEngineFactory()
        val app = App(object : EngineFactory by inner {
            override fun compile(lists: List<ListFile>, resourcesJson: String?): CompiledEngine? {
                lists.forEach { trust[it.file.name] = it.trusted }
                return inner.compile(lists, resourcesJson)
            }
        })

        app.add("/mine.txt")

        assertThat(trust.filterKeys { it.startsWith("own-") }.values).containsExactly(false)
    }

    /** As the Persian and Serbo-Croatian lists: a byte order mark, compound conditions and includes. */
    @Test
    fun aListWithAByteOrderMarkConditionsAndIncludesWorks_andAChangedIncludeIsNoticed() = runBlocking<Unit> {
        bodies["/mine.txt"] = "\uFEFF! Title: Mark\n!#if (adguard && adguard_app_android)\n||no.example^\n!#endif\n" +
            "!#if (env_mobile || env_firefox) && !adguard\n!#include part.txt\n!#endif\n"
        bodies["/part.txt"] = "||part.example^\n"
        val app = App()
        app.add("/mine.txt")

        assertThat(app.lists().single().title).isEqualTo("Mark")
        assertThat(app.blocks("part.example")).isTrue()
        assertThat(app.blocks("no.example")).isFalse()

        bodies["/part.txt"] = "||part2.example^\n"
        app.controller.refresh()
        assertThat(app.blocks("part2.example")).isTrue()
    }

    @Test
    fun anUnchangedListWithoutIncludesIsNotDownloadedAgain() = runBlocking<Unit> {
        val app = App()
        app.add("/mine.txt")
        app.controller.refresh()

        assertThat(served.filter { "mine" in it }).containsExactly("/mine.txt 200", "/mine.txt 304").inOrder()
    }

    @Test
    fun anAddressIsCompletedOrRefused() {
        assertThat(OwnFilterLists.normalized(" https://Example.org/a.txt#top ")).isEqualTo("https://example.org/a.txt")
        assertThat(OwnFilterLists.normalized("example.org/a.txt?x=1")).isEqualTo("https://example.org/a.txt?x=1")
        for (bad in listOf("", "http://example.org/a.txt", "ftp://example.org/a", "two words.txt", "word", "||ads.example^")) {
            assertThat(OwnFilterLists.normalized(bad)).isNull()
        }
    }
}
