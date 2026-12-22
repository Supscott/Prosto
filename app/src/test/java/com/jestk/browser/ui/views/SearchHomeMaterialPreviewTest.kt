package com.jestk.browser.ui.views

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.domain.model.InstalledVersion
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.overlays.SearchOverlay
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Search, history and Home (PRO-442): light, dark and font scale 1.3, side by side. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "ru-w1280dp-h900dp-xhdpi")
class SearchHomeMaterialPreviewTest {
    private val favorites =
        listOf("Google", "GitHub", "Reddit", "Wiki", "YouTube", "Habr").mapIndexed { index, title ->
            FavoriteItem(id = index + 1L, title = title, url = "https://${title.lowercase()}.example")
        }

    private val history =
        listOf(
            HistoryItem(id = 1, title = "Kotlin Coroutines guide", url = "https://google.com/search?q=kotlin"),
            HistoryItem(id = 2, title = "Android Compose layouts", url = "https://duckduckgo.com/?q=compose"),
            HistoryItem(id = 3, title = "Очень длинное название страницы, которое не помещается в одну строку", url = "https://habr.com/ru/articles/1"),
        )

    private val search =
        BrowserUiState(
            searchHistorySuggestions = history,
            favorites = favorites.take(4),
            settings = BrowserSettings(searchEngine = SearchEngine.DUCKDUCKGO),
        )

    private val home =
        BrowserUiState(
            workspaces = listOf(Workspace(id = "p", name = "Personal", color = 0xFF6750A4.toInt(), position = 0)),
            activeWorkspaceId = "p",
            blockedAdsCount = 1284,
            blockedTrackersCount = 357,
            favorites = favorites,
            isFeedbackCardVisible = false,
            settings = BrowserSettings(isTutorialCompleted = true),
            frequentSites = listOf("habr.com", "news.ycombinator.com", "4pda.to", "stackoverflow.com"),
        )

    private fun render(
        name: String,
        height: Int = 860,
        content: @Composable (isDark: Boolean) -> Unit,
    ) {
        val file =
            renderComposePreview(name, width = 1260 * 2, height = height * 2) {
                Row(
                    modifier = Modifier.fillMaxSize().background(Color.Gray),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf(false to 1f, true to 1f, false to 1.3f).forEach { (isDark, fontScale) ->
                        val density = LocalDensity.current.density
                        CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                            JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                                Box(Modifier.width(400.dp).height(height.dp)) { content(isDark) }
                            }
                        }
                    }
                }
            }
        assertThat(file.length()).isGreaterThan(0L)
    }

    @Test
    fun searchScreen() = render("m3_search.png") { SearchOverlay(uiState = search, onEvent = {}) }

    @Test
    fun searchEngineMenu() =
        render("m3_search_engine_menu.png") { SearchOverlay(uiState = search, onEvent = {}, initialDropdownOpen = true) }

    @Test
    fun fullHistory() =
        render("m3_history.png") {
            SearchOverlay(uiState = search.copy(isSearchHistoryExpanded = true, isHistoryFromMenu = true), onEvent = {})
        }

    @Test
    fun historyWithoutMatches() =
        render("m3_history_no_matches.png") {
            SearchOverlay(
                uiState = search.copy(isSearchHistoryExpanded = true, searchQuery = "zzz", searchHistorySuggestions = emptyList()),
                onEvent = {},
            )
        }

    @Test
    fun searchWithoutHistory() =
        render("m3_search_empty.png") {
            SearchOverlay(uiState = search.copy(searchHistorySuggestions = emptyList(), favorites = emptyList()), onEvent = {})
        }

    @Test
    fun homeScreen() = render("m3_home.png") { HomeScreen(uiState = home, onEvent = {}) }

    @Test
    fun homeScreenWithRatingCard() =
        render("m3_home_rating.png") {
            HomeScreen(
                uiState =
                    home.copy(
                        settings = BrowserSettings(isTutorialCompleted = true),
                        isFeedbackCardVisible = true,
                        currentUrl = "https://example.com",
                        favorites = favorites + favorites.map { it.copy(id = it.id + 10) },
                    ),
                onEvent = {},
            )
        }

    @Test
    fun homeScreenWithFinishedDownload() =
        render("m3_home_download.png") {
            val file = DownloadItem(id = 7, fileName = "Отчёт за четвёртый квартал 2026 года, окончательный.pdf", totalBytes = 4_404_019)
            HomeScreen(
                uiState = home.copy(downloads = listOf(file), settings = home.settings.copy(homeDownloadId = file.id)),
                onEvent = {},
            )
        }

    @Test
    fun homeScreenAfterAnUpdate() =
        render("m3_home_update.png") {
            HomeScreen(
                uiState =
                    home.copy(
                        installedVersion = InstalledVersion("0.21.0", isUpdate = true),
                        settings = home.settings.copy(isLoaded = true),
                    ),
                onEvent = {},
            )
        }

    @Test
    fun homeScreenDockAtTopOneRow() =
        render("m3_home_dock_top.png") {
            HomeScreen(
                uiState =
                    home.copy(
                        settings = BrowserSettings(isTutorialCompleted = true, dockLayout = DockLayout.DOCK_TOP),
                        favorites = favorites.take(3),
                    ),
                onEvent = {},
            )
        }

    @Test
    fun homeScreenEmpty() = render("m3_home_empty.png") { HomeScreen(uiState = BrowserUiState(), onEvent = {}) }
}
