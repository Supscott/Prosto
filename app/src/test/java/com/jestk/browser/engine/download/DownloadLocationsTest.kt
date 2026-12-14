package com.jestk.browser.engine.download

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Where a new download is written, and what happens when the picked folder is gone (PRO-493). */
@RunWith(RobolectricTestRunner::class)
class DownloadLocationsTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
    private val goneFolder = Uri.parse("content://no.such.provider/tree/primary%3AGone")

    @Test
    fun withoutAPickedFolder_filesGoStraightToDownloads() {
        val target = DownloadLocations.newTarget(context, "a.txt")

        assertThat(target.parentFile).isEqualTo(downloads)
        assertThat(DownloadLocations.isStaged(context, target)).isFalse()
    }

    @Test
    fun aGoneFolder_sendsTheStagedFileToDownloads() {
        DownloadPrefs(context).setFolder(goneFolder)
        val staged = DownloadLocations.newTarget(context, "a.txt")
        assertThat(DownloadLocations.isStaged(context, staged)).isTrue()
        staged.writeText("hello")

        val delivered = DownloadLocations.deliver(context, staged, "text/plain")

        assertThat(delivered.path).startsWith(downloads.absolutePath)
        assertThat(java.io.File(delivered.path).readText()).isEqualTo("hello")
        assertThat(staged.parentFile!!.exists()).isFalse()
        assertThat(DownloadLocations.folderName(context, goneFolder)).isNull()
    }

    @Test
    fun twoDownloadsOfOneName_doNotShareAStagingFile() {
        DownloadPrefs(context).setFolder(goneFolder)

        assertThat(DownloadLocations.newTarget(context, "a.txt"))
            .isNotEqualTo(DownloadLocations.newTarget(context, "a.txt"))
    }

    @Test
    fun resettingTheFolder_returnsToDownloads() {
        val prefs = DownloadPrefs(context)
        prefs.setFolder(goneFolder)
        prefs.setFolder(null)

        assertThat(DownloadLocations.newTarget(context, "b.txt").parentFile).isEqualTo(downloads)
    }
}
