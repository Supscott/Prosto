package com.jestk.browser.ui.viewmodel

import android.content.Context
import androidx.arch.core.executor.testing.InstantTaskExecutorRule
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.local.AppDatabase
import com.jestk.browser.data.repository.FavoriteRepositoryImpl
import com.jestk.browser.data.repository.HistoryRepositoryImpl
import com.jestk.browser.data.repository.SettingsRepositoryImpl
import com.jestk.browser.data.repository.SiteWindowTabRepository
import com.jestk.browser.data.repository.TabRepositoryImpl
import com.jestk.browser.engine.WebViewStateStore
import java.io.File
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

/** The view model of a home-screen shortcut's window: its own tabs, apart from the browser's. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SiteWindowTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private val url = "https://app.example.com/"
    private val windowTabId = SiteWindowTabRepository.tabIdFor(url)
    private lateinit var db: AppDatabase
    private lateinit var browserTabs: TabRepositoryImpl
    private lateinit var viewModel: BrowserViewModel

    private val state get() = viewModel.uiState.value

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        db = AppDatabase.createInMemory(ApplicationProvider.getApplicationContext<Context>())
        browserTabs = TabRepositoryImpl(db.tabDao(), testDispatcher)
        viewModel = BrowserViewModel(
            tabRepository = SiteWindowTabRepository(windowTabId, browserTabs),
            historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
            settingsRepository = SettingsRepositoryImpl(db.settingDao(), testDispatcher),
            ioDispatcher = testDispatcher,
        )
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
        db.close()
    }

    private fun TestScope.send(event: BrowserUiEvent) {
        viewModel.onEvent(event)
        advanceUntilIdle()
    }

    private fun TestScope.collectCommands(): List<NavigationCommand> {
        val commands = mutableListOf<NavigationCommand>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.navigationCommands.collect { commands += it }
        }
        return commands
    }

    private fun TestScope.open() {
        advanceUntilIdle()
        send(OpenSimpleWindow(url, shortcutUrl = url))
    }

    @Test
    fun theWindowHasItsOwnPageOnlyAndTheBrowserSeesNothing() = runTest(testDispatcher) {
        open()

        assertThat(state.tabs.map { it.id }).containsExactly(windowTabId)
        assertThat(state.activeTabId).isEqualTo(windowTabId)
        assertThat(state.isSimpleWindow).isTrue()
        assertThat(browserTabs.getInitialTabs()).isEmpty()
    }

    @Test
    fun backAtTheFirstPageLeavesTheWindowAsItIs() = runTest(testDispatcher) {
        open()
        val commands = collectCommands()

        send(BrowserUiEvent.HandleBackPress)

        assertThat(commands).containsExactly(NavigationCommand.ReturnToCallerApp)
        assertThat(state.activeTabId).isEqualTo(windowTabId)
    }

    @Test
    fun closingThePageEndsTheWindowWithoutAHomeTab() = runTest(testDispatcher) {
        open()
        val commands = collectCommands()

        send(BrowserUiEvent.CloseTab(windowTabId))

        assertThat(commands).contains(NavigationCommand.CloseSiteWindow)
        assertThat(state.tabs).isEmpty()
    }

    @Test
    fun newTabsAndOpenInProstoGoToTheBrowser() = runTest(testDispatcher) {
        open()
        val commands = collectCommands()

        send(BrowserUiEvent.OpenNewTab("https://other.example.net/"))
        send(KeepSimpleWindowAsTab)

        assertThat(commands).containsAtLeast(
            NavigationCommand.OpenInBrowser("https://other.example.net/"),
            NavigationCommand.OpenInBrowser(url),
        )
        assertThat(state.tabs.map { it.id }).containsExactly(windowTabId)
    }

    @Test
    fun aRefusedCleartextShortcutClosesItsWindow() = runTest(testDispatcher) {
        advanceUntilIdle()
        val commands = collectCommands()
        send(OpenSimpleWindow("http://plain.example.net/", shortcutUrl = "http://plain.example.net/"))

        send(BrowserUiEvent.DismissInsecureHttpWarning)

        assertThat(commands).contains(NavigationCommand.CloseSiteWindow)
    }

    @Test
    fun theBrowsersCleanupKeepsTheWindowsSavedHistory() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WebViewStateStore.init(context)
        val directory = File(context.filesDir, "webview_state").apply { mkdirs() }
        val window = File(directory, "$windowTabId.state").apply { writeText("x") }
        val closed = File(directory, "closed-tab.state").apply { writeText("x") }

        WebViewStateStore.retainOnly(emptySet())

        val deadline = System.currentTimeMillis() + 5_000
        while (closed.exists() && System.currentTimeMillis() < deadline) Thread.sleep(10)
        assertThat(closed.exists()).isFalse()
        assertThat(window.exists()).isTrue()
    }
}
