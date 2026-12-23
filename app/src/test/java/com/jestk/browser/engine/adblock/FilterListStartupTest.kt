package com.jestk.browser.engine.adblock

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** The startup load against a refresh that runs beside it (APP-624), and a start that builds no engines (APP-625). */
@RunWith(RobolectricTestRunner::class)
class FilterListStartupTest {
    private lateinit var context: Context
    private lateinit var server: MockWebServer
    private lateinit var listsDir: File
    private lateinit var store: EngineStore
    private lateinit var controller: FilterListController

    private val bodies = mutableMapOf<String, String>()

    private val smoke = SmokeCheck(
        blockedAds = listOf("https://ads.example/a.js"),
        blockedTrackers = listOf("https://track.example/t.js"),
        allowed = listOf("https://clean.example/x.png"),
    )

    /** Holds the first compile, which is the startup load's, until [release]; it then fails with [startError], when set. */
    private class HeldFactory(private val startError: Throwable? = null) : EngineFactory {
        val inner = ListTextEngineFactory()
        val held = CountDownLatch(1)
        val release = CountDownLatch(1)
        private val first = AtomicBoolean(true)

        override fun compile(lists: List<ListFile>, resourcesJson: String?): CompiledEngine? {
            if (first.getAndSet(false)) {
                held.countDown()
                release.await(WAIT_S, TimeUnit.SECONDS)
                startError?.let { throw it }
            }
            return inner.compile(lists, resourcesJson)
        }

        override fun restore(blob: File, resourcesJson: String?): ContentMatcher? = inner.restore(blob, resourcesJson)
    }

    private fun list(host: String) = "[Adblock Plus 2.0]\n! Title: test\n||$host^\n"

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "adblock").deleteRecursively()
        context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val body = bodies[request.path] ?: return MockResponse().setResponseCode(404)
                    return MockResponse().setBody(body)
                }
            }
            start()
        }
        bodies["/easylist.txt"] = list("ads.example")
        bodies["/easyprivacy.txt"] = list("track.example")
        listsDir = File(context.filesDir, "adblock/lists")
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun entry(id: String, engine: String) =
        ListEntry(id, listOf(engine), ProtectionPreset.STANDARD, server.url("/$id.txt").toString())

    private fun useFactory(factory: EngineFactory) {
        store = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = factory))
        controller = FilterListController(
            context = context,
            catalog = FilterListCatalog(listOf(entry("easylist", "ads"), entry("easyprivacy", "privacy"))),
            updater = FilterListUpdater(OkHttpClient(), listsDir, requireHttps = false),
            storeProvider = { store },
            prefs = context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE),
            smoke = smoke,
        )
        controller.attach(store)
    }

    private fun EngineSet.blocks(url: String) = ads.check(url, "https://site.test/", RequestType.SCRIPT).shouldBlock

    private fun refreshBesideAStartupLoad(factory: HeldFactory) = runBlocking {
        useFactory(factory)
        val startup = store.initialize(context, CoroutineScope(SupervisorJob()), Dispatchers.IO)
        assertThat(factory.held.await(WAIT_S, TimeUnit.SECONDS)).isTrue()

        assertThat(controller.refresh()).isTrue()
        val refreshed = store.current()!!
        factory.release.countDown()
        startup.join()

        assertThat(store.current()).isSameInstanceAs(refreshed)
        assertThat(refreshed.blocks("https://ads.example/a.js")).isTrue()
        // The published name is that of the live engines, so the next refresh has nothing to build.
        val compiles = factory.inner.compiles.get()
        assertThat(controller.refresh()).isTrue()
        assertThat(factory.inner.compiles.get()).isEqualTo(compiles)
        assertThat(store.current()).isSameInstanceAs(refreshed)
    }

    @Test
    fun aStartupLoadThatEndsAfterARefresh_leavesItsEnginesLive() {
        refreshBesideAStartupLoad(HeldFactory())
    }

    @Test
    fun aStartupLoadThatFailsAfterARefresh_leavesItsEnginesLiveAndNamed() {
        refreshBesideAStartupLoad(HeldFactory(startError = OutOfMemoryError("compile")))
        assertThat(controller.state.value.loadFailed).isFalse()
        assertThat(controller.state.value.lastError).isNull()
    }

    @Test
    fun aStartThatBuildsNoEngines_isShownAndRebuiltByTheStaleRefreshWithNothingStale() = runBlocking<Unit> {
        useFactory(ListTextEngineFactory())
        controller.refresh()
        File(context.filesDir, "adblock").listFiles().orEmpty().filter { it.isFile }.forEach { it.delete() }
        val engines = ListTextEngineFactory(OutOfMemoryError("compile"))
        useFactory(engines)
        store.swap(store.load(context))

        assertThat(store.current()).isNull()
        assertThat(controller.state.value.loadFailed).isTrue()
        assertThat(controller.state.value.lastError).isEqualTo("engines failed to build (OutOfMemoryError)")

        engines.compileError = null
        assertThat(controller.refreshStale()).isEqualTo(RefreshOutcome.OK)

        assertThat(store.current()?.blocks("https://ads.example/a.js")).isTrue()
        assertThat(controller.state.value.loadFailed).isFalse()
        assertThat(controller.state.value.lastError).isNull()
    }

    private companion object {
        const val WAIT_S = 10L
    }
}
