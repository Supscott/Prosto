package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.SiteDataSize
import com.jestk.browser.domain.model.SiteDataState
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The site data list and the choice of what to clear, in Russian at large fonts. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ru-w393dp-h852dp-xhdpi")
class SiteDataPreviewTest {
    private val size = SiteDataSize(128L * 1024 * 1024, 312L * 1024 * 1024)
    private val state =
        SiteDataState(sizes = mapOf(Workspace.DEFAULT_PERSONAL_ID to size, Workspace.DEFAULT_WORK_ID to null))

    @Test
    fun renderDialogs() {
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            renderComposePreview("site_data_${mode.name.lowercase()}.png", width = 786, height = 1704, fontScale = 1.3f) {
                JestkBrowserTheme(themeMode = mode) {
                    Surface(color = MaterialTheme.colorScheme.scrim) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            SiteDataListCard(Workspace.DEFAULT_WORKSPACES, state, onChoose = {}, onClose = {})
                            SiteDataChoiceCard(name = "Личное", size = size, onClear = { _, _ -> })
                        }
                    }
                }
            }
        }
    }

    @Test
    fun renderRow() {
        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { mode ->
            renderComposePreview("site_data_row_${mode.name.lowercase()}.png", width = 786, height = 800, fontScale = 1.3f) {
                JestkBrowserTheme(themeMode = mode) {
                    Surface {
                        Column(Modifier.padding(16.dp)) {
                            SettingsGroup { row { SiteDataRow(Workspace.DEFAULT_WORKSPACES, state, {}) } }
                        }
                    }
                }
            }
        }
    }
}
