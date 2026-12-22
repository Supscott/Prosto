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
import org.robolectric.shadows.ShadowLog
import java.io.File

@RunWith(RobolectricTestRunner::class)
class FilterListControllerTest {
    private lateinit var context: Context
    private lateinit var server: MockWebServer
    private lateinit var factory: ListTextEngineFactory
    private lateinit var store: EngineStore
    private lateinit var controller: FilterListController
    private lateinit var listsDir: File

    private val bodies = mutableMapOf<String, String>()

    /** What the server answered, as "<path> <code>": a conditional request that finds the list unchanged gets 304. */
    private val served = java.util.Collections.synchronizedList(mutableListOf<String>())

    private val smoke = SmokeCheck(
        blockedAds = listOf("https://ads.example/a.js"),
        blockedTrackers = listOf("https://track.example/t.js"),
        allowed = listOf("https://clean.example/x.png"),
    )

    private fun list(vararg hosts: String) = "[Adblock Plus 2.0]\n! Title: test\n" + hosts.joinToString("") { "||$it^\n" }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "adblock").deleteRecursively()
        context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest): MockResponse {
                    val body = bodies[request.path] ?: return MockResponse().setResponseCode(404).also { served += "${request.path} 404" }
                    val etag = "\"${body.hashCode()}\""
                    if (request.getHeader("If-None-Match") == etag) {
                        served += "${request.path} 304"
                        return MockResponse().setResponseCode(304)
                    }
                    served += "${request.path} 200"
                    return MockResponse().setBody(body).setHeader("ETag", etag)
                }
            }
            start()
        }
        bodies["/easylist.txt"] = list("ads.example")
        bodies["/easyprivacy.txt"] = list("track.example")
        bodies["/strict-ads.txt"] = list("strict-ads.example")
        bodies["/strict-privacy.txt"] = list("strict-track.example")
        factory = ListTextEngineFactory()
        store = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = factory))
        listsDir = File(context.filesDir, "adblock/lists")
        controller = newController()
        controller.attach(store)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun entry(id: String, engine: String, preset: ProtectionPreset) =
        ListEntry(id, listOf(engine), preset, server.url("/$id.txt").toString())

    private fun newController(client: OkHttpClient = OkHttpClient()) = FilterListController(
        context = context,
        catalog = FilterListCatalog(
            listOf(
                entry("easylist", "ads", ProtectionPreset.STANDARD),
                entry("easyprivacy", "privacy", ProtectionPreset.STANDARD),
                entry("strict-ads", "ads", ProtectionPreset.STRICT),
                entry("strict-privacy", "privacy", ProtectionPreset.STRICT),
            ),
        ),
        updater = FilterListUpdater(client, listsDir, requireHttps = false),
        storeProvider = { store },
        prefs = context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE),
        smoke = smoke,
    )

    private fun EngineSet.blocks(url: String) = ads.check(url, "https://site.test/", RequestType.SCRIPT).shouldBlock ||
        privacy.check(url, "https://site.test/", RequestType.SCRIPT).shouldBlock

    private fun publishBundled(): EngineSet = store.load(context)!!.also { store.swap(it) }

    @Test
    fun refresh_buildsSmokeChecksAndSwapsInTheDownloadedLists() = runBlocking {
        val old = publishBundled()

        val ok = controller.refresh()

        assertThat(ok).isTrue()
        val live = store.current()!!
        assertThat(live).isNotSameInstanceAs(old)
        assertThat(live.blocks("https://ads.example/a.js")).isTrue()
        assertThat(live.blocks("https://track.example/t.js")).isTrue()
        assertThat((old.ads as ListTextEngineFactory.TextMatcher).closed).isTrue()
        val state = controller.state.value
        assertThat(state.isUpdating).isFalse()
        assertThat(state.lastError).isNull()
        assertThat(state.lastUpdatedAt).isNotNull()
        assertThat(state.ruleCount).isEqualTo(live.rulesCount)
        assertThat(listsDir.listFiles().orEmpty().filter { it.name.endsWith(".prev") }).isEmpty()
    }

    /** The daily job in a process that WorkManager started: no Activity has loaded the native library (APP-636). */
    @Test
    fun refreshInAProcessWithoutTheActivity_loadsTheNativeLibraryFirst() = runBlocking {
        var loaded = false
        val backend = NativeBackend(
            load = { true.also { loaded = true } },
            version = { if (loaded) "v1" else throw UnsatisfiedLinkError("nativeVersion") },
            factory = factory,
        )
        store = EngineStore(backend)
        controller = newController().also { it.attach(store) }

        assertThat(controller.refresh()).isTrue()

        assertThat(store.current()!!.blocks("https://ads.example/a.js")).isTrue()
        assertThat(File(listsDir, "easylist.txt").exists()).isTrue()
    }

    @Test
    fun secondRefreshWithNothingNew_doesNotRebuild() = runBlocking {
        publishBundled()
        controller.refresh()
        val compiles = factory.compiles.get()

        controller.refresh()

        assertThat(factory.compiles.get()).isEqualTo(compiles)
    }

    @Test
    fun downloadedListsAreLoadedAtStartup() = runBlocking {
        controller.refresh()
        val restarted = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = ListTextEngineFactory()))
        newController().attach(restarted)

        val set = restarted.load(context)!!

        assertThat(set.blocks("https://ads.example/a.js")).isTrue()
    }

    private fun storeOnDisk(id: String, fetchedAt: Long) {
        listsDir.mkdirs()
        File(listsDir, "$id.txt").writeText(list("$id.example"))
        File(listsDir, "$id.meta").writeText("fetchedAt=$fetchedAt\n")
    }

    /** A fresh process: a new controller over the same directory, then the startup engine load. */
    private fun restart(): FilterListController {
        val restarted = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = ListTextEngineFactory()))
        return newController().also {
            it.attach(restarted)
            restarted.load(context)
        }
    }

    private fun logged() = ShadowLog.getLogsForTag("FilterListController").map { it.msg }

    @Test
    fun restart_publishesTheNewestStoredFetchTime() {
        storeOnDisk("easylist", 2_000L)
        storeOnDisk("easyprivacy", 1_000L)

        val state = restart().state.value

        assertThat(state.lastUpdatedAt).isEqualTo(2_000L)
        assertThat(state.strictReady).isFalse()
    }

    @Test
    fun restartOnStrictWithAllListsOnDisk_isStrictReady() {
        context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE).edit()
            .putString("preset", ProtectionPreset.STRICT.id).commit()
        storeOnDisk("strict-ads", 1_000L)
        storeOnDisk("strict-privacy", 1_000L)

        val state = restart().state.value

        assertThat(state.preset).isEqualTo(ProtectionPreset.STRICT)
        assertThat(state.strictReady).isTrue()
    }

    @Test
    fun failedList_isLoggedWithItsIdAndReason() = runBlocking<Unit> {
        bodies.remove("/easyprivacy.txt")

        controller.refresh()

        assertThat(logged().filter { it.startsWith("easyprivacy: ") && "HTTP 404" in it }).hasSize(1)
        assertThat(logged().filter { it.startsWith("easylist: ") }).isEmpty()
    }

    @Test
    fun failedRebuild_logsItsError() = runBlocking<Unit> {
        bodies["/easylist.txt"] = list("something-else.example")

        controller.refresh()

        assertThat(logged()).contains("rebuild: smoke check failed")
    }

    @Test
    fun failedSmokeCheck_keepsTheLiveEnginesAndDeletesTheBadFile() = runBlocking {
        controller.refresh()
        val live = store.current()!!
        bodies["/easylist.txt"] = list("something-else.example")

        val ok = controller.refresh()

        assertThat(ok).isFalse()
        assertThat(controller.state.value.lastError).contains("smoke check failed")
        assertThat(store.current()).isSameInstanceAs(live)
        assertThat((live.ads as ListTextEngineFactory.TextMatcher).closed).isFalse()
        assertThat(File(listsDir, "easylist.txt").readText()).contains("ads.example")
        assertThat(listsDir.listFiles().orEmpty().filter { it.name.endsWith(".prev") }).isEmpty()
    }

    @Test
    fun failedFirstDownload_deletesTheBadFile() = runBlocking {
        bodies["/easylist.txt"] = list("something-else.example")

        controller.refresh()

        assertThat(File(listsDir, "easylist.txt").exists()).isFalse()
        assertThat(File(listsDir, "easylist.meta").exists()).isFalse()
    }

    @Test
    fun invalidDownload_isReportedAndTheEngineStaysUntouched() = runBlocking {
        val old = publishBundled()
        bodies["/easylist.txt"] = "<html>captive portal</html>"

        val ok = controller.refresh()

        assertThat(ok).isFalse()
        assertThat(controller.state.value.lastError).contains("easylist")
        assertThat(store.current()).isSameInstanceAs(old)
    }

    @Test
    fun strict_isDownloadedOnDemandAndDroppedBackToStandard() = runBlocking {
        controller.refresh()
        assertThat(File(listsDir, "strict-ads.txt").exists()).isFalse()
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isFalse()

        controller.setPreset(ProtectionPreset.STRICT)
        val ok = controller.downloadPreset(ProtectionPreset.STRICT)

        assertThat(ok).isTrue()
        assertThat(controller.state.value.strictReady).isTrue()
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isTrue()
        assertThat(store.current()!!.blocks("https://strict-track.example/t.js")).isTrue()
        assertThat(store.current()!!.blocks("https://ads.example/a.js")).isTrue()

        controller.setPreset(ProtectionPreset.STANDARD)

        assertThat(File(listsDir, "strict-ads.txt").exists()).isFalse()
        assertThat(File(listsDir, "strict-privacy.txt").exists()).isFalse()
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isFalse()
        assertThat(store.current()!!.blocks("https://ads.example/a.js")).isTrue()
        assertThat(File(context.filesDir, "adblock").listFiles().orEmpty().filter { "-strict-" in it.name }).isEmpty()
        assertThat(controller.state.value.strictReady).isFalse()
    }

    @Test
    fun strictWithAMissingList_behavesLikeStandard() = runBlocking {
        bodies.remove("/strict-privacy.txt")
        controller.setPreset(ProtectionPreset.STRICT)

        val ok = controller.refresh()

        assertThat(ok).isFalse()
        assertThat(controller.state.value.strictReady).isFalse()
        assertThat(controller.selection().preset).isEqualTo("standard")
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isFalse()
        assertThat(store.current()!!.blocks("https://ads.example/a.js")).isTrue()
    }

    @Test
    fun presetIsPersisted() = runBlocking {
        controller.setPreset(ProtectionPreset.STRICT)

        assertThat(newController().preset()).isEqualTo(ProtectionPreset.STRICT)
        assertThat(controller.state.value.preset).isEqualTo(ProtectionPreset.STRICT)
    }

    @Test
    fun downloadPreset_reportsProgressAndClearsItWhenDone() = runBlocking {
        publishBundled()

        val ok = controller.downloadPreset(ProtectionPreset.STRICT)

        assertThat(ok).isTrue()
        assertThat(controller.state.value.progress).isNull()
        assertThat(controller.state.value.strictReady).isTrue()
    }

    @Test
    fun droppingBackToStandard_afterAFailedStrictDownload_clearsTheErrorAndTheLists() = runBlocking {
        publishBundled()
        controller.setPreset(ProtectionPreset.STRICT)
        bodies.remove("/strict-privacy.txt")

        val ok = controller.downloadPreset(ProtectionPreset.STRICT)
        assertThat(ok).isFalse()
        assertThat(controller.state.value.lastError).isNotNull()

        controller.cancelDownload()
        controller.setPreset(ProtectionPreset.STANDARD)

        val state = controller.state.value
        assertThat(state.lastError).isNull()
        assertThat(state.preset).isEqualTo(ProtectionPreset.STANDARD)
        assertThat(state.strictReady).isFalse()
        assertThat(File(listsDir, "strict-ads.txt").exists()).isFalse()
    }

    /** A client whose request for [path] fails with [error] before any bytes arrive. */
    private fun clientFailing(path: String, error: Throwable) = OkHttpClient.Builder()
        .addInterceptor { chain -> if (chain.request().url.encodedPath == path) throw error else chain.proceed(chain.request()) }
        .build()

    @Test
    fun outOfMemoryInOneList_isReportedWithItsIdAndTheOthersStillDownload() = runBlocking {
        controller = newController(clientFailing("/strict-ads.txt", OutOfMemoryError("heap")))
        controller.attach(store)
        controller.setPreset(ProtectionPreset.STRICT)

        val ok = controller.refresh()

        assertThat(ok).isFalse()
        val state = controller.state.value
        assertThat(state.isUpdating).isFalse()
        assertThat(state.lastError).isEqualTo("strict-ads: out of memory")
        assertThat(File(listsDir, "strict-privacy.txt").exists()).isTrue()
        assertThat(state.strictReady).isFalse()
        assertThat(logged()).contains("strict-ads: out of memory")
    }

    @Test
    fun anUnexpectedErrorDuringRefresh_neverLeavesTheScreenUpdating() = runBlocking {
        controller = newController(clientFailing("/easylist.txt", IllegalStateException("boom")))
        controller.attach(store)

        val ok = controller.refresh()

        assertThat(ok).isFalse()
        val state = controller.state.value
        assertThat(state.isUpdating).isFalse()
        assertThat(state.lastError).isEqualTo("IllegalStateException: boom")
        assertThat(controller.refresh()).isFalse()
        assertThat(controller.state.value.isUpdating).isFalse()
    }

    @Test
    fun switchingToStandardKeepsTheStandardListsAndStrictComesBackByDownloadingAgain() = runBlocking {
        controller.setPreset(ProtectionPreset.STRICT)
        controller.refresh()
        assertThat(controller.state.value.strictReady).isTrue()

        controller.setPreset(ProtectionPreset.STANDARD)

        assertThat(File(listsDir, "easylist.txt").exists()).isTrue()
        assertThat(File(listsDir, "easyprivacy.txt").exists()).isTrue()
        assertThat(File(listsDir, "strict-ads.txt").exists()).isFalse()
        assertThat(controller.state.value.lastUpdatedAt).isNotNull()

        controller.setPreset(ProtectionPreset.STRICT)
        assertThat(controller.state.value.strictReady).isFalse()
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isFalse()
        controller.refresh()

        assertThat(controller.state.value.strictReady).isTrue()
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isTrue()
    }

    @Test
    fun compileRunningOutOfMemory_isNamedInTheErrorAndTheLogAndTheListsAreRolledBack() = runBlocking {
        val failing = object : EngineFactory {
            override fun compile(lists: List<ListFile>, resourcesJson: String?): CompiledEngine? = throw OutOfMemoryError("compile")

            override fun restore(blob: File, resourcesJson: String?): ContentMatcher? = null
        }
        store = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = failing))
        controller = newController()
        controller.attach(store)

        val ok = controller.refresh()

        assertThat(ok).isFalse()
        assertThat(controller.state.value.lastError).isEqualTo("engines failed to build (OutOfMemoryError)")
        assertThat(controller.state.value.isUpdating).isFalse()
        assertThat(logged()).contains("rebuild: engines failed to build (OutOfMemoryError)")
        assertThat(File(listsDir, "easylist.txt").exists()).isFalse()
    }

    @Test
    fun refreshOutcome_tellsANetworkFailureFromRunningOutOfMemory() = runBlocking {
        assertThat(controller.refreshOutcome()).isEqualTo(RefreshOutcome.OK)

        bodies.remove("/easyprivacy.txt")
        assertThat(controller.refreshOutcome(force = true)).isEqualTo(RefreshOutcome.FAILED)

        controller = newController(clientFailing("/easylist.txt", OutOfMemoryError("heap")))
        controller.attach(store)
        assertThat(controller.refreshOutcome(force = true)).isEqualTo(RefreshOutcome.OUT_OF_MEMORY)
    }

    @Test
    fun refreshOutcome_isOutOfMemoryWhenTheEngineBuildRunsOut() = runBlocking {
        store = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = ListTextEngineFactory(OutOfMemoryError("compile"))))
        controller = newController()
        controller.attach(store)

        assertThat(controller.refreshOutcome()).isEqualTo(RefreshOutcome.OUT_OF_MEMORY)
    }

    @Test
    fun refreshOutcome_isFailedForAnEngineBuildErrorThatIsNotMemory() = runBlocking {
        store = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = ListTextEngineFactory(IllegalStateException("native"))))
        controller = newController()
        controller.attach(store)

        assertThat(controller.refreshOutcome()).isEqualTo(RefreshOutcome.FAILED)
    }

    /** The app starts with the downloaded Standard lists, nothing in the cache and engines that do not build. */
    private fun startThatDoesNotBuild(): ListTextEngineFactory = runBlocking {
        controller.refresh()
        File(context.filesDir, "adblock").listFiles().orEmpty().filter { it.isFile }.forEach { it.delete() }
        val engines = ListTextEngineFactory(OutOfMemoryError("compile"))
        useFactory(engines)
        store.swap(store.load(context))
        assertThat(store.current()).isNull()
        engines
    }

    @Test
    fun aFailedStandardLoadAtStartup_isRebuiltByTheNextRefreshWithNothingNew() = runBlocking<Unit> {
        val engines = startThatDoesNotBuild()
        engines.compileError = null
        served.clear()

        assertThat(controller.refresh()).isTrue()

        assertThat(served).containsExactly("/easylist.txt 304", "/easyprivacy.txt 304").inOrder()
        assertThat(store.current()?.blocks("https://ads.example/a.js")).isTrue()
    }

    @Test
    fun afterAFailedStandardLoadAtStartup_aRefreshThatStillFailsSaysSoAndTheOneAfterItBuilds() = runBlocking<Unit> {
        val engines = startThatDoesNotBuild()

        assertThat(controller.refreshOutcome()).isEqualTo(RefreshOutcome.OUT_OF_MEMORY)
        assertThat(controller.state.value.lastError).isEqualTo("engines failed to build (OutOfMemoryError)")
        assertThat(File(listsDir, "easylist.txt").exists()).isTrue()
        engines.compileError = null

        assertThat(controller.refreshOutcome()).isEqualTo(RefreshOutcome.OK)
        assertThat(store.current()?.blocks("https://ads.example/a.js")).isTrue()
    }

    @Test
    fun whenNeitherStrictNorStandardBuildsAtStartup_theNextRefreshBuildsStrict() = runBlocking<Unit> {
        controller.setPreset(ProtectionPreset.STRICT)
        val engines = startThatDoesNotBuild()
        engines.compileError = null

        assertThat(controller.refresh()).isTrue()

        assertThat(store.current()?.blocks("https://strict-ads.example/a.js")).isTrue()
        assertThat(controller.state.value.strictReady).isTrue()
    }

    /** Builds like [ListTextEngineFactory] but runs out of memory on any list set that holds a Strict list while [failing]. */
    private class StrictOomFactory(var failing: Boolean = true) : EngineFactory {
        private val inner = ListTextEngineFactory()
        val strictAttempts = java.util.concurrent.atomic.AtomicInteger()

        override fun compile(lists: List<ListFile>, resourcesJson: String?): CompiledEngine? {
            if (lists.any { "||strict-" in it.text }) {
                strictAttempts.incrementAndGet()
                if (failing) throw OutOfMemoryError("compile")
            }
            return inner.compile(lists, resourcesJson)
        }

        override fun restore(blob: File, resourcesJson: String?): ContentMatcher? = inner.restore(blob, resourcesJson)
    }

    private fun useFactory(engines: EngineFactory) {
        store = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = engines))
        controller = newController()
        controller.attach(store)
    }

    private fun strictRequests() = served.filter { "strict" in it }

    private fun leftovers() = listsDir.listFiles().orEmpty().filter { it.name.endsWith(".prev") || it.name.endsWith(".tmp") }

    /** Standard is live, then Strict is chosen and its first build runs out of memory. */
    private fun strictThatDoesNotBuild(): StrictOomFactory = runBlocking {
        val engines = StrictOomFactory()
        useFactory(engines)
        controller.refresh()
        controller.setPreset(ProtectionPreset.STRICT)
        served.clear()
        assertThat(controller.refresh()).isFalse()
        engines
    }

    @Test
    fun failedStrictBuild_keepsTheDownloadedListsAndARetryBuildsWithoutDownloadingThemAgain() = runBlocking {
        useFactory(StrictOomFactory())
        controller.refresh()
        val live = store.current()!!
        controller.setPreset(ProtectionPreset.STRICT)
        served.clear()

        assertThat(controller.refresh()).isFalse()

        val state = controller.state.value
        assertThat(state.lastError).isEqualTo("engines failed to build (OutOfMemoryError)")
        assertThat(state.isUpdating).isFalse()
        assertThat(state.strictReady).isFalse()
        assertThat(File(listsDir, "strict-ads.txt").exists()).isTrue()
        assertThat(File(listsDir, "strict-privacy.txt").exists()).isTrue()
        assertThat(leftovers()).isEmpty()
        assertThat(store.current()).isSameInstanceAs(live)
        assertThat(store.current()!!.blocks("https://ads.example/a.js")).isTrue()
        assertThat(strictRequests()).containsExactly("/strict-ads.txt 200", "/strict-privacy.txt 200").inOrder()
    }

    @Test
    fun retryAfterAFailedStrictBuild_reusesTheListsAndPublishesStrict() = runBlocking {
        val engines = strictThatDoesNotBuild()
        engines.failing = false
        served.clear()

        val ok = controller.refresh()

        assertThat(ok).isTrue()
        assertThat(strictRequests()).containsExactly("/strict-ads.txt 304", "/strict-privacy.txt 304").inOrder()
        val state = controller.state.value
        assertThat(state.strictReady).isTrue()
        assertThat(state.lastError).isNull()
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isTrue()
        assertThat(restart().state.value.strictReady).isTrue()
    }

    @Test
    fun afterAFailedStrictBuild_aRestartStartsOnStandardAndDoesNotBuildStrictAgain() = runBlocking {
        strictThatDoesNotBuild()
        val engines = StrictOomFactory()
        store = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = engines))
        val restartedController = newController().also { it.attach(store) }

        val set = store.load(context)!!

        assertThat(engines.strictAttempts.get()).isEqualTo(0)
        assertThat(set.blocks("https://ads.example/a.js")).isTrue()
        assertThat(set.blocks("https://strict-ads.example/a.js")).isFalse()
        val state = restartedController.state.value
        assertThat(state.strictReady).isFalse()
        assertThat(state.preset).isEqualTo(ProtectionPreset.STRICT)
        assertThat(state.lastError).isEqualTo("engines failed to build (OutOfMemoryError)")
        engines.failing = false
        assertThat(restartedController.refresh()).isTrue()
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isTrue()
        assertThat(restartedController.state.value.strictReady).isTrue()
    }

    @Test
    fun strictListsOnDiskThatDoNotBuildAtStartup_fallBackToStandardAndSayWhy() {
        context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE).edit()
            .putString("preset", ProtectionPreset.STRICT.id).commit()
        storeOnDisk("strict-ads", 1_000L)
        storeOnDisk("strict-privacy", 1_000L)
        val engines = StrictOomFactory()
        val restarted = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = engines))
        val restartedController = newController().also { it.attach(restarted) }

        val set = restarted.load(context)

        assertThat(set).isNotNull()
        assertThat(set!!.blocks("https://strict-ads.example/a.js")).isFalse()
        assertThat(engines.strictAttempts.get()).isEqualTo(1)
        assertThat(restartedController.state.value.strictReady).isFalse()
        assertThat(restartedController.state.value.lastError).isEqualTo("engines failed to build (OutOfMemoryError)")

        val again = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = engines))
        val againController = newController().also { it.attach(again) }
        assertThat(again.load(context)).isNotNull()
        assertThat(engines.strictAttempts.get()).isEqualTo(1)
        assertThat(againController.state.value.lastError).isEqualTo("engines failed to build (OutOfMemoryError)")
    }

    @Test
    fun switchingToStandardAfterAFailedStrictBuild_deletesTheKeptListsAndStrictDownloadsAgain() = runBlocking {
        val engines = strictThatDoesNotBuild()

        controller.setPreset(ProtectionPreset.STANDARD)

        assertThat(File(listsDir, "strict-ads.txt").exists()).isFalse()
        assertThat(File(listsDir, "strict-privacy.txt").exists()).isFalse()
        val state = controller.state.value
        assertThat(state.lastError).isNull()
        assertThat(state.strictReady).isFalse()
        assertThat(restart().state.value.lastError).isNull()

        engines.failing = false
        controller.setPreset(ProtectionPreset.STRICT)
        served.clear()
        assertThat(controller.refresh()).isTrue()

        assertThat(strictRequests()).containsExactly("/strict-ads.txt 200", "/strict-privacy.txt 200").inOrder()
        assertThat(controller.state.value.strictReady).isTrue()
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isTrue()
    }

    @Test
    fun aStrictSetThatAlreadyRuns_isNotReplacedByListsThatDoNotBuild() = runBlocking {
        val engines = StrictOomFactory(failing = false)
        useFactory(engines)
        controller.setPreset(ProtectionPreset.STRICT)
        assertThat(controller.refresh()).isTrue()
        val live = store.current()!!
        bodies["/strict-ads.txt"] = list("strict-ads-new.example")
        engines.failing = true

        val ok = controller.refresh()

        assertThat(ok).isFalse()
        assertThat(File(listsDir, "strict-ads.txt").readText()).contains("strict-ads.example")
        assertThat(store.current()).isSameInstanceAs(live)
        assertThat(controller.state.value.strictReady).isTrue()
        assertThat(restart().state.value.strictReady).isTrue()
        assertThat(leftovers()).isEmpty()
    }

    /** Standard is live and Strict is chosen, but its engines do not build; easylist changes to [easylist] in the same refresh. */
    private fun standardUpdateWithAFailedStrictBuild(easylist: String, factory: EngineFactory = StrictOomFactory()) = runBlocking {
        useFactory(factory)
        controller.refresh()
        controller.setPreset(ProtectionPreset.STRICT)
        bodies["/easylist.txt"] = easylist
        assertThat(controller.refreshOutcome()).isEqualTo(RefreshOutcome.OUT_OF_MEMORY)
        assertThat(controller.state.value.lastError).isEqualTo("engines failed to build (OutOfMemoryError)")
        assertThat(controller.state.value.strictReady).isFalse()
        assertThat(File(listsDir, "strict-ads.txt").exists()).isTrue()
        assertThat(leftovers()).isEmpty()
    }

    @Test
    fun aStandardListThatChangedWithAFailedStrictBuild_isUsedAtOnceAndNotFetchedAgainByARetry() = runBlocking<Unit> {
        val engines = StrictOomFactory()
        standardUpdateWithAFailedStrictBuild(list("ads.example", "ads-new.example"), engines)

        assertThat(File(listsDir, "easylist.txt").readText()).contains("ads-new.example")
        assertThat(store.current()!!.blocks("https://ads-new.example/a.js")).isTrue()
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isFalse()
        val live = store.current()!!
        served.clear()

        assertThat(controller.refresh()).isFalse()

        assertThat(served).hasSize(4)
        assertThat(served.filterNot { it.endsWith(" 304") }).isEmpty()
        assertThat(store.current()).isSameInstanceAs(live)
        engines.failing = false
        assertThat(controller.refresh()).isTrue()
        assertThat(store.current()!!.blocks("https://strict-ads.example/a.js")).isTrue()
        assertThat(store.current()!!.blocks("https://ads-new.example/a.js")).isTrue()
    }

    @Test
    fun aStandardListThatFailsItsOwnSmokeCheckAfterAFailedStrictBuild_goesBackToItsPreviousCopy() {
        standardUpdateWithAFailedStrictBuild(list("something-else.example"))

        assertThat(logged()).contains("rebuild: smoke check failed")
        assertThat(File(listsDir, "easylist.txt").readText()).contains("||ads.example^")
        assertThat(store.current()!!.blocks("https://ads.example/a.js")).isTrue()
        assertThat(store.current()!!.blocks("https://something-else.example/a.js")).isFalse()
    }

    @Test
    fun aStandardListThatDoesNotBuildEitherAfterAFailedStrictBuild_goesBackToItsPreviousCopy() {
        val inner = StrictOomFactory()
        val engines = object : EngineFactory by inner {
            override fun compile(lists: List<ListFile>, resourcesJson: String?): CompiledEngine? {
                if (lists.any { "too-big.example" in it.text }) throw OutOfMemoryError("compile")
                return inner.compile(lists, resourcesJson)
            }
        }
        standardUpdateWithAFailedStrictBuild(list("ads.example", "too-big.example"), engines)

        assertThat(File(listsDir, "easylist.txt").readText()).doesNotContain("too-big.example")
        assertThat(store.current()!!.blocks("https://ads.example/a.js")).isTrue()
    }

    @Test
    fun theFirstStandardListsThatComeWithAFailedStrictBuild_areKeptAndLiveAfterARestartToo() = runBlocking<Unit> {
        useFactory(StrictOomFactory())
        controller.setPreset(ProtectionPreset.STRICT)

        assertThat(controller.refresh()).isFalse()

        assertThat(store.current()!!.blocks("https://track.example/t.js")).isTrue()
        val engines = StrictOomFactory()
        useFactory(engines)
        val set = store.load(context)!!
        assertThat(engines.strictAttempts.get()).isEqualTo(0)
        assertThat(set.blocks("https://track.example/t.js")).isTrue()
    }

    @Test
    fun strictListsThatFailTheSmokeCheck_areDeletedNotKept() = runBlocking {
        useFactory(StrictOomFactory(failing = false))
        controller.refresh()
        controller.setPreset(ProtectionPreset.STRICT)
        bodies["/strict-ads.txt"] = list("clean.example")

        val ok = controller.refresh()

        assertThat(ok).isFalse()
        assertThat(controller.state.value.lastError).isEqualTo("smoke check failed")
        assertThat(File(listsDir, "strict-ads.txt").exists()).isFalse()
        assertThat(File(listsDir, "strict-privacy.txt").exists()).isFalse()
        assertThat(controller.state.value.strictReady).isFalse()
    }

    @Test
    fun aFailedUpdateIsStillShownAfterARestartAndClearedByTheNextGoodOne() = runBlocking {
        bodies.remove("/easyprivacy.txt")
        controller.refresh()

        val restarted = restart()

        assertThat(restarted.state.value.lastError).contains("easyprivacy: HTTP 404")

        bodies["/easyprivacy.txt"] = list("track.example")
        restarted.refresh()

        assertThat(restarted.state.value.lastError).isNull()
        assertThat(restart().state.value.lastError).isNull()
    }
}
