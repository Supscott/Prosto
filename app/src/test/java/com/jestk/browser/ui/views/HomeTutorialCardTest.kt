package com.jestk.browser.ui.views

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class HomeTutorialCardTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private fun show(
        state: BrowserUiState,
        events: MutableList<BrowserUiEvent> = mutableListOf(),
    ) {
        composeRule.setContent {
            JestkBrowserTheme {
                HomeScreen(uiState = state, onEvent = { events.add(it) })
            }
        }
    }

    @Test
    fun freshInstall_showsTutorialCard() {
        val events = mutableListOf<BrowserUiEvent>()
        show(BrowserUiState(isDefaultBrowser = false), events)

        composeRule.onNodeWithTag("tutorial_card").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.home_tutorial_card_action)).performClick()
        assertThat(events.last()).isEqualTo(HomeUiEvent.OpenTutorial)

        composeRule.onNodeWithContentDescription(context.getString(R.string.dismiss)).performClick()
        assertThat(events.last()).isEqualTo(HomeUiEvent.DismissTutorialCard)
    }

    @Test
    fun completedTutorial_hidesCard() {
        show(BrowserUiState(settings = BrowserSettings(isTutorialCompleted = true)))

        composeRule.onNodeWithTag("tutorial_card").assertDoesNotExist()
    }

    private val quiet = BrowserUiState(isFeedbackCardVisible = false, settings = BrowserSettings(isTutorialCompleted = true))

    @Test
    fun blocker_isHiddenWhileStatsAreZero() {
        show(quiet)

        composeRule.onNodeWithTag("home_blocker").assertDoesNotExist()
        composeRule.onNodeWithTag("home_head_line").assertDoesNotExist()
    }

    @Test
    fun blocker_hasTheSceneOnceThereAreBlockedRequests() {
        show(quiet.copy(blockedAdsCount = 12L))

        composeRule.onNodeWithTag("home_blocker").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.home_stage_blocked)).assertIsDisplayed()
    }

    @Test
    fun blocker_isALineWhileAnEventHasTheScene() {
        show(BrowserUiState(blockedAdsCount = 1300L, blockedTrackersCount = 357L))

        composeRule.onNodeWithTag("tutorial_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_blocker").assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.home_stats_line, "1.3k", "357")).assertIsDisplayed()
    }

    @Test
    fun searchField_opensSearchOverlayInTheCurrentTab() {
        val events = mutableListOf<BrowserUiEvent>()
        show(BrowserUiState(), events)

        composeRule.onNodeWithTag("home_search_field").assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.search_with_engine, BrowserSettings().searchEngine.displayName)).assertIsDisplayed()
        composeRule.onNodeWithTag("home_search_field").performClick()

        assertThat(events.last()).isEqualTo(BrowserUiEvent.OpenSearch(prefilledUrl = null, openInNewTab = false))
    }

    @Test
    fun searchField_staysHiddenWhenDisabledInSettings() {
        show(BrowserUiState(settings = BrowserSettings(isHomeSearchFieldEnabled = false)))

        composeRule.onNodeWithTag("home_search_field").assertDoesNotExist()
    }

    @Test
    fun blocker_staysHiddenWhenDisabledInSettings() {
        show(quiet.copy(blockedAdsCount = 12L, settings = quiet.settings.copy(isHomePrivacyCardEnabled = false)))

        composeRule.onNodeWithTag("home_blocker").assertDoesNotExist()
        composeRule.onNodeWithTag("home_head_line").assertDoesNotExist()
    }
}
