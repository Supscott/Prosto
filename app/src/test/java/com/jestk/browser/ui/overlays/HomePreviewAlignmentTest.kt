package com.jestk.browser.ui.overlays

import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.FavoriteItem
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.renderComposePreview
import com.jestk.browser.ui.festive.FestiveState
import com.jestk.browser.ui.festive.LocalFestiveState
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.views.HomeScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A 9:20 screen is taller than the 9:16 grid card, so the preview must crop the bottom, not the top. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h800dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomePreviewAlignmentTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun tallScreen_keepsTheHomeHeaderInsideTheSlot() {
        rule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                Box(Modifier.size(120.dp, 175.dp).testTag("slot")) {
                    HomePreview(uiState = BrowserUiState(), workspaceId = BrowserUiState().activeWorkspaceId)
                }
            }
        }
        rule.waitForIdle()

        val slot = rule.onNodeWithTag("slot").getBoundsInRoot()
        val title = rule.onNodeWithTag("workspace_title", useUnmergedTree = true).getBoundsInRoot()
        // Centred, the header sits above the slot and is clipped away entirely (empty bounds).
        assertThat(title.height.value).isGreaterThan(0f)
        assertThat(title.top.value).isAtLeast(slot.top.value)
        assertThat(title.top.value).isLessThan(slot.bottom.value)
    }

    @Test
    @Config(qualifiers = "w360dp-h480dp")
    fun largeFontAndShortScreen_doesNotSqueezeTheFavoriteTitle() {
        val state = BrowserUiState(
            blockedAdsCount = 14L,
            blockedTrackersCount = 1200L,
            favorites = listOf(FavoriteItem(1, "Google", "https://google.com")),
        )
        rule.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    Box(Modifier.size(120.dp, 100.dp)) {
                        HomePreview(uiState = state, workspaceId = state.activeWorkspaceId)
                    }
                }
            }
        }
        rule.waitForIdle()

        val title = rule.onNodeWithText("Google", useUnmergedTree = true).fetchSemanticsNode()
        val layouts = mutableListOf<TextLayoutResult>()
        rule.runOnUiThread { title.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts) }
        val textHeight = layouts.single().multiParagraph.height
        assertThat(textHeight).isGreaterThan(0f)
        assertThat(title.size.height.toFloat()).isAtLeast(textHeight)
    }

    @Test
    @Config(qualifiers = "w600dp-h480dp")
    fun wideScreen_fillsASlotTallerThanTheScaledScreen() {
        rule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                Box(Modifier.size(120.dp, 175.dp).testTag("slot")) {
                    HomePreview(uiState = BrowserUiState(), workspaceId = BrowserUiState().activeWorkspaceId)
                }
            }
        }
        rule.waitForIdle()

        // Pixels, not dp: the page node lives under the miniature's scaled density.
        val slot = rule.onNodeWithTag("slot").fetchSemanticsNode().boundsInRoot
        val page = rule.onNodeWithTag("home_preview_page", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
        val oneDp = rule.activity.resources.displayMetrics.density
        assertThat(page.bottom).isWithin(oneDp).of(slot.bottom)
    }

    /** APP-615: a card that grew to full screen lies exactly on the real Home under it. */
    @Test
    fun aMiniatureTheSizeOfTheScreenPutsTheTitleWhereHomeDoes() {
        rule.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(rule.activity.window, false) }
        var isMiniature by mutableStateOf(false)
        rule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                if (isMiniature) {
                    // The overview keeps its cards clear of the bars; the miniature leaves room for them all the same.
                    Box(Modifier.consumeWindowInsets(WindowInsets.systemBars).size(360.dp, 800.dp)) {
                        HomePreview(uiState = BrowserUiState(), workspaceId = BrowserUiState().activeWorkspaceId)
                    }
                } else {
                    HomeScreen(uiState = BrowserUiState(), onEvent = {}, modifier = Modifier.size(360.dp, 800.dp))
                }
            }
        }
        val bars = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 48, 0, 0)).build()
        fun titleTop(): Float {
            rule.waitForIdle()
            rule.runOnUiThread {
                val content = rule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
                ViewCompat.dispatchApplyWindowInsets(content, bars)
            }
            rule.waitForIdle()
            return rule.onNodeWithTag("workspace_title", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.top
        }

        val inHome = titleTop()
        isMiniature = true
        val inMiniature = titleTop()

        assertThat(inHome).isAtLeast(48f)
        assertThat(inMiniature).isWithin(1f).of(inHome)
    }

    @Test
    @Config(qualifiers = "w600dp-h480dp-xhdpi")
    fun wideScreen_rendersTallSlotPreview() {
        val state = BrowserUiState(
            blockedAdsCount = 14L,
            blockedTrackersCount = 1200L,
            favorites = listOf(FavoriteItem(1, "Google", "https://google.com")),
        )
        renderComposePreview("home_preview_tall_slot.png", width = 816, height = 382) {
            Row(
                modifier = Modifier.fillMaxSize().background(Color.Magenta).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(ThemeMode.LIGHT to 1f, ThemeMode.DARK to 1f, ThemeMode.LIGHT to 1.3f).forEach { (theme, font) ->
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, font)) {
                        JestkBrowserTheme(themeMode = theme) {
                            Box(Modifier.size(120.dp, 175.dp)) {
                                HomePreview(uiState = state, workspaceId = state.activeWorkspaceId)
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun activeFestiveTheme_showsTheSnowflakeInTheMiniature() {
        rule.setContent {
            CompositionLocalProvider(LocalFestiveState provides FestiveState(inSeason = true, enabled = true)) {
                JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                    Box(Modifier.size(120.dp, 175.dp)) {
                        HomePreview(uiState = BrowserUiState(), workspaceId = BrowserUiState().activeWorkspaceId)
                    }
                }
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag("festive_theme_toggle", useUnmergedTree = true).assertExists()
    }
}
