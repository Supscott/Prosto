package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.CoilPreviewRule
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.util.VibrationFeedback
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
/** Renders the search engine dropdown card (moved out of the old add/edit dialog preview test, PRO-84). */
class SearchEngineDropdownCardPreviewTest {
    @get:Rule
    val coil = CoilPreviewRule()

    @Test
    fun renderSearchEngineDropdownCardPreview() {
        val outputFile = renderComposePreview(
            "search_engine_dropdown_card_preview.png",
            width = 560,
            height = 800,
            coil = coil,
            settleMainLooper = true,
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF9EACB8))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Text("Normal Mode", fontSize = 13.sp, color = Color.Black)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                                SearchEngineDropdownCard(
                                    selectedEngine = SearchEngine.GOOGLE,
                                    onSelectEngine = {},
                                    onAddEngineClick = {},
                                    onEditEngineClick = {},
                                    onDeleteEngineClick = {},
                                    onReorderEngines = {},
                                    isDark = false,
                                    engines = SearchEngine.DEFAULT_ENGINES,
                                    initialEditMode = false,
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            JestkBrowserTheme(themeMode = ThemeMode.DARK) {
                                SearchEngineDropdownCard(
                                    selectedEngine = SearchEngine.DUCKDUCKGO,
                                    onSelectEngine = {},
                                    onAddEngineClick = {},
                                    onEditEngineClick = {},
                                    onDeleteEngineClick = {},
                                    onReorderEngines = {},
                                    isDark = true,
                                    engines = SearchEngine.DEFAULT_ENGINES,
                                    initialEditMode = false,
                                )
                            }
                        }
                    }

                    Text("Edit Mode", fontSize = 13.sp, color = Color.Black)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                                SearchEngineDropdownCard(
                                    selectedEngine = SearchEngine.GOOGLE,
                                    onSelectEngine = {},
                                    onAddEngineClick = {},
                                    onEditEngineClick = {},
                                    onDeleteEngineClick = {},
                                    onReorderEngines = {},
                                    isDark = false,
                                    engines = SearchEngine.DEFAULT_ENGINES,
                                    initialEditMode = true,
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            JestkBrowserTheme(themeMode = ThemeMode.DARK) {
                                SearchEngineDropdownCard(
                                    selectedEngine = SearchEngine.DUCKDUCKGO,
                                    onSelectEngine = {},
                                    onAddEngineClick = {},
                                    onEditEngineClick = {},
                                    onDeleteEngineClick = {},
                                    onReorderEngines = {},
                                    isDark = true,
                                    engines = SearchEngine.DEFAULT_ENGINES,
                                    initialEditMode = true,
                                )
                            }
                        }
                    }
                }
            },
        )
        assertTrue(outputFile.exists())
    }

    @Test
    fun renderSearchEngineDropdownCardDragPreview() {
        val screenDensity = RuntimeEnvironment.getApplication().resources.displayMetrics.density

        val dummyVibration = object : VibrationFeedback {
            override fun tick() {}
            override fun confirm() {}
        }
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)

        val lightDragState = SearchEngineReorderState(
            slotHeightPx = 48f * screenDensity,
            coroutineScope = scope,
            vibration = dummyVibration,
            onReorder = {}
        ).apply {
            onDragStart(0)
            onDrag(26f * screenDensity, SearchEngine.DEFAULT_ENGINES.size)
        }

        val darkDragState = SearchEngineReorderState(
            slotHeightPx = 48f * screenDensity,
            coroutineScope = scope,
            vibration = dummyVibration,
            onReorder = {}
        ).apply {
            onDragStart(0)
            onDrag(56f * screenDensity, SearchEngine.DEFAULT_ENGINES.size)
        }

        val outputFile = renderComposePreview(
            "search_engine_dropdown_drag_preview.png",
            width = 560,
            height = 450,
            coil = coil,
            settleMainLooper = true,
            content = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFE2E8F0))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text("Dropdown Card Reorder Drag (Light & Dark)", fontSize = 14.sp, color = Color.Black)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                                SearchEngineDropdownCard(
                                    selectedEngine = SearchEngine.GOOGLE,
                                    onSelectEngine = {},
                                    onAddEngineClick = {},
                                    onEditEngineClick = {},
                                    onDeleteEngineClick = {},
                                    onReorderEngines = {},
                                    isDark = false,
                                    engines = SearchEngine.DEFAULT_ENGINES,
                                    initialEditMode = true,
                                    reorderState = lightDragState
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            JestkBrowserTheme(themeMode = ThemeMode.DARK) {
                                SearchEngineDropdownCard(
                                    selectedEngine = SearchEngine.DUCKDUCKGO,
                                    onSelectEngine = {},
                                    onAddEngineClick = {},
                                    onEditEngineClick = {},
                                    onDeleteEngineClick = {},
                                    onReorderEngines = {},
                                    isDark = true,
                                    engines = SearchEngine.DEFAULT_ENGINES,
                                    initialEditMode = true,
                                    reorderState = darkDragState
                                )
                            }
                        }
                    }
                }
            },
        )
        assertTrue(outputFile.exists())
    }
}
