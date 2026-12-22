package com.jestk.browser.engine.adblock

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class EngineStoreSelectionTest {
    private lateinit var context: Context
    private val cacheDir get() = File(context.filesDir, "adblock")

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        cacheDir.deleteRecursively()
    }

    private fun store(factory: EngineFactory) = EngineStore(NativeBackend({ true }, { "v1" }, factory))

    private fun blobs() = cacheDir.listFiles().orEmpty().filter { it.name.endsWith(".bin") }.map { it.name }

    private fun extra(id: String, text: String) = extraList(context, id, text)

    @Test
    fun downloadedList_overridesTheBundledCopyWithTheSameId() {
        val factory = FakeEngineFactory()
        val extras = mapOf("ads" to listOf(extra("easylist", "||replaced.example^\n")))

        store(factory).load(context, ListSelection("standard", extras))!!

        val bundled = bundledLists(context, "ads")
        val ads = factory.compiledLists.first()
        assertThat(ads).hasSize(bundled.size)
        assertThat(ads).contains("||replaced.example^\n")
        assertThat(ads).doesNotContain(bundled.getValue("easylist"))
        assertThat(ads).containsAtLeastElementsIn(bundled.filterKeys { it != "easylist" }.values)
    }

    @Test
    fun onlyUblockListsAndTheSiteFixesAreTrusted_downloadedOrBundled() {
        val factory = FakeEngineFactory()
        val extras = mapOf(
            "ads" to listOf(
                extra("ubo-filters", "||downloaded-ubo.example^\n"),
                extra("easylist", "||downloaded-easylist.example^\n"),
                extra(FilterListController.DEBUG_LIST_ID, "||debug.example^\n"),
            ),
        )

        store(factory).load(context, ListSelection("standard", extras))!!

        val bundled = bundledLists(context, "ads")
        val (ads, privacy, popup) = factory.trustedLists
        val trusted = bundled.filterKeys { it == "prosto" || (it.startsWith("ubo-") && it != "ubo-filters") }.values
        assertThat(trusted).isNotEmpty()
        assertThat(ads).containsExactlyElementsIn(trusted + "||downloaded-ubo.example^\n")
        assertThat(privacy).hasSize(bundledLists(context, "privacy").keys.count { it.startsWith("ubo-") })
        assertThat(popup).isEmpty()
    }

    @Test
    fun catalogAsset_trustsOnlyUblockListsAndTheSiteFixes() {
        val catalog = FilterListCatalog.load(context.assets)

        assertThat(catalog.trustedIds).containsAtLeast("ubo-filters", "prosto")
        assertThat(catalog.trustedIds.filterNot { it.startsWith("ubo-") }).containsExactly("prosto")
        val urls = catalog.entries.filter { it.id in catalog.trustedIds }.map { it.url }
        assertThat(urls.filterNot { it.startsWith("https://ublockorigin.github.io/uAssets/") }).isEmpty()
    }

    @Test
    fun strictAddsDownloadedListsOnTopOfTheBundledStandardLists() {
        val extras = mapOf("ads" to listOf(extra("ubo-annoyances", "||annoying.example^\n")))

        val set = store(ListTextEngineFactory()).load(context, ListSelection("strict", extras))!!

        assertThat(set.ads.check("https://annoying.example/a", "https://s.test/", RequestType.SCRIPT).shouldBlock).isTrue()
        assertThat(set.ads.check("https://pagead2.googlesyndication.com/x", "https://s.test/", RequestType.SCRIPT).shouldBlock).isTrue()
    }

    @Test
    fun presetsAndContentsHaveSeparateCacheKeys_andStandardSurvivesStrict() {
        val factory = FakeEngineFactory()
        val extras = mapOf("ads" to listOf(extra("ubo-annoyances", "||a.example^\n")))
        store(factory).load(context, ListSelection.bundled())
        store(factory).load(context, ListSelection("strict", extras))

        assertThat(blobs().filter { it.startsWith("ads-standard-") }).hasSize(1)
        assertThat(blobs().filter { it.startsWith("ads-strict-") }).hasSize(1)

        val changed = mapOf("ads" to listOf(extra("ubo-annoyances", "||b.example^\n!changed\n")))
        store(factory).load(context, ListSelection("strict", changed))

        assertThat(blobs().filter { it.startsWith("ads-strict-") }).hasSize(1)
        assertThat(blobs().filter { it.startsWith("ads-standard-") }).hasSize(1)
    }

    @Test
    fun cachedStrictBlob_isReusedWithoutCompiling() {
        val extras = mapOf("ads" to listOf(extra("ubo-annoyances", "||a.example^\n")))
        val selection = ListSelection("strict", extras)
        store(FakeEngineFactory()).load(context, selection)
        val factory = FakeEngineFactory()

        store(factory).load(context, selection)

        assertThat(factory.compiles).isEqualTo(0)
        assertThat(factory.restores).isEqualTo(3)
    }

    @Test
    fun cachedStrictBlob_doesNotReadTheLists() {
        val list = extra("ubo-annoyances", "||a.example^\n")
        val selection = ListSelection("strict", mapOf("ads" to listOf(list)))
        store(FakeEngineFactory()).load(context, selection)
        list.file.delete()

        assertThat(store(FakeEngineFactory()).load(context, selection)).isNotNull()
    }

    @Test
    fun aDownloadedListIsCompiledFromItsOwnFile_andTheCopiesOfTheBundledOnesAreGoneAfterwards() {
        val list = extra("easylist", "||replaced.example^\n||popup.example^\$popup\n")
        val given = mutableListOf<List<File>>()
        val factory = object : EngineFactory by FakeEngineFactory() {
            override fun compile(lists: List<ListFile>, resourcesJson: String?): CompiledEngine {
                given += lists.map { it.file }
                assertThat(lists.all { it.file.isFile }).isTrue()
                return CompiledEngine(FakeContentMatcher(), save = null)
            }
        }

        store(factory).load(context, ListSelection("standard", mapOf("ads" to listOf(list))))!!

        val (ads, privacy, popup) = given
        assertThat(ads).contains(list.file)
        assertThat(list.file.exists()).isTrue()
        assertThat((ads - list.file + privacy + popup).filter { it.exists() }).isEmpty()
        assertThat(copies()).isEmpty()
    }

    private fun copies() = cacheDir.listFiles().orEmpty().filter { it.isDirectory }.map { it.name }

    @Test
    fun copiesOfTheBundledLists_areDeletedAfterAFailedBuildAndAfterAKilledProcess() {
        val killed = File(cacheDir, "build-${android.os.Process.myPid() + 1}-1").apply { mkdirs() }
        File(killed, "ads-easylist.txt").writeText("left over")

        assertThat(store(ListTextEngineFactory(OutOfMemoryError("compile"))).load(context, ListSelection.bundled())).isNull()

        assertThat(copies()).isEmpty()
    }

    @Test
    fun aListReplacedWhileItIsCompiled_givesNoEngineAndNoBlob() {
        val list = extra("easylist", "||old.example^\n")
        val matchers = mutableListOf<FakeContentMatcher>()
        val factory = FakeEngineFactory(beforeCompile = { list.file.writeText("||new.example^\n") }) { FakeContentMatcher().also { matchers += it } }
        val store = store(factory)

        assertThat(store.load(context, ListSelection("standard", mapOf("ads" to listOf(list))))).isNull()

        assertThat(store.lastLoadFailure).hasMessageThat().contains("changed while it was being read")
        assertThat(matchers.single().closed).isTrue()
        assertThat(blobs()).isEmpty()
    }

    @Test
    fun purgeAndDeleteCache_removeTheBlobs() {
        val store = store(FakeEngineFactory())
        val extras = mapOf("ads" to listOf(extra("ubo-annoyances", "||a.example^\n")))
        val strict = ListSelection("strict", extras)
        store.load(context, ListSelection.bundled())
        store.load(context, strict)

        store.purge(context, strict)
        assertThat(blobs().filter { it.startsWith("ads-strict-") }).isEmpty()

        store.load(context, strict)
        store.deleteCache(context, "strict")
        assertThat(blobs().filter { "-strict-" in it }).isEmpty()
        assertThat(blobs().filter { it.startsWith("ads-standard-") }).hasSize(1)
    }

    @Test
    fun catalogAsset_listsEveryBundledStandardList() {
        val catalog = FilterListCatalog.load(context.assets)
        val assets = FilterAssets(context.assets, "standard")

        for (engine in listOf("ads", "privacy")) {
            // Hand-edited lists ("local": true in tools/filterlists/lists.json) ship only in the APK.
            val ids = assets.ids(engine).toSet() - LOCAL_LISTS
            val cataloged = catalog.forPreset(ProtectionPreset.STANDARD).filter { engine in it.engines }.map { it.id }.toSet()
            assertThat(cataloged).isEqualTo(ids)
        }
        assertThat(catalog.downloadOnly()).isNotEmpty()
        assertThat(catalog.entries.all { it.url.startsWith("https://") }).isTrue()
    }

    private companion object {
        val LOCAL_LISTS = setOf("prosto")
    }
}
