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
import com.jestk.browser.domain.model.InstalledVersion
import com.jestk.browser.domain.repository.FavoriteRepository
import com.jestk.browser.domain.repository.HistoryRepository
import com.jestk.browser.domain.repository.SettingsRepository
import com.jestk.browser.domain.repository.TabRepository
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
import java.io.IOException

/** What was answered on Home's download and update cards stays answered after a restart (APP-598). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HomeCardsSeenTest {

    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var tabRepo: TabRepository
    private lateinit var historyRepo: HistoryRepository
    private lateinit var favoriteRepo: FavoriteRepository
    private lateinit var settingsRepo: SettingsRepository

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = AppDatabase.createInMemory(context)
        tabRepo = TabRepositoryImpl(db.tabDao(), testDispatcher)
        historyRepo = HistoryRepositoryImpl(db.historyDao(), testDispatcher)
        favoriteRepo = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher)
        settingsRepo = SettingsRepositoryImpl(db.settingDao(), testDispatcher)
    }

    @After
    @Throws(IOException::class)
    fun teardown() {
        Dispatchers.resetMain()
        db.close()
    }

    private fun viewModel() = BrowserViewModel(
        tabRepository = tabRepo,
        historyRepository = historyRepo,
        favoriteRepository = favoriteRepo,
        settingsRepository = settingsRepo,
        ioDispatcher = testDispatcher,
        installedVersion = { InstalledVersion("0.21.0", isUpdate = true) },
    )

    @Test
    fun aDismissedDownloadStaysAwayAfterARestart() =
        runTest(testDispatcher) {
            settingsRepo.setHomeDownload(7)
            val first = viewModel()
            advanceUntilIdle()
            assertThat(first.uiState.value.settings.homeDownloadId).isEqualTo(7)

            // Opening another file does not answer this card.
            first.onEvent(HomeUiEvent.DownloadSeen(6))
            advanceUntilIdle()
            assertThat(first.uiState.value.settings.homeDownloadId).isEqualTo(7)

            first.onEvent(HomeUiEvent.DownloadSeen(7))
            advanceUntilIdle()

            val second = viewModel()
            advanceUntilIdle()
            assertThat(second.uiState.value.settings.homeDownloadId).isNull()
        }

    @Test
    fun anAnsweredUpdateStaysAwayAfterARestart() =
        runTest(testDispatcher) {
            val first = viewModel()
            advanceUntilIdle()
            assertThat(first.uiState.value.installedVersion?.name).isEqualTo("0.21.0")
            assertThat(first.uiState.value.settings.seenVersion).isNull()

            first.onEvent(HomeUiEvent.UpdateSeen)
            advanceUntilIdle()

            val second = viewModel()
            advanceUntilIdle()
            assertThat(second.uiState.value.settings.seenVersion).isEqualTo("0.21.0")
        }
}
