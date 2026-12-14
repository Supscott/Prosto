package com.jestk.browser.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class DownloadSortTest {
    private val report = DownloadItem(id = 1, fileName = "report.pdf", totalBytes = 300, timestamp = 1)
    private val apple = DownloadItem(id = 2, fileName = "Apple.jpg", totalBytes = 100, timestamp = 3)
    private val bread = DownloadItem(id = 3, fileName = "bread.txt", totalBytes = 0, contentLength = 900, timestamp = 2)
    private val all = listOf(report, apple, bread)

    @Test
    fun sortsByNewestNameAndSize() {
        assertThat(all.arranged("", DownloadSort.DATE)).containsExactly(apple, bread, report).inOrder()
        assertThat(all.arranged("", DownloadSort.NAME)).containsExactly(apple, bread, report).inOrder()
        assertThat(all.arranged("", DownloadSort.SIZE)).containsExactly(bread, report, apple).inOrder()
    }

    @Test
    fun searchMatchesTheNameWithoutCase() {
        assertThat(all.arranged(" aPPle ", DownloadSort.DATE)).containsExactly(apple)
        assertThat(all.arranged("nothing", DownloadSort.DATE)).isEmpty()
    }
}
