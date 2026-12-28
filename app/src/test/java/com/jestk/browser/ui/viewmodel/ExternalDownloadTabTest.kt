package com.jestk.browser.ui.viewmodel

import android.app.Activity
import android.content.Context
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
import com.jestk.browser.domain.model.SimpleWindow
import com.jestk.browser.engine.FaviconManager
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

/** A link from another app that is a download must not leave an empty tab behind. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ExternalDownloadTabTest {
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

    private fun TestScope.start() {
        // The tab list follows the database, which is where "used last" comes from.
        coordinator.sessionSync.observeDatabaseFlows()
        val downloads = DownloadCoordinator(null, null, { state.update(it) }, backgroundScope, testDispatcher)
        backgroundScope.bindWebViewPool(
            webViewPool,
            state,
            downloads,
            coordinator.pageEvents,
            coordinator.closing::closeTabLeftByDownload,
        )
        runCurrent()
    }

    private suspend fun TestScope.openOwnTab(): String {
        coordinator.sessionSync.restoreSession(BrowserSettings(), SearchEngine.DEFAULT_ENGINES)
        advanceUntilIdle()
        waitForTheClockToTick()
        coordinator.opening.openNewTab("https://mine.example.com")
        advanceUntilIdle()
        return state.value.activeTabId!!
    }

    /**
     * "Used last" is read from the wall clock, which Robolectric leaves real: two tabs used within
     * one millisecond are a tie that no user can produce and a fast test can.
     */
    private fun waitForTheClockToTick() {
        val now = System.currentTimeMillis()
        while (System.currentTimeMillis() <= now) Thread.sleep(1)
    }

    private fun TestScope.openLink(window: SimpleWindow? = null): String {
        coordinator.opening.openNewTab(file, openedByExternalApp = true, simpleWindow = window)
        advanceUntilIdle()
        return state.value.activeTabId!!
    }

    private fun TestScope.download(webView: WebView) {
        shadowOf(webView).downloadListener.onDownloadStart(file, "ua", null, "application/zip", 10L)
        shadowOf(Looper.getMainLooper()).idle()
        advanceUntilIdle()
        runCurrent()
    }

    @Test
    fun aDownloadLinkFromAnotherAppLeavesNoTabAndNoUndo() = runTest(testDispatcher) {
        start()
        val own = openOwnTab()
        // Another tab after it: going back to the tab used last is not going to the neighbour.
        coordinator.opening.openNewTab("https://other.example.com")
        advanceUntilIdle()
        waitForTheClockToTick()
        coordinator.activation.selectTab(own)
        advanceUntilIdle()
        waitForTheClockToTick()
        val link = openLink()

        download(webViewPool.getOrCreateWebView(link, activity))

        assertThat(state.value.tabs.map { it.id }).doesNotContain(link)
        assertThat(state.value.activeTabId).isEqualTo(own)
        assertThat(state.value.showUndoTabCloseSnackbar).isFalse()
        assertThat(tabRepository.getTabById(link)).isNull()
    }

    @Test
    fun aDownloadLinkOpenedAsAWindowClosesTheWindow() = runTest(testDispatcher) {
        start()
        val own = openOwnTab()
        val link = openLink(SimpleWindow(file))

        download(webViewPool.getOrCreateWebView(link, activity))

        assertThat(state.value.simpleWindows).isEmpty()
        assertThat(state.value.activeTabId).isEqualTo(own)
    }

    @Test
    fun aDownloadFromAPageOfAnExternalLinkKeepsItsTab() = runTest(testDispatcher) {
        start()
        openOwnTab()
        val link = openLink()
        val webView = webViewPool.getOrCreateWebView(link, activity)
        shadowOf(webView).pushEntryToHistory("https://example.com/page")

        download(webView)

        assertThat(state.value.activeTabId).isEqualTo(link)
    }
}
