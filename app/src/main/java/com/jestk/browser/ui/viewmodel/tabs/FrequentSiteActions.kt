package com.jestk.browser.ui.viewmodel.tabs

import com.jestk.browser.domain.model.FrequentSites
import com.jestk.browser.domain.model.Tab
import kotlinx.coroutines.launch

/** What happens to Home's "Frequently visited" row besides the page visits `PageVisits` counts (APP-585). */
internal class FrequentSiteActions(
    private val ctx: TabCoordinatorContext,
    private val favorites: TabFavorites,
) {
    private val repository = ctx.frequentSitesRepository

    /** Long press, "Pin to favorites": the site becomes a favorite and its tile leaves the row. */
    fun pin(domain: String) {
        val workspaceId = ctx.getCurrentState().activeWorkspaceId
        favorites.addFavorite(title = "", url = "https://$domain", workspaceId = workspaceId)
        ctx.scope.launch(ctx.ioDispatcher) { repository?.leaveRow(workspaceId, domain) }
    }

    /** Long press, "Remove": the domain stays out of this workspace's row for good. */
    fun hide(domain: String) {
        val workspaceId = ctx.getCurrentState().activeWorkspaceId
        ctx.scope.launch(ctx.ioDispatcher) { repository?.hide(workspaceId, domain) }
    }

    /** The first Home of the day does the daily pass; a no-op on the days it already ran. */
    fun reshuffleIfDue(nowMs: Long) {
        val workspaceId = ctx.getCurrentState().activeWorkspaceId
        ctx.scope.launch(ctx.ioDispatcher) { repository?.reshuffleIfDue(workspaceId, nowMs) }
    }

    /** Back in the app after [FrequentSites.AWAY_MS] away: the page that was open counts as a visit. */
    fun countReturn(tab: Tab?, nowMs: Long) {
        if (tab == null || tab.isIncognito) return
        val domain = FrequentSites.countableDomain(tab.url, ctx.getCurrentState().searchEngines) ?: return
        ctx.scope.launch(ctx.ioDispatcher) { repository?.recordVisit(tab.workspaceId, domain, nowMs) }
    }
}
