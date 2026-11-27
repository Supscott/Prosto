package com.jestk.browser.ui.overlays

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState

@Preview(name = "TabOverviewGrid Light", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun TabOverviewGridLightPreview() {
    TabOverviewGridPreviewSample(ThemeMode.LIGHT)
}

@Preview(name = "TabOverviewGrid Dark", showBackground = true, widthDp = 412, heightDp = 800)
@Composable
fun TabOverviewGridDarkPreview() {
    TabOverviewGridPreviewSample(ThemeMode.DARK)
}

@Composable
private fun TabOverviewGridPreviewSample(themeMode: ThemeMode) {
    JestkBrowserTheme(themeMode = themeMode) {
        TabOverviewGrid(
            uiState =
                BrowserUiState(
                    tabs =
                        listOf(
                            Tab(id = "1", url = "https://kotlinlang.org", title = "Kotlin Programming", isActive = true),
                            Tab(id = "2", url = "https://developer.android.com", title = "Android Developers", isActive = false),
                            Tab(id = "3", url = "https://github.com", title = "GitHub", isActive = false, folderId = "f1"),
                            Tab(id = "4", url = "https://duckduckgo.com", title = "DuckDuckGo", isActive = false, folderId = "f1"),
                        ),
                    folders = listOf(TabFolder(id = "f1", title = "Dev", color = 0xFF8B5CF6.toInt())),
                    activeTabId = "1",
                ),
            onEvent = {},
        )
    }
}
