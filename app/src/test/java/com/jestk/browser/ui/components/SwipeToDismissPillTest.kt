package com.jestk.browser.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h915dp-xhdpi")
class SwipeToDismissPillTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var dismissed = 0
    private var clicked = 0

    private fun showPill() {
        composeRule.setContent {
            Box(
                Modifier
                    .testTag("pill")
                    .size(200.dp, 48.dp)
                    .swipeToDismissPill("k", onDismiss = { dismissed++ })
                    .clickable { clicked++ },
            ) {}
        }
    }

    @Test
    fun swipeLeft_dismisses() {
        showPill()
        composeRule.onNodeWithTag("pill").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertThat(dismissed).isEqualTo(1)
    }

    @Test
    fun swipeRight_dismisses() {
        showPill()
        composeRule.onNodeWithTag("pill").performTouchInput { swipeRight() }
        composeRule.waitForIdle()
        assertThat(dismissed).isEqualTo(1)
    }

    @Test
    fun dismissedPill_staysWhereItWasSwipedWhenItsKeyBecomesNull() {
        var key by mutableStateOf<String?>("k")
        composeRule.setContent {
            Box(
                Modifier
                    .testTag("pill")
                    .size(200.dp, 48.dp)
                    .swipeToDismissPill(key, onDismiss = { dismissed++; key = null }),
            ) {}
        }
        composeRule.onNodeWithTag("pill").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertThat(dismissed).isEqualTo(1)
        // The state the pill shows was cleared; the pill (still animating out) must not jump back.
        assertThat(composeRule.onNodeWithTag("pill").getBoundsInRoot().right).isLessThan(0.dp)
    }

    @Test
    fun swipeAlpha_fadesToNothingAtTheEndOfTheFlyOut() {
        assertThat(swipeAlpha(0f)).isEqualTo(1f)
        assertThat(swipeAlpha(1f)).isWithin(0.001f).of(0.2f)
        assertThat(swipeAlpha(1.5f)).isEqualTo(0f)
    }

    @Test
    fun verticalSwipe_doesNotDismiss() {
        showPill()
        composeRule.onNodeWithTag("pill").performTouchInput { swipeDown() }
        composeRule.waitForIdle()
        assertThat(dismissed).isEqualTo(0)
    }

    @Test
    fun tap_clicksWithoutDismissing() {
        showPill()
        composeRule.onNodeWithTag("pill").performClick()
        assertThat(clicked).isEqualTo(1)
        assertThat(dismissed).isEqualTo(0)
    }

    @Test
    fun exposesDismissAccessibilityAction() {
        showPill()
        composeRule
            .onNodeWithTag("pill")
            .assert(SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions))
    }
}
