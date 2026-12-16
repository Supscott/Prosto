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
import com.jestk.browser.domain.model.ExternalAppPrompt
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.HintSettings
import com.jestk.browser.ui.viewmodel.ExcludeOpenInAppSite
import com.jestk.browser.ui.viewmodel.ExternalAppDismissReason
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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

/** The "Open in app" banner and its question under the Hints switches, and their storage (PRO-494). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class HintOpenInAppTest {
    @get:Rule
    val instantTaskExecutorRule = InstantTaskExecutorRule()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var db: AppDatabase
    private lateinit var settingsRepo: SettingsRepositoryImpl
    private lateinit var viewModel: BrowserViewModel

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = AppDatabase.createInMemory(context)
        settingsRepo = SettingsRepositoryImpl(db.settingDao(), testDispatcher)
        viewModel = BrowserViewModel(
            tabRepository = TabRepositoryImpl(db.tabDao(), testDispatcher),
            historyRepository = HistoryRepositoryImpl(db.historyDao(), testDispatcher),
            favoriteRepository = FavoriteRepositoryImpl(db.favoriteDao(), testDispatcher),
            settingsRepository = settingsRepo,
            ioDispatcher = testDispatcher,
        )
    }

    @After
    fun teardown() {
        Dispatchers.resetMain()
        db.close()
    }

    private val state get() = viewModel.uiState.value

    private fun prompt(tabId: String, confirm: Boolean = false) =
        ExternalAppPrompt(
            tabId = tabId,
            appName = "Reddit",
            intentUri = "intent://r/android#Intent;scheme=https;package=com.reddit.frontpage;end",
            domain = "reddit.com",
            requiresConfirmation = confirm,
        )

    private fun TestScope.activeTab(): String {
        advanceUntilIdle()
        viewModel.onEvent(BrowserUiEvent.OpenNewTab("https://example.com"))
        advanceUntilIdle()
        return state.activeTabId!!
    }

    private fun offer(tabId: String, confirm: Boolean = false) =
        viewModel.onEvent(BrowserUiEvent.OnExternalAppOffered(tabId, prompt(tabId, confirm), confirm))

    private fun set(hints: HintSettings) = viewModel.onEvent(SetHintSettings(hints))

    private fun swipeAway(times: Int) = repeat(times) { viewModel.onEvent(RecordOpenInAppDismissal("reddit.com")) }

    @Test
    fun banner_hiddenByTheMaster() =
        runTest(testDispatcher) {
            val tabId = activeTab()
            set(HintSettings(isEnabled = false))

            offer(tabId)

            assertThat(state.externalAppPrompt).isNull()
        }

    @Test
    fun banner_keptWithEverySeparateSwitchOff() =
        runTest(testDispatcher) {
            val tabId = activeTab()
            set(HintSettings(off = Hint.entries.toSet() - Hint.OPEN_IN_APP))

            offer(tabId)

            assertThat(state.externalAppPrompt).isNotNull()
        }

    @Test
    fun confirmationTheUserAskedFor_isNeverHidden() =
        runTest(testDispatcher) {
            val tabId = activeTab()
            set(HintSettings(isEnabled = false))

            offer(tabId, confirm = true)
            assertThat(state.externalAppPrompt?.requiresConfirmation).isTrue()

            set(HintSettings(isEnabled = false, off = setOf(Hint.DOCK_SWIPE)))
            assertThat(state.externalAppPrompt).isNotNull()
        }

    @Test
    fun tappedStoreLink_isStillAnswered() =
        runTest(testDispatcher) {
            val tabId = activeTab()
            set(HintSettings(isEnabled = false))
            val store = prompt(tabId).copy(intentUri = "market://details?id=com.reddit.frontpage")

            viewModel.onEvent(BrowserUiEvent.OnExternalAppOffered(tabId, store, userInitiated = true))

            assertThat(state.externalAppPrompt).isNotNull()
        }

    @Test
    fun tappedStoreLink_isAnsweredAfterSwipeAwaysAndExclusion() =
        runTest(testDispatcher) {
            val tabId = activeTab()
            val store = prompt(tabId).copy(intentUri = "market://details?id=com.reddit.frontpage")
            val tap = BrowserUiEvent.OnExternalAppOffered(tabId, store, userInitiated = true)
            val swipeBannerAway = BrowserUiEvent.DismissExternalAppPrompt(ExternalAppDismissReason.EXPLICIT)
            swipeAway(3)

            viewModel.onEvent(tap)
            assertThat(state.externalAppPrompt).isNotNull()

            viewModel.onEvent(swipeBannerAway)
            viewModel.onEvent(tap)
            assertThat(state.externalAppPrompt).isNotNull()

            viewModel.onEvent(swipeBannerAway)
            viewModel.onEvent(ExcludeOpenInAppSite("reddit.com"))
            viewModel.onEvent(tap)
            assertThat(state.externalAppPrompt).isNotNull()
        }

    @Test
    fun question_hiddenByItsSwitch_leavesTheBanner() =
        runTest(testDispatcher) {
            val tabId = activeTab()
            swipeAway(3)
            set(HintSettings().with(Hint.OPEN_IN_APP_QUESTION, false))

            offer(tabId)

            assertThat(state.openInAppExclusionPrompt).isNull()
            assertThat(state.externalAppPrompt).isNotNull()
        }

    @Test
    fun question_hiddenByTheMasterWithTheBanner() =
        runTest(testDispatcher) {
            val tabId = activeTab()
            swipeAway(3)
            set(HintSettings(isEnabled = false))

            offer(tabId)

            assertThat(state.openInAppExclusionPrompt).isNull()
            assertThat(state.externalAppPrompt).isNull()
        }

    @Test
    fun switchingOff_takesDownWhatIsAlreadyUp() =
        runTest(testDispatcher) {
            val tabId = activeTab()
            offer(tabId)
            assertThat(state.externalAppPrompt).isNotNull()

            set(HintSettings(isEnabled = false))
            assertThat(state.externalAppPrompt).isNull()

            set(HintSettings())
            swipeAway(3)
            offer(tabId)
            assertThat(state.openInAppExclusionPrompt).isNotNull()

            set(HintSettings().with(Hint.OPEN_IN_APP_QUESTION, false))
            assertThat(state.openInAppExclusionPrompt).isNull()
        }

    @Test
    fun theSwitchesAreStored_andTheMasterKeepsTheSeparateValues() =
        runTest(testDispatcher) {
            advanceUntilIdle()
            val chosen = HintSettings().with(Hint.FEEDBACK_CARD, false).with(Hint.DOCK_SWIPE, false)
            set(chosen)
            set(chosen.copy(isEnabled = false))
            advanceUntilIdle()

            val stored = settingsRepo.getCurrentSettings().hints
            assertThat(stored).isEqualTo(HintSettings(isEnabled = false, off = chosen.off))
            assertThat(stored.copy(isEnabled = true)).isEqualTo(chosen)
        }

    @Test
    fun withoutStoredValues_everyHintIsOn() =
        runTest(testDispatcher) {
            val stored = settingsRepo.getCurrentSettings().hints

            assertThat(Hint.entries.all { stored.isShown(it) }).isTrue()
        }
}
