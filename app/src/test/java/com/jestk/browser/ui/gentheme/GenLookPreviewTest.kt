package com.jestk.browser.ui.gentheme

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.data.theme.GenThemeCodec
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Generated themes on the real Home, dock, address bar and menu. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "ru-w390dp-h844dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GenLookPreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var shown: @Composable () -> Unit by mutableStateOf({})

    private val vibration =
        object : VibrationFeedback {
            override fun tick() = Unit

            override fun confirm() = Unit
        }

    private val tabs =
        listOf("Музыка", "Вики", "Почему небо светится", "Почта", "Новости").mapIndexed { i, title ->
            Tab(id = "t$i", title = title, url = "https://site$i.example", isActive = i == 2)
        }

    private val page =
        BrowserUiState(
            tabs = tabs,
            activeTabId = "t2",
            currentUrl = "https://nebo.example",
            pageTitle = "Почему небо светится",
            blockedAdsCount = 1240,
            blockedTrackersCount = 380,
            favorites = listOf("Вики", "Почта", "Карты", "Новости", "Музыка", "Рецепты", "Блог").mapIndexed { i, name -> FavoriteItem(i + 1L, name, "https://fav$i.example") },
        )

    @Test fun home() = render("home") {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            HomeScreen(uiState = page, onEvent = {}, isPreview = true)
            UnifiedBottomBar(uiState = page, onEvent = {})
        }
    }

    @Test fun homeLargeFont() = render("home", 1.3f) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            HomeScreen(uiState = page, onEvent = {}, isPreview = true)
            UnifiedBottomBar(uiState = page.copy(isMenuExpanded = true), onEvent = {})
        }
    }

    @Test fun site() = render("site") {
        val state = page.copy(settings = BrowserSettings(dockLayout = DockLayout.ADDRESS_TOP), isLoading = true, loadingProgress = .65f)
        Box(Modifier.fillMaxSize()) {
            AddressBar(uiState = state, onEvent = {}, modifier = Modifier.padding(top = 40.dp))
            Box(Modifier.align(Alignment.Center)) { Menu() }
            Box(Modifier.align(Alignment.BottomCenter)) { UnifiedBottomBar(uiState = state.copy(isMenuExpanded = true), onEvent = {}) }
        }
    }

    @Test fun dockOnTop() = render("top") {
        val state = page.copy(settings = BrowserSettings(dockLayout = DockLayout.ADDRESS_BOTTOM), isLoading = true, loadingProgress = .65f)
        Box(Modifier.fillMaxSize()) {
            UnifiedBottomBar(uiState = state, onEvent = {})
            Box(Modifier.align(Alignment.BottomCenter)) { AddressBar(uiState = state, onEvent = {}, modifier = Modifier.padding(bottom = 8.dp)) }
        }
    }

    @Composable
    private fun Menu() = SkinTheme {
        TabContextMenuCard(
            onDismissRequest = {}, onCloseTab = {}, onCopyUrl = {}, isFavorite = false, onToggleFavorite = {}, isSiteAllowlisted = false, onToggleBlocking = {},
            folderId = null, availableFolders = emptyList(), onAddToFolder = {}, onRemoveFromFolder = {}, availableWorkspaces = emptyList(), onMoveToWorkspace = {},
            onShareLink = {}, onReload = {}, onCreateFolder = {}, onFindInPage = {}, onAddToHomeScreen = {}, caption = "nebo.example",
        )
    }

    private fun render(screen: String, fontScale: Float = 1f, content: @Composable () -> Unit) {
        composeRule.setContent { shown() }
        val px = composeRule.activity.resources.displayMetrics.density
        THEMES.forEach { name ->
            val text = checkNotNull(javaClass.getResource("/gentheme/$name.json")).readText()
            val skin = GenLook(GenSkin.load(composeRule.activity, checkNotNull(GenThemeCodec.decode(text)))).toSkin()
            shown = {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalVibrationFeedback provides vibration, LocalDensity provides Density(density.density, fontScale), LocalSkin provides skin) {
                    androidx.compose.runtime.key(name) {
                        JestkBrowserTheme { Box(Modifier.width(390.dp).height(844.dp).background(Color.White)) { content() } }
                    }
                }
            }
            composeRule.waitForIdle()
            val suffix = if (fontScale == 1f) "" else "_font13"
            val file = composeRule.capturePreview("look_${name}_$screen$suffix.png", cropWidthPx = (390 * px).toInt(), cropHeightPx = (844 * px).toInt())
            assertThat(file.length()).isGreaterThan(10_000L)
        }
    }

    private companion object {
        val THEMES = listOf("valentine", "halloween", "blocks", "autumn", "strict", "corgi", "e-ocean", "space", "winter", "istanbul")
    }
}
