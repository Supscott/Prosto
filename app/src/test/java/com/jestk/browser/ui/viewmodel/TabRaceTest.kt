package com.jestk.browser.ui.viewmodel

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.data.repository.WorkspaceRepositoryImpl
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.domain.repository.TabRepository
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.SnapshotEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** What happens to the tab list when something else changes it between a tab operation's steps. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class TabRaceTest {
    /** Runs Room's queries inline, so advanceUntilIdle waits for them. */
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val mutex = Mutex()
    private val personal = Workspace.DEFAULT_PERSONAL_ID
    private val work = Workspace.DEFAULT_WORK_ID
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var tabRepo: TabRepositoryImpl
    private var uiState = BrowserUiState()

    /** Runs inside the next move, after the database has the tab in its new workspace. */
    private var duringMove: () -> Unit = {}
    private var snapshotWrites = 0
    private lateinit var coordinator: TabCoordinator

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        FaviconManager.init(context)
        SnapshotEngine.init(context)
        db = AppDatabase.createInMemory(context)
        tabRepo = TabRepositoryImpl(db.tabDao(), testDispatcher)
        val tabs = object : TabRepository by tabRepo {
            override suspend fun updateWorkspaceId(id: String, workspaceId: String, folderId: String?) {
                tabRepo.updateWorkspaceId(id, workspaceId, folderId)
                duringMove()
            }

            override suspend fun updateSnapshot(id: String, snapshotPath: String) {
                snapshotWrites++
                tabRepo.updateSnapshot(id, snapshotPath)
            }
        }
        coordinator = TabCoordinator(
            tabRepository = tabs,
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
            historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
            webViewPool = null,
            tabOperationMutex = mutex,
            tabThemeColors = ConcurrentHashMap(),
            getCurrentState = { uiState },
            updateUiState = { transform -> uiState = transform(uiState) },
            emitNavigation = {},
            scope = testScope,
            ioDispatcher = testDispatcher,
            workspaceRepository = WorkspaceRepositoryImpl(db.workspaceDao(), testDispatcher),
        )
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
        db.close()
    }

    private suspend fun seed(vararg ids: String, workspaceId: String = personal) {
        for (id in ids) tabRepo.createTab(url = "https://$id.example/", title = id, id = id, workspaceId = workspaceId)
    }

    private suspend fun show(active: String) {
        tabRepo.setActiveTab(active)
        val all = tabRepo.getInitialTabs()
        uiState = uiState.copy(tabs = all.filter { it.workspaceId == personal }, allTabs = all, activeTabId = active)
    }

    private suspend fun storedActive() = tabRepo.getInitialTabs().single { it.isActive }.id

    @Test
    fun aTabPickedWhileAnotherMovesStaysActive() = runTest(testDispatcher) {
        seed("a", "b", "c")
        show(active = "b")
        duringMove = { coordinator.activation.selectTab("c") }

        coordinator.workspaces.moveTabToWorkspace("b", work)
        advanceUntilIdle()

        assertThat(uiState.activeTabId).isEqualTo("c")
        assertThat(uiState.tabs.map { it.id }).containsExactly("a", "c")
        assertThat(storedActive()).isEqualTo("c")
    }

    @Test
    fun aTabClosedWhileAnotherMovesDoesNotComeBack() = runTest(testDispatcher) {
        seed("a", "b", "c")
        show(active = "b")
        duringMove = { coordinator.closing.closeTab("a") }

        coordinator.workspaces.moveTabToWorkspace("b", work)
        advanceUntilIdle()

        assertThat(uiState.activeTabId).isEqualTo("c")
        assertThat(uiState.tabs.map { it.id }).containsExactly("c")
        assertThat(storedActive()).isEqualTo("c")
    }

    @Test
    fun aSnapshotRewrittenInPlaceIsStoredOnce() = runTest(testDispatcher) {
        seed("a")
        show(active = "a")
        coordinator.pageAppearance.handleSnapshot("a", "/files/tab_a.jpg")
        advanceUntilIdle()
        show(active = "a")

        coordinator.pageAppearance.handleSnapshot("a", "/files/tab_a.jpg")
        advanceUntilIdle()

        assertThat(uiState.tabs.single().snapshotPath).isEqualTo("/files/tab_a.jpg")
        assertThat(snapshotWrites).isEqualTo(1)
    }

    @Test
    fun movingTheOnlyTabLeavesAStoredHomeTab() = runTest(testDispatcher) {
        seed("a")
        show(active = "a")

        coordinator.workspaces.moveTabToWorkspace("a", work)
        advanceUntilIdle()

        val home = uiState.tabs.single()
        assertThat(home.url).isEmpty()
        assertThat(uiState.activeTabId).isEqualTo(home.id)
        assertThat(storedActive()).isEqualTo(home.id)
        assertThat(tabRepo.getTabById(home.id)?.workspaceId).isEqualTo(personal)
    }

    @Test
    fun closingTheLastTabLeavesAWorkspaceSwitchedToAlone() = runTest(testDispatcher) {
        seed("p")
        seed("w", workspaceId = work)
        show(active = "p")
        mutex.lock()
        coordinator.closing.closeTab("p")
        testScope.testScheduler.runCurrent()
        // The switch got the lock first.
        val workTabs = tabRepo.getInitialTabs().filter { it.workspaceId == work }
        uiState = uiState.copy(activeWorkspaceId = work, tabs = workTabs, activeTabId = "w")
        tabRepo.setActiveTab("w")
        mutex.unlock()
        advanceUntilIdle()

        assertThat(uiState.tabs.map { it.id }).containsExactly("w")
        assertThat(uiState.activeTabId).isEqualTo("w")
        assertThat(tabRepo.getInitialTabs().map { it.id }).containsExactly("w")
    }

    @Test
    fun aNewTabAtColdStartOpensInTheWorkspaceUsedLast() = runTest(testDispatcher) {
        seed("p")
        seed("w", workspaceId = work)
        tabRepo.setActiveTab("w")

        coordinator.opening.openNewTab("https://link.example/")
        advanceUntilIdle()

        assertThat(uiState.activeWorkspaceId).isEqualTo(work)
        assertThat(tabRepo.getTabById(uiState.activeTabId.orEmpty())?.workspaceId).isEqualTo(work)
        assertThat(uiState.tabs.map { it.id }).containsExactly("w", uiState.activeTabId)
    }

    @Test
    fun theRestoredSessionOpensTheWorkspaceUsedLast() = runTest(testDispatcher) {
        seed("p")
        seed("w", workspaceId = work)
        tabRepo.setActiveTab("w")

        coordinator.sessionSync.restoreSession(uiState.settings, uiState.searchEngines)
        advanceUntilIdle()

        assertThat(uiState.activeWorkspaceId).isEqualTo(work)
        assertThat(uiState.activeTabId).isEqualTo("w")
        assertThat(uiState.tabs.map { it.id }).containsExactly("w")
    }

    @Test
    fun deletingAWorkspaceDeletesItsTabsFiles() = runTest(testDispatcher) {
        WorkspaceRepositoryImpl(db.workspaceDao(), testDispatcher).ensureDefaultWorkspaces()
        seed("p")
        seed("w", workspaceId = work)
        show(active = "p")
        val files = listOf("snapshots/tab_w.jpg", "favicons/favicon_w.png").map { File(context.filesDir, it) }
        files.forEach {
            it.parentFile?.mkdirs()
            it.writeText("x")
        }

        coordinator.workspaces.deleteWorkspace(work)
        advanceUntilIdle()

        assertThat(files.filter { it.exists() }).isEmpty()
    }
}
