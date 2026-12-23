package com.jestk.browser.ui.viewmodel.tabs

import android.util.Log
import com.jestk.browser.engine.FaviconManager
import com.jestk.browser.engine.NestedWebView
import com.jestk.browser.engine.SiteSnapshots
import com.jestk.browser.ui.viewmodel.isSameDomain
import com.jestk.browser.util.UrlForLog
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private const val TAG = "TabCoordinator"

internal class PageAppearance(
    ctx: TabCoordinatorContext,
) {
    private val tabRepository = ctx.tabRepository
    private val favoriteRepository = ctx.favoriteRepository
    private val tabThemeColors = ctx.tabThemeColors
    private val getCurrentState = ctx.getCurrentState
    private val updateUiState = ctx.updateUiState
    private val scope = ctx.scope
    private val ioDispatcher = ctx.ioDispatcher
    private val tabBottomThemeColors = ctx.tabBottomThemeColors
    private val webViewPool = ctx.webViewPool

    /** A shortcut's page is also kept for its next open. */
    private fun keepSitePicture(tabId: String) {
        val state = getCurrentState()
        val window = state.simpleWindows[tabId]?.takeIf { it.ownSite != null } ?: return
        val tab = state.tabs.find { it.id == tabId } ?: return
        val view = webViewPool?.getWebView(tabId) as? NestedWebView ?: return
        val topColor = state.activeTopThemeColor ?: tab.topThemeColor
        SiteSnapshots.capture(view, window.url, tab.workspaceId, topColor) { write -> scope.launch(ioDispatcher) { write() } }
    }

    fun handleSnapshot(tabId: String, path: String) {
        keepSitePicture(tabId)
        // The file is rewritten in place. Storing the same path again would reload every tab from the database.
        if (getCurrentState().tabs.any { it.id == tabId && it.snapshotPath == path }) return
        scope.launch(ioDispatcher) {
            tabRepository.updateSnapshot(tabId, path)
        }
    }

    fun handleUpdateFavicon(tabId: String, faviconUrl: String?, pageUrl: String? = null) {
        val current = getCurrentState().tabs.find { it.id == tabId } ?: return

        // 1. If pageUrl is specified, verify that it matches current tab's domain
        if (!pageUrl.isNullOrBlank() && current.url.isNotBlank() && current.url != "about:blank") {
            if (!isSameDomain(current.url, pageUrl)) {
                Log.d(TAG, "Ignoring favicon for tab $tabId: pageUrl (${UrlForLog.redact(pageUrl)}) does not match tab url (${UrlForLog.redact(current.url)})")
                return
            }
        }

        // 2. If faviconUrl points to a domain-specific cache file, verify that it matches current tab's domain
        if (!faviconUrl.isNullOrBlank() && current.url.isNotBlank() && current.url != "about:blank") {
            val fileName = java.io.File(faviconUrl).name
            if (fileName.startsWith("domain_") && fileName.endsWith(".png")) {
                val fileHost = fileName.removePrefix("domain_").removeSuffix(".png")
                val currentHost = FaviconManager.extractHost(current.url)?.let { FaviconManager.sanitizeHost(it) }
                if (currentHost != null && fileHost != currentHost) {
                    Log.d(TAG, "Ignoring favicon for tab $tabId: file domain ($fileHost) does not match current host ($currentHost)")
                    return
                }
            }
        }

        // Pages report their icon repeatedly. The favicon path is stable, so an unchanged value
        // carries no new information and must not trigger another write and state update.
        if (current.faviconUrl == faviconUrl) return
        updateUiState { state ->
            state.copy(
                tabs =
                    state.tabs.map { tab ->
                        if (tab.id == tabId) tab.copy(faviconUrl = faviconUrl) else tab
                    },
            )
        }
        scope.launch(ioDispatcher) {
            tabRepository.updateFavicon(tabId, faviconUrl)
            val tab = tabRepository.getTabById(tabId)
            if (tab != null && !tab.isIncognito && tab.url.isNotEmpty() && !tab.url.startsWith("about:") && !faviconUrl.isNullOrEmpty()) {
                val effectiveUrl = pageUrl ?: tab.url
                if (isSameDomain(tab.url, effectiveUrl)) {
                    FaviconManager.cacheFaviconPathForDomain(tab.url, faviconUrl)
                    if (favoriteRepository.isFavorite(tab.url, tab.workspaceId)) {
                        val persistentIconPath = if (faviconUrl.startsWith("/") || faviconUrl.startsWith("file:")) {
                            FaviconManager.persistFaviconForFavorite(faviconUrl)
                        } else null
                        val iconToUpdate = persistentIconPath ?: faviconUrl
                        favoriteRepository.updateFavicon(tab.url, iconToUpdate)
                    }
                }
            }
        }
    }

    /** Tabs whose top colour was read from the pixels of the document they show. */
    private val sampledTopTabIds = mutableSetOf<String>()

    fun handleNewDocument(tabId: String) {
        sampledTopTabIds.remove(tabId)
    }

    /** The page's theme-color answer. One that comes after a sample of the same load is late. */
    fun handleThemeColor(tabId: String, color: Int?) {
        if (tabId in sampledTopTabIds) return
        handleThemeColors(tabId, color, tabBottomThemeColors[tabId])
    }

    /** Colours read from the pixels: an edge without one (no majority colour) keeps what it shows. */
    fun handleSampledColors(tabId: String, topColor: Int?, bottomColor: Int?) {
        if (topColor == null && bottomColor == null) return
        if (topColor != null) sampledTopTabIds.add(tabId)
        handleThemeColors(tabId, topColor ?: tabThemeColors[tabId], bottomColor)
    }

    fun handleThemeColors(tabId: String, topColor: Int?, bottomColor: Int?) {
        // Edge colours arrive after every scroll; an unchanged one is not written again.
        val isStored = topColor != null && tabThemeColors[tabId] == topColor
        if (topColor != null) {
            tabThemeColors[tabId] = topColor
        } else {
            tabThemeColors.remove(tabId)
        }
        if (bottomColor != null) {
            tabBottomThemeColors[tabId] = bottomColor
        } else if (topColor == null) {
            tabBottomThemeColors.remove(tabId)
        }
        if (!isStored) {
            scope.launch(ioDispatcher) {
                tabRepository.updateThemeColor(tabId, topColor)
            }
        }
        val currentBottomColor = tabBottomThemeColors[tabId]
        updateUiState { state ->
            val updatedTabs =
                state.tabs.map { tab ->
                    if (tab.id == tabId) {
                        tab.copy(
                            themeColor = topColor,
                            bottomThemeColor = currentBottomColor ?: tab.bottomThemeColor,
                        )
                    } else tab
                }
            if (state.activeTabId == tabId) {
                state.copy(
                    tabs = updatedTabs,
                    activeThemeColor = topColor,
                    activeBottomThemeColor = currentBottomColor ?: state.activeBottomThemeColor,
                )
            } else {
                state.copy(tabs = updatedTabs)
            }
        }
    }
}
