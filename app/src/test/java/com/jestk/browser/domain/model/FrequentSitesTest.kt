package com.jestk.browser.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FrequentSitesTest {
    private fun count(domain: String, visits: Int, last: Long = 0) = DomainVisitCount(domain, visits, last)

    @Test
    fun domainOf_dropsWwwAndKeepsOnlyWebHosts() {
        assertThat(FrequentSites.domainOf("https://www.Example.com/a?b=1#c")).isEqualTo("example.com")
        assertThat(FrequentSites.domainOf("http://m.habr.com")).isEqualTo("m.habr.com")
        assertThat(FrequentSites.domainOf("about:blank")).isNull()
        assertThat(FrequentSites.domainOf("intent://x#Intent;end")).isNull()
        assertThat(FrequentSites.domainOf("https://localhost/")).isNull()
        assertThat(FrequentSites.domainOf("")).isNull()
        assertThat(FrequentSites.domainOf("not a url")).isNull()
    }

    @Test
    fun countableDomain_skipsSearchResultPagesButNotTheEngineSite() {
        val engines = SearchEngine.DEFAULT_ENGINES
        assertThat(FrequentSites.countableDomain("https://duckduckgo.com/?q=kotlin", engines)).isNull()
        assertThat(FrequentSites.countableDomain("https://www.google.com/search?q=kotlin", engines)).isNull()
        assertThat(FrequentSites.countableDomain("https://kotlinlang.org/docs", engines)).isEqualTo("kotlinlang.org")
        assertThat(FrequentSites.countableDomain("https://maps.google.com/", engines)).isEqualTo("maps.google.com")
    }

    @Test
    fun isVisit_anArrivalCountsAMoveInsideTheSiteDoesNot() {
        assertThat(FrequentSites.isVisit(previousDomain = null, domain = "a.com", typed = false)).isTrue()
        assertThat(FrequentSites.isVisit(previousDomain = "b.com", domain = "a.com", typed = false)).isTrue()
        assertThat(FrequentSites.isVisit(previousDomain = "a.com", domain = "a.com", typed = false)).isFalse()
        assertThat(FrequentSites.isVisit(previousDomain = "a.com", domain = "a.com", typed = true)).isTrue()
    }

    @Test
    fun appendIfFree_takesTheEndWhileThereIsRoom() {
        assertThat(FrequentSites.appendIfFree(emptyList(), "a.com", emptySet())).containsExactly("a.com")
        assertThat(FrequentSites.appendIfFree(listOf("a.com"), "b.com", emptySet())).containsExactly("a.com", "b.com").inOrder()
    }

    @Test
    fun appendIfFree_neverReplacesAndSkipsKnownOrExcludedDomains() {
        val full = listOf("a.com", "b.com", "c.com", "d.com", "e.com", "f.com", "g.com", "h.com")
        assertThat(FrequentSites.appendIfFree(full, "i.com", emptySet())).isEqualTo(full)
        assertThat(FrequentSites.appendIfFree(listOf("a.com"), "a.com", emptySet())).containsExactly("a.com")
        assertThat(FrequentSites.appendIfFree(listOf("a.com"), "b.com", setOf("b.com"))).containsExactly("a.com")
    }

    @Test
    fun reshuffle_sortsByVisitsAndKeepsFourTiles() {
        val row = listOf("a.com", "b.com", "c.com", "d.com")
        val counts = listOf(count("a.com", 2), count("b.com", 9), count("c.com", 5), count("d.com", 3))
        assertThat(FrequentSites.reshuffle(row, counts, emptySet()))
            .containsExactly("b.com", "c.com", "d.com", "a.com").inOrder()
    }

    @Test
    fun reshuffle_aNewDomainNeedsStrictlyMoreVisitsThanTheLastTile() {
        val row = listOf("a.com", "b.com", "c.com", "d.com", "e.com", "f.com", "g.com", "h.com")
        val counts =
            listOf(
                count("a.com", 8), count("b.com", 7), count("c.com", 6), count("d.com", 5),
                count("e.com", 4), count("f.com", 3), count("g.com", 2), count("h.com", 1),
                count("new.com", 1, last = 99),
            )
        assertThat(FrequentSites.reshuffle(row, counts, emptySet())).containsExactlyElementsIn(row).inOrder()

        val more = counts.dropLast(1) + count("new.com", 2)
        assertThat(FrequentSites.reshuffle(row, more, emptySet()))
            .containsExactly("a.com", "b.com", "c.com", "d.com", "e.com", "f.com", "g.com", "new.com").inOrder()
    }

    @Test
    fun reshuffle_dropsExcludedAndUnvisitedDomainsAndPromotesTheNext() {
        val row = listOf("a.com", "b.com", "c.com", "d.com")
        val counts = listOf(count("a.com", 4), count("b.com", 4), count("d.com", 1), count("e.com", 1, last = 5))
        // c.com has no visit in the window, a.com became a favorite.
        assertThat(FrequentSites.reshuffle(row, counts, setOf("a.com"))).containsExactly("b.com", "d.com", "e.com").inOrder()
    }

    @Test
    fun reshuffle_tiesGoToTheTileAlreadyInTheRowThenToTheMoreRecent() {
        val row = listOf("a.com", "b.com")
        val counts = listOf(count("x.com", 3, last = 50), count("b.com", 3, last = 1), count("a.com", 3, last = 1), count("y.com", 3, last = 70))
        assertThat(FrequentSites.reshuffle(row, counts, emptySet(), slots = 3))
            .containsExactly("a.com", "b.com", "y.com").inOrder()
    }

    @Test
    fun visibleRow_hidesFavorites() {
        val row = listOf("a.com", "b.com", "c.com")
        assertThat(FrequentSites.visibleRow(row, listOf("https://www.b.com/page", "https://other.org")))
            .containsExactly("a.com", "c.com").inOrder()
    }
}
