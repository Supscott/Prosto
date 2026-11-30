package com.jestk.browser.ui.navigation

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.roundToInt
import android.graphics.Color as AndroidColor

/** PRO-272: a clipped title always fades at its end, a title that fits never does. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w320dp-h470dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FadingSingleLineTextTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold)

    @Test
    fun overflowOfThreeDpFades() = assertFades("Example", overflowDp = 3f, fontScale = 1f)

    @Test
    fun overflowOfThreeDpFadesAtLargeFont() = assertFades("Example", overflowDp = 3f, fontScale = 1.3f)

    @Test
    fun overflowJustAboveOneDpFades() = assertFades("Example", overflowDp = 1.5f, fontScale = 1f)

    @Test
    fun exactFitStaysSharp() = assertSharp("Home", fontScale = 1f)

    @Test
    fun exactFitStaysSharpAtLargeFont() = assertSharp("Home", fontScale = 1.3f)

    private fun assertFades(text: String, overflowDp: Float, fontScale: Float) {
        val (plain, fading) = render(text, overflowDp, fontScale)
        val density = composeRule.activity.resources.displayMetrics.density
        val lastColumns = plain.width - density.roundToInt() until plain.width
        val beforeFade = 0 until plain.width - (8 * density).roundToInt()

        assertWithMessage("the clipped text has ink at its edge").that(darkest(plain, lastColumns)).isGreaterThan(150)
        assertThat(darkest(fading, lastColumns)).isLessThan(50)
        assertWithMessage("columns left of the fade are untouched").that(differingPixels(plain, fading, beforeFade)).isEqualTo(0)
    }

    private fun assertSharp(text: String, fontScale: Float) {
        val (plain, fading) = render(text, overflowDp = 0f, fontScale = fontScale)
        val density = composeRule.activity.resources.displayMetrics.density
        val tail = plain.width - (8 * density).roundToInt() until plain.width

        assertWithMessage("the text reaches into the fade zone").that(darkest(plain, tail)).isGreaterThan(150)
        assertThat(differingPixels(plain, fading, 0 until plain.width)).isEqualTo(0)
    }

    /** Draws a plain clipped [Text] and a [FadingSingleLineText], both [overflowDp] narrower than [text]. */
    private fun render(text: String, overflowDp: Float, fontScale: Float): Pair<Bitmap, Bitmap> {
        composeRule.setContent {
            val density = LocalDensity.current.density
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                Samples(text, overflowDp)
            }
        }
        composeRule.waitForIdle()
        val decor = composeRule.activity.window.decorView
        val window = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        composeRule.runOnUiThread { decor.draw(Canvas(window)) }

        fun crop(tag: String): Bitmap {
            val node = composeRule.onNodeWithTag(tag).fetchSemanticsNode()
            val origin = node.positionInWindow
            return Bitmap.createBitmap(window, origin.x.roundToInt(), origin.y.roundToInt(), node.size.width, node.size.height)
        }
        return crop("plain") to crop("fading")
    }

    @Composable
    private fun Samples(text: String, overflowDp: Float) {
        val measured = rememberTextMeasurer().measure(text = text, style = style, maxLines = 1, softWrap = false)
        val width = with(LocalDensity.current) { (measured.size.width - overflowDp.dp.roundToPx()).toDp() }
        Column(Modifier.fillMaxSize().background(Color.White)) {
            Text(
                text = text,
                style = style.copy(color = Color.Black),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                modifier = Modifier.width(width).testTag("plain"),
            )
            FadingSingleLineText(text = text, style = style, color = Color.Black, modifier = Modifier.width(width).testTag("fading"))
        }
    }

    private fun darkest(bitmap: Bitmap, columns: IntRange): Int =
        columns.maxOf { x -> (0 until bitmap.height).maxOf { y -> 255 - AndroidColor.red(bitmap.getPixel(x, y)) } }

    private fun differingPixels(first: Bitmap, second: Bitmap, columns: IntRange): Int =
        columns.sumOf { x -> (0 until first.height).count { y -> first.getPixel(x, y) != second.getPixel(x, y) } }
}
