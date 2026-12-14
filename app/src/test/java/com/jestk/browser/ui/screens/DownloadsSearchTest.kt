package com.jestk.browser.ui.screens

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import com.jestk.browser.R
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** Typing in the downloads search filters the list; nothing found says so (PRO-493). */
@RunWith(RobolectricTestRunner::class)
class DownloadsSearchTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun string(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    @Test
    fun typingFiltersAndAnEmptyResultIsSaid() {
        val items = listOf(DownloadItem(id = 1, fileName = "report.pdf"), DownloadItem(id = 2, fileName = "photo.jpg"))
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                DownloadsScreen(uiState = BrowserUiState(downloads = items), onEvent = {})
            }
        }

        composeRule.onNodeWithText(string(R.string.downloads_search_hint)).performTextInput("rep")
        composeRule.onNodeWithText("report.pdf").assertIsDisplayed()
        composeRule.onNodeWithText("photo.jpg").assertDoesNotExist()

        composeRule.onNodeWithText("rep").performTextInput("zz")
        composeRule.onNodeWithText(string(R.string.downloads_nothing_found)).assertIsDisplayed()
    }
}
