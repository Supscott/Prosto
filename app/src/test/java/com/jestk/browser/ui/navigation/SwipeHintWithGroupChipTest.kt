package com.jestk.browser.ui.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.jestk.browser.R
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DomainGroupSuggestion
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** When the swipe hint over the dock shows: it shares its place with the group chip (PRO-483, PRO-492). */
@RunWith(RobolectricTestRunner::class)
class SwipeHintWithGroupChipTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val home = BrowserUiState(
        tabs = listOf(Tab(id = "1", url = "https://youtube.com", title = "YouTube", isActive = true)),
        activeTabId = "1",
        activeOverlay = OverlayType.HOME,
        settings = BrowserSettings(isLoaded = true),
    )

    private val suggestion = DomainGroupSuggestion(
        workspaceId = Workspace.DEFAULT_PERSONAL_ID,
        domain = "youtube.com",
        folderTitle = "Youtube",
        tabIds = listOf("1", "2", "3"),
    )

    private fun hint(state: BrowserUiState) = composeRule.run {
        setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) { UnifiedBottomBar(uiState = state, onEvent = {}) }
        }
        onNodeWithText(RuntimeEnvironment.getApplication().getString(R.string.dock_swipe_up_hint))
    }

    @Test
    fun hintIsShownOnHome() {
        hint(home).assertIsDisplayed()
    }

    @Test
    fun hintGivesWayToTheGroupChip() {
        hint(home.copy(domainGroupSuggestion = suggestion)).assertDoesNotExist()
    }

    @Test
    fun hintStaysAfterOneSwipe() {
        hint(home.copy(settings = BrowserSettings(isLoaded = true, dockSwipeCount = 1))).assertIsDisplayed()
    }

    @Test
    fun hintIsGoneOnceTheSwipeIsLearned() {
        hint(home.copy(settings = BrowserSettings(isLoaded = true, dockSwipeCount = 2))).assertDoesNotExist()
    }

    @Test
    fun hintWaitsForTheStoredSettings() {
        hint(home.copy(settings = BrowserSettings())).assertDoesNotExist()
    }
}
