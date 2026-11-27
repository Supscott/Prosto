package com.jestk.browser.ui.overlays

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.navigation.SearchEngineSwitcherEditPopup
import com.jestk.browser.ui.navigation.SearchEngineSwitcherRow
import com.jestk.browser.ui.screens.SearchPageProvidersDialogContent
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.testing.CoilPreviewRule
import com.jestk.browser.testing.renderComposePreview
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SearchEngineSwitcherEditPreviewTest {

    // Extra engines use the same favicon-service URL form as the built-in ones (SearchEngine.DEFAULT_ENGINES);
    // there are no bundled engine icons under android_asset.
    private val sampleEngines = listOf(
        SearchEngine.GOOGLE,
        SearchEngine.DUCKDUCKGO,
        SearchEngine.BRAVE,
        SearchEngine(
            id = "yandex",
            displayName = "Yandex",
            searchUrlTemplate = "https://yandex.ru/search/?text=%s",
            iconUrl = "https://www.google.com/s2/favicons?sz=128&domain=yandex.ru",
            shortcut = "y",
            orderPosition = 3
        ),
        SearchEngine(
            id = "yahoo",
            displayName = "Yahoo",
            searchUrlTemplate = "https://search.yahoo.com/search?p=%s",
            iconUrl = "https://www.google.com/s2/favicons?sz=128&domain=yahoo.com",
            shortcut = "yh",
            orderPosition = 4
        ),
        SearchEngine(
            id = "ecosia",
            displayName = "Ecosia",
            searchUrlTemplate = "https://www.ecosia.org/search?q=%s",
            iconUrl = "https://www.google.com/s2/favicons?sz=128&domain=ecosia.org",
            shortcut = "e",
            orderPosition = 5
        )
    )

    @get:Rule
    val coil = CoilPreviewRule()

    @Test
    fun renderSearchEngineSwitcherRow_withEditButton() {
        val outputFile = renderComposePreview(
            "search_switcher_row_preview.png",
            width = 412,
            height = 120,
            coil = coil,
            settleMainLooper = true,
        ) {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFFF8FAFC))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    SearchEngineSwitcherRow(
                        selectedEngine = SearchEngine.GOOGLE,
                        onSelectEngine = {},
                        isDark = false,
                        engines = sampleEngines,
                        onEditClick = {},
                        isEditActive = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        val bitmap = BitmapFactory.decodeFile(outputFile.path)
        assertThat(bitmap.width).isEqualTo(412)
        assertThat(bitmap.height).isEqualTo(120)
        assertTrue(outputFile.exists())
    }

    @Test
    fun renderSearchEngineSwitcherEditPopup_lightAndDark() {
        val outputFile = renderComposePreview(
            "search_switcher_edit_popup_preview.png",
            width = 500,
            height = 400,
            coil = coil,
            settleMainLooper = true,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFF0E1513))
                    .padding(24.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color(0xFFF1F5F9))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Edit Popup (Light)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        SearchEngineSwitcherEditPopup(
                            expanded = true,
                            engines = sampleEngines,
                            hiddenEngineIds = setOf(SearchEngine.BRAVE.id),
                            isDark = false,
                            onToggleEngine = { _, _ -> },
                            onDismiss = {}
                        )
                    }
                }

                JestkBrowserTheme(themeMode = ThemeMode.DARK) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(Color(0xFF1E293B))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "Edit Popup (Dark)",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = Color.White,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                        SearchEngineSwitcherEditPopup(
                            expanded = true,
                            engines = sampleEngines,
                            hiddenEngineIds = setOf(SearchEngine.BRAVE.id),
                            isDark = true,
                            onToggleEngine = { _, _ -> },
                            onDismiss = {}
                        )
                    }
                }
            }
        }

        assertTrue(outputFile.exists())
    }

    @Test
    fun renderSearchPageProvidersDialog() {
        val outputFile = renderComposePreview(
            "search_page_providers_dialog_preview.png",
            width = 412,
            height = 500,
            coil = coil,
            settleMainLooper = true,
        ) {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x40000000))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // The Dialog wrapper opens its own window, which a ComposeView draw does not capture.
                    SearchPageProvidersDialogContent(
                        engines = sampleEngines,
                        hiddenEngineIds = setOf("yahoo", "ecosia"),
                        isDark = false,
                        onToggleEngine = { _, _ -> },
                        onDismiss = {}
                    )
                }
            }
        }

        assertTrue(outputFile.exists())
    }
}
