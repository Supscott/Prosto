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

/** When the pill's fill runs back and forth: from a submission on Home to the first answer (PRO-347). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class AwaitingResponseFlowTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val testScope = TestScope(testDispatcher)
    private lateinit var db: AppDatabase
    private lateinit var webViewPool: WebViewPool
    private lateinit var coordinator: TabCoordinator
    private var uiState = BrowserUiState()
    private val commands = mutableListOf<NavigationCommand>()

    private val url = "https://slow.example/"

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
        assertThat(uiState.isAwaitingResponse).isFalse()
        events.navigateToUrl(url)
        advanceUntilIdle()
        return tab
    }

    @Test
    fun submissionFromHomeRunsTheFillUntilThePageStarts() = runTest(testDispatcher) {
        val tab = submitFromHome()
        assertThat(uiState.isAwaitingResponse).isTrue()

        events.handlePageStarted(tab, url)

        assertThat(uiState.isAwaitingResponse).isFalse()
        assertThat(uiState.loadingProgress).isEqualTo(0.15f)
    }

    @Test
    fun aProgressReportEndsItButTheStartingTenPercentDoesNot() = runTest(testDispatcher) {
        val tab = submitFromHome()

        events.handleProgressChanged(tab, 10)
        assertThat(uiState.isAwaitingResponse).isTrue()

        events.handleProgressChanged(tab, 30)
        assertThat(uiState.isAwaitingResponse).isFalse()
        assertThat(uiState.loadingProgress).isEqualTo(0.3f)
    }

    @Test
    fun certificateErrorEndsIt() = runTest(testDispatcher) {
        val tab = submitFromHome()

        events.certificateErrors.show(tab, url, pageUnderneath = null)
        advanceUntilIdle()

        assertThat(uiState.isAwaitingResponse).isFalse()
    }

    @Test
    fun loadFailureAndStopEndIt() = runTest(testDispatcher) {
        val tab = submitFromHome()
        events.handleLoadFailure(tab, url)
        assertThat(uiState.awaitingResponseTabIds).isEmpty()

        events.navigateToUrl("")
        events.navigateToUrl(url)
        events.handleStopLoading()
        assertThat(uiState.awaitingResponseTabIds).isEmpty()
    }

    /** A load can end with no page callback, as when it turns into a download. */
    @Test
    fun loadingEndingWithoutAPageCallbackEndsIt() = runTest(testDispatcher) {
        submitFromHome()

        uiState = uiState.copy(isLoading = false)

        assertThat(uiState.isAwaitingResponse).isFalse()
    }

    @Test
    fun theWaitingTabKeepsItAcrossATabSwitchAndASecondSubmission() = runTest(testDispatcher) {
        val tab = submitFromHome()
        coordinator.opening.openNewTab("")
        advanceUntilIdle()
        assertThat(uiState.isAwaitingResponse).isFalse()

        coordinator.activation.selectTab(tab)
        advanceUntilIdle()
        assertThat(uiState.isAwaitingResponse).isTrue()

        events.navigateToUrl("https://other.example/")
        assertThat(uiState.isAwaitingResponse).isTrue()
    }

    private fun assertNoLoadState(tab: String) {
        assertThat(uiState.awaitingResponseTabIds).doesNotContain(tab)
        assertThat(uiState.awaitingFirstPaintTabIds).doesNotContain(tab)
        assertThat(webViewPool.awaitingFirstPaintTabIds.value).doesNotContain(tab)
        assertThat(uiState.homeHoldTabIds).doesNotContain(tab)
    }

    @Test
    fun resetToHomeBeforeTheFirstResponseLeavesNoRunningFill() = runTest(testDispatcher) {
        val tab = submitFromHome()

        events.resetToHome(tab)
        advanceUntilIdle()

        assertNoLoadState(tab)
        assertThat(uiState.isAwaitingResponse).isFalse()
        assertThat(uiState.isLoading).isFalse()
        assertThat(uiState.loadingProgress).isEqualTo(0f)
        assertThat(uiState.isHome).isTrue()
        assertThat(uiState.activeTab?.isHomeTab).isTrue()
        assertThat(uiState.currentUrl).isEmpty()
        assertThat(commands.last()).isEqualTo(NavigationCommand.DropWebView(tab))
    }

    @Test
    fun theAddressAfterAResetStartsFromHomeAgain() = runTest(testDispatcher) {
        val tab = submitFromHome()
        events.handlePageStarted(tab, url)
        events.handlePageFinished(tab, url, "Slow")
        uiState = uiState.withAwaitingFirstPaint(emptySet())
        events.resetToHome(tab)
        advanceUntilIdle()

        events.navigateToUrl("https://other.example/")

        assertThat(uiState.firstPaintPlaceholder).isEqualTo(FirstPaintPlaceholder.HOME)
        assertThat(uiState.isAwaitingResponse).isTrue()
        assertThat(webViewPool.awaitingFirstPaintTabIds.value).contains(tab)
    }

    @Test
    fun aSecondSubmissionBeforeTheFirstPaintKeepsTheHold() = runTest(testDispatcher) {
        val tab = submitFromHome()

        events.navigateToUrl("https://other.example/")

        assertThat(uiState.homeHoldTabIds).containsExactly(tab)
        assertThat(uiState.firstPaintPlaceholder).isEqualTo(FirstPaintPlaceholder.HOME)
    }

    @Test
    fun navigationInAnotherTabKeepsTheHoldOfTheFirst() = runTest(testDispatcher) {
        val first = submitFromHome()
        coordinator.opening.openNewTab("")
        advanceUntilIdle()
        val second = uiState.activeTabId!!

        events.navigateToUrl("https://other.example/")
        assertThat(uiState.homeHoldTabIds).containsExactly(first, second)

        // The second tab paints, then navigates from its page.
        uiState = uiState.withAwaitingFirstPaint(setOf(first))
        events.navigateToUrl("https://third.example/")

        assertThat(uiState.homeHoldTabIds).containsExactly(first)
        coordinator.activation.selectTab(first)
        advanceUntilIdle()
        assertThat(uiState.firstPaintPlaceholder).isEqualTo(FirstPaintPlaceholder.HOME)
    }

    @Test
    fun closingATabDropsItsLoadState() = runTest(testDispatcher) {
        val tab = submitFromHome()

        coordinator.closing.closeTab(tab)
        advanceUntilIdle()

        assertNoLoadState(tab)
    }

    @Test
    fun aLoadFromAPageKeepsThePercentageFill() = runTest(testDispatcher) {
        val tab = submitFromHome()
        events.handlePageStarted(tab, url)
        events.handlePageFinished(tab, url, "Slow")
        advanceUntilIdle()

        events.navigateToUrl("https://other.example/")

        assertThat(uiState.isLoading).isTrue()
        assertThat(uiState.isAwaitingResponse).isFalse()
    }
}
