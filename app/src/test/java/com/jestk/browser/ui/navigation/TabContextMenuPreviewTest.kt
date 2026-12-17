package com.jestk.browser.ui.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.TabFolder
import com.jestk.browser.domain.model.TabMediaInfo
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.components.GroupedMenu
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** PRO-194 / PRO-197: the tab long-tap menu with its icon row and Site / Organize / Close groups and the site settings page. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabContextMenuPreviewTest {
    private val folders = listOf(TabFolder(id = "f1", title = "Work", color = 0xFF2196F3.toInt()))
    private val workspaces = listOf(Workspace(id = "w", name = "Work", color = 0xFFF59E0B.toInt()))

    private enum class Kind { WEB, WEB_FAVORITE_IN_FOLDER, HOME }

    private val song =
        TabMediaInfo(
            tabId = "t",
            isPlaying = true,
            isMuted = false,
            positionSeconds = 83.0,
            durationSeconds = 251.0,
            title = "A rather long track title that does not fit the menu width",
            artist = "Some Band",
            artworkUrl = null,
            canPrevious = false,
            canNext = true,
        )

    @Composable
    private fun Frame(
        mode: ThemeMode,
        kind: Kind,
        fontScale: Float = 1f,
        media: TabMediaInfo? = null,
    ) {
        val base = LocalDensity.current
        val dark = mode == ThemeMode.DARK
        val web = kind != Kind.HOME
        val inFolder = kind == Kind.WEB_FAVORITE_IN_FOLDER
        JestkBrowserTheme(themeMode = mode) {
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                Box(
                    modifier =
                        Modifier
                            .width(250.dp)
                            .height(if (media != null) 780.dp else 640.dp)
                            .background(if (dark) Color(0xFF0E1513) else Color(0xFFE9F6F2))
                            .padding(10.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    TabContextMenuCard(
                        onDismissRequest = {},
                        onCloseTab = {},
                        onCopyUrl = {},
                        isFavorite = inFolder,
                        onToggleFavorite = if (web) ({}) else null,
                        isSiteAllowlisted = inFolder,
                        onToggleBlocking = if (web) ({}) else null,
                        onShareLink = {},
                        onReload = if (web) ({}) else null,
                        folderId = if (inFolder) "f1" else null,
                        availableFolders = if (inFolder) emptyList() else folders,
                        onCreateFolder = if (inFolder) null else ({}),
                        onAddToFolder = if (inFolder) null else ({}),
                        onRemoveFromFolder = if (inFolder) ({}) else null,
                        availableWorkspaces = workspaces,
                        onMoveToWorkspace = {},
                        webPrefs = WebPrefs(javaScript = !inFolder, desktopUa = inFolder),
                        onWebPrefsChange = if (web) ({}) else null,
                        onFindInPage = if (web) ({}) else null,
                        onAddToHomeScreen = if (web) ({}) else null,
                        media = TabMenuMedia(info = media, fallbackTitle = "Page title"),
                    )
                }
            }
        }
    }

    @Composable
    private fun SiteSettingsFrame(
        mode: ThemeMode,
        fontScale: Float = 1f,
    ) {
        val base = LocalDensity.current
        JestkBrowserTheme(themeMode = mode) {
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                Box(
                    modifier =
                        Modifier
                            .width(250.dp)
                            .height(640.dp)
                            .background(if (mode == ThemeMode.DARK) Color(0xFF0E1513) else Color(0xFFE9F6F2))
                            .padding(10.dp),
                    contentAlignment = Alignment.BottomStart,
                ) {
                    GroupedMenu(modifier = Modifier.width(230.dp)) {
                        tabMenuSiteSettingsPage(
                            onBack = {},
                            isSiteAllowlisted = false,
                            onToggleBlocking = {},
                            prefs = WebPrefs(javaScript = false),
                            onWebPrefsChange = {},
                        )
                    }
                }
            }
        }
    }

    private fun render(
        fileName: String,
        frames: @Composable () -> Unit,
    ) {
        renderComposePreview(fileName, width = 2500, height = 1280) {
            Row(modifier = Modifier.fillMaxSize()) { frames() }
        }
    }

    @Test
    fun renderTabContextMenuPreview() =
        render("tab_context_menu_preview.png") {
            Frame(ThemeMode.LIGHT, Kind.WEB)
            Frame(ThemeMode.DARK, Kind.WEB_FAVORITE_IN_FOLDER)
            Frame(ThemeMode.LIGHT, Kind.HOME)
            SiteSettingsFrame(ThemeMode.LIGHT)
            SiteSettingsFrame(ThemeMode.DARK)
        }

    @Test
    fun renderTabContextMenuLargeFontPreview() =
        render("tab_context_menu_large_font_preview.png") {
            Frame(ThemeMode.DARK, Kind.WEB, fontScale = 1.3f)
            Frame(ThemeMode.LIGHT, Kind.WEB_FAVORITE_IN_FOLDER, fontScale = 1.3f)
            Frame(ThemeMode.DARK, Kind.HOME, fontScale = 1.3f)
            SiteSettingsFrame(ThemeMode.LIGHT, fontScale = 1.3f)
            SiteSettingsFrame(ThemeMode.DARK, fontScale = 1.3f)
        }

    @Test
    fun renderTabContextMenuPlayerPreview() {
        renderComposePreview("tab_context_menu_player_preview.png", width = 1500, height = 1560) {
            Row(modifier = Modifier.fillMaxSize()) {
                Frame(ThemeMode.LIGHT, Kind.WEB, media = song)
                Frame(ThemeMode.DARK, Kind.WEB, media = song.copy(isPlaying = false, isMuted = true, title = "Short", canPrevious = true))
                Frame(ThemeMode.DARK, Kind.WEB, fontScale = 1.3f, media = song.copy(durationSeconds = null, artist = null))
            }
        }
    }
}
