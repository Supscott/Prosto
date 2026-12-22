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

/** APP-634: filter lists for one language, chosen by the phone's languages until the user chooses. */
@RunWith(RobolectricTestRunner::class)
class LanguagePacksTest {
    private lateinit var context: Context
    private lateinit var server: MockWebServer
    private val bodies = mutableMapOf<String, String>()
    private var missingRequests = 0
    private val packs = listOf(LanguagePack("de", listOf("de")), LanguagePack("he", listOf("he")), LanguagePack("ru", listOf("ru", "be")))

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "adblock").deleteRecursively()
        prefs().edit().clear().commit()
        server = MockWebServer().apply {
            dispatcher = object : Dispatcher() {
                override fun dispatch(request: RecordedRequest) =
                    bodies[request.path]?.let { MockResponse().setBody(it) } ?: MockResponse().setResponseCode(404)
            }
            start()
        }
        for (id in listOf("ads", "track", "de-list", "ru-list", "ru-extra")) bodies["/$id.txt"] = "[Adblock Plus 2.0]\n||$id.example^\n"
    }

    @After
    fun tearDown() = server.shutdown()

    private fun prefs() = context.getSharedPreferences(FilterListController.PREFS, Context.MODE_PRIVATE)

    private fun packs(vararg phone: String) = LanguagePacks(prefs(), packs) { phone.toList() }

    private fun entry(id: String, engine: String = "ads", vararg packs: String) =
        ListEntry(id, listOf(engine), ProtectionPreset.STANDARD, server.url("/$id.txt").toString(), packs = packs.toList())

    private inner class App(vararg phone: String) {
        val store = EngineStore(NativeBackend(load = { true }, version = { "v1" }, factory = ListTextEngineFactory()))
        val dir = File(context.filesDir, "adblock/lists")
        val controller = FilterListController(
            context = context,
            catalog = FilterListCatalog(
                entries = listOf(
                    entry("ads"),
                    entry("track", "privacy"),
                    entry("de-list", "ads", "de"),
                    entry("ru-list", "ads", "ru"),
                    entry("ru-extra", "ads", "ru"),
                ),
                packs = packs,
            ),
            updater = FilterListUpdater(OkHttpClient(), dir, requireHttps = false),
            storeProvider = { store },
            prefs = prefs(),
            smoke = SmokeCheck(listOf("https://ads.example/a.js"), listOf("https://track.example/t.js"), emptyList()),
            languages = packs(*phone),
            requestMissing = { missingRequests++ },
        ).also { it.attach(store) }

        fun blocks(host: String) =
            store.current()!!.ads.check("https://$host/a.js", "https://site.test/", RequestType.SCRIPT).shouldBlock
    }

    @Test
    fun thePhonesLanguagesChooseThePacks() {
        assertThat(packs("en-US").enabled()).isEmpty()
        assertThat(packs("en-US", "de-AT").enabled()).containsExactly("de")
        assertThat(packs("be-BY").enabled()).containsExactly("ru")
        assertThat(packs("iw-IL").enabled()).containsExactly("he")
    }

    @Test
    fun aChoiceOfTheUserReplacesThePhonesLanguages() {
        packs("ru-RU").set("de", true)
        assertThat(packs("ru-RU").enabled()).containsExactly("ru", "de")

        packs("ru-RU").set("ru", false)
        packs("ru-RU").set("de", false)
        assertThat(packs("ru-RU").enabled()).isEmpty()
    }

    @Test
    fun aRefreshDownloadsOnlyTheEnabledPacks() = runBlocking {
        val app = App("en-US")
        app.controller.refresh()
        assertThat(app.blocks("de-list.example")).isFalse()

        app.controller.setPack("de", true)
        assertThat(app.controller.state.value.pendingPacks).containsExactly("de")
        app.controller.refresh()

        assertThat(app.blocks("de-list.example")).isTrue()
        assertThat(app.blocks("ru-list.example")).isFalse()
        assertThat(app.controller.state.value.packs).containsExactly("de")
        assertThat(app.controller.state.value.pendingPacks).isEmpty()
    }

    @Test
    fun aPackTurnedOffStopsBlockingAndItsListsAreDeleted() = runBlocking {
        val app = App("ru-RU")
        app.controller.refresh()
        assertThat(app.blocks("ru-extra.example")).isTrue()

        app.controller.setPack("ru", false)

        assertThat(app.blocks("ru-extra.example")).isFalse()
        assertThat(app.blocks("ads.example")).isTrue()
        assertThat(app.dir.list().orEmpty().filter { it.startsWith("ru-") }).isEmpty()
    }

    @Test
    fun startupAsksForAMissingPack_andNotForOneOnDisk() = runBlocking {
        val app = App("ru-RU")
        app.controller.selectionForStore()
        assertThat(missingRequests).isEqualTo(1)
        assertThat(app.controller.state.value.pendingPacks).containsExactly("ru")

        app.controller.refreshStale()
        App("ru-RU").controller.selectionForStore()
        App("en-US").controller.selectionForStore()
        assertThat(missingRequests).isEqualTo(1)
    }

    @Test
    fun aPackThatFailsToDownloadLeavesTheOthersWorking() = runBlocking {
        bodies.remove("/de-list.txt")
        val app = App("de-DE", "ru-RU")

        app.controller.refresh()

        assertThat(app.blocks("ru-list.example")).isTrue()
        assertThat(app.controller.state.value.pendingPacks).containsExactly("de")
        assertThat(app.controller.state.value.lastError).contains("de-list")
    }

    @Test
    fun theCatalogAssetNamesAListForEveryPack() {
        val catalog = FilterListCatalog.load(context.assets)

        assertThat(catalog.packs.map { it.id }).containsAtLeast("ru", "de", "es", "fr", "pt", "tr")
        assertThat(catalog.ofPacks().flatMap { it.packs }.toSet()).isEqualTo(catalog.packs.map { it.id }.toSet())
        assertThat(catalog.forPreset(ProtectionPreset.STRICT).filter { it.packs.isNotEmpty() }).isEmpty()
        assertThat(catalog.forPreset(ProtectionPreset.STANDARD, setOf("ru")).map { it.id }).contains("ru-adlist-js")
    }
}
