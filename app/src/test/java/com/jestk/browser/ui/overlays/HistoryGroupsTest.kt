package com.jestk.browser.ui.overlays

import com.google.common.truth.Truth.assertThat
import com.jestk.browser.domain.model.HistoryItem
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Test

/** The history under day headings and folded by site (PRO-415). */
class HistoryGroupsTest {
    private fun page(id: Long, url: String, date: LocalDate, hour: Int) =
        HistoryItem(id = id, url = url, title = "p$id", timestamp = date.atTime(hour, 0).toEpochSecond(ZoneOffset.UTC) * 1000)

    private val first = LocalDate.of(2026, 3, 1)
    private val pages = listOf(
        page(1, "https://a.example/x", first, 1),
        page(2, "https://www.b.example/?q=1", first, 23),
        page(3, "http://a.example:8080/y", first.plusDays(1), 0),
        page(4, "https://a.example/z", first.plusDays(1), 2),
    )

    @Test
    fun days_splitAtLocalMidnight() {
        val days = historyByDay(pages, ZoneOffset.UTC)

        assertThat(days.map { it.date }).containsExactly(first, first.plusDays(1)).inOrder()
        assertThat(days.map { day -> day.items.map { it.id } }).containsExactly(listOf(1L, 2L), listOf(3L, 4L)).inOrder()
        // Two hours east, the second page already belongs to the next day.
        assertThat(historyByDay(pages, ZoneOffset.ofHours(2)).first().items.map { it.id }).containsExactly(1L)
    }

    @Test
    fun sites_dropSchemeAndWww_andKeepFirstSeenOrder() {
        val sites = historyBySite(pages)

        assertThat(sites.map { it.host }).containsExactly("a.example", "b.example", "a.example:8080").inOrder()
        assertThat(sites.first().items.map { it.id }).containsExactly(1L, 4L).inOrder()
    }
}
