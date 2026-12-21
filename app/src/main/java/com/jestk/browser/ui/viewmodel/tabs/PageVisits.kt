package com.jestk.browser.ui.viewmodel.tabs

import com.jestk.browser.domain.model.FrequentSites
import com.jestk.browser.domain.model.SearchEngine
import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.repository.FrequentSitesRepository
import com.jestk.browser.domain.repository.HistoryRepository

/** Writes the pages of the tabs to history, one visit per page load. */
internal class PageVisits(
    private val historyRepository: HistoryRepository,
    private val frequentSites: FrequentSitesRepository? = null,
    private val searchEngines: () -> List<SearchEngine> = { emptyList() },
    private val now: () -> Long = System::currentTimeMillis,
) {
    /** Per tab, the URL whose visit is already in history; see [claim]. */
    private val recordedUrls = mutableMapOf<String, String>()

    /** Per tab, the domain of its last counted visit: moves inside a site are not visits of it. */
    private val lastDomains = mutableMapOf<String, String>()

    /** Tabs whose next page was asked for by the user (address bar, search, a tile), even on the same site. */
    private val typedTabs = mutableSetOf<String>()

    fun forget(tabId: String) {
        recordedUrls.remove(tabId)
    }

    /** The tab is empty again (Home): its next page is an arrival. */
    fun reset(tabId: String) {
        forget(tabId)
        lastDomains.remove(tabId)
        typedTabs.remove(tabId)
    }

    /** The user typed or picked an address for [tabId]. Main thread only. */
    fun markTyped(tabId: String) {
        typedTabs += tabId
    }

    /**
     * The domain to count a visit for when [url] is a new page of [tabId], else null: it must be a
     * site (not a search results page) that this tab was not on already, unless the user asked for it.
     * Main thread only, like [claim].
     */
    fun claimDomain(tabId: String, url: String): String? {
        val domain = FrequentSites.countableDomain(url, searchEngines()) ?: return null
        val typed = typedTabs.remove(tabId)
        val previous = lastDomains.put(tabId, domain)
        return domain.takeIf { FrequentSites.isVisit(previous, domain, typed) }
    }

    /**
     * True when [url] is a new visit for [tabId]: one page load reports several finish and title
     * events (onReceivedTitle, doUpdateVisitedHistory, the back/forward cache finish), and only
     * the first of them may count a visit. Main thread only.
     */
    fun claim(tabId: String, url: String): Boolean {
        if (url.isEmpty() || url.startsWith("about:")) return false
        return recordedUrls.put(tabId, url) != url
    }

    suspend fun persist(tab: Tab?, url: String, title: String, isNewVisit: Boolean, visitedDomain: String? = null) {
        // An incognito tab leaves no history visit. A tab that is gone may have been incognito.
        if (tab == null || tab.isIncognito || url.isEmpty() || url.startsWith("about:")) return
        if (visitedDomain != null) frequentSites?.recordVisit(tab.workspaceId, visitedDomain, now())
        if (isNewVisit) {
            historyRepository.recordVisit(url, title, workspaceId = tab.workspaceId)
        } else {
            historyRepository.updateVisitTitle(url, title, workspaceId = tab.workspaceId)
        }
    }
}
