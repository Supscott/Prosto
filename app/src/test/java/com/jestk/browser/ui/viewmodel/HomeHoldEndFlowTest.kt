package com.jestk.browser.ui.viewmodel

import android.content.Context
import android.os.Handler
import android.os.Looper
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
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.engine.PopupGateHooks
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.WindowTransportHandler
import com.jestk.browser.ui.views.WebViewClientDeps
import com.jestk.browser.ui.views.bindWebViewClients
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
import org.robolectric.Shadows.shadowOf
import java.util.concurrent.ConcurrentHashMap

/** What ends the Home hold besides a frame, and what a reset to Home leaves behind (PRO-378). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HomeHoldEndFlowTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val tabThemeColors = ConcurrentHashMap<String, Int>()
    private lateinit var db: AppDatabase
    private lateinit var tabRepository: TabRepositoryImpl
    private lateinit var webViewPool: WebViewPool
    private lateinit var coordinator: TabCoordinator
    private var uiState = BrowserUiState()
    private val commands = mutableListOf<NavigationCommand>()
    private val publishedPopups = mutableListOf<String>()

    private val url = "https://slow.example/"
    private val top = 0xFF112233.toInt()
    private val bottom = 0xFF445566.toInt()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        FaviconManager.init(context)
        db = AppDatabase.createInMemory(context)
        tabRepository = TabRepositoryImpl(db.tabDao(), testDispatcher)
        webViewPool = WebViewPool(context)
        coordinator = TabCoordinator(
            tabRepository = tabRepository,
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
            historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
            webViewPool = webViewPool,
            tabOperationMutex = Mutex(),
            tabThemeColors = tabThemeColors,
            getCurrentState = { uiState },
            updateUiState = { transform -> uiState = transform(uiState) },
            emitNavigation = { commands += it },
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

    /** A Home tab where [url] was just typed. */
    private suspend fun TestScope.submitFromHome(): String {
        coordinator.sessionSync.restoreSession(BrowserSettings(), SearchEngine.DEFAULT_ENGINES)
        advanceUntilIdle()
        coordinator.opening.openNewTab("")
        advanceUntilIdle()
        val tab = uiState.activeTabId!!
        events.navigateToUrl(url)
        advanceUntilIdle()
        assertThat(uiState.firstPaintPlaceholder).isEqualTo(FirstPaintPlaceholder.HOME)
        return tab
    }

    private fun assertHoldEnded(tab: String) {
        assertThat(uiState.homeHoldTabIds).doesNotContain(tab)
        assertThat(uiState.awaitingFirstPaintTabIds).doesNotContain(tab)
        assertThat(uiState.awaitingResponseTabIds).doesNotContain(tab)
        assertThat(webViewPool.awaitingFirstPaintTabIds.value).doesNotContain(tab)
    }

    @Test
    fun stopBeforeTheFirstPaintEndsTheHold() = runTest(testDispatcher) {
        val tab = submitFromHome()

        events.handleStopLoading()

        assertHoldEnded(tab)
        assertThat(uiState.isHome).isFalse()
        assertThat(uiState.isHomeContentVisible).isFalse()
        assertThat(uiState.currentUrl).isEqualTo(url)
    }

    @Test
    fun aLoadFailureEndsTheHold() = runTest(testDispatcher) {
        val tab = submitFromHome()

        events.handleLoadFailure(tab, null)
        assertThat(uiState.homeHoldTabIds).containsExactly(tab)

        events.handleLoadFailure(tab, url)

        assertHoldEnded(tab)
        assertThat(uiState.isHomeContentVisible).isFalse()
    }

    private suspend fun TestScope.showColouredPage(tab: String) {
        coordinator.pageAppearance.handleThemeColors(tab, top, bottom)
        advanceUntilIdle()
        assertThat(uiState.activeThemeColor).isEqualTo(top)
        assertThat(tabRepository.getTabById(tab)?.themeColor).isEqualTo(top)
    }

    private suspend fun assertNoPageColour(tab: String) {
        assertThat(tabThemeColors).doesNotContainKey(tab)
        assertThat(coordinator.tabBottomThemeColors).doesNotContainKey(tab)
        assertThat(uiState.activeThemeColor).isNull()
        assertThat(uiState.activeBottomThemeColor).isNull()
        assertThat(uiState.activeTab?.themeColor).isNull()
        assertThat(uiState.activeTab?.bottomThemeColor).isNull()
        assertThat(tabRepository.getTabById(tab)?.themeColor).isNull()
    }

    @Test
    fun resetToHomeForgetsThePageColours() = runTest(testDispatcher) {
        val tab = submitFromHome()
        showColouredPage(tab)

        events.resetToHome(tab)
        advanceUntilIdle()
        assertNoPageColour(tab)

        events.navigateToUrl("https://other.example/")
        advanceUntilIdle()
        assertNoPageColour(tab)
    }

    @Test
    fun anEmptyAddressDropsThePageAndItsColours() = runTest(testDispatcher) {
        val tab = submitFromHome()
        showColouredPage(tab)

        events.navigateToUrl("")
        advanceUntilIdle()

        assertNoPageColour(tab)
        assertThat(commands.last()).isEqualTo(NavigationCommand.DropWebView(tab))
    }

    @Test
    fun aHomeDownloadForgetsThePageColours() = runTest(testDispatcher) {
        val tab = submitFromHome()
        showColouredPage(tab)

        assertThat(events.resetHomeForDownload(tab)).isTrue()
        advanceUntilIdle()
        assertNoPageColour(tab)

        events.navigateToUrl("https://other.example/")
        advanceUntilIdle()
        assertNoPageColour(tab)
    }

    /** A pooled WebView of [tab] whose clients report into the coordinator, as in the app. */
    private fun boundWebView(tab: String): WebView {
        val webView = webViewPool.getOrCreateWebView(tab, context)
        val deps = WebViewClientDeps(
            webViewPool = webViewPool,
            uiState = { uiState },
            onEvent = { event ->
                when (event) {
                    is BrowserUiEvent.OnPageStarted -> events.handlePageStarted(event.tabId, event.url)
                    is BrowserUiEvent.OnPageFinished -> events.handlePageFinished(event.tabId, event.url, event.title)
                    is BrowserUiEvent.OpenPopupTab -> publishedPopups += event.tabId
                    else -> Unit
                }
            },
            isDark = { false },
            shouldInterceptForCleanPlayer = { false },
            scope = testScope,
        )
        bindWebViewClients(webView, tab, deps)
        return webView
    }

    private fun WebView.reportLoad(url: String) {
        webViewClient.onPageStarted(this, url, null)
        webViewClient.doUpdateVisitedHistory(this, url, false)
        webViewClient.onPageCommitVisible(this, url)
        webViewClient.onPageFinished(this, url)
    }

    @Test
    fun callbacksOfADroppedWebViewLeaveTheHomeTabAlone() = runTest(testDispatcher) {
        val tab = submitFromHome()
        val old = boundWebView(tab)
        old.webViewClient.onPageStarted(old, url, null)
        assertThat(uiState.isLoading).isTrue()

        events.resetToHome(tab)
        old.reportLoad(url)
        advanceUntilIdle()

        assertThat(uiState.activeTab?.url).isEmpty()
        assertThat(uiState.currentUrl).isEmpty()
        assertThat(uiState.isLoading).isFalse()
        assertThat(uiState.isHome).isTrue()

        // Nor do they end the hold of the next address.
        events.navigateToUrl("https://other.example/")
        old.reportLoad(url)
        advanceUntilIdle()

        assertThat(uiState.currentUrl).isEqualTo("https://other.example/")
        assertThat(webViewPool.awaitingFirstPaintTabIds.value).contains(tab)
    }

    @Test
    fun aPopupStillPendingWhenItsOpenerIsDroppedIsPublished() = runTest(testDispatcher) {
        WindowTransportHandler.gate = WindowTransportHandler.newGate()
        val tab = submitFromHome()
        val opener = boundWebView(tab)
        val transport = opener.WebViewTransport()
        val message = Handler(Looper.getMainLooper()).obtainMessage().also { it.obj = transport }
        assertThat(opener.webChromeClient!!.onCreateWindow(opener, false, true, message)).isTrue()
        val popup = transport.webView as NestedWebView
        assertThat(publishedPopups).isEmpty()

        events.resetToHome(tab)
        PopupGateHooks.onUrl(popup, "https://shop.other.example/")
        shadowOf(Looper.getMainLooper()).idle()

        assertThat(publishedPopups).containsExactly(popup.tag)
    }

    @Test
    fun closingAllTabsEndsTheirLoads() = runTest(testDispatcher) {
        val first = submitFromHome()
        coordinator.opening.openNewTab("")
        advanceUntilIdle()
        val second = uiState.activeTabId!!
        events.navigateToUrl("https://other.example/")

        coordinator.closing.closeAllTabs()
        advanceUntilIdle()

        assertHoldEnded(first)
        assertHoldEnded(second)
    }
}
