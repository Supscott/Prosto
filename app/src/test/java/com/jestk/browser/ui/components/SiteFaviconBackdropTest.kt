package com.jestk.browser.ui.components

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.testing.CoilIdleTracker
import com.jestk.browser.ui.theme.LocalIsDarkTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File
import android.graphics.Color as AndroidColor

/**
 * PRO-250, PRO-276: a backdrop can be switched on after the icon has loaded, without a new image
 * request (a theme switch). PRO-287: the dark icon backdrop is on by default in the dark theme.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SiteFaviconBackdropTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @After
    fun tearDown() = CoilIdleTracker.uninstall()

    private fun iconFile(iconColor: Int): String {
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(iconColor) }
        val file = File(composeRule.activity.cacheDir, "icon.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.absolutePath
    }

    private fun load(isDarkTheme: Boolean, content: @Composable () -> Unit) {
        val coil = CoilIdleTracker.install(composeRule.activity)
        composeRule.setContent {
            CompositionLocalProvider(LocalIsDarkTheme provides isDarkTheme, content = content)
        }
        composeRule.waitForIdle()
        coil.awaitIdle()
        composeRule.waitForIdle()
    }

    private fun loadWithDefaultBackdrop(iconColor: Int, isDarkTheme: Boolean) {
        val icon = iconFile(iconColor)
        load(isDarkTheme) { SiteFavicon(faviconUrl = icon) {} }
    }

    @Test
    fun byDefault_blackIconInDarkTheme_getsTheBackdrop() {
        loadWithDefaultBackdrop(AndroidColor.BLACK, isDarkTheme = true)
        assertThat(count(DARK_ICON_BACKDROP_TAG)).isEqualTo(1)
    }

    @Test
    fun byDefault_blackIconInLightTheme_getsNoBackdrop() {
        loadWithDefaultBackdrop(AndroidColor.BLACK, isDarkTheme = false)
        assertThat(count(DARK_ICON_BACKDROP_TAG)).isEqualTo(0)
    }

    @Test
    fun byDefault_blueIconInDarkTheme_getsNoBackdrop() {
        loadWithDefaultBackdrop(AndroidColor.BLUE, isDarkTheme = true)
        assertThat(count(DARK_ICON_BACKDROP_TAG)).isEqualTo(0)
    }

    @Test
    fun explicitNull_blackIconInDarkTheme_getsNoBackdrop() {
        val icon = iconFile(AndroidColor.BLACK)
        load(isDarkTheme = true) { SiteFavicon(faviconUrl = icon, darkIconBackdrop = null) {} }
        assertThat(count(DARK_ICON_BACKDROP_TAG)).isEqualTo(0)
    }

    /** Loads an icon of one colour with no backdrop, then switches one or both backdrops on. */
    private fun switchBackdropsOnAfterLoading(iconColor: Int, light: Boolean = false, dark: Boolean = false) {
        val icon = iconFile(iconColor)
        val coil = CoilIdleTracker.install(composeRule.activity)
        var switchedOn by mutableStateOf(false)
        composeRule.setContent {
            SiteFavicon(
                faviconUrl = icon,
                lightIconBackdrop = Color.DarkGray.takeIf { light && switchedOn },
                darkIconBackdrop = Color.LightGray.takeIf { dark && switchedOn },
            ) {}
        }
        composeRule.waitForIdle()
        coil.awaitIdle()
        assertThat(count(LIGHT_ICON_BACKDROP_TAG) + count(DARK_ICON_BACKDROP_TAG)).isEqualTo(0)

        switchedOn = true
        composeRule.waitForIdle()
        coil.awaitIdle()
    }

    private fun count(tag: String): Int =
        composeRule.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun whiteIcon_getsTheBackdropWhenSwitchedOnAfterLoading() {
        switchBackdropsOnAfterLoading(AndroidColor.WHITE, light = true)
        assertThat(count(LIGHT_ICON_BACKDROP_TAG)).isEqualTo(1)
    }

    @Test
    fun colouredIcon_getsNoBackdrop() {
        switchBackdropsOnAfterLoading(AndroidColor.BLUE, light = true, dark = true)
        assertThat(count(LIGHT_ICON_BACKDROP_TAG)).isEqualTo(0)
        assertThat(count(DARK_ICON_BACKDROP_TAG)).isEqualTo(0)
    }

    @Test
    fun blackIcon_getsTheDarkIconBackdropWhenSwitchedOnAfterLoading() {
        switchBackdropsOnAfterLoading(AndroidColor.BLACK, light = true, dark = true)
        assertThat(count(DARK_ICON_BACKDROP_TAG)).isEqualTo(1)
        assertThat(count(LIGHT_ICON_BACKDROP_TAG)).isEqualTo(0)
    }

    @Test
    fun whiteIcon_getsNoDarkIconBackdrop() {
        switchBackdropsOnAfterLoading(AndroidColor.WHITE, dark = true)
        assertThat(count(DARK_ICON_BACKDROP_TAG)).isEqualTo(0)
    }
}
