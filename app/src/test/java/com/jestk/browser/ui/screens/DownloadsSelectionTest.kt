package com.jestk.browser.ui.screens

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import com.jestk.browser.R
import com.jestk.browser.domain.model.DownloadItem
import com.jestk.browser.domain.model.DownloadStatus
import com.jestk.browser.domain.model.ThemeMode
import com.jestk.browser.engine.download.HoriDownloadService
import com.jestk.browser.ui.theme.JestkBrowserTheme
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.util.DownloadSharer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Long press selects downloads; the screen says when download notifications are switched off. */
@RunWith(RobolectricTestRunner::class)
// Tall enough for every row: a tap on a row below the fold is silently lost.
@Config(qualifiers = "w400dp-h900dp")
class DownloadsSelectionTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val app = RuntimeEnvironment.getApplication()
    private val events = mutableListOf<BrowserUiEvent>()
    private val items =
        listOf(
            DownloadItem(id = 1, fileName = "report.pdf", timestamp = 2),
            DownloadItem(id = 2, fileName = "photo.jpg", timestamp = 1),
        )

    private fun string(id: Int, vararg args: Any) = app.getString(id, *args)

    private fun show(downloads: List<DownloadItem> = items) {
        composeRule.setContent {
            JestkBrowserTheme(themeMode = ThemeMode.LIGHT) {
                DownloadsScreen(uiState = BrowserUiState(downloads = downloads), onEvent = { events += it })
            }
        }
    }

    private fun longPress(name: String) = composeRule.onNodeWithText(name).performSemanticsAction(SemanticsActions.OnLongClick)

    private fun tap(descriptionRes: Int) = composeRule.onNodeWithContentDescription(string(descriptionRes)).performClick()

    private fun count(n: Int) = composeRule.onNodeWithText(string(R.string.downloads_selected_count, n))

    @Test
    fun selectedDownloadsAreDeletedOnlyAfterTheQuestion() {
        show()
        longPress("report.pdf")
        composeRule.onNodeWithText("photo.jpg").performSemanticsAction(SemanticsActions.OnClick)
        count(2).assertExists()

        tap(R.string.downloads_delete_selected)
        assertTrue(events.isEmpty())
        composeRule.onNodeWithText(string(R.string.downloads_delete_selected)).performClick()

        assertEquals(
            listOf(1L, 2L),
            events.filterIsInstance<BrowserUiEvent.DeleteDownload>().map { it.id },
        )
        count(2).assertDoesNotExist()
    }

    @Test
    fun backEndsTheSelectionAndUntickingTheLastRowDoesToo() {
        show()
        longPress("report.pdf")
        composeRule.waitForIdle()
        composeRule.runOnUiThread { composeRule.activity.onBackPressedDispatcher.onBackPressed() }
        count(1).assertDoesNotExist()
        assertTrue(events.isEmpty())

        longPress("report.pdf")
        composeRule.onNodeWithText("report.pdf").performSemanticsAction(SemanticsActions.OnClick)
        count(1).assertDoesNotExist()
        assertTrue(events.isEmpty())
    }

    @Test
    fun anUnfinishedDownloadCannotBeShared() {
        show(items + DownloadItem(id = 3, fileName = "big.zip", status = DownloadStatus.PAUSED))
        longPress("report.pdf")
        composeRule.onNodeWithContentDescription(string(R.string.downloads_share)).assertExists()
        composeRule.onNodeWithText("big.zip").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithContentDescription(string(R.string.downloads_share)).assertDoesNotExist()
    }

    @Test
    fun severalFilesAreSharedTogetherWithReadAccess() {
        val uris = listOf(Uri.parse("content://files/a.jpg"), Uri.parse("content://files/b.png"))
        val chooser = DownloadSharer.chooser(uris, listOf("image/jpeg", "image/png"))

        @Suppress("DEPRECATION")
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_SEND_MULTIPLE, send.action)
        assertEquals("image/*", send.type)
        assertEquals(uris, List(send.clipData!!.itemCount) { send.clipData!!.getItemAt(it).uri })
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun switchedOffNotificationsAreNoticed() {
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        assertFalse(areDownloadNotificationsBlocked(app))

        manager.createNotificationChannel(
            NotificationChannel(HoriDownloadService.CHANNEL_ID_DOWNLOADS, "d", NotificationManager.IMPORTANCE_NONE),
        )
        assertTrue(areDownloadNotificationsBlocked(app))

        manager.deleteNotificationChannel(HoriDownloadService.CHANNEL_ID_DOWNLOADS)
        shadowOf(manager).setNotificationsEnabled(false)
        assertTrue(areDownloadNotificationsBlocked(app))
        show()
        composeRule.onNodeWithText(string(R.string.downloads_notifications_off)).assertExists()
    }
}
