package com.jestk.browser.data.backup

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.local.entity.FavoriteEntity
import com.jestk.browser.data.local.entity.HistoryEntity
import com.jestk.browser.data.local.entity.SearchEngineEntity
import com.jestk.browser.data.local.entity.SettingEntity
import com.jestk.browser.data.local.entity.SettingKeys
import com.jestk.browser.data.local.entity.SiteAllowlistEntity
import com.jestk.browser.data.local.entity.TabEntity
import com.jestk.browser.data.local.entity.TabFolderEntity
import com.jestk.browser.data.local.entity.UserScriptEntity
import com.jestk.browser.data.local.entity.WorkspaceEntity
import com.jestk.browser.data.mapper.toEntity
import com.jestk.browser.data.repository.IncognitoAwareTabRepository
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.domain.model.ProtectionLevel
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.domain.repository.ImportResult
import com.jestk.browser.engine.adblock.ContentBlockingControls
import com.jestk.browser.engine.adblock.ContentBlockingStatus
import com.jestk.browser.engine.adblock.FilterLanguage
import com.jestk.browser.engine.adblock.OwnFilterList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val PERSONAL = Workspace.DEFAULT_PERSONAL_ID
private const val WORK = Workspace.DEFAULT_WORK_ID
private const val TRIP = "ws_1_trip"

@RunWith(RobolectricTestRunner::class)
class BackupRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private class FakeControls : ContentBlockingControls {
        override val status = MutableStateFlow(ContentBlockingStatus())
        var downloads = 0

        override suspend fun setLevel(level: ProtectionLevel) {
            status.value = status.value.copy(level = level)
        }

        override suspend fun setLanguage(id: String, isOn: Boolean) = Unit

        override suspend fun chooseLanguages(ids: Set<String>) {
            status.value = status.value.copy(chosenLanguages = ids)
        }

        override suspend fun addOwnList(url: String, title: String?, isOn: Boolean) {
            status.value = status.value.copy(ownLists = status.value.ownLists + OwnFilterList(url, url, title, isOn))
        }

        override suspend fun setOwnList(id: String, isOn: Boolean) = Unit

        override suspend fun removeOwnList(id: String) = Unit

