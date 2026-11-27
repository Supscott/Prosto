package com.jestk.browser.ui.overlays

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/**
 * Pins the drag ghost to the finger (PRO-206): the picked-up card keeps the offset at which it was
 * grabbed, for a card away from the grid origin and after the grid has scrolled.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabOverviewGridGhostPositionTest {
    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun tabs(count: Int) =
        (1..count).map { Tab(id = "t$it", url = "https://site$it.com", title = "Tab $it") }

    private fun setGrid(count: Int) {
        composeTestRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                TabOverviewGrid(
                    uiState = BrowserUiState(tabs = tabs(count), activeTabId = "t1"),
                    onEvent = {},
                )
            }
        }
        composeTestRule.waitForIdle()
    }

    /** Holds a drag on [tabId] at [grabFraction] of the card; returns the ghost centre and where it should be. */
    private fun dragGhostCentreAndExpected(
        tabId: String,
        grabFraction: Offset,
        moveBy: Offset,
    ): Pair<Offset, Offset> {
        val gridNode = composeTestRule.onNodeWithTag("overview_grid")
        val gridBounds = gridNode.fetchSemanticsNode().boundsInRoot
        val card = composeTestRule.onNodeWithTag("tab_card_$tabId", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val grab = card.topLeft + Offset(card.width * grabFraction.x, card.height * grabFraction.y) - gridBounds.topLeft
        val finger = grab + moveBy

        gridNode.performTouchInput { down(grab) }
        composeTestRule.mainClock.advanceTimeBy(700)
        gridNode.performTouchInput { moveTo(grab + Offset(12f, 0f)) }
        composeTestRule.mainClock.advanceTimeBy(32)
        gridNode.performTouchInput { moveTo(finger) }
        composeTestRule.mainClock.advanceTimeBy(100)

        val ghost = composeTestRule.onNodeWithTag("drag_proxy", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val expectedCentre = card.center - (grab + gridBounds.topLeft) + (finger + gridBounds.topLeft)
        gridNode.performTouchInput { up() }
        composeTestRule.waitForIdle()
        return ghost.center to expectedCentre
    }

    @Test
    fun ghost_secondColumnSecondRow_keepsGrabOffsetFromFinger() {
        setGrid(count = 6)

        val (ghostCentre, expectedCentre) =
            dragGhostCentreAndExpected("t5", grabFraction = Offset(0.5f, 0.5f), moveBy = Offset(0f, 40f))

        assertThat(ghostCentre.x).isWithin(2f).of(expectedCentre.x)
        assertThat(ghostCentre.y).isWithin(2f).of(expectedCentre.y)
    }

    @Test
    fun ghost_offCentreGrab_keepsGrabOffsetFromFinger() {
        setGrid(count = 6)

        val (ghostCentre, expectedCentre) =
            dragGhostCentreAndExpected("t5", grabFraction = Offset(0.25f, 0.7f), moveBy = Offset(0f, 40f))

        assertThat(ghostCentre.x).isWithin(2f).of(expectedCentre.x)
        assertThat(ghostCentre.y).isWithin(2f).of(expectedCentre.y)
    }

    @Test
    fun ghost_afterGridScroll_keepsGrabOffsetFromFinger() {
        setGrid(count = 30)
        composeTestRule.onNodeWithTag("overview_grid").performScrollToIndex(12)
        composeTestRule.waitForIdle()

        val (ghostCentre, expectedCentre) =
            dragGhostCentreAndExpected("t16", grabFraction = Offset(0.5f, 0.5f), moveBy = Offset(0f, 40f))

        assertThat(ghostCentre.x).isWithin(2f).of(expectedCentre.x)
        assertThat(ghostCentre.y).isWithin(2f).of(expectedCentre.y)
    }
}
