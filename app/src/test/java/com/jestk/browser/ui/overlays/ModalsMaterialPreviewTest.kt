package com.jestk.browser.ui.overlays

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.AppUpdate
import com.jestk.browser.domain.model.AppUpdateUiState
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.app.FavoriteNoticePill
import com.jestk.browser.ui.components.LocalDockPromptAnimateEnter
import com.jestk.browser.ui.navigation.FolderContextMenuCard
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** PRO-442: the prompts, menu and pills that have no preview test of their own. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h812dp-xhdpi")
class ModalsMaterialPreviewTest {

    @Composable
    private fun Page(mode: ThemeMode, fontScale: Float, content: @Composable () -> Unit) {
        val density = LocalDensity.current.density
        CompositionLocalProvider(
            LocalDensity provides Density(density, fontScale),
            LocalDockPromptAnimateEnter provides false,
        ) {
            JestkBrowserTheme(themeMode = mode) {
                Box(Modifier.fillMaxSize().background(if (mode == ThemeMode.DARK) Color(0xFF0F172A) else Color.White)) {
                    content()
                }
            }
        }
    }

    private fun prompt(fileName: String, mode: ThemeMode, fontScale: Float, content: @Composable () -> Unit) {
        renderComposePreview(fileName, width = 786, height = 1200) { Page(mode, fontScale, content) }
    }

    @Test
    fun deletePrompt() = prompt("modal_delete_workspace_light.png", ThemeMode.LIGHT, 1f) {
        WorkspaceDeleteConfirmPrompt("Work", {}, {})
    }

    @Test
    fun deletePrompt_darkLargeFont() = prompt("modal_delete_workspace_dark_large_font.png", ThemeMode.DARK, 1.3f) {
        WorkspaceDeleteConfirmPrompt("Work", {}, {})
    }

    @Test
    fun externalAppPrompt() = prompt("modal_external_app_dark.png", ThemeMode.DARK, 1.15f) {
        ExternalAppConfirmPrompt({}, {}, {})
    }

    @Composable
    private fun Pills() {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            FavoriteNoticePill(added = true, swipeKey = 1, onDismiss = {})
            PopupBlockedPill(promptKey = 1, onAllow = {}, onDismiss = {})
            BlockedAdNavigationBanner(url = "https://ads.example.com/landing", onDismiss = {}, onConfirm = {})
            UpdateNotificationCard(
                state = AppUpdateUiState.Available(
                    AppUpdate(versionName = "1.2.0", releaseUrl = "https://example.com"),
                ),
                onRedirect = {},
                onDismiss = {},
                onSkip = {},
            )
        }
    }

    @Test
    fun pills_light() = prompt("modal_pills_light.png", ThemeMode.LIGHT, 1f) { Pills() }

    @Test
    fun pills_darkLargeFont() = prompt("modal_pills_dark_large_font.png", ThemeMode.DARK, 1.3f) { Pills() }

    @Composable
    private fun FolderMenu() {
        Box(Modifier.padding(16.dp)) {
            FolderContextMenuCard(
                folder = TabFolder(id = "f", title = "Work", color = TabFolder.PALETTE[2]),
                onDismissRequest = {},
                onNewTabInFolder = {},
                onEditFolder = {},
                onUngroupFolder = {},
                onCloseFolder = {},
            )
        }
    }

    @Test
    fun folderMenu_light() = prompt("modal_folder_menu_light.png", ThemeMode.LIGHT, 1f) { FolderMenu() }

    @Test
    fun folderMenu_darkLargeFont() = prompt("modal_folder_menu_dark_large_font.png", ThemeMode.DARK, 1.3f) { FolderMenu() }
}
