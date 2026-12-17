package com.jestk.browser.ui.viewmodel.tabs

import android.os.SystemClock
import com.jestk.browser.engine.CertificateFault
import com.jestk.browser.engine.FailedBackStep
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.engine.NetworkPath
import com.jestk.browser.engine.PageUnderneath
import com.jestk.browser.engine.STALE_ADDRESS_MS
import com.jestk.browser.engine.adblock.BlockPage
import com.jestk.browser.engine.adblock.canGoBackPastBlockPages
import com.jestk.browser.engine.stepBack
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CertificateError
import com.jestk.browser.ui.viewmodel.isSameDomain
import kotlinx.coroutines.launch

/** A tab's history buttons; the refused navigation can leave them stale. */
private data class HistoryButtons(val canGoBack: Boolean, val canGoForward: Boolean)

/** Which tabs show the certificate error screen, and the tab's address while they do. */
internal class CertificateErrors(
    private val ctx: TabCoordinatorContext,
) {
    fun isShown(tabId: String): Boolean = tabId in ctx.getCurrentState().certificateErrorsByTab

    /**
     * The tab takes the failed address; the WebView keeps the page underneath. A tab that is not in
     * the state yet keeps the failure for [showAfterPublish].
     */
    fun show(
        tabId: String,
        failedUrl: String,
        pageUnderneath: PageUnderneath?,
        failedBackStep: FailedBackStep? = null,
        fault: CertificateFault = CertificateFault(),
        network: NetworkPath? = null,
    ) {
        val state = ctx.getCurrentState()
        val tab = state.tabs.find { it.id == tabId } ?: state.allTabs.find { it.id == tabId }
        // Try again fails under the screen that is already up: it stays the one a Back step opened.
        val earlier = state.certificateErrorsByTab[tabId]?.takeIf { it.failedUrl == failedUrl }
        val now = SystemClock.elapsedRealtime()
        // Until the old network's address is gone, a failure says nothing about the new network.
        val origin = earlier?.takeIf { it.network != null && it.network != network && now - it.failedAtMs < STALE_ADDRESS_MS }
        val error = CertificateError(
            failedUrl = failedUrl,
            pageUnderneath = pageUnderneath,
            failedBackStep = failedBackStep ?: earlier?.failedBackStep,
            fault = fault,
            network = origin?.network ?: network,
            failedAtMs = origin?.failedAtMs ?: now,
        )
        if (tab == null) {
            ctx.unpublishedCertificateErrors[tabId] = error
            return
        }
        ctx.tabLoadingProgress[tabId] = 100
        ctx.endFirstPaintHold(tabId)
        ctx.updateUiState { it.copy(certificateErrorsByTab = it.certificateErrorsByTab + (tabId to error)) }
        showAddress(tabId, failedUrl, failedUrl, faviconFor(failedUrl, tab.url, tab.faviconUrl))
    }

    /**
     * The popup tab [tabId] has just been published, with an empty address: a failure that came first
     * is shown now. So is one already on the tab, which the database flow can list before that.
     * Main thread, like [show].
     */
    fun showAfterPublish(tabId: String) {
        val error = ctx.unpublishedCertificateErrors.remove(tabId)
            ?: ctx.getCurrentState().certificateErrorsByTab[tabId]
            ?: return
        show(tabId, error.failedUrl, error.pageUnderneath, error.failedBackStep, error.fault, error.network)
    }

    /**
     * Go back: the screen goes and the tab takes the address of the page underneath again.
     * [loadPage] also loads that page when a recreated WebView holds it only as a history entry.
     */
    fun dismiss(tabId: String, loadPage: Boolean = true) {
        val state = ctx.getCurrentState()
        val error = state.certificateErrorsByTab[tabId] ?: return
        val page = error.pageUnderneath ?: return
        val tab = state.tabs.find { it.id == tabId }
        val webView = ctx.webViewPool?.getWebView(tabId)
        clear(tabId)
        showAddress(
            tabId = tabId,
            url = page.url,
            title = BlockPage.displayTitle(page.title).ifEmpty { page.url },
            faviconUrl = faviconFor(page.url, error.failedUrl, tab?.faviconUrl),
            // The refused navigation stored "no history" and no page callback may follow to correct it.
            history = webView?.let { HistoryButtons(it.canGoBackPastBlockPages(), it.canGoForward()) },
        )
        if (loadPage) (webView as? NestedWebView)?.loadUnshownRestoredPage()
    }

    /**
     * Back on a screen that a Back step opened: the screen goes and the tab steps past the failed
     * entry to the one at [toIndex] of its history, without loading the page underneath.
     */
    fun skipFailedEntry(tabId: String, toIndex: Int) {
        val webView = ctx.webViewPool?.getWebView(tabId)
        dismiss(tabId, loadPage = false)
        webView?.stepBack(toIndex - webView.copyBackForwardList().currentIndex)
    }

    fun clear(tabId: String) {
        ctx.unpublishedCertificateErrors.remove(tabId)
        if (!isShown(tabId)) return
        ctx.updateUiState { it.copy(certificateErrorsByTab = it.certificateErrorsByTab - tabId) }
    }

    /** A title reported under the screen belongs to the page underneath; true when it was taken. */
    fun holdTitle(tabId: String, title: String): Boolean = hold(tabId) { it.copy(title = title) }

    /** Like [holdTitle], for the URL the page underneath gives itself. */
    fun holdUrl(tabId: String, url: String): Boolean = hold(tabId) { it.copy(url = url) }

    private fun hold(tabId: String, change: (PageUnderneath) -> PageUnderneath): Boolean {
        val error = ctx.getCurrentState().certificateErrorsByTab[tabId] ?: return false
        val page = error.pageUnderneath ?: return true
        val updated = error.copy(pageUnderneath = change(page))
        ctx.updateUiState { it.copy(certificateErrorsByTab = it.certificateErrorsByTab + (tabId to updated)) }
        return true
    }

    private fun faviconFor(url: String, previousUrl: String, previousFavicon: String?): String? =
        previousFavicon?.takeIf { isSameDomain(previousUrl, url) } ?: FaviconManager.getCachedFaviconForUrl(url)

    /** A null [history] keeps the buttons the tab has. */
    private fun showAddress(tabId: String, url: String, title: String, faviconUrl: String?, history: HistoryButtons? = null) {
        ctx.updateUiState { it.withTabAddress(tabId, url, title, faviconUrl, history) }
        ctx.scope.launch(ctx.ioDispatcher) {
            val stored = ctx.tabRepository.getTabById(tabId) ?: return@launch
            ctx.tabRepository.updateTabDetails(
                id = tabId,
                url = url,
                title = title,
                canGoBack = history?.canGoBack ?: stored.canGoBack,
                canGoForward = history?.canGoForward ?: stored.canGoForward,
            )
            ctx.tabRepository.updateFavicon(tabId, faviconUrl)
        }
    }

    private fun BrowserUiState.withTabAddress(
        tabId: String,
        url: String,
        title: String,
        faviconUrl: String?,
        history: HistoryButtons?,
    ): BrowserUiState {
        val updated = copy(
            tabs = tabs.map {
                if (it.id != tabId) return@map it
                it.copy(
                    url = url,
                    title = title,
                    faviconUrl = faviconUrl,
                    canGoBack = history?.canGoBack ?: it.canGoBack,
                    canGoForward = history?.canGoForward ?: it.canGoForward,
                )
            },
        )
        if (activeTabId != tabId) return updated
        return updated.copy(
            currentUrl = url,
            pageTitle = title,
            isLoading = false,
            loadingProgress = 1.0f,
            isBottomBarVisible = true,
            canGoBack = history?.canGoBack ?: canGoBack,
            canGoForward = history?.canGoForward ?: canGoForward,
        )
    }
}
