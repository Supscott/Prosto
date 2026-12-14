package com.jestk.browser.ui.screens

import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import android.net.Uri
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.repository.ImportResult
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BackupStatus
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.DismissBackupStatus
import com.jestk.browser.ui.viewmodel.ExportData
import com.jestk.browser.ui.viewmodel.ImportData
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
// Legacy graphics loses taps on the rounded last row of a grouped list.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsBackupSectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val events = mutableListOf<BrowserUiEvent>()
    private var status by mutableStateOf<BackupStatus?>(null)

    /** The system file picker: every request returns the same document. */
    private val picker =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) {
                        dispatchResult(requestCode, Uri.parse("content://docs/1"))
                    }
                }
        }

    private fun show() =
        composeRule.setContent {
            JestkBrowserTheme {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                    Column { SettingsBackupSection(status = status, onEvent = { events += it }) }
                }
            }
        }

    @Test
    fun eachRowExplainsItselfAndThenPicksTheFile() {
        show()

        composeRule.onNodeWithText("Export data").performClick()
        composeRule.onNodeWithText("not encrypted", substring = true).assertExists()
        composeRule.onNodeWithText("Save file").performClick()
        composeRule.onNodeWithText("Import data").performClick()
        composeRule.onNodeWithText("Choose file").performClick()
        composeRule.waitForIdle()

        assertThat(events).containsExactly(ExportData("content://docs/1"), ImportData("content://docs/1")).inOrder()
    }

    @Test
    fun theResultIsShownUntilItIsClosed() {
        status = BackupStatus.Imported(ImportResult.Done(tabs = 3, userScripts = 1))
        show()

        composeRule.onNodeWithText("Tabs: 3\nUser scripts: 1", substring = true).assertExists()
        composeRule.onNodeWithText("The new scripts are off", substring = true).assertExists()
        composeRule.onNodeWithText("Close").performClick()

        assertThat(events).containsExactly(DismissBackupStatus)

        status = BackupStatus.Imported(ImportResult.Done(settingsApplied = true))
        composeRule.onNodeWithText("Nothing new").assertExists()
        composeRule.onNodeWithText("Settings are taken from the file.", substring = true).assertExists()
    }
}
