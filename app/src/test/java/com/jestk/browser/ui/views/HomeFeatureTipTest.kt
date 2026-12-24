package com.jestk.browser.ui.views

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.FeatureTip
import com.jestk.browser.domain.model.FeatureTips
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.HintSettings
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.screens.SettingsTarget
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.FeatureTipEvent
import com.jestk.browser.ui.viewmodel.OpenSettingsAt
import com.jestk.browser.ui.viewmodel.SetHintSettings
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class HomeFeatureTipTest {
    @get:Rule
    val rule = createComposeRule()

    private val settings = BrowserSettings(isTutorialCompleted = true, isLoaded = true)
    private var state by mutableStateOf(BrowserUiState(isFeedbackCardVisible = false, settings = settings))
    private val events = mutableListOf<BrowserUiEvent>()

    private fun show() = rule.setContent {
        JestkBrowserTheme(themeMode = ThemeMode.LIGHT) { HomeScreen(uiState = state, onEvent = { events += it }) }
    }

    private fun string(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    /** Home with [tip] next in line. */
    private fun offer(tip: FeatureTip) {
        state = state.copy(settings = settings.copy(featureTips = FeatureTips(done = FeatureTip.entries.takeWhile { it != tip }.toSet())))
    }

    @Test
    fun aNewInstallWithItsTwoWorkspacesIsToldAboutThem() {
        show()

        rule.onNodeWithText(string(R.string.tip_workspaces_title)).assertExists()
    }

    @Test
    fun someoneWhoIsInAnotherWorkspaceIsNotToldAboutThem() {
        state = state.copy(activeWorkspaceId = Workspace.DEFAULT_WORK_ID)
        show()

        rule.onNodeWithText(string(R.string.tip_workspaces_title)).assertDoesNotExist()
    }

    @Test
    fun theLayoutANarrowScreenStartsWithDoesNotHideTheDockTip() {
        offer(FeatureTip.DOCK)
        state = state.copy(settings = state.settings.copy(dockLayout = DockLayout.ADDRESS_TOP))
        show()

        rule.onNodeWithText(string(R.string.tip_dock_title)).assertExists()
    }

    @Test
    fun aTipOnScreenIsNoted() {
        offer(FeatureTip.DOCK)
        show()

        rule.onNodeWithText(string(R.string.tip_dock_title)).assertExists()
        assertThat(events).contains(FeatureTipEvent.Shown(FeatureTip.DOCK, LocalDate.now().toEpochDay()))
    }

    @Test
    fun tryingATipAnswersItAndOpensItsSetting() {
        offer(FeatureTip.DOCK)
        show()

        rule.onNodeWithText(string(R.string.tip_action_try)).performClick()

        assertThat(events).containsAtLeast(FeatureTipEvent.Answered(FeatureTip.DOCK), OpenSettingsAt(SettingsTarget.DOCK)).inOrder()
    }

    @Test
    fun aFeatureOfAPageHasOnlyAnAcknowledgement() {
        offer(FeatureTip.MINI_PLAYER)
        show()

        rule.onNodeWithText(string(R.string.tip_action_try)).assertDoesNotExist()
        rule.onNodeWithText(string(R.string.tip_action_got_it)).performClick()

        assertThat(events).contains(FeatureTipEvent.Answered(FeatureTip.MINI_PLAYER))
    }

    @Test
    fun allTipsCanBeTurnedOff() {
        offer(FeatureTip.DOCK)
        show()

        rule.onNodeWithTag("home_tip_hide_all").performClick()

        val off = HintSettings().with(Hint.FEATURE_TIPS, false)
        assertThat(events).contains(SetHintSettings(off))
        state = state.copy(settings = state.settings.copy(hints = off))
        rule.waitForIdle()
        rule.onNodeWithTag("home_tip_card").assertDoesNotExist()
    }
}
