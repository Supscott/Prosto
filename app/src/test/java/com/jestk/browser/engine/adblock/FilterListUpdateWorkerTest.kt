package com.jestk.browser.engine.adblock

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.testing.WorkManagerTestInitHelper
import androidx.work.workDataOf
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

@RunWith(RobolectricTestRunner::class)
class FilterListUpdateWorkerTest {
    private lateinit var context: Context
    private val server = MockWebServer()
    private var store = EngineStore(NativeBackend({ true }, { "v1" }, ListTextEngineFactory()))
    private var now = 1_800_000_000_000L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "adblock").deleteRecursively()
        context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE).edit().clear().commit()
        server.start()
        install()
    }

    private fun install(client: OkHttpClient = OkHttpClient(), engines: EngineFactory = ListTextEngineFactory()) {
        store = EngineStore(NativeBackend({ true }, { "v1" }, engines))
        val controller = FilterListController(
            context = context,
            catalog = FilterListCatalog(
                listOf(
                    ListEntry("easylist", listOf("ads"), ProtectionPreset.STANDARD, server.url("/easylist.txt").toString()),
                    ListEntry("easyprivacy", listOf("privacy"), ProtectionPreset.STANDARD, server.url("/easyprivacy.txt").toString()),
                ),
            ),
            updater = FilterListUpdater(client, File(context.filesDir, "adblock/lists"), clock = { now }, requireHttps = false),
            storeProvider = { store },
            prefs = context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE),
            smoke = SmokeCheck(listOf("https://ads.example/a.js"), listOf("https://track.example/t.js"), listOf("https://clean.example/")),
        )
        controller.attach(store)
        FilterListServices.override = controller
    }

    @After
    fun tearDown() {
        FilterListServices.override = null
        server.shutdown()
    }

    private fun worker(attempt: Int = 0) =
        TestListenableWorkerBuilder<FilterListUpdateWorker>(context).setRunAttemptCount(attempt).build()

    private fun staleWorker() = TestListenableWorkerBuilder<FilterListUpdateWorker>(context)
        .setInputData(workDataOf(FilterListUpdateWorker.KEY_STALE_ONLY to true)).build()

    /** Runs the any-network job and returns the paths it asked the server for. */
    private fun staleRun(vararg answers: MockResponse): List<String?> = runBlocking {
        answers.forEach { server.enqueue(it) }
        val before = server.requestCount
        assertThat(staleWorker().doWork()).isEqualTo(ListenableWorker.Result.success())
        List(server.requestCount - before) { server.takeRequest().path }
    }

    private fun list(host: String) = MockResponse().setBody("! t\n||$host^\n").setHeader("ETag", "\"$host\"")

    @Test
    fun success_updatesAndSwapsTheEngines() = runBlocking {
        server.enqueue(MockResponse().setBody("! t\n||ads.example^\n"))
        server.enqueue(MockResponse().setBody("! t\n||track.example^\n"))

        val result = worker().doWork()

        assertThat(result).isEqualTo(ListenableWorker.Result.success())
        assertThat(store.current()).isNotNull()
    }

    @Test
    fun onAnyNetwork_onlyListsFourDaysOldAreRefreshed() {
        assertThat(staleRun(list("ads.example"), list("track.example"))).containsExactly("/easylist.txt", "/easyprivacy.txt")
        assertThat(store.current()).isNotNull()

        now += TimeUnit.DAYS.toMillis(4) - 1
        assertThat(staleRun()).isEmpty()

        now += 1
        val unchanged = MockResponse().setResponseCode(304)
        assertThat(staleRun(unchanged, unchanged)).containsExactly("/easylist.txt", "/easyprivacy.txt")
        assertThat(staleRun()).isEmpty()
    }

    @Test
    fun onAnyNetwork_aListThatKeepsFailingDoesNotReloadTheOthers() {
        staleRun(list("ads.example"), list("track.example"))
        now += TimeUnit.DAYS.toMillis(4)
        assertThat(staleRun(list("ads.example"), MockResponse().setResponseCode(503))).hasSize(2)

        now += TimeUnit.DAYS.toMillis(1)
        assertThat(staleRun(list("track.example"))).containsExactly("/easyprivacy.txt")
        assertThat(staleRun()).isEmpty()
    }

    @Test
    fun aFetchTimeInTheFuture_countsAsStale() {
        staleRun(list("ads.example"), list("track.example"))

        now -= TimeUnit.DAYS.toMillis(30)

        assertThat(staleRun(list("ads.example"), list("track.example"))).hasSize(2)
    }

    @Test
    fun theDailyJobWaitsForWifi_andTheStaleOneTakesAnyNetwork() {
        WorkManagerTestInitHelper.initializeTestWorkManager(context)

        FilterListScheduler.schedulePeriodic(context)

        val constraints = listOf(FilterListScheduler.PERIODIC, FilterListScheduler.PERIODIC_STALE).map { name ->
            WorkManager.getInstance(context).getWorkInfosForUniqueWork(name).get().single().constraints
        }
        assertThat(constraints.map { it.requiredNetworkType }).containsExactly(NetworkType.UNMETERED, NetworkType.CONNECTED).inOrder()
        assertThat(constraints.all { it.requiresBatteryNotLow() }).isTrue()
    }

    @Test
    fun failure_retriesAFewTimesThenGivesUpUntilTheNextPeriod() = runBlocking {
        repeat(2) { server.enqueue(MockResponse().setResponseCode(503)) }
        assertThat(worker(attempt = 0).doWork()).isEqualTo(ListenableWorker.Result.retry())

        repeat(2) { server.enqueue(MockResponse().setResponseCode(503)) }
        assertThat(worker(attempt = 3).doWork()).isEqualTo(ListenableWorker.Result.success())
    }

    @Test
    fun aListRunningOutOfMemory_failsTheJobWithoutARetry() = runBlocking {
        install(client = OkHttpClient.Builder().addInterceptor { throw OutOfMemoryError("heap") }.build())

        assertThat(worker(attempt = 0).doWork()).isEqualTo(ListenableWorker.Result.failure())
        assertThat(server.requestCount).isEqualTo(0)
    }

    @Test
    fun anEngineBuildRunningOutOfMemory_failsTheJobWithoutARetry() = runBlocking {
        install(engines = ListTextEngineFactory(compileError = OutOfMemoryError("compile")))
        server.enqueue(MockResponse().setBody("! t\n||ads.example^\n"))
        server.enqueue(MockResponse().setBody("! t\n||track.example^\n"))

        assertThat(worker(attempt = 0).doWork()).isEqualTo(ListenableWorker.Result.failure())
    }
}
