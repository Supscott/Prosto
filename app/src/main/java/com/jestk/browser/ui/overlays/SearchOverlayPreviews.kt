package com.jestk.browser.ui.overlays

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState

private val previewHistory =
    listOf(
        HistoryItem(id = 1, title = "Kotlin Coroutines guide", url = "https://duckduckgo.com/?q=kotlin+coroutines"),
        HistoryItem(id = 2, title = "Android Compose layouts", url = "https://duckduckgo.com/?q=compose+layouts"),
        HistoryItem(id = 3, title = "Android Developer Documentation", url = "https://developer.android.com"),
    )

private val previewState =
    BrowserUiState(
        searchHistorySuggestions = previewHistory,
        favorites =
            listOf(
                FavoriteItem(id = 1, title = "Google", url = "https://google.com"),
                FavoriteItem(id = 2, title = "GitHub", url = "https://github.com"),
                FavoriteItem(id = 3, title = "Reddit", url = "https://reddit.com"),
                FavoriteItem(id = 4, title = "Wikipedia", url = "https://wikipedia.org"),
            ),
        settings = BrowserSettings(searchEngine = SearchEngine.DUCKDUCKGO),
    )

@Preview(name = "SearchOverlay Light", widthDp = 412, heightDp = 892)
@Composable
fun SearchOverlayLightPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
        SearchOverlay(uiState = previewState, onEvent = {})
    }
}

@Preview(name = "SearchOverlay Dark", widthDp = 412, heightDp = 892)
@Composable
fun SearchOverlayDarkPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
        SearchOverlay(uiState = previewState, onEvent = {})
    }
}

@Preview(name = "SearchOverlay Expanded Dark", widthDp = 412, heightDp = 892)
@Composable
fun SearchOverlayExpandedDarkPreview() {
    JestkBrowserTheme(themeMode = ThemeMode.DARK) {
        SearchOverlay(uiState = previewState.copy(isSearchHistoryExpanded = true), onEvent = {})
    }
}
