package com.jestk.browser.ui.viewmodel.tabs

import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.repository.HistoryRepository

/** Writes the pages of the tabs to history, one visit per page load. */
internal class PageVisits(
    private val historyRepository: HistoryRepository,
) {
    /** Per tab, the URL whose visit is already in history; see [claim]. */
    private val recordedUrls = mutableMapOf<String, String>()

    fun forget(tabId: String) {
        recordedUrls.remove(tabId)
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

    suspend fun persist(tab: Tab?, url: String, title: String, isNewVisit: Boolean) {
        // An incognito tab leaves no history visit. A tab that is gone may have been incognito.
        if (tab == null || tab.isIncognito || url.isEmpty() || url.startsWith("about:")) return
        if (isNewVisit) {
            historyRepository.recordVisit(url, title, workspaceId = tab.workspaceId)
        } else {
            historyRepository.updateVisitTitle(url, title, workspaceId = tab.workspaceId)
        }
    }
}
