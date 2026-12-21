package com.jestk.browser.ui.views

import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CertificateError
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** APP-604: Home stays over a tab that has nothing to show yet, and always leaves. */
@RunWith(RobolectricTestRunner::class)
class HeldHomePageTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val cold =
        BrowserUiState(
            tabs = listOf(Tab(id = "home", url = ""), Tab(id = "cold", url = "https://example.com/"), Tab(id = "other", url = "https://example.org/")),
            activeTabId = "cold",
            currentUrl = "https://example.com/",
            awaitingFirstPaintTabIds = setOf("cold", "other"),
        )

    private fun switchFromHome(uiState: BrowserUiState, oldKind: TabSwitchPageKind = TabSwitchPageKind.Home, card: Boolean = false) =
        heldHomeTabId(held = null, oldTabId = "home", oldKind = oldKind, uiState = uiState, isExitCardShown = card)

    /** The next composition of the same tab while Home is held over it. */
    private fun stillHeld(uiState: BrowserUiState) =
        heldHomeTabId(held = "cold", oldTabId = "cold", oldKind = TabSwitchPageKind.WebView, uiState = uiState, isExitCardShown = false)

    @Test
    fun homeIsHeldOverAColdTabFromTheFirstComposition() {
        assertThat(switchFromHome(cold)).isEqualTo("cold")
        assertThat(stillHeld(cold)).isEqualTo("cold")
    }

    @Test
    fun aLiveTabAPageBeforeAndAnExitCardHoldNothing() {
        assertThat(switchFromHome(cold.copy(awaitingFirstPaintTabIds = emptySet()))).isNull()
        assertThat(switchFromHome(cold, oldKind = TabSwitchPageKind.WebView)).isNull()
        assertThat(switchFromHome(cold, oldKind = TabSwitchPageKind.Neutral)).isNull()
        assertThat(switchFromHome(cold, card = true)).isNull()
    }

    @Test
    fun theHoldEndsWithThePaintAnErrorACrashHomeAndAnotherSwitch() {
        val ends =
            mapOf(
                "first paint" to cold.copy(awaitingFirstPaintTabIds = setOf("other")),
                "certificate error" to cold.copy(certificateErrorsByTab = mapOf("cold" to CertificateError("https://example.com/", null))),
                "crash" to cold.copy(crashedTabIds = setOf("cold")),
                "Home again" to cold.copy(activeOverlay = OverlayType.HOME),
                "another cold tab" to cold.copy(activeTabId = "other", currentUrl = "https://example.org/"),
            )

        ends.forEach { (reason, state) -> assertWithMessage(reason).that(stillHeld(state)).isNull() }
    }

    @Test
    fun aHoldThatEndedDoesNotComeBackForTheSameTab() {
        val again = heldHomeTabId(held = null, oldTabId = "cold", oldKind = TabSwitchPageKind.WebView, uiState = cold, isExitCardShown = false)

        assertThat(again).isNull()
    }

    @Test
    fun theSnapshotOfAnotherTabDoesNotEndIt() {
        val state = TabSwitchPageTransitionState().apply { heldHomeTabId = "cold" }

        state.releaseHeldHome("other")
        assertThat(state.isOldPageShown).isTrue()

        state.releaseHeldHome("cold")
        assertThat(state.isOldPageShown).isFalse()
    }

    @Test
    fun aTabThatNeverPaintsLosesHomeAfterTheLimit() {
        composeRule.mainClock.autoAdvance = false
        val state = TabSwitchPageTransitionState().apply { heldHomeTabId = "cold" }
        composeRule.setContent { HeldHomePage(state, rememberGraphicsLayer()) }

        composeRule.mainClock.advanceTimeBy(HELD_HOME_LIMIT_MS - 100)
        composeRule.onNodeWithTag("held_home").assertIsDisplayed()

        composeRule.mainClock.advanceTimeBy(400)
        composeRule.onNodeWithTag("held_home").assertDoesNotExist()
        assertThat(state.heldHomeTabId).isNull()
    }
}
