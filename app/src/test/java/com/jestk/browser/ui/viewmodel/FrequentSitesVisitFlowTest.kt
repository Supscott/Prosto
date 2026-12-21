package com.jestk.browser.ui.viewmodel

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.FrequentSitesRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.IncognitoAwareTabRepository
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.WebViewPool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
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
import java.util.concurrent.ConcurrentHashMap

/** Page loads count as domain visits for Home's "Frequently visited" row (APP-585). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FrequentSitesVisitFlowTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private lateinit var db: AppDatabase
    private lateinit var historyRepo: HistoryRepositoryImpl
    private lateinit var frequent: FrequentSitesRepositoryImpl
    private lateinit var tabRepo: IncognitoAwareTabRepository
    private lateinit var webViewPool: WebViewPool
    private lateinit var coordinator: TabCoordinator
    private var uiState = BrowserUiState()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        FaviconManager.init(context)
        db = AppDatabase.createInMemory(context)
        historyRepo = HistoryRepositoryImpl(db.historyDao(), testDispatcher)
        webViewPool = WebViewPool(context)
        frequent = FrequentSitesRepositoryImpl(db, testDispatcher)
        tabRepo = IncognitoAwareTabRepository(TabRepositoryImpl(db.tabDao(), testDispatcher))
        coordinator = TabCoordinator(
            tabRepository = tabRepo,
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
            historyRepository = historyRepo,
            webViewPool = webViewPool,
            tabOperationMutex = Mutex(),
            tabThemeColors = ConcurrentHashMap(),
            getCurrentState = { uiState },
            updateUiState = { transform -> uiState = transform(uiState) },
            emitNavigation = {},
            scope = testScope,
            ioDispatcher = testDispatcher,
            frequentSitesRepository = frequent,
        )
    }

    @After
    fun teardown() {
        webViewPool.clearAll()
        FaviconManager.deleteAllFavicons()
        Dispatchers.resetMain()
        db.close()
    }

    private fun finish(tab: String, url: String) {
        coordinator.pageEvents.handlePageStarted(tab, url)
        coordinator.pageEvents.handlePageFinished(tab, url, "Title")
        testScope.advanceUntilIdle()
    }

    private suspend fun visits(domain: String): Int =
        db.frequentSitesDao().counts(Workspace.DEFAULT_PERSONAL_ID, 0).firstOrNull { it.domain == domain }?.visits ?: 0

    @Test
    fun anArrivalCountsAndMovesInsideTheSiteDoNot() = runTest(testDispatcher) {
        coordinator.sessionSync.restoreSession(BrowserSettings(), SearchEngine.DEFAULT_ENGINES)
        advanceUntilIdle()
        val tab = uiState.activeTabId!!

        finish(tab, "https://example.com/")
        finish(tab, "https://example.com/page2")
        finish(tab, "https://other.org/")
        finish(tab, "https://example.com/")

        assertThat(visits("example.com")).isEqualTo(2)
        assertThat(visits("other.org")).isEqualTo(1)
        assertThat(frequent.getRow(Workspace.DEFAULT_PERSONAL_ID).first()).containsExactly("example.com", "other.org").inOrder()
    }

    @Test
    fun anIncognitoTabLeavesNoVisit() = runTest(testDispatcher) {
        val tab = tabRepo.createTab(url = "", title = "", isIncognito = true)
        uiState = uiState.copy(tabs = listOf(tab), activeTabId = tab.id)

        finish(tab.id, "https://secret.example/")

        assertThat(visits("secret.example")).isEqualTo(0)
    }

    @Test
    fun aSearchResultsPageIsNoVisitOfTheEngine() = runTest(testDispatcher) {
        coordinator.sessionSync.restoreSession(BrowserSettings(), SearchEngine.DEFAULT_ENGINES)
        advanceUntilIdle()
        val tab = uiState.activeTabId!!

        finish(tab, "https://duckduckgo.com/?q=kotlin")

        assertThat(visits("duckduckgo.com")).isEqualTo(0)
    }
}
