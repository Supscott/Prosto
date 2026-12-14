package com.jestk.browser.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.ScreenType
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.repository.ImportResult
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BackupStatus
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Export and import in Settings on a phone-sized canvas, in Russian. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "ru-w393dp-h852dp-xhdpi")
class BackupPreviewTest {
    @Test
    fun renderRows() {
        listOf(ThemeMode.LIGHT to 1.3f, ThemeMode.DARK to 1f).forEach { (mode, scale) ->
            renderComposePreview("backup_rows_${mode.name.lowercase()}.png", width = 786, height = 1704, fontScale = scale) {
                JestkBrowserTheme(themeMode = mode) {
                    SettingsScreen(BrowserUiState(activeScreen = ScreenType.SETTINGS), {}, initialCategory = SettingsCategory.ADVANCED)
                }
            }
        }
    }

    @Test
    fun renderCards() {
        val done = ImportResult.Done(workspaces = 1, tabs = 24, favorites = 8, history = 1312, userScripts = 2, settingsApplied = true)
        listOf(ThemeMode.LIGHT to 1.3f, ThemeMode.DARK to 1f).forEach { (mode, scale) ->
            renderComposePreview("backup_cards_${mode.name.lowercase()}.png", width = 786, height = 3000, fontScale = scale) {
                JestkBrowserTheme(themeMode = mode) {
                    Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        BackupExportCard(onConfirm = {})
                        BackupImportCard(onConfirm = {})
                        BackupResultCard(BackupStatus.Imported(done), onClose = {})
                        BackupResultCard(BackupStatus.Imported(ImportResult.NotABackup), onClose = {})
                    }
                }
            }
        }
    }
}
