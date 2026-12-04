package com.jestk.browser.ui.viewmodel

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.SettingsRepositoryImpl
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.data.repository.WorkspaceRepositoryImpl
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.ui.viewmodel.events.PageEventHandler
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
import java.util.concurrent.ConcurrentHashMap

/** A colour sampled from the pixels beats the theme-color answer of the same load (PRO-388). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ThemeColorSourceFlowTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var webViewPool: WebViewPool
    private lateinit var coordinator: TabCoordinator
    private var uiState = BrowserUiState()

    private val meta = 0xFF111111.toInt()
    private val sampled = 0xFF222222.toInt()
    private val bottom = 0xFF333333.toInt()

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
            scope = TestScope(testDispatcher),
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

    private fun TestScope.handler() = PageEventHandler(
        tabCoordinator = coordinator,
        searchCoordinator = SearchCoordinator(
            historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
            searchEngineRepository = null,
            settingsRepository = SettingsRepositoryImpl(db.settingDao(), testDispatcher),
            getCurrentState = { uiState },
            updateUiState = { transform -> uiState = transform(uiState) },
            onSelectTab = {},
            onOpenNewTab = {},
            scope = this,
            ioDispatcher = testDispatcher,
        ),
        updateUiState = { transform -> uiState = transform(uiState) },
        emitNavigation = {},
        loadUrl = {},
        submitSearch = {},
        schedulePreconnect = {},
        getBypassCleanPlayerVideoId = { null },
        setBypassCleanPlayerVideoId = {},
    )

    private suspend fun TestScope.openTab(): String {
        coordinator.sessionSync.restoreSession(BrowserSettings(), SearchEngine.DEFAULT_ENGINES)
        advanceUntilIdle()
        coordinator.opening.openNewTab("https://example.com/")
        advanceUntilIdle()
        return uiState.activeTabId!!
    }

    private fun PageEventHandler.answer(tab: String, color: Int) =
        handle(BrowserUiEvent.OnThemeColorReceived(tab, color))

    private fun PageEventHandler.sample(tab: String, top: Int?) =
        handle(BrowserUiEvent.OnThemeColorsReceived(tab, top, bottom, isSampled = true))

    @Test
    fun aThemeColorAnswerBeforeTheSampleShowsUntilTheSample() = runTest(testDispatcher) {
        val tab = openTab()
        val handler = handler()
        handler.handle(OnDocumentStarted(tab))

        handler.answer(tab, meta)
        assertThat(uiState.activeTopThemeColor).isEqualTo(meta)

        handler.sample(tab, sampled)
        assertThat(uiState.activeTopThemeColor).isEqualTo(sampled)
    }

    @Test
    fun aThemeColorAnswerAfterTheSampleOfTheSameLoadIsIgnored() = runTest(testDispatcher) {
        val tab = openTab()
        val handler = handler()
        handler.handle(OnDocumentStarted(tab))

        handler.sample(tab, sampled)
        handler.answer(tab, meta)
        advanceUntilIdle()

        assertThat(uiState.activeTopThemeColor).isEqualTo(sampled)
        assertThat(uiState.activeBottomThemeColor).isEqualTo(bottom)
        assertThat(uiState.activeTab?.themeColor).isEqualTo(sampled)
    }

    @Test
    fun aNewLoadTakesItsThemeColorAnswerAgain() = runTest(testDispatcher) {
        val tab = openTab()
        val handler = handler()
        handler.sample(tab, sampled)

        handler.handle(OnDocumentStarted(tab))
        handler.answer(tab, meta)

        assertThat(uiState.activeTopThemeColor).isEqualTo(meta)
    }

    @Test
    fun aSampleWithoutATopColorAndAFixedColorDoNotShutOutTheAnswer() = runTest(testDispatcher) {
        val tab = openTab()
        val handler = handler()

        handler.sample(tab, null)
        handler.handle(BrowserUiEvent.OnThemeColorsReceived(tab, sampled, sampled, isSampled = false))
        handler.answer(tab, meta)

        assertThat(uiState.activeTopThemeColor).isEqualTo(meta)
    }
}
