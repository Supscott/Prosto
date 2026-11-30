package com.jestk.browser.ui.festive

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import android.graphics.Color as AndroidColor

/** PRO-261: the pixels of a decoration and of the snow follow the fade. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w320dp-h470dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FestiveFadeDrawTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    /**
     * Draws [element] on black at fade 0, 0.5 and 1, side by side, and returns the brightest red
     * channel of each 100 x 100 px cell (the window is mdpi: 1 dp is 1 px).
     */
    private fun brightestAtEachFade(element: @Composable (fade: Float) -> Unit): List<Int> {
        composeRule.setContent {
            Row(Modifier.background(Color.Black)) {
                // Clipped: flakes drift past their layer's edge, into the next cell.
                listOf(0f, 0.5f, 1f).forEach { Box(Modifier.size(100.dp).clipToBounds()) { element(it) } }
            }
        }
        composeRule.waitForIdle()
        val decor = composeRule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        composeRule.runOnUiThread { decor.draw(Canvas(bitmap)) }
        return (0..2).map { cell ->
            (cell * 100 until (cell + 1) * 100).maxOf { x ->
                (0 until 100).maxOf { y -> AndroidColor.red(bitmap.getPixel(x, y)) }
            }
        }
    }

    @Test
    fun aDecorationIsDrawnAtTheFadeOpacity() {
        val (hidden, half, full) =
            brightestAtEachFade { fade ->
                val state = remember { mutableFloatStateOf(fade) }
                Box(Modifier.size(100.dp).drawWithCache { onDrawFadedOver(state) { drawRect(Color.White) } })
            }

        assertThat(hidden).isEqualTo(0)
        assertThat(half).isIn(126..130)
        assertThat(full).isEqualTo(255)
    }

    @Test
    fun theSnowIsDrawnAtTheFadeOpacity() {
        val (hidden, half, full) =
            brightestAtEachFade { fade ->
                val state = remember { mutableFloatStateOf(fade) }
                CompositionLocalProvider(LocalFestiveFade provides state) {
                    SnowfallLayer(isDark = true, frozenTimeMillis = 0L)
                }
            }

        assertThat(hidden).isEqualTo(0)
        assertThat(full).isGreaterThan(100)
        assertThat(half).isIn(full / 2 - 3..full / 2 + 3)
    }
}
