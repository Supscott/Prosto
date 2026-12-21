package com.jestk.browser.ui.views

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeScreenTest {

    @Test
    fun formatStatCount_formatsNumbersCorrectly() {
        assertThat(formatStatCount(-5)).isEqualTo("0")
        assertThat(formatStatCount(0)).isEqualTo("0")
        assertThat(formatStatCount(14)).isEqualTo("14")
        assertThat(formatStatCount(999)).isEqualTo("999")
        assertThat(formatStatCount(1000)).isEqualTo("1k")
        assertThat(formatStatCount(1200)).isEqualTo("1.2k")
        assertThat(formatStatCount(1500)).isEqualTo("1.5k")
        assertThat(formatStatCount(10500)).isEqualTo("10.5k")
        assertThat(formatStatCount(1000000)).isEqualTo("1M")
        assertThat(formatStatCount(2500000)).isEqualTo("2.5M")
    }

    @Test
    fun renderHomeScreen_withProtectionCard_lightMode() {
        val state = BrowserUiState(
            blockedAdsCount = 14L,
            blockedTrackersCount = 1200L,
            favorites = listOf(
                FavoriteItem(1, "Google", "https://google.com"),
                FavoriteItem(2, "GitHub", "https://github.com")
            )
        )

        val outputFile = renderComposePreview("home_screen_light_protection_card.png", width = 440, height = 956) {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(
                    uiState = state,
                    onEvent = {}
                )
            }
        }

        assertThat(outputFile.exists()).isTrue()
        assertThat(outputFile.length()).isGreaterThan(0L)
    }

    @Test
    fun renderHomeScreen_withProtectionCard_darkMode() {
        val state = BrowserUiState(
            blockedAdsCount = 42L,
            blockedTrackersCount = 380L,
            favorites = listOf(
                FavoriteItem(1, "Google", "https://google.com"),
                FavoriteItem(2, "GitHub", "https://github.com")
            )
        )

        val outputFile = renderComposePreview("home_screen_dark_protection_card.png", width = 440, height = 956) {
            JestkBrowserTheme(themeMode = ThemeMode.DARK) {
                HomeScreen(
                    uiState = state,
                    onEvent = {}
                )
            }
        }

        assertThat(outputFile.exists()).isTrue()
        assertThat(outputFile.length()).isGreaterThan(0L)
    }

    @Test
    fun renderHomeScreen_withFeedbackCard_lightMode() {
        renderHomeWithFeedbackCard(ThemeMode.LIGHT, "home_screen_light_feedback_card.png")
    }

    @Test
    fun renderHomeScreen_withFeedbackCard_darkMode() {
        renderHomeWithFeedbackCard(ThemeMode.DARK, "home_screen_dark_feedback_card.png")
    }

    @Test
    fun renderHomeScreen_searchField_largeFont() {
        val outputFile = renderComposePreview("home_screen_search_field_font_1_3.png", width = 440, height = 956, fontScale = 1.3f) {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                HomeScreen(uiState = BrowserUiState(), onEvent = {})
            }
        }

        assertThat(outputFile.exists()).isTrue()
        assertThat(outputFile.length()).isGreaterThan(0L)
    }

    /** Favorites is directly followed by the feedback card once the tutorial is done. */
    private fun renderHomeWithFeedbackCard(themeMode: ThemeMode, fileName: String) {
        val state = BrowserUiState(
            blockedAdsCount = 42L,
            blockedTrackersCount = 380L,
            isFeedbackCardVisible = true,
            settings = BrowserSettings(isTutorialCompleted = true),
            favorites = listOf(
                FavoriteItem(1, "Google", "https://google.com"),
                FavoriteItem(2, "GitHub", "https://github.com"),
                FavoriteItem(3, "Wikipedia", "https://wikipedia.org"),
                FavoriteItem(4, "YouTube", "https://youtube.com"),
            )
        )

        val outputFile = renderComposePreview(fileName, width = 440, height = 956) {
            JestkBrowserTheme(themeMode = themeMode) {
                HomeScreen(uiState = state, onEvent = {})
            }
        }

        assertThat(outputFile.exists()).isTrue()
        assertThat(outputFile.length()).isGreaterThan(0L)
    }
}
