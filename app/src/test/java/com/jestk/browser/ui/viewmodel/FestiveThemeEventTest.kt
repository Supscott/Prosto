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
import com.jestk.browser.domain.repository.SettingsRepository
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

/** The home-page snowflake toggle: [SetFestiveThemeEnabled] updates the state and is persisted. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class FestiveThemeEventTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var settingsRepo: SettingsRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        db = AppDatabase.createInMemory(ApplicationProvider.getApplicationContext<Context>())
        settingsRepo = SettingsRepositoryImpl(db.settingDao(), testDispatcher)
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
        db.close()
    }

    private fun createViewModel() =
        BrowserViewModel(
            tabRepository = TabRepositoryImpl(db.tabDao(), testDispatcher),
            historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
            settingsRepository = settingsRepo,
            ioDispatcher = testDispatcher,
        )

    @Test
    fun theme_hasNoChoiceByDefault_andSettingsAreMarkedLoadedAfterTheFirstEmission() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()

            assertThat(viewModel.uiState.value.settings.festiveThemeChoice).isNull()
            assertThat(viewModel.uiState.value.settings.isLoaded).isTrue()
        }

    @Test
    fun setFestiveThemeEnabled_updatesStateAndPersists() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.onEvent(SetFestiveThemeEnabled(true))
            advanceUntilIdle()

            assertThat(viewModel.uiState.value.settings.festiveThemeChoice).isTrue()
            assertThat(settingsRepo.getCurrentSettings().festiveThemeChoice).isTrue()

            // A restarted ViewModel reads the stored switch back.
            val restored = createViewModel()
            advanceUntilIdle()
            assertThat(restored.uiState.value.settings.festiveThemeChoice).isTrue()

            viewModel.onEvent(SetFestiveThemeEnabled(false))
            advanceUntilIdle()
            assertThat(settingsRepo.getCurrentSettings().festiveThemeChoice).isFalse()
        }

    @Test
    fun switchingOffFromTheDefault_isStoredAndSurvivesARestart() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()

            viewModel.onEvent(SetFestiveThemeEnabled(false))
            advanceUntilIdle()
            assertThat(settingsRepo.getCurrentSettings().festiveThemeChoice).isFalse()

            val restored = createViewModel()
            advanceUntilIdle()
            assertThat(restored.uiState.value.settings.festiveThemeChoice).isFalse()
        }
}
