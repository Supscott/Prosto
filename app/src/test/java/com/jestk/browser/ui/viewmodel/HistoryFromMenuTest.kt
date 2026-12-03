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
import com.jestk.browser.domain.model.OverlayType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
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

/** "History" in the menu opens the full list, and Back leaves it in one step (PRO-323). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HistoryFromMenuTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val dispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var history: HistoryRepositoryImpl

    @Before
    fun setup() {
        Dispatchers.setMain(dispatcher)
        db = AppDatabase.createInMemory(ApplicationProvider.getApplicationContext<Context>())
        history = HistoryRepositoryImpl(db.historyDao(), dispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
        db.close()
    }

    private fun viewModel() =
        BrowserViewModel(
            tabRepository = TabRepositoryImpl(db.tabDao(), dispatcher),
            historyRepository = history,
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), dispatcher),
            settingsRepository = SettingsRepositoryImpl(db.settingDao(), dispatcher),
            ioDispatcher = dispatcher,
        )

    @Test
    fun openHistory_showsTheWholeListUnfiltered_andBackClosesIt() =
        runTest(dispatcher) {
            for (i in 1..15) history.recordVisit("https://site$i.com", "Site $i")
            val viewModel = viewModel()
            advanceUntilIdle()

            viewModel.onEvent(OpenHistory)
            advanceUntilIdle()
            val opened = viewModel.uiState.value
            assertThat(opened.activeOverlay).isEqualTo(OverlayType.SEARCH)
            assertThat(opened.searchQuery).isEmpty()
            assertThat(opened.isSearchHistoryExpanded).isTrue()
            assertThat(opened.searchHistorySuggestions).hasSize(15)

            viewModel.onEvent(BrowserUiEvent.HandleBackPress)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.activeOverlay).isEqualTo(OverlayType.NONE)
            assertThat(viewModel.uiState.value.isSearchHistoryExpanded).isFalse()
        }

    @Test
    fun expandingTheCardAfterwards_collapsesOnBackAsBefore() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            advanceUntilIdle()
            viewModel.onEvent(OpenHistory)
            viewModel.onEvent(BrowserUiEvent.HandleBackPress)
            viewModel.onEvent(BrowserUiEvent.OpenSearch(prefilledUrl = null))
            viewModel.onEvent(BrowserUiEvent.ToggleSearchHistoryExpanded)
            advanceUntilIdle()

            viewModel.onEvent(BrowserUiEvent.HandleBackPress)
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.activeOverlay).isEqualTo(OverlayType.SEARCH)
            assertThat(viewModel.uiState.value.isSearchHistoryExpanded).isFalse()
        }
}
