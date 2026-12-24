package com.jestk.browser.ui.views

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.google.common.truth.Truth.assertThat
import com.jestk.browser.R
import com.jestk.browser.domain.model.BrowserSettings
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import com.jestk.browser.domain.model.Hint
import com.jestk.browser.domain.model.HintSettings
import com.jestk.browser.domain.model.InstalledVersion
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.HomeUiEvent
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The two Home cards of APP-598: a finished download and an app update. */
@RunWith(RobolectricTestRunner::class)
class HomeEventCardsTest {
    @get:Rule
    val rule = createComposeRule()

    private val file = DownloadItem(id = 7, fileName = "report.pdf", totalBytes = 4_404_019)
    private val settings = BrowserSettings(isTutorialCompleted = true, isLoaded = true)
    private var state by mutableStateOf(BrowserUiState(isFeedbackCardVisible = false, settings = settings))
    private val events = mutableListOf<BrowserUiEvent>()

    private fun show() = rule.setContent {
        JestkBrowserTheme(themeMode = ThemeMode.LIGHT) { HomeScreen(uiState = state, onEvent = { events += it }) }
    }

    private fun dismiss(card: String) =
        rule.onNode(hasContentDescription(string(R.string.dismiss)) and hasAnyAncestor(hasTestTag(card))).performClick()

    private fun string(id: Int, vararg args: Any) = RuntimeEnvironment.getApplication().getString(id, *args)

    @Test
    fun aFinishedDownloadShowsUntilItIsDismissed() {
        state = state.copy(downloads = listOf(file), settings = settings.copy(homeDownloadId = file.id))
        show()
        rule.onNodeWithText("report.pdf", substring = true).assertExists()

        dismiss("home_download_card")

        assertThat(events).contains(HomeUiEvent.DownloadSeen(file.id))
        state = state.copy(settings = settings)
        rule.waitForIdle()
        rule.onNodeWithTag("home_download_card").assertDoesNotExist()
    }

    @Test
    fun theCardWaitsForThePillThatSaysTheSame() {
        state = state.copy(
            downloads = listOf(file),
            settings = settings.copy(homeDownloadId = file.id),
            lastDownloadNotification = file,
            showDownloadSnackbar = true,
        )
        assertThat(state.homeDownload()).isNull()
        assertThat(state.copy(showDownloadSnackbar = false).homeDownload()).isEqualTo(file)
        assertThat(state.copy(lastDownloadNotification = file.copy(id = 8)).homeDownload()).isEqualTo(file)
    }

    @Test
    fun aDownloadThatIsGoneOrRunsAgainHasNoCard() {
        val seen = state.copy(settings = settings.copy(homeDownloadId = file.id))
        assertThat(seen.homeDownload()).isNull()
        assertThat(seen.copy(downloads = listOf(file.copy(status = DownloadStatus.DOWNLOADING))).homeDownload()).isNull()
    }

    @Test
    fun anUpdateOpensThePageOfItsVersionAndIsSeen() {
        state = state.copy(installedVersion = InstalledVersion("0.21.0", isUpdate = true))
        show()
        rule.onNodeWithText(string(R.string.settings_version, "0.21.0")).assertExists()

        rule.onNodeWithText(string(R.string.home_update_card_action)).performClick()

        val openPage = BrowserUiEvent.LoadUrl("https://prostobrowser.com/updates/0.21.0")
        assertThat(events).containsAtLeast(HomeUiEvent.UpdateSeen, openPage).inOrder()
    }

    @Test
    fun aBuildSuffixIsNotPartOfTheUpdatePageAddress() {
        assertThat(updatePageUrl("0.21.0-debug")).isEqualTo("https://prostobrowser.com/updates/0.21.0")
    }

    @Test
    fun theUpdateCardIsForNewVersionsOnly() {
        val updated = state.copy(installedVersion = InstalledVersion("0.21.0", isUpdate = true))
        assertThat(updated.isUpdateCardDue()).isTrue()
        assertThat(updated.copy(settings = settings.copy(seenVersion = "0.20.0")).isUpdateCardDue()).isTrue()
        assertThat(updated.copy(settings = settings.copy(seenVersion = "0.21.0")).isUpdateCardDue()).isFalse()
        assertThat(updated.copy(installedVersion = InstalledVersion("0.21.0", isUpdate = false)).isUpdateCardDue()).isFalse()
        assertThat(updated.copy(settings = settings.copy(isLoaded = false)).isUpdateCardDue()).isFalse()
        val off = settings.copy(hints = HintSettings().with(Hint.UPDATE_CARD, false))
        assertThat(updated.copy(settings = off).isUpdateCardDue()).isFalse()
    }
}
