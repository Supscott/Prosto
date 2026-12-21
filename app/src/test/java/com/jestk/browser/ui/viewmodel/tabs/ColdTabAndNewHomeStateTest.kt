package com.jestk.browser.ui.viewmodel.tabs

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.data.repository.WorkspaceRepositoryImpl
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.FirstPaintPlaceholder
import com.jestk.browser.ui.viewmodel.TabCoordinator
import java.util.concurrent.ConcurrentHashMap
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

/** APP-604: what the first published state after a switch already holds, since the first frame is drawn from it. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ColdTabAndNewHomeStateTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val dispatcher = StandardTestDispatcher()
    private val scope = TestScope(dispatcher)
    private lateinit var db: AppDatabase
    private lateinit var workspaces: WorkspaceRepositoryImpl
    private lateinit var pool: WebViewPool
    private lateinit var coordinator: TabCoordinator

    private val photos = Workspace.DEFAULT_PERSONAL.copy(wallpapers = listOf("a.dark.webp", "b.light.webp"))
    private val states =
        mutableListOf(
            BrowserUiState(
                workspaces = listOf(photos, Workspace.DEFAULT_WORK),
                tabs = listOf(
                    Tab(id = "page", url = "https://example.com/", isActive = true),
                    Tab(id = "cold", url = "https://example.org/", snapshotPath = "/snapshots/cold.webp"),
                ),
                activeTabId = "page",
                currentUrl = "https://example.com/",
            ),
        )

    private fun firstStateWith(isThere: (BrowserUiState) -> Boolean) = states.first(isThere)

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        FaviconManager.init(context)
        db = AppDatabase.createInMemory(context)
        workspaces = WorkspaceRepositoryImpl(db.workspaceDao(), dispatcher)
        pool = WebViewPool(context)
        coordinator =
            TabCoordinator(
                tabRepository = TabRepositoryImpl(db.tabDao(), dispatcher),
                favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), dispatcher),
                historyRepository = HistoryRepositoryImpl(db.historyDao(), dispatcher),
                webViewPool = pool,
                tabOperationMutex = Mutex(),
                tabThemeColors = ConcurrentHashMap(),
                getCurrentState = { states.last() },
                updateUiState = { transform -> states += transform(states.last()) },
                emitNavigation = {},
                scope = scope,
                ioDispatcher = dispatcher,
                workspaceRepository = workspaces,
            )
    }

    @After
    fun teardown() {
        pool.clearAll()
        FaviconManager.deleteAllFavicons()
        Dispatchers.resetMain()
        db.close()
    }

    @Test
    fun theFirstStateWithTheNewTabHasItsPhotoAndTheCursorIsSaved() =
        runTest(dispatcher) {
            workspaces.insertWorkspace(photos)

            coordinator.opening.openNewTab("")
            advanceUntilIdle()

            assertThat(firstStateWith { it.activeTabId != "page" }.activeHomeWallpaper).isEqualTo("a.dark.webp")
            val saved = workspaces.getWorkspaceById(photos.id)!!
            assertThat(saved.wallpaperCursor).isEqualTo(1)
            assertThat(saved.wallpapers).isEqualTo(photos.wallpapers)
        }

    @Test
    fun theFirstStateWithAColdTabAlreadyAsksForItsSnapshot() =
        runTest(dispatcher) {
            coordinator.activation.selectTab("cold")

            val first = firstStateWith { it.activeTabId == "cold" }
            assertThat(first.awaitingFirstPaintTabIds).containsExactly("cold")
            assertThat(first.firstPaintPlaceholder).isEqualTo(FirstPaintPlaceholder.SNAPSHOT)
        }

    @Test
    fun aLiveTabWaitsForNoPaint() =
        runTest(dispatcher) {
            pool.getOrCreateWebView("cold")
            pool.markFirstPaint("cold")

            coordinator.activation.selectTab("cold")

            assertThat(states.last().activeTabId).isEqualTo("cold")
            assertThat(states.last().awaitingFirstPaintTabIds).isEmpty()
        }

    @Test
    fun aLinkInANewTabWaitsForItsFirstPaintFromTheFirstState() =
        runTest(dispatcher) {
            coordinator.opening.openNewTab("https://example.net/")
            advanceUntilIdle()

            val first = firstStateWith { it.currentUrl == "https://example.net/" }
            assertThat(first.awaitingFirstPaintTabIds).containsExactly(first.activeTabId)
        }
}
