package com.jestk.browser.ui.screens

import android.net.Uri
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.SaveUserScript
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class UserScriptFileButtonTest {
    @get:Rule
    val composeRule = createComposeRule()

    @get:Rule
    val folder = TemporaryFolder()

    private val events = mutableListOf<BrowserUiEvent>()

    /** The system file picker: every request returns [picked]. */
    private lateinit var picked: Uri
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
                        dispatchResult(requestCode, picked)
                    }
                }
        }

    private fun pick(bytes: ByteArray) {
        picked = Uri.fromFile(folder.newFile("script.js").apply { writeBytes(bytes) })
        composeRule.setContent {
            JestkBrowserTheme {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides picker) {
                    Column { SettingsUserScriptsSection(BrowserUiState(), { events += it }, isSupported = true) }
                }
            }
        }
        composeRule.onNodeWithText("Add from file").performClick()
    }

    @Test
    fun aPickedScriptOpensInTheEditorAndIsSavedOnlyFromThere() {
        pick("alert(1)".toByteArray())

        composeRule.waitUntilAtLeastOneExists(hasText("alert(1)"))
        composeRule.onNodeWithTag("user_script_code").assertExists()
        assertThat(events).isEmpty()

        composeRule.onNodeWithText("Save").performClick()

        assertThat(events).containsExactly(SaveUserScript(null, "alert(1)", null))
    }

    @Test
    fun aBinaryFileIsRefused() {
        pick(byteArrayOf(0x50, 0x4B, 0x00, 0x00))

        composeRule.waitUntilAtLeastOneExists(hasText("This is not a text file."))
        composeRule.onNodeWithTag("user_script_code").assertDoesNotExist()
    }
}
