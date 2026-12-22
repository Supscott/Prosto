package com.jestk.browser.ui.overlays

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.testing.drawScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** A card grows to the whole screen, past the edges of the carousel that holds it (APP-615). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkspaceCardGrowthTest {
    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun theGrownCardCoversTheScreenAndTheCarouselDoesNotCutIt() {
        var progress by mutableFloatStateOf(0f)
        rule.setContent {
            val picture = rememberGraphicsLayer()
            // One dp is one pixel here: a 100 x 200 screen, its card 50 x 100 in a carousel that cuts at its edges.
            Box(
                Modifier.size(100.dp, 200.dp).background(Color.White)
                    .drawGrowingCard(picture, from = { Rect(25f, 60f, 75f, 160f) }, progress = { progress }, cornerRadiusPx = 0f),
            ) {
                Box(Modifier.offset(0.dp, 60.dp).size(100.dp, 100.dp).clipToBounds()) {
                    Box(Modifier.offset(25.dp).size(50.dp, 100.dp).recordCard(picture).background(Color.Red))
                }
            }
        }

        fun red(x: Int, y: Int): Boolean {
            rule.waitForIdle()
            return rule.runOnUiThread { rule.activity.drawScreen() }.getPixel(x, y) == Color.Red.toArgb()
        }

        assertThat(red(50, 100)).isTrue()
        assertThat(red(26, 61)).isTrue()
        assertThat(red(20, 100)).isFalse()
        assertThat(red(50, 50)).isFalse()

        progress = 1f
        for ((x, y) in listOf(0 to 0, 99 to 0, 0 to 199, 99 to 199)) assertThat(red(x, y)).isTrue()
    }

    @Test
    fun theScaleCoversBothSides() {
        assertThat(grownCardScale(Rect(0f, 0f, 50f, 99f), Size(100f, 200f))).isWithin(0.001f).of(200f / 99f)
        assertThat(grownCardScale(Rect.Zero, Size(100f, 200f))).isEqualTo(1f)
    }
}
