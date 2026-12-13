package com.jestk.browser.ui.viewmodel

import android.app.Activity
import android.content.Context
import android.webkit.WebView
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.data.repository.WorkspaceRepositoryImpl
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.PageUnderneath
import com.jestk.browser.engine.WebViewPool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.ConcurrentHashMap

/** An address that turns out to have no page (a download, an app link) leaves the tab as it was. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HomeDownloadResetTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val state = MutableStateFlow(BrowserUiState())
    private lateinit var db: AppDatabase
    private lateinit var tabRepository: TabRepositoryImpl
    private lateinit var activity: Activity
    private lateinit var webViewPool: WebViewPool
    private lateinit var coordinator: TabCoordinator

    private val file = "https://example.com/file.zip"

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        FaviconManager.init(context)
        db = AppDatabase.createInMemory(context)
        tabRepository = TabRepositoryImpl(db.tabDao(), testDispatcher)
        activity = Robolectric.buildActivity(Activity::class.java).setup().get()
        webViewPool = WebViewPool(activity)
        coordinator = TabCoordinator(
            tabRepository = tabRepository,
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
            historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
            webViewPool = webViewPool,
            tabOperationMutex = Mutex(),
            tabThemeColors = ConcurrentHashMap(),
            getCurrentState = { state.value },
            updateUiState = { transform -> state.update(transform) },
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

    private fun TestScope.bindPool() {
        val downloads = DownloadCoordinator(null, null, { state.update(it) }, backgroundScope, testDispatcher)
        backgroundScope.bindWebViewPool(webViewPool, state, downloads, events)
        runCurrent()
    }

    private suspend fun TestScope.openHomeTab(): String {
        coordinator.sessionSync.restoreSession(BrowserSettings(), SearchEngine.DEFAULT_ENGINES)
        advanceUntilIdle()
        coordinator.opening.openNewTab("")
        advanceUntilIdle()
        return state.value.activeTabId!!
    }

    /** [file] is typed on the Home tab [tab], whose WebView then reports a download. */
    private fun TestScope.submitDownload(tab: String): WebView {
        val webView = webViewPool.getOrCreateWebView(tab, activity)
        events.navigateToUrl(file)
        advanceUntilIdle()
        runCurrent()
        assertThat(state.value.homeHoldTabIds).containsExactly(tab)
        return webView
    }

    private fun TestScope.download(webView: WebView) {
        shadowOf(webView).downloadListener.onDownloadStart(file, "ua", null, "application/zip", 10L)
        advanceUntilIdle()
        runCurrent()
    }

    @Test
    fun theDownloadLeavesTheTabOnHome() = runTest(testDispatcher) {
        bindPool()
        val tab = openHomeTab()

        download(submitDownload(tab))

        val result = state.value
        assertThat(result.isHomeContentVisible).isTrue()
        assertThat(result.isHome).isTrue()
        assertThat(result.homeHoldTabIds).isEmpty()
        assertThat(result.awaitingFirstPaintTabIds).doesNotContain(tab)
        assertThat(webViewPool.awaitingFirstPaintTabIds.value).doesNotContain(tab)
        assertThat(result.awaitingResponseTabIds).doesNotContain(tab)
        assertThat(result.isLoading).isFalse()
        assertThat(result.currentUrl).isEmpty()
        assertThat(result.activeTab?.url).isEmpty()
        assertThat(tabRepository.getTabById(tab)?.url).isEmpty()
    }

    @Test
    fun aDownloadAfterASecondSubmissionStillResetsToHome() = runTest(testDispatcher) {
        bindPool()
        val tab = openHomeTab()
        val webView = submitDownload(tab)
        events.navigateToUrl("https://example.com/other.zip")
        advanceUntilIdle()
        runCurrent()

        download(webView)

        assertThat(state.value.isHome).isTrue()
        assertThat(state.value.homeHoldTabIds).isEmpty()
        assertThat(state.value.activeTab?.url).isEmpty()
    }

    @Test
    fun aBackgroundTabIsResetAndReselectingItShowsHomeWithoutAFill() = runTest(testDispatcher) {
        bindPool()
        val tab = openHomeTab()
        val webView = submitDownload(tab)
        coordinator.opening.openNewTab("")
        advanceUntilIdle()
        state.update { it.copy(activeOverlay = OverlayType.SEARCH) }

        download(webView)

        assertThat(state.value.activeOverlay).isEqualTo(OverlayType.SEARCH)
        coordinator.activation.selectTab(tab)
        advanceUntilIdle()
        assertThat(state.value.isHome).isTrue()
        assertThat(state.value.isLoading).isFalse()
        assertThat(state.value.isAwaitingResponse).isFalse()
    }

    @Test
    fun appLinkFromHome_leavesTheTabOnHome() = runTest(testDispatcher) {
        bindPool()
        val tab = openHomeTab()
        submitDownload(tab)

        events.handleAppLinkCancelled(tab, page = null)
        advanceUntilIdle()

        val result = state.value
        assertThat(result.isHomeContentVisible).isTrue()
        assertThat(result.homeHoldTabIds).isEmpty()
        assertThat(result.isLoading).isFalse()
        assertThat(result.activeTab?.url).isEmpty()
        assertThat(tabRepository.getTabById(tab)?.url).isEmpty()
    }

    @Test
    fun appLinkFromAPage_givesTheTabItsPageBack() = runTest(testDispatcher) {
        bindPool()
        val tab = openHomeTab()
        events.navigateToUrl("https://example.com/")
        events.handlePageFinished(tab, "https://example.com/", "Example")
        advanceUntilIdle()
        events.navigateToUrl("https://example.com/open-the-app")
        advanceUntilIdle()

        events.handleAppLinkCancelled(tab, PageUnderneath("https://example.com/", "Example"))
        advanceUntilIdle()

        assertThat(state.value.activeTab?.url).isEqualTo("https://example.com/")
        assertThat(state.value.pageTitle).isEqualTo("Example")
        assertThat(state.value.isLoading).isFalse()
        assertThat(tabRepository.getTabById(tab)?.url).isEqualTo("https://example.com/")
        assertThat(tabRepository.getTabById(tab)?.title).isEqualTo("Example")
    }
}
