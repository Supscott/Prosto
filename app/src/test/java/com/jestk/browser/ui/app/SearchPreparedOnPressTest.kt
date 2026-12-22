package com.jestk.browser.ui.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.OverlayType
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.overlays.LocalSearchOpenOrigin
import com.jestk.browser.ui.overlays.SearchOpenOrigin
import com.jestk.browser.ui.overlays.rememberWorkspaceSwitcherState
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.views.HomeSearchField
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** APP-588: the search screen composes while the finger is down on the Home field, and nobody can tell until the tap. */
@RunWith(RobolectricTestRunner::class)
class SearchPreparedOnPressTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val origin = SearchOpenOrigin()
    private var uiState by mutableStateOf(BrowserUiState(searchQuery = "an old query"))

    @Before
    fun setUp() {
        composeRule.setContent {
            CompositionLocalProvider(LocalSearchOpenOrigin provides origin) {
                JestkBrowserTheme(ThemeMode.LIGHT) {
                    Box(Modifier.fillMaxSize()) {
                        HomeSearchField(
                            engineName = "DuckDuckGo",
                            onClick = { uiState = uiState.copy(activeOverlay = OverlayType.SEARCH, searchQuery = "") },
                            modifier = Modifier.fillMaxWidth().align(Alignment.Center),
                        )
                        AppOverlays(uiState, onEvent = {}, workspaceSwitcher = rememberWorkspaceSwitcherState())
                    }
                }
            }
        }
    }

    private fun field() = composeRule.onNodeWithTag("home_search_field")

    private fun inputs() = composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes()

    @Test
    fun aPressPreparesTheOverlayUnseen() {
        field().performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(200)

        assertThat(origin.expected).isNotNull()
        // Composed, but not placed: nothing to see, to touch or to read out.
        assertThat(inputs().map { it.layoutInfo.isPlaced }).containsExactly(false)
        field().assertIsDisplayed()
    }

    @Test
    fun aTapShowsThePreparedOverlayWithAnEmptyFocusedField() {
        field().performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(100)
        field().performTouchInput { up() }
        composeRule.waitForIdle()

        val input = composeRule.onNode(hasSetTextAction())
        input.assertIsDisplayed()
        input.assertIsFocused()
        assertThat(input.fetchSemanticsNode().config.toString()).doesNotContain("an old query")
        assertThat(origin.expected).isNull()
    }

    @Test
    fun aFingerThatSlidesAwayLeavesNothingBehind() {
        field().performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(100)
        field().performTouchInput {
            moveBy(Offset(0f, 2_000f))
            up()
        }
        composeRule.waitForIdle()

        assertThat(origin.expected).isNull()
        assertThat(uiState.activeOverlay).isNotEqualTo(OverlayType.SEARCH)
        assertThat(inputs()).isEmpty()
        field().assertIsDisplayed()
    }

    @Test
    fun aLongHoldDropsThePreparedOverlayAndTheTapStillOpensSearch() {
        field().performTouchInput { down(center) }
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.waitForIdle()
        assertThat(origin.expected).isNull()

        field().performTouchInput { up() }
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    @Test
    fun theOverlayClosesAsUsualAfterAPreparedOpening() {
        field().performTouchInput { click() }
        composeRule.waitForIdle()
        composeRule.runOnIdle { uiState = uiState.copy(activeOverlay = OverlayType.NONE) }
        composeRule.waitForIdle()

        assertThat(inputs()).isEmpty()
        assertThat(composeRule.onAllNodes(isRoot()).fetchSemanticsNodes()).hasSize(1)
    }
}
