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
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.engine.NetworkPath
import com.jestk.browser.engine.PageUnderneath
import com.jestk.browser.engine.STALE_ADDRESS_MS
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.adblock.goBackPastBlockPages
import com.jestk.browser.engine.takeFailedBackStep
import com.jestk.browser.ui.viewmodel.events.BackPressHandler
import com.jestk.browser.ui.viewmodel.events.PageEventHandler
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
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import java.util.concurrent.ConcurrentHashMap

/** The certificate error screen's state: what the tab shows under it and what removes it (PRO-338). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CertificateErrorFlowTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private lateinit var db: AppDatabase
    private lateinit var tabRepo: TabRepositoryImpl
    private lateinit var historyRepo: HistoryRepositoryImpl
    private lateinit var webViewPool: WebViewPool
    private lateinit var coordinator: TabCoordinator
    private var uiState = BrowserUiState()

    private val page = "https://example.com/"
    private val bad = "https://wrong.host.example/?c=1"
    private val underneath = PageUnderneath(page, "Example Domain")

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        FaviconManager.init(context)
        db = AppDatabase.createInMemory(context)
        tabRepo = TabRepositoryImpl(db.tabDao(), testDispatcher)
        historyRepo = HistoryRepositoryImpl(db.historyDao(), testDispatcher)
        webViewPool = WebViewPool(context)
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
    private val screens get() = coordinator.pageEvents.certificateErrors

    private fun TestScope.openTab(url: String): String {
        coordinator.opening.openNewTab(url)
        advanceUntilIdle()
        return uiState.activeTabId!!
    }

    /** A tab on [page] whose next navigation, to [bad], was refused. */
    private fun TestScope.tabWithError(): String {
        val tab = openTab(page)
        events.handlePageStarted(tab, page)
        events.handlePageFinished(tab, page, underneath.title)
        fail(tab)
        return tab
    }

    private fun TestScope.fail(tab: String) {
        events.handleLoadFailure(tab, bad)
        screens.show(tab, bad, underneath)
        advanceUntilIdle()
    }

    private suspend fun TestScope.start() {
        coordinator.sessionSync.restoreSession(BrowserSettings(), SearchEngine.DEFAULT_ENGINES)
        advanceUntilIdle()
    }

    @Test
    fun tabTakesTheFailedAddressAndGoBackGivesItThePageUnderneathAgain() = runTest(testDispatcher) {
        start()
        val tab = tabWithError()

        assertThat(uiState.shownCertificateError?.failedUrl).isEqualTo(bad)
        assertThat(uiState.currentUrl).isEqualTo(bad)
        assertThat(uiState.activeTab?.url).isEqualTo(bad)
        assertThat(uiState.isLoading).isFalse()

        screens.dismiss(tab)
        advanceUntilIdle()

        assertThat(uiState.shownCertificateError).isNull()
        assertThat(uiState.currentUrl).isEqualTo(page)
        assertThat(uiState.pageTitle).isEqualTo("Example Domain")
        assertThat(uiState.activeTab?.url).isEqualTo(page)
        assertThat(uiState.activeTab?.title).isEqualTo("Example Domain")
        assertThat(tabRepo.getTabById(tab)?.url).isEqualTo(page)
    }

    @Test
    fun lateEventsOfThePageUnderneathDoNotChangeTheAddress() = runTest(testDispatcher) {
        start()
        val tab = tabWithError()

        events.handleTitleReceived(tab, "Updated underneath")
        events.handlePageFinished(tab, page, "Updated underneath")
        advanceUntilIdle()
        assertThat(uiState.currentUrl).isEqualTo(bad)
        assertThat(uiState.pageTitle).isEqualTo(bad)

        screens.dismiss(tab)
        assertThat(uiState.pageTitle).isEqualTo("Updated underneath")
    }

    /** The refused navigation stored "no history"; Go back reads it from the WebView again. */
    @Test
    fun goBackLoadsAPageThatARecreatedWebViewNeverShowed() = runTest(testDispatcher) {
        start()
        val tab = tabWithError()
        val webView = webViewPool.getOrCreateWebView(tab) as NestedWebView
        webView.unshownRestoredUrl = page

        screens.dismiss(tab)

        assertThat(shadowOf(webView).reloadInvocations).isEqualTo(1)
        assertThat(webView.loadedUrl).isEqualTo(page)
    }

    @Test
    fun goBackDoesNotReloadAPageAlreadyShown() = runTest(testDispatcher) {
        start()
        val tab = tabWithError()
        val webView = webViewPool.getOrCreateWebView(tab) as NestedWebView

        screens.dismiss(tab)

        assertThat(shadowOf(webView).reloadInvocations).isEqualTo(0)
    }

    @Test
    fun goBackRestoresTheHistoryOfThePageUnderneath() = runTest(testDispatcher) {
        start()
        val tab = openTab(page)
        val webView = webViewPool.getOrCreateWebView(tab, ApplicationProvider.getApplicationContext())
        shadowOf(webView).pushEntryToHistory("https://first.example/")
        shadowOf(webView).pushEntryToHistory(page)
        events.navigateToUrl(bad)
        advanceUntilIdle()
        fail(tab)

        screens.dismiss(tab)
        advanceUntilIdle()

        assertThat(uiState.canGoBack).isTrue()
        assertThat(tabRepo.getTabById(tab)?.canGoBack).isTrue()
    }

    @Test
    fun failureLeavesNoHistoryEntry() = runTest(testDispatcher) {
        start()
        val tab = tabWithError()

        events.handleTitleReceived(tab, "Anything")
        events.handlePageFinished(tab, bad, "Anything")
        advanceUntilIdle()

        assertThat(historyRepo.getAllHistory().first().map { it.url }).containsExactly(page)
    }

    /** The events the WebView and the toolbar send, through the handler that routes them. */
    private fun TestScope.searchCoordinator() = SearchCoordinator(
        historyRepository = historyRepo,
        searchEngineRepository = null,
        settingsRepository = SettingsRepositoryImpl(db.settingDao(), testDispatcher),
        getCurrentState = { uiState },
        updateUiState = { transform -> uiState = transform(uiState) },
        onSelectTab = {},
        onOpenNewTab = {},
        scope = this,
        ioDispatcher = testDispatcher,
    )

    private fun TestScope.handler() = PageEventHandler(
        tabCoordinator = coordinator,
        searchCoordinator = searchCoordinator(),
        updateUiState = { transform -> uiState = transform(uiState) },
        emitNavigation = {},
        loadUrl = {},
        submitSearch = {},
        schedulePreconnect = {},
        getBypassCleanPlayerVideoId = { null },
        setBypassCleanPlayerVideoId = {},
    )

    @Test
    fun anotherLoadInTheTabRemovesTheScreen() = runTest(testDispatcher) {
        start()
        val tab = tabWithError()
        events.navigateToUrl("https://example.net/")
        assertThat(uiState.certificateErrorsByTab).doesNotContainKey(tab)

        fail(tab)
        // A new document, as a Reload that succeeds also starts one.
        handler().handle(OnDocumentStarted(tab))
        handler().handle(BrowserUiEvent.OnPageStarted(tab, "https://example.org/"))
        assertThat(uiState.certificateErrorsByTab).doesNotContainKey(tab)
        assertThat(uiState.currentUrl).isEqualTo("https://example.org/")

        fail(tab)
        events.navigateToUrl("")
        assertThat(uiState.certificateErrorsByTab).doesNotContainKey(tab)
    }

    @Test
    fun historyRewrittenByThePageUnderneathKeepsTheScreenAndGoBackShowsIt() = runTest(testDispatcher) {
        start()
        val tab = tabWithError()

        // pushState, replaceState or a hash change: a page start with no new document, then a title.
        handler().handle(BrowserUiEvent.OnPageStarted(tab, "${page}#section"))
        handler().handle(BrowserUiEvent.OnTitleReceived(tab, "Section"))
        advanceUntilIdle()

        assertThat(uiState.shownCertificateError?.failedUrl).isEqualTo(bad)
        assertThat(uiState.currentUrl).isEqualTo(bad)
        assertThat(uiState.activeTab?.url).isEqualTo(bad)
        assertThat(uiState.isLoading).isFalse()

        screens.dismiss(tab)
        assertThat(uiState.currentUrl).isEqualTo("${page}#section")
        assertThat(uiState.pageTitle).isEqualTo("Section")
    }

    /** History [C, bad, page]; Back from the page is refused, then Back on the screen goes to C. */
    @Test
    fun backOnAScreenOpenedByBackSkipsTheFailedEntry() = runTest(testDispatcher) {
        start()
        val first = "https://first.example/"
        val tab = openTab(page)
        val webView = webViewPool.getOrCreateWebView(tab, ApplicationProvider.getApplicationContext()) as NestedWebView
        listOf(first, bad, page).forEach { shadowOf(webView).pushEntryToHistory(it) }
        val handler = handler()

        webView.goBackPastBlockPages()
        webView.goBackOrForward(1) // a refused step leaves a real WebView on the page; the shadow has moved
        handler.handle(OnCertificateError(tab, bad, underneath, webView.takeFailedBackStep(bad)))
        advanceUntilIdle()
        // Try again fails under the same screen, as a forward load.
        handler.handle(OnCertificateError(tab, bad, underneath))
        BackPressHandler(coordinator, searchCoordinator(), { uiState }, { uiState = it(uiState) }, {}, {})
            .handle()

        assertThat(uiState.certificateErrorsByTab).doesNotContainKey(tab)
        assertThat(webView.url).isEqualTo(first)

        handler.handle(OnDocumentStarted(tab))
        handler.handle(BrowserUiEvent.OnPageStarted(tab, first))
        handler.handle(BrowserUiEvent.OnPageFinished(tab, first, "First"))
        advanceUntilIdle()
        assertThat(uiState.currentUrl).isEqualTo(first)
        assertThat(uiState.pageTitle).isEqualTo("First")
    }

    @Test
    fun screenBelongsToItsTabAndActivationKeepsTheFailedAddress() = runTest(testDispatcher) {
        start()
        val tab = tabWithError()
        webViewPool.getOrCreateWebView(tab, ApplicationProvider.getApplicationContext()).loadUrl(page)
        val other = openTab("https://other.example/")
        assertThat(uiState.shownCertificateError).isNull()

        coordinator.activation.selectTab(tab)
        advanceUntilIdle()

        assertThat(uiState.shownCertificateError?.failedUrl).isEqualTo(bad)
        assertThat(uiState.currentUrl).isEqualTo(bad)
        assertThat(uiState.certificateErrorsByTab).doesNotContainKey(other)
    }

    @Test
    fun closingTheTabOrAllTabsForgetsTheError() = runTest(testDispatcher) {
        start()
        val first = tabWithError()
        val second = tabWithError()

        coordinator.closing.closeTab(first)
        advanceUntilIdle()
        assertThat(uiState.certificateErrorsByTab.keys).containsExactly(second)

        coordinator.closing.closeAllTabs()
        advanceUntilIdle()
        assertThat(uiState.certificateErrorsByTab).isEmpty()
    }

    /** The WebView can still use the old network's address there, so that failure is no verdict yet (PRO-554). */
    @Test
    fun anotherNetworkIsBlamedOnlyOnceTheOldAddressIsGone() = runTest(testDispatcher) {
        start()
        val tab = openTab(page)
        val home = NetworkPath(1, isValidated = true)
        val mobile = NetworkPath(2, isValidated = true)
        screens.show(tab, bad, underneath, network = home)
        val failedAtMs = uiState.certificateErrorsByTab.getValue(tab).failedAtMs

        ShadowSystemClock.advanceBy(Duration.ofMillis(STALE_ADDRESS_MS - 1_000))
        screens.show(tab, bad, underneath, network = mobile)
        assertThat(uiState.certificateErrorsByTab[tab]?.network).isEqualTo(home)
        assertThat(uiState.certificateErrorsByTab[tab]?.failedAtMs).isEqualTo(failedAtMs)

        ShadowSystemClock.advanceBy(Duration.ofMillis(1_000))
        screens.show(tab, bad, underneath, network = mobile)
        assertThat(uiState.certificateErrorsByTab[tab]?.network).isEqualTo(mobile)
    }

    /** The events of a popup's refused first load, which can all come before its tab exists. */
    private fun PageEventHandler.failPopup(tabId: String) {
        handle(OnLoadFailureChanged(tabId, bad))
        handle(OnCertificateError(tabId, bad, null))
    }

    /** Publishes the tab of a popup, which has its WebView by then: a closed popup gets no tab. */
    private fun publishPopup(tabId: String) {
        webViewPool.getOrCreateWebView(tabId, ApplicationProvider.getApplicationContext())
        coordinator.opening.openPopupTab(tabId)
    }

    private suspend fun TestScope.assertPopupShowsTheFailure(popup: String) {
        assertThat(uiState.activeTabId).isEqualTo(popup)
        assertThat(uiState.shownCertificateError?.failedUrl).isEqualTo(bad)
        assertThat(uiState.currentUrl).isEqualTo(bad)
        assertThat(uiState.pageTitle).isEqualTo(bad)
        assertThat(uiState.activeTab?.url).isEqualTo(bad)
        assertThat(uiState.isLoading).isFalse()
        assertThat(tabRepo.getTabById(popup)?.url).isEqualTo(bad)
    }

    @Test
    fun popupThatFailedBeforeItsTabExistsShowsTheScreen() = runTest(testDispatcher) {
        start()
        openTab(page)

        handler().failPopup("popup")
        publishPopup("popup")
        advanceUntilIdle()

        assertPopupShowsTheFailure("popup")
    }

    /** The database flow can list the popup before it is published with its empty address. */
    @Test
    fun popupListedBeforeItIsPublishedKeepsTheFailedAddress() = runTest(testDispatcher) {
        start()
        openTab(page)
        val listed = uiState.activeTab!!.copy(id = "popup", url = "", title = "", isActive = false)
        uiState = uiState.copy(tabs = uiState.tabs + listed)

        handler().failPopup("popup")
        publishPopup("popup")
        advanceUntilIdle()

        assertPopupShowsTheFailure("popup")
    }

    @Test
    fun failureOfAPopupNeverPublishedStaysOutOfOtherTabsAndGoesWithIt() = runTest(testDispatcher) {
        start()
        val tab = openTab(page)

        handler().failPopup("popup")
        publishPopup("other-popup")
        advanceUntilIdle()
        assertThat(uiState.certificateErrorsByTab).isEmpty()
        assertThat(uiState.currentUrl).isEmpty()
        assertThat(uiState.tabs.first { it.id == tab }.url).isEqualTo(page)

        coordinator.closing.closeTab("popup")
        publishPopup("popup")
        advanceUntilIdle()
        assertThat(uiState.certificateErrorsByTab).isEmpty()
    }

    @Test
    fun closingAllTabsOrANewDocumentDropsTheKeptFailure() = runTest(testDispatcher) {
        start()
        handler().failPopup("closed")
        coordinator.closing.closeAllTabs()
        advanceUntilIdle()
        publishPopup("closed")
        advanceUntilIdle()
        assertThat(uiState.certificateErrorsByTab).isEmpty()

        handler().failPopup("moved-on")
        handler().handle(OnDocumentStarted("moved-on"))
        publishPopup("moved-on")
        advanceUntilIdle()
        assertThat(uiState.certificateErrorsByTab).isEmpty()
    }

    @Test
    fun deletingTheWorkspaceForgetsItsErrors() = runTest(testDispatcher) {
        start()
        val tab = tabWithError()
        coordinator.workspaces.createWorkspace("Second", 0)
        advanceUntilIdle()
        val workspaceId = tabRepo.getTabById(tab)!!.workspaceId
        assertThat(uiState.certificateErrorsByTab).containsKey(tab)

        coordinator.workspaces.deleteWorkspace(workspaceId)
        advanceUntilIdle()

        assertThat(uiState.certificateErrorsByTab).isEmpty()
    }
}
