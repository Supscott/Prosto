package com.jestk.browser.ui.viewmodel.events

import com.jestk.browser.domain.model.InsecureNavigationTarget
import com.jestk.browser.domain.model.SimpleWindow
import com.jestk.browser.domain.model.siteName
import com.jestk.browser.ui.viewmodel.BrowserUiEvent
import com.jestk.browser.ui.viewmodel.BrowserUiState
import com.jestk.browser.ui.viewmodel.CloseSimpleWindow
import com.jestk.browser.ui.viewmodel.KeepSimpleWindowAsTab
import com.jestk.browser.ui.viewmodel.NavigationCommand
import com.jestk.browser.ui.viewmodel.OpenSimpleWindow
import com.jestk.browser.ui.viewmodel.SimpleWindowUiEvent
import com.jestk.browser.ui.viewmodel.TabCoordinator

internal class SimpleWindowEventHandler(
    private val tabCoordinator: TabCoordinator,
    private val getCurrentState: () -> BrowserUiState,
    private val updateUiState: ((BrowserUiState) -> BrowserUiState) -> Unit,
    private val dispatch: (BrowserUiEvent) -> Unit,
    private val shouldWarnForInsecureUrl: (String) -> Boolean,
    private val emitNavigation: (NavigationCommand) -> Unit,
) {
    fun handle(event: SimpleWindowUiEvent) {
        when (event) {
            is OpenSimpleWindow -> open(event)
            CloseSimpleWindow -> close()
            KeepSimpleWindowAsTab -> keepAsTab()
        }
    }

    private fun keepAsTab() {
        if (!getCurrentState().isSimpleWindow) return
        // A shortcut's window is not the browser: the page is handed over to it.
        if (getCurrentState().simpleWindow?.isOwnTask == true) {
            emitNavigation(NavigationCommand.OpenInBrowser(getCurrentState().currentUrl))
            return
        }
        updateUiState {
            it.copy(
                simpleWindows = emptyMap(),
                externalAppTabIds = it.externalAppTabIds - it.simpleWindows.keys,
                isSimpleWindowOpening = false,
                isBottomBarVisible = true,
            )
        }
    }

    private fun open(event: OpenSimpleWindow) {
        // The same shortcut tapped again finds its window as it was left.
        if (getCurrentState().simpleWindow?.url == event.url) return
        val window =
            SimpleWindow(event.url, ownSite = event.shortcutUrl?.let(::siteName), isOwnTask = event.shortcutUrl != null)
        // What the browser still had to say belongs to it, not to the window that opens now.
        tabCoordinator.closing.clearRecentlyClosedTab()
        updateUiState { it.withoutNotices().copy(isSimpleWindowOpening = true) }
        if (shouldWarnForInsecureUrl(event.url)) {
            dispatch(
                BrowserUiEvent.ShowInsecureHttpWarning(
                    url = event.url,
                    target = InsecureNavigationTarget.NEW_TAB,
                    openedByExternalApp = true,
                    simpleWindow = window,
                ),
            )
        } else {
            tabCoordinator.openSimpleWindow(window, getCurrentState)
        }
    }

    private fun close() {
        val state = getCurrentState()
        val active = state.activeTabId ?: return
        val window = state.simpleWindows[active] ?: return
        // A popup of the window closes with the page that opened it.
        val returnTo = generateSequence(window) { state.simpleWindows[it.returnTabId] }.last().returnTabId
        state.simpleWindows.keys.filter { it != active }.forEach { tabCoordinator.closing.closeTab(it) }
        tabCoordinator.closing.closeTab(active, returnTo)
        emitNavigation(NavigationCommand.ReturnToCallerApp)
    }
}

private fun BrowserUiState.withoutNotices() =
    copy(
        showDownloadSnackbar = false,
        downloadFailure = null,
        favoriteNotice = null,
        isPreviewsOffNoticeShown = false,
        externalAppPrompt = null,
        openInAppExclusionPrompt = null,
        popupBlocked = null,
        blockedAdNavigation = null,
        lastTabPrompt = null,
    )

/** At most one window at a time: the one before it closes once the new one is on screen. */
internal fun TabCoordinator.openSimpleWindow(window: SimpleWindow, getCurrentState: () -> BrowserUiState) {
    val replaced = getCurrentState().simpleWindows.keys
    opening.openNewTab(window.url, openedByExternalApp = true, simpleWindow = window) {
        replaced.forEach { closing.closeTab(it) }
    }
}
