package com.jestk.browser.ui.navigation

import com.jestk.browser.domain.model.Tab
import com.jestk.browser.domain.model.WebPrefs
import com.jestk.browser.engine.webPrefsFor
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.AddToHomeScreen
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.OpenFindInPage
import com.jestk.browser.ui.viewmodel.EnableBlockingForSite
import com.jestk.browser.ui.viewmodel.FreezeTab
import com.jestk.browser.ui.viewmodel.GoForwardTab
import com.jestk.browser.ui.viewmodel.OpenDisableBlockingPrompt
import com.jestk.browser.ui.viewmodel.ReloadTab
import com.jestk.browser.ui.viewmodel.SetTabWebPrefs
import com.jestk.browser.ui.viewmodel.TabMediaControl
import com.jestk.browser.ui.viewmodel.ToggleSiteDarkening
import com.jestk.browser.ui.viewmodel.UnwatchTabMedia
import com.jestk.browser.ui.viewmodel.WatchTabMedia
import com.jestk.browser.ui.viewmodel.allowlistSiteOf
import com.jestk.browser.ui.viewmodel.ToggleTabFavorite
import com.jestk.browser.ui.viewmodel.favoriteOf
import com.jestk.browser.ui.viewmodel.favoritablePageUrl
import com.jestk.browser.ui.viewmodel.isSiteAllowlisted
import com.jestk.browser.ui.viewmodel.webPageUrl

/** The "darken this site" switch of the tab menu. */
data class TabMenuDarkening(val isDarkened: Boolean, val onToggle: () -> Unit)

/**
 * The state and callbacks behind the forward, reload and favorite buttons and the site rows of a tab's long-tap menu.
 * A null callback hides its item: all are for http(s) pages only, and the star is never offered on incognito tabs.
 */
data class TabMenuSiteActions(
    val isFavorite: Boolean = false,
    val onToggleFavorite: (() -> Unit)? = null,
    val isSiteAllowlisted: Boolean = false,
    val onToggleBlocking: (() -> Unit)? = null,
    val onReload: (() -> Unit)? = null,
    /** Null when the tab has no page ahead of it, or no loaded history to step through. */
    val onForward: (() -> Unit)? = null,
    /** The page is loading: the reload button stops it instead. */
    val isLoading: Boolean = false,
    val webPrefs: WebPrefs = WebPrefs(),
    val onWebPrefsChange: ((WebPrefs) -> Unit)? = null,
    /** Only for a loaded background tab: the active page stays, an unloaded one has nothing to drop. */
    val onFreeze: (() -> Unit)? = null,
    val onFindInPage: (() -> Unit)? = null,
    /** Never on incognito tabs: a shortcut would outlive the private session. */
    val onAddToHomeScreen: (() -> Unit)? = null,
    val media: TabMenuMedia = TabMenuMedia.None,
    /** Null when "Darken sites" is off in Settings; the menu shows it in the dark theme only. */
    val darkening: TabMenuDarkening? = null,
) {
    companion object {
        val None = TabMenuSiteActions()
    }
}

/** The menu actions for [tab], acting on that tab (and its workspace) whether or not it is the active one. */
fun tabMenuSiteActions(
    tab: Tab,
    uiState: BrowserUiState,
    onEvent: (BrowserUiEvent) -> Unit,
): TabMenuSiteActions {
    val url = uiState.webPageUrl(tab) ?: return TabMenuSiteActions.None
    val allowlisted = uiState.isSiteAllowlisted(url, tab.workspaceId)
    val canFavorite = uiState.favoritablePageUrl(tab) != null
    // Only the active tab's load is known to the state, and StopLoading stops that one.
    val isLoading = uiState.isLoading && tab.id == uiState.activeTabId
    // An incognito history is never saved, so unloading one would lose it.
    val canFreeze = tab.id != uiState.activeTabId && tab.id in uiState.loadedTabIds && !tab.isIncognito
    // The state follows the active tab's history before its stored tab does.
    val hasPageAhead = if (tab.id == uiState.activeTabId) uiState.canGoForward else tab.canGoForward && tab.id in uiState.loadedTabIds
    // Under a certificate error screen the history is that of the page underneath.
    val canGoForward = hasPageAhead && tab.id !in uiState.certificateErrorsByTab
    return TabMenuSiteActions(
        onForward = if (canGoForward) ({ onEvent(GoForwardTab(tab.id)) }) else null,
        onFreeze = if (canFreeze) ({ onEvent(FreezeTab(tab.id)) }) else null,
        // The search bar belongs to the page on screen: an inactive tab has nothing to highlight.
        onFindInPage = if (tab.id == uiState.activeTabId) ({ onEvent(OpenFindInPage(tab.id)) }) else null,
        onAddToHomeScreen = if (tab.isIncognito) null else ({ onEvent(AddToHomeScreen(tab.id)) }),
        isFavorite = canFavorite && uiState.favoriteOf(tab) != null,
        onToggleFavorite = if (canFavorite) ({ onEvent(ToggleTabFavorite(tab.id)) }) else null,
        isSiteAllowlisted = allowlisted,
        onToggleBlocking = {
            onEvent(
                if (allowlisted) EnableBlockingForSite(url, tab.workspaceId) else OpenDisableBlockingPrompt(url, tab.workspaceId),
            )
        },
        onReload = { onEvent(if (isLoading) BrowserUiEvent.StopLoading else ReloadTab(tab.id)) },
        isLoading = isLoading,
        webPrefs = webPrefsFor(tab, uiState.workspaces, tab.workspaceId),
        onWebPrefsChange = { onEvent(SetTabWebPrefs(tab.id, it)) },
        darkening =
            if (uiState.settings.isSiteDarkeningEnabled) {
                TabMenuDarkening(
                    isDarkened = allowlistSiteOf(url) !in uiState.settings.darkeningOffSites,
                    onToggle = { onEvent(ToggleSiteDarkening(url)) },
                )
            } else {
                null
            },
        media =
            TabMenuMedia(
                info = uiState.tabMedia?.takeIf { it.tabId == tab.id }?.info,
                probed = uiState.tabMedia?.tabId == tab.id,
                fallbackTitle = tab.title,
                onWatch = { onEvent(WatchTabMedia(tab.id)) },
                onUnwatch = { onEvent(UnwatchTabMedia) },
                onCommand = { onEvent(TabMediaControl(tab.id, it)) },
            ),
    )
}
