package com.jestk.browser.ui.viewmodel

import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.local.entity.TabEntity
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.data.repository.WorkspaceRepositoryImpl
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.testing.ThreadRecordingWebView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Activation reads the live WebView. The IO dispatcher here is a real background thread and Main is
 * the real main looper, as in the app.
 */
@RunWith(RobolectricTestRunner::class)
class TabActivationThreadTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val ioExecutor = Executors.newSingleThreadExecutor()
    private val ioDispatcher = ioExecutor.asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val tabMutex = Mutex()
    private val personal = Workspace.DEFAULT_PERSONAL_ID
    private val work = Workspace.DEFAULT_WORK_ID

    @Volatile
    private var uiState = BrowserUiState()

    private lateinit var db: AppDatabase
    private lateinit var pool: WebViewPool
    private lateinit var coordinator: TabCoordinator
    private lateinit var views: Map<String, ThreadRecordingWebView>

    @Before
    fun setup() {
        FaviconManager.init(context)
        db = AppDatabase.createInMemory(context)
        pool = WebViewPool(context)
        coordinator = TabCoordinator(
            tabRepository = TabRepositoryImpl(db.tabDao(), ioDispatcher),
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), ioDispatcher),
            historyRepository = HistoryRepositoryImpl(db.historyDao(), ioDispatcher),
            webViewPool = pool,
            tabOperationMutex = tabMutex,
            tabThemeColors = ConcurrentHashMap(),
            getCurrentState = { uiState },
            updateUiState = { transform -> uiState = transform(uiState) },
            emitNavigation = {},
            scope = scope,
            ioDispatcher = ioDispatcher,
            tabLoadingProgress = ConcurrentHashMap(),
            workspaceRepository = WorkspaceRepositoryImpl(db.workspaceDao(), ioDispatcher),
        )
        val entities = listOf(
            entity("p1", 0, personal),
            entity("p2", 1, personal, isActive = true),
            entity("w1", 2, work),
        )
        runBlocking { entities.forEach { db.tabDao().insertTab(it) } }
        views = entities.associate { it.id to ThreadRecordingWebView(context) }
        pool.pool.putAll(views)
        uiState = uiState.copy(
            tabs = listOf(
                Tab(id = "p1", url = "https://p1.test", title = "p1", workspaceId = personal),
                Tab(id = "p2", url = "https://p2.test", title = "p2", workspaceId = personal, isActive = true),
            ),
            activeTabId = "p2",
            activeWorkspaceId = personal,
        )
    }

    @After
    fun teardown() {
        // A write still running when the database closes fails a later test with its exception.
        scope.cancel()
        idleMainUntil("the coroutines did not finish") { scope.coroutineContext.job.isCompleted }
        ioDispatcher.close()
        idleMainUntil("the IO thread did not stop") { ioExecutor.isTerminated }
        pool.clearAll()
        FaviconManager.deleteAllFavicons()
        db.close()
    }

    private fun entity(id: String, position: Int, workspaceId: String, isActive: Boolean = false) =
        TabEntity(id = id, url = "https://$id.test", title = id, position = position, workspaceId = workspaceId, isActive = isActive)

    private fun awaitActive(tabId: String) {
        idleMainUntil("$tabId did not become active") { uiState.activeTabId == tabId && !tabMutex.isLocked }
    }

    private fun idleMainUntil(failure: String, done: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (!done()) {
            check(System.currentTimeMillis() < deadline) { failure }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(2)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun assertReadOnMainOnly(tabId: String) {
        assertThat(views.values.flatMap { it.offMainCalls }).isEmpty()
        assertThat(views.getValue(tabId).calls).contains("getUrl")
    }

    @Test
    fun movingTheActiveTabToAnotherWorkspaceActivatesTheNextOneOnMain() {
        coordinator.workspaces.moveTabToWorkspace("p2", work)
        awaitActive("p1")

        assertReadOnMainOnly("p1")
        assertThat(views.getValue("p2").calls).contains("destroy")
        assertThat(pool.getWebView("p2")).isNull()
        assertThat(uiState.tabs.map { it.id }).containsExactly("p1")
    }

    @Test
    fun switchingTheWorkspaceReadsTheWebViewOnMain() {
        coordinator.workspaces.switchWorkspace(work)
        awaitActive("w1")

        assertReadOnMainOnly("w1")
    }

    @Test
    fun closingTheActiveTabReadsTheNextWebViewOnMain() {
        coordinator.closing.closeTab("p2")
        awaitActive("p1")

        assertReadOnMainOnly("p1")
    }
}
