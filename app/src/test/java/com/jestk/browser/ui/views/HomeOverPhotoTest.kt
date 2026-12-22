package com.jestk.browser.ui.views

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil.imageLoader
import coil.memory.MemoryCache
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.domain.model.Workspace
import com.jestk.browser.engine.WallpaperStore
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** APP-627: a photo decides the colour of the text that lies right on it, and of nothing else on Home. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w1280dp-h891dp-xhdpi")
class HomeOverPhotoTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun home(photo: String) =
        BrowserUiState(
            workspaces = listOf(Workspace(id = "p", name = "Personal", color = 0xFF6750A4.toInt(), position = 0, wallpapers = listOf(photo))),
            activeWorkspaceId = "p",
            tabs = listOf(Tab(id = "h", url = "", title = "")),
            activeTabId = "h",
            homeWallpapers = mapOf("h" to photo),
            blockedAdsCount = 1284,
            blockedTrackersCount = 357,
            favorites = listOf(FavoriteItem(id = 1, title = "Google", url = "https://google.example")),
            settings = BrowserSettings(isTutorialCompleted = true),
            frequentSites = listOf("habr.com"),
        )

    @Composable
    private fun Home(photo: String, theme: ThemeMode) =
        JestkBrowserTheme(themeMode = theme) { HomeScreen(uiState = home(photo), onEvent = {}) }

    private fun SemanticsNodeInteraction.isLight(): Boolean {
        val layouts = mutableListOf<TextLayoutResult>()
        performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        return layouts.single().layoutInput.style.color.luminance() > 0.5f
    }

    @Test
    fun aDarkPhotoInTheLightThemeTurnsOnlyTheTextOnItLight() {
        composeRule.setContent { Home("a.dark.webp", ThemeMode.LIGHT) }

        assertThat(composeRule.onNodeWithText("Personal", useUnmergedTree = true).isLight()).isTrue()
        assertThat(composeRule.onNodeWithText("habr.com", useUnmergedTree = true).isLight()).isFalse()
        assertThat(composeRule.onNodeWithText("Google", useUnmergedTree = true).isLight()).isFalse()
    }

    @Test
    fun aDarkPhotoInTheDarkThemeKeepsHomeDark() {
        composeRule.setContent { Home("a.dark.webp", ThemeMode.DARK) }

        assertThat(composeRule.onNodeWithText("Personal", useUnmergedTree = true).isLight()).isTrue()
        assertThat(composeRule.onNodeWithText("Google", useUnmergedTree = true).isLight()).isTrue()
    }

    @Test
    fun aLightPhotoInTheLightThemeKeepsTheTextDark() {
        composeRule.setContent { Home("a.light.webp", ThemeMode.LIGHT) }

        assertThat(composeRule.onNodeWithText("Personal", useUnmergedTree = true).isLight()).isFalse()
    }

    /** Side by side: a dark photo in the light and the dark theme, a light photo in both. */
    @Test
    fun renderHomeOverPhotos() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        WallpaperStore.init(context)
        mapOf("a.dark.webp" to 0xFF14181F, "a.light.webp" to 0xFFE8DCC8).forEach { (name, color) ->
            val photo = Bitmap.createBitmap(40, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(color.toInt()) }
            context.imageLoader.memoryCache!![MemoryCache.Key("home_wallpaper:$name")] = MemoryCache.Value(photo)
        }
        val file =
            renderComposePreview("home_over_photos.png", width = 1240 * 2, height = 760 * 2) {
                Row {
                    listOf("a.dark.webp", "a.light.webp").forEach { photo ->
                        listOf(ThemeMode.LIGHT, ThemeMode.DARK).forEach { theme ->
                            Box(Modifier.width(310.dp).height(760.dp)) { Home(photo, theme) }
                        }
                    }
                }
            }

        assertThat(file.length()).isGreaterThan(0L)
    }
}
