package com.jestk.browser.ui

import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DomainGroupSuggestion
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.HintSettings
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.app.shouldShowDomainGroupChip
import com.jestk.browser.ui.navigation.UnifiedBottomBar
import com.jestk.browser.ui.overlays.FullscreenVideoLayer
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.views.HomeScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/**
 * What each switch of the Hints settings hides on screen (PRO-494). The banner and the question of
 * "Open in app" are decided in the view model: see HintOpenInAppTest.
 */
@RunWith(RobolectricTestRunner::class)
class HintSwitchesTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val allOn = HintSettings()
    private val masterOff = HintSettings(isEnabled = false)

    private fun only(hint: Hint) = allOn.with(hint, false)

    private fun allBut(hint: Hint) = HintSettings(off = Hint.entries.toSet() - hint)

    private fun string(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    private var hints = allOn

    private fun show(content: @Composable () -> Unit) {
        composeRule.setContent { JestkBrowserTheme(themeMode = ThemeMode.LIGHT) { content() } }
    }

    private val group = DomainGroupSuggestion(
        workspaceId = Workspace.DEFAULT_PERSONAL_ID,
        domain = "youtube.com",
        folderTitle = "Youtube",
        tabIds = listOf("1", "2", "3"),
    )

    private fun home(settings: BrowserSettings) = BrowserUiState(
        tabs = listOf(Tab(id = "1", url = "https://youtube.com", title = "YouTube", isActive = true)),
        activeTabId = "1",
        activeOverlay = OverlayType.HOME,
        isFeedbackCardVisible = true,
        settings = settings,
    )

    private fun showDock(settings: HintSettings, suggestion: DomainGroupSuggestion? = null) = show {
        UnifiedBottomBar(
            uiState = home(BrowserSettings(isLoaded = true, hints = settings)).copy(domainGroupSuggestion = suggestion),
            onEvent = {},
        )
    }

    private fun swipeHint() = composeRule.onNodeWithText(string(R.string.dock_swipe_up_hint))

    @Test
    fun swipeHint_hiddenByItsSwitch() {
        showDock(only(Hint.DOCK_SWIPE))
        swipeHint().assertDoesNotExist()
    }

    @Test
    fun swipeHint_hiddenByTheMaster() {
        showDock(masterOff)
        swipeHint().assertDoesNotExist()
    }

    @Test
    fun swipeHint_keptByItsSwitchWhenTheOthersAreOff() {
        showDock(allBut(Hint.DOCK_SWIPE))
        swipeHint().assertIsDisplayed()
    }

    @Test
    fun swipeHint_doesNotWaitForAHiddenGroupChip() {
        showDock(only(Hint.TAB_GROUP), suggestion = group)
        swipeHint().assertIsDisplayed()
    }

    private fun chipShown(settings: HintSettings) =
        BrowserUiState(domainGroupSuggestion = group, activeTabId = "1", settings = BrowserSettings(hints = settings))
            .shouldShowDomainGroupChip(isBottomBarVisible = true)

    @Test
    fun groupChip_followsItsSwitchAndTheMaster() {
        assertThat(chipShown(allOn)).isTrue()
        assertThat(chipShown(allBut(Hint.TAB_GROUP))).isTrue()
        assertThat(chipShown(only(Hint.TAB_GROUP))).isFalse()
        assertThat(chipShown(masterOff)).isFalse()
    }

    private fun showHome(tutorialCompleted: Boolean = false) = show {
        HomeScreen(uiState = home(BrowserSettings(isTutorialCompleted = tutorialCompleted, hints = hints)), onEvent = {})
    }

    private fun tutorialCard() = composeRule.onNodeWithText(string(R.string.home_tutorial_card_title))

    private fun feedbackCard() = composeRule.onNodeWithText(string(R.string.feedback_card_title))

    @Test
    fun tutorialCard_shownWithAllHintsOnAndHoldsTheFeedbackCardBack() {
        showHome()
        tutorialCard().assertExists()
        feedbackCard().assertDoesNotExist()
    }

    @Test
    fun tutorialCard_hiddenByItsSwitch_leavesTheFeedbackCard() {
        hints = only(Hint.TUTORIAL_CARD)
        showHome()
        tutorialCard().assertDoesNotExist()
        feedbackCard().assertExists()
    }

    @Test
    fun feedbackCard_hiddenByItsSwitch() {
        hints = only(Hint.FEEDBACK_CARD)
        showHome(tutorialCompleted = true)
        feedbackCard().assertDoesNotExist()
    }

    @Test
    fun feedbackCard_keptByItsSwitchWhenTheOthersAreOff() {
        hints = allBut(Hint.FEEDBACK_CARD)
        showHome()
        feedbackCard().assertExists()
        tutorialCard().assertDoesNotExist()
    }

    @Test
    fun homeCards_hiddenByTheMaster() {
        hints = masterOff
        showHome()
        tutorialCard().assertDoesNotExist()
        feedbackCard().assertDoesNotExist()
    }

    private fun showFullscreen(settings: HintSettings) = show {
        FullscreenVideoLayer(
            customView = View(RuntimeEnvironment.getApplication()),
            isFullscreen = true,
            onExitFullscreen = {},
            showExitHint = settings.isShown(Hint.FULLSCREEN_EXIT),
        )
    }

    private fun exitHint() = composeRule.onNodeWithText(string(R.string.full_screen_exit_hint))

    @Test
    fun fullscreenHint_shownWithItsSwitchOn() {
        showFullscreen(allBut(Hint.FULLSCREEN_EXIT))
        exitHint().assertExists()
    }

    @Test
    fun fullscreenHint_hiddenByItsSwitch() {
        showFullscreen(only(Hint.FULLSCREEN_EXIT))
        exitHint().assertDoesNotExist()
    }

    @Test
    fun fullscreenHint_hiddenByTheMaster() {
        showFullscreen(masterOff)
        exitHint().assertDoesNotExist()
    }
}
