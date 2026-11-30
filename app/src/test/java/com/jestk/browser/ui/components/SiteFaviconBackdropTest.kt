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

/** PRO-250: the festive theme can turn on after the icon has loaded, without a new image request. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SiteFaviconBackdropTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @After
    fun tearDown() = CoilIdleTracker.uninstall()

    private fun backdropsAfterSwitchingOn(iconColor: Int): Int {
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(iconColor) }
        val file = File(composeRule.activity.cacheDir, "icon.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val coil = CoilIdleTracker.install(composeRule.activity)
        var backdrop by mutableStateOf<Color?>(null)
        composeRule.setContent {
            SiteFavicon(faviconUrl = file.absolutePath, lightIconBackdrop = backdrop) {}
        }
        composeRule.waitForIdle()
        coil.awaitIdle()
        assertThat(backdropCount()).isEqualTo(0)

        backdrop = Color.DarkGray
        composeRule.waitForIdle()
        coil.awaitIdle()
        return backdropCount()
    }

    private fun backdropCount(): Int =
        composeRule.onAllNodesWithTag(LIGHT_ICON_BACKDROP_TAG, useUnmergedTree = true).fetchSemanticsNodes().size

    @Test
    fun whiteIcon_getsTheBackdropWhenSwitchedOnAfterLoading() {
        assertThat(backdropsAfterSwitchingOn(AndroidColor.WHITE)).isEqualTo(1)
    }

    @Test
    fun colouredIcon_getsNoBackdrop() {
        assertThat(backdropsAfterSwitchingOn(AndroidColor.BLUE)).isEqualTo(0)
    }
}
