package com.jestk.browser.ui.overlays

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.testing.capturePreview
import com.jestk.browser.ui.theme.JestkBrowserTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Contact sheets of the tab menu story: light, dark, a top dock and a larger font. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h2200dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TutorialTabMenuScenePreviewTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val frames = listOf(0f, 0.20f, 0.38f, 0.48f, 0.70f, 0.90f)

    @Test
    fun light() = render("tutorial_tabmenu_scene_light_preview.png", ThemeMode.LIGHT)

    @Test
    fun dark() = render("tutorial_tabmenu_scene_dark_preview.png", ThemeMode.DARK)

    @Test
    fun topDock() = render("tutorial_tabmenu_scene_top_dock_preview.png", ThemeMode.LIGHT, atTop = true)

    @Test
    fun fontScale13() = render("tutorial_tabmenu_scene_font13_preview.png", ThemeMode.LIGHT, fontScale = 1.3f)

    private fun render(name: String, mode: ThemeMode, atTop: Boolean = false, fontScale: Float = 1f) {
        composeRule.setContent {
            val base = LocalDensity.current
            JestkBrowserTheme(themeMode = mode) {
                CompositionLocalProvider(
                    LocalDensity provides Density(base.density, fontScale),
                    LocalMockDockAtTop provides atTop,
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        frames.forEach { p -> TutorialTabMenuScene(p) }
                    }
                }
            }
        }
        composeRule.capturePreview(name)
    }
}
