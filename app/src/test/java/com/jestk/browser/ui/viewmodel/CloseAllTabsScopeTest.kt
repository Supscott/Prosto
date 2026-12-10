package com.jestk.browser.ui.viewmodel

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.local.entity.TabEntity
import com.jestk.browser.data.local.entity.TabFolderEntity
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.IncognitoAwareTabRepository
import com.jestk.browser.data.repository.TabFolderRepositoryImpl
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.data.repository.WorkspaceRepositoryImpl
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.IncognitoProfile
import com.jestk.browser.engine.SnapshotEngine
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.WebViewStateStore
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.job
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** "Close All" stays inside the workspace the tab overview shows (PRO-455). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CloseAllTabsScopeTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val personal = Workspace.DEFAULT_PERSONAL_ID
    private val work = Workspace.DEFAULT_WORK_ID
    private lateinit var db: AppDatabase
    private lateinit var tabRepository: IncognitoAwareTabRepository
    private lateinit var webViewPool: WebViewPool
    private lateinit var coordinator: TabCoordinator
    private var uiState = BrowserUiState()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        FaviconManager.init(context)
        SnapshotEngine.init(context)
        db = AppDatabase.createInMemory(context)
        tabRepository = IncognitoAwareTabRepository(TabRepositoryImpl(db.tabDao(), testDispatcher))
        webViewPool = WebViewPool(context)
        coordinator = TabCoordinator(
            tabRepository = tabRepository,
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
            historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
            webViewPool = webViewPool,
            tabOperationMutex = Mutex(),
            tabThemeColors = ConcurrentHashMap(),
            getCurrentState = { uiState },
            updateUiState = { transform -> uiState = transform(uiState) },
            emitNavigation = {},
            scope = testScope,
            ioDispatcher = testDispatcher,
            tabFolderRepository = TabFolderRepositoryImpl(db.tabFolderDao(), testDispatcher),
            workspaceRepository = WorkspaceRepositoryImpl(db.workspaceDao(), testDispatcher),
        )
    }

    @After
    fun teardown() {
        finishCoroutines()
        webViewPool.clearAll()
        SnapshotEngine.deleteAllSnapshots()
        FaviconManager.deleteAllFavicons()
        WebViewStateStore.deleteAll()
        Dispatchers.resetMain()
        db.close()
    }

    /** The database observers never end by themselves, and Room runs their queries on its own threads. */
    private fun finishCoroutines() {
        val job = testScope.coroutineContext.job
        job.cancelChildren()
        val deadline = System.currentTimeMillis() + 10_000
        while (job.children.any()) {
            check(System.currentTimeMillis() < deadline) { "the coroutines did not finish" }
            testDispatcher.scheduler.advanceUntilIdle()
            Thread.sleep(2)
        }
    }

    private fun snapshot(tabId: String) = File(context.filesDir, "snapshots/tab_$tabId.jpg")

    private fun favicon(tabId: String) = File(context.filesDir, "favicons/favicon_$tabId.png")

    private fun keepOnDisk(tabId: String) {
        listOf(snapshot(tabId), favicon(tabId)).forEach {
            it.parentFile!!.mkdirs()
            it.writeText("x")
        }
    }

    private suspend fun insert(id: String, workspaceId: String, folderId: String? = null) {
        db.tabDao().insertTab(
            TabEntity(
                id = id,
                url = "https://$id.example/",
                workspaceId = workspaceId,
                folderId = folderId,
                isActive = id == "p1",
            ),
        )
    }

    private suspend fun insertFolder(id: String, workspaceId: String) {
        db.tabFolderDao().insertFolder(
            TabFolderEntity(id = id, title = id, color = 1, position = 0, workspaceId = workspaceId),
        )
    }

    private suspend fun incognitoTab(workspaceId: String): String =
        tabRepository.createTab(isIncognito = true, workspaceId = workspaceId).id

    @Test
    fun closeAll_leavesTheOtherWorkspaceAsItWas() = runTest(testDispatcher) {
        insertFolder("f_personal", personal)
        insertFolder("f_work", work)
        insert("p1", personal, folderId = "f_personal")
        insert("p2", personal)
        insert("w1", work, folderId = "f_work")
        insert("w2", work)
        coordinator.sessionSync.observeDatabaseFlows()
        advanceUntilIdle()
        val ids = listOf("p1", "p2", "w1", "w2")
        ids.forEach {
            keepOnDisk(it)
            WebViewStateStore.markReloadPending(it)
        }
        listOf("p1", "w1").forEach { webViewPool.getOrCreateWebView(it, context) }
        val workWebView = webViewPool.getWebView("w1")

        coordinator.closing.closeAllTabs()
        advanceUntilIdle()

        val stored = db.tabDao().getAllTabs()
        assertThat(stored.filter { it.workspaceId == work }.map { it.id }).containsExactly("w1", "w2")
        val home = stored.single { it.workspaceId == personal }
        assertThat(home.url).isEmpty()
        assertThat(uiState.tabs.map { it.id }).containsExactly(home.id)
        assertThat(uiState.activeTabId).isEqualTo(home.id)

        assertThat(webViewPool.getWebView("p1")).isNull()
        assertThat(webViewPool.getWebView("w1")).isSameInstanceAs(workWebView)
        assertThat(ids.filter { snapshot(it).exists() }).containsExactly("w1", "w2")
        assertThat(ids.filter { favicon(it).exists() }).containsExactly("w1", "w2")
        assertThat(ids.filter { WebViewStateStore.takeReloadPending(it) }).containsExactly("w1", "w2")
        assertThat(db.tabFolderDao().getAllFoldersSync().map { it.id }).containsExactly("f_work")
    }

    @Test
    fun closeAll_doesNotTouchTheWorkspaceSwitchedToMeanwhile() = runTest(testDispatcher) {
        insert("p1", personal)
        insert("w1", work)
        coordinator.sessionSync.observeDatabaseFlows()
        advanceUntilIdle()

        // The switch is queued first, so it takes the tab operation lock before Close All does.
        coordinator.workspaces.switchWorkspace(work)
        coordinator.closing.closeAllTabs()
        advanceUntilIdle()

        assertThat(uiState.activeWorkspaceId).isEqualTo(work)
        assertThat(uiState.tabs.map { it.id }).containsExactly("w1")
        assertThat(uiState.activeTabId).isEqualTo("w1")
        assertThat(uiState.activeOverlay).isNotEqualTo(OverlayType.HOME)
        val stored = db.tabDao().getAllTabs()
        assertThat(stored.filter { it.isActive }.map { it.id }).containsExactly("w1")
        assertThat(stored.single { it.workspaceId == personal }.url).isEmpty()
    }

    @Test
    fun closeAll_keepsTheIncognitoSessionWhileAnotherWorkspaceUsesIt() = runTest(testDispatcher) {
        insert("p1", personal)
        coordinator.sessionSync.observeDatabaseFlows()
        val closed = incognitoTab(personal)
        val kept = incognitoTab(work)
        advanceUntilIdle()
        val session = IncognitoProfile.name

        coordinator.closing.closeAllTabs()
        advanceUntilIdle()

        assertThat(IncognitoProfile.name).isEqualTo(session)
        assertThat(tabRepository.getTabById(closed)).isNull()
        assertThat(tabRepository.getTabById(kept)).isNotNull()
    }

    @Test
    fun closeAll_endsTheIncognitoSessionWithItsLastTabs() = runTest(testDispatcher) {
        insert("p1", personal)
        insert("w1", work)
        coordinator.sessionSync.observeDatabaseFlows()
        val closed = incognitoTab(personal)
        advanceUntilIdle()
        val session = IncognitoProfile.name

        coordinator.closing.closeAllTabs()
        advanceUntilIdle()

        assertThat(IncognitoProfile.name).isNotEqualTo(session)
        assertThat(tabRepository.getTabById(closed)).isNull()
    }
}
