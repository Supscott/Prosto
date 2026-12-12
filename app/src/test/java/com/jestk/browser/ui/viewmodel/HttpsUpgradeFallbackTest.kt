package com.jestk.browser.ui.viewmodel

import android.content.Context
import android.webkit.WebViewClient
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.SettingsRepositoryImpl
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.domain.model.InsecureNavigationTarget
import com.jestk.browser.domain.model.OverlayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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

/** A typed bare host whose https load fails is offered over http (PRO-391). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HttpsUpgradeFallbackTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var viewModel: BrowserViewModel

    private val state get() = viewModel.uiState.value
    private val tabId get() = state.activeTabId!!

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        db = AppDatabase.createInMemory(ApplicationProvider.getApplicationContext<Context>())
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
        db.close()
    }

    private fun upgradeTest(body: suspend TestScope.() -> Unit) = runTest(testDispatcher) {
        viewModel = BrowserViewModel(
            tabRepository = TabRepositoryImpl(db.tabDao(), testDispatcher),
            historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
            settingsRepository = SettingsRepositoryImpl(db.settingDao(), testDispatcher),
            ioDispatcher = testDispatcher,
        )
        advanceUntilIdle()
        body()
    }

    private fun TestScope.send(event: BrowserUiEvent) {
        viewModel.onEvent(event)
        advanceUntilIdle()
    }

    private fun TestScope.type(input: String) = send(BrowserUiEvent.LoadUrl(input))

    private fun TestScope.fail(
        url: String,
        errorCode: Int? = WebViewClient.ERROR_UNKNOWN,
        tab: String = tabId,
    ) = send(OnLoadFailureChanged(tab, url, errorCode))

    @Test
    fun typedBareHost_failingOverHttps_showsTheInsecureCard() = upgradeTest {
        type("neverssl.com")
        val tab = tabId
        // The failed load's own start, and the end of an earlier failure, change nothing.
        send(BrowserUiEvent.OnPageStarted(tab, "https://neverssl.com/"))
        send(OnLoadFailureChanged(tab, null))
        fail("https://neverssl.com/")

        val prompt = state.insecureHttpPrompt!!
        assertThat(prompt.url).isEqualTo("http://neverssl.com")
        assertThat(prompt.tabId).isEqualTo(tab)
        assertThat(prompt.target).isEqualTo(InsecureNavigationTarget.ACTIVE_TAB)

        send(BrowserUiEvent.ConfirmInsecureHttpNavigation)
        assertThat(state.currentUrl).isEqualTo("http://neverssl.com")
    }

    @Test
    fun allowedHost_isRetriedWithoutTheCard_onlyOnce() = upgradeTest {
        type("http://neverssl.com")
        send(BrowserUiEvent.ConfirmInsecureHttpNavigation)
        type("Neverssl.com/путь")
        fail("https://neverssl.com/%D0%BF%D1%83%D1%82%D1%8C")

        assertThat(state.insecureHttpPrompt).isNull()
        assertThat(state.currentUrl).isEqualTo("http://Neverssl.com/путь")

        type("https://other.example")
        fail("http://neverssl.com/%D0%BF%D1%83%D1%82%D1%8C")
        assertThat(state.currentUrl).isEqualTo("https://other.example")
    }

    @Test
    fun theHttpRetryFailing_doesNotRetryAgain() = upgradeTest {
        type("neverssl.com")
        fail("https://neverssl.com/")
        send(BrowserUiEvent.ConfirmInsecureHttpNavigation)
        fail("http://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNull()
        assertThat(state.currentUrl).isEqualTo("http://neverssl.com")
    }

    @Test
    fun typedHttps_isNotRetried() = upgradeTest {
        type("https://neverssl.com")
        fail("https://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun linkOrRedirect_isNotRetried() = upgradeTest {
        for (failed in listOf("https://www.neverssl.com/", "https://neverssl.com/login")) {
            type("neverssl.com")
            fail(failed)
            // The first failure has used the marker up.
            fail("https://neverssl.com/")

            assertThat(state.insecureHttpPrompt).isNull()
        }
    }

    @Test
    fun linkAfterThePageWasShown_isNotRetried() = upgradeTest {
        type("neverssl.com")
        send(OnPageCommitted(tabId, "https://neverssl.com/"))
        fail("https://neverssl.com/")
        assertThat(state.insecureHttpPrompt).isNull()

        type("neverssl.com")
        send(BrowserUiEvent.OnPageFinished(tabId, "https://neverssl.com/", "Never SSL"))
        fail("https://neverssl.com/")
        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun finishOfTheCancelledPage_keepsTheRetry() = upgradeTest {
        type("neverssl.com")
        send(BrowserUiEvent.OnPageFinished(tabId, "https://old.example/", "Old"))
        fail("https://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNotNull()
    }

    @Test
    fun certificateError_isNotRetried() = upgradeTest {
        type("neverssl.com")
        fail("https://neverssl.com/", errorCode = null)

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun unknownHost_isNotRetried() = upgradeTest {
        type("no-such-host.com")
        fail("https://no-such-host.com/", WebViewClient.ERROR_HOST_LOOKUP)

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun anotherLoad_dropsTheMarker() = upgradeTest {
        type("neverssl.com")
        type("https://example.com")
        fail("https://neverssl.com/")

        type("neverssl.com")
        type("http://other.example")
        send(BrowserUiEvent.DismissInsecureHttpWarning)
        fail("https://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun stop_dropsTheMarker() = upgradeTest {
        type("neverssl.com")
        send(BrowserUiEvent.StopLoading)
        fail("https://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun resetToHome_dropsTheMarker() = upgradeTest {
        type("neverssl.com")
        viewModel.tabCoordinator.pageEvents.resetToHome(tabId)
        advanceUntilIdle()
        fail("https://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun closingTheTab_dropsTheMarker() = upgradeTest {
        type("neverssl.com")
        val closed = tabId
        send(BrowserUiEvent.CloseTab(closed))
        fail("https://neverssl.com/", tab = closed)

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun unsafeResource_isNotRetried() = upgradeTest {
        type("neverssl.com")
        fail("https://neverssl.com/", WebViewClient.ERROR_UNSAFE_RESOURCE)

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun lateCommitOfThePreviousPage_keepsTheRetry() = upgradeTest {
        type("https://old.example")
        send(BrowserUiEvent.OnPageStarted(tabId, "https://old.example/"))
        type("neverssl.com")
        send(OnPageCommitted(tabId, "https://old.example/"))
        fail("https://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNotNull()
    }

    @Test
    fun commitOfARedirectTarget_dropsTheMarker() = upgradeTest {
        type("neverssl.com")
        send(BrowserUiEvent.OnPageStarted(tabId, "https://www.neverssl.com/"))
        send(OnPageCommitted(tabId, "https://www.neverssl.com/"))
        fail("https://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun back_dropsTheMarker() = upgradeTest {
        send(BrowserUiEvent.OnNavigationStateChanged(tabId, true, false))
        type("neverssl.com")
        send(BrowserUiEvent.OnNavigationStateChanged(tabId, true, false))
        send(BrowserUiEvent.HandleBackPress)
        fail("https://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun reload_dropsTheMarker() = upgradeTest {
        type("neverssl.com")
        send(ReloadTab(tabId))
        fail("https://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNull()
    }

    @Test
    fun dismissingTheRetryCard_onATabWithoutHistory_returnsHome() = upgradeTest {
        type("neverssl.com")
        fail("https://neverssl.com/")
        send(BrowserUiEvent.DismissInsecureHttpWarning)

        assertThat(state.insecureHttpPrompt).isNull()
        assertThat(state.currentUrl).isEmpty()
        assertThat(state.activeOverlay).isEqualTo(OverlayType.HOME)
    }

    @Test
    fun systemBackOnTheRetryCard_leavesTheErrorPage() = upgradeTest {
        type("neverssl.com")
        fail("https://neverssl.com/")
        send(BrowserUiEvent.OnNavigationStateChanged(tabId, true, false))
        val commands = mutableListOf<NavigationCommand>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.navigationCommands.collect { commands += it }
        }

        send(BrowserUiEvent.HandleBackPress)

        assertThat(state.insecureHttpPrompt).isNull()
        assertThat(commands).contains(NavigationCommand.GoBack)
    }

    @Test
    fun failureInABackgroundTab_raisesNoCardOverAnotherTab() = upgradeTest {
        type("neverssl.com")
        val behind = tabId
        send(BrowserUiEvent.OpenNewTab("https://example.com"))
        assertThat(tabId).isNotEqualTo(behind)
        fail("https://neverssl.com/", tab = behind)

        assertThat(state.insecureHttpPrompt).isNull()
        assertThat(state.currentUrl).isEqualTo("https://example.com")
    }

    @Test
    fun failureInABackgroundTab_offersHttpOnReturn() = upgradeTest {
        type("neverssl.com")
        val behind = tabId
        send(BrowserUiEvent.OpenNewTab("https://example.com"))
        fail("https://neverssl.com/", tab = behind)

        send(BrowserUiEvent.SelectTab(behind))

        assertThat(state.insecureHttpPrompt?.url).isEqualTo("http://neverssl.com")
        assertThat(state.insecureHttpPrompt?.tabId).isEqualTo(behind)
    }

    @Test
    fun failureUnderTheTabGrid_offersHttpOnceItCloses() = upgradeTest {
        type("neverssl.com")
        send(BrowserUiEvent.OpenTabGrid)
        fail("https://neverssl.com/")

        assertThat(state.insecureHttpPrompt).isNull()
        assertThat(state.activeOverlay).isEqualTo(OverlayType.TAB_GRID)

        send(BrowserUiEvent.HandleBackPress)
        assertThat(state.insecureHttpPrompt?.url).isEqualTo("http://neverssl.com")
    }

    @Test
    fun deferredOffer_isDroppedByAnotherLoad() = upgradeTest {
        type("neverssl.com")
        send(BrowserUiEvent.OpenTabGrid)
        fail("https://neverssl.com/")
        type("https://example.com")

        assertThat(state.insecureHttpPrompt).isNull()
        assertThat(state.currentUrl).isEqualTo("https://example.com")
    }

    @Test
    fun hostWithSharpS_isRetried() = upgradeTest {
        type("straße.de")
        fail("https://xn--strae-oqa.de/")

        assertThat(state.insecureHttpPrompt?.url).isEqualTo("http://straße.de")
    }
}
