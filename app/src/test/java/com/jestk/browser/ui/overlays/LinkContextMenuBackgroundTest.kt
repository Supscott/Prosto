package com.jestk.browser.ui.overlays

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.jestk.browser.R
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
// Legacy graphics drops touches inside the unevenly rounded menu groups.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LinkContextMenuBackgroundTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun httpsLinkOpensInBackgroundWithoutToast() {
        assertOpensInBackgroundWithoutToast("https://example.com/page")
    }

    @Test
    fun httpLinkOpensInBackgroundWithoutToast() {
        assertOpensInBackgroundWithoutToast("http://example.com/page")
    }

    private fun assertOpensInBackgroundWithoutToast(url: String) {
        val events = mutableListOf<BrowserUiEvent>()
        composeRule.setContent {
            JestkBrowserTheme {
                LinkContextMenuContent(url = url, onEvent = { events.add(it) })
            }
        }

        composeRule.onNodeWithText(composeRule.activity.getString(R.string.open_in_background)).performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(BrowserUiEvent.DismissLinkContextMenu, BrowserUiEvent.OpenTabInBackground(url)),
            events,
        )
        assertEquals(0, ShadowToast.shownToastCount())
    }
}
