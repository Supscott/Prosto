package com.jestk.browser.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onChild
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w600dp-h470dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AddressTextTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val spoof = "accounts.bank.example.com.session.evil.example"
    private var width by mutableStateOf(120.dp)

    private fun show(text: String, host: String, fontScale: Float = 1f, fill: Boolean = true) {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                Row(Modifier.width(width)) {
                    AddressText(text, host.length, TextStyle(fontSize = 14.sp), Color.Black, Modifier.weight(1f, fill).testTag("text"))
                }
            }
        }
    }

    private fun resize(to: Dp): TextLayoutResult {
        width = to
        composeRule.waitForIdle()
        val results = mutableListOf<TextLayoutResult>()
        composeRule.runOnIdle {
            composeRule.onNodeWithTag("text").onChild().fetchSemanticsNode().config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        }
        return results.single()
    }

    private fun TextLayoutResult.assertStartCut(host: String) {
        assertThat(layoutInput.text.text).isEqualTo(host)
        assertThat(layoutInput.overflow).isEqualTo(TextOverflow.StartEllipsis)
        assertThat(size.width).isAtMost(layoutInput.constraints.maxWidth)
    }

    @Test
    fun aHostThatDoesNotFitLosesItsStart() {
        show(spoof, spoof)

        resize(120.dp).assertStartCut(spoof)
    }

    @Test
    fun aHostThatDoesNotFitDropsThePath() {
        show("$spoof/login?next=1", spoof, fontScale = 1.3f)

        resize(120.dp).assertStartCut(spoof)
    }

    @Test
    fun onlyThePathIsCutWhenTheHostFits() {
        show("evil.example/a/very/long/path/that/does/not/fit", "evil.example")

        val layout = resize(120.dp)
        assertThat(layout.layoutInput.text.text).startsWith("evil.example/a")
        assertThat(layout.layoutInput.overflow).isEqualTo(TextOverflow.Clip)
    }

    @Test
    fun aTitleWithoutAHostIsPlainText() {
        show("A long page title that does not fit here", "")

        composeRule.onNodeWithTag("text").assertTextEquals("A long page title that does not fit here")
    }

    @Test
    fun aWiderBarShowsTheWholeAddressAgainAndANarrowerOneCutsIt() {
        show("$spoof/a", spoof, fill = false)

        resize(120.dp).assertStartCut(spoof)
        assertThat(resize(500.dp).layoutInput.text.text).isEqualTo("$spoof/a")
        resize(120.dp).assertStartCut(spoof)
    }

    @Test
    fun theHostIsNeverCutAtItsEndAroundItsOwnWidth() {
        show("$spoof/a", spoof)

        for (step in 0..60) {
            val layout = resize(270.dp + (step * 1.3f).dp)
            val hostRight = layout.getPathForRange(0, spoof.length).getBounds().right
            val isStartCut = layout.layoutInput.overflow == TextOverflow.StartEllipsis
            assertThat(isStartCut || hostRight <= layout.layoutInput.constraints.maxWidth).isTrue()
        }
    }
}
