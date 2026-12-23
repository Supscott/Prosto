package com.jestk.browser.ui.views

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.festive.FestiveState
import com.jestk.browser.ui.festive.LocalFestiveState
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A landscape phone scrolls Home as one column: it stays under the status bar and takes the theme button along. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w891dp-h411dp-land-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeLandscapeTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val statusBar = 40.dp

    private fun render(sideBar: Dp = 0.dp) {
        val favorites = (1..12).map { FavoriteItem(it.toLong(), "Site $it", "https://site$it.example") }
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                CompositionLocalProvider(
                    LocalHomeBars provides HomeBars(top = statusBar, bottom = 0.dp, right = sideBar),
                    LocalFestiveState provides FestiveState(inSeason = true, enabled = true),
                ) {
                    HomeScreen(uiState = BrowserUiState(favorites = favorites), onEvent = {})
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun scrollDown() {
        composeRule.onRoot().performTouchInput { swipeUp(startY = height * 0.8f, endY = height * 0.3f, durationMillis = 1000) }
        composeRule.waitForIdle()
    }

    @Test
    fun scrolledContent_staysBelowTheStatusBar() {
        render()
        fun title() = composeRule.onNodeWithTag("workspace_title", useUnmergedTree = true).fetchSemanticsNode()
        val statusBarPx = with(composeRule.density) { statusBar.toPx() }
        // Far enough for the title to be half past the status bar.
        val distance = title().positionInRoot.y + title().size.height / 2 - statusBarPx
        composeRule.onNode(hasScrollAction()).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, distance) }
        composeRule.waitForIdle()

        // Bounds are clipped by the scrolling column, so what is above the bar would show here.
        assertThat(title().boundsInRoot.height).isGreaterThan(0f)
        assertThat(title().boundsInRoot.top).isAtLeast(statusBarPx - 1f)
    }

    @Test
    fun nothingLiesUnderASideNavigationBar() {
        val sideBar = 48.dp
        render(sideBar)
        val limit = composeRule.onRoot().fetchSemanticsNode().size.width - with(composeRule.density) { sideBar.toPx() }

        for (tag in listOf("festive_theme_toggle", "home_search_field")) {
            val right = composeRule.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.right
            assertThat(right).isAtMost(limit + 1f)
        }
    }

    @Test
    fun theThemeButton_scrollsAwayWithTheHead() {
        render()
        val before = composeRule.onNodeWithTag("festive_theme_toggle").fetchSemanticsNode().positionInRoot.y

        scrollDown()

        val after = composeRule.onNodeWithTag("festive_theme_toggle").fetchSemanticsNode().positionInRoot.y
        assertThat(after).isLessThan(before - 10f)
    }
}
