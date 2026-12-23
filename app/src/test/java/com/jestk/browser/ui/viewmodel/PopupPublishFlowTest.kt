package com.jestk.browser.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.webkit.WebView
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.IncognitoAwareTabRepository
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.data.repository.WorkspaceRepositoryImpl
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.viewmodel.events.SafetyEventHandler
import com.jestk.browser.domain.model.InsecureNavigationTarget
import com.jestk.browser.domain.model.InsecureHttpPrompt
import com.jestk.browser.domain.repository.TabRepository
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.IncognitoProfile
import com.jestk.browser.engine.WebViewPool
import com.jestk.browser.engine.WindowTransportHandler
import com.jestk.browser.engine.adblock.PopupGate
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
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
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowWebView
import java.util.concurrent.ConcurrentHashMap

/** A WebView whose load progress and title the test sets. */
@Implements(WebView::class)
class LoadStateShadowWebView : ShadowWebView() {
    var loadProgress = 0
    var documentTitle: String? = null

    @Implementation
    fun getProgress(): Int = loadProgress

    @Implementation
    override fun getTitle(): String? = documentTitle
}

/** A popup loads before its tab is published: what the tab and its WebView get meanwhile (PRO-356). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(shadows = [LoadStateShadowWebView::class])
class PopupPublishFlowTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var tabRepo: TabRepositoryImpl
    private lateinit var webViewPool: WebViewPool
    private lateinit var coordinator: TabCoordinator
    private var uiState = BrowserUiState()

    private val popup = "popup"
    private val target = "https://target.example/popup-target.html?gesture"
    private val title = "Popup target"

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        FaviconManager.init(context)
        db = AppDatabase.createInMemory(context)
        tabRepo = TabRepositoryImpl(db.tabDao(), testDispatcher)
        webViewPool = WebViewPool(context)
        coordinator = coordinator(tabRepo, testScope)
        WindowTransportHandler.gate = WindowTransportHandler.newGate()
    }

    @After
    fun teardown() {
        webViewPool.clearAll()
        FaviconManager.deleteAllFavicons()
        Dispatchers.resetMain()
        db.close()
    }

    private fun coordinator(tabs: TabRepository, scope: CoroutineScope) = TabCoordinator(
        tabRepository = tabs,
        favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
        historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
        webViewPool = webViewPool,
        tabOperationMutex = Mutex(),
        tabThemeColors = ConcurrentHashMap(),
        getCurrentState = { uiState },
        updateUiState = { transform -> uiState = transform(uiState) },
        emitNavigation = {},
        scope = scope,
        ioDispatcher = testDispatcher,
        workspaceRepository = WorkspaceRepositoryImpl(db.workspaceDao(), testDispatcher),
    )

    private val events get() = coordinator.pageEvents

    /** A revealed popup whose WebView is at [url] with [progress]. */
    private fun revealedPopup(url: String = target, progress: Int = 30, documentTitle: String? = null, profile: String? = null) {
        val webView = webViewPool.getOrCreateWebView(popup, context, profileName = profile)
        webView.loadUrl(url)
        val shadow = Shadow.extract<LoadStateShadowWebView>(webView)
        shadow.loadProgress = progress
        shadow.documentTitle = documentTitle
        WindowTransportHandler.gate.register(popup, openerUrl = null, onReveal = {}, onDrop = {})
        WindowTransportHandler.gate.onUrl(popup, target)
    }

    private fun TestScope.publish() {
        coordinator.opening.openPopupTab(popup)
        advanceUntilIdle()
    }

    private suspend fun assertPopupAddress(url: String) {
        assertThat(uiState.activeTabId).isEqualTo(popup)
        assertThat(uiState.currentUrl).isEqualTo(url)
        assertThat(uiState.activeTab?.url).isEqualTo(url)
        assertThat(tabRepo.getTabById(popup)?.url).isEqualTo(url)
    }

    @Test
    fun popupStartedBeforeItsTabExistsTakesTheAddressAndLaterTheTitle() = runTest(testDispatcher) {
        revealedPopup(documentTitle = "Previous document")
        events.handlePageStarted(popup, target)
        events.handleTitleReceived(popup, title)

        publish()

        assertPopupAddress(target)
        assertThat(uiState.pageTitle).isEmpty()
        assertThat(uiState.isLoading).isTrue()

        events.handlePageFinished(popup, target, title)
        advanceUntilIdle()
        assertThat(uiState.pageTitle).isEqualTo(title)
        assertThat(tabRepo.getTabById(popup)?.title).isEqualTo(title)
    }

    @Test
    fun popupFinishedBeforeItsTabExistsTakesTheAddressAndTitle() = runTest(testDispatcher) {
        revealedPopup(progress = 100, documentTitle = title)
        events.handlePageStarted(popup, target)
        events.handleProgressChanged(popup, 100)
        events.handlePageFinished(popup, target, title)
        advanceUntilIdle()

        publish()

        assertPopupAddress(target)
        assertThat(uiState.pageTitle).isEqualTo(title)
        assertThat(uiState.activeTab?.title).isEqualTo(title)
        assertThat(uiState.isLoading).isFalse()
        assertThat(tabRepo.getTabById(popup)?.title).isEqualTo(title)
    }

    private suspend fun visitedUrls() = HistoryRepositoryImpl(db.historyDao(), testDispatcher).getAllHistory().first().map { it.url }

    @Test
    fun popupFinishedBeforeItsTabExistsIsOneVisit() = runTest(testDispatcher) {
        revealedPopup(progress = 100, documentTitle = title)
        events.handlePageFinished(popup, target, title)
        advanceUntilIdle()
        assertThat(visitedUrls()).isEmpty()

        publish()

        assertThat(visitedUrls()).containsExactly(target)
    }

    @Test
    fun incognitoPopupFinishedBeforeItsTabExistsLeavesNoVisit() = runTest(testDispatcher) {
        coordinator = coordinator(IncognitoAwareTabRepository(tabRepo), testScope)
        revealedPopup(progress = 100, documentTitle = title, profile = IncognitoProfile.name)
        events.handlePageFinished(popup, target, title)
        advanceUntilIdle()

        publish()

        assertThat(uiState.activeTab?.isIncognito).isTrue()
        assertThat(visitedUrls()).isEmpty()
    }

    @Test
    fun blankPopupKeepsTheEmptyAddress() = runTest(testDispatcher) {
        revealedPopup(url = "about:blank", progress = 100)

        publish()

        assertThat(uiState.activeTabId).isEqualTo(popup)
        assertThat(uiState.currentUrl).isEmpty()
        assertThat(uiState.activeTab?.url).isEmpty()
        assertThat(uiState.isLoading).isFalse()
    }

    @Test
    fun popupWhoseIconArrivedBeforeItsTabTakesItFromTheDomainCache() = runTest(testDispatcher) {
        revealedPopup(progress = 100, documentTitle = title)
        val icon = FaviconManager.cacheFaviconForDomain(target, Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888), context)
        assertThat(icon).isNotNull()

        publish()

        assertThat(uiState.activeTab?.faviconUrl).isEqualTo(icon)
        assertThat(tabRepo.getTabById(popup)?.faviconUrl).isEqualTo(icon)
    }

    @Test
    fun popupClosedAfterItsRevealGetsNoTab() = runTest(testDispatcher) {
        revealedPopup()
        coordinator.opening.openPopupTab(popup)

        coordinator.closing.closeTab(popup)
        advanceUntilIdle()

        assertThat(uiState.activeTabId).isNotEqualTo(popup)
        assertThat(uiState.tabs.map { it.id }).doesNotContain(popup)
        assertThat(tabRepo.getTabById(popup)).isNull()
        assertThat(WindowTransportHandler.isPopupPending(popup)).isFalse()
    }

    @Test
    fun popupClosedWhilePendingIsNeverRevealed() = runTest(testDispatcher) {
        var now = 0L
        var revealed = false
        WindowTransportHandler.gate = WindowTransportHandler.newGate(clock = { now })
        webViewPool.getOrCreateWebView(popup, context)
        WindowTransportHandler.gate.register(popup, openerUrl = null, onReveal = { revealed = true }, onDrop = {})

        coordinator.closing.closeTab(popup)
        assertThat(WindowTransportHandler.isPopupPending(popup)).isFalse()
        now = PopupGate.DEFAULT_TIMEOUT_MS
        WindowTransportHandler.gate.sweep()
        advanceUntilIdle()

        assertThat(revealed).isFalse()
        assertThat(tabRepo.getTabById(popup)).isNull()
    }

    /** The database flow can list the popup with its address before the empty one is published. */
    @Test
    fun addressListedByTheDatabaseOnlyStillReachesTheActiveTab() = runTest(testDispatcher) {
        revealedPopup(progress = 100, documentTitle = title)
        coordinator.opening.openPopupTab(popup)
        uiState = uiState.copy(tabs = listOf(Tab(id = popup, url = target, title = title, lastActiveTimestamp = 0, position = 0)))

        advanceUntilIdle()

        assertPopupAddress(target)
        assertThat(uiState.pageTitle).isEqualTo(title)
    }

    @Test
    fun revealedPopupKeepsItsWebViewUntilItsTabIsPublished() = runTest(testDispatcher) {
        revealedPopup()
        coordinator.opening.openPopupTab(popup)

        webViewPool.retainTabs(setOf("other"))
        assertThat(webViewPool.getWebView(popup)).isNotNull()

        advanceUntilIdle()
        assertThat(WindowTransportHandler.isPopupPending(popup)).isFalse()
        webViewPool.retainTabs(setOf("other"))
        assertThat(webViewPool.getWebView(popup)).isNull()
    }

    @Test
    fun closingAPopupBeforeItsTabExistsEndsTheHold() = runTest(testDispatcher) {
        revealedPopup()

        coordinator.closing.closeTab(popup)

        assertThat(WindowTransportHandler.isPopupPending(popup)).isFalse()
        assertThat(webViewPool.getWebView(popup)).isNull()
        advanceUntilIdle()
    }

    @Test
    fun failedTabCreationEndsTheHold() = runTest(testDispatcher) {
        var failure: Throwable? = null
        val failing = object : TabRepository by tabRepo {
            override suspend fun createTab(
                url: String,
                title: String,
                isIncognito: Boolean,
                id: String,
                workspaceId: String,
                reuseExisting: Boolean,
            ): Tab = error("disk full")
        }
        val scope = CoroutineScope(SupervisorJob() + testDispatcher + CoroutineExceptionHandler { _, t -> failure = t })
        coordinator = coordinator(failing, scope)
        revealedPopup()

        publish()

        assertThat(failure).isNotNull()
        assertThat(WindowTransportHandler.isPopupPending(popup)).isFalse()
    }

    /** Runs [onCreated] after the tab row is written: what reaches the app while the publish waits. */
    private fun interruptedRepo(onCreated: () -> Unit) = object : TabRepository by tabRepo {
        override suspend fun createTab(
            url: String,
            title: String,
            isIncognito: Boolean,
            id: String,
            workspaceId: String,
            reuseExisting: Boolean,
        ): Tab = tabRepo.createTab(url, title, isIncognito, id, workspaceId, reuseExisting).also { onCreated() }
    }

    @Test
    fun popupClosedWhileItsTabIsBeingMadeLeavesNoTab() = runTest(testDispatcher) {
        coordinator = coordinator(interruptedRepo { coordinator.closing.closeTab(popup) }, testScope)
        revealedPopup()

        publish()

        assertThat(uiState.tabs.map { it.id }).doesNotContain(popup)
        assertThat(uiState.activeTabId).isNotEqualTo(popup)
        assertThat(tabRepo.getTabById(popup)).isNull()
        assertThat(webViewPool.getWebView(popup)).isNull()
    }

    @Test
    fun closingAPopupWithoutATabKeepsTheUndoSnackbar() = runTest(testDispatcher) {
        val closed = Tab(id = "closed", url = target, title = title, lastActiveTimestamp = 0, position = 0)
        uiState = uiState.copy(recentlyClosedTab = closed, showUndoTabCloseSnackbar = true)
        revealedPopup()

        coordinator.closing.closeTab(popup)
        advanceUntilIdle()

        assertThat(uiState.recentlyClosedTab).isEqualTo(closed)
        assertThat(uiState.showUndoTabCloseSnackbar).isTrue()
    }

    private fun dismissHttpWarning(tabId: String) {
        uiState = uiState.copy(
            insecureHttpPrompts = mapOf(
                tabId to InsecureHttpPrompt(
                    url = "http://popup.example/",
                    tabId = tabId,
                    target = InsecureNavigationTarget.ACTIVE_TAB,
                    hasGesture = true,
                ),
            ),
        )
        SafetyEventHandler(coordinator, { uiState }, { uiState = it(uiState) }, loadUrl = {})
            .handle(BrowserUiEvent.DismissInsecureHttpWarning)
    }

    /** A popup opened by "opener", which is not the popup's neighbour in the list. */
    private suspend fun TestScope.publishFromOpener() {
        for (id in listOf("opener", "other")) tabRepo.createTab(url = "https://$id.example/", title = id, id = id)
        uiState = uiState.copy(tabs = tabRepo.getInitialTabs(), activeTabId = "opener")
        coordinator.opening.openPopupTab(popup, openerTabId = "opener")
        advanceUntilIdle()
    }

    @Test
    fun goBackOnThePopupsFirstLoadWarningReturnsToItsOpener() = runTest(testDispatcher) {
        webViewPool.getOrCreateWebView(popup, context)
        publishFromOpener()

        dismissHttpWarning(popup)
        advanceUntilIdle()

        assertThat(uiState.tabs.map { it.id }).containsExactly("opener", "other")
        assertThat(uiState.activeTabId).isEqualTo("opener")
    }

    @Test
    fun goBackOnAWarningOfALoadedPopupKeepsIt() = runTest(testDispatcher) {
        revealedPopup(progress = 100, documentTitle = title)
        shadowOf(webViewPool.getWebView(popup)!!).pushEntryToHistory(target)
        publishFromOpener()

        dismissHttpWarning(popup)
        advanceUntilIdle()

        assertThat(uiState.activeTabId).isEqualTo(popup)
    }
}
