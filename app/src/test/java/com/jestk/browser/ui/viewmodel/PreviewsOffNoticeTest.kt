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
import com.jestk.browser.domain.model.DockOptions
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

/** The pill after the previews' off button (PRO-574): not shown for the switch in Settings, gone once they are on again. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class PreviewsOffNoticeTest {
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
    fun onlyTheOffButtonShowsTheNotice_andTurningThePreviewsOnHidesIt() =
        runTest(testDispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()
            val off = DockOptions(showPreviews = false)

            viewModel.onEvent(SetDockOptions(off))
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.isPreviewsOffNoticeShown).isFalse()

            viewModel.onEvent(SetPreviewsOffNotice(true))
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.isPreviewsOffNoticeShown).isTrue()
            assertThat(settingsRepo.getCurrentSettings().dockOptions).isEqualTo(off)

            viewModel.onEvent(SetDockOptions(DockOptions(showPreviews = true)))
            advanceUntilIdle()
            assertThat(viewModel.uiState.value.isPreviewsOffNoticeShown).isFalse()
        }
}
