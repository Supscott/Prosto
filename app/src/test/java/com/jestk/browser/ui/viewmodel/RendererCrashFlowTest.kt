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
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.tabs.RendererCrashes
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
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/** One silent reload after a renderer crash, then the crash screen (PRO-553). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class RendererCrashFlowTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private lateinit var db: AppDatabase
    private lateinit var webViewPool: WebViewPool
    private lateinit var coordinator: TabCoordinator
    private var uiState = BrowserUiState()

    private val url = "https://films.example/"

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        FaviconManager.init(context)
        db = AppDatabase.createInMemory(context)
        webViewPool = WebViewPool(context)
        coordinator = TabCoordinator(
            tabRepository = TabRepositoryImpl(db.tabDao(), testDispatcher),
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
            workspaceRepository = WorkspaceRepositoryImpl(db.workspaceDao(), testDispatcher),
        )
    }

    @After
    fun teardown() {
        webViewPool.clearAll()
        FaviconManager.deleteAllFavicons()
        Dispatchers.resetMain()
        db.close()
    }

    private val events get() = coordinator.pageEvents
    private val crashes get() = coordinator.pageEvents.rendererCrashes

    private suspend fun TestScope.openPage(): String {
        coordinator.sessionSync.restoreSession(BrowserSettings(), SearchEngine.DEFAULT_ENGINES)
        advanceUntilIdle()
        coordinator.opening.openNewTab("")
        advanceUntilIdle()
        val tab = uiState.activeTabId!!
        events.navigateToUrl(url)
        advanceUntilIdle()
        return tab
    }

    /** The WebView that replaced the dead one started the page again. */
    private fun reloaded(tab: String) {
        crashes.clear(tab)
        events.handlePageStarted(tab, url)
    }

    @Test
    fun `the first crash reloads silently and the second shows the screen`() = runTest(testDispatcher) {
        val tab = openPage()

        crashes.handleRendererGone(tab)
        assertThat(uiState.crashedTabIds).isEmpty()

        reloaded(tab)
        uiState = uiState.copy(canGoBack = true)
        crashes.handleRendererGone(tab)

        // Home, held until the first paint, must not stay over the screen.
        assertThat(uiState.isPageCrashShown).isTrue()
        assertThat(uiState.isLoading).isFalse()
        assertThat(uiState.canGoBack).isFalse()
        assertThat(uiState.currentUrl).isEqualTo(url)
    }

    @Test
    fun `a reload that crashes again comes back to the screen at once`() = runTest(testDispatcher) {
        val tab = openPage()
        repeat(2) { crashes.handleRendererGone(tab) }

        reloaded(tab)
        assertThat(uiState.isPageCrashShown).isFalse()
        crashes.handleRendererGone(tab)

        assertThat(uiState.isPageCrashShown).isTrue()
    }

    @Test
    fun `crashes far apart each reload silently`() = runTest(testDispatcher) {
        val tab = openPage()
        crashes.handleRendererGone(tab)
        ShadowSystemClock.advanceBy(Duration.ofMillis(RendererCrashes.REPEAT_WINDOW_MS + 1))

        crashes.handleRendererGone(tab)

        assertThat(uiState.crashedTabIds).isEmpty()
    }

    @Test
    fun `an address the user enters removes the screen and starts the count again`() = runTest(testDispatcher) {
        val tab = openPage()
        repeat(2) { crashes.handleRendererGone(tab) }

        events.navigateToUrl("https://other.example/")
        advanceUntilIdle()
        assertThat(uiState.crashedTabIds).isEmpty()

        crashes.handleRendererGone(tab)
        assertThat(uiState.crashedTabIds).isEmpty()
    }

    @Test
    fun `a background tab that shares the renderer is not counted`() = runTest(testDispatcher) {
        val background = openPage()
        coordinator.opening.openNewTab("https://second.example/")
        advanceUntilIdle()
        assertThat(uiState.activeTabId).isNotEqualTo(background)

        repeat(2) { crashes.handleRendererGone(background) }

        assertThat(uiState.crashedTabIds).isEmpty()
    }

    @Test
    fun `a closed tab takes its crash with it`() = runTest(testDispatcher) {
        val tab = openPage()
        repeat(2) { crashes.handleRendererGone(tab) }

        coordinator.closing.closeTab(tab)
        advanceUntilIdle()

        assertThat(uiState.crashedTabIds).isEmpty()
    }
}
