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
import com.jestk.browser.domain.model.DomainGroupSuggestion
import com.jestk.browser.engine.SiteSnapshots
import com.jestk.browser.ui.app.SimpleBarHeight
import com.jestk.browser.ui.app.SimpleBarSlimHeight
import com.jestk.browser.ui.app.isDockShown
import com.jestk.browser.ui.app.pageChrome
import com.jestk.browser.ui.app.shouldShowDomainGroupChip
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

/** The window without a dock for links of apps that ask for one and, in its own task, home-screen shortcuts (APP-650). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SimpleWindowTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var viewModel: BrowserViewModel

    private val state get() = viewModel.uiState.value

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        db = AppDatabase.createInMemory(ApplicationProvider.getApplicationContext<Context>())
        viewModel = BrowserViewModel(
            tabRepository = TabRepositoryImpl(db.tabDao(), testDispatcher),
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

    /** A tab of the user's own, then a window over it. Returns both ids. */
    private fun TestScope.openOverOwnTab(url: String = "https://link.example.com/", fromShortcut: Boolean = false): Pair<String, String> {
        advanceUntilIdle()
        send(BrowserUiEvent.OpenNewTab("https://mine.example.org/"))
        val own = state.activeTabId!!
        send(OpenSimpleWindow(url, url.takeIf { fromShortcut }))
        return own to state.activeTabId!!
    }

    @Test
    fun aShortcutShowsThePictureOfItsLastOpen() = runTest(testDispatcher) {
        advanceUntilIdle()
        val url = "https://pictured.example.com/"
        val picture = SiteSnapshots.file(url, state.activeWorkspaceId)!!
        picture.parentFile!!.mkdirs()
        picture.writeBytes(byteArrayOf(1))
        File(picture.path + ".color").writeText("-16777216")

        send(OpenSimpleWindow(url, shortcutUrl = url))
        assertThat(state.activeTab?.snapshotPath).isEqualTo(picture.absolutePath)
        assertThat(state.activeTab?.topThemeColor).isEqualTo(-16777216)

        // Another app's link is not the shortcut, even at its address.
        send(CloseSimpleWindow)
        send(OpenSimpleWindow(url))
        assertThat(state.activeTab?.snapshotPath).isNull()

        SiteSnapshots.deleteAll()
        assertThat(picture.exists()).isFalse()
    }

    @Test
    fun aWindowHidesTheDockAndHasItsBar() = runTest(testDispatcher) {
        openOverOwnTab()

        assertThat(state.isSimpleWindow).isTrue()
        assertThat(state.isDockShown()).isFalse()
        assertThat(state.pageChrome().top).isEqualTo(SimpleBarHeight)
        val suggestion = DomainGroupSuggestion(state.activeWorkspaceId, "example.com", "Example", listOf(state.activeTabId!!))
        assertThat(state.copy(domainGroupSuggestion = suggestion).shouldShowDomainGroupChip(isBottomBarVisible = true)).isFalse()

        send(BrowserUiEvent.SetBottomBarVisibility(false))

        assertThat(state.pageChrome().top).isEqualTo(SimpleBarSlimHeight)
    }

    @Test
    fun closingTheWindowShowsTheTabFromBeforeAndReturnsToTheCaller() = runTest(testDispatcher) {
        val (own, window) = openOverOwnTab()
        val commands = collectCommands()

        send(CloseSimpleWindow)

        assertThat(commands).contains(NavigationCommand.ReturnToCallerApp)
        assertThat(state.activeTabId).isEqualTo(own)
        assertThat(state.tabs.map { it.id }).doesNotContain(window)
        assertThat(state.recentlyClosedTab).isNull()
        assertThat(state.isSimpleWindow).isFalse()
    }

    @Test
    fun backAtTheStartOfTheWindowClosesIt() = runTest(testDispatcher) {
        val (own, window) = openOverOwnTab()
        val commands = collectCommands()

        send(BrowserUiEvent.HandleBackPress)

        assertThat(commands).contains(NavigationCommand.ReturnToCallerApp)
        assertThat(state.activeTabId).isEqualTo(own)
        assertThat(state.tabs.map { it.id }).doesNotContain(window)
    }

    @Test
    fun aWindowNeverTakesOrClosesATabOpenAtTheSameAddress() = runTest(testDispatcher) {
        val (own, window) = openOverOwnTab("https://mine.example.org/")

        assertThat(window).isNotEqualTo(own)

        send(CloseSimpleWindow)

        assertThat(state.activeTabId).isEqualTo(own)
        assertThat(state.tabs.map { it.id }).contains(own)
    }

    @Test
    fun aWindowOpensWithoutTheNoticesTheBrowserHadLeft() = runTest(testDispatcher) {
        advanceUntilIdle()
        send(BrowserUiEvent.OpenNewTab("https://mine.example.org/"))
        send(BrowserUiEvent.OpenNewTab("https://link.example.com/", openedByExternalApp = true))
        send(BrowserUiEvent.HandleBackPress)
        assertThat(state.showUndoTabCloseSnackbar).isTrue()

        viewModel.onEvent(OpenSimpleWindow("https://site.example.net/", shortcutUrl = "https://site.example.net/"))

        assertThat(state.showUndoTabCloseSnackbar).isFalse()
        assertThat(state.recentlyClosedTab).isNull()
    }

    @Test
    fun openInTheBrowserKeepsThePageAsAnOrdinaryTab() = runTest(testDispatcher) {
        val (_, window) = openOverOwnTab()

        send(KeepSimpleWindowAsTab)

        assertThat(state.activeTabId).isEqualTo(window)
        assertThat(state.isSimpleWindow).isFalse()
        assertThat(state.isDockShown()).isTrue()
        assertThat(state.externalAppTabIds).doesNotContain(window)
    }

    @Test
    fun aPlainLinkLeavesTheWindowsPageInTheDock() = runTest(testDispatcher) {
        val (_, window) = openOverOwnTab()

        send(BrowserUiEvent.OpenNewTab("https://plain.example.net/", openedByExternalApp = true))

        assertThat(state.isSimpleWindow).isFalse()
        assertThat(state.tabs.map { it.id }).contains(window)
    }

    @Test
    fun aSecondWindowReplacesTheFirstAndReturnsToTheSameTab() = runTest(testDispatcher) {
        val (own, first) = openOverOwnTab()

        send(OpenSimpleWindow("https://other.example.net/"))

        assertThat(state.tabs.map { it.id }).doesNotContain(first)
        assertThat(state.simpleWindows.keys).containsExactly(state.activeTabId)
        assertThat(state.simpleWindow?.returnTabId).isEqualTo(own)
        assertThat(state.recentlyClosedTab).isNull()
    }

    @Test
    fun theSameShortcutTappedAgainKeepsItsWindow() = runTest(testDispatcher) {
        val (_, window) = openOverOwnTab("https://site.example.com/", fromShortcut = true)

        send(OpenSimpleWindow("https://site.example.com/", shortcutUrl = "https://site.example.com/"))

        assertThat(state.activeTabId).isEqualTo(window)
    }

    @Test
    fun aShortcutHasNoBarOnItsOwnSiteOnly() = runTest(testDispatcher) {
        openOverOwnTab("https://app.example.com/", fromShortcut = true)

        assertThat(state.hasSimpleBar).isFalse()
        assertThat(state.pageChrome().top.value).isEqualTo(0f)
        assertThat(state.copy(currentUrl = "https://docs.example.com/x").hasSimpleBar).isFalse()
        assertThat(state.copy(currentUrl = "https://elsewhere.net/").hasSimpleBar).isTrue()
    }

    @Test
    fun aCleartextLinkAsksFirstWithNothingOfTheBrowserOnScreen() = runTest(testDispatcher) {
        advanceUntilIdle()
        send(OpenSimpleWindow("http://plain.example.net/"))

        assertThat(state.isSimpleWindow).isTrue()
        assertThat(state.insecureHttpPrompt).isNotNull()

        send(BrowserUiEvent.ConfirmInsecureHttpNavigation)

        assertThat(state.simpleWindow?.url).isEqualTo("http://plain.example.net/")
        assertThat(state.isSimpleWindowOpening).isFalse()
    }

    @Test
    fun goingBackFromTheCleartextCardLeavesNoWindow() = runTest(testDispatcher) {
        advanceUntilIdle()
        val commands = collectCommands()
        send(OpenSimpleWindow("http://plain.example.net/"))

        send(BrowserUiEvent.DismissInsecureHttpWarning)

        assertThat(commands).contains(NavigationCommand.ReturnToCallerApp)
        assertThat(state.isSimpleWindow).isFalse()
    }
}
