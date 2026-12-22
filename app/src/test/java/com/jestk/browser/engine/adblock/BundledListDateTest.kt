package com.jestk.browser.engine.adblock

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.util.concurrent.TimeUnit

/** APP-611: of a downloaded list and the copy in the APK, the engines get the newer one. */
@RunWith(RobolectricTestRunner::class)
class BundledListDateTest {
    private lateinit var context: Context
    private lateinit var server: MockWebServer
    private lateinit var listsDir: File
    private lateinit var bundled: String

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "adblock").deleteRecursively()
        context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        listsDir = File(context.filesDir, "adblock/lists").apply { mkdirs() }
        server = MockWebServer().apply { start() }
        bundled = FilterAssets(context.assets, "standard").readById("ads").getValue("easylist")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    /** Keeps the lists it is given; its engines block `ad.example`, for the smoke check. Nothing is cached. */
    private class RecordingFactory : EngineFactory {
        val compiled = mutableListOf<List<String>>()

        override fun compile(lists: List<ListText>, resourcesJson: String?): CompiledEngine {
            compiled += lists.map { it.text }
            return CompiledEngine(FakeContentMatcher(mapOf("ad.example" to MatchResult.BLOCK)), save = null)
        }

        override fun restore(blob: File, resourcesJson: String?): ContentMatcher? = null
    }

    /** The app as installed from an APK whose easylist was downloaded at [bundledAt]. */
    private inner class App(bundledAt: Long?, now: Long = 9_000L) {
        val factory = RecordingFactory()
        private val store = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = factory))
        val controller = FilterListController(
            context = context,
            catalog = FilterListCatalog(
                listOf(ListEntry("easylist", listOf("ads"), ProtectionPreset.STANDARD, server.url("/easylist.txt").toString(), bundledAt)),
            ),
            updater = FilterListUpdater(OkHttpClient(), listsDir, clock = { now }, requireHttps = false),
            storeProvider = { store },
            prefs = context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE),
            smoke = SmokeCheck(listOf(AD), listOf(AD), emptyList()),
        )

        init {
            controller.attach(store)
        }

        /** The ads lists the engine is built from at the start of the app. */
        fun adsListsAtStartup(): List<String> {
            store.swap(store.load(context))
            return factory.compiled.first()
        }
    }

    private fun download(meta: String?) {
        File(listsDir, "easylist.txt").writeText(DOWNLOADED)
        File(listsDir, "easylist.meta").run { if (meta == null) delete() else writeText(meta) }
    }

    @Test
    fun aDownloadOlderThanTheBundledCopy_isNotUsed() {
        for (meta in listOf("fetchedAt=2000\n", "fetchedAt=3000\n", null)) {
            download(meta)

            val lists = App(bundledAt = 3_000L).adsListsAtStartup()

            assertThat(lists.contains(bundled)).isTrue()
            assertThat(lists).doesNotContain(DOWNLOADED)
        }
    }

    @Test
    fun aDownloadNewerThanTheBundledCopy_isUsed() {
        download("fetchedAt=3001\n")

        val lists = App(bundledAt = 3_000L).adsListsAtStartup()

        assertThat(lists).contains(DOWNLOADED)
        assertThat(lists.contains(bundled)).isFalse()
    }

    @Test
    fun aListThatIsNotInTheApk_isUsedWhateverItsDate() {
        download("fetchedAt=1\n")

        assertThat(App(bundledAt = null).adsListsAtStartup()).contains(DOWNLOADED)
    }

    @Test
    fun withoutNetworkAfterAnAppUpdate_theBundledCopyIsUsed() = runBlocking<Unit> {
        download("fetchedAt=2000\n")
        assertThat(App(bundledAt = 1_000L).adsListsAtStartup()).contains(DOWNLOADED)
        server.shutdown()

        val updated = App(bundledAt = 3_000L)
        assertThat(updated.adsListsAtStartup().contains(bundled)).isTrue()
        val compiles = updated.factory.compiled.size

        assertThat(updated.controller.refreshOutcome()).isEqualTo(RefreshOutcome.FAILED)
        assertThat(updated.factory.compiled).hasSize(compiles)
        assertThat(updated.controller.selection().extras).isEmpty()
    }

    @Test
    fun aDownloadTheServerStillHas_isUsedAgainAfterTheRefresh() = runBlocking<Unit> {
        download("etag=\"a\"\nfetchedAt=2000\n")
        val app = App(bundledAt = 3_000L, now = 2_000L + FilterListController.STALE_AFTER_MS)
        app.adsListsAtStartup()
        server.enqueue(MockResponse().setResponseCode(304))

        assertThat(app.controller.refreshStale()).isEqualTo(RefreshOutcome.OK)

        assertThat(server.takeRequest(5, TimeUnit.SECONDS)?.getHeader("If-None-Match")).isEqualTo("\"a\"")
        assertThat(app.controller.selection().extras.getValue("ads").single().text).isEqualTo(DOWNLOADED)
    }

    @Test
    fun theCatalogSaysWhenEachBundledListWasDownloaded() {
        val catalog = FilterListCatalog.load(context.assets)
        val names = listOf("ads", "privacy").flatMap { FilterAssets(context.assets, "standard").names(it) }.toSet()

        for (entry in catalog.entries) {
            assertThat(entry.bundledAt != null).isEqualTo("${entry.id}.txt" in names)
        }
        assertThat(FilterListCatalog.parse(ONE_LIST).entries.single().bundledAt).isEqualTo(1_769_860_800_000L)
    }

    private companion object {
        const val AD = "https://ad.example/a.js"
        const val DOWNLOADED = "[Adblock Plus 2.0]\n||downloaded.example^\n"
        const val ONE_LIST = """{"lists":[{"id":"a","engine":["ads"],"preset":"standard","url":"https://a.test/a.txt",
            "bundledAt":"2026-01-31T12:00:00Z"}],"trusted":[]}"""
    }
}