        override fun updateNow() {
            downloads++
        }
    }

    /** One install of the app: its database and the repository over it. */
    private class Install(context: Context) {
        val db = AppDatabase.createInMemory(context)
        val dao = db.backupDao().apply { addSearchEngines(SearchEngine.DEFAULT_ENGINES.map { it.toEntity() }) }
        val controls = FakeControls()
        val backup = BackupRepositoryImpl(context.contentResolver, db, controls, Dispatchers.Unconfined, clock = { 5L })

        fun tabs() = dao.tabs().map { listOf(it.url, it.workspaceId, it.folderId) }
    }

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val old = Install(context)
    private val fresh = Install(context)
    private val file by lazy { folder.newFile("export.json") }
    private val location by lazy { Uri.fromFile(file).toString() }

    @After
    fun tearDown() {
        old.db.close()
        fresh.db.close()
    }

    private fun fillOldInstall() {
        val dao = old.dao
        dao.updateWorkspaces(listOf(dao.workspaces().first { it.id == PERSONAL }.copy(name = "Home", color = 7, position = 2, desktopUserAgent = true)))
        dao.addWorkspaces(listOf(WorkspaceEntity(TRIP, "Trip", color = 9, position = 0, javaScriptEnabled = false)))
        dao.addFolders(listOf(TabFolderEntity("f1", "Hotels", color = 3, isCollapsed = true, workspaceId = TRIP)))
        dao.addTabs(
            listOf(
                TabEntity("t1", "https://a.com/", "A", position = 0, snapshotPath = "/x.png", isActive = true),
                TabEntity("t2", "https://b.com/", "B", position = 1, folderId = "f1", workspaceId = TRIP, javaScriptOverride = true),
                TabEntity("home", "", "", position = 2),
            ),
        )
        dao.addFavorites(listOf(FavoriteEntity(url = "https://fav.com/", title = "Fav", iconUrl = "/icon.png", workspaceId = TRIP)))
        dao.addHistory(
            listOf(
                HistoryEntity(url = "https://h.com/", title = "H", timestamp = 70L, visitCount = 4, workspaceId = WORK),
                HistoryEntity(url = "https://orphan.com/", title = "O", workspaceId = "ws_deleted"),
            ),
        )
        dao.addSearchEngines(listOf(SearchEngineEntity("mine", "Mine", "https://mine.com/?l=%D0%B0&q=%s", "", shortcut = "m", orderPosition = 6)))
        dao.updateSearchEngines(listOf(SearchEngine.KAGI.toEntity().copy(shortcut = "ka")))
        dao.addAllowedSites(
            listOf(SiteAllowlistEntity("all.com", SiteAllowlistEntity.ALL_WORKSPACES, 1L), SiteAllowlistEntity("trip.com", TRIP, 2L)),
        )
        dao.addUserScripts(listOf(UserScriptEntity("s1", "alert(1)", enabled = true, workspaceIds = TRIP, createdAt = 3L)))
        dao.setSettings(
            listOf(
                SettingEntity(SettingKeys.THEME_MODE, "DARK"),
                SettingEntity(SettingKeys.PAGE_TEXT_ZOOM, "130"),
                SettingEntity(SettingKeys.SEARCH_ENGINE, "MINE"),
                SettingEntity(SettingKeys.KEY_BLOCKED_ADS_COUNT, "900"),
            ),
        )
        old.controls.status.value = ContentBlockingStatus(level = ProtectionLevel.STRICT)
    }

    private fun export() = runBlocking { assertThat(old.backup.exportTo(location)).isTrue() }

    private fun import(into: Install = fresh) = runBlocking { into.backup.importFrom(location) }

    @Test
    fun aFreshInstallGetsEverythingBack() {
        fillOldInstall()
        export()

        val result = import()

        assertThat(result)
            .isEqualTo(
                ImportResult.Done(
                    workspaces = 1,
                    tabs = 2,
                    favorites = 1,
                    history = 1,
                    searchEngines = 1,
                    allowedSites = 2,
                    userScripts = 1,
                    settingsApplied = true,
                ),
            )
        val workspaces = fresh.dao.workspaces()
        assertThat(workspaces.map { it.id }).isEqualTo(old.dao.workspaces().map { it.id })
        assertThat(workspaces.first { it.id == PERSONAL }.run { listOf(name, color, desktopUserAgent, profileName) })
            .containsExactly("Home", 7, true, PERSONAL).inOrder()
        assertThat(workspaces.first { it.id == TRIP }.run { listOf(name, color, javaScriptEnabled) })
            .containsExactly("Trip", 9, false).inOrder()
        assertThat(fresh.tabs())
            .containsExactly(listOf("https://a.com/", PERSONAL, null), listOf("https://b.com/", TRIP, "f1")).inOrder()
        assertThat(fresh.dao.tabs().map { it.javaScriptOverride }).containsExactly(null, true).inOrder()
        assertThat(fresh.dao.tabs().none { it.isActive || it.snapshotPath != null }).isTrue()
        assertThat(fresh.dao.folders().single().run { listOf(title, color, isCollapsed, workspaceId) })
            .containsExactly("Hotels", 3, true, TRIP).inOrder()
        assertThat(fresh.dao.favorites().single().run { listOf(url, title, iconUrl, workspaceId) })
            .containsExactly("https://fav.com/", "Fav", "siteicon:https://fav.com", TRIP).inOrder()
        assertThat(fresh.dao.history().single().run { listOf(url, title, timestamp, visitCount, workspaceId) })
            .containsExactly("https://h.com/", "H", 70L, 4, WORK).inOrder()
        assertThat(fresh.dao.searchEngines().associate { it.id to it.shortcut }).containsAtLeast("mine", "m", "kagi", "ka")
        assertThat(fresh.dao.allowedSites()).isEqualTo(old.dao.allowedSites())
        assertThat(fresh.dao.userScripts().single()).isEqualTo(old.dao.userScripts().single().copy(enabled = false))
        assertThat(fresh.dao.settings())
            .containsExactly(
                SettingEntity(SettingKeys.THEME_MODE, "DARK"),
                SettingEntity(SettingKeys.SEARCH_ENGINE, "MINE"),
                SettingEntity(SettingKeys.PAGE_TEXT_ZOOM, "130"),
            )
        assertThat(fresh.controls.status.value.level).isEqualTo(ProtectionLevel.STRICT)
        assertThat(fresh.controls.downloads).isEqualTo(1)
    }

    @Test
    fun aSecondImportAddsAndChangesNothing() {
        fillOldInstall()
        export()
        import()
        val before = snapshot(fresh)

        val second = import() as ImportResult.Done

        assertThat(second.addedNothing).isTrue()
        assertThat(snapshot(fresh)).isEqualTo(before)
        // The install the file came from has it all too.
        assertThat((import(into = old) as ImportResult.Done).addedNothing).isTrue()
    }

    private fun snapshot(install: Install) =
        install.dao.run {
            listOf(workspaces(), folders(), tabs(), favorites(), history(), searchEngines(), settings(), allowedSites(), userScripts())
        }

    @Test
    fun theDataAlreadyInTheAppStays() {
        fillOldInstall()
        export()
        fresh.dao.updateWorkspaces(fresh.dao.workspaces().filter { it.id == PERSONAL }.map { it.copy(name = "Mine") })
        fresh.dao.addTabs(listOf(TabEntity("t1", "https://elsewhere.com/", "E"), TabEntity("own", "https://own.com/", "Own", position = 1)))
        fresh.dao.addFavorites(listOf(FavoriteEntity(url = "https://kept.com/", title = "Kept", workspaceId = TRIP, position = 0)))
        fresh.dao.addSearchEngines(listOf(SearchEngineEntity("other", "Other", "https://o.com/?q=%s", "", shortcut = "M", orderPosition = 6)))

        import()

        assertThat(fresh.dao.workspaces().first { it.id == PERSONAL }.name).isEqualTo("Mine")
        assertThat(fresh.dao.workspaces().last().id).isEqualTo(TRIP)
        assertThat(fresh.dao.tabs().map { it.url })
            .containsExactly("https://elsewhere.com/", "https://own.com/", "https://b.com/").inOrder()
        assertThat(fresh.dao.favorites().map { it.title }).containsExactly("Kept", "Fav").inOrder()
        // Two engines cannot answer to one shortcut.
        assertThat(fresh.dao.searchEngines().first { it.id == "mine" }.shortcut).isNull()
    }

    private val offered = listOf("de", "fr").map { FilterLanguage(it, isOn = false) }

    @Test
    fun theChosenFilterLanguagesAndOwnListsComeBack() {
        old.controls.status.value =
            ContentBlockingStatus(
                chosenLanguages = setOf("de"),
                ownLists =
                    listOf(
                        OwnFilterList("own-a", "https://a.example/list.txt", "A", isOn = true),
                        OwnFilterList("own-b", "https://b.example/list.txt", "B", isOn = false),
                    ),
            )
        export()
        fresh.controls.status.value = ContentBlockingStatus(languages = offered)

        val result = import() as ImportResult.Done

        assertThat(result.settingsApplied).isTrue()
        val status = fresh.controls.status.value
        assertThat(status.chosenLanguages).containsExactly("de")
        assertThat(status.ownLists.map { Triple(it.url, it.title, it.isOn) })
            .containsExactly(Triple("https://a.example/list.txt", "A", true), Triple("https://b.example/list.txt", "B", false))
        assertThat(fresh.controls.downloads).isEqualTo(1)

        import()

        assertThat(fresh.controls.status.value.ownLists).hasSize(2)
        assertThat(fresh.controls.downloads).isEqualTo(1)
    }

    @Test
    fun languagesTheUserNeverChoseStayOutOfTheFile() {
        old.controls.status.value = ContentBlockingStatus(languages = listOf(FilterLanguage("de", isOn = true)))

        export()

        assertThat(JSONObject(file.readText()).has("filterLanguages")).isFalse()
        assertThat(JSONObject(file.readText()).has("filterLists")).isFalse()
    }

    @Test
    fun aListWithAnUnsafeAddressIsSkippedAndTheRestIsImported() {
        fun list(url: String) = JSONObject().put("url", url).put("on", true)
        file.writeText(
            JSONObject().put("format", "prosto-backup").put("version", 1)
                .put(
                    "filterLists",
                    JSONArray().put(list("http://plain.example/list.txt")).put(list("file:///data/list")).put("junk")
                        .put(list("https://good.example/list.txt")),
                ).toString(),
        )

        import()

        assertThat(fresh.controls.status.value.ownLists.map { it.url }).containsExactly("https://good.example/list.txt")
    }

    @Test
    fun aFilterListThatComesBackIsCountedAsAdded() {
        val list = JSONObject().put("url", "https://good.example/list.txt").put("title", "Good").put("on", true)
        file.writeText(JSONObject().put("format", "prosto-backup").put("version", 1).put("filterLists", JSONArray().put(list)).toString())

        val first = import() as ImportResult.Done
        val second = import() as ImportResult.Done

        assertThat(first.filterLists).isEqualTo(1)
        assertThat(first.addedNothing).isFalse()
        assertThat(second.addedNothing).isTrue()
    }

    @Test
    fun aFileWithoutFilterChoicesChangesNoFilters() {
        file.writeText(JSONObject().put("format", "prosto-backup").put("version", 1).toString())
        val before = ContentBlockingStatus(languages = offered, chosenLanguages = setOf("fr"))
        fresh.controls.status.value = before

        import()

        assertThat(fresh.controls.status.value).isEqualTo(before)
        assertThat(fresh.controls.downloads).isEqualTo(0)
    }

    @Test
    fun incognitoTabsNeverReachTheFile() {
        val tabs = IncognitoAwareTabRepository(TabRepositoryImpl(old.db.tabDao(), Dispatchers.Unconfined))
        runBlocking { tabs.createTab("https://secret.com/", "Secret", isIncognito = true, id = "i1", workspaceId = PERSONAL, reuseExisting = false) }
        old.dao.addTabs(listOf(TabEntity("i2", "https://stored-secret.com/", "Old row", isIncognito = true), TabEntity("t", "https://a.com/", "A")))

        export()

        assertThat(file.readText()).doesNotContain("secret")
        assertThat(JSONObject(file.readText()).getJSONArray("tabs").length()).isEqualTo(1)
    }

    @Test
    fun countersOrphansAndProfilesStayOutOfTheFile() {
        fillOldInstall()
        export()

        val text = file.readText()
        listOf("\"900\"", "orphan.com", "/x.png", "/icon.png", "profileName").forEach { assertThat(text).doesNotContain(it) }
    }

    @Test
    fun aBrokenForeignOrNewerFileChangesNothing() {
        val before = snapshot(fresh)
        val goodTab = JSONObject().put("id", "t").put("workspace", PERSONAL).put("url", "https://a.com/").put("title", "A")
        val halfBroken =
            JSONObject().put("format", "prosto-backup").put("version", 1)
                .put("tabs", JSONArray().put(goodTab).put(JSONObject().put("id", "t2")))

        val cases =
            mapOf(
                "" to ImportResult.NotABackup,
                "name,url\nA,https://a.com" to ImportResult.NotABackup,
                "{\"bookmarks\":[]}" to ImportResult.NotABackup,
                "[".repeat(200_000) to ImportResult.NotABackup,
                halfBroken.toString() to ImportResult.NotABackup,
                "{\"format\":\"prosto-backup\",\"version\":2,\"tabs\":{}}" to ImportResult.NewerVersion,
            )
        cases.forEach { (text, expected) ->
            file.writeText(text)
            assertThat(import()).isEqualTo(expected)
        }
        assertThat(runBlocking { fresh.backup.importFrom(location + "-missing") }).isEqualTo(ImportResult.Unreadable)
        assertThat(snapshot(fresh)).isEqualTo(before)
    }

    @Test
    fun unsafeValuesOfAForeignFileAreSkipped() {
        fun tab(id: String, url: String) = JSONObject().put("id", id).put("workspace", PERSONAL).put("url", url).put("title", "")
        file.writeText(
            JSONObject()
                .put("format", "prosto-backup").put("version", 1)
                .put("workspaces", JSONArray().put(JSONObject().put("id", "ws_2").put("name", "W").put("color", 1).put("profileName", "Default")))
                .put(
                    "tabs",
                    JSONArray().put(tab("../../evil", "https://a.com/")).put(tab("js", "javascript:alert(1)"))
                        .put(tab("file", "file:///data/x")).put(tab("ok", "https://ok.com/").put("folder", "nowhere")),
                )
                .put(
                    "searchEngines",
                    JSONArray().put(JSONObject().put("id", "bad").put("name", "Bad").put("urlTemplate", "https://x.com/?q=")),
                )
                .put("settings", JSONObject().put(SettingKeys.SEARCH_ENGINE, "BAD").put(SettingKeys.KEY_BLOCKED_ADS_COUNT, "5"))
                .toString(),
        )

        assertThat(import()).isEqualTo(ImportResult.Done(workspaces = 1, tabs = 1))

        assertThat(fresh.tabs()).containsExactly(listOf("https://ok.com/", PERSONAL, null))
        assertThat(fresh.dao.workspaces().first { it.id == "ws_2" }.profileName).startsWith("ws_import_")
        assertThat(fresh.dao.settings()).isEmpty()
    }

    @Test
    fun everySettingIsEitherExportedOrKnownToBelongToTheInstall() {
        val keys = SettingKeys::class.java.declaredFields.filter { it.type == String::class.java }.map { it.get(null) as String }

        assertThat(PORTABLE_SETTINGS + SERVICE_SETTINGS).containsExactlyElementsIn(keys)
        assertThat(PORTABLE_SETTINGS.intersect(SERVICE_SETTINGS)).isEmpty()
    }
}
