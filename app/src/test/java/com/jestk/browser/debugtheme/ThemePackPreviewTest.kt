package com.jestk.browser.debugtheme

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DockLayout
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.navigation.AddressBar
import com.jestk.browser.ui.navigation.TabContextMenuCard
import com.jestk.browser.ui.navigation.UnifiedBottomBar
import com.jestk.browser.ui.skin.LocalSkin
import com.jestk.browser.ui.skin.SkinTheme
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.views.HomeScreen
import com.jestk.browser.util.LocalVibrationFeedback
import com.jestk.browser.util.VibrationFeedback
import org.junit.Assert.assertNotNull
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders theme packs on the real Home, dock, address bar and menus. The packs are not part of the
 * repository: the tests are skipped where they are absent.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ThemePackPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val vibration =
        object : VibrationFeedback {
            override fun tick() {}

            override fun confirm() {}
        }

    private val tabs =
        listOf("Музыка", "Вики", "Почему небо светится", "Почта", "Новости").mapIndexed { i, title ->
            Tab(id = "t$i", title = title, url = "https://site$i.example", isActive = i == 2)
        }

    private val state =
        BrowserUiState(
            tabs = tabs,
            activeTabId = "t2",
            currentUrl = "https://nebo.example",
            pageTitle = "Почему небо светится",
            favorites =
                listOf("Вики", "Почта", "Карты", "Новости", "Музыка", "Рецепты", "Блог").mapIndexed { i, name ->
                    FavoriteItem(i + 1L, name, "https://fav$i.example")
                },
        )

    private fun render(
        pack: String,
        screen: String,
        fontScale: Float = 1f,
        content: @Composable () -> Unit,
    ) {
        val folder = File(System.getProperty("prosto.themePacks") ?: "../../theme-packs/packs", pack)
        assumeTrue(folder.isDirectory)
        val skin = ThemePackLoader.load(folder)
        assertNotNull(skin)
        composeRule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(
                LocalVibrationFeedback provides vibration,
                LocalDensity provides Density(density.density, fontScale),
                LocalSkin provides skin,
            ) {
                JestkBrowserTheme { Box(Modifier.width(390.dp).height(844.dp).background(Color.White)) { content() } }
            }
        }
        val px = composeRule.activity.resources.displayMetrics.density
        val suffix = if (fontScale == 1f) "" else "_font13"
        composeRule.capturePreview("theme_${pack}_$screen$suffix.png", cropWidthPx = (390 * px).toInt(), cropHeightPx = (844 * px).toInt())
    }

    private fun home(pack: String, fontScale: Float = 1f) =
        render(pack, "home", fontScale) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                HomeScreen(uiState = state, onEvent = {}, isPreview = true)
                UnifiedBottomBar(uiState = state, onEvent = {})
            }
        }

    private fun site(pack: String, fontScale: Float = 1f) =
        render(pack, "site", fontScale) {
            Box(Modifier.fillMaxSize()) {
                AddressBar(uiState = state.copy(isLoading = true, loadingProgress = 0.65f), onEvent = {}, modifier = Modifier.padding(top = 40.dp))
                Box(Modifier.align(Alignment.BottomCenter)) {
                    UnifiedBottomBar(uiState = state.copy(isMenuExpanded = true), onEvent = {})
                }
            }
        }

    private fun menu(pack: String, fontScale: Float = 1f) =
        render(pack, "menu", fontScale) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                Box(Modifier.padding(bottom = 110.dp)) {
                    SkinTheme {
                        TabContextMenuCard(
                            onDismissRequest = {},
                            onCloseTab = {},
                            onCopyUrl = {},
                            isFavorite = false,
                            onToggleFavorite = {},
                            isSiteAllowlisted = false,
                            onToggleBlocking = {},
                            folderId = null,
                            availableFolders = emptyList(),
                            onAddToFolder = {},
                            onRemoveFromFolder = {},
                            availableWorkspaces = emptyList(),
                            onMoveToWorkspace = {},
                            onShareLink = {},
                            onReload = {},
                            onCreateFolder = {},
                            onFindInPage = {},
                            onAddToHomeScreen = {},
                            caption = "nebo.example",
                        )
                    }
                }
                UnifiedBottomBar(uiState = state, onEvent = {})
            }
        }

    private fun strip(
        name: String,
        fontScale: Float,
        url: String,
        title: String,
    ) = render("retro", name, fontScale) {
        val tab = Tab(id = "t", title = title, url = url, isActive = true)
        val page = state.copy(tabs = listOf(tab), activeTabId = "t", currentUrl = url, pageTitle = title, isLoading = true, loadingProgress = 0.6f)
        AddressBar(uiState = page.copy(settings = BrowserSettings(dockLayout = DockLayout.ADDRESS_TOP)), onEvent = {}, modifier = Modifier.padding(top = 40.dp))
    }

    @Test fun retroStrip() = strip("strip", 1f, "https://nebo.example/a", "Почему небо светится по ночам")

    @Test fun retroStripPhoneFont() = strip("strip_long", 1.15f, "https://accounts.login.security.verification.long-example-domain.co.uk/x", "Вход в личный кабинет")

    @Test fun retroStripLargeFont() = strip("strip_http", 1.3f, "http://192.168.100.200:8080/admin", "Настройки маршрутизатора")

    @Test fun retroStripUntitled() = strip("strip_untitled", 1.3f, "https://very-long-subdomain.of.another.example.com/", "")

    @Test fun retroStripBottom() =
        render("retro", "strip_bottom", 1.15f) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                AddressBar(uiState = state.copy(settings = BrowserSettings(dockLayout = DockLayout.ADDRESS_BOTTOM)), onEvent = {})
            }
        }

    @Test fun spaceHome() = home("space")

    @Test fun spaceSite() = site("space")

    @Test fun spaceMenu() = menu("space")

    @Test fun spaceHomeLargeFont() = home("space", 1.3f)

    @Test fun pixelHome() = home("pixel")

    @Test fun pixelSite() = site("pixel")

    @Test fun pixelMenu() = menu("pixel")

    @Test fun pixelSiteLargeFont() = site("pixel", 1.3f)

    @Test fun retroHome() = home("retro")

    @Test fun retroSite() = site("retro")

    @Test fun retroMenu() = menu("retro")

    @Test fun retroMenuLargeFont() = menu("retro", 1.3f)
}
