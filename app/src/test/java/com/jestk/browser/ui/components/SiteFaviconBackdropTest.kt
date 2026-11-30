package com.jestk.browser.ui.components

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.testing.CoilIdleTracker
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
 * request (a theme switch).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SiteFaviconBackdropTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @After
    fun tearDown() = CoilIdleTracker.uninstall()

    /** Loads an icon of one colour with no backdrop, then switches one or both backdrops on. */
    private fun switchBackdropsOnAfterLoading(iconColor: Int, light: Boolean = false, dark: Boolean = false) {
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(iconColor) }
        val file = File(composeRule.activity.cacheDir, "icon.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val coil = CoilIdleTracker.install(composeRule.activity)
        var switchedOn by mutableStateOf(false)
        composeRule.setContent {
            SiteFavicon(
                faviconUrl = file.absolutePath,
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
