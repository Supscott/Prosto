package com.jestk.browser.ui.views

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.height
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ru-w412dp-h915dp-xhdpi")
class HomeFavoritesSheetTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun show(favorites: Int, isDark: Boolean = false) {
        val state =
            BrowserUiState(
                blockedAdsCount = 1300,
                blockedTrackersCount = 357,
                isFeedbackCardVisible = false,
                settings = BrowserSettings(isTutorialCompleted = true),
                frequentSites = listOf("habr.com", "news.ycombinator.com", "4pda.to"),
                favorites = (1..favorites).map { FavoriteItem(id = it.toLong(), title = "Site $it", url = "https://site$it.example") },
            )
        composeRule.setContent {
            JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) { HomeScreen(uiState = state, onEvent = {}) }
        }
    }

    private fun sheetHeight() = composeRule.onNodeWithTag("home_favorites_sheet").getUnclippedBoundsInRoot().height

    private fun capture(name: String) = composeRule.capturePreview(name, cropWidthPx = 824, cropHeightPx = 1830)

    @Test
    fun handleRaisesAndLowersTheSheet() {
        show(favorites = 7)
        val rest = sheetHeight()

        composeRule.onNodeWithTag("home_sheet_handle").performClick()
        composeRule.waitForIdle()
        assertThat(sheetHeight()).isGreaterThan(rest)
        // One more row fits without taking the blocker off the scene.
        composeRule.onNodeWithTag("home_blocker").assertIsDisplayed()
        capture("home_sheet_raised_7.png")

        composeRule.onNodeWithTag("home_sheet_handle").performClick()
        composeRule.waitForIdle()
        assertThat(sheetHeight()).isEqualTo(rest)
    }

    @Test
    fun aSwipeOverTheTilesRaisesAndLowersTheSheet() {
        show(favorites = 15, isDark = true)
        val rest = sheetHeight()

        composeRule.onNodeWithTag("home_favorites_sheet").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertThat(sheetHeight()).isGreaterThan(rest)
        composeRule.onNodeWithTag("home_search_field").assertIsDisplayed()
        capture("home_sheet_raised_15.png")

        composeRule.onNodeWithTag("home_favorites_sheet").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        assertThat(sheetHeight()).isEqualTo(rest)
    }

    @Test
    fun backLowersTheRaisedSheet() {
        show(favorites = 7)
        val rest = sheetHeight()
        composeRule.onNodeWithTag("home_sheet_handle").performClick()
        composeRule.waitForIdle()

        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertThat(sheetHeight()).isEqualTo(rest)
    }

    @Test
    fun oneRowHasNoHandle() {
        show(favorites = 3)
        composeRule.onNodeWithTag("home_sheet_handle").assertDoesNotExist()
    }
}
