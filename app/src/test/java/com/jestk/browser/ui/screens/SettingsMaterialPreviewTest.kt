package com.jestk.browser.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Material 3 settings and downloads screens on a phone-sized canvas, in Russian at large fonts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ru-w393dp-h852dp-xhdpi")
class SettingsMaterialPreviewTest {
    private val settingsState = BrowserUiState(activeScreen = ScreenType.SETTINGS, isDefaultBrowser = false)

    @Test
    fun renderSettingsRootLargeFont() = screen("m3_settings_root_ru_1_3.png", null)

    @Test
    fun renderSettingsAppearanceLargeFont() = screen("m3_settings_appearance_ru_1_3.png", SettingsCategory.APPEARANCE)

    @Test
    fun renderSettingsBrowsingLargeFont() = screen("m3_settings_browsing_ru_1_3.png", SettingsCategory.BROWSING)

    @Test
    fun renderSettingsAdvancedLargeFont() = screen("m3_settings_advanced_ru_1_3.png", SettingsCategory.ADVANCED)

    @Test
    fun renderSettingsSearchLargeFont() = screen("m3_settings_search_ru_1_3.png", SettingsCategory.SEARCH)

    @Test
    fun renderSettingsProtectionLargeFont() = screen("m3_settings_protection_ru_1_3.png", SettingsCategory.PROTECTION)

    @Test
    fun renderSettingsAboutLargeFont() = screen("m3_settings_about_ru_1_3.png", SettingsCategory.ABOUT)

    @Test
    fun renderProvidersDialog() {
        val engines = SearchEngine.DEFAULT_ENGINES.take(4)
        listOf(ThemeMode.LIGHT to 1f, ThemeMode.DARK to 1.3f).forEach { (mode, scale) ->
            renderComposePreview(
                "m3_providers_dialog_${mode.name.lowercase()}.png",
                width = 786,
                height = 1300,
                fontScale = scale,
            ) {
                JestkBrowserTheme(themeMode = mode) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0xFF6B6B6B)).padding(28.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        SearchPageProvidersDialogContent(
                            engines = engines,
                            hiddenEngineIds = setOf(engines.last().id),
                            onToggleEngine = { _, _ -> },
                            onDismiss = {},
                        )
                    }
                }
            }
        }
    }

    @Test
    fun renderDownloadsSections() {
        downloads("m3_downloads_light.png", ThemeMode.LIGHT, 1f)
        downloads("m3_downloads_dark_1_3.png", ThemeMode.DARK, 1.3f)
    }

    private fun screen(fileName: String, category: SettingsCategory?) {
        renderComposePreview(fileName, width = 786, height = 1704, fontScale = 1.3f) {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                SettingsScreen(uiState = settingsState, onEvent = {}, initialCategory = category)
            }
        }
    }

    private fun downloads(fileName: String, mode: ThemeMode, scale: Float) {
        val state = BrowserUiState(
            activeScreen = ScreenType.DOWNLOADS,
            downloads = listOf(
                download(1L, "favorite_song.mp3", "audio/mpeg", DownloadStatus.DOWNLOADING, 14_200_000L),
                download(2L, "large_archive.zip", "application/zip", DownloadStatus.PAUSED, 22_000_000L),
                download(3L, "corrupt_file.bin", "application/octet-stream", DownloadStatus.FAILED, 2_000_000L),
                download(4L, "quarterly_financial_report_2026.pdf", "application/pdf", DownloadStatus.COMPLETED),
                download(5L, "sunset_beach_wallpaper.jpg", "image/jpeg", DownloadStatus.COMPLETED),
            ),
        )
        renderComposePreview(fileName, width = 786, height = 1704, fontScale = scale) {
            JestkBrowserTheme(themeMode = mode) {
                DownloadsScreen(uiState = state, onEvent = {})
            }
        }
    }

    private fun download(
        id: Long,
        name: String,
        mime: String,
        status: DownloadStatus,
        done: Long = 45_000_000L,
    ) = DownloadItem(
        id = id,
        fileName = name,
        filePath = "/Download/$name",
        mimeType = mime,
        contentLength = 45_000_000L,
        status = status,
        bytesDownloaded = done,
        totalBytes = 45_000_000L,
        timestamp = 1_790_000_000_000L,
    )
}
