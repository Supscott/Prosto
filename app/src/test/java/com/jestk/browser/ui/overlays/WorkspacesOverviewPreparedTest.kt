package com.jestk.browser.ui.overlays

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The dock composes the overview before the release opens it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkspacesOverviewPreparedTest {
    @get:Rule
    val rule = createComposeRule()

    @Test
    fun preparedScreenStaysHiddenAndStillUntilShown() {
        val switcher = WorkspaceSwitcherState()
        var shown by mutableStateOf(false)
        rule.setContent {
            JestkBrowserTheme {
                WorkspacesOverviewScreen(uiState = BrowserUiState(), onEvent = {}, switcher = switcher, isShown = shown)
            }
        }
        rule.waitForIdle()

        rule.onNodeWithTag("workspaces_overview_screen").assertDoesNotExist()
        assertThat(switcher.progress.value).isEqualTo(0f)
        assertThat(switcher.restCardRect).isNotNull()

        shown = true
        rule.waitForIdle()

        rule.onNodeWithTag("workspaces_overview_screen").assertExists()
        assertThat(switcher.progress.value).isEqualTo(1f)
    }
}
