package com.jestk.browser.ui.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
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

    @Test
    fun hintStandsEightDpBelowATopDock() {
        val top = home.copy(settings = BrowserSettings(isLoaded = true, dockLayout = DockLayout.DOCK_TOP))
        assertThat(gapToDock(top) { hintTop, _, _, dockBottom -> hintTop - dockBottom }).isWithin(1f).of(8f)
    }

    @Test
    fun hintStandsEightDpAboveABottomDock() {
        assertThat(gapToDock(home) { _, hintBottom, dockTop, _ -> dockTop - hintBottom }).isWithin(1f).of(8f)
    }

    /** Edges of the hint pill and the dock capsule, in dp. */
    private fun gapToDock(state: BrowserUiState, gap: (Float, Float, Float, Float) -> Float): Float {
        val hint = hint(state).fetchSemanticsNode().boundsInRoot
        val dock = composeRule.onNodeWithTag("dock_bar").fetchSemanticsNode().boundsInRoot
        val density = composeRule.density.density
        return gap(hint.top / density, hint.bottom / density, dock.top / density, dock.bottom / density)
    }
}
