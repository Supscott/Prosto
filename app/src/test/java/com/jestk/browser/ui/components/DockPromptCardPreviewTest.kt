package com.jestk.browser.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.ThemeMode
import androidx.compose.ui.unit.Dp
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.testing.CoilPreviewRule
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.overlays.AddEditSearchEnginePrompt
import com.jestk.browser.ui.overlays.AddFavoritePrompt
import com.jestk.browser.ui.overlays.ClearHistoryConfirmPrompt
import com.jestk.browser.ui.overlays.DisableBlockingPrompt
import com.jestk.browser.ui.overlays.DownloadConfirmPrompt
import com.jestk.browser.ui.overlays.DuplicateDownloadPrompt
import com.jestk.browser.ui.overlays.InsecureHttpWarningPrompt
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DockPromptCardPreviewTest {
    @get:Rule
    val coil = CoilPreviewRule()

    @Test
    fun renderPromptPreviews() {
        render("dock_prompt_duplicate_light.png", isDark = false, fontScale = 1.0f) {
            DuplicateDownloadPrompt("quarterly-financial-report-final-version-2026-11.pdf", {}, {}, {})
        }
        render("dock_prompt_duplicate_dark.png", isDark = true, fontScale = 1.0f) {
            DuplicateDownloadPrompt("quarterly-financial-report-final-version-2026-11.pdf", {}, {}, {})
        }
        render("dock_prompt_insecure_dark.png", isDark = true, fontScale = 1.0f) {
            InsecureHttpWarningPrompt("http://example.com/login", {}, {})
        }
        render("dock_prompt_duplicate_large_font.png", isDark = false, fontScale = 1.3f) {
            DuplicateDownloadPrompt("quarterly-financial-report-final-version-2026-11.pdf", {}, {}, {})
        }
    }

    @Test
    fun renderDownloadConfirmPreviews() {
        val longName = "quarterly-financial-report-final-version-with-all-appendices-2026-11-22.pdf"
        render("dock_prompt_download_light.png", isDark = false, fontScale = 1.0f) {
            DownloadConfirmPrompt("annual-report.pdf", "4.2 MB", "example.com", {}, {})
        }
        render("dock_prompt_download_dark.png", isDark = true, fontScale = 1.0f) {
            DownloadConfirmPrompt("annual-report.pdf", "4.2 MB", "example.com", {}, {})
        }
        val longHost = "downloads.some-long-host.example.org"
        render("dock_prompt_download_long_name_dark.png", isDark = true, fontScale = 1.15f) {
            DownloadConfirmPrompt(longName, "128.0 MB", longHost, {}, {})
        }
        render("dock_prompt_download_long_name_light.png", isDark = false, fontScale = 1.15f) {
            DownloadConfirmPrompt(longName, "128.0 MB", longHost, {}, {})
        }
        render("dock_prompt_download_unknown_size_light.png", isDark = false, fontScale = 1.0f) {
            DownloadConfirmPrompt("setup.apk", null, "example.com", {}, {})
        }
        render("dock_prompt_download_size_only_light.png", isDark = false, fontScale = 1.0f) {
            DownloadConfirmPrompt("setup.apk", "4.2 MB", null, {}, {})
        }
        render("dock_prompt_download_no_details_light.png", isDark = false, fontScale = 1.0f) {
            DownloadConfirmPrompt("image_1763800000000.png", null, null, {}, {})
        }
        render("dock_prompt_download_large_font.png", isDark = false, fontScale = 1.3f) {
            DownloadConfirmPrompt(longName, "128.0 MB", "example.com", {}, {})
        }
    }

    @Test
    fun renderClearHistoryPreviews() {
        render("dock_prompt_clear_history_light.png", isDark = false, fontScale = 1.0f) {
            ClearHistoryConfirmPrompt({}, {})
        }
        render("dock_prompt_clear_history_dark.png", isDark = true, fontScale = 1.0f) {
            ClearHistoryConfirmPrompt({}, {})
        }
        render("dock_prompt_clear_history_large_font.png", isDark = false, fontScale = 1.3f) {
            ClearHistoryConfirmPrompt({}, {})
        }
    }

    @Test
    fun renderDisableBlockingPreviews() {
        render("dock_prompt_disable_blocking_light.png", isDark = false, fontScale = 1.0f) {
            DisableBlockingPrompt("example.com", {}, {})
        }
        render("dock_prompt_disable_blocking_dark.png", isDark = true, fontScale = 1.3f) {
            DisableBlockingPrompt("example.com", {}, {})
        }
    }

    @Test
    fun renderFormPreviews() {
        val engines = SearchEngine.DEFAULT_ENGINES
        for (dark in listOf(false, true)) {
            val suffix = if (dark) "dark" else "light"
            render("dock_prompt_favorite_$suffix.png", dark, 1.0f) {
                AddFavoritePrompt({}, { _, _ -> }, initialTitle = "GitHub", initialUrl = "https://github.com")
            }
            render("dock_prompt_favorite_empty_$suffix.png", dark, 1.0f) { AddFavoritePrompt({}, { _, _ -> }) }
            render("dock_prompt_favorite_large_font_$suffix.png", dark, 1.3f) {
                AddFavoritePrompt({}, { _, _ -> }, initialTitle = "GitHub", initialUrl = "https://github.com")
            }
            render("dock_prompt_engine_$suffix.png", dark, 1.0f) {
                AddEditSearchEnginePrompt(engines, null, {}, { _, _, _, _ -> })
            }
            render("dock_prompt_engine_edit_large_font_$suffix.png", dark, 1.3f) {
                AddEditSearchEnginePrompt(engines, engines.first(), {}, { _, _, _, _ -> })
            }
            render("dock_prompt_engine_ime_$suffix.png", dark, 1.15f, imeBottom = 340.dp) {
                AddEditSearchEnginePrompt(engines, engines.first(), {}, { _, _, _, _ -> })
            }
            render("dock_prompt_favorite_ime_$suffix.png", dark, 1.15f, imeBottom = 340.dp) {
                AddFavoritePrompt({}, { _, _ -> }, initialTitle = "GitHub", initialUrl = "https://github.com")
            }
        }
    }

    private fun render(
        fileName: String,
        isDark: Boolean,
        fontScale: Float,
        imeBottom: Dp? = null,
        prompt: @Composable () -> Unit,
    ) {
        val outputFile = renderComposePreview(
            fileName = fileName,
            width = 1080,
            height = 1900,
            coil = coil,
            content = {
                CompositionLocalProvider(
                    androidx.compose.ui.platform.LocalDensity provides Density(3f, fontScale),
                    LocalDockPromptAnimateEnter provides false,
                    LocalDockPromptImeBottom provides imeBottom,
                ) {
                    JestkBrowserTheme(themeMode = if (isDark) ThemeMode.DARK else ThemeMode.LIGHT) {
                        Box(modifier = Modifier.fillMaxSize().background(if (isDark) Color(0xFF0F172A) else Color(0xFFE9F6F2))) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .navigationBarsPadding()
                                    .padding(start = 16.dp, end = 16.dp, bottom = DockBottomMargin)
                                    .fillMaxWidth()
                                    .height(DockCapsuleHeight)
                                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                            )
                            prompt()
                        }
                    }
                }
            },
        )
        assertThat(outputFile.length()).isGreaterThan(0L)
    }
}
