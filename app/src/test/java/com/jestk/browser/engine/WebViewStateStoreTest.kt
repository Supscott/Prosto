package com.jestk.browser.engine

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WebViewStateStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    @After
    fun clearStore() {
        WebViewStateStore.deleteAll()
    }

    @Test
    fun writtenState_readsBackByteForByte() {
        val file = folder.newFile("tab.state")
        val entries = mapOf("WEBVIEW_CHROMIUM_STATE" to ByteArray(2048) { (it % 251).toByte() })

        WebViewStateStore.write(file, entries)
        val read = WebViewStateStore.readEntries(file)

        assertThat(read?.keys).containsExactly("WEBVIEW_CHROMIUM_STATE")
        assertThat(read!!.getValue("WEBVIEW_CHROMIUM_STATE")).isEqualTo(entries.getValue("WEBVIEW_CHROMIUM_STATE"))
    }

    @Test
    fun restore_doesNotReloadByItselfAndLeavesTheMarkToTheCaller() {
        WebViewStateStore.save("t", FakeHistoryWebView(context))
        WebViewStateStore.markReloadPending("t")
        val fresh = FakeHistoryWebView(context)

        assertThat(WebViewStateStore.restore("t", fresh)).isTrue()

        assertThat(fresh.reloads).isEqualTo(0)
        assertThat(WebViewStateStore.takeReloadPending("t")).isTrue()
        assertThat(WebViewStateStore.takeReloadPending("t")).isFalse()
    }

    @Test
    fun deleteDropsOneMarkAndKeepsTheOthers() {
        WebViewStateStore.markReloadPending("a")
        WebViewStateStore.markReloadPending("b")

        WebViewStateStore.delete("a")

        assertThat(WebViewStateStore.takeReloadPending("a")).isFalse()
        assertThat(WebViewStateStore.takeReloadPending("b")).isTrue()
    }

    @Test
    fun deleteAllDropsEveryMark() {
        WebViewStateStore.markReloadPending("a")
        WebViewStateStore.markReloadPending("b")

        WebViewStateStore.deleteAll()

        assertThat(WebViewStateStore.takeReloadPending("a")).isFalse()
        assertThat(WebViewStateStore.takeReloadPending("b")).isFalse()
    }

    @Test
    fun retainOnlyDropsMarksOfTabsThatAreGone() {
        WebViewStateStore.markReloadPending("kept")
        WebViewStateStore.markReloadPending("gone")

        WebViewStateStore.retainOnly(setOf("kept"))

        assertThat(WebViewStateStore.takeReloadPending("gone")).isFalse()
        assertThat(WebViewStateStore.takeReloadPending("kept")).isTrue()
    }

    @Test
    fun moveCarriesTheMarkToTheReopenedTab() {
        WebViewStateStore.save("old", FakeHistoryWebView(context))
        WebViewStateStore.markReloadPending("old")

        WebViewStateStore.move("old", "new")

        assertThat(WebViewStateStore.takeReloadPending("old")).isFalse()
        assertThat(WebViewStateStore.takeReloadPending("new")).isTrue()
    }

    @Test
    fun moveCarriesTheMarkEvenWithoutSavedState() {
        WebViewStateStore.markReloadPending("old")

        WebViewStateStore.move("old", "new")

        assertThat(WebViewStateStore.takeReloadPending("new")).isTrue()
    }

    /** `init` is what a new process does: the store then knows only what is on disk. */
    @Test
    fun everySavedTabIsMarkedForReload() {
        restartProcess()
        val file = java.io.File(context.filesDir, "webview_state/saved.state")
        WebViewStateStore.write(file, mapOf("key" to byteArrayOf(1)))

        WebViewStateStore.markSavedReloadPending()

        assertThat(file.isFile).isTrue()
        assertThat(WebViewStateStore.takeReloadPending("saved")).isTrue()
        assertThat(WebViewStateStore.takeReloadPending("never-saved")).isFalse()
    }

    private fun restartProcess() = WebViewStateStore.init(context)

    @Test
    fun aReloadMarkSurvivesProcessDeathAndIsTakenOnce() {
        restartProcess()
        WebViewStateStore.markReloadPending("t")
        restartProcess()

        assertThat(WebViewStateStore.takeReloadPending("t")).isTrue()
        assertThat(WebViewStateStore.takeReloadPending("t")).isFalse()
        restartProcess()
        assertThat(WebViewStateStore.takeReloadPending("t")).isFalse()
    }

    @Test
    fun movedAndDeletedMarksStayThatWayAfterProcessDeath() {
        restartProcess()
        WebViewStateStore.markReloadPending("old")
        WebViewStateStore.markReloadPending("deleted")
        WebViewStateStore.move("old", "new")
        WebViewStateStore.delete("deleted")
        restartProcess()

        assertThat(WebViewStateStore.takeReloadPending("old")).isFalse()
        assertThat(WebViewStateStore.takeReloadPending("deleted")).isFalse()
        assertThat(WebViewStateStore.takeReloadPending("new")).isTrue()
    }

    @Test
    fun anIncognitoMarkIsTakenInThisProcessOnly() {
        restartProcess()
        WebViewStateStore.markReloadPending("taken", isIncognito = true)
        WebViewStateStore.markReloadPending("left", isIncognito = true)

        assertThat(WebViewStateStore.takeReloadPending("taken")).isTrue()
        restartProcess()
        assertThat(WebViewStateStore.takeReloadPending("left")).isFalse()
    }

    @Test
    fun truncatedOrForeignFile_isRejected() {
        val file = folder.newFile("tab.state")
        WebViewStateStore.write(file, mapOf("k" to ByteArray(100)))
        file.writeBytes(file.readBytes().copyOf(20))
        assertThat(WebViewStateStore.readEntries(file)).isNull()

        file.writeText("not a state file")
        assertThat(WebViewStateStore.readEntries(file)).isNull()
    }
}
