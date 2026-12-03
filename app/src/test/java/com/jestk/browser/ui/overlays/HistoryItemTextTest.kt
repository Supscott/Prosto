package com.jestk.browser.ui.overlays

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.HistoryItem
import com.jestk.browser.domain.model.SearchEngine
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Same-titled pages are told apart by their address, and inserting one inserts it (PRO-328). */
@RunWith(RobolectricTestRunner::class)
class HistoryItemTextTest {
    private fun insert(url: String) =
        historyInsertText(HistoryItem(url = url, title = "Example Domain"), SearchEngine.DEFAULT_ENGINES)

    @Test
    fun addressKeepsTheHostFirstAndDropsTheNoise() {
        assertThat(historyAddress("https://www.example.com/")).isEqualTo("example.com")
        assertThat(historyAddress("http://example.org/a/b?c=1#d")).isEqualTo("example.org/a/b?c=1#d")
        assertThat(historyAddress("https://google.com@evil.example/x")).isEqualTo("evil.example/x")
        assertThat(historyAddress("data:text/plain,hi")).isEqualTo("data:text/plain,hi")
    }

    @Test
    fun insertGivesThePageUrl_orTheQueryOfAResultsPage() {
        assertThat(insert("https://example.net/")).isEqualTo("https://example.net/")
        assertThat(insert("https://www.google.com/search?q=kotlin+flow")).isEqualTo("kotlin flow")
        assertThat(insert("https://www.bing.com/search?q=kotlin")).isEqualTo("kotlin")
    }
}
