package com.jestk.browser.ui.app

import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Back with a text field in focus reaches the app's handler on the first press (APP-620). */
@RunWith(RobolectricTestRunner::class)
class BackKeyTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var handled = 0

    private fun show(isFieldShown: Boolean = true) {
        val text = mutableStateOf("abc")
        composeRule.setContent {
            Box(Modifier.backKeyToHandlers()) {
                BackHandler { handled++ }
                // As the search overlay: its tappable background is what Compose moves the focus to.
                Box(Modifier.fillMaxSize().clickable {}) {
                    if (isFieldShown) {
                        BasicTextField(text.value, { text.value = it }, Modifier.testTag("field"))
                    }
                }
            }
        }
    }

    private fun pressBack(upFlags: Int = 0) {
        composeRule.runOnUiThread {
            val activity = composeRule.activity
            activity.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
            activity.dispatchKeyEvent(KeyEvent.changeFlags(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK), upFlags))
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `the first press with a focused field reaches the handler, once`() {
        show()
        composeRule.onNodeWithTag("field").performClick()

        pressBack()
        assertThat(handled).isEqualTo(1)

        pressBack()
        assertThat(handled).isEqualTo(2)
    }

    @Test
    fun `without a focused field Back works as before`() {
        show(isFieldShown = false)

        pressBack()

        assertThat(handled).isEqualTo(1)
    }

    @Test
    fun `a cancelled press does nothing`() {
        show()
        composeRule.onNodeWithTag("field").performClick()

        pressBack(upFlags = KeyEvent.FLAG_CANCELED)

        assertThat(handled).isEqualTo(0)
    }
}
