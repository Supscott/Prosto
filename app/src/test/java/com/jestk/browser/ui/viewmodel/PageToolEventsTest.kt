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
import com.jestk.browser.ui.app.isDockShown
import com.jestk.browser.ui.app.isFindBarShown
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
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
import org.robolectric.RobolectricTestRunner

/** "Find in page" and "Add to Home screen" of the tab menu. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PageToolEventsTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var viewModel: BrowserViewModel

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

    private val state get() = viewModel.uiState.value

    @Test
    fun findInPage_bringsItsTabToTheFrontAndHidesTheDockUntilClosed() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            viewModel.onEvent(BrowserUiEvent.LoadUrl("https://kotlinlang.org"))
            advanceUntilIdle()
            val searched = state.activeTabId!!
            viewModel.onEvent(BrowserUiEvent.OpenNewTab("https://example.com"))
            advanceUntilIdle()

            viewModel.onEvent(OpenFindInPage(searched))
            advanceUntilIdle()

            assertThat(state.activeTabId).isEqualTo(searched)
            assertThat(state.isFindBarShown()).isTrue()
            assertThat(state.isDockShown(isImeVisible = false)).isFalse()

            viewModel.onEvent(CloseFindInPage)

            assertThat(state.findInPageTabId).isNull()
            assertThat(state.isDockShown(isImeVisible = false)).isTrue()
        }

    @Test
    fun addToHomeScreen_asksForAShortcutToWebPagesOnly() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            val commands = mutableListOf<NavigationCommand>()
            backgroundScope.launch { viewModel.navigationCommands.collect { commands += it } }

            viewModel.onEvent(AddToHomeScreen(state.activeTabId!!))
            runCurrent()
            assertThat(commands.filterIsInstance<NavigationCommand.PinShortcut>()).isEmpty()

            viewModel.onEvent(BrowserUiEvent.LoadUrl("https://kotlinlang.org"))
            advanceUntilIdle()
            viewModel.onEvent(AddToHomeScreen(state.activeTabId!!))
            runCurrent()

            assertThat(commands.filterIsInstance<NavigationCommand.PinShortcut>().map { it.url })
                .containsExactly("https://kotlinlang.org")
        }
}
